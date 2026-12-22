/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ThatchBedBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blockentities/ThatchBedBlockEntity.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/util/InteractionManager.java @ c3b4d9536 (THATCH_BED_HIDES)
 */
package dev.tfp.paper.bed;

import dev.tfp.core.persist.DataMap;
import dev.tfp.core.persist.VersionedCodec;
import dev.tfp.paper.blockdata.ChunkDataKey;
import dev.tfp.paper.blockdata.ChunkDataStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.Chunk;
import org.bukkit.block.Block;

/**
 * The thatch beds of one chunk, keyed by the head block: what TFC keeps in {@code ThatchBedBlockEntity} (the two thatch
 * blocks and the hide). A vanilla bed with no record here is an ordinary bed. Region thread of the chunk.
 */
final class BedStore {
    /** @param headThatch and {@code footThatch} custom block ids; {@code hide} the serialized hide stack */
    record Bed(String headThatch, String footThatch, byte[] hide) {
    }

    static final ChunkDataKey<Map<Integer, Bed>> KEY = new ChunkDataKey<>("bed/thatch_beds",
        VersionedCodec.<Map<Integer, Bed>>builder("thatch_beds", 1).build((beds, out) -> {
            List<DataMap> list = new ArrayList<>();
            beds.forEach((pos, bed) -> list.add(new DataMap().putInt("p", pos).putString("h", bed.headThatch())
                .putString("f", bed.footThatch()).putBytes("i", bed.hide())));
            out.putList("beds", list);
        }, in -> {
            Map<Integer, Bed> beds = new LinkedHashMap<>();
            for (DataMap m : in.getList("beds")) {
                beds.put(m.requireInt("p"), new Bed(m.requireString("h"), m.requireString("f"), m.getBytes("i", new byte[0])));
            }
            return beds;
        }));

    private final ChunkDataStore store;

    BedStore(ChunkDataStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    static int pack(Block block) {
        return (block.getX() & 15) | (block.getZ() & 15) << 4 | (block.getY() + 2048) << 8;
    }

    private Map<Integer, Bed> load(Chunk chunk) {
        return new LinkedHashMap<>(store.load(chunk, KEY).orElse(Map.of()));
    }

    Optional<Bed> get(Block head) {
        return Optional.ofNullable(load(head.getChunk()).get(pack(head)));
    }

    void put(Block head, Bed bed) {
        Chunk chunk = head.getChunk();
        Map<Integer, Bed> beds = load(chunk);
        beds.put(pack(head), bed);
        store.save(chunk, KEY, beds);
    }

    void remove(Block head) {
        Chunk chunk = head.getChunk();
        Map<Integer, Bed> beds = load(chunk);
        if (beds.remove(pack(head)) == null) {
            return;
        }
        if (beds.isEmpty()) {
            store.remove(chunk, KEY);
        } else {
            store.save(chunk, KEY, beds);
        }
    }
}
