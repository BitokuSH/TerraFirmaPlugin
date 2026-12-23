/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.workbench.WorkbenchBlocks;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** PAR-DECO-17: the workbenches against the real TFC checkout. */
@SuppressWarnings("unchecked")
class WorkbenchBlocksTest {
    @Test
    void twentyWorkbenchesAreWritten() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();

        assertThat(WorkbenchBlocks.available(tfc)).isTrue();
        assertThat(WorkbenchBlocks.run(tfc, out)).isEqualTo(20);
        Map<String, Object> root = (Map<String, Object>) CeYamlCheck.parse(
            new String(out.get(WorkbenchBlocks.FILE), StandardCharsets.UTF_8), WorkbenchBlocks.FILE);
        assertThat((Map<String, Object>) root.get("blocks")).hasSize(20).containsKey("tfp:wood/workbench/palm");
        assertThat((Map<String, Object>) root.get("items")).containsKey("tfp:wood/workbench/oak");
        assertThat(out.contains("craftengine/tfp/resourcepack/assets/tfp/models/block/wood/workbench/oak.json")).isTrue();
    }
}
