/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/rock/AqueductBlock.java @ c3b4d9536
 */
package dev.tfp.paper.aqueduct;

import dev.tfp.paper.integration.BlockStateRef;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.block.BlockFace;

/** PAR-DECO-39: TFC's {@code updateOpenSides} and {@code tick} of the aqueduct, on a view of the four neighbours. */
final class AqueductRules {
    static final String PREFIX = "tfp:rock/aqueduct/";
    static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    /**
     * A neighbour: {@code aqueduct} is its state (null for another block), {@code source} whether it is a water source or
     * falling water, {@code known} false when this thread cannot read it.
     */
    record Neighbour(BlockStateRef aqueduct, boolean source, boolean known) {
    }

    @FunctionalInterface
    interface Around {
        Neighbour at(BlockFace side);
    }

    private AqueductRules() {
    }

    static boolean isAqueduct(String id) {
        return id.startsWith(PREFIX);
    }

    /** The new state, or empty when nothing changes or a neighbour cannot be read. */
    static Optional<BlockStateRef> update(BlockStateRef state, Around around) {
        Neighbour[] near = new Neighbour[SIDES.length];
        for (int i = 0; i < SIDES.length; i++) {
            near[i] = around.at(SIDES[i]);
            if (!near[i].known()) {
                return Optional.empty();
            }
        }
        boolean[] open = new boolean[SIDES.length];
        int count = 0;
        int last = 0;
        for (int i = 0; i < SIDES.length; i++) {
            open[i] = near[i].aqueduct() != null;
            if (open[i]) {
                count++;
                last = i;
            }
        }
        if (count == 1) {
            open[(last + 2) % 4] = true; // a single neighbour: a straight aqueduct
        }
        BlockStateRef next = state;
        for (int i = 0; i < SIDES.length; i++) {
            next = next.with(name(SIDES[i]), Boolean.toString(open[i]));
        }
        if (flag(state, "waterlogged")) {
            int from = index(state.properties().getOrDefault("facing", "north"));
            Neighbour source = near[from];
            boolean valid = open[from] && (source.aqueduct() != null
                ? flag(source.aqueduct(), "waterlogged") && index(source.aqueduct().properties().get("facing")) != (from + 2) % 4
                : source.source());
            if (!valid) {
                next = next.with("waterlogged", "false");
            }
        } else {
            for (int i = 0; i < SIDES.length; i++) {
                if (!open[i]) {
                    continue;
                }
                Neighbour n = near[i];
                int back = (i + 2) % 4;
                boolean feeds = n.aqueduct() != null
                    ? flag(n.aqueduct(), name(SIDES[back])) && flag(n.aqueduct(), "waterlogged")
                        && index(n.aqueduct().properties().get("facing")) != back
                    : n.source();
                if (feeds) {
                    next = next.with("facing", name(SIDES[i])).with("waterlogged", "true");
                    break;
                }
            }
        }
        return next.equals(state) ? Optional.empty() : Optional.of(next);
    }

    static String name(BlockFace side) {
        return side.name().toLowerCase(Locale.ROOT);
    }

    private static int index(String side) {
        for (int i = 0; i < SIDES.length; i++) {
            if (name(SIDES[i]).equals(side)) {
                return i;
            }
        }
        return 0;
    }

    private static boolean flag(BlockStateRef state, String property) {
        return Boolean.parseBoolean(state.properties().getOrDefault(property, "false"));
    }
}
