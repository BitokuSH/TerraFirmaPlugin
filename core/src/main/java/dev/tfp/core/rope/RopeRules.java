/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/{AbstractRopeBlock,GroundedRopeBlock,HangingRopeBlock,RopeAnchorBlock}.java @ c3b4d9536,
 * src/main/java/net/dries007/tfc/common/items/RopeItem.java @ c3b4d9536
 */
package dev.tfp.core.rope;

import dev.tfp.core.world.Direction;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PAR-DECO-10: TFC's rope rules as pure code over a {@link RopeWorld}: what keeps a rope attached, how a stack of rope is
 * thrown from an anchor ({@code RopeItem.placeRopes}, same cursor moves and order of checks), which blocks a recalled rope
 * gives back ({@code AbstractRopeBlock.recallRope}) and which rope falls when a rope or anchor goes.
 */
public final class RopeRules {
    /** {@code Direction.Plane.HORIZONTAL} order, used by {@code HangingRopeBlock.getStateForPlacement}. */
    public static final List<Direction> HORIZONTAL = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private RopeRules() {
    }

    /** A rope block put at a position. */
    public record Placement(int x, int y, int z, RopeCell cell) {
    }

    /**
     * The result of throwing a stack of rope.
     *
     * @param anchorFacing the facing the anchor at the origin is re-aligned to (the throw direction), or null when the origin
     *                     is not an anchor (a rock spike is turned into its anchor by the caller first)
     * @param ropes        the ropes in the order they are placed
     */
    public record Throw(Direction anchorFacing, List<Placement> ropes) {
        /** The number of rope items a survival player loses. */
        public int used() {
            return ropes.size();
        }
    }

    private enum Run { HORIZONTAL, VERTICAL, SLOPE }

    /** {@code AbstractRopeBlock.isBlockBelowSturdy}: {@code !level.getBlockState(pos.below()).canBeReplaced()}. */
    private static boolean belowSturdy(RopeWorld w, int x, int y, int z) {
        return !w.get(x, y - 1, z).replaceable();
    }

    /** {@code HangingRopeBlock.isAttached}. */
    public static boolean hangingAttached(RopeWorld w, int x, int y, int z, Direction facing) {
        if (w.get(x, y + 1, z).kind() == RopeCell.Kind.HANGING) {
            return true;
        }
        RopeCell rel = w.get(x + facing.dx(), y + 1, z + facing.dz());
        return (rel.kind() == RopeCell.Kind.GROUNDED && rel.facing() == facing)
            || (rel.kind() == RopeCell.Kind.ANCHOR && rel.facing() == facing.opposite());
    }

    /** {@code GroundedRopeBlock.isAttached}. */
    public static boolean groundedAttached(RopeWorld w, int x, int y, int z, Direction facing, boolean ascending) {
        int ox = x + facing.dx();
        int oy = y;
        int oz = z + facing.dz();
        if (ascending) {
            RopeCell above = w.get(x, y + 1, z);
            if (above.kind() == RopeCell.Kind.HANGING && above.facing() == facing) {
                return belowSturdy(w, x, y, z);
            }
            oy++;
        }
        RopeCell off = w.get(ox, oy, oz);
        return belowSturdy(w, x, y, z) && ((off.kind() == RopeCell.Kind.GROUNDED && off.facing() == facing)
            || (off.kind() == RopeCell.Kind.ANCHOR && off.facing() == facing.opposite()));
    }

    /** {@code RopeAnchorBlock.canSurvive}: a sturdy top face (centre support) below. */
    public static boolean anchorCanSurvive(RopeWorld w, int x, int y, int z) {
        return w.get(x, y - 1, z).sturdyTop();
    }

    /** {@code canSurvive} of any rope cell at a position. */
    public static boolean canSurvive(RopeWorld w, int x, int y, int z, RopeCell cell) {
        return switch (cell.kind()) {
            case HANGING -> hangingAttached(w, x, y, z, cell.facing());
            case GROUNDED -> groundedAttached(w, x, y, z, cell.facing(), cell.ascending());
            case ANCHOR -> anchorCanSurvive(w, x, y, z);
            case OTHER -> true;
        };
    }

