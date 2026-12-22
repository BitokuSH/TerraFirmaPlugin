/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.chisel;

import dev.tfp.paper.scheduler.Scheduler;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import org.bukkit.block.Block;

/**
 * Sends a chunk's light again after a full block became a slab or stairs. A slab or stair is drawn by an item display, which
 * takes the light at its block; a client keeps the 0 of the full block there until the next light update, so the new shape is
 * black (seen on Paper 1.21.11, the same stale light as a burnt-out torch's, PAR-HEAT-28).
 *
 * <p>The server's light engine works off the tick thread, so the position is read every {@link #POLL_TICKS} until it has light;
 * then the chunk is sent once. A position still dark after {@link #MAX_TICKS} is in a dark place and needs nothing.
 *
 * <p>Threads: called, and works, on the thread that owns the block.
 */
final class ChiselRelight {
    static final long POLL_TICKS = 5;
    static final long MAX_TICKS = 100;

    private final Scheduler scheduler;
    private final ToIntFunction<Block> light;
    private final Consumer<Block> resend;

    ChiselRelight(Scheduler scheduler) {
        this(scheduler, Block::getLightLevel, b -> b.getWorld().refreshChunk(b.getX() >> 4, b.getZ() >> 4));
    }

    /**
     * @param light  the server's light at a block
     * @param resend sends the block's chunk to the players who see it
     */
    ChiselRelight(Scheduler scheduler, ToIntFunction<Block> light, Consumer<Block> resend) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.light = Objects.requireNonNull(light, "light");
        this.resend = Objects.requireNonNull(resend, "resend");
    }

    void after(Block block) {
        poll(block, POLL_TICKS);
    }

    private void poll(Block block, long waited) {
        scheduler.regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, POLL_TICKS, () -> {
            if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                return;
            }
            if (light.applyAsInt(block) > 0) {
                resend.accept(block);
            } else if (waited < MAX_TICKS) {
                poll(block, waited + POLL_TICKS);
            }
        });
    }
}
