/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/util/tracker/WeatherHelpers.java @ c3b4d9536 (placeSnowOrSnowPileAt, removeSnowAt),
 * file: src/main/java/net/dries007/tfc/common/blocks/plant/KrummholzBlock.java @ c3b4d9536 (updateFreezingInColumn)
 */
package dev.tfp.paper.weather;

import dev.tfp.core.krummholz.KrummholzRules;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import org.bukkit.block.Block;

/** PAR-DECO-36: falling and melting snow covers and uncovers a whole krummholz column. Region thread of the column. */
final class KrummholzSnow {
    private static final String SNOWY = "snowy";
    private static volatile KrummholzSnow installed;

    private final CustomBlocks blocks;

    KrummholzSnow(CustomBlocks blocks) {
        this.blocks = blocks;
    }

    /** The instance the snow service uses, or null without CraftEngine. */
    static KrummholzSnow get() {
        return installed;
    }

    static void install(KrummholzSnow instance) {
        installed = instance;
    }

    private Optional<BlockStateRef> krummholz(Block block) {
        return blocks.stateAt(block).filter(s -> KrummholzRules.isKrummholz(s.id()));
    }

    /**
     * The column at the weather's surface position: the block there (a tip without collision is below the heightmap's first
     * air block) or the one below it. Returns the number of blocks changed.
     */
    int weather(Block surface, boolean frozen) {
        Block top = krummholz(surface).isPresent() ? surface : surface.getRelative(0, -1, 0);
        if (krummholz(top).isEmpty()) {
            return 0;
        }
        var offsets = KrummholzRules.freezing(frozen, o -> krummholz(top.getRelative(0, o, 0)).isPresent(),
            o -> krummholz(top.getRelative(0, o, 0)).map(s -> Boolean.parseBoolean(s.properties().get(SNOWY))).orElse(false));
        for (int offset : offsets) {
            Block block = top.getRelative(0, offset, 0);
            BlockStateRef state = krummholz(block).orElseThrow();
            SortedMap<String, String> properties = new TreeMap<>(state.properties());
            properties.put(SNOWY, Boolean.toString(frozen));
            blocks.place(block, new BlockStateRef(state.id(), properties), false);
        }
        return offsets.size();
    }
}
