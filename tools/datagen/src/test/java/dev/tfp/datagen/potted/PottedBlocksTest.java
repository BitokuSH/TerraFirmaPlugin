/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.potted;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-DECO-13: potted plants and krummholz on the real TFC checkout. */
class PottedBlocksTest {
    private static TfcCheckout tfc() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        return TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyPottedPlantAndTheFiveKrummholzAreBlocks() {
        TfcCheckout tfc = tfc();
        List<String> plants = PottedBlocks.plants(tfc);
        // 98 potted blockstates, 12 of them saplings (fruit trees and banana: their own families); the rest are plants and krummholz
        assertThat(plants).contains("allium", "pine_krummholz", "aspen_krummholz").doesNotContain("cherry_sapling");
        OutputTree out = new OutputTree();
        int blocks = PottedBlocks.run(tfc, out);
        assertThat(blocks).isEqualTo(plants.size() + 5);
        Map<String, Object> root = new Yaml().load(new String(out.get(PottedBlocks.OUTPUT), StandardCharsets.UTF_8));
        Map<String, Object> all = (Map<String, Object>) root.get("blocks");
        Map<String, Object> pot = (Map<String, Object>) all.get("tfp:plant/potted/allium");
        Map<String, Object> settings = (Map<String, Object>) pot.get("settings");
        assertThat(settings.get("hardness")).isEqualTo(0.0);
        assertThat(settings).doesNotContainKey("tags");
        Map<String, Object> krum = (Map<String, Object>) all.get("tfp:plant/pine_krummholz");
        Map<String, Object> states = (Map<String, Object>) krum.get("states");
        assertThat((Map<String, Object>) states.get("variants")).hasSize(8);
        assertThat((Map<String, Object>) states.get("appearances")).hasSize(8).containsKeys("000", "111");
        assertThat(((Map<String, Object>) krum.get("settings")).get("hardness")).isEqualTo(8.0);
        assertThat(((Map<String, Object>) krum.get("settings")).toString()).contains("minecraft:mineable/axe");
        Map<String, Object> items = (Map<String, Object>) root.get("items");
        assertThat(items).containsKey("tfp:plant/pine_krummholz").doesNotContainKey("tfp:plant/potted/allium");
        assertThat(out.contains("data/tfp/loot_table/blocks/plant/pine_krummholz.json")).isTrue();
        assertThat(out.contains("data/tfp/loot_table/blocks/plant/potted/allium.json")).isTrue();
        assertThat(out.contains(PottedBlocks.RP + "models/block/plant/flowerpot/allium.json")).isTrue();
        assertThat(new String(out.get(PottedBlocks.LANG_RP + "en_us.json"), StandardCharsets.UTF_8))
            .contains("block.tfp.plant.potted.allium", "block.tfp.plant.pine_krummholz");
        assertThat(blocks).isEqualTo(all.size());
    }
}
