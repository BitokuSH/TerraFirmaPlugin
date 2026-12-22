/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.rope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.tfp.core.rope.RopeRules.Placement;
import dev.tfp.core.rope.RopeRules.Throw;
import dev.tfp.core.world.Direction;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * PAR-DECO-10: the rope rules traced by hand against TFC's {@code RopeItem.placeRopes}, {@code recallRope} and the three
 * {@code canSurvive} methods. Scenario: a ground at y 63 (x 0..2) ends in a shaft at x 3..; the shaft floor is at y 60.
 */
class RopeRulesTest {
    private static final Direction EAST = Direction.EAST;
    private static final Direction WEST = Direction.WEST;

    /** A mutable test world: solid ground and shaft floor, everything else air. */
    private static final class Grid implements RopeWorld {
        final Map<String, RopeCell> cells = new HashMap<>();
        final int floor;

        Grid(int floor) {
            this.floor = floor;
        }

        void set(int x, int y, int z, RopeCell c) {
            cells.put(x + "," + y + "," + z, c);
        }

        @Override
        public RopeCell get(int x, int y, int z) {
            RopeCell c = cells.get(x + "," + y + "," + z);
            if (c != null) {
                return c;
            }
            if (z != 0) {
                return RopeCell.AIR;
            }
            if (x <= 2 && y <= 63 && y >= floor) {
                return RopeCell.SOLID;
            }
            return y <= floor && x >= 3 ? RopeCell.SOLID : RopeCell.AIR;
        }
    }

    private static Grid shaft() {
        Grid g = new Grid(60);
        g.set(0, 64, 0, RopeCell.anchor(EAST));
        return g;
    }

    private static void apply(Grid g, Throw t) {
        for (Placement p : t.ropes()) {
            g.set(p.x(), p.y(), p.z(), p.cell());
        }
    }

    @Test
    void flatThrowThenDropThenSlopeAtTheFloor() {
        Grid g = shaft();
        Throw t = RopeRules.throwRope(g, 0, 64, 0, EAST, 12, true);
        assertThat(t.anchorFacing()).isEqualTo(EAST);
        List<Placement> r = t.ropes();
        // (1,64) and (2,64) lie flat on the ground, facing back at the anchor
        assertThat(r.get(0)).isEqualTo(new Placement(1, 64, 0, RopeCell.grounded(WEST, false)));
        assertThat(r.get(1)).isEqualTo(new Placement(2, 64, 0, RopeCell.grounded(WEST, false)));
        // at x 3 the ground is gone two blocks down: hanging ropes from y 63 to 61
        assertThat(r.get(2)).isEqualTo(new Placement(3, 63, 0, RopeCell.hanging(WEST)));
        assertThat(r.get(3)).isEqualTo(new Placement(3, 62, 0, RopeCell.hanging(WEST)));
        // the floor (y 60) is one block below y 61: a sloped rope at 61, then the throw continues along it
        assertThat(r.get(4)).isEqualTo(new Placement(3, 61, 0, RopeCell.grounded(WEST, true)));
        assertThat(r.get(5)).isEqualTo(new Placement(4, 61, 0, RopeCell.grounded(WEST, false)));
        assertThat(t.used()).isEqualTo(12);
        // every placed rope survives once all of them are in place
        apply(g, t);
        for (Placement p : r) {
            assertThat(RopeRules.canSurvive(g, p.x(), p.y(), p.z(), p.cell())).as(p.toString()).isTrue();
        }
    }

    @Test
    void stopsWhenARopeCouldNotSurviveAndWastesNoMoreItems() {
        Grid g = new Grid(60);
        // no anchor at the origin: the first flat rope has nothing to hang from
        Throw t = RopeRules.throwRope(g, 0, 64, 0, EAST, 5, false);
        assertThat(t.ropes()).isEmpty();
        assertThat(t.anchorFacing()).isNull();
    }

    @Test
    void anItemIsWastedOnABlockedCursor() {
        Grid g = shaft();
        g.set(1, 64, 0, RopeCell.SOLID); // a block in the way at the first cursor position
        Throw t = RopeRules.throwRope(g, 0, 64, 0, EAST, 3, true);
        assertThat(t.ropes()).isEmpty();
    }

    @Test
    void fluidIsNotReplacedByRope() {
        Grid g = shaft();
        g.set(1, 64, 0, RopeCell.FLUID);
        assertThat(RopeRules.throwRope(g, 0, 64, 0, EAST, 2, true).ropes()).isEmpty();
    }