    /** {@code HangingRopeBlock.getStateForPlacement}: the first horizontal facing it is attached with, or null. */
    public static Direction hangingPlacement(RopeWorld w, int x, int y, int z) {
        for (Direction d : HORIZONTAL) {
            if (hangingAttached(w, x, y, z, d)) {
                return d;
            }
        }
        return null;
    }

    /** {@code GroundedRopeBlock.getStateForPlacement}: flat first, then ascending, facing the player; null when neither holds. */
    public static RopeCell groundedPlacement(RopeWorld w, int x, int y, int z, Direction playerFacing) {
        if (groundedAttached(w, x, y, z, playerFacing, false)) {
            return RopeCell.grounded(playerFacing, false);
        }
        if (groundedAttached(w, x, y, z, playerFacing, true)) {
            return RopeCell.grounded(playerFacing, true);
        }
        return null;
    }

    /** {@code RopeAnchorBlock.updateShape} for the neighbour below: the anchor breaks when its support is not sturdy. */
    public static boolean anchorBreaksWhenBelowChanges(RopeCell below) {
        return !below.sturdyTop();
    }

    /**
     * {@code RopeAnchorBlock.onRemove}: the rope position that is destroyed (with drops) when an anchor facing {@code facing}
     * at the given position is removed, if a rope block is there.
     */
    public static Placement ropeAfterAnchorRemoved(RopeWorld w, int x, int y, int z, Direction facing) {
        return ropeAt(w, x + facing.dx(), y - 1, z + facing.dz());
    }

    /** {@code GroundedRopeBlock.onRemove}: the rope destroyed when a grounded rope facing {@code facing} is removed. */
    public static Placement ropeAfterGroundedRemoved(RopeWorld w, int x, int y, int z, Direction facing) {
        Direction o = facing.opposite();
        return ropeAt(w, x + o.dx(), y - 1, z + o.dz());
    }

    private static Placement ropeAt(RopeWorld w, int x, int y, int z) {
        RopeCell c = w.get(x, y, z);
        return c.isRope() ? new Placement(x, y, z, c) : null;
    }

    /** {@code RopeAnchorBlock.isRopeAttached}. */
    public static boolean anchorHasRope(RopeWorld w, int x, int y, int z, Direction facing) {
        return attachedRope(w.get(x + facing.dx(), y - 1, z + facing.dz()), facing)
            || attachedRope(w.get(x + facing.dx(), y, z + facing.dz()), facing);
    }

    private static boolean attachedRope(RopeCell c, Direction anchorFacing) {
        return (c.kind() == RopeCell.Kind.GROUNDED || c.kind() == RopeCell.Kind.HANGING) && c.facing() == anchorFacing.opposite();
    }

    /** {@code RopeItem.canRopeReplace}: {@code state.canBeReplaced() && state.getFluidState().isEmpty()}. */
    public static boolean canRopeReplace(RopeCell c) {
        return c.replaceable() && !c.hasFluid();
    }

    /** {@code continuesLine}: a rope that faces back at the anchor's direction. */
    private static boolean continuesLine(RopeCell c, Direction dir) {
        return c.isRope() && c.facing() == dir.opposite();
    }

    /**
     * {@code AbstractRopeBlock.recallRope}: the positions of the rope that hangs from the anchor (or rope) at the given
     * position, nearest the anchor first; the caller destroys them in reverse order (far end first) and gives one rope each.
     * Empty when the start is not a rope.
     */
    public static List<int[]> recall(RopeWorld w, int x, int y, int z, Direction dir) {
        List<int[]> out = new ArrayList<>(32);
        RopeCell state = w.get(x, y, z);
        if (!state.isRope()) {
            return out;
        }
        while (true) {
            if (state.kind() == RopeCell.Kind.HANGING) {
                y--;
                state = w.get(x, y, z);
                if (continuesLine(state, dir)) {
                    out.add(new int[] {x, y, z});
                } else {
                    break;
                }
            } else {
                x += dir.dx();
                z += dir.dz();
                state = w.get(x, y, z);
                if (!continuesLine(state, dir)) {
                    y--;
                    state = w.get(x, y, z);
                    if (continuesLine(state, dir)) {
                        out.add(new int[] {x, y, z});
                    } else {
                        break;
                    }
                } else {
                    out.add(new int[] {x, y, z});
                }
            }
        }
        return out;
    }

