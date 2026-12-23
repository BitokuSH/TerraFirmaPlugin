/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/resources/assets/tfc/models/block/thatch_bed_head.json @ c3b4d9536 (primary; full list below)
 * file: src/main/resources/assets/tfc/models/block/thatch_bed_head.json, thatch_bed_foot.json,
 * textures/block/thatch_bed/*.png @ c3b4d9536
 */
package dev.tfp.datagen.bed;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
 * {@code _foot}), TFC's models and textures.
 */
public final class ThatchBedRender {
    static final String MODELS = TfcCheckout.ASSETS + "models/block/";
    static final String PACK = "craftengine/tfp/";
    public static final String OUTPUT = PACK + "configuration/bed/thatch_bed.yml";
    static final String RP = PACK + "resourcepack/assets/tfp/";
    static final List<String> PARTS = List.of("head", "foot");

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
        out.put(OUTPUT, Yaml.write(DeviceYaml.HEADER, Map.of("items", items)));
    }
}
