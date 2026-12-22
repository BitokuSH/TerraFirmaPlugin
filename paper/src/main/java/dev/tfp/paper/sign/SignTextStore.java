/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.sign;

import dev.tfp.core.persist.DataMap;
import dev.tfp.core.persist.VersionedCodec;
import dev.tfp.core.sign.SignText;
import dev.tfp.paper.blockdata.ChunkDataKey;
import dev.tfp.paper.blockdata.ChunkDataStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Chunk;
import org.bukkit.block.Block;

/** PAR-DECO-28: the text of every written sign of a chunk, in the chunk PDC. A sign with no record is blank. Region thread. */
final class SignTextStore {
    static final ChunkDataKey<Map<Integer, SignText>> KEY = new ChunkDataKey<>("sign/texts",
        VersionedCodec.<Map<Integer, SignText>>builder("sign_texts", 1).build((texts, out) -> {
            List<DataMap> list = new ArrayList<>();
            texts.forEach((pos, text) -> list.add(new DataMap().putInt("p", pos).putString("t", text.encode())));
            out.putList("signs", list);
        }, in -> {
            Map<Integer, SignText> texts = new LinkedHashMap<>();
            for (DataMap m : in.getList("signs")) {
                texts.put(m.requireInt("p"), SignText.decode(m.requireString("t")));
            }
            return texts;
        }));

    private final ChunkDataStore store;

    SignTextStore(ChunkDataStore store) {
        this.store = store;
    }

    static int pack(Block block) {
        return (block.getX() & 15) | (block.getZ() & 15) << 4 | (block.getY() + 2048) << 8;
    }

    static Block unpack(Chunk chunk, int packed) {
        return chunk.getWorld().getBlockAt(chunk.getX() << 4 | (packed & 15), (packed >> 8) - 2048,
            chunk.getZ() << 4 | (packed >> 4 & 15));
    }

    Map<Integer, SignText> all(Chunk chunk) {
        return store.load(chunk, KEY).orElse(Map.of());
    }

    SignText get(Block block) {
        return all(block.getChunk()).getOrDefault(pack(block), SignText.EMPTY);
    }

    void put(Block block, SignText text) {
        Chunk chunk = block.getChunk();
        Map<Integer, SignText> old = all(chunk);
        Map<Integer, SignText> texts = new LinkedHashMap<>(old);
        if (text.equals(SignText.EMPTY)) {
            texts.remove(pack(block));
        } else {
            texts.put(pack(block), text);
        }
        if (texts.equals(old)) {
            return;
        }
        if (texts.isEmpty()) {
            store.remove(chunk, KEY);
        } else {
            store.save(chunk, KEY, texts);
        }
    }
}