    @Test
    void recallListsTheRopeNearestTheAnchorFirst() {
        Grid g = shaft();
        apply(g, RopeRules.throwRope(g, 0, 64, 0, EAST, 6, true));
        List<int[]> line = RopeRules.recall(g, 0, 64, 0, EAST);
        assertThat(line).hasSize(6);
        assertThat(line.get(0)).containsExactly(1, 64, 0);
        assertThat(line.get(1)).containsExactly(2, 64, 0);
        assertThat(line.get(2)).containsExactly(3, 63, 0);
        assertThat(line.get(3)).containsExactly(3, 62, 0);
        assertThat(line.get(4)).containsExactly(3, 61, 0);
        assertThat(line.get(5)).containsExactly(4, 61, 0);
        assertThat(RopeRules.recall(g, 5, 70, 0, EAST)).isEmpty();
    }

    @Test
    void ropeOfAnotherDirectionIsNotPartOfTheLine() {
        Grid g = shaft();
        g.set(1, 64, 0, RopeCell.grounded(EAST, false)); // faces away: does not continue the line
        assertThat(RopeRules.recall(g, 0, 64, 0, EAST)).isEmpty();
    }

    @Test
    void removalCascades() {
        Grid g = shaft();
        apply(g, RopeRules.throwRope(g, 0, 64, 0, EAST, 6, true));
        // anchor removed: the block one out and one down is destroyed if it is a rope (here (1,63) is the ground)
        assertThat(RopeRules.ropeAfterAnchorRemoved(g, 0, 64, 0, EAST)).isNull();
        // a grounded rope facing west: the block opposite (east) and down is the floor, nothing falls
        assertThat(RopeRules.ropeAfterGroundedRemoved(g, 4, 61, 0, WEST)).isNull();
        g.set(1, 63, 0, RopeCell.hanging(WEST)); // a rope below and out from the anchor falls with it
        assertThat(RopeRules.ropeAfterAnchorRemoved(g, 0, 64, 0, EAST)).isNotNull();
    }

    @Test
    void anchorSurvivesOnASturdyTopOnly() {
        Grid g = shaft();
        assertThat(RopeRules.anchorCanSurvive(g, 1, 64, 0)).isTrue();
        assertThat(RopeRules.anchorCanSurvive(g, 5, 64, 0)).isFalse();
        assertThat(RopeRules.anchorBreaksWhenBelowChanges(RopeCell.AIR)).isTrue();
        assertThat(RopeRules.anchorBreaksWhenBelowChanges(RopeCell.SOLID)).isFalse();
    }

    @Test
    void placementPicksTheFirstHorizontalFacingThatIsAttached() {
        Grid g = new Grid(60);
        g.set(5, 70, 0, RopeCell.hanging(EAST));
        // a hanging rope under another hangs with any facing: NORTH is the first of the horizontal order
        assertThat(RopeRules.hangingPlacement(g, 5, 69, 0)).isEqualTo(Direction.NORTH);
        // beside an anchor that faces east at (4,70): the rope at (5,69) faces west (the anchor is to its west, up one)
        Grid h = new Grid(60);
        h.set(4, 70, 0, RopeCell.anchor(EAST));
        assertThat(RopeRules.hangingPlacement(h, 5, 69, 0)).isEqualTo(WEST);
        assertThat(RopeRules.hangingPlacement(h, 3, 69, 0)).isNull();
        // nothing to hang from
        assertThat(RopeRules.hangingPlacement(new Grid(60), 5, 69, 0)).isNull();
    }

    @Test
    void groundedPlacementTriesFlatThenAscending() {
        Grid g = shaft();
        assertThat(RopeRules.groundedPlacement(g, 1, 64, 0, EAST)).isNull(); // facing east: the anchor is behind, not in front
        assertThat(RopeRules.groundedPlacement(g, 1, 64, 0, WEST)).isEqualTo(RopeCell.grounded(WEST, false));
    }

    @Test
    void anchorHasRopeLooksAtBothHeights() {
        Grid g = shaft();
        assertThat(RopeRules.anchorHasRope(g, 0, 64, 0, EAST)).isFalse();
        g.set(1, 64, 0, RopeCell.grounded(WEST, false));
        assertThat(RopeRules.anchorHasRope(g, 0, 64, 0, EAST)).isTrue();
    }

    @Test
    void cellsValidateTheirFacing() {
        assertThatThrownBy(() -> RopeCell.hanging(Direction.UP)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RopeCell(RopeCell.Kind.OTHER, EAST, false, true, false, false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RopeRules.throwRope(shaft(), 0, 64, 0, Direction.DOWN, 1, true)).isInstanceOf(IllegalArgumentException.class);
    }
}
