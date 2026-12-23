/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** PAR-SURV-18: every generated CE item stacks as TFC's item_size says. */
class ItemStackSizesTest {
    private static OutputTree out;
    private static final Map<String, Map<String, Object>> ITEMS = new LinkedHashMap<>();

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        out = Datagen.generate(path, TfcCheckout.PINNED_COMMIT).tree();
        out.files().forEach((file, bytes) -> {
            if (file.startsWith(AssetPipeline.CONFIG) && file.endsWith(".yml")) {
                Object items = ItemStackSizes.read(new String(bytes, StandardCharsets.UTF_8)).get("items");
                if (items != null) {
                    ITEMS.putAll((Map<String, Map<String, Object>>) items);
                }
            }
        });
    }

    /** The entry's own size; null when the item takes its material's (64 for paper). */
    private static Object stack(String id) {
        assertThat(ITEMS).containsKey(id);
        Object data = ITEMS.get(id).get("data");
        return data == null ? null : ((Map<?, ?>) data).get("max_stack_size");
    }

    @Test
    void everyAnvilStacksToOne() {
        var anvils = ITEMS.keySet().stream()
            .filter(id -> id.startsWith("tfp:metal/anvil/") || id.startsWith("tfp:rock/anvil/")).toList();
        assertThat(anvils).hasSizeGreaterThanOrEqualTo(16)
            .allSatisfy(id -> assertThat(stack(id)).as(id).isEqualTo(1));
    }

    /** Golden rows from TFC's item_size JSON, ItemSizeManager's defaults and the IItemSize blocks. */
    @Test
    void sampledItemsStackAsInTfc() {
        Map<String, Integer> golden = new LinkedHashMap<>();
        golden.put("tfp:rock/raw/granite", 32); // no definition: BlockItem default, light
        golden.put("tfp:wood/planks/oak", 32);
        golden.put("tfp:wood/chest/oak", 32); // c:chests (NeoForge tag over c:chests/wooden)
        golden.put("tfp:wood/log/oak", 16); // minecraft:logs, medium
        golden.put("tfp:wood/sign/oak", 16);
        golden.put("tfp:metal/ingot/copper", 16);
        golden.put("tfp:wood/door/oak", 4);
        golden.put("tfp:wood/barrel/oak", 4); // SealableDeviceBlock: heavy while unsealed
        golden.put("tfp:ceramic/large_vessel", 4);
        golden.put("tfp:powderkeg", 4);
        golden.put("tfp:crucible", 4); // CrucibleBlock: heavy while empty
        golden.put("tfp:wood/loom/oak", 1);
        golden.put("tfp:bloomery", 1);
        golden.put("tfp:silica_glass_bottle", 16);
        golden.put("tfp:ceramic/jug", 1); // explicit, unchanged
        golden.put("tfp:metal/lamp/copper", 1); // explicit, unchanged
        golden.put("tfp:wooden_bucket", 16); // explicit, unchanged
        golden.put("tfp:rock/anvil/granite", 1);
        golden.put("tfp:rock/bricks/chalk_wall", 32);
        golden.put("tfp:rope", 32);
        golden.put("tfp:firestarter", 1); // durability in TFC, explicit
        golden.put("tfp:pan/empty", null); // plain Item without a definition: 64, the material's
        golden.put("tfp:plant/goldenrod", null); // tfc:plants, very light
        golden.forEach((id, size) -> assertThat(stack(id)).as(id).isEqualTo(size));
    }

    @Test
    void displayItemsAndToolsAreLeftAlone() {
        ITEMS.forEach((id, entry) -> {
            Object template = entry.get("template");
            if ("tfp:item/render".equals(template) || "tfp:item/tool".equals(template)) {
                assertThat(stack(id)).as(id).isNull();
            }
        });
    }

    @Test
    void theRewritingKeepsTheWriterFormat() {
        out.files().forEach((file, bytes) -> {
            String text = new String(bytes, StandardCharsets.UTF_8);
            if (file.equals(AssetPipeline.CONFIG + "drops.yml") || file.equals(AssetPipeline.CONFIG + "metal.yml")) {
                String header = text.lines().filter(l -> l.startsWith("# ")).map(l -> l.substring(2))
                    .collect(java.util.stream.Collectors.joining("\n"));
                assertThat(Yaml.write(header, ItemStackSizes.read(text))).as(file).isEqualTo(text);
            }
        });
    }
}
