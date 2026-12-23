/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/client/render/blockentity/WindmillBlockEntityRenderer.java @ c3b4d9536 (the blade
 *       frame XN 90 / YN 90 + XN 90, blade i at -2 pi / count * i about x, the 0.0001 nudge against z-fighting),
 *       src/main/java/net/dries007/tfc/client/render/blockentity/WaterWheelBlockEntityRenderer.java @ c3b4d9536 (YN 90 for
 *       axis z)
 */
package dev.tfp.paper.rotation.spin;

import dev.tfp.core.rotation.RotationAxis;
import java.util.Objects;

/**
 * One display of a spinning block (PAR-MECH-29): its render item and how the model lies on the axis at angle 0.
 *
 * @param item  the render item id
 * @param kind  what it is
 * @param index the blade's slot index, 0 for the other kinds
 * @param count the windmill's blade count, 1 for the other kinds
 */
public record SpinPart(String item, Kind kind, int index, int count) {
    /** The power models are written this many times smaller than TFC's (datagen {@code PowerBlocks.SCALE}). */
    public static final float POWER_SCALE = 4f;
    /** TFC: "nudge to avoid Z-fighting", per blade, in blocks. */
    static final float NUDGE = 0.0001f;
    static final byte CONTEXT_NONE = 0;
    static final byte CONTEXT_FIXED = 8;

    /** What a display draws. */
    public enum Kind {
        /** An axle's shaft model, along z. */
        SHAFT,
        /** The water wheel's model, about x. */
        WHEEL,
        /** A windmill blade's model, about x, pointing down at angle 0. */
        BLADE
    }

    public SpinPart {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(kind, "kind");
        if (count < 1 || index < 0 || index >= count) {
            throw new IllegalArgumentException("blade " + index + " of " + count);
        }
    }

    public static SpinPart shaft(String item) {
        return new SpinPart(item, Kind.SHAFT, 0, 1);
    }

    public static SpinPart wheel(String item) {
        return new SpinPart(item, Kind.WHEEL, 0, 1);
    }

    public static SpinPart blade(String item, int index, int count) {
        return new SpinPart(item, Kind.BLADE, index, count);
    }

    /**
     * The rotation that lays the model onto {@code axis} at angle 0. The wheel and the blades turn about their model's x, which
     * TFC turns by {@code YN 90} onto z; blade {@code index} is {@code -2 pi / count * index} on. The item display's half turn
     * about y is undone first.
     */
    public double[] base(RotationAxis axis) {
        if (kind == Kind.SHAFT) {
            return SpinQuaternions.base(axis);
        }
        double[] frame = SpinQuaternions.blockstate(0, axis == RotationAxis.Z ? 90 : 0);
        return kind == Kind.WHEEL ? frame
            : SpinQuaternions.mul(SpinQuaternions.about(axis, -2 * Math.PI * index / count), frame);
    }

    public float scale() {
        return kind == Kind.SHAFT ? 1f : POWER_SCALE;
    }

    /** The blade's nudge {@code (n, n, n)} in TFC's blade frame, in block axes. */
    public float[] translation(RotationAxis axis) {
        float n = NUDGE * index;
        return new float[] {n, n, axis == RotationAxis.Z ? n : -n};
    }

    /** The item display context: the rustic blade's cubes are turned by their models' {@code fixed} transforms. */
    public byte context() {
        return kind == Kind.BLADE ? CONTEXT_FIXED : CONTEXT_NONE;
    }
}