    /** A world that reads the ropes planned so far before the real one (TFC places each block before the next check). */
    private static final class Overlay implements RopeWorld {
        private final RopeWorld base;
        private final Map<Long, RopeCell> placed = new HashMap<>();

        Overlay(RopeWorld base) {
            this.base = base;
        }

        private static long key(int x, int y, int z) {
            return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
        }

        @Override
        public RopeCell get(int x, int y, int z) {
            RopeCell c = placed.get(key(x, y, z));
            return c != null ? c : base.get(x, y, z);
        }

        void put(int x, int y, int z, RopeCell c) {
            placed.put(key(x, y, z), c);
        }
    }

    /**
     * {@code RopeItem.placeRopes}: throws {@code count} rope items from the anchor at the origin in direction {@code dir} (the
     * player's horizontal direction). The cursor starts one block out from the origin; for each item it places a hanging rope
     * where there is a drop of two blocks, a sloped one where there is a ledge, and a flat one on the ground, stopping
     * entirely when a rope placed there could not survive. Returns the placed ropes in order; the caller applies them.
     *
     * @param originIsAnchor true when the origin block is a rope anchor or a spike that has become one: it is re-aligned to
     *                       face {@code dir} (see {@link Throw#anchorFacing})
     */
    public static Throw throwRope(RopeWorld base, int ox, int oy, int oz, Direction dir, int count, boolean originIsAnchor) {
        if (dir.dy() != 0) {
            throw new IllegalArgumentException("horizontal direction expected: " + dir);
        }
        Overlay w = new Overlay(base);
        List<Placement> ropes = new ArrayList<>();
        RopeCell hanging = RopeCell.hanging(dir.opposite());
        RopeCell horizontal = RopeCell.grounded(dir.opposite(), false);
        RopeCell slope = RopeCell.grounded(dir.opposite(), true);
        if (originIsAnchor) {
            w.put(ox, oy, oz, RopeCell.anchor(dir));
        }
        int x = ox + dir.dx();
        int y = oy;
        int z = oz + dir.dz();
        Run previous = Run.HORIZONTAL;
        for (int i = 0; i < count; i++) {
            RopeCell state = w.get(x, y, z);
            if (!canRopeReplace(state)) {
                continue;
            }
            if (previous == Run.VERTICAL) {
                RopeCell below = w.get(x, y - 1, z);
                if (canRopeReplace(below)) {
                    if (!canSurvive(w, x, y, z, hanging)) {
                        break;
                    }
                    put(w, ropes, x, y, z, hanging);
                    y--;
                } else {
                    if (!canSurvive(w, x, y, z, slope)) {
                        break;
                    }
                    put(w, ropes, x, y, z, slope);
                    previous = Run.SLOPE;
                    x += dir.dx();
                    z += dir.dz();
                }
            } else {
                y--;
                state = w.get(x, y, z);
                if (canRopeReplace(state)) {
                    // the cursor stays one block down: the rope goes into the open block below the clicked level
                    RopeCell twoBelow = w.get(x, y - 1, z);
                    if (canRopeReplace(twoBelow)) {
                        if (!canSurvive(w, x, y, z, hanging)) {
                            break;
                        }
                        put(w, ropes, x, y, z, hanging);
                        y--;
                        previous = Run.VERTICAL;
                    } else {
                        if (!canSurvive(w, x, y, z, slope)) {
                            break;
                        }
                        put(w, ropes, x, y, z, slope);
                        previous = Run.SLOPE;
                        x += dir.dx();
                        z += dir.dz();
                    }
                } else {
                    y++;
                    state = w.get(x, y, z);
                    if (canRopeReplace(state)) {
                        if (!canSurvive(w, x, y, z, horizontal)) {
                            break;
                        }
                        put(w, ropes, x, y, z, horizontal);
                        previous = Run.HORIZONTAL;
                        x += dir.dx();
                        z += dir.dz();
                    }
                }
            }
        }
        return new Throw(originIsAnchor ? dir : null, ropes);
    }

    private static void put(Overlay w, List<Placement> ropes, int x, int y, int z, RopeCell c) {
        w.put(x, y, z, c);
        ropes.add(new Placement(x, y, z, c));
    }
}
