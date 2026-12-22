/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.worldgen;

import dev.tfp.core.worldgen.lake.SurfaceLakes;
import dev.tfp.core.worldgen.volcano.VolcanicBlock;
import dev.tfp.core.worldgen.volcano.VolcanoView;
import java.util.List;

/**
 * PAR-WORLD-67: the surface {@code tfc:flood_fill_lake} of one chunk, the last of the large features. It decides the lake
 * with {@link SurfaceLakes} over the terrain view and writes its water (and the dirt under a grass floor) through
 * {@link VolcanicFeatureBlocks#write}, so only this chunk's blocks are written (NP-WORLD-01: the flood fill reads the chunk
 * and 14 blocks around it, never writes them).
 */
final class SurfaceLakeStep {
    private final SurfaceLakes lakes;

    SurfaceLakeStep(long seed) {
        this.lakes = new SurfaceLakes(seed);
    }

    /** The lake blocks of the chunk (possibly reaching into neighbours; {@link #write} drops those). */
    List<VolcanicBlock> decide(int chunkX, int chunkZ, VolcanoView view) {
        return lakes.place(chunkX, chunkZ, view);
    }

    /** Writes the blocks of the chunk through the target; returns the number written. */
    static int write(List<VolcanicBlock> blocks, int chunkX, int chunkZ, int minY, int maxY, VolcanicFeatureBlocks.Target target) {
        return VolcanicFeatureBlocks.write(blocks, chunkX, chunkZ, minY, maxY, target);
    }
}
