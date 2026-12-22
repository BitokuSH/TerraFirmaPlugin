/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.bed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ThatchBedRenderTest {
    @Test
    void writesTheTwoDisplayItemsTheirModelsAndTextures() {
        String dir = System.getProperty("tfc.checkout", "/opt/tfc");
        assumeTrue(Files.isDirectory(Path.of(dir)), "no TFC checkout");
        TfcCheckout tfc = TfcCheckout.open(Path.of(dir), TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();

        ThatchBedRender.run(tfc, out);

        String yaml = new String(out.get(ThatchBedRender.OUTPUT), StandardCharsets.UTF_8);
        assertThat(yaml).contains("tfp:render/thatch_bed_head", "tfp:render/thatch_bed_foot", "tfp:block/thatch_bed_head");
        String model = new String(out.get(ThatchBedRender.RP + "models/block/thatch_bed_head.json"), StandardCharsets.UTF_8);
        assertThat(model).contains("tfp:block/thatch_bed/head_top").doesNotContain("tfc:");
        assertThat(out.get(ThatchBedRender.RP + "textures/block/thatch_bed/head_top.png")).isNotEmpty();
        assertThat(out.get(ThatchBedRender.RP + "textures/block/thatch_bed/foot_side.png")).isNotEmpty();
    }
}
