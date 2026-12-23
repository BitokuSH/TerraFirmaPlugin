/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCCraftingTableBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/container/TFCWorkbenchContainer.java @ c3b4d9536
 */
package dev.tfp.paper.workbench;

import dev.tfp.paper.integration.CustomBlocks;
import java.util.function.BiConsumer;
import org.bukkit.GameMode;
import org.bukkit.Location;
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

/**
 * PAR-DECO-17: right click on a workbench opens the 3 x 3 crafting screen. The menu is opened "forced" (there is no vanilla
 * crafting table there), so a watcher on the player's thread closes it as TFC's {@code stillValid} would.
 */
final class WorkbenchListener implements Listener {
    static final String PREFIX = "tfp:wood/workbench/";
    /** TFC {@code stillValid}: within 8 blocks of the block's centre. */
    static final double REACH_SQUARED = 64.0;

    private final CustomBlocks blocks;
    private final BiConsumer<Player, Block> open;

    /** @param open opens the screen and watches it */
    WorkbenchListener(CustomBlocks blocks, BiConsumer<Player, Block> open) {
        this.blocks = blocks;
        this.open = open;
    }

    static boolean stillValid(CustomBlocks blocks, Block block, Location player) {
        return player.getWorld().equals(block.getWorld())
            && player.distanceSquared(block.getLocation().clone().add(0.5, 0.5, 0.5)) <= REACH_SQUARED
            && isWorkbench(blocks, block);
    }

    static boolean isWorkbench(CustomBlocks blocks, Block block) {
        return blocks.stateAt(block).filter(s -> s.id().startsWith(PREFIX)).isPresent();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY || !isWorkbench(blocks, block)) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR
                || player.isSneaking() && (holds(player.getInventory().getItemInMainHand())
                    || holds(player.getInventory().getItemInOffHand()))) {
            return;
        }
        event.setCancelled(true);
        open.accept(player, block);
    }

    private static boolean holds(ItemStack stack) {
        return stack != null && !stack.getType().isAir();
    }
}
