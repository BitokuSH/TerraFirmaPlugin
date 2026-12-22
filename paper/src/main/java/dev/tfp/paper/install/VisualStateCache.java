/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.install;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * PAR-WORLD-70: CraftEngine's record of its automatic visual states ({@code cache/visual_block_states.json}, cache key to
 * vanilla state). An entry whose block no longer exists keeps its pool state reserved for good, so once CraftEngine's
 * demo pack ({@code default_assets}) is switched off its entries must go too: our plants and twigs need every state of the
 * tripwire, sugar cane and sapling pools. CraftEngine reads the file again at its next load when its time changed.
 *
 * <p>Blocking file I/O: {@code onLoad} only.
 */
final class VisualStateCache {
    static final String FILE = "CraftEngine/cache/visual_block_states.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private VisualStateCache() {
    }

    /** Whether {@code key} is an entry of the demo pack: {@code default:<block>...} or {@code <group>[id=default:<id>]}. */
    static boolean demo(String key) {
        return key.startsWith("default:") || key.contains("[id=default:");
    }

    /** Removes the demo pack's entries; returns how many there were (0: nothing written). */
    static int dropDemoEntries(Path pluginsDir) throws IOException {
        Path file = pluginsDir.resolve(FILE);
        if (!Files.isRegularFile(file)) {
            return 0;
        }
        JsonObject cache;
        try {
            cache = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            throw new IOException(file + " is no JSON object", e);
        }
        List<String> demo = cache.keySet().stream().filter(VisualStateCache::demo).toList();
        if (!demo.isEmpty()) {
            demo.forEach(cache::remove);
            AtomicFiles.write(file, GSON.toJson(cache).getBytes(StandardCharsets.UTF_8));
        }
        return demo.size();
    }
}
