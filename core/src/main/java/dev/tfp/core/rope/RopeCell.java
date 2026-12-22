/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/{AbstractRopeBlock,GroundedRopeBlock,HangingRopeBlock,RopeAnchorBlock}.java @ c3b4d9536
 */
package dev.tfp.core.rope;

import dev.tfp.core.world.Direction;

/**
 * PAR-DECO-10: what the rope rules need to know about one block position: a hanging rope, a grounded rope (flat or sloped),
 * a rope anchor, or anything else with its two relevant facts ({@code BlockState.canBeReplaced}, fluid, and a sturdy top
 * face for an anchor to stand on).
 *
 * @param facing    TFC's {@code HorizontalDirectionalBlock.FACING} of a rope or anchor (horizontal), null for other blocks
 * @param ascending TFC's {@code GroundedRopeBlock.ASCENDING}
 */
public record RopeCell(Kind kind, Direction facing, boolean ascending, boolean replaceable, boolean hasFluid, boolean sturdyTop) {
    public enum Kind { OTHER, HANGING, GROUNDED, ANCHOR }

    /** Air: replaceable, no fluid. */
    public static final RopeCell AIR = new RopeCell(Kind.OTHER, null, false, true, false, false);
    /** A full solid block: not replaceable, sturdy top. */
    public static final RopeCell SOLID = new RopeCell(Kind.OTHER, null, false, false, false, true);
    /** Water or lava source or flowing in a replaceable block: {@code canBeReplaced} but not {@code getFluidState().isEmpty()}. */
    public static final RopeCell FLUID = new RopeCell(Kind.OTHER, null, false, true, true, false);

    public RopeCell {
        if ((kind != Kind.OTHER) != (facing != null)) {
            throw new IllegalArgumentException("a rope or anchor has a facing, other blocks do not");
        }
        if (facing != null && facing.dy() != 0) {
            throw new IllegalArgumentException("facing is horizontal: " + facing);
        }
    }

    public static RopeCell hanging(Direction facing) {
        return new RopeCell(Kind.HANGING, facing, false, false, false, false);
    }

    public static RopeCell grounded(Direction facing, boolean ascending) {
        return new RopeCell(Kind.GROUNDED, facing, ascending, false, false, false);
    }

    public static RopeCell anchor(Direction facing) {
        return new RopeCell(Kind.ANCHOR, facing, false, false, false, false);
    }

    /** {@code state.getBlock() instanceof AbstractRopeBlock}. */
    public boolean isRope() {
        return kind != Kind.OTHER;
    }
}
