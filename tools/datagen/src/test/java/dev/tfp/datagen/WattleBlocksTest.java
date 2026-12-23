/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.building.WattleBlocks;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** PAR-DECO-40: wattle and daub against the real TFC checkout. */
@SuppressWarnings("unchecked")
class WattleBlocksTest {
    @Test
    void theFrameAndTheSeventeenFilledWattlesAreWritten() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();

        assertThat(WattleBlocks.available(tfc)).isTrue();
        assertThat(WattleBlocks.run(tfc, out)).isEqualTo(64 + 17 * 16);
        Map<String, Object> root = (Map<String, Object>) CeYamlCheck.parse(
            new String(out.get(WattleBlocks.FILE), StandardCharsets.UTF_8), WattleBlocks.FILE);
        Map<String, Object> blocks = (Map<String, Object>) root.get("blocks");
        assertThat(blocks).hasSize(18).containsKeys("tfp:wattle", "tfp:wattle/unstained", "tfp:wattle/red");
        Map<String, Object> frame = (Map<String, Object>) blocks.get("tfp:wattle");
        assertThat((List<Object>) ((Map<String, Object>) frame.get("loot")).get("pools")).hasSize(5);
        Map<String, Object> apps = (Map<String, Object>) ((Map<String, Object>) frame.get("states")).get("appearances");
        assertThat(apps).hasSize(64);
    }
}
