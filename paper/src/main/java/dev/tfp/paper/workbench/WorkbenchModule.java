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
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.scheduler.Scheduler;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;

/** PAR-DECO-17: the wood workbenches' crafting screen. */
public final class WorkbenchModule implements FeatureModule {
    private static final int CHECK_TICKS = 10;

    @Override
    public String id() {
        return "workbench";
    }

    @Override
    public void enable(ModuleContext context) {
        CustomBlocks blocks = context.integrations().customBlocks();
        Scheduler scheduler = context.scheduler();
        context.listen(new WorkbenchListener(blocks, (player, block) -> {
            if (player.openWorkbench(block.getLocation(), true) != null) {
                watch(scheduler, blocks, player, block);
            }
        }));
    }

    /** Checks the open screen now and then; it ends with the screen, so nothing ticks while no one crafts. */
    private static void watch(Scheduler scheduler, CustomBlocks blocks, Player player, Block block) {
        scheduler.entityDelayed(player, CHECK_TICKS, () -> {
            if (player.getOpenInventory().getTopInventory().getType() != InventoryType.WORKBENCH) {
                return;
            }
            // a player near enough shares the block's region, so the block may be read here
            if (WorkbenchListener.stillValid(blocks, block, player.getLocation())) {
                watch(scheduler, blocks, player, block);
            } else {
                player.closeInventory();
            }
        }, () -> { });
    }

    @Override
    public void disable() {
        // the listener goes with the plugin's listeners
    }
}
