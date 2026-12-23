/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.visuals.VisualDemand;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class AssetPipelineTest {
    /** PAR-DECO-20: every model a wood CE block names is in the pack. */
    @Test
    void everyModelAWoodBlockNamesIsWritten() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        OutputTree out = new OutputTree();
        List<VisualDemand> demand = AssetPipeline.run(TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT), out, new Report());

        List<String> missing = new ArrayList<>();
        for (VisualDemand d : demand) {
            if (d.blockId().startsWith("wood/")) {
                d.models().stream().map(CeBlockStates.ModelRef::path).filter(p -> p.startsWith("tfp:"))
                    .filter(p -> !out.contains("craftengine/tfp/resourcepack/assets/tfp/models/" + p.substring(4) + ".json"))
                    .forEach(missing::add);
            }
        }
        assertThat(missing).isEmpty();
        assertThat(out.contains("craftengine/tfp/resourcepack/assets/tfp/models/block/wood/log/oak.json")).isTrue();
    }
}
