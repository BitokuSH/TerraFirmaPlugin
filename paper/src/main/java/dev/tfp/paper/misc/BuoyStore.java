/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/BuoyBlock.java @ c3b4d9536 (primary; full list below)
 * file: src/main/java/net/dries007/tfc/common/blocks/BuoyBlock.java, blockentities/BuoyBlockEntity.java @ c3b4d9536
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
import org.bukkit.Chunk;
import org.bukkit.block.Block;

/** The trap line of every buoy of a chunk. A buoy with no record has no trap. Region thread of the chunk. */
final class BuoyStore {
    record Line(int ropes, boolean trap) {
        static final Line NONE = new Line(0, false);
    }

    static final ChunkDataKey<Map<Integer, Line>> KEY = new ChunkDataKey<>("misc/buoys",
        VersionedCodec.<Map<Integer, Line>>builder("buoys", 1).build((lines, out) -> {
            List<DataMap> list = new ArrayList<>();
            lines.forEach((pos, line) -> list.add(new DataMap().putInt("p", pos).putInt("r", line.ropes())
                .putInt("t", line.trap() ? 1 : 0)));
            out.putList("buoys", list);
        }, in -> {
            Map<Integer, Line> lines = new LinkedHashMap<>();
            for (DataMap m : in.getList("buoys")) {
                lines.put(m.requireInt("p"), new Line(m.requireInt("r"), m.requireInt("t") != 0));
            }
            return lines;
        }));

    private final ChunkDataStore store;

    BuoyStore(ChunkDataStore store) {
        this.store = store;
    }

    Line get(Block block) {
        return store.load(block.getChunk(), KEY).map(m -> m.getOrDefault(LightStore.pack(block), Line.NONE)).orElse(Line.NONE);
    }

    void put(Block block, Line line) {
        Chunk chunk = block.getChunk();
        Map<Integer, Line> lines = new LinkedHashMap<>(store.load(chunk, KEY).orElse(Map.of()));
        if (line.equals(Line.NONE)) {
            lines.remove(LightStore.pack(block));
        } else {
            lines.put(LightStore.pack(block), line);
        }
        if (lines.isEmpty()) {
            store.remove(chunk, KEY);
        } else {
            store.save(chunk, KEY, lines);
        }
    }
}
