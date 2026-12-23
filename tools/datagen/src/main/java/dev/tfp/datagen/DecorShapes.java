/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (registerDecorations: slab, stairs, wall)
 */
package dev.tfp.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.tfp.datagen.hitbox.HitboxAllocation;
import dev.tfp.datagen.hitbox.HitboxDemands;
import dev.tfp.datagen.hitbox.TfcShapes;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * PAR-DECO-22, PAR-DECO-18, PAR-DECO-19: the slab, stairs and wall a TFC {@code DecorationBlockHolder} registers, as
 * CraftEngine blocks that share vanilla twins drawn empty, their look being item displays of TFC's own models.
 *
 * <ul>
 *   <li>Stairs and slabs are those of {@link RockFamilies} (stone brick twins, the double slab on the barrier).</li>
 *   <li>Walls use CraftEngine's {@code fence_block} on the oak fence twin (CraftEngine has no wall behaviour and the shape
 *       dumps no wall rows). They connect to the {@code minecraft:walls} tag and to sturdy faces, draw TFC's low sides, and
 *       hide the post in a straight run, as vanilla does with nothing above.</li>
 * </ul>
 */
public final class DecorShapes {
    public static final String STAIRS = "stairs";
    public static final String SLAB = "slab";
    public static final String WALL = "wall";
    /** CE states per shape. */
    public static final Map<String, Integer> STATES = Map.of(STAIRS, 80, SLAB, 6, WALL, 32);

    /**
     * One block.
     *
     * @param path     TFC's id path, e.g. {@code raw_sandstone/black_wall}
     * @param shape    {@link #STAIRS}, {@link #SLAB} or {@link #WALL}
     * @param sound    the vanilla sound group ({@code stone})
     * @param mapColor the vanilla map colour id
     * @param tool     TFC's {@code requiresCorrectToolForDrops}
     */
    public record Spec(String path, String shape, String hardness, String resistance, String sound, String instrument,
                       int mapColor, boolean tool) {
        public String id() {
            return Json.TO_NS + ":" + path;
        }
    }

    private DecorShapes() {
    }

    /** Whether the checkout has the block's blockstate and loot table (the small test fixtures have neither). */
    public static boolean available(TfcCheckout tfc, String path) {
        return tfc.exists(WoodFamilies.BLOCKSTATES + path + ".json") && tfc.exists(WoodFamilies.LOOT + path + ".json");
    }

    /** Writes one configuration file with the blocks, their items and display items. Returns the number of CE states. */
    public static int write(TfcCheckout tfc, OutputTree out, String file, String header, List<Spec> specs) {
        Map<String, List<String>> tags = RockFamilies.tags(tfc, specs.stream().map(Spec::path).toList());
        Map<String, Object> blocks = new LinkedHashMap<>();
        Map<String, Object> items = new LinkedHashMap<>();
        Map<String, Object> renderItems = new LinkedHashMap<>();
        int states = 0;
        for (Spec s : specs) {
            List<String> own = new ArrayList<>(tags.getOrDefault(Json.FROM_NS + ":" + s.path(), List.of()));
            // TFC tags some of these through other tags (#minecraft:walls and the like), which the direct scan misses.
            if (s.tool() && !own.contains("minecraft:mineable/pickaxe")) {
                own.add("minecraft:mineable/pickaxe");
            }
            if (s.shape().equals(WALL) && !own.contains("minecraft:walls")) {
                own.add("minecraft:walls");
            }
            blocks.put(s.id(), block(tfc, out, s, own, renderItems));
            item(tfc, out, s.path(), items);
            states += STATES.get(s.shape());
        }
        writeRoot(out, file, header, blocks, items, renderItems);
        return states;
    }

    public static void writeRoot(OutputTree out, String file, String header, Map<String, Object> blocks, Map<String, Object> items,
            Map<String, Object> renderItems) {
        Map<String, Object> all = new LinkedHashMap<>(items);
        all.putAll(renderItems);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("blocks", blocks);
        root.put("items", all);
        out.put(file, Yaml.write(header, root));
    }

    /** The block item with TFC's item model and name. */
    public static void item(TfcCheckout tfc, OutputTree out, String path, Map<String, Object> items) {
        WoodFamilies.copyModel(tfc, out, "item/" + path);
        items.put(Json.TO_NS + ":" + path,
            CeBlockStates.call("tfp:item/block_item", Map.of("item_lang_key", WoodFamilies.langKey(path))));
    }

