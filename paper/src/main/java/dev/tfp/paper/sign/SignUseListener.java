/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCStandingSignBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/blocks/wood/{TFCWallSignBlock,TFCCeilingHangingSignBlock,TFCWallHangingSignBlock}.java @ c3b4d9536
 *       (vanilla SignBlock.useItemOn, useWithoutItem and the hanging signs' chaining, inherited)
 */
package dev.tfp.paper.sign;

import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignPlacement;
import dev.tfp.core.sign.SignText;
import dev.tfp.core.sign.SignUse;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomItems;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** PAR-DECO-28: right clicks on a sign: dye, glow ink, ink and honeycomb, else the editor. One block, on its region thread. */
final class SignUseListener implements Listener {
    private static final String DYE_SUFFIX = "_DYE";

    private final SignTexts texts;
    private final SignEditor editor;
    private final CustomItems items;

    SignUseListener(SignTexts texts, SignEditor editor, CustomItems items) {
        this.texts = texts;
        this.editor = editor;
        this.items = items;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        Player player = event.getPlayer();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getHand() == null
                || event.useInteractedBlock() == Event.Result.DENY || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (player.isSneaking() && !(isEmpty(inventory.getItemInMainHand()) && isEmpty(inventory.getItemInOffHand()))) {
            return;
        }
        Optional<BlockStateRef> state = texts.sign(block);
        if (state.isEmpty() || chains(state.get(), event.getBlockFace(), inventory.getItemInMainHand())) {
            return;
        }
        SignKind kind = SignKind.of(state.get().id()).orElseThrow();
        Location at = player.getLocation();
        boolean front = kind.facesFront(kind.yaw(state.get().properties()), block.getX(), block.getZ(), at.getX(), at.getZ());
        boolean mayBuild = player.getGameMode() != GameMode.ADVENTURE;
        boolean main = event.getHand() == EquipmentSlot.HAND;
        ItemStack held = main ? inventory.getItemInMainHand() : null;
        SignUse.Tool tool = tool(held);
        SignUse.Result result = SignUse.use(texts.get(block), front, tool, tool == SignUse.Tool.DYE ? dye(held) : null, mayBuild,
            editor.otherEditing(player, block));
        if (result.outcome() == SignUse.Outcome.PASS) {
            return;
        }
        event.setCancelled(true); // for the off hand too: vanilla never gets to it once the main hand's click counted
        if (!main) {
            return;
        }
        switch (result.outcome()) {
            case APPLIED -> {
                texts.put(block, state.get(), result.text());
                applied(player, block, tool, held);
            }
            case WAXED -> sound(block, kind.hanging() ? Sound.BLOCK_HANGING_SIGN_WAXED_INTERACT_FAIL
                : Sound.BLOCK_SIGN_WAXED_INTERACT_FAIL);
            default -> editor.open(player, block, front);
        }
    }

    /** {@code shouldTryToChainAnotherHangingSign}: a hanging sign held against another's underside, or a wall one's end. */
    private boolean chains(BlockStateRef state, BlockFace face, ItemStack held) {
        if (!SignKind.isHanging(state.id()) || isEmpty(held) || !items.idOf(held).map(SignKind::isHanging).orElse(false)) {
            return false;
        }
        String facing = state.properties().get("facing");
        if (facing == null) {
            return face == BlockFace.DOWN;
        }
        return face.getModY() != 0 || !SignPlacement.axis(facing).equals(face.getModX() != 0 ? "x" : "z");
    }

    private SignUse.Tool tool(ItemStack held) {
        if (isEmpty(held) || items.idOf(held).filter(id -> !id.startsWith("minecraft:")).isPresent()) {
            return SignUse.Tool.NONE;
        }
        return switch (held.getType()) {
            case GLOW_INK_SAC -> SignUse.Tool.GLOW_INK;
            case INK_SAC -> SignUse.Tool.INK;
            case HONEYCOMB -> SignUse.Tool.WAX;
            default -> SignText.COLORS.contains(dye(held)) ? SignUse.Tool.DYE : SignUse.Tool.NONE;
        };
    }

    private static String dye(ItemStack held) {
        String name = held.getType().name();
        return name.endsWith(DYE_SUFFIX) ? name.substring(0, name.length() - DYE_SUFFIX.length()).toLowerCase(Locale.ROOT) : "";
    }

    private static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.getType() == Material.AIR || stack.getAmount() <= 0;
    }

    private static void applied(Player player, Block block, SignUse.Tool tool, ItemStack held) {
        switch (tool) {
            case DYE -> sound(block, Sound.ITEM_DYE_USE);
            case GLOW_INK -> sound(block, Sound.ITEM_GLOW_INK_SAC_USE);
            case INK -> sound(block, Sound.ITEM_INK_SAC_USE);
            default -> block.getWorld().playEffect(block.getLocation(), Effect.COPPER_WAX_ON, null);
        }
        player.swingMainHand();
        if (player.getGameMode() != GameMode.CREATIVE) {
            held.setAmount(held.getAmount() - 1);
            player.getInventory().setItemInMainHand(held.getAmount() <= 0 ? null : held);
        }
    }

    private static void sound(Block block, Sound sound) {
        block.getWorld().playSound(block.getLocation().toCenterLocation(), sound, SoundCategory.BLOCKS, 1f, 1f);
    }
}
