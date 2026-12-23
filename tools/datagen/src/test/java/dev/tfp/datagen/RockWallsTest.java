/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.hitbox.HitboxDemands;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** PAR-DECO-22: rock walls, aqueducts and rope anchors against the real TFC checkout. */
@SuppressWarnings("unchecked")
class RockWallsTest {
    @Test
    void everyRockHasSevenWallsAnAqueductAndARopeAnchor() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();

        assertThat(RockWalls.available(tfc)).isTrue();
        assertThat(RockWalls.run(tfc, out)).isEqualTo(147 * 32 + 21 * RockWalls.AQUEDUCT_STATES + 21 * RockWalls.ANCHOR_STATES);
        assertThat(HitboxDemands.wallIds()).hasSize(147);

        String file = RockWalls.CONFIG_DIR + "granite.yml";
        Map<String, Object> root = (Map<String, Object>) CeYamlCheck.parse(
            new String(out.get(file), StandardCharsets.UTF_8), file);
        Map<String, Object> blocks = (Map<String, Object>) root.get("blocks");
        assertThat(blocks).hasSize(9).containsKeys("tfp:rock/cobble/granite_wall", "tfp:rock/aqueduct/granite",
            "tfp:rock/rope_anchor/granite");
        assertThat((Map<String, Object>) root.get("items")).containsKey("tfp:rock/cobble/granite_wall")
            .doesNotContainKey("tfp:rock/rope_anchor/granite");
        Map<String, Object> wall = (Map<String, Object>) blocks.get("tfp:rock/cobble/granite_wall");
        Map<String, Object> settings = (Map<String, Object>) wall.get("settings");
        assertThat(settings.get("hardness")).isEqualTo(1.5);
        assertThat(settings.get("resistance")).isEqualTo(10.0);
        Map<String, Object> apps = (Map<String, Object>) ((Map<String, Object>) wall.get("states")).get("appearances");
        assertThat(apps).hasSize(32);
    }
}
