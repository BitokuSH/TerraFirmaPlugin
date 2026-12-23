/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/TFCItems.java @ c3b4d9536 (bricks, lumber, unfinished lamps),
 *       src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (the block items),
 *       src/main/resources/assets/tfc/models/item and textures/color_palettes/wood @ c3b4d9536
 */
package dev.tfp.datagen.blockitems;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.Yaml;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.imageio.ImageIO;

/**
 * PAR-DATA-26: the CraftEngine items of the TFC creative tab members that had none
 * ({@code configuration/blockitems.yml}): the rock bricks, lumber and unfinished lamps, and the placing items of blocks
 * other generators define (wild crops, coral fans, firepit, grill, pot, stove pot, dead bush, sea ice, icicle). No block
 * or block state is added. Runs before the coverage reports and the crafting recipes, which pick the items up.
 */
public final class TabBlockItems {
    static final String PACK = "craftengine/tfp/";
    static final String CONFIG = PACK + "configuration/blockitems.yml";
    static final String RP = PACK + "resourcepack/assets/" + Json.TO_NS + "/";
    static final String LANG_RP = PACK + "resourcepack/assets/tfp_blockitems/lang/";
    static final String LANG = TfcCheckout.ASSETS + "lang/";
    static final String MODELS = TfcCheckout.ASSETS + "models/item/";
    static final String ATLAS = TfcCheckout.ASSETS.replace("assets/tfc/", "assets/minecraft/") + "atlases/blocks.json";
    static final String LUMBER_SPRITE = "item/wood/lumber";

    /** Block ids placed by a plain {@code block_item} of the same id, besides the wild crops. */
    static final List<String> BLOCKS = List.of("firepit", "grill", "pot", "stove_pot", "plant/dead_bush", "sea_ice", "icicle");

    /** One item: its path, TFC's lang key and the blocks it places (wall form first; empty for a plain item). */
    record Item(String id, String tfcKey, List<Map<String, Object>> behaviors) {
    }

    private TabBlockItems() {
    }

    /** False for the small test fixtures. */
    public static boolean available(TfcCheckout tfc) {
        return tfc.exists(MODELS + "brick/granite.json");
    }

    static List<Item> items(TfcCheckout tfc) {
        List<Item> out = new ArrayList<>();
        for (String dir : List.of("brick", "wood/lumber", "metal/unfinished_lamp")) {
            for (String id : names(tfc, dir, "")) {
                out.add(new Item(id, "item." + Json.FROM_NS + "." + id.replace('/', '.'), List.of()));
            }
        }
        List<String> blocks = new ArrayList<>(BLOCKS);
        blocks.addAll(names(tfc, "wild_crop", ""));
        for (String id : blocks) {
            out.add(new Item(id, blockKey(id), List.of(placing("block_item", id))));
        }
        for (String id : names(tfc, "coral", "_coral_fan")) {
            if (id.endsWith("_wall_fan")) {
                continue;
            }
            // TFC StandingAndWallBlockItem: the wall fan on a side face, else the standing fan
            String wall = id.substring(0, id.length() - "_fan".length()) + "_wall_fan";
            out.add(new Item(id, blockKey(id), List.of(placing("wall_block_item", wall), placing("block_item", id))));
        }
        return out;
    }

    private static List<String> names(TfcCheckout tfc, String dir, String suffix) {
        List<String> out = tfc.list(MODELS + dir + "/").stream()
            .filter(f -> f.endsWith(suffix + ".json"))
            .map(f -> f.substring(MODELS.length(), f.length() - ".json".length())).sorted().toList();
        if (out.isEmpty()) {
            throw new DatagenException("no item models under " + MODELS + dir);
        }
        return out;
    }

    private static String blockKey(String id) {
        return "block." + Json.FROM_NS + "." + id.replace('/', '.');
    }

    private static Map<String, Object> placing(String type, String block) {
        Map<String, Object> behavior = new LinkedHashMap<>();
        behavior.put("type", type);
        behavior.put("block", Json.TO_NS + ":" + block);
        return behavior;
    }

    private static String langKey(String id) {
        return "item." + Json.TO_NS + "." + id.replace('/', '.');
    }

