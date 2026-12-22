/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.sign;

import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignText;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

/**
 * PAR-DECO-28: the text of the signs as clients see it. A written side is one text display in packets, sent to a viewer when
 * the chunk is sent to them and again when the text changes; a blank side sends nothing. The text itself is in
 * {@link SignTextStore}.
 *
 * <p>Everything runs on the region thread of the chunk except {@link #blockSent}, which the packet layer calls on a netty
 * thread for every block change a client gets: it only looks the position up and asks the region to check the sign, so a sign
 * that goes away without an event ({@code /fill}, water, an explosion) loses its text too.
 */
final class SignTexts implements Listener {
    private record ChunkKey(UUID world, int x, int z) {
        static ChunkKey of(Chunk chunk) {
            return new ChunkKey(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
        }
    }

    record Pos(UUID world, int x, int y, int z) {
        static Pos of(Block block) {
            return new Pos(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    /** A sign with text: ids of the front and back displays, 0 for a blank side. */
    private record Shown(BlockStateRef state, SignText text, int front, int back) {
        int[] ids() {
            return IntStream.of(front, back).filter(id -> id != 0).toArray();
        }
    }

    private final CustomBlocks blocks;
    private final SignTextStore store;
    private final SignTextWire wire;
    private final IntSupplier ids;
    private final Scheduler scheduler;
    private final Function<Chunk, Collection<Player>> viewers;
    /** The written signs of the chunks some player has seen since they were loaded. */
    private final Map<ChunkKey, Map<Integer, Shown>> chunks = new ConcurrentHashMap<>();
    /** The worlds with a shown sign at a position, by {@link #key}; read on netty threads. */
    private final Map<Long, Set<UUID>> positions = new ConcurrentHashMap<>();
    private final Set<Pos> checks = ConcurrentHashMap.newKeySet();

    SignTexts(CustomBlocks blocks, SignTextStore store, SignTextWire wire, IntSupplier ids, Scheduler scheduler,
            Function<Chunk, Collection<Player>> viewers) {
        this.blocks = blocks;
        this.store = store;
        this.wire = wire;
        this.ids = ids;
        this.scheduler = scheduler;
        this.viewers = viewers;
    }

    static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | (y & 0xFFFL);
    }

    SignText get(Block block) {
        return store.get(block);
    }

    /** Stores the text of the sign {@code state} at {@code block} and shows it to everyone who sees the chunk. */
    void put(Block block, BlockStateRef state, SignText text) {
        store.put(block, text);
        show(block, state, text);
    }

    /** Forgets the text of a sign that is gone, or of whatever stood where a new sign was placed. */
    void clear(Block block) {
        store.put(block, SignText.EMPTY);
        hide(block);
    }

    private void show(Block block, BlockStateRef state, SignText text) {
        hide(block);
        Chunk chunk = block.getChunk();
        Shown shown = remember(chunk, block, state, text);
        if (shown != null) {
            viewers.apply(chunk).forEach(viewer -> send(viewer, block, shown));
        }
    }

    private Shown remember(Chunk chunk, Block block, BlockStateRef state, SignText text) {
        if (text.front().isEmpty() && text.back().isEmpty()) {
            return null;
        }
        Shown shown = new Shown(state, text, text.front().isEmpty() ? 0 : ids.getAsInt(),
            text.back().isEmpty() ? 0 : ids.getAsInt());
        chunks.computeIfAbsent(ChunkKey.of(chunk), k -> new ConcurrentHashMap<>()).put(SignTextStore.pack(block), shown);
        positions.computeIfAbsent(key(block.getX(), block.getY(), block.getZ()), k -> ConcurrentHashMap.newKeySet())
            .add(block.getWorld().getUID());
        return shown;
    }

    private void hide(Block block) {
        Chunk chunk = block.getChunk();
        Map<Integer, Shown> signs = chunks.get(ChunkKey.of(chunk));
        Shown old = signs == null ? null : signs.remove(SignTextStore.pack(block));
        if (old != null) {
            forget(block);
            viewers.apply(chunk).forEach(viewer -> wire.remove(viewer, old.ids()));
        }
    }

    private void forget(Block block) {
        positions.computeIfPresent(key(block.getX(), block.getY(), block.getZ()), (k, worlds) -> {
            worlds.remove(block.getWorld().getUID());
            return worlds.isEmpty() ? null : worlds;
        });
    }

    private void send(Player viewer, Block block, Shown shown) {
        SignKind.of(shown.state().id()).ifPresent(kind -> {
            float yaw = kind.yaw(shown.state().properties());
            if (shown.front() != 0) {
                wire.spawn(viewer, shown.front(), block, kind.textPose(yaw, true), shown.text().front());
            }
            if (shown.back() != 0) {
                wire.spawn(viewer, shown.back(), block, kind.textPose(yaw, false), shown.text().back());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkSent(PlayerChunkLoadEvent event) {
        chunkSent(event.getPlayer(), event.getChunk());
    }

    void chunkSent(Player viewer, Chunk chunk) {
        Map<Integer, Shown> signs = chunks.get(ChunkKey.of(chunk));
        if (signs == null) {
            store.all(chunk).forEach((packed, text) -> {
                Block block = SignTextStore.unpack(chunk, packed);
                sign(block).ifPresent(state -> remember(chunk, block, state, text));
            });
            signs = chunks.get(ChunkKey.of(chunk));
        }
        if (signs != null) {
            signs.keySet().forEach(packed -> check(SignTextStore.unpack(chunk, packed)));
            signs.forEach((packed, shown) -> send(viewer, SignTextStore.unpack(chunk, packed), shown));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkGone(PlayerChunkUnloadEvent event) {
        Map<Integer, Shown> signs = chunks.get(ChunkKey.of(event.getChunk()));
        if (signs != null) {
            signs.values().forEach(shown -> wire.remove(event.getPlayer(), shown.ids()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        Map<Integer, Shown> signs = chunks.remove(ChunkKey.of(event.getChunk()));
        if (signs != null) {
            signs.keySet().forEach(packed -> forget(SignTextStore.unpack(event.getChunk(), packed)));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (sign(event.getBlock()).isPresent()) {
            clear(event.getBlock());
        }
    }

    /** Whether any sign shows text. Any thread. */
    boolean showsAny() {
        return !positions.isEmpty();
    }

    /** A client is told of a block change at this position. Netty thread. */
    void blockSent(int x, int y, int z) {
        Set<UUID> worlds = positions.get(key(x, y, z));
        if (worlds == null) {
            return;
        }
        for (UUID id : worlds) {
            Pos pos = new Pos(id, x, y, z);
            World world = Bukkit.getWorld(id);
            if (world != null && checks.add(pos)) {
                scheduler.region(world, x >> 4, z >> 4, () -> {
                    checks.remove(pos);
                    if (world.isChunkLoaded(x >> 4, z >> 4)) {
                        check(world.getBlockAt(x, y, z));
                    }
                });
            }
        }
    }

    /** Shows the text again when the sign turned, hides it when the sign is gone. */
    void check(Block block) {
        Map<Integer, Shown> signs = chunks.get(ChunkKey.of(block.getChunk()));
        Shown shown = signs == null ? null : signs.get(SignTextStore.pack(block));
        if (shown == null) {
            return;
        }
        Optional<BlockStateRef> state = sign(block);
        if (state.isPresent()) {
            if (!state.get().equals(shown.state())) {
                show(block, state.get(), shown.text());
            }
        } else if (block.isEmpty() || block.isLiquid()) {
            clear(block);
        } else {
            hide(block); // perhaps only unreadable during a CraftEngine reload: keep the text; a new sign here clears it
        }
    }

    Optional<BlockStateRef> sign(Block block) {
        return blocks.stateAt(block).filter(state -> SignKind.of(state.id()).isPresent());
    }
}
