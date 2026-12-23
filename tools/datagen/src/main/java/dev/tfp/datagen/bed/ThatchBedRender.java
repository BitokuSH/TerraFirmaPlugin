/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/resources/assets/tfc/models/block/thatch_bed_head.json @ c3b4d9536 (primary; full list below)
 * file: src/main/resources/assets/tfc/models/block/thatch_bed_head.json, thatch_bed_foot.json,
 * textures/block/thatch_bed/*.png @ c3b4d9536
 * file: src/main/resources/assets/tfc/models/item/thatch_bed.json, textures/item/thatch_bed.png @ c3b4d9536
 */
package dev.tfp.datagen.bed;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.Yaml;
import dev.tfp.datagen.device.DeviceYaml;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PAR-DECO-34: the two display items the thatch bed draws over its vanilla bed ({@code tfp:render/thatch_bed_head} and
 * {@code _foot}), TFC's models and textures. PAR-DECO-42: and the {@code tfp:thatch_bed} item that places the bed
 * ({@code paper/bed}), with TFC's item model and names.
 */
public final class ThatchBedRender {
    static final String MODELS = TfcCheckout.ASSETS + "models/block/";
    static final String PACK = "craftengine/tfp/";
    public static final String OUTPUT = PACK + "configuration/bed/thatch_bed.yml";
    static final String RP = PACK + "resourcepack/assets/tfp/";
    static final List<String> PARTS = List.of("head", "foot");
    static final String ITEM_MODEL = TfcCheckout.ASSETS + "models/item/thatch_bed.json";
    static final String LANG = TfcCheckout.ASSETS + "lang/";
    static final String LANG_RP = PACK + "resourcepack/assets/tfp_bed/lang/";
    static final String LANG_KEY = "item." + Json.TO_NS + ".thatch_bed";
    /** TFC's {@code ItemSizeManager} default for a block item (small, light). */
    static final int STACK = 32;

    private ThatchBedRender() {
    }

    /** False for the small test fixtures, which have no thatch bed. */
    public static boolean available(TfcCheckout tfc) {
        return tfc.exists(MODELS + "thatch_bed_head.json");
    }

    public static void run(TfcCheckout tfc, OutputTree out) {
        Map<String, Object> items = new LinkedHashMap<>();
        for (String part : PARTS) {
            String name = "thatch_bed_" + part;
            String src = MODELS + name + ".json";
            JsonObject model = Json.parse(tfc.readString(src), src).getAsJsonObject();
            out.put(RP + "models/block/" + name + ".json", Json.write(Json.rename(model)));
            for (Map.Entry<String, JsonElement> e : model.getAsJsonObject("textures").entrySet()) {
                String path = e.getValue().getAsString().substring((Json.FROM_NS + ":").length());
                out.put(RP + "textures/" + path + ".png", tfc.read(TfcCheckout.ASSETS + "textures/" + path + ".png"));
            }
            Map<String, Object> call = new LinkedHashMap<>();
            call.put("template", "tfp:item/render");
            call.put("arguments", Map.of("render_model", Json.TO_NS + ":block/" + name));
            items.put(Json.TO_NS + ":render/" + name, call);
        }
        items.put(Json.TO_NS + ":thatch_bed", bedItem(tfc, out));
        out.put(OUTPUT, Yaml.write(DeviceYaml.HEADER, Map.of("items", items)));
        lang(tfc, out);
    }

    /** A plain item (the Paper bed listener places it), drawn with TFC's flat icon. */
    private static Map<String, Object> bedItem(TfcCheckout tfc, OutputTree out) {
        JsonObject model = Json.parse(tfc.readString(ITEM_MODEL), ITEM_MODEL).getAsJsonObject();
        for (Map.Entry<String, JsonElement> e : model.getAsJsonObject("textures").entrySet()) {
            String path = e.getValue().getAsString().substring((Json.FROM_NS + ":").length());
            out.put(RP + "textures/" + path + ".png", tfc.read(TfcCheckout.ASSETS + "textures/" + path + ".png"));
        }
        out.put(RP + "models/item/thatch_bed.json", Json.write(Json.rename(model)));
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("material", "paper");
        entry.put("data", Map.of("item_name", "<!i><lang:" + LANG_KEY + ">", "max_stack_size", STACK));
        entry.put("model", Json.TO_NS + ":item/thatch_bed");
        return entry;
    }

    /** TFC's block name in every TFC locale that has it (English must). */
    private static void lang(TfcCheckout tfc, OutputTree out) {
        String key = "block." + Json.FROM_NS + ".thatch_bed";
        for (String f : tfc.list(LANG)) {
            if (!f.endsWith(".json")) {
                continue;
            }
            JsonObject source = Json.parse(tfc.readString(f), f).getAsJsonObject();
            if (source.has(key)) {
                JsonObject target = new JsonObject();
                target.add(LANG_KEY, source.get(key));
                out.put(LANG_RP + f.substring(LANG.length()), Json.write(target));
            } else if (f.endsWith("/en_us.json")) {
                throw new DatagenException("TFC has no English name " + key);
            }
        }
    }
}
