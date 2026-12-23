/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.misc;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.blockdata.ChunkDataKey;
import dev.tfp.paper.blockdata.ChunkDataStore;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-DECO-35: the light block on MockBukkit with fakes of the CraftEngine adapter and chunk data. */
class LightBlockMockBukkitTest extends MockServerTest {
    static final class MemoryChunks implements ChunkDataStore {
        final Map<String, byte[]> data = new HashMap<>();

        private static String key(Chunk c, ChunkDataKey<?> k) {
            return c.getX() + "," + c.getZ() + "," + k;
        }

        @Override
        public Optional<byte[]> read(Chunk chunk, ChunkDataKey<?> key) {
            return Optional.ofNullable(data.get(key(chunk, key)));
        }

        @Override
        public void write(Chunk chunk, ChunkDataKey<?> key, byte[] bytes) {
            data.put(key(chunk, key), bytes);
        }

        @Override
        public void remove(Chunk chunk, ChunkDataKey<?> key) {
            data.remove(key(chunk, key));
        }

        @Override
        public Set<String> ids(Chunk chunk) {
            return Set.of();
        }
    }

    final FakeCustomBlocks blocks = new FakeCustomBlocks().known("tfp:light");
    final List<Runnable> tasks = new ArrayList<>();
    long now = 100;
    boolean master = true;

    @Test
    void gameMastersCycleTheLevelAndTheLightExpiresLater() {
        var world = server.addSimpleWorld("l");
        world.loadChunk(0, 0);
        var listener = new LightBlockListener(blocks, new LightStore(new MemoryChunks()), p -> master, w -> now, w -> 3,
            () -> 0.0, (b, ticks, task) -> tasks.add(task));
        Block block = world.getBlockAt(1, 70, 1);
        blocks.place(block, new BlockStateRef("tfp:light", new TreeMap<>(Map.of("level", "15", "waterlogged", "false"))), false);
        PlayerMock player = server.addPlayer();

        master = false;
        click(listener, player, block);
        assertThat(blocks.stateAt(block).orElseThrow().properties()).containsEntry("level", "15");
        master = true;
        click(listener, player, block);
        assertThat(blocks.stateAt(block).orElseThrow().properties()).containsEntry("level", "0");

        listener.check(block);
        assertThat(blocks.stateAt(block)).isPresent();
        now += 2000;
        listener.check(block);
        assertThat(blocks.stateAt(block)).isEmpty();
    }

    private void click(LightBlockListener listener, PlayerMock player, Block block) {
        listener.onUse(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, block, BlockFace.UP, EquipmentSlot.HAND));
    }
}