    static Map<String, Object> block(TfcCheckout tfc, OutputTree out, Spec s, List<String> tags, Map<String, Object> renderItems) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("settings", settings(s.hardness(), s.resistance(), s.sound(), s.instrument(), s.mapColor(), s.tool(), tags));
        Map<String, Object> behavior = new LinkedHashMap<>();
        behavior.put("type", s.shape().equals(WALL) ? "fence_block" : s.shape() + "_block");
        if (s.shape().equals(WALL)) {
            if (!tags.contains("minecraft:walls")) {
                throw new DatagenException(s.path() + " is not in minecraft:walls");
            }
            behavior.put("connectable_block_tag", "minecraft:walls");
        }
        entry.put("behavior", List.of(behavior));
        entry.put("loot", WoodFamilies.loot(tfc, s.shape().equals(SLAB) ? "slab" : "block", s.path()));
        entry.put("states", switch (s.shape()) {
            case STAIRS -> RockFamilies.stairs(tfc, out, s.id(), s.path(), renderItems);
            case SLAB -> RockFamilies.slab(tfc, out, s.id(), s.path(), renderItems);
            case WALL -> wall(tfc, out, s.id(), s.path(), renderItems);
            default -> throw new DatagenException("not a decoration shape: " + s.shape());
        });
        return entry;
    }

    public static Map<String, Object> settings(String hardness, String resistance, String sound, String instrument, int mapColor,
            boolean tool, List<String> tags) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("template", "tfp:settings/sound");
        m.put("arguments", Map.of("sound_block_type", sound));
        m.put("hardness", new BigDecimal(hardness));
        m.put("resistance", new BigDecimal(resistance));
        m.put("instrument", instrument);
        m.put("map_color", mapColor);
        if (!tags.isEmpty()) {
            m.put("tags", tags);
        }
        if (tool) {
            if (!tags.contains("minecraft:mineable/pickaxe")) {
                throw new DatagenException("a block that needs a tool is not in minecraft:mineable/pickaxe");
            }
            m.put("correct_tools", List.of("#minecraft:pickaxes", "#tfp:tools/pickaxe"));
        }
        return m;
    }

    /** The four sides of a fence twin's {@code mask} plus waterlogged, as CE boolean properties. */
    static Map<String, Object> sideProperties() {
        Map<String, Object> props = new LinkedHashMap<>();
        for (String side : TfcShapes.FENCE_SIDES) {
            props.put(side, RockFamilies.bool());
        }
        props.put("waterlogged", RockFamilies.bool());
        return props;
    }

    /** TFC's wall multipart state for a fence mask: connected sides are low, the post is up unless the run is straight. */
    static Map<String, String> wallState(int mask) {
        Map<String, String> state = new LinkedHashMap<>();
        for (int i = 0; i < TfcShapes.FENCE_SIDES.size(); i++) {
            state.put(TfcShapes.FENCE_SIDES.get(i), (mask & (1 << i)) != 0 ? "low" : "none");
        }
        state.put("up", Boolean.toString(mask != 0b0101 && mask != 0b1010));
        return state;
    }

    private static Map<String, Object> wall(TfcCheckout tfc, OutputTree out, String id, String path, Map<String, Object> items) {
        Map<String, Object> appearances = new LinkedHashMap<>();
        Map<String, Object> variants = new LinkedHashMap<>();
        for (int mask = 0; mask < 16; mask++) {
            for (boolean wet : new boolean[] {false, true}) {
                String name = HitboxDemands.woodFenceAppearance(mask, wet);
                appearances.put(name, appearance(id, name, HitboxDemands.twin(id) + "[" + name + "]",
                    multipart(tfc, out, path, wallState(mask), items)));
                variants.put(name, variant(name, wet));
            }
        }
        return states(sideProperties(), appearances, variants);
    }

    public static Map<String, Object> states(Map<String, Object> props, Map<String, Object> appearances, Map<String, Object> variants) {
        Map<String, Object> states = new LinkedHashMap<>();
        states.put("properties", props);
        states.put("appearances", appearances);
        states.put("variants", variants);
        return states;
    }

    public static Map<String, Object> variant(String appearance, boolean wet) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("appearance", appearance);
        if (wet) {
            v.put("settings", Map.of("fluid_state", "water"));
        }
        return v;
    }

    /** An appearance drawn empty on the allocated carrier; {@code want} is the expected twin state, or null for any carrier. */
    public static Map<String, Object> appearance(String id, String name, String want, List<Object> renderers) {
        HitboxAllocation.Assignment a = HitboxAllocation.agreed(id, name);
        if (a.mode() != HitboxAllocation.Mode.HITBOX_ONLY || a.hideTarget() != null || want != null && !a.state().equals(want)) {
            throw new DatagenException(id + "#" + name + ": carrier " + a.state() + " (" + a.mode() + "), expected "
                + (want == null ? "a hitbox-only one" : want) + " drawn empty");
        }
        Map<String, Object> app = new LinkedHashMap<>();
        app.put("state", a.state());
        app.put("transparent", true);
        app.put("entity_renderer", renderers);
        return app;
    }

    /** The parts of TFC's multipart blockstate that {@code state} draws, one item display each; declares the display items. */
    public static List<Object> multipart(TfcCheckout tfc, OutputTree out, String path, Map<String, String> state,
            Map<String, Object> items) {
        String src = WoodFamilies.BLOCKSTATES + path + ".json";
        JsonArray parts = Json.rename(Json.parse(tfc.readString(src), src)).getAsJsonObject().getAsJsonArray("multipart");
        if (parts == null) {
            throw new DatagenException(src + " is no multipart");
        }
        List<Object> renderers = new ArrayList<>();
        for (JsonElement e : parts) {
            JsonObject part = e.getAsJsonObject();
            boolean drawn = true;
            if (part.has("when")) {
                for (Map.Entry<String, JsonElement> when : part.getAsJsonObject("when").entrySet()) {
                    String value = state.get(when.getKey());
                    if (value == null) {
                        throw new DatagenException(src + ": unknown condition " + when);
                    }
                    drawn &= value.equals(when.getValue().getAsString());
                }
            }
            if (drawn) {
                JsonObject apply = part.getAsJsonObject("apply");
                renderers.add(renderer(tfc, out, apply.get("model").getAsString(), apply.has("x") ? apply.get("x").getAsInt() : 0,
                    apply.has("y") ? apply.get("y").getAsInt() : 0, items));
            }
        }
        if (renderers.isEmpty()) {
            throw new DatagenException(src + ": nothing is drawn for " + state);
        }
        return renderers;
    }

    /** One item display of a TFC block model with its blockstate turns; declares the display item and copies the model. */
    public static Map<String, Object> renderer(TfcCheckout tfc, OutputTree out, String model, int x, int y,
            Map<String, Object> items) {
        String item = MetalFamilies.renderItem(model);
        if (!items.containsKey(item)) {
            WoodFamilies.copyModel(tfc, out, model.substring(Json.TO_NS.length() + 1));
            items.put(item, CeBlockStates.call("tfp:item/render", Map.of("render_model", model)));
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("item", item);
        r.put("rotation", WoodLogicBlocks.rotation(x, y));
        return r;
    }

    /** The names of the blocks in every TFC locale that has them (English is required), in the pack folder {@code namespace}. */
    public static void writeLang(TfcCheckout tfc, OutputTree out, String namespace, Collection<String> paths) {
        for (String f : tfc.list(WoodFamilies.LANG)) {
            if (!f.endsWith(".json")) {
                continue;
            }
            String locale = f.substring(WoodFamilies.LANG.length(), f.length() - ".json".length());
            JsonObject src = Json.parse(tfc.readString(f), f).getAsJsonObject();
            Map<String, String> keys = new TreeMap<>();
            for (String path : paths) {
                String tfcKey = "block." + Json.FROM_NS + "." + path.replace('/', '.');
                if (src.has(tfcKey)) {
                    keys.put(WoodFamilies.langKey(path), src.get(tfcKey).getAsString());
                } else if (locale.equals("en_us")) {
                    throw new DatagenException("TFC has no English name " + tfcKey);
                }
            }
            if (!keys.isEmpty()) {
                JsonObject o = new JsonObject();
                keys.forEach(o::addProperty);
                out.put(AssetPipeline.PACK + "resourcepack/assets/" + namespace + "/lang/" + locale + ".json", Json.write(o));
            }
        }
    }
}
