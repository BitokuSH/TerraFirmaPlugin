/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.worldgen;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.worldgen.volcano.VolcanicBlock;
import dev.tfp.core.worldgen.volcano.VolcanicKind;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

/** PAR-WORLD-67: the surface lake adapter writes only the generating chunk's blocks, inside its heights. */
class SurfaceLakeStepTest {
    @Test
    void onlyThisChunkIsWritten() {
        final List<VolcanicBlock> blocks = List.of(
            new VolcanicBlock(3, 70, 4, VolcanicKind.WATER, -1, null),      // inside chunk (0, 0)
            new VolcanicBlock(-1, 70, 4, VolcanicKind.WATER, -1, null),     // west neighbour
            new VolcanicBlock(16, 70, 4, VolcanicKind.WATER, -1, null),     // east neighbour
            new VolcanicBlock(3, 70, 20, VolcanicKind.WATER, -1, null),     // south neighbour
            new VolcanicBlock(5, 70, 6, VolcanicKind.DIRT, -1, null),       // inside: dirt under a grass floor
            new VolcanicBlock(5, -64, 6, VolcanicKind.WATER, -1, null));    // at the bottom of the world: skipped
        final List<String> written = new ArrayList<>();
        final int n = SurfaceLakeStep.write(blocks, 0, 0, -64, 320, new VolcanicFeatureBlocks.Target() {
            @Override
            public Material type(int localX, int y, int localZ) {
                return Material.AIR;
            }

            @Override
            public void place(int localX, int y, int localZ, VolcanicBlock block) {
                written.add(localX + "," + y + "," + localZ + ":" + block.kind());
            }
        });
        assertThat(n).isEqualTo(2);
        assertThat(written).containsExactly("3,70,4:WATER", "5,70,6:DIRT");
    }
}
