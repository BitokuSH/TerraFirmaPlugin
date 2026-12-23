/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.firebrick;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * PAR-DECO-16: the fire brick shelf and the fireproof door from the real checkout, and the three full cubes in the generated
 * natural block files, with TFC's strength, sound, tool and drops.
 */
class FireBrickBlocksTest {
    private static TfcCheckout tfc;
    private static OutputTree out;

    @BeforeAll
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        out = new OutputTree();
        assertThat(FireBrickBlocks.run(tfc, out)).isEqualTo(2);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o, String key) {
        return (Map<String, Object>) ((Map<String, Object>) o).get(key);
    }

    private static Map<String, Object> root() {
        return new Yaml().load(new String(out.get(FireBrickBlocks.CONFIG), StandardCharsets.UTF_8));
    }

    @Test
    void theShelfIsADeviceBlockOnTheWoodShelfCarrier() {
        Map<String, Object> shelf = map(map(root(), "blocks"), "tfp:fire_brick_shelf");
        assertThat(shelf.get("template")).isEqualTo("tfp:block/device_rendered");
        Map<String, Object> args = map(shelf, "arguments");
        assertThat(args.get("device_hardness")).isEqualTo(2.5);
        assertThat(args.get("device_resistance")).isEqualTo(2.5);
        assertThat(args.get("device_tool_tag")).isEqualTo("minecraft:mineable/pickaxe");
        assertThat(shelf.get("loot").toString()).contains("tfp:loot_table/self");
        Map<String, Object> apps = map(map(shelf, "states"), "appearances");
        assertThat(apps.keySet()).containsExactlyInAnyOrder("north", "east", "south", "west");
        assertThat(apps.get("east").toString()).contains("oak_trapdoor[facing=east,half=top", "rotation=0,90,0");
    }

    @Test
    @SuppressWarnings("unchecked")
    void theDoorHasVanillaDoorStatesCopperSoundsAndDropsItsLowerHalf() {
        Map<String, Object> door = map(map(root(), "blocks"), "tfp:fireproof_door");
        Map<String, Object> settings = map(door, "settings");
        assertThat(settings.get("hardness")).isEqualTo(2.0);
        assertThat(settings.get("resistance")).isEqualTo(6.0);
        assertThat(map(settings, "arguments").get("sound_block_type")).isEqualTo("copper");
        assertThat((List<String>) settings.get("tags")).containsExactly("minecraft:mineable/pickaxe", "minecraft:doors");
        assertThat(settings).doesNotContainKey("correct_tools"); // TFC: no tool needed for the drop
        assertThat(door.get("behavior").toString()).contains("door_block", "block.copper_door.open", "block.copper_door.close");
        assertThat(door.get("loot").toString()).contains("half=lower", "item=tfp:fireproof_door");
        Map<String, Object> states = map(door, "states");
        assertThat(map(states, "variants")).hasSize(64);
        Map<String, Object> apps = map(states, "appearances");
        assertThat(apps.get("facing=north,half=lower,hinge=left,open=false,powered=false").toString())
            .contains("minecraft:oak_door[", "fireproof_door_bottom_left", "rotation=0,270,0");
        Map<String, Object> item = map(map(root(), "items"), "tfp:fireproof_door");
        assertThat(item.get("behavior").toString()).contains("double_high_block_item", "tfp:fireproof_door");
    }

    @Test
    void namesModelsAndTexturesAreCopied() {
        assertThat(out.contains(FireBrickBlocks.RP + "models/block/fire_brick_shelf.json")).isTrue();
        assertThat(out.contains(FireBrickBlocks.RP + "models/item/fireproof_door.json")).isTrue();
        assertThat(out.contains(FireBrickBlocks.RP + "textures/block/fireproof_door_top.png")).isTrue();
        assertThat(new String(out.get(FireBrickBlocks.LANG_RP + "en_us.json"), StandardCharsets.UTF_8))
            .contains("Fire Brick Shelf", "Fireproof Door");
    }

    /** The cubes are written by the asset pipeline: read the committed or freshly generated natural block files. */
    @Test
    void theThreeCubesAreNaturalBlocksWithTfcSettings() throws Exception {
        Path dir = repo().resolve("content/generated/content/craftengine/tfp/configuration/natural");
        Assumptions.assumeTrue(Files.isRegularFile(dir.resolve("reinforced_fire_bricks.yml")), "content not generated");
        cube(dir, "reinforced_fire_bricks", "tfp:settings/natural_stone", 2.0, 6.0, "stone");
        cube(dir, "fire_clay_block", "tfp:settings/natural_shovel", 0.6, 0.6, "gravel");
        Map<String, Object> smooth = cube(dir, "smooth_mud_bricks", "tfp:settings/natural_shovel", 2.6, 2.6, "mud_bricks");
        assertThat(smooth.get("overrides").toString()).contains("#minecraft:shovels", "#tfp:tools/shovel");
    }

    private static Map<String, Object> cube(Path dir, String name, String template, double hardness, double resistance,
            String sound) throws Exception {
        Map<String, Object> root = new Yaml().load(Files.readString(dir.resolve(name + ".yml")));
        Map<String, Object> block = map(map(root, "blocks"), "tfp:" + name);
        Map<String, Object> settings = map(block, "settings");
        assertThat(settings.get("template")).isEqualTo(template);
        Map<String, Object> args = map(settings, "arguments");
        assertThat(args.get("natural_hardness")).isEqualTo(hardness);
        assertThat(args.get("natural_resistance")).isEqualTo(resistance);
        assertThat(args.get("sound_block_type")).isEqualTo(sound);
        if (name.equals("fire_clay_block")) { // four fire clay: a counted table, shipped for the Paper loot runtime
            assertThat(block).doesNotContainKey("loot");
        } else {
            assertThat(block.get("loot").toString()).contains("tfp:loot_table/self");
        }
        assertThat(map(root, "items")).containsKey("tfp:" + name);
        return settings;
    }

    private static Path repo() {
        Path p = Path.of("").toAbsolutePath();
        while (!Files.isRegularFile(p.resolve("settings.gradle.kts"))) {
            p = p.getParent();
        }
        return p;
    }
}
