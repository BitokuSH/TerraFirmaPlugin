/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (PALM_MOSAIC_STAIRS, PALM_MOSAIC_SLAB, TREE_ROOTS, LIGHT),
 * src/main/java/net/dries007/tfc/common/blocks/TreeRootsBlock.java, src/main/java/net/dries007/tfc/common/blocks/TFCLightBlock.java,
 * assets/tfc/{blockstates,models,lang} (copied)
 */
package dev.tfp.datagen.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.device.DeviceAppearance;
import dev.tfp.datagen.device.DeviceBlockSpec;
import dev.tfp.datagen.device.DeviceLoot;
import dev.tfp.datagen.device.DeviceProperty;
import dev.tfp.datagen.device.DeviceSound;
import dev.tfp.datagen.device.DeviceYaml;
import dev.tfp.datagen.hitbox.HitboxAllocation;
import dev.tfp.datagen.hitbox.HitboxDemands;
import dev.tfp.datagen.hitbox.TfcShapes;
import dev.tfp.datagen.rendered.RenderedSound;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * PAR-DECO-30: the rest of the shaped misc blocks of PAR-DECO-23's follow-up list.
 *
 * <ul>
 *   <li>{@code tfp:wood/planks/palm_mosaic_stairs} and {@code _slab}: hitbox-only on the shared stone brick twins of the rock
 *       and metal stairs and slabs ({@link HitboxDemands#miscTwin}), TFC's model per state as one item display; the double slab
 *       draws the mosaic cube on the barrier carrier. {@code Properties.ofFullCopy(Blocks.BAMBOO_MOSAIC_STAIRS|SLAB)}: strength
 *       2.0 / 3.0, {@code SoundType.BAMBOO_WOOD}, an axe. CraftEngine's {@code stairs_block} and {@code slab_block} behaviours.</li>
 *   <li>{@code tfp:tree_roots}: strength 0.7, {@code SoundType.MANGROVE_ROOTS}, waterloggable. It is a full-outline block with the
 *       vanilla mangrove roots model, so it takes the barrier carrier (a full outline and collision, nothing drawn) and draws the
 *       model as one item display.</li>
 *   <li>{@code tfp:light}: level 0 to 15 (light emission = level), waterloggable, replaceable, invisible. Hitbox-only on the shared
 *       no-collision groundcover carrier of the saplings, drawn empty (TFC's shape is empty unless the player holds the item).</li>
 * </ul>
 *
 * <p>Runtime behaviour that needs Java (stripping the golden bamboo, the light block's level cycling and 1/20 random removal)
 * is PAR-DECO-31.
 */
final class MiscShapedHitbox {
    static final String STAIRS = "wood/planks/palm_mosaic_stairs";
    static final String SLAB = "wood/planks/palm_mosaic_slab";
    static final String MOSAIC = "wood/planks/palm_mosaic";
    static final String ROOTS = "tree_roots";
    static final String LIGHT = "light";
    /** The ids of the four blocks, in the order they are written. */
    static final List<String> PATHS = List.of(STAIRS, SLAB, ROOTS, LIGHT);
    private static final String CARRIER = "minecraft:barrier";
    private static final List<String> HORIZONTAL = List.of("north", "east", "south", "west");

    private MiscShapedHitbox() {
    }

    static boolean available(TfcCheckout tfc) {
        for (String p : PATHS) {
            if (!tfc.exists(MiscCubes.BLOCKSTATES + p + ".json") || !tfc.exists(MiscCubes.MODELS + "item/" + p + ".json")) {
                return false;
            }
        }
        return true;
    }

    /** The CE entry maps of the four blocks: {@code blocks} and {@code items}, models and names written to {@code out}. */
    @SuppressWarnings("unchecked")
    static Map<String, Map<String, Object>> run(TfcCheckout tfc, OutputTree out) {
        Map<String, Object> blocks = new LinkedHashMap<>();
        Map<String, Object> items = new LinkedHashMap<>();
        Map<String, Object> renderItems = new LinkedHashMap<>();
        List<Map<String, Object>> entries = List.of(stairs(tfc, out), slab(tfc, out), roots(tfc, out), light(tfc, out));
        for (Map<String, Object> e : entries) {
            blocks.putAll((Map<String, Object>) e.get("blocks"));
            ((Map<String, Object>) e.get("items")).forEach((k, v) -> (k.startsWith(Json.TO_NS + ":render/") ? renderItems : items).put(k, v));
        }
        // the double slab draws the planks: misc/cubes.yml declares that item, and CraftEngine refuses a second entry
        renderItems.remove(Json.TO_NS + ":render/" + MOSAIC);
        items.putAll(renderItems);
        Map<String, Map<String, Object>> r = new LinkedHashMap<>();
        r.put("blocks", blocks);
        r.put("items", items);
        return r;
    }

    // ---- stairs and slab -------------------------------------------------------------------------------------------

    private static Map<String, Object> stairs(TfcCheckout tfc, OutputTree out) {
        String id = Json.TO_NS + ":" + STAIRS;
        List<DeviceProperty> props = List.of(DeviceProperty.names("facing", HORIZONTAL, "north"),
            DeviceProperty.names("half", TfcShapes.STAIRS_HALVES, "bottom"),
            DeviceProperty.names("shape", TfcShapes.STAIRS_SHAPES, "straight"), DeviceProperty.bool("waterlogged", false));
        DeviceBlockSpec.Builder b = DeviceBlockSpec.builder(id).properties(props);
        Map<Map<String, String>, Variant> variants = variants(tfc, STAIRS);
        Map<String, String> renderOf = new LinkedHashMap<>();
        Set<String> used = new TreeSet<>();
        for (Map<String, String> s : DeviceBlockSpec.combinations(props)) {
            String name = HitboxDemands.woodStairsAppearance(s.get("facing"), s.get("half"), s.get("shape"),
                Boolean.parseBoolean(s.get("waterlogged")));
            Map<String, String> tfcState = new LinkedHashMap<>(s);
            tfcState.remove("waterlogged");
            Variant v = match(variants, tfcState, STAIRS);
            used.add(v.model());
            String item = renderItem(tfc, out, b, renderOf, v.model());
            b.appearance(carried(id, name, item, v));
        }
        checkUsed(STAIRS, variants, used);
        return finish(tfc, out, b, "stairs_block", STAIRS, id, s -> appearanceName(HitboxDemands.woodStairsAppearance(s.get("facing"),
            s.get("half"), s.get("shape"), Boolean.parseBoolean(s.get("waterlogged")))), false);
    }

    private static Map<String, Object> slab(TfcCheckout tfc, OutputTree out) {
        String id = Json.TO_NS + ":" + SLAB;
        List<DeviceProperty> props = List.of(DeviceProperty.names("type", TfcShapes.SLAB_TYPES, "bottom"),
            DeviceProperty.bool("waterlogged", false));
        DeviceBlockSpec.Builder b = DeviceBlockSpec.builder(id).properties(props);
        Map<Map<String, String>, Variant> variants = variants(tfc, SLAB);
        Map<String, String> renderOf = new LinkedHashMap<>();
        Set<String> used = new TreeSet<>();
        for (Map<String, String> s : DeviceBlockSpec.combinations(props)) {
            boolean wet = Boolean.parseBoolean(s.get("waterlogged"));
            String name = HitboxDemands.woodSlabAppearance(s.get("type"), wet);
            Variant v = match(variants, Map.of("type", s.get("type")), SLAB);
            used.add(v.model());
            String item = renderItem(tfc, out, b, renderOf, v.model());
            if (s.get("type").equals("double")) {
                // a full cube on the barrier carrier (full outline and collision, no model), as the rock slabs
                b.appearance(DeviceAppearance.rendered(appearanceName(name), DeviceAppearance.Carrier.state(CARRIER),
                    List.of(DeviceAppearance.Renderer.item(item).rotated(rotation(v.x(), v.y())))));
            } else {
                b.appearance(carried(id, name, item, v));
            }
        }
        checkUsed(SLAB, variants, used);
        return finish(tfc, out, b, "slab_block", SLAB, id, s -> appearanceName(
            HitboxDemands.woodSlabAppearance(s.get("type"), Boolean.parseBoolean(s.get("waterlogged")))), true);
    }

    /** The appearance on the carrier the hitbox allocation agreed for {@code id#name}: a twin state, drawn empty. */
    private static DeviceAppearance carried(String id, String name, String item, Variant v) {
        HitboxAllocation.Assignment a = HitboxAllocation.agreed(id, name);
        String want = HitboxDemands.twin(id) + "[" + name + "]";
        if (a.mode() != HitboxAllocation.Mode.HITBOX_ONLY || !a.state().equals(want) || a.hideTarget() != null) {
            throw new DatagenException(id + "#" + name + ": carrier " + a.state() + " (" + a.mode() + "), expected " + want
                + " drawn empty");
        }
        return DeviceAppearance.rendered(appearanceName(name), DeviceAppearance.Carrier.state(a.state()),
            List.of(DeviceAppearance.Renderer.item(item).rotated(rotation(v.x(), v.y()))));
    }

    private static String appearanceName(String stateKey) {
        return stateKey.replace("=", "_").replace(",", "__");
    }

    /** The display item of a TFC block model, declared once per block. */
    private static String renderItem(TfcCheckout tfc, OutputTree out, DeviceBlockSpec.Builder b, Map<String, String> renderOf,
            String model) {
        String have = renderOf.get(model);
        if (have != null) {
            return have;
        }
        MiscCubes.copyModel(tfc, out, model.substring(Json.TO_NS.length() + 1));
        String item = Json.TO_NS + ":render/" + model.substring((Json.TO_NS + ":block/").length());
        b.renderItem(item, model);
        renderOf.put(model, item);
        return item;
    }

    private static void checkUsed(String path, Map<Map<String, String>, Variant> variants, Set<String> used) {
        Set<String> all = new TreeSet<>();
        variants.values().forEach(v -> all.add(v.model()));
        if (!used.equals(all)) {
            throw new DatagenException(path + ": the blockstate names models no state draws");
        }
    }

    /** Settings, loot, behaviour, waterlogging and the names around the states of one decor block. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> finish(TfcCheckout tfc, OutputTree out, DeviceBlockSpec.Builder b, String behaviour, String path, String id,
            java.util.function.Function<Map<String, String>, String> appearance, boolean slab) {
        b.everyState(appearance, null);
        // Blocks.BAMBOO_MOSAIC_STAIRS / _SLAB: strength 2.0 / 3.0, SoundType.BAMBOO_WOOD, minecraft:mineable/axe
        b.settings(DeviceBlockSpec.Settings.of("2.0", "3.0", RenderedSound.BAMBOO_WOOD, "axe"));
        b.blockItem(MiscCubes.langKey(path));
        DeviceBlockSpec spec = b.build();
        Map<String, Object> entry = DeviceYaml.literal(spec);
        Map<String, Object> block = (Map<String, Object>) ((Map<String, Object>) entry.get("blocks")).get(id);
        block.put("behavior", Map.of("type", behaviour));
        if (slab) {
            block.put("loot", slabLoot(tfc, path, id));
        } else {
            block.put("loot", selfLoot(tfc, path, id));
        }
        withTypes(block, slab);
        waterlog(block);
        MiscCubes.copyModel(tfc, out, "item/" + path);
        return entry;
    }

    /** The CE property types the stairs and slab behaviours read ({@code stairs_block}, {@code slab_block}). */
    @SuppressWarnings("unchecked")
    private static void withTypes(Map<String, Object> block, boolean slab) {
        Map<String, Object> props = (Map<String, Object>) ((Map<String, Object>) block.get("states")).get("properties");
        if (slab) {
            ((Map<String, Object>) props.get("type")).put("type", "slab_type");
        } else {
            ((Map<String, Object>) props.get("facing")).put("type", "horizontal_direction");
            ((Map<String, Object>) props.get("half")).put("type", "single_block_half");
            ((Map<String, Object>) props.get("shape")).put("type", "stairs_shape");
        }
    }

    /** The wet variants (all but the double slab's: TFC's slab cannot hold water when double) get the water fluid state. */
    @SuppressWarnings("unchecked")
    private static void waterlog(Map<String, Object> block) {
        Map<String, Object> variants = (Map<String, Object>) ((Map<String, Object>) block.get("states")).get("variants");
        variants.forEach((key, v) -> {
            if (key.contains("waterlogged=true") && !key.contains("type=double")) {
                Map<String, Object> settings = new LinkedHashMap<>();
                ((Map<String, Object>) v).computeIfPresent("settings", (k, old) -> {
                    settings.putAll((Map<String, Object>) old);
                    return old;
                });
                settings.put("fluid_state", "water");
                ((Map<String, Object>) v).put("settings", settings);
            }
        });
    }

    /** The self drop of a block whose TFC table is the plain one (anything else fails). */
    private static Map<String, Object> selfLoot(TfcCheckout tfc, String path, String id) {
        DeviceLoot loot = DeviceLoot.fromTfc(tfc, path);
        if (!loot.equals(DeviceLoot.self())) {
            throw new DatagenException(path + ": TFC's loot table is no longer the plain self drop");
        }
        return Map.of("template", "tfp:loot_table/self");
    }

    /** TFC's slab table: the self drop, two for {@code type=double}. */
    private static Map<String, Object> slabLoot(TfcCheckout tfc, String path, String id) {
        String src = TfcCheckout.MAIN + "data/" + Json.FROM_NS + "/loot_table/blocks/" + path + ".json";
        JsonElement table = Json.rename(Json.parse(tfc.readString(src), src));
        JsonElement expect = Json.parse("{\"type\":\"minecraft:block\",\"pools\":[{\"name\":\"loot_pool\",\"rolls\":1,\"entries\":[{"
            + "\"type\":\"minecraft:item\",\"name\":\"" + id + "\",\"functions\":[{\"function\":\"minecraft:set_count\","
            + "\"conditions\":[{\"condition\":\"minecraft:block_state_property\",\"block\":\"" + id + "\",\"properties\":"
            + "{\"type\":\"double\"}}],\"count\":2,\"add\":false}]}],\"conditions\":[{\"condition\":"
            + "\"minecraft:survives_explosion\"}]}]}", "MiscShapedHitbox.slabLoot");
        if (!table.equals(expect)) {
            throw new DatagenException(src + " is no longer the self drop with set_count 2 for type=double");
        }
        Map<String, Object> isDouble = new LinkedHashMap<>();
        isDouble.put("type", "match_block_property");
        isDouble.put("properties", Map.of("type", "double"));
        Map<String, Object> setCount = new LinkedHashMap<>();
        setCount.put("type", "set_count");
        setCount.put("count", 2);
        setCount.put("add", false);
        setCount.put("conditions", List.of(isDouble));
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("type", "item");
        entry.put("item", id);
        entry.put("functions", List.of(setCount));
        Map<String, Object> pool = new LinkedHashMap<>();
        pool.put("rolls", 1);
        pool.put("conditions", List.of(Map.of("type", "survives_explosion")));
        pool.put("entries", List.of(entry));
        return Map.of("pools", List.of(pool));
    }

    // ---- tree roots and light ---------------------------------------------------------------------------------------

    private static Map<String, Object> roots(TfcCheckout tfc, OutputTree out) {
        String id = Json.TO_NS + ":" + ROOTS;
        String model = rootsModel(tfc);
        String item = Json.TO_NS + ":render/" + ROOTS;
        DeviceBlockSpec.Builder b = DeviceBlockSpec.builder(id).property(DeviceProperty.bool("waterlogged", false))
            .renderItem(item, model);
        b.appearance(DeviceAppearance.rendered("dry", DeviceAppearance.Carrier.state(CARRIER),
            List.of(DeviceAppearance.Renderer.item(item))));
        b.appearance(DeviceAppearance.rendered("wet", DeviceAppearance.Carrier.state(CARRIER + "[waterlogged=true]"),
            List.of(DeviceAppearance.Renderer.item(item))));
        b.everyState(s -> s.get("waterlogged").equals("true") ? "wet" : "dry", null);
        // strength(0.7F), SoundType.MANGROVE_ROOTS, TFC tags it minecraft:mineable/axe (see MiscCubes.tool)
        b.settings(DeviceBlockSpec.Settings.of("0.7", "0.7", RenderedSound.MANGROVE_ROOTS, MiscCubes.tool(tfc, ROOTS)));
        b.loot(DeviceLoot.fromTfc(tfc, ROOTS));
        b.blockItem(MiscCubes.langKey(ROOTS));
        Map<String, Object> entry = DeviceYaml.literal(b.build());
        @SuppressWarnings("unchecked")
        Map<String, Object> block = (Map<String, Object>) ((Map<String, Object>) entry.get("blocks")).get(id);
        waterlog(block);
        MiscCubes.copyModel(tfc, out, "item/" + ROOTS);
        return entry;
    }

    /** The one model TFC's tree roots blockstate draws ({@code minecraft:block/mangrove_roots}); fails if that changes. */
    private static String rootsModel(TfcCheckout tfc) {
        String src = MiscCubes.BLOCKSTATES + ROOTS + ".json";
        JsonObject vs = Json.parse(tfc.readString(src), src).getAsJsonObject().getAsJsonObject("variants");
        if (vs == null || vs.size() != 1 || !vs.has("") || !vs.getAsJsonObject("").has("model") || vs.getAsJsonObject("").size() != 1) {
            throw new DatagenException(src + " is no longer one plain model");
        }
        String model = vs.getAsJsonObject("").get("model").getAsString();
        if (!model.startsWith("minecraft:")) {
            throw new DatagenException(src + " no longer draws a vanilla model: " + model);
        }
        return model;
    }

    private static Map<String, Object> light(TfcCheckout tfc, OutputTree out) {
        String id = Json.TO_NS + ":" + LIGHT;
        List<DeviceProperty> props = List.of(DeviceProperty.range("level", 0, 15, 15), DeviceProperty.bool("waterlogged", false));
        DeviceBlockSpec.Builder b = DeviceBlockSpec.builder(id).properties(props);
        for (Map<String, String> s : DeviceBlockSpec.combinations(props)) {
            String name = lightAppearance(Integer.parseInt(s.get("level")), Boolean.parseBoolean(s.get("waterlogged")));
            HitboxAllocation.Assignment a = HitboxAllocation.agreed(id, name);
            if (a.mode() != HitboxAllocation.Mode.HITBOX_ONLY || a.hideTarget() != null) {
                throw new DatagenException(id + "#" + name + ": carrier " + a.state() + " (" + a.mode() + "), expected hitbox-only");
            }
            b.appearance(DeviceAppearance.vanilla(appearanceName(name), DeviceAppearance.Carrier.state(a.state()))); // made transparent below
        }
        b.everyState(s -> appearanceName(lightAppearance(Integer.parseInt(s.get("level")), Boolean.parseBoolean(s.get("waterlogged")))),
            s -> Integer.parseInt(s.get("level")));
        // placeholder settings; patched below: ofFullCopy(Blocks.LIGHT) is strength(-1, 3600000.8) with no tool, no drop
        b.settings(DeviceBlockSpec.Settings.of("1", "1", DeviceSound.WOOD, "axe"));
        b.blockItem(MiscCubes.langKey(LIGHT));
        Map<String, Object> entry = DeviceYaml.literal(b.build());
        @SuppressWarnings("unchecked")
        Map<String, Object> block = (Map<String, Object>) ((Map<String, Object>) entry.get("blocks")).get(id);
        Map<String, Object> settings = (Map<String, Object>) block.get("settings");
        settings.put("hardness", new BigDecimal("-1"));
        settings.put("resistance", new BigDecimal("3600000.8"));
        settings.remove("tags");
        settings.put("replaceable", true); // .replaceable()
        waterlog(block);
        // drawn empty: TFC's TFCLightBlock is RenderShape.INVISIBLE, so the carrier shows nothing and no display is needed
        ((Map<String, Map<String, Object>>) ((Map<String, Object>) block.get("states")).get("appearances"))
            .values().forEach(app -> app.put("transparent", true));
        MiscCubes.copyModel(tfc, out, "item/" + LIGHT);
        return entry;
    }

    /** The appearance of a light state, as {@link HitboxDemands#lightAppearance}. */
    static String lightAppearance(int level, boolean waterlogged) {
        return HitboxDemands.lightAppearance(level, waterlogged);
    }

    // ---- the TFC blockstate ---------------------------------------------------------------------------------------

    /** One TFC blockstate variant: its model (renamed) and the turns. */
    record Variant(String model, int x, int y) {
    }

    static Map<Map<String, String>, Variant> variants(TfcCheckout tfc, String path) {
        String src = MiscCubes.BLOCKSTATES + path + ".json";
        JsonObject bs = Json.rename(Json.parse(tfc.readString(src), src)).getAsJsonObject();
        JsonObject vs = bs.getAsJsonObject("variants");
        if (vs == null) {
            throw new DatagenException(src + " has no variants");
        }
        Map<Map<String, String>, Variant> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : vs.entrySet()) {
            if (!e.getValue().isJsonObject()) {
                throw new DatagenException(src + ": " + e.getKey() + " is not one model");
            }
            JsonObject v = e.getValue().getAsJsonObject();
            Map<String, String> cond = new LinkedHashMap<>();
            for (String kv : e.getKey().split(",")) {
                String[] p = kv.split("=");
                cond.put(p[0], p[1]);
            }
            String model = v.get("model").getAsString();
            if (!model.startsWith(Json.TO_NS + ":block/")) {
                throw new DatagenException(src + ": " + e.getKey() + " names a model outside our namespace: " + model);
            }
            out.put(cond, new Variant(model, v.has("x") ? v.get("x").getAsInt() : 0, v.has("y") ? v.get("y").getAsInt() : 0));
        }
        return out;
    }

    static Variant match(Map<Map<String, String>, Variant> variants, Map<String, String> state, String path) {
        Variant found = null;
        for (Map.Entry<Map<String, String>, Variant> e : variants.entrySet()) {
            if (state.entrySet().containsAll(e.getKey().entrySet())) {
                if (found != null) {
                    throw new DatagenException(path + ": " + state + " matches several variants");
                }
                found = e.getValue();
            }
        }
        if (found == null) {
            throw new DatagenException(path + ": " + state + " matches no variant");
        }
        return found;
    }

    /**
     * The display turn of TFC's blockstate {@code x} and {@code y}: vanilla turns a model by {@code Ry(-y) * Rx(-x)}, the display
     * adds the half turn every block-model item display needs, so y becomes {@code 180 - y}; with an x turn the quaternion
     * {@code x,y,z,w} is written (the same rule as the wood logic blocks).
     */
    static String rotation(int x, int y) {
        int yaw = Math.floorMod(180 - y, 360);
        if (x == 0) {
            return "0," + yaw + ",0";
        }
        double ay = Math.toRadians(yaw) / 2;
        double ax = Math.toRadians(-x) / 2;
        double qxx = Math.sin(ax);
        double qxw = Math.cos(ax);
        double qyy = Math.sin(ay);
        double qyw = Math.cos(ay);
        return num(qyw * qxx) + "," + num(qyy * qxw) + "," + num(-qyy * qxx) + "," + num(qyw * qxw);
    }

    private static String num(double v) {
        BigDecimal b = BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros();
        return b.signum() == 0 ? "0" : b.toPlainString();
    }

    static List<String> langPaths() {
        return new ArrayList<>(PATHS);
    }
}
