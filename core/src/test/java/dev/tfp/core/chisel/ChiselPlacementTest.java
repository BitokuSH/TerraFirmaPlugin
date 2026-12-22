/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.chisel;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.chisel.ChiselPlacement.Context;
import dev.tfp.core.chisel.ChiselPlacement.Facing;
import dev.tfp.core.chisel.ChiselPlacement.Stair;
import dev.tfp.core.chisel.ChiselRules.HitFace;
import dev.tfp.core.chisel.ChiselRules.SlabHalf;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChiselPlacementTest {
    private static Context context(HitFace face, double y, Map<Facing, Stair> stairs) {
        return new Context(face, y, Facing.NORTH, false, stairs);
    }

    @Test
    void smoothKeepsTheRecipesState() {
        assertThat(ChiselPlacement.properties(ChiselMode.SMOOTH, Map.of(), context(HitFace.UP, 1, Map.of()))).isEmpty();
        assertThat(ChiselPlacement.properties(ChiselMode.SMOOTH, Map.of("axis", "x"), context(HitFace.UP, 1, Map.of())))
            .isEqualTo(Map.of("axis", "x"));
    }

    @Test
    void slabTakesTheHalfOfTheHit() {
        assertThat(ChiselPlacement.properties(ChiselMode.SLAB, Map.of(), context(HitFace.UP, 1, Map.of())))
            .isEqualTo(Map.of("type", "bottom", "waterlogged", "false"));
        assertThat(ChiselPlacement.properties(ChiselMode.SLAB, Map.of(), context(HitFace.DOWN, 0, Map.of())))
            .containsEntry("type", "top");
        assertThat(ChiselPlacement.properties(ChiselMode.SLAB, Map.of(), context(HitFace.EAST, 0.5, Map.of())))
            .containsEntry("type", "bottom");
        assertThat(ChiselPlacement.properties(ChiselMode.SLAB, Map.of(), context(HitFace.EAST, 0.51, Map.of())))
            .containsEntry("type", "top");
    }

    @Test
    void stairFacesThePlayersDirectionAndKeepsWater() {
        Context wet = new Context(HitFace.SOUTH, 0.9, Facing.WEST, true, Map.of());
        assertThat(ChiselPlacement.properties(ChiselMode.STAIR, Map.of(), wet)).isEqualTo(
            Map.of("facing", "west", "half", "top", "shape", "straight", "waterlogged", "true"));
    }

    @Test
    void stairBehindMakesAnOuterCorner() {
        assertThat(shape(Map.of(Facing.NORTH, bottom(Facing.WEST)))).isEqualTo("outer_left");
        assertThat(shape(Map.of(Facing.NORTH, bottom(Facing.EAST)))).isEqualTo("outer_right");
    }

    @Test
    void stairInFrontMakesAnInnerCorner() {
        assertThat(shape(Map.of(Facing.SOUTH, bottom(Facing.WEST)))).isEqualTo("inner_left");
        assertThat(shape(Map.of(Facing.SOUTH, bottom(Facing.EAST)))).isEqualTo("inner_right");
    }

    @Test
    void parallelOrOtherHalfStairsKeepItStraight() {
        assertThat(shape(Map.of(Facing.NORTH, bottom(Facing.NORTH)))).isEqualTo("straight");
        assertThat(shape(Map.of(Facing.NORTH, bottom(Facing.SOUTH)))).isEqualTo("straight");
        assertThat(shape(Map.of(Facing.NORTH, new Stair(Facing.WEST, SlabHalf.TOP)))).isEqualTo("straight");
    }

    @Test
    void aStraightRunWithTheSideNeighbourDoesNotTurn() {
        // outer: the side opposite the back stair's facing; inner: the side of the front stair's facing
        assertThat(shape(Map.of(Facing.NORTH, bottom(Facing.WEST), Facing.EAST, bottom(Facing.NORTH)))).isEqualTo("straight");
        assertThat(shape(Map.of(Facing.NORTH, bottom(Facing.WEST), Facing.WEST, bottom(Facing.NORTH)))).isEqualTo("outer_left");
        assertThat(shape(Map.of(Facing.SOUTH, bottom(Facing.WEST), Facing.WEST, bottom(Facing.NORTH)))).isEqualTo("straight");
    }

    @Test
    void facingFollowsTheYaw() {
        assertThat(Facing.fromYaw(0)).isEqualTo(Facing.SOUTH);
        assertThat(Facing.fromYaw(90)).isEqualTo(Facing.WEST);
        assertThat(Facing.fromYaw(180)).isEqualTo(Facing.NORTH);
        assertThat(Facing.fromYaw(-180)).isEqualTo(Facing.NORTH);
        assertThat(Facing.fromYaw(-90)).isEqualTo(Facing.EAST);
        assertThat(Facing.fromYaw(44.9f)).isEqualTo(Facing.SOUTH);
        assertThat(Facing.fromYaw(45)).isEqualTo(Facing.WEST);
        assertThat(Facing.fromYaw(-45.1f)).isEqualTo(Facing.EAST);
    }

    @Test
    void modesAreFoundWhateverTheNamespace() {
        assertThat(ChiselMode.byPath("tfp:slab")).contains(ChiselMode.SLAB);
        assertThat(ChiselMode.byPath("tfc:stair")).contains(ChiselMode.STAIR);
        assertThat(ChiselMode.byPath("smooth")).contains(ChiselMode.SMOOTH);
        assertThat(ChiselMode.byPath("tfp:other")).isEmpty();
    }

    private static Stair bottom(Facing facing) {
        return new Stair(facing, SlabHalf.BOTTOM);
    }

    private static String shape(Map<Facing, Stair> stairs) {
        return ChiselPlacement.stairShape(Facing.NORTH, SlabHalf.BOTTOM, stairs);
    }
}
