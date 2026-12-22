/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.krummholz;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-DECO-33 on MockBukkit with fakes of the CraftEngine adapter. */
class KrummholzMockBukkitTest extends MockServerTest {
    static final String PINE = "tfp:plant/pine_krummholz";
    final FakeCustomBlocks blocks = new FakeCustomBlocks().known(PINE, "tfp:plant/potted/allium");
    final List<Block> dropped = new ArrayList<>();
    FakeCustomItems items;
    KrummholzListener listener;
    PlayerMock player;
    World world;

    @BeforeEach
    void build() {
        world = server.addSimpleWorld("k");
        items = new FakeCustomItems().define("tfp:plant/allium", n -> new ItemStack(Material.ALLIUM, n));
        listener = new KrummholzListener(blocks, items, b -> b.getType() == Material.STONE, b -> {
            dropped.add(b);
            blocks.remove(b);
        }, (b, task) -> task.run());
        player = server.addPlayer();
    }

    private Block at(int y) {
        return world.getBlockAt(0, y, 0);
    }

    private void put(Block b, boolean tip) {
        blocks.place(b, new BlockStateRef(PINE, new java.util.TreeMap<>(Map.of("tip", "" + tip, "snowy", "false", "bottom", "false"))), false);
    }

    @Test
    void losingTheSupportFellsTheWholeColumn() {
        at(64).setType(Material.AIR);
        put(at(65), false);
        put(at(66), true);

        listener.refresh(at(65));

        assertThat(dropped).containsExactly(at(65), at(66));
    }

    @Test
    void aBlockUnderTheTipLosesItsTipWhenOneIsAdded() {
        at(64).setType(Material.STONE);
        put(at(65), true);
        put(at(66), true);

        listener.refresh(at(65));

        assertThat(blocks.stateAt(at(65)).orElseThrow().properties()).containsEntry("tip", "false").containsEntry("bottom", "true");
    }

    @Test
    void snowCoversItOnceAndAPlantFillsAPot() {
        at(64).setType(Material.STONE);
        put(at(65), true);
        use(at(65), new ItemStack(Material.SNOW, 2));
        assertThat(blocks.stateAt(at(65)).orElseThrow().properties()).containsEntry("snowy", "true");
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(1);

        at(70).setType(Material.FLOWER_POT);
        ItemStack allium = items.create("tfp:plant/allium", 1).orElseThrow();
        player.getInventory().setItemInMainHand(allium);
        listener.onUse(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, allium, at(70), BlockFace.UP, EquipmentSlot.HAND));
        assertThat(blocks.stateAt(at(70)).map(BlockStateRef::id)).contains("tfp:plant/potted/allium");
    }

    private void use(Block block, ItemStack held) {
        player.getInventory().setItemInMainHand(held);
        listener.onUse(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, player.getInventory().getItemInMainHand(),
            block, BlockFace.UP, EquipmentSlot.HAND));
    }
}
