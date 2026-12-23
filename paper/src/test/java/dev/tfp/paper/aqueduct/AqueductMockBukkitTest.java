/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.aqueduct;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

class AqueductMockBukkitTest extends MockServerTest {
    private static final String ID = "tfp:rock/aqueduct/granite";
    private final FakeCustomBlocks blocks = new FakeCustomBlocks().known(ID);
    private final Deque<Runnable> queue = new ArrayDeque<>();
    private final AqueductListener listener = new AqueductListener(blocks, (block, ticks, task) -> queue.add(task), b -> true);

    private void settle() {
        for (int i = 0; !queue.isEmpty() && i < 1000; i++) {
            queue.poll().run();
        }
    }

    private Map<String, String> state(Block block) {
        return blocks.stateAt(block).orElseThrow().properties();
    }

    private static BlockStateRef dry() {
        return BlockStateRef.of(ID, Map.of("north", "false", "east", "false", "south", "false", "west", "false",
            "facing", "north", "waterlogged", "false"));
    }

    @Test
    void aLineCarriesWaterFromItsSourceAndDriesWhenTheSourceGoes() {
        World world = server.addSimpleWorld("a");
        Block source = world.getBlockAt(0, 70, 0);
        source.setType(Material.WATER);
        Block first = world.getBlockAt(1, 70, 0);
        Block second = world.getBlockAt(2, 70, 0);
        Block third = world.getBlockAt(3, 70, 0);
        for (Block b : new Block[] {first, second, third}) {
            blocks.place(b, dry(), false);
        }

        listener.update(second);
        listener.update(first);
        listener.update(third);
        settle();

        assertThat(state(second)).containsEntry("east", "true").containsEntry("west", "true").containsEntry("north", "false");
        assertThat(state(first)).containsEntry("west", "true").containsEntry("facing", "west").containsEntry("waterlogged", "true");
        assertThat(state(third)).containsEntry("waterlogged", "true").containsEntry("facing", "west");

        source.setType(Material.AIR);
        listener.update(first);
        settle();

        assertThat(state(third)).containsEntry("waterlogged", "false");
    }
}
