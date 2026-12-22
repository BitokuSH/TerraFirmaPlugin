/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.device;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/**
 * PAR-HEAT-32: vanilla {@code Level.updateNeighbourForOutputSignal} (what {@code setChanged} does in TFC's block entities):
 * the comparators beside a device, directly or behind one solid block, read its signal again. {@link Block#tick()} on a
 * comparator is its {@code refreshOutputState}. Region thread of the device; a neighbour in an unloaded chunk or another
 * region is skipped (it reads the signal at its next update).
 */
final class ComparatorUpdates {
    private static final BlockFace[] HORIZONTAL = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    private ComparatorUpdates() {
    }

    static void signalChanged(Block device) {
        for (BlockFace face : HORIZONTAL) {
            Block next = device.getRelative(face);
            if (!readable(next)) {
                continue;
            }
            if (next.getType() != Material.COMPARATOR) {
                if (!next.getType().isOccluding()) {
                    continue;
                }
                next = next.getRelative(face);
                if (!readable(next) || next.getType() != Material.COMPARATOR) {
                    continue;
                }
            }
            next.tick();
        }
    }

    private static boolean readable(Block block) {
        int cx = block.getX() >> 4;
        int cz = block.getZ() >> 4;
        return block.getWorld().isChunkLoaded(cx, cz) && Bukkit.isOwnedByCurrentRegion(block.getWorld(), cx, cz);
    }
}
