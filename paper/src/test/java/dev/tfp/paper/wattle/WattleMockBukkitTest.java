/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.wattle;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.testing.MockServerTest;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class WattleMockBukkitTest extends MockServerTest {
    private final FakeCustomBlocks blocks = new FakeCustomBlocks().known("tfp:wattle", "tfp:wattle/unstained", "tfp:wattle/red");

    @Test
    void sticksWeaveDaubAndDyeBuildAWall() {
        BlockStateRef frame = BlockStateRef.of("tfp:wattle");
        WattleRules.Held rods = new WattleRules.Held(false, true, false, null, 4);
        WattleRules.Change woven = WattleRules.use(frame, rods, false, BlockFace.NORTH, 0.5, 0.5, 0).orElseThrow();
        assertThat(woven.consume()).isEqualTo(4);
        BlockStateRef stick = woven.state().with("top", "true");
        WattleRules.Change daubed = WattleRules.use(stick, new WattleRules.Held(false, false, true, null, 1), false,
            BlockFace.NORTH, 0.5, 0.5, 0).orElseThrow();
        assertThat(daubed.state().id()).isEqualTo("tfp:wattle/unstained");
        assertThat(daubed.state().properties()).containsEntry("top", "true").containsEntry("left", "false");
        WattleRules.Change dyed = WattleRules.use(daubed.state(), new WattleRules.Held(false, false, false, "red", 1), false,
            BlockFace.NORTH, 0.5, 0.5, 0).orElseThrow();
        assertThat(dyed.state().id()).isEqualTo("tfp:wattle/red");
        assertThat(WattleRules.use(frame, new WattleRules.Held(false, false, false, "red", 1), false, BlockFace.NORTH,
            0.5, 0.5, 0)).isEmpty();
    }

    @Test
    void aSingleRodGoesToTheClickedSideAndComesBackWhenSneaking() {
        WattleRules.Held rod = new WattleRules.Held(false, true, false, null, 1);
        BlockStateRef frame = BlockStateRef.of("tfp:wattle");
        BlockStateRef bottom = WattleRules.use(frame, rod, false, BlockFace.EAST, 1, 0.1, 0.9).orElseThrow().state();
        assertThat(bottom.properties()).containsEntry("bottom", "true");
        BlockStateRef left = WattleRules.use(bottom, rod, false, BlockFace.EAST, 1, 0.5, 0.2).orElseThrow().state();
        assertThat(left.properties()).containsEntry("left", "true");
        assertThat(WattleRules.use(left, rod, false, BlockFace.UP, 0.5, 1, 0.5)).isEmpty();
        WattleRules.Held hand = new WattleRules.Held(true, false, false, null, 0);
        assertThat(WattleRules.use(left, hand, true, BlockFace.EAST, 1, 0.1, 0.9).orElseThrow().state().properties())
            .containsEntry("bottom", "false");
    }

    @Test
    void aRightClickWithFourRodsWeavesTheBlockInTheWorld() {
        var player = server.addPlayer();
        Block block = player.getWorld().getBlockAt(2, 70, 2);
        blocks.place(block, BlockStateRef.of("tfp:wattle"), false);
        player.getInventory().setItemInMainHand(new ItemStack(Material.STICK, 6));
        WattleListener listener = new WattleListener(blocks, new FakeCustomItems(), s -> s.getType() == Material.STICK);

        PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK,
            player.getInventory().getItemInMainHand(), block, BlockFace.NORTH, EquipmentSlot.HAND);
        listener.onUse(event);

        assertThat(blocks.stateAt(block)).get().extracting(s -> s.properties().get("woven")).isEqualTo("true");
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(2);
    }
}
