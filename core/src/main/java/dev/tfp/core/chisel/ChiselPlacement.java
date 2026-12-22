/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/player/ChiselMode.java @ c3b4d9536 (modifyStateForPlacement)
 */
package dev.tfp.core.chisel;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The block state a chisel mode places: TFC's {@code ChiselMode.modifyStateForPlacement}. Smoothing places the recipe's state,
 * a slab takes the half of the hit, and a stair faces the player's horizontal direction with the half of the hit and the corner
 * shape its neighbours give it (the game's stair rule, which TFC reaches through the stair block's own placement).
 *
 * <p>TFC evaluates the stair at the position <em>next to</em> the clicked block (it reuses the placement context), so its corner
 * shape is stale until a neighbour changes. Here the shape is evaluated at the chiseled block itself.
 *
 * <p>Pure and thread-safe.
 */
public final class ChiselPlacement {
    private ChiselPlacement() {}

    /** A horizontal direction, in clockwise order. */
    public enum Facing {
        NORTH, EAST, SOUTH, WEST;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public Facing opposite() {
            return values()[(ordinal() + 2) % 4];
        }

        public Facing counterClockwise() {
            return values()[(ordinal() + 3) % 4];
        }

        /** The game's {@code Direction.fromYRot}: yaw 0 is south, 90 west, 180 north, 270 east. */
        public static Facing fromYaw(float yaw) {
            return values()[((int) Math.floor(yaw / 90.0 + 0.5) + 2) & 3];
        }

        boolean sameAxis(Facing other) {
            return (ordinal() - other.ordinal()) % 2 == 0;
        }
    }

    /** A stair next to the chiseled block: what the corner rule reads of it. */
    public record Stair(Facing facing, ChiselRules.SlabHalf half) {
        public Stair {
            Objects.requireNonNull(facing, "facing");
            Objects.requireNonNull(half, "half");
        }
    }

    /**
     * What the placement depends on, captured at the click.
     *
     * @param face         the face that was hit
     * @param hitYOffset   the hit's height within the block, in {@code [0, 1]}
     * @param playerFacing the player's horizontal direction
     * @param waterlogged  whether the block holds water, which the result keeps
     * @param stairs       the stairs among the four horizontal neighbours
     */
    public record Context(ChiselRules.HitFace face, double hitYOffset, Facing playerFacing, boolean waterlogged,
                          Map<Facing, Stair> stairs) {
        public Context {
            Objects.requireNonNull(face, "face");
            Objects.requireNonNull(playerFacing, "playerFacing");
            stairs = Map.copyOf(stairs);
        }
    }

    /**
     * The properties of the placed state: the recipe's own, with those the mode sets.
     *
     * @param mode   the chisel mode
     * @param result the properties the recipe's result names (none in TFC's data)
     */
    public static Map<String, String> properties(ChiselMode mode, Map<String, String> result, Context context) {
        Map<String, String> out = new LinkedHashMap<>(result);
        if (mode == ChiselMode.SMOOTH) {
            return out;
        }
        ChiselRules.SlabHalf half = ChiselRules.slabHalf(context.face(), context.hitYOffset());
        String halfId = half == ChiselRules.SlabHalf.TOP ? "top" : "bottom";
        if (mode == ChiselMode.SLAB) {
            out.put("type", halfId);
        } else {
            out.put("facing", context.playerFacing().id());
            out.put("half", halfId);
            out.put("shape", stairShape(context.playerFacing(), half, context.stairs()));
        }
        out.put("waterlogged", Boolean.toString(context.waterlogged()));
        return out;
    }

    /** The game's stair corner rule: a stair behind makes an outer corner, a stair in front an inner one. */
    static String stairShape(Facing facing, ChiselRules.SlabHalf half, Map<Facing, Stair> stairs) {
        Stair back = stairs.get(facing);
        if (back != null && back.half() == half && !back.facing().sameAxis(facing)
                && canTurn(facing, half, stairs.get(back.facing().opposite()))) {
            return back.facing() == facing.counterClockwise() ? "outer_left" : "outer_right";
        }
        Stair front = stairs.get(facing.opposite());
        if (front != null && front.half() == half && !front.facing().sameAxis(facing)
                && canTurn(facing, half, stairs.get(front.facing()))) {
            return front.facing() == facing.counterClockwise() ? "inner_left" : "inner_right";
        }
        return "straight";
    }

    /** A stair in a straight run with its neighbour on that side does not turn. */
    private static boolean canTurn(Facing facing, ChiselRules.SlabHalf half, Stair side) {
        return side == null || side.facing() != facing || side.half() != half;
    }
}
