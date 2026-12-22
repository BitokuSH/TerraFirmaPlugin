/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.beam;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.hitbox.HitboxAllocation;
import dev.tfp.datagen.hitbox.HitboxDemands;
import dev.tfp.datagen.hitbox.TfcShapes;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-PHYS-04: 40 beam blocks with TFC's connections, strength, drop and look, and 20 support items that place nothing. */
@SuppressWarnings("unchecked")
class BeamBlocksTest {
    private static TfcCheckout tfc;
    private static OutputTree out;
    private static int states;

    @BeforeAll
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        out = new OutputTree();
        states = BeamBlocks.run(tfc, out);
    }

    private static Map<String, Object> section(String wood, String name) {
        String text = new String(out.get(BeamBlocks.CONFIG_DIR + wood + ".yml"), StandardCharsets.UTF_8);
        return (Map<String, Object>) ((Map<String, Object>) new Yaml().load(text)).get(name);
    }

    private static Map<String, Object> map(Object parent, String key) {
        return (Map<String, Object>) ((Map<String, Object>) parent).get(key);
    }

    @Test
    void everyWoodHasBothBeamsWithEveryConnectionState() {
        assertThat(states).isEqualTo(20 * 2 * 16);
        for (String wood : HitboxDemands.BARREL_WOODS) {
            Map<String, Object> blocks = section(wood, "blocks");
            assertThat(blocks).containsOnlyKeys("tfp:wood/vertical_support/" + wood, "tfp:wood/horizontal_support/" + wood);
            for (Object block : blocks.values()) {
                Map<String, Object> st = map(block, "states");
                // the property names paper's BeamBlocks.state writes
                assertThat(map(st, "properties")).containsOnlyKeys("north", "east", "south", "west");
                TreeSet<String> want = new TreeSet<>();
                for (int mask = 0; mask < 16; mask++) {
                    want.add(HitboxDemands.beamAppearance(mask));
                }
                assertThat(want).hasSize(16);
                assertThat(map(st, "variants")).containsOnlyKeys(want);
                assertThat(map(st, "appearances")).containsOnlyKeys(want);
            }
        }
    }

    @Test
    void tfcSettingsAndTheSupportItemAsDropAndPickItem() {
        for (Object block : section("oak", "blocks").values()) {
            assertThat(map(block, "settings")).containsEntry("hardness", 1.0).containsEntry("resistance", 1.0)
                .containsEntry("can_occlude", false).containsEntry("item", "tfp:wood/support/oak")
                .containsEntry("tags", List.of("minecraft:mineable/axe"));
            assertThat(map(block, "loot")).containsEntry("template", "tfp:loot_table/item")
                .containsEntry("arguments", Map.of("loot_item", "tfp:wood/support/oak"));
            assertThat((Map<String, Object>) block).doesNotContainKeys("behavior", "behaviors");
        }
    }

    @Test
    void theLookIsTfcsMultipartOnTheSelectorsCarrier() {
        Map<String, Object> blocks = section("oak", "blocks");
        String northEast = "east=true,north=true,south=false,west=false";
        for (String kind : List.of("vertical", "horizontal")) {
            String id = "tfp:wood/" + kind + "_support/oak";
            Map<String, Object> app = map(map(map(blocks.get(id), "states"), "appearances"), northEast);
            assertThat(app).containsEntry("transparent", true)
                .containsEntry("state", HitboxAllocation.agreed(id, northEast).state());
            // TFC: north y 270, east y 0; a display is a half turn off the block model
            assertThat((List<Object>) app.get("entity_renderer")).containsExactly(
                Map.of("item", "tfp:render/wood/support/oak_" + kind, "rotation", "0,180,0"),
                Map.of("item", "tfp:render/wood/support/oak_connection", "rotation", "0,270,0"),
                Map.of("item", "tfp:render/wood/support/oak_connection", "rotation", "0,180,0"));
        }
    }

    @Test
    void theOutlinesAreTfcsMakeShapes() {
        Map<String, TfcShapes.Row> rows = TfcShapes.load();
        // 6 x 16 x 6 pole, 6 x 6 x 6 beam, arms 6 x 6 x 5 (TFC's north arm runs 5 px and overlaps the middle to z 10)
        assertThat(rows.get(TfcShapes.beamKey(true, 0)).selection().volume()).isEqualTo(6 * 16 * 6);
        assertThat(rows.get(TfcShapes.beamKey(false, 0)).selection().volume()).isEqualTo(6 * 6 * 6);
        assertThat(rows.get(TfcShapes.beamKey(true, 15)).selection().volume()).isEqualTo(6 * 16 * 6 + 4 * 6 * 6 * 5);
        assertThat(rows.get(TfcShapes.beamKey(false, 10)).selection().volume()).isEqualTo(16 * 6 * 6);
        assertThat(rows.get(TfcShapes.beamKey(false, 10)).collision())
            .isEqualTo(rows.get(TfcShapes.beamKey(false, 10)).selection());
    }

    @Test
    void theSupportItemPlacesNothingItselfAndStacksTo32() {
        for (String wood : HitboxDemands.BARREL_WOODS) {
            Map<String, Object> item = map(section(wood, "items"), "tfp:wood/support/" + wood);
            // BeamListener places the beams; a CraftEngine block item would race it
            assertThat(item).containsEntry("template", "tfp:item/simple").doesNotContainKeys("behavior", "behaviors")
                .containsEntry("data", Map.of("max_stack_size", 32));
            assertThat(out.contains(BeamBlocks.RP + "models/item/wood/support/" + wood + ".json")).isTrue();
            assertThat(out.contains(BeamBlocks.RP + "textures/block/wood/sheet/" + wood + ".png")).isTrue();
        }
        JsonObject lang = Json.parse(new String(out.get(BeamBlocks.LANG_RP + "en_us.json"), StandardCharsets.UTF_8), "lang")
            .getAsJsonObject();
        assertThat(lang.get("item.tfp.wood.support.oak").getAsString()).isEqualTo("Oak Support");
        assertThat(lang.size()).isEqualTo(60);
    }
}
