/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.misc;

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

/** PAR-DECO-23: the golden bamboo block has three axis states on the barrier carrier with TFC's models. */
class MiscShapedTest {
    @Test
    @SuppressWarnings("unchecked")
    void goldenBambooBlockHasThreeAxes() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        OutputTree out = new OutputTree();
        assertThat(MiscShapedBlocks.run(tfc, out)).isEqualTo(5);
        Map<String, Object> root = new Yaml().load(new String(out.get(MiscShapedBlocks.OUTPUT), StandardCharsets.UTF_8));
        Map<String, Object> blocks = (Map<String, Object>) root.get("blocks");
        Map<String, Object> block = (Map<String, Object>) blocks.get("tfp:golden_bamboo_block");
        Map<String, Object> settings = (Map<String, Object>) block.get("settings");
        assertThat(settings.get("hardness")).isEqualTo(2.0);
        assertThat(settings.get("resistance")).isEqualTo(2.0);
        assertThat(settings.toString()).contains("minecraft:mineable/axe").contains("bamboo_wood");
        assertThat(block).doesNotContainKey("behavior");
        Map<String, Object> states = (Map<String, Object>) block.get("states");
        Map<String, Object> props = (Map<String, Object>) states.get("properties");
        assertThat(((Map<String, Object>) props.get("axis")).get("type")).isEqualTo("axis");
        assertThat((Map<String, Object>) states.get("variants")).hasSize(3).containsKeys("axis=x", "axis=y", "axis=z");
        Map<String, Object> apps = (Map<String, Object>) states.get("appearances");
        assertThat(apps).hasSize(3);
        Map<String, Object> z = (Map<String, Object>) apps.get("z");
        assertThat(z.get("state")).isEqualTo("minecraft:barrier");
        assertThat(((List<Map<String, Object>>) z.get("entity_renderer")).getFirst().get("item"))
            .isEqualTo("tfp:render/golden_bamboo_block/z");
        Map<String, Object> items = (Map<String, Object>) root.get("items");
        assertThat(items).containsKeys("tfp:golden_bamboo_block", "tfp:render/golden_bamboo_block/x");
        assertThat(out.contains(MiscCubes.RP + "models/block/golden_bamboo_y.json")).isTrue();
        assertThat(new String(out.get(MiscShapedBlocks.LANG_RP + "en_us.json"), StandardCharsets.UTF_8)).contains("block.tfp.golden_bamboo_block");
        assertThat(blocks).hasSize(5);
    }

    private static Map<String, Object> load(String tfcPath, OutputTree[] holder) {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        OutputTree out = new OutputTree();
        MiscShapedBlocks.run(TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT), out);
        holder[0] = out;
        return new Yaml().load(new String(out.get(MiscShapedBlocks.OUTPUT), StandardCharsets.UTF_8));
    }

    /** PAR-DECO-30: the palm mosaic stairs are hitbox-only on the stone brick stairs twin with the stairs behaviour. */
    @Test
    @SuppressWarnings("unchecked")
    void palmMosaicStairs() {
        OutputTree[] o = new OutputTree[1];
        Map<String, Object> blocks = (Map<String, Object>) load("", o).get("blocks");
        Map<String, Object> block = (Map<String, Object>) blocks.get("tfp:wood/planks/palm_mosaic_stairs");
        assertThat(((Map<String, Object>) block.get("behavior")).get("type")).isEqualTo("stairs_block");
        Map<String, Object> settings = (Map<String, Object>) block.get("settings");
        assertThat(settings.get("hardness")).isEqualTo(2.0);
        assertThat(settings.get("resistance")).isEqualTo(3.0);
        assertThat(settings.toString()).contains("bamboo_wood").contains("minecraft:mineable/axe");
        Map<String, Object> states = (Map<String, Object>) block.get("states");
        Map<String, Object> props = (Map<String, Object>) states.get("properties");
        assertThat(((Map<String, Object>) props.get("facing")).get("type")).isEqualTo("horizontal_direction");
        assertThat(((Map<String, Object>) props.get("half")).get("type")).isEqualTo("single_block_half");
        assertThat(((Map<String, Object>) props.get("shape")).get("type")).isEqualTo("stairs_shape");
        Map<String, Object> variants = (Map<String, Object>) states.get("variants");
        assertThat(variants).hasSize(80);
        Map<String, Object> apps = (Map<String, Object>) states.get("appearances");
        Map<String, Object> app = (Map<String, Object>) apps.get("facing_north__half_bottom__shape_straight__waterlogged_false");
        assertThat(app.get("state")).isEqualTo("minecraft:stone_brick_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]");
        assertThat(app.get("transparent")).isEqualTo(true);
        Map<String, Object> wet = (Map<String, Object>) variants.get("facing=north,half=bottom,shape=straight,waterlogged=true");
        assertThat(wet.toString()).contains("fluid_state=water");
    }

    /** PAR-DECO-30: the slab drops two when double, the double slab draws the cube on the barrier carrier. */
    @Test
    @SuppressWarnings("unchecked")
    void palmMosaicSlab() {
        OutputTree[] o = new OutputTree[1];
        Map<String, Object> blocks = (Map<String, Object>) load("", o).get("blocks");
        Map<String, Object> block = (Map<String, Object>) blocks.get("tfp:wood/planks/palm_mosaic_slab");
        assertThat(((Map<String, Object>) block.get("behavior")).get("type")).isEqualTo("slab_block");
        assertThat(block.get("loot").toString()).contains("set_count").contains("double");
        Map<String, Object> states = (Map<String, Object>) block.get("states");
        assertThat(((Map<String, Object>) ((Map<String, Object>) states.get("properties")).get("type")).get("type")).isEqualTo("slab_type");
        Map<String, Object> apps = (Map<String, Object>) states.get("appearances");
        assertThat(apps).hasSize(6);
        assertThat(((Map<String, Object>) apps.get("type_double__waterlogged_false")).get("state")).isEqualTo("minecraft:barrier");
        assertThat(((Map<String, Object>) apps.get("type_top__waterlogged_false")).get("state"))
            .isEqualTo("minecraft:stone_brick_slab[type=top,waterlogged=false]");
        Map<String, Object> variants = (Map<String, Object>) states.get("variants");
        assertThat(variants.get("type=double,waterlogged=true").toString()).doesNotContain("fluid_state");
        assertThat(variants.get("type=bottom,waterlogged=true").toString()).contains("fluid_state=water");
    }

    /** PAR-DECO-30: tree roots (strength 0.7, mangrove roots sounds, waterloggable) and the light block (level = emission). */
    @Test
    @SuppressWarnings("unchecked")
    void treeRootsAndLight() {
        OutputTree[] o = new OutputTree[1];
        Map<String, Object> blocks = (Map<String, Object>) load("", o).get("blocks");
        Map<String, Object> roots = (Map<String, Object>) blocks.get("tfp:tree_roots");
        Map<String, Object> rs = (Map<String, Object>) roots.get("settings");
        assertThat(rs.get("hardness")).isEqualTo(0.7);
        assertThat(rs.toString()).contains("mangrove_roots");
        Map<String, Object> rv = (Map<String, Object>) ((Map<String, Object>) roots.get("states")).get("variants");
        assertThat(rv).hasSize(2);
        assertThat(rv.get("waterlogged=true").toString()).contains("fluid_state=water");
        Map<String, Object> light = (Map<String, Object>) blocks.get("tfp:light");
        Map<String, Object> ls = (Map<String, Object>) light.get("settings");
        assertThat(ls.get("replaceable")).isEqualTo(true);
        assertThat(((Number) ls.get("hardness")).doubleValue()).isEqualTo(-1.0);
        Map<String, Object> lv = (Map<String, Object>) ((Map<String, Object>) light.get("states")).get("variants");
        assertThat(lv).hasSize(32);
        assertThat(lv.get("level=0,waterlogged=false").toString()).contains("luminance=0");
        assertThat(lv.get("level=15,waterlogged=true").toString()).contains("luminance=15").contains("fluid_state=water");
        assertThat(light).doesNotContainKey("loot");
    }
}
