/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.glassblock;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import dev.tfp.core.glass.GlassRecipes;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.hitbox.HitboxAllocation;
import dev.tfp.datagen.hitbox.HitboxDemands;
import dev.tfp.datagen.hitbox.Shape;
import dev.tfp.datagen.hitbox.TfcShapes;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;

/** PAR-PROC-17: the poured, hot and basin glass on the real checkout. */
class GlassBlocksTest {
    private static OutputTree out;
    private static int states;

    @BeforeAll
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc;
        try {
            tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        } catch (RuntimeException e) {
            Assumptions.abort("TFC checkout is not at the pinned commit: " + e.getMessage());
            return;
        }
        assertThat(GlassBlocks.available(tfc)).isTrue();
        out = new OutputTree();
        states = GlassBlocks.run(tfc, out);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> section(String output, String section) {
        LoaderOptions opts = new LoaderOptions();
        opts.setCodePointLimit(Integer.MAX_VALUE);
        Map<String, Object> root = new Yaml(opts).load(new String(out.get(output), StandardCharsets.UTF_8));
        return (Map<String, Object>) root.get(section);
    }

    /** {@code get(m, "a", "b")} is {@code m.a.b}. */
    @SuppressWarnings("unchecked")
    private static Object get(Map<String, Object> m, String... path) {
        Object o = m;
        for (String p : path) {
            o = ((Map<String, Object>) o).get(p);
        }
        return o;
    }

    private static JsonObject json(String path) {
        return Json.parse(new String(out.get(path), StandardCharsets.UTF_8), path).getAsJsonObject();
    }

    @Test
    void everyTablePourResultIsAPouredGlassBlock() {
        assertThat(states).isEqualTo(20);
        Set<String> results = GlassRecipes.ALL.stream().filter(r -> r.operations().getLast().equals("tfc:table_pour"))
            .map(r -> r.result().item().replace("tfc:", "tfp:")).collect(Collectors.toSet());
        assertThat(section(GlassBlocks.POURED_OUTPUT, "blocks").keySet()).containsExactlyInAnyOrderElementsOf(results).hasSize(17);
    }

    @Test
    void pouredGlassHasTfcsSettingsSupportLootAndModel() {
        Map<String, Object> blocks = section(GlassBlocks.POURED_OUTPUT, "blocks");
        HitboxAllocation.Assignment a = HitboxAllocation.agreed("tfp:red_poured_glass", "base");
        for (String c : HitboxDemands.GLASS_COLORS) {
            String id = "tfp:" + c + "poured_glass";
            assertThat(get(blocks, id, "settings", "hardness")).isEqualTo(0.3);
            assertThat(get(blocks, id, "settings", "correct_tools")).isEqualTo(List.of("#tfp:tools/gem_saw"));
            assertThat(get(blocks, id, "settings", "push_reaction")).isEqualTo("destroy");
            assertThat(get(blocks, id, "behavior", "type")).isEqualTo("sturdy_base_block");
            assertThat(get(blocks, id, "loot", "arguments", "loot_item"))
                .isEqualTo("minecraft:" + (c.isEmpty() ? "glass_pane" : c + "stained_glass_pane"));
            assertThat(get(blocks, id, "states", "appearances", "base", "state")).isEqualTo(a.state());
            assertThat(get(blocks, id, "states", "appearances", "base", "transparent")).isEqualTo(true);
            assertThat(json(GlassBlocks.RP + "models/block/" + c + "poured_glass.json").get("parent").getAsString())
                .isEqualTo("tfp:block/template_poured_glass");
            assertThat(out.get(GlassBlocks.RP + "models/item/" + c + "poured_glass.json")).isNotNull();
            assertThat(section(GlassBlocks.POURED_OUTPUT, "items")).containsKeys(id, "tfp:render/" + c + "poured_glass");
        }
    }

    @Test
    void theCoolingBlocksAreDevicesOfLightTenWithoutItemAndLoot() {
        Map<String, Object> blocks = section(GlassBlocks.HOT_OUTPUT, "blocks");
        assertThat(blocks.keySet()).containsExactly("tfp:hot_poured_glass", "tfp:glass_basin");
        for (String id : blocks.keySet()) {
            assertThat(get(blocks, id, "settings", "luminance")).isEqualTo(10);
            assertThat(get(blocks, id, "behavior", "type")).isEqualTo("tfp:device");
            assertThat(get(blocks, id)).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP).doesNotContainKey("loot");
        }
        assertThat(get(blocks, "tfp:hot_poured_glass", "states", "variants", "flat=true", "appearance")).isEqualTo("flat");
        assertThat(get(blocks, "tfp:hot_poured_glass", "states", "appearances", "blob", "transparent")).isEqualTo(true);
        assertThat(section(GlassBlocks.HOT_OUTPUT, "items")).isNull();
    }

    @Test
    void theShapesAreTfcs() {
        assertThat(TfcShapes.load().get("tfc:poured_glass").selection()).isEqualTo(Shape.box(0, 0, 0, 16, 1, 16));
        assertThat(TfcShapes.load().get("tfc:hot_poured_glass[flat=false]").selection()).isEqualTo(Shape.box(4, 0, 4, 12, 8, 12));
    }

    /** The names PaperGlassEffects spawns, and the texture each look has in TFC's renderers. */
    @Test
    void theThreeHotLooksHaveModelsOfTfcsTextures() {
        for (Map.Entry<String, String> e : Map.of("blob", "3", "sheet", "1", "basin", "3").entrySet()) {
            JsonObject definition = json(GlassBlocks.RP + "items/render/glass/" + e.getKey() + ".json");
            assertThat(definition.getAsJsonObject("model").get("model").getAsString())
                .isEqualTo("tfp:item/render/glass/" + e.getKey());
            JsonObject model = json(GlassBlocks.RP + "models/item/render/glass/" + e.getKey() + ".json");
            assertThat(model.getAsJsonObject("textures").get("0").getAsString()).isEqualTo("tfp:block/glass/" + e.getValue());
            assertThat(out.get(GlassBlocks.RP + "textures/block/glass/" + e.getValue() + ".png")).isNotNull();
        }
        assertThat(json(GlassBlocks.LANG_RP + "en_us.json").get("block.tfp.glass_basin").getAsString()).isEqualTo("Glass Basin");
    }
}
