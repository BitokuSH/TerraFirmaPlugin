/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/WattleBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/blocks/StainedWattleBlock.java @ c3b4d9536
 */
package dev.tfp.paper.wattle;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import java.util.Optional;
import java.util.function.Predicate;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** PAR-DECO-40: applies {@link WattleRules} to a right click, on the region thread of the event. */
final class WattleListener implements Listener {
    private final CustomBlocks blocks;
    private final CustomItems items;
    private final Predicate<ItemStack> rod;

    WattleListener(CustomBlocks blocks, CustomItems items, Predicate<ItemStack> rod) {
        this.blocks = blocks;
        this.items = items;
        this.rod = rod;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Optional<BlockStateRef> state = blocks.stateAt(block).filter(s -> WattleRules.isWattle(s.id()));
        if (state.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        Location point = event.getInteractionPoint();
        double x = point == null ? 0.5 : point.getX() - block.getX();
        double y = point == null ? 0.5 : point.getY() - block.getY();
        double z = point == null ? 0.5 : point.getZ() - block.getZ();
        Optional<WattleRules.Change> change =
            WattleRules.use(state.get(), held(item), player.isSneaking(), event.getBlockFace(), x, y, z);
        if (change.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        blocks.place(block, change.get().state(), false);
        player.swingHand(EquipmentSlot.HAND);
        Location centre = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().playSound(centre, sound(change.get().effect()), SoundCategory.BLOCKS, 1.0f, 1.0f);
        if (change.get().effect() == WattleRules.Effect.TAKE_STICK) {
            for (ItemStack rest : player.getInventory().addItem(new ItemStack(org.bukkit.Material.STICK)).values()) {
                block.getWorld().dropItem(centre, rest);
            }
        } else if (player.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - change.get().consume());
        }
    }

    private WattleRules.Held held(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return new WattleRules.Held(true, false, false, null, 0);
        }
        Optional<String> id = items.idOf(item);
        String type = item.getType().getKey().getKey();
        String dye = id.isEmpty() && type.endsWith("_dye") ? type.substring(0, type.length() - "_dye".length()) : null;
        return new WattleRules.Held(false, rod.test(item), id.filter("tfp:daub"::equals).isPresent(), dye, item.getAmount());
    }

    private static Sound sound(WattleRules.Effect effect) {
        return switch (effect) {
            case WEAVE, ADD_STICK, TAKE_STICK -> Sound.BLOCK_SCAFFOLDING_PLACE;
            case DAUB -> Sound.BLOCK_MUD_PLACE;
            case DYE -> Sound.ITEM_DYE_USE;
        };
    }
}
