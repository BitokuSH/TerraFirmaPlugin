/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (COLORED_POURED_GLASS, POURED_GLASS,
 *       HOT_POURED_GLASS, GLASS_BASIN),
 *       src/main/java/net/dries007/tfc/common/blocks/PouredGlassBlock.java @ c3b4d9536 (canSurvive),
 *       src/main/java/net/dries007/tfc/client/render/blockentity/HotPouredGlassBlockEntityRenderer.java @ c3b4d9536 and
 *       GlassBasinBlockEntityRenderer.java (the hot textures),
 *       src/main/resources/assets/tfc/models/block/template_poured_glass.json, models/{block,item}/*poured_glass.json,
 *       textures/block/glass/{1,3}.png, lang/*.json, src/main/resources/data/tfc/loot_table/blocks/*poured_glass.json @ c3b4d9536
 */
package dev.tfp.datagen.glassblock;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.Yaml;
import dev.tfp.datagen.crop.CropBlocks;
import dev.tfp.datagen.device.DeviceAppearance;
import dev.tfp.datagen.device.DeviceBlockSpec;
import dev.tfp.datagen.device.DeviceLoot;
import dev.tfp.datagen.device.DeviceProperty;
import dev.tfp.datagen.device.DeviceYaml;
import dev.tfp.datagen.hitbox.HitboxAllocation;
import dev.tfp.datagen.hitbox.HitboxDemands;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * PAR-PROC-17: the 17 poured glass blocks ({@code configuration/glassblock/poured_glass.yml}) and the two cooling blocks
 * {@code tfp:hot_poured_glass} and {@code tfp:glass_basin} ({@code configuration/glassblock/hot_glass.yml}).
 *
 * <ul>
 *   <li>Poured glass: TFC's 1 px plate on the carrier the hitbox selector picks, drawn empty, with TFC's model as an item
 *       display; breaks without a floor ({@code sturdy_base_block}); drops the glass pane only to a gem saw.</li>
 *   <li>The cooling blocks carry the {@code tfp:device} behaviour, light 10, no item and no loot. Their look is the plugin's
 *       display ({@code PaperGlassEffects}) of the three models written here: a full cube of {@code glass/3} (the blob) and of
 *       {@code glass/1} (the cooling sheet), which the display scales, and a plane of {@code glass/3} (the basin).</li>
 * </ul>
 */
public final class GlassBlocks {
    static final String PACK = "craftengine/tfp/";
    public static final String POURED_OUTPUT = PACK + "configuration/glassblock/poured_glass.yml";
    public static final String HOT_OUTPUT = PACK + "configuration/glassblock/hot_glass.yml";
    static final String RP = PACK + "resourcepack/assets/" + Json.TO_NS + "/";
    static final String LANG_RP = PACK + "resourcepack/assets/tfp_glassblock/lang/";
    static final String ASSETS = TfcCheckout.ASSETS;
    static final String LANG = ASSETS + "lang/";
    static final String TFC_BLOCKS = "src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java";
    static final String GLASS_SAW = TfcCheckout.GENERATED + "data/tfc/tags/block/mineable/glass_saw.json";
    /** The server block tag of the gem saw's speed (a CraftEngine block gets it here, {@code ToolBlockTags} holds vanilla ones). */
    static final String SAW_BLOCKS = "tfp:mineable/glass_saw";
    /** The item tag that lets the pane drop. */
    static final String SAW_ITEMS = "#tfp:tools/gem_saw";
    /** The half turn every block-model item display needs to match the block. */
    static final String RENDER_ROTATION = "0,180,0";
    static final BigDecimal STRENGTH = new BigDecimal("0.3");
    /** Display models: the name under {@code render/glass/} (the plugin's {@code PaperGlassEffects}) to TFC's texture. */
    static final Map<String, String> HOT_MODELS = new TreeMap<>(Map.of("blob", "glass/3", "sheet", "glass/1", "basin", "glass/3"));

    private GlassBlocks() {
    }

    /** True when the checkout has the poured glass (the small test fixtures do not). */
    public static boolean available(TfcCheckout tfc) {
        return tfc.exists(ASSETS + "models/block/template_poured_glass.json") && tfc.exists(GLASS_SAW);
    }

