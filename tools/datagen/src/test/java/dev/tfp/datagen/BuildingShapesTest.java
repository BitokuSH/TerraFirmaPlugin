/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.building.BuildingShapes;
import dev.tfp.datagen.hitbox.HitboxDemands;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** PAR-DECO-18 and PAR-DECO-19: sandstone, alabaster and mud brick shapes and calcite against the real TFC checkout. */
@SuppressWarnings("unchecked")
class BuildingShapesTest {
    @Test
    void everyShapeAndTheCalciteSpikeAreWritten() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();

        assertThat(BuildingShapes.available(tfc)).isTrue();
        // 63 sandstone, 96 alabaster and 24 mud brick shapes: a third each of slabs (6), stairs (80) and walls (32 states)
        assertThat(BuildingShapes.run(tfc, out)).isEqualTo((63 + 96 + 24) / 3 * (6 + 80 + 32) + 4);
        assertThat(HitboxDemands.sandstoneShapes("raw")).hasSize(21);
        assertThat(HitboxDemands.alabasterShapes()).hasSize(96);
        assertThat(HitboxDemands.mudBrickShapes()).hasSize(24);

        assertThat(blocks(out, BuildingShapes.SANDSTONE_DIR + "cut.yml")).hasSize(21)
            .containsKeys("tfp:cut_sandstone/pink_wall", "tfp:cut_sandstone/black_stairs");
        assertThat(blocks(out, BuildingShapes.BUILDING_DIR + "mud_bricks.yml")).hasSize(24)
            .containsKey("tfp:mud_bricks/loam_slab".replace("loam", "podzol"));
        assertThat(blocks(out, BuildingShapes.SANDSTONE_DIR + "calcite.yml")).containsOnlyKeys("tfp:calcite");
    }

    private static Map<String, Object> blocks(OutputTree out, String file) {
        Map<String, Object> root = (Map<String, Object>) CeYamlCheck.parse(
            new String(out.get(file), StandardCharsets.UTF_8), file);
        return (Map<String, Object>) root.get("blocks");
    }
}
