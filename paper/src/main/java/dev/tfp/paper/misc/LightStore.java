/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCLightBlock.java @ c3b4d9536
 */
package dev.tfp.paper.misc;

import dev.tfp.core.persist.DataMap;
import dev.tfp.core.persist.VersionedCodec;
import dev.tfp.paper.blockdata.ChunkDataKey;
import dev.tfp.paper.blockdata.ChunkDataStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Chunk;
import org.bukkit.block.Block;

/** The removal time (world game time) of every light block of a chunk. Region thread of the chunk. */
final class LightStore {
    static final ChunkDataKey<Map<Integer, Long>> KEY = new ChunkDataKey<>("misc/lights",
        VersionedCodec.<Map<Integer, Long>>builder("lights", 1).build((lights, out) -> {
            List<DataMap> list = new ArrayList<>();
            lights.forEach((pos, due) -> list.add(new DataMap().putInt("p", pos).putString("d", Long.toString(due))));
            out.putList("lights", list);
        }, in -> {
            Map<Integer, Long> lights = new LinkedHashMap<>();
            for (DataMap m : in.getList("lights")) {
                lights.put(m.requireInt("p"), Long.parseLong(m.requireString("d")));
            }
            return lights;
        }));

    private final ChunkDataStore store;

    LightStore(ChunkDataStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    static int pack(Block block) {
        return (block.getX() & 15) | (block.getZ() & 15) << 4 | (block.getY() + 2048) << 8;
    }

    static Block unpack(Chunk chunk, int packed) {
        return chunk.getWorld().getBlockAt(chunk.getX() << 4 | (packed & 15), (packed >> 8) - 2048,
            chunk.getZ() << 4 | (packed >> 4 & 15));
    }

    Map<Integer, Long> all(Chunk chunk) {
        return new LinkedHashMap<>(store.load(chunk, KEY).orElse(Map.of()));
    }

    void put(Block block, long due) {
        Map<Integer, Long> lights = all(block.getChunk());
        lights.put(pack(block), due);
        store.save(block.getChunk(), KEY, lights);
    }

    void remove(Block block) {
        Map<Integer, Long> lights = all(block.getChunk());
        if (lights.remove(pack(block)) == null) {
            return;
        }
        if (lights.isEmpty()) {
            store.remove(block.getChunk(), KEY);
        } else {
            store.save(block.getChunk(), KEY, lights);
        }
    }
}
