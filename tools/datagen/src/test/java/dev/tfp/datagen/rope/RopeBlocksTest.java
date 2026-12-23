/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.rope;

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

/** PAR-DECO-31: the rope blocks on the real checkout. */
class RopeBlocksTest {
    private static TfcCheckout open() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        return TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return (Map<String, Object>) o;
    }

    @Test
    @SuppressWarnings("unchecked")
    void ropesAreClimbableAndTheAnchorShowsItsRope() {
        TfcCheckout tfc = open();
        OutputTree out = new OutputTree();

        assertThat(RopeBlocks.run(tfc, out)).containsExactly("tfp:rope", "tfp:hanging_rope", "tfp:steel_rope_anchor");

        Map<String, Object> root = new Yaml().load(new String(out.get(RopeBlocks.OUTPUT), StandardCharsets.UTF_8));
        Map<String, Object> blocks = map(root.get("blocks"));
        Map<String, Object> hanging = map(blocks.get("tfp:hanging_rope"));
        assertThat((List<Object>) map(hanging.get("settings")).get("tags")).contains("minecraft:climbable", "minecraft:mineable/hoe");
        Map<String, Object> faces = map(map(hanging.get("states")).get("appearances"));
        for (String f : List.of("north", "east", "south", "west")) {
            assertThat(String.valueOf(map(faces.get(f)).get("state"))).as("the client climbs the carrier of " + f)
                .startsWith("minecraft:vine[").contains(f + "=true").contains("up=false");
        }

        Map<String, Object> rope = map(map(blocks.get("tfp:rope")).get("states"));
        assertThat(map(rope.get("variants"))).hasSize(8);
        Map<String, Object> ropeLooks = map(rope.get("appearances"));
        assertThat(map(ropeLooks.get("slope_east")).get("state")).isEqualTo(map(faces.get("east")).get("state"));
        assertThat(String.valueOf(map(ropeLooks.get("flat_east")).get("state"))).doesNotContain("vine");
        assertThat(map(((List<Object>) map(ropeLooks.get("flat_east")).get("entity_renderer")).getFirst()))
            .containsEntry("item", "tfp:render/rope/horizontal_rope").containsEntry("rotation", "0,90,0");

        Map<String, Object> anchor = map(blocks.get("tfp:steel_rope_anchor"));
        assertThat(map(anchor.get("settings"))).containsEntry("require_correct_tools", true)
            .containsEntry("correct_tools", List.of("#minecraft:pickaxes", "#tfp:tools/pickaxe"));
        Map<String, Object> anchorStates = map(anchor.get("states"));
        assertThat(map(anchorStates.get("variants"))).hasSize(16);
        Map<String, Object> anchorLooks = map(anchorStates.get("appearances"));
        assertThat((List<Object>) map(anchorLooks.get("bare")).get("entity_renderer")).hasSize(1);
        assertThat((List<Object>) map(anchorLooks.get("roped_west")).get("entity_renderer")).hasSize(2);

        for (String block : List.of("rope", "hanging_rope", "steel_rope_anchor")) {
            assertThat(map(blocks.get("tfp:" + block))).as("the Paper loot runtime is the only drop source").doesNotContainKey("loot");
            assertThat(new String(out.get("data/tfp/loot_table/blocks/" + block + ".json"), StandardCharsets.UTF_8))
                .contains(block.equals("steel_rope_anchor") ? "tfp:steel_rope_anchor" : "tfp:rope");
        }
        assertThat(map(root.get("items"))).containsKeys("tfp:rope", "tfp:steel_rope_anchor");
        assertThat(out.contains(RopeBlocks.RP + "textures/item/rope.png")).isTrue();
        assertThat(out.contains(RopeBlocks.RP + "models/block/rope_anchor.json")).as("the anchor's parent model").isTrue();
        for (String locale : List.of("en_us", "tr_tr")) {
            assertThat(new String(out.get(RopeBlocks.LANG_RP + locale + ".json"), StandardCharsets.UTF_8))
                .contains("item.tfp.rope", "block.tfp.steel_rope_anchor");
        }
    }
}
