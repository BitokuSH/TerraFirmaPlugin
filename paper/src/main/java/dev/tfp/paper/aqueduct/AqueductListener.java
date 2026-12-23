/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/rock/AqueductBlock.java @ c3b4d9536
 */
package dev.tfp.paper.aqueduct;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;

/**
 * PAR-DECO-39: keeps aqueducts' open sides and water up to date. A placed or broken block and a used bucket schedule the
 * aqueducts next to it after TFC's long delay; a changed aqueduct schedules its neighbours after the short one. Region
 * threads; one pending task per block.
 */
final class AqueductListener implements Listener {
    static final int SHORT_DELAY = 5;
    static final int LONG_DELAY = 20;

    /** Runs a task on the block's region after a delay in ticks. */
    @FunctionalInterface
    interface Later {
        void run(Block block, long ticks, Runnable task);
    }

    private record Spot(UUID world, int x, int y, int z) {
    }

    private final CustomBlocks blocks;
    private final Later later;
    private final Predicate<Block> readable;
    private final Set<Spot> pending = ConcurrentHashMap.newKeySet();

    AqueductListener(CustomBlocks blocks, Later later, Predicate<Block> readable) {
        this.blocks = blocks;
        this.later = later;
        this.readable = readable;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        around(event.getBlockPlaced());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        around(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEmpty(PlayerBucketEmptyEvent event) {
        around(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFill(PlayerBucketFillEvent event) {
        around(event.getBlock());
    }

    private void around(Block block) {
        schedule(block, LONG_DELAY);
        for (BlockFace side : AqueductRules.SIDES) {
            schedule(block.getRelative(side), LONG_DELAY);
        }
    }

    /** Queues one update; whether the block is an aqueduct is read when the task runs, after the change took place. */
    private void schedule(Block block, int ticks) {
        Spot spot = new Spot(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        if (pending.add(spot)) {
            later.run(block, ticks, () -> {
                pending.remove(spot);
                update(block);
            });
        }
    }

    void update(Block block) {
        Optional<BlockStateRef> state = aqueduct(block);
        if (state.isEmpty()) {
            return;
        }
        Optional<BlockStateRef> next = AqueductRules.update(state.get(), side -> neighbour(block.getRelative(side)));
        if (next.isPresent() && blocks.place(block, next.get(), true)) {
            for (BlockFace side : AqueductRules.SIDES) {
                schedule(block.getRelative(side), SHORT_DELAY);
            }
        }
    }

    private Optional<BlockStateRef> aqueduct(Block block) {
        return blocks.stateAt(block).filter(s -> AqueductRules.isAqueduct(s.id()));
    }

    private AqueductRules.Neighbour neighbour(Block block) {
        if (!readable.test(block)) {
            return new AqueductRules.Neighbour(null, false, false);
        }
        Optional<BlockStateRef> aqueduct = aqueduct(block);
        boolean source = aqueduct.isEmpty() && block.getType() == Material.WATER
            && block.getBlockData() instanceof Levelled water && (water.getLevel() == 0 || water.getLevel() >= 8);
        return new AqueductRules.Neighbour(aqueduct.orElse(null), source, true);
    }
}
