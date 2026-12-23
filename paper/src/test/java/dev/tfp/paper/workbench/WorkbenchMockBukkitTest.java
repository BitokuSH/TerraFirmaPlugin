/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.workbench;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

class WorkbenchMockBukkitTest extends MockServerTest {
    private final FakeCustomBlocks blocks = new FakeCustomBlocks().known("tfp:wood/workbench/oak");

    @Test
    void aWorkbenchOpensAndStaysValidWithinEightBlocks() {
        var player = server.addPlayer();
        Block block = player.getWorld().getBlockAt(0, 70, 0);
        blocks.place(block, BlockStateRef.of("tfp:wood/workbench/oak"), false);
        List<Block> opened = new ArrayList<>();
        WorkbenchListener listener = new WorkbenchListener(blocks, (p, b) -> opened.add(b));

        listener.onUse(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, block, BlockFace.UP, EquipmentSlot.HAND));

        assertThat(opened).containsExactly(block);
        var near = new org.bukkit.Location(player.getWorld(), 8.5, 70.5, 0.5);
        assertThat(WorkbenchListener.stillValid(blocks, block, near)).isTrue();
        assertThat(WorkbenchListener.stillValid(blocks, block, near.clone().add(0.1, 0, 0))).isFalse();
        blocks.remove(block);
        assertThat(WorkbenchListener.stillValid(blocks, block, near)).isFalse();
    }
}
