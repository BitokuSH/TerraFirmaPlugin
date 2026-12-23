/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/WattleBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/blocks/StainedWattleBlock.java @ c3b4d9536
 */
package dev.tfp.paper.wattle;

import dev.tfp.paper.integration.BlockStateRef;
import java.util.Optional;
import org.bukkit.block.BlockFace;

/** PAR-DECO-40: what a right click does to a wattle block (TFC's {@code useItemOn} of both wattle classes). */
final class WattleRules {
    static final String FRAME = "tfp:wattle";
    static final String UNSTAINED = "tfp:wattle/unstained";
    private static final String PREFIX = "tfp:wattle/";
    private static final double TOP = 0.75;
    private static final double BOTTOM = 0.25;

    /** What the player holds. {@code dye} is the colour of a vanilla dye, else null. */
    record Held(boolean empty, boolean rod, boolean daub, String dye, int count) {
    }

    enum Effect { WEAVE, DAUB, ADD_STICK, TAKE_STICK, DYE }

    /** The new state, how many held items it takes and what happened. */
    record Change(BlockStateRef state, int consume, Effect effect) {
    }

    private WattleRules() {
    }

    static boolean isWattle(String id) {
        return id.equals(FRAME) || id.startsWith(PREFIX);
    }

    /** @param x, y, z the hit point inside the block, 0 to 1 */
    static Optional<Change> use(BlockStateRef state, Held held, boolean sneaking, BlockFace face, double x, double y, double z) {
        boolean frame = state.id().equals(FRAME);
        boolean woven = frame && flag(state, "woven");
        if (frame && !flag(state, "waterlogged")) {
            if (!woven && held.rod() && held.count() >= 4) {
                return Optional.of(new Change(state.with("woven", "true"), 4, Effect.WEAVE));
            }
            if (woven && held.daub()) {
                BlockStateRef daubed = BlockStateRef.of(UNSTAINED);
                for (String side : new String[] {"top", "bottom", "left", "right"}) {
                    daubed = daubed.with(side, Boolean.toString(flag(state, side)));
                }
                return Optional.of(new Change(daubed, 1, Effect.DAUB));
            }
        }
        if (held.empty() && sneaking) {
            return side(state, face, x, y, z, true).map(s -> new Change(s, 0, Effect.TAKE_STICK));
        }
        if (held.rod()) {
            return side(state, face, x, y, z, false).map(s -> new Change(s, 1, Effect.ADD_STICK));
        }
        if (!frame && held.dye() != null && !state.id().equals(PREFIX + held.dye())) {
            BlockStateRef dyed = BlockStateRef.of(PREFIX + held.dye());
            for (String side : new String[] {"top", "bottom", "left", "right"}) {
                dyed = dyed.with(side, Boolean.toString(flag(state, side)));
            }
            return Optional.of(new Change(dyed, 1, Effect.DYE));
        }
        return Optional.empty();
    }

    /** The state with the stick at the clicked spot added ({@code remove} false) or taken (true); a side face only. */
    private static Optional<BlockStateRef> side(BlockStateRef state, BlockFace face, double x, double y, double z,
            boolean remove) {
        if (face == BlockFace.UP || face == BlockFace.DOWN) {
            return Optional.empty();
        }
        double horizontal = face == BlockFace.NORTH || face == BlockFace.SOUTH ? x : z;
        String side;
        if (y > TOP && flag(state, "top") == remove) {
            side = "top";
        } else if (y < BOTTOM && flag(state, "bottom") == remove) {
            side = "bottom";
        } else if (horizontal < 0.5 && flag(state, "left") == remove) {
            side = "left";
        } else if (horizontal > 0.5 && flag(state, "right") == remove) {
            side = "right";
        } else {
            return Optional.empty();
        }
        return Optional.of(state.with(side, Boolean.toString(!remove)));
    }

    private static boolean flag(BlockStateRef state, String name) {
        return Boolean.parseBoolean(state.properties().getOrDefault(name, "false"));
    }
}
