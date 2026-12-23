/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.neighbour;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.pipeline.CommitBudget;
import dev.tfp.paper.pipeline.RegionExecutor;
import dev.tfp.paper.powerloom.PowerLoomSupport;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** PAR-INFRA-68: a block a support rule turns into air drops its loot, as TFC's {@code updateOrDestroy}. */
class RuleRemovalDropMockBukkitTest extends MockServerTest {
    private static final String LOOM = "tfp:power_loom";

    private final Deque<Runnable> regionTasks = new ArrayDeque<>();
    private final List<Block> rolled = new ArrayList<>();
    private final FakeCustomBlocks custom = new FakeCustomBlocks().known(LOOM);
    private NeighbourService service;
    private WorldMock world;
    private Block loom;
    private Block floor;

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("drops");
        RegionExecutor queue = new RegionExecutor() {
            @Override
            public void run(int chunkX, int chunkZ, Runnable task) {
                regionTasks.add(task);
            }

            @Override
            public void runNextTick(int chunkX, int chunkZ, Runnable task) {
                regionTasks.add(task);
            }

            @Override
            public boolean isOwner(int chunkX, int chunkZ) {
                return true;
            }
        };
        // the loot of the loom block; MockBukkit knows no CraftEngine loot, so it is injected
        service = new NeighbourService(w -> queue, custom, Runnable::run, new CommitBudget(1_000_000, System::nanoTime),
            block -> {
                rolled.add(block);
                return List.of(new ItemStack(Material.LOOM));
            });
        service.register(new PowerLoomSupport(id -> id.equals("minecraft:stone")));
        loom = world.getBlockAt(1, 65, 1);
        floor = world.getBlockAt(1, 64, 1);
        floor.setType(Material.STONE);
        custom.place(loom, BlockStateRef.of(LOOM), false);
    }

    private void settle() {
        world.getChunkAt(0, 0).load();
        service.runner(world).requestAround(NeighbourService.pos(loom));
        for (int i = 0; i < 100 && !regionTasks.isEmpty(); i++) {
            regionTasks.poll().run();
        }
    }

    private List<Material> items() {
        return world.getEntitiesByClass(Item.class).stream().map(i -> i.getItemStack().getType()).toList();
    }

    @Test
    void aSupportedBlockKeepsItsPlaceAndDropsNothing() {
        settle();
        assertThat(rolled).isEmpty();
        assertThat(items()).isEmpty();
    }

    @Test
    void removingTheSupportDropsTheBlockOnce() {
        floor.setType(Material.AIR);
        settle();
        assertThat(rolled).containsExactly(loom);
        assertThat(items()).containsExactly(Material.LOOM);
    }

    @Test
    void theWriteOnlyFormDropsNothing() {
        new WorldBlocks(world, custom).write(NeighbourService.pos(floor), BlockStateRef.of("minecraft:air"));
        assertThat(floor.getType()).isEqualTo(Material.AIR);
        assertThat(items()).isEmpty();
    }
}
