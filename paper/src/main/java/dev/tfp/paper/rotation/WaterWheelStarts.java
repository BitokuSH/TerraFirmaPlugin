/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/rotation/WaterWheelBlockEntity.java @ c3b4d9536
 *       (onLoadAdditional: ADD_SOURCE as soon as the block entity loads, with the saved speed)
 */
package dev.tfp.paper.rotation;

import dev.tfp.core.world.BlockPos;
import dev.tfp.core.waterwheel.WaterWheelSample;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import dev.tfp.paper.waterwheel.WaterWheelBlocks;
import dev.tfp.paper.waterwheel.WaterWheelChunkIndex;
import dev.tfp.paper.waterwheel.WaterWheelNetwork;
import java.util.Objects;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * PAR-MECH-29: puts a water wheel into the network with its stored speed as soon as it is placed or its chunk loads. The water
 * wheel service first reports a wheel at its first sample, 40 ticks later; until then the wheel would not be drawn (its look is
 * the spinning display only). The service's reports then only change the speed, and its stop removes the wheel.
 */
public final class WaterWheelStarts implements Listener {
    /** After the wheel's device wrote the player's axis (one tick after the placement). */
    static final long PLACED_DELAY = 2L;

    private final Scheduler scheduler;
    private final CustomBlocks blocks;
    private final DeviceService devices;
    private final WaterWheelChunkIndex index;
    private final WaterWheelNetwork network;

    public WaterWheelStarts(Scheduler scheduler, CustomBlocks blocks, DeviceService devices, WaterWheelChunkIndex index,
            WaterWheelNetwork network) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.index = Objects.requireNonNull(index, "index");
        this.network = Objects.requireNonNull(network, "network");
    }

    /** Reports the wheel at {@code block}, if there is one. Region thread. */
    void start(Block block) {
        blocks.stateAt(block).flatMap(WaterWheelBlocks::axis).ifPresent(axis -> {
            float speed = devices.inspect(block).flatMap(DeviceService.Inspection::record)
                .map(r -> r.state() instanceof WaterWheelSample s ? s.speed() : 0f).orElse(0f);
            network.source(block.getWorld().getUID(), RotationDevices.pos(block), axis, speed);
        });
    }

    /** The listed wheels of a loaded chunk. Region thread of the chunk. */
    public void chunkLoaded(Chunk chunk) {
        for (BlockPos pos : index.positions(chunk)) {
            start(chunk.getWorld().getBlockAt(pos.x(), pos.y(), pos.z()));
        }
    }

    /** The wheels of the chunks loaded before this module enabled, each on its region thread. Any thread. */
    public void addLoaded(World world) {
        for (Chunk chunk : world.getLoadedChunks()) {
            int cx = chunk.getX();
            int cz = chunk.getZ();
            scheduler.region(world, cx, cz, () -> {
                if (world.isChunkLoaded(cx, cz)) {
                    chunkLoaded(world.getChunkAt(cx, cz));
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        World world = block.getWorld();
        int cx = block.getX() >> 4;
        int cz = block.getZ() >> 4;
        scheduler.regionDelayed(world, cx, cz, PLACED_DELAY, () -> {
            if (world.isChunkLoaded(cx, cz)) {
                start(block);
            }
        });
    }
}
