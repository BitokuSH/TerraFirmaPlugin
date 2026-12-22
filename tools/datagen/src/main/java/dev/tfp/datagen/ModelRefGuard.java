/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PAR-WORLD-69: fails generation when a model or texture the output names is not in the output. A reference to a file the
 * pack lacks is legal for CraftEngine and only shows in game, as the magenta missing model. Checked are the model keys of
 * the CraftEngine YAML (configuration, families, devices and the visual allocations), its image files, and the parents, textures, item
 * model definitions and font files of the resource pack JSON. Only our namespaces and {@code tfc:} (never shipped, so
 * always an error) are checked; {@code minecraft:} and namespaces of other packs are the client's.
 */
public final class ModelRefGuard {
    private static final Pattern PACK_FILE =
        Pattern.compile("craftengine/[^/]+/resourcepack/assets/([^/]+)/(models|textures|items|font)/(.+)\\.(json|png)");
    /** A YAML key that names a model, with a complete id as its value (no {@code ${argument}} in it). */
    private static final Pattern YAML_MODEL = Pattern.compile(
        "(?<![\\w-])(?:model|path|parent|\\w+_model|ore_overlay_cube): ['\"]?((?:tfc|tfp\\w*):[\\w./-]+)(?=['\"\\s,}]|$)",
        Pattern.MULTILINE);
    /** A model CraftEngine writes itself: {@code path: <id>} with a {@code generation:} beside it. */
    private static final Pattern YAML_GENERATED = Pattern.compile("^( *)path: ['\"]?((?:tfp\\w*):[\\w./-]+)['\"]?\\n\\1generation:",
        Pattern.MULTILINE);
    /** CraftEngine images: {@code file: tfp:font/gui/x.png}, a texture path. */
    private static final Pattern YAML_IMAGE = Pattern.compile("(?<![\\w-])file: ['\"]?((?:tfc|tfp\\w*):[\\w./-]+)\\.png(?=['\"\\s,}]|$)",
        Pattern.MULTILINE);
    private static final Pattern OURS = Pattern.compile("(?:tfc|tfp\\w*):.+");
    private static final int SHOWN = 20;

    private final Set<String> models = new HashSet<>();
    private final Set<String> textures = new HashSet<>();
    /** Unresolved reference to the first file that makes it. */
    private final SortedMap<String, String> missing = new TreeMap<>();

    private ModelRefGuard() {
    }

    /** Throws a {@link DatagenException} that lists the unresolved references. */
    public static void check(OutputTree out) {
        SortedMap<String, String> missing = unresolved(out);
        if (!missing.isEmpty()) {
            StringBuilder b = new StringBuilder(missing.size() + " model/texture references do not resolve in the pack:");
            missing.entrySet().stream().limit(SHOWN).forEach(e -> b.append("\n  ").append(e.getKey()).append(" in ").append(e.getValue()));
            throw new DatagenException(b.toString());
        }
    }

    /** Every unresolved reference ({@code model tfp:block/x}, {@code texture tfp:block/x}) with a file that makes it. */
    static SortedMap<String, String> unresolved(OutputTree out) {
        ModelRefGuard g = new ModelRefGuard();
        SortedMap<String, byte[]> files = out.files();
        for (String f : files.keySet()) {
            if (yaml(f)) {
                YAML_GENERATED.matcher(new String(files.get(f), StandardCharsets.UTF_8)).results()
                    .forEach(r -> g.models.add(r.group(2)));
            }
            Matcher m = PACK_FILE.matcher(f);
            if (m.matches()) {
                String id = m.group(1) + ":" + m.group(3);
                if (m.group(2).equals("models") && m.group(4).equals("json")) {
                    g.models.add(id);
                } else if (m.group(2).equals("textures") && m.group(4).equals("png")) {
                    g.textures.add(id);
                }
            }
        }
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            String f = e.getKey();
            if (yaml(f)) {
                String text = new String(e.getValue(), StandardCharsets.UTF_8);
                YAML_MODEL.matcher(text).results().forEach(r -> g.model(r.group(1), f));
                YAML_IMAGE.matcher(text).results().forEach(r -> g.texture(r.group(1), f));
                continue;
            }
            Matcher m = PACK_FILE.matcher(f);
            if (m.matches() && m.group(4).equals("json")) {
                JsonElement json = Json.parse(new String(e.getValue(), StandardCharsets.UTF_8), f);
                switch (m.group(2)) {
                    case "models" -> g.modelFile(json.getAsJsonObject(), f);
                    case "items" -> g.strings(json, "model", v -> g.model(v, f));
                    case "font" -> g.strings(json, "file", v -> g.texture(v.replaceFirst("\\.png$", ""), f));
                    default -> { }
                }
            }
        }
        return g.missing;
    }

    private static boolean yaml(String file) {
        return file.endsWith(".yml") && (file.startsWith("craftengine/") || file.startsWith("visuals/"));
    }

    private void modelFile(JsonObject json, String file) {
        if (json.has("parent")) {
            model(json.get("parent").getAsString(), file);
        }
        if (json.has("textures")) {
            for (JsonElement t : json.getAsJsonObject("textures").asMap().values()) {
                // 26.x also takes an object {"sprite": id, ...}
                texture((t.isJsonObject() ? t.getAsJsonObject().get("sprite") : t).getAsString(), file);
            }
        }
        // model overrides (legacy item models)
        if (json.has("overrides")) {
            strings(json.get("overrides"), "model", v -> model(v, file));
        }
    }

    /** Every string under {@code key}, at any depth. */
    private void strings(JsonElement e, String key, java.util.function.Consumer<String> use) {
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> strings(c, key, use));
        } else if (e.isJsonObject()) {
            e.getAsJsonObject().asMap().forEach((k, v) -> {
                if (k.equals(key) && v.isJsonPrimitive()) {
                    use.accept(v.getAsString());
                } else {
                    strings(v, key, use);
                }
            });
        }
    }

    private void model(String id, String file) {
        if (OURS.matcher(id).matches() && !models.contains(id)) {
            missing.putIfAbsent("model " + id, file);
        }
    }

    private void texture(String id, String file) {
        if (OURS.matcher(id).matches() && !textures.contains(id)) {
            missing.putIfAbsent("texture " + id, file);
        }
    }
}
