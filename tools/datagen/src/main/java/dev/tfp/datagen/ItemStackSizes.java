/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/component/TFCComponents.java @ c3b4d9536
 * (onModifyDefaultComponentsAfterResourceReload), and common/component/size/{ItemSizeManager,IItemSize}.java
 */
package dev.tfp.datagen;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * PAR-SURV-18: gives every generated CE item without a stack size the one TFC would give it. TFC rewrites the
 * {@code max_stack_size} of every item to its {@code item_size} weight unless the item already stacks to 1, so this is
 * one pass over the finished configuration instead of a rule in every generator. An item that sets its own
 * {@code max_stack_size}, directly or through its template, is left alone; so is a durability item.
 */
final class ItemStackSizes {
    private static final String CONFIG = AssetPipeline.CONFIG;
    /** Templates that set {@code max_stack_size: 1} themselves. */
    private static final Set<String> SINGLE_TEMPLATES = Set.of("tfp:item/tool", "tfp:item/weapon",
        "tfp:item/javelin", "tfp:item/shears", "tfp:item/armor", "tfp:item/horse_armor");
    /** Templates of the display-only items an {@code item_display} shows; no player holds them. */
    private static final Set<String> DISPLAY_TEMPLATES = Set.of("tfp:item/render", "tfp:item/ore_overlay");
    /** The templates for held items, with their material. */
    private static final Map<String, String> TEMPLATE_MATERIALS = Map.of("tfp:item/block_item", "paper",
        "tfp:item/ore_block_item", "paper", "tfp:item/simple", "paper", "tfp:item/food", "apple",
        "tfp:item/arrow", "arrow");
    /** The base materials of an item that sets no size; vanilla stacks each to 64. */
    private static final Set<String> STACKS_TO_64 = Set.of("paper", "apple", "arrow");
    private static final int VANILLA_STACK = 64;

    private ItemStackSizes() {
    }

    static void run(TfcCheckout tfc, OutputTree out, Report report) {
        AssetPipeline.ItemSizes sizes = new AssetPipeline.ItemSizes(tfc);
        for (String path : out.files().keySet()) {
            if (!path.startsWith(CONFIG) || !path.endsWith(".yml") || path.startsWith(CONFIG + "templates/")) {
                continue;
            }
            String text = new String(out.get(path), StandardCharsets.UTF_8);
            Map<String, Object> root = read(text);
            int changed = 0;
            for (Map.Entry<String, Object> section : root.entrySet()) {
                if (!section.getKey().equals("items") && !section.getKey().startsWith("items#")) {
                    continue;
                }
                for (Map.Entry<String, Object> item : map(section.getValue()).entrySet()) {
                    changed += apply(tfc, sizes, item.getKey(), map(item.getValue())) ? 1 : 0;
                }
            }
            if (changed > 0) {
                out.replace(path, Yaml.write(header(text), root).getBytes(StandardCharsets.UTF_8));
                for (int i = 0; i < changed; i++) {
                    report.count("stack_sizes_from_item_size");
                }
            }
        }
    }

    /** Sets the entry's {@code data.max_stack_size} when TFC's size differs from the material's. */
    private static boolean apply(TfcCheckout tfc, AssetPipeline.ItemSizes sizes, String id, Map<String, Object> entry) {
        String template = (String) entry.get("template");
        Map<String, Object> data = entry.containsKey("data") ? map(entry.get("data")) : new LinkedHashMap<>();
        if (data.containsKey("max_stack_size") || data.containsKey("max_damage")
            || template != null && (SINGLE_TEMPLATES.contains(template) || DISPLAY_TEMPLATES.contains(template))) {
            return false;
        }
        if (template != null && !TEMPLATE_MATERIALS.containsKey(template)) {
            throw new DatagenException(id + ": template " + template + " has no stack size rule in ItemStackSizes");
        }
        String material = entry.containsKey("material") ? (String) entry.get("material") : TEMPLATE_MATERIALS.get(template);
        if (!STACKS_TO_64.contains(material)) {
            throw new DatagenException(id + ": material " + material + " has no stack size rule in ItemStackSizes");
        }
        int stack = stackSize(tfc, sizes, id, template, entry.get("behavior"));
        if (stack == VANILLA_STACK) {
            return false;
        }
        data.put("max_stack_size", stack);
        entry.put("data", data);
        return true;
    }

    /**
     * {@code ItemSizeManager.get}: a block that is an {@code IItemSize} answers itself (heavy while unsealed or empty;
     * the filled stacks are resized at runtime), then the first matching definition, then the default of the item's
     * class. Tools, buckets and armour never get here: they set their size or durability.
     */
    private static int stackSize(TfcCheckout tfc, AssetPipeline.ItemSizes sizes, String id, String template,
        Object behavior) {
        String path = id.substring(id.indexOf(':') + 1);
        if (isDevice(path)) {
            return AssetPipeline.ItemSizes.WEIGHT_STACK.get("heavy");
        }
        boolean blockItem = "tfp:item/block_item".equals(template) || "tfp:item/ore_block_item".equals(template)
            || placesBlock(behavior) || tfc.exists(TfcCheckout.ASSETS + "blockstates/" + path + ".json");
        return sizes.resolvedStack(Json.FROM_NS + ":" + path, blockItem).orElse(VANILLA_STACK);
    }

    /** TFC's {@code SealableDeviceBlock} (barrels, large vessels, the powderkeg) and {@code CrucibleBlock}. */
    private static boolean isDevice(String path) {
        return path.startsWith("wood/barrel/") || path.equals("ceramic/large_vessel")
            || path.startsWith("ceramic/large_vessel/") || path.equals("powderkeg") || path.equals("crucible");
    }

    private static boolean placesBlock(Object behavior) {
        List<?> list = behavior instanceof List<?> l ? l : behavior == null ? List.of() : List.of(behavior);
        return list.stream().anyMatch(b -> String.valueOf(map(b).get("type")).endsWith("block_item"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return (Map<String, Object>) o;
    }

    /** The leading comment lines, without their markers. */
    private static String header(String text) {
        List<String> lines = new ArrayList<>();
        for (String line : text.split("\n")) {
            if (!line.startsWith("# ")) {
                break;
            }
            lines.add(line.substring(2));
        }
        return String.join("\n", lines);
    }

    /** Parses a generated file into the types {@link Yaml} writes (decimals as {@link BigDecimal}). */
    static Map<String, Object> read(String text) {
        LoaderOptions options = new LoaderOptions();
        options.setCodePointLimit(Integer.MAX_VALUE);
        Object root = new org.yaml.snakeyaml.Yaml(new SafeConstructor(options)).load(text);
        return map(decimals(root));
    }

    private static Object decimals(Object o) {
        if (o instanceof Map<?, ?> m) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            m.forEach((k, v) -> copy.put(k, decimals(v)));
            return copy;
        }
        if (o instanceof List<?> l) {
            return l.stream().map(ItemStackSizes::decimals).toList();
        }
        return o instanceof Double d ? BigDecimal.valueOf(d) : o;
    }
}