    /** Writes the entries, models, textures and names. Returns the number of server states (17 + 2 + 1). */
    public static int run(TfcCheckout tfc, OutputTree out) {
        checkSource(tfc);
        Map<String, Object> poured = new LinkedHashMap<>();
        Set<String> copied = new TreeSet<>();
        for (String color : HitboxDemands.GLASS_COLORS) {
            String name = color + "poured_glass";
            CropBlocks.copyModel(tfc, out, Json.FROM_NS + ":block/" + name, copied);
            CropBlocks.copyModel(tfc, out, Json.FROM_NS + ":item/" + name, copied);
            merge(poured, pouredEntry(tfc, name));
        }
        out.put(POURED_OUTPUT, Yaml.write(DeviceYaml.HEADER, poured));
        Map<String, Object> hot = new LinkedHashMap<>();
        merge(hot, hotEntry(hotSpec()));
        merge(hot, hotEntry(basinSpec()));
        out.put(HOT_OUTPUT, Yaml.write(DeviceYaml.HEADER, hot));
        HOT_MODELS.forEach((model, texture) -> hotModel(tfc, out, model, texture));
        writeLang(tfc, out);
        return HitboxDemands.GLASS_COLORS.size() + 3;
    }

    /** The registrations and the tool tag the entries are written from. */
    static void checkSource(TfcCheckout tfc) {
        String blocks = tfc.readString(TFC_BLOCKS);
        String cooling = ".strength(0.3%s).lightLevel(s -> 10).sound(SoundType.GLASS).pushReaction(PushReaction.DESTROY)"
            + ".noOcclusion().noLootTable()";
        for (String needle : List.of(
                "ExtendedProperties.of().pushReaction(PushReaction.DESTROY).strength(0.3F).sound(SoundType.GLASS).noOcclusion().requiresCorrectToolForDrops(), () -> PouredGlassBlock.getStainedGlass(color)",
                "new PouredGlassBlock(ExtendedProperties.of().strength(0.3F).sound(SoundType.GLASS).pushReaction(PushReaction.DESTROY).noOcclusion().requiresCorrectToolForDrops(), () -> Items.GLASS_PANE)",
                "new HotPouredGlassBlock(ExtendedProperties.of()" + cooling.formatted("F"),
                "new GlassBasinBlock(ExtendedProperties.of()" + cooling.formatted("f"))) {
            if (!blocks.contains(needle)) {
                throw new DatagenException(TFC_BLOCKS + " no longer contains \"" + needle + "\": re-check the glass blocks");
            }
        }
        String saw = tfc.readString(GLASS_SAW);
        for (String color : HitboxDemands.GLASS_COLORS) {
            if (!saw.contains("\"" + Json.FROM_NS + ":" + color + "poured_glass\"")) {
                throw new DatagenException(GLASS_SAW + " no longer holds " + color + "poured_glass");
            }
        }
    }

    private static HitboxAllocation.Assignment carrier(String id, String appearance) {
        HitboxAllocation.Assignment a = HitboxAllocation.agreed(id, appearance);
        if (a.mode() != HitboxAllocation.Mode.HITBOX_ONLY) {
            throw new DatagenException(id + "#" + appearance + " got a " + a.mode() + " carrier; the glass is drawn by displays");
        }
        return a;
    }

    private static void hide(DeviceBlockSpec.Builder b, HitboxAllocation.Assignment a) {
        if (a.hideTarget() != null) {
            b.stateMapping(a.state(), a.hideTarget());
        }
    }