    public static void run(TfcCheckout tfc, OutputTree out) {
        List<Item> items = items(tfc);
        Map<String, Object> entries = new TreeMap<>();
        for (Item item : items) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("material", "paper");
            entry.put("data", Map.of("item_name", "<!i><lang:" + langKey(item.id()) + ">"));
            entry.put("model", Json.TO_NS + ":item/" + item.id());
            if (!item.behaviors().isEmpty()) {
                entry.put("behavior", item.behaviors());
            }
            entries.put(Json.TO_NS + ":" + item.id(), entry);
            model(tfc, out, item.id());
        }
        out.put(CONFIG, Yaml.write("Generated by tools/datagen from TerraFirmaCraft @ "
            + TfcCheckout.PINNED_COMMIT.substring(0, 9) + " (PAR-DATA-26). Do not edit: fix the generator and regenerate.",
            Map.of("items", entries)));
        lang(tfc, out, items);
    }

    /** TFC's item model (a flat icon or the block model), with its own textures copied. */
    private static void model(TfcCheckout tfc, OutputTree out, String id) {
        String src = MODELS + id + ".json";
        JsonObject model = Json.parse(tfc.readString(src), src).getAsJsonObject();
        if (model.has("textures")) {
            for (Map.Entry<String, JsonElement> t : model.getAsJsonObject("textures").entrySet()) {
                String ref = t.getValue().getAsString();
                if (!ref.startsWith(Json.FROM_NS + ":")) {
                    continue; // a vanilla texture: the client has it
                }
                String path = ref.substring(Json.FROM_NS.length() + 1);
                String png = TfcCheckout.ASSETS + "textures/" + path + ".png";
                byte[] bytes = path.startsWith(LUMBER_SPRITE + "_") ? lumber(tfc, path.substring(LUMBER_SPRITE.length() + 1))
                    : tfc.read(png);
                out.put(RP + "textures/" + path + ".png", bytes);
            }
        }
        out.put(RP + "models/item/" + id + ".json", Json.write(Json.rename(model)));
    }

    /**
     * TFC paints {@code item/wood/lumber_<wood>} at atlas stitching ({@code paletted_permutations}: each colour of the plank
     * palette becomes the same index of {@code plank_items/<wood>}); our pack has no such atlas source, so it is painted here.
     */
    static byte[] lumber(TfcCheckout tfc, String wood) {
        if (!tfc.readString(ATLAS).contains("\"" + Json.FROM_NS + ":" + LUMBER_SPRITE + "\"")) {
            throw new DatagenException(ATLAS + " no longer paints " + LUMBER_SPRITE);
        }
        BufferedImage key = image(tfc, "color_palettes/wood/planks/palette");
        BufferedImage perm = image(tfc, "color_palettes/wood/plank_items/" + wood);
        if (key.getWidth() != perm.getWidth()) {
            throw new DatagenException("the plank palette and plank_items/" + wood + " differ in length");
        }
        Map<Integer, Integer> colors = new HashMap<>();
        for (int i = 0; i < key.getWidth(); i++) {
            colors.put(key.getRGB(i, 0), perm.getRGB(i, 0));
        }
        BufferedImage img = image(tfc, LUMBER_SPRITE);
        BufferedImage painted = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                painted.setRGB(x, y, (argb >>> 24) == 0 ? argb : colors.getOrDefault(argb, argb));
            }
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(painted, "png", bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static BufferedImage image(TfcCheckout tfc, String path) {
        try {
            return ImageIO.read(new ByteArrayInputStream(tfc.read(TfcCheckout.ASSETS + "textures/" + path + ".png")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** TFC's item or block names in every TFC locale that has them (English must have all). */
    private static void lang(TfcCheckout tfc, OutputTree out, List<Item> items) {
        for (String f : tfc.list(LANG)) {
            if (!f.endsWith(".json")) {
                continue;
            }
            String locale = f.substring(LANG.length(), f.length() - ".json".length());
            JsonObject src = Json.parse(tfc.readString(f), f).getAsJsonObject();
            TreeMap<String, String> keys = new TreeMap<>();
            for (Item item : items) {
                if (src.has(item.tfcKey())) {
                    keys.put(langKey(item.id()), src.get(item.tfcKey()).getAsString());
                } else if (locale.equals("en_us")) {
                    throw new DatagenException("TFC has no English name " + item.tfcKey());
                }
            }
            if (!keys.isEmpty()) {
                JsonObject o = new JsonObject();
                keys.forEach(o::addProperty);
                out.put(LANG_RP + locale + ".json", Json.write(o));
            }
        }
    }
}
