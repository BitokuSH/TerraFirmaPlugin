/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.tfp.datagen.oreoverlay.OreOverlays;
import dev.tfp.datagen.wood.WoodPlantBlocks;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** PAR-WORLD-10 against the real TFC checkout: 20 woods x 6 block kinds, TFC strengths, one file per wood. */
class WoodBlocksTest {
    @Test
    void twentyWoodsTimesSixKinds() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();
        Report report = new Report();
        AssetPipeline.run(tfc, out, report);
        long wood = report.emittedIds().stream().filter(id -> id.startsWith("wood/")).count();
        assertThat(wood).isEqualTo(20 * 6);
        String oak = new String(out.get(AssetPipeline.CONFIG + "wood/oak.yml"), StandardCharsets.UTF_8);
        assertThat(oak).contains("tfp:wood/log/oak:", "tfp:wood/stripped_wood/oak:", "tfp:wood/planks/oak:",
            "tfp:wood/leaves/oak:", "wood_hardness: 8.0", "wood_hardness: 7.5", "wood_hardness: 1.5", "wood_resistance: 3.0");
        String chestnut = new String(out.get(AssetPipeline.CONFIG + "wood/chestnut.yml"), StandardCharsets.UTF_8);
        assertThat(chestnut).contains("tfp:wood/leaves/chestnut:");
        assertThat(report.emittedIds()).contains("wood/leaves/chestnut"); // the multipart burr state is replaced by the dense leaves
    }

    /** PAR-GATHER-09: branch_direction on the four log kinds, persistent on the leaves, appearances unchanged. */
    @Test
    void logsCarryBranchDirectionAndLeavesPersistent() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();
        AssetPipeline.run(tfc, out, new Report());
        String oak = new String(out.get(AssetPipeline.CONFIG + "wood/oak.yml"), StandardCharsets.UTF_8);
        for (String kind : new String[] {"log", "stripped_log", "wood", "stripped_wood"}) {
            String block = oak.substring(oak.indexOf("  tfp:wood/" + kind + "/oak:"));
            block = block.substring(0, block.indexOf("\n  tfp:", 5) < 0 ? block.length() : block.indexOf("\n  tfp:", 5));
            assertThat(block).as(kind).contains("branch_direction:", "default: none", "- down_north_west", "- trunk_south_east",
                "axis=y:", "axis=x:", "axis=z:");
            assertThat(block).as(kind).doesNotContain("branch_direction=");
        }
        String leaves = oak.substring(oak.indexOf("  tfp:wood/leaves/oak:"), oak.indexOf("\nitems:"));
        assertThat(leaves).contains("persistent:", "type: boolean", "default: false", "persistent=false:", "persistent=true:",
            "template: tfp:visual/wood/leaves/oak");
    }

    /** PAR-WORLD-72: leaves are not occluders for the ore overlay, and their item carries TFC's foliage colour. */
    @Test
    void leavesDoNotOccludeAndTheItemIsTinted() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = Datagen.generate(path, TfcCheckout.PINNED_COMMIT).tree();
        JsonObject occluding = Json.parse(new String(out.get(OreOverlays.OCCLUDING), StandardCharsets.UTF_8),
            OreOverlays.OCCLUDING).getAsJsonObject();
        assertThat(occluding.getAsJsonArray("occluding").asList()).extracting(JsonElement::getAsString)
            .noneMatch(id -> id.startsWith("tfp:wood/leaves/")).contains("tfp:wood/planks/oak");
        int color = WoodPlantBlocks.foliageColor(tfc);
        assertThat(color).isNotEqualTo(0xFFFFFF);
        List<String> woods = WoodPlantBlocks.woods(tfc);
        assertThat(woods).hasSize(20);
        for (String wood : woods) {
            assertThat(occluding.getAsJsonArray("non_occluding").asList()).extracting(JsonElement::getAsString)
                .contains("tfp:wood/leaves/" + wood);
            String yaml = new String(out.get(AssetPipeline.CONFIG + "wood/" + wood + ".yml"), StandardCharsets.UTF_8);
            String item = yaml.substring(yaml.indexOf("\nitems:"));
            item = item.substring(item.indexOf("  tfp:wood/leaves/" + wood + ":"));
            assertThat(item).as(wood).containsPattern("path: tfp:item/wood/leaves/" + wood
                + "\\s+tints:\\s+- type: minecraft:constant\\s+value: " + color);
        }
    }
}