    private static Map<String, Object> settings() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("hardness", STRENGTH);
        m.put("resistance", STRENGTH);
        m.put("sounds", sounds());
        m.put("can_occlude", false);
        m.put("is_suffocating", false);
        m.put("is_view_blocking", false);
        m.put("push_reaction", "destroy");
        return m;
    }

    private static Map<String, Object> sounds() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : List.of("break", "step", "place", "hit", "fall")) {
            m.put(k, "minecraft:block.glass." + k);
        }
        return m;
    }

    // ---- poured glass ----------------------------------------------------------------------------------------------------

    static String langKey(String name) {
        return "block." + Json.TO_NS + "." + name;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> pouredEntry(TfcCheckout tfc, String name) {
        String id = Json.TO_NS + ":" + name;
        String app = HitboxDemands.GLASS_APPEARANCE;
        HitboxAllocation.Assignment a = carrier(id, app);
        String render = Json.TO_NS + ":render/" + name;
        DeviceBlockSpec.Builder b = DeviceBlockSpec.builder(id)
            .appearance(DeviceAppearance.rendered(app, DeviceAppearance.Carrier.state(a.state()),
                List.of(DeviceAppearance.Renderer.item(render).rotated(RENDER_ROTATION))))
            .everyState(s -> app, null)
            .loot(DeviceLoot.fromTfc(tfc, name))
            .blockItem(langKey(name))
            .renderItem(render, Json.TO_NS + ":block/" + name);
        hide(b, a);
        Map<String, Object> root = DeviceYaml.literal(b.build());
        Map<String, Object> blocks = (Map<String, Object>) root.get("blocks");
        Map<String, Object> literal = (Map<String, Object>) blocks.get(id);
        Map<String, Object> settings = settings();
        settings.put("tags", List.of(SAW_BLOCKS));
        settings.put("require_correct_tools", true);
        settings.put("correct_tools", List.of(SAW_ITEMS));
        Map<String, Object> sturdy = new LinkedHashMap<>();
        sturdy.put("type", "sturdy_base_block");
        sturdy.put("direction", "down");
        sturdy.put("support_types", List.of("full"));
        Map<String, Object> block = new LinkedHashMap<>();
        block.put("settings", settings);
        block.put("loot", literal.get("loot"));
        block.put("behavior", sturdy);
        block.put("states", singleState((Map<String, Object>) literal.get("states")));
        blocks.put(id, block);
        return root;
    }

    /** A block without properties is single-state in CraftEngine: one appearance, no variant. */
    private static Map<String, Object> singleState(Map<String, Object> states) {
        states.remove("properties");
        states.remove("variants");
        return states;
    }

    // ---- the cooling blocks ----------------------------------------------------------------------------------------------

    static DeviceBlockSpec hotSpec() {
        HitboxAllocation.Assignment blob = carrier(HitboxDemands.HOT_GLASS_ID, HitboxDemands.HOT_GLASS_BLOB);
        HitboxAllocation.Assignment flat = carrier(HitboxDemands.HOT_GLASS_ID, HitboxDemands.HOT_GLASS_FLAT);
        DeviceBlockSpec.Builder b = DeviceBlockSpec.builder(HitboxDemands.HOT_GLASS_ID)
            .property(DeviceProperty.bool("flat", false))
            .appearance(DeviceAppearance.vanilla(HitboxDemands.HOT_GLASS_BLOB, DeviceAppearance.Carrier.state(blob.state())))
            .appearance(DeviceAppearance.vanilla(HitboxDemands.HOT_GLASS_FLAT, DeviceAppearance.Carrier.state(flat.state())))
            .everyState(s -> s.get("flat").equals("true") ? HitboxDemands.HOT_GLASS_FLAT : HitboxDemands.HOT_GLASS_BLOB, null)
            .deviceBehaviour();
        hide(b, blob);
        hide(b, flat);
        return b.build();
    }

    static DeviceBlockSpec basinSpec() {
        HitboxAllocation.Assignment a = carrier(HitboxDemands.GLASS_BASIN_ID, HitboxDemands.GLASS_APPEARANCE);
        DeviceBlockSpec.Builder b = DeviceBlockSpec.builder(HitboxDemands.GLASS_BASIN_ID)
            .appearance(DeviceAppearance.vanilla(HitboxDemands.GLASS_APPEARANCE, DeviceAppearance.Carrier.state(a.state())))
            .everyState(s -> HitboxDemands.GLASS_APPEARANCE, null)
            .deviceBehaviour();
        hide(b, a);
        return b.build();
    }

    /** The literal entry with TFC's settings first and the carriers drawn empty (the look is the plugin's display). */
    @SuppressWarnings("unchecked")
    static Map<String, Object> hotEntry(DeviceBlockSpec spec) {
        Map<String, Object> root = DeviceYaml.literal(spec);
        Map<String, Object> blocks = (Map<String, Object>) root.get("blocks");
        Map<String, Object> literal = (Map<String, Object>) blocks.get(spec.id());
        Map<String, Object> states = (Map<String, Object>) literal.get("states");
        ((Map<String, Object>) states.get("appearances")).values().forEach(a -> ((Map<String, Object>) a).put("transparent", true));
        if (spec.properties().isEmpty()) {
            singleState(states);
        }
        Map<String, Object> settings = settings();
        settings.put("luminance", HitboxDemands.HOT_GLASS_LIGHT);
        Map<String, Object> block = new LinkedHashMap<>();
        block.put("settings", settings);
        block.putAll(literal);
        blocks.put(spec.id(), block);
        return root;
    }

    /** The item definition and model of one hot look; the display's FIXED transform is the identity. */
    static void hotModel(TfcCheckout tfc, OutputTree out, String name, String texture) {
        String png = ASSETS + "textures/block/" + texture + ".png";
        if (!tfc.exists(png)) {
            throw new DatagenException("missing hot glass texture " + png);
        }
        out.put(RP + "textures/block/" + texture + ".png", tfc.read(png));
        JsonObject textures = new JsonObject();
        textures.addProperty("0", Json.TO_NS + ":block/" + texture);
        textures.addProperty("particle", Json.TO_NS + ":block/" + texture);
        boolean plane = name.equals("basin");
        JsonObject faces = new JsonObject();
        for (String f : plane ? List.of("up", "down") : List.of("north", "south", "east", "west", "up", "down")) {
            JsonObject face = new JsonObject();
            face.add("uv", numbers(0, 0, 16, 16));
            face.addProperty("texture", "#0");
            faces.add(f, face);
        }
        JsonObject element = new JsonObject();
        element.add("from", plane ? numbers(0, 8, 0) : numbers(0, 0, 0));
        element.add("to", plane ? numbers(16, 8, 16) : numbers(16, 16, 16));
        element.add("faces", faces);
        JsonArray elements = new JsonArray();
        elements.add(element);
        JsonObject fixed = new JsonObject();
        fixed.add("rotation", numbers(0, 0, 0));
        fixed.add("translation", numbers(0, 0, 0));
        fixed.add("scale", numbers(1, 1, 1));
        JsonObject display = new JsonObject();
        display.add("fixed", fixed);
        JsonObject model = new JsonObject();
        model.add("textures", textures);
        model.add("elements", elements);
        model.add("display", display);
        out.put(RP + "models/item/render/glass/" + name + ".json", Json.write(model));
        JsonObject ref = new JsonObject();
        ref.addProperty("type", "minecraft:model");
        ref.addProperty("model", Json.TO_NS + ":item/render/glass/" + name);
        JsonObject definition = new JsonObject();
        definition.add("model", ref);
        out.put(RP + "items/render/glass/" + name + ".json", Json.write(definition));
    }

    private static JsonArray numbers(int... v) {
        JsonArray a = new JsonArray();
        for (int i : v) {
            a.add(i);
        }
        return a;
    }

    // ---- shared ----------------------------------------------------------------------------------------------------------

    /** Adds the sections of {@code one} to {@code root}; a carrier must be hidden the same way by every block. */
    @SuppressWarnings("unchecked")
    private static void merge(Map<String, Object> root, Map<String, Object> one) {
        one.forEach((section, entries) -> {
            Map<String, Object> into = (Map<String, Object>) root.computeIfAbsent(section, k -> new LinkedHashMap<String, Object>());
            ((Map<String, Object>) entries).forEach((k, v) -> {
                Object old = into.put(k, v);
                if (old != null && !old.equals(v)) {
                    throw new DatagenException("glass blocks: two values for " + section + " " + k);
                }
            });
        });
    }

    /** TFC's block names in every locale that has them (English must have all). */
    private static void writeLang(TfcCheckout tfc, OutputTree out) {
        TreeSet<String> names = new TreeSet<>(List.of("hot_poured_glass", "glass_basin"));
        HitboxDemands.GLASS_COLORS.forEach(c -> names.add(c + "poured_glass"));
        for (String f : tfc.list(LANG)) {
            if (!f.endsWith(".json")) {
                continue;
            }
            String locale = f.substring(LANG.length(), f.length() - ".json".length());
            JsonObject src = Json.parse(tfc.readString(f), f).getAsJsonObject();
            JsonObject o = new JsonObject();
            for (String name : names) {
                String key = "block." + Json.FROM_NS + "." + name;
                if (src.has(key)) {
                    o.addProperty(langKey(name), src.get(key).getAsString());
                } else if (locale.equals("en_us")) {
                    throw new DatagenException("TFC has no English name " + key);
                }
            }
            if (!o.isEmpty()) {
                out.put(LANG_RP + locale + ".json", Json.write(o));
            }
        }
    }
}
