/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/client/render/blockentity/PowerLoomBlockEntityRenderer.java @ c3b4d9536
 */
package dev.tfp.paper.powerloom;

import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * PAR-MECH-30: the parts TFC's power loom renderer draws, as item display transforms relative to the block's centre. Pure.
 * Coordinates are TFC's pixels / 16 in the north-facing frame, turned by the facing. TFC animates every tick from the rotation
 * angle; here {@code phase} flips at each look of a turning loom and the client interpolates between the two poses.
 */
final class PowerLoomVisuals {
    static final float P = 1f / 16f;
    static final float BASE_Y = 10.25f * P;

    enum Kind { BAR, SHAFT, YARN, CLOTH }

    /** One display: {@code key} names it across updates. */
    record Part(String key, Kind kind, Vector3f translation, Quaternionf rotation, Vector3f scale) {
    }

    /**
     * @param facing    the loom's {@code facing} value
     * @param yarn      yarn items in, 0 for none
     * @param maxYarn   the recipe's count, 0 without a recipe
     * @param progress  TFC's progress, out of {@code steps}
     * @param product   a finished cloth waits in the output
     * @param phase     0 or 1; only read while {@code turning}
     */
    record Frame(String facing, int yarn, int maxYarn, int progress, int steps, boolean product, boolean turning, int phase) {
    }

    private PowerLoomVisuals() {
    }

    /** {@code 180 - 90 * facing.get2DDataValue()} (south 0, west 1, north 2, east 3). */
    static float yaw(String facing) {
        return switch (facing) {
            case "south" -> 180f;
            case "west" -> 90f;
            case "east" -> -90f;
            default -> 0f;
        };
    }

    static List<Part> parts(Frame f) {
        Quaternionf turn = new Quaternionf().rotationY((float) Math.toRadians(yaw(f.facing())));
        List<Part> out = new ArrayList<>();
        boolean weaving = f.yarn() > 0 && f.maxYarn() > 0 && !f.product();
        float swing = weaving && f.turning() ? (f.phase() == 0 ? 1f : -1f) : 0f;
        // the sink's shaft along the loom's side-to-side axis, rolled an eighth turn each look so the turning shows
        float roll = f.turning() && f.phase() == 1 ? (float) (Math.PI / 4) : 0f;
        out.add(box("shaft", Kind.SHAFT, turn, 8 * P, 8 * P, 8 * P, 14 * P, 2 * P, 2 * P, new Quaternionf().rotationX(roll)));
        float barY = BASE_Y + 2 * P;
        out.add(box("bar1", Kind.BAR, turn, 8 * P, barY + swing * 1.5f * P, 6 * P, 14 * P, 2 * P, P));
        out.add(box("bar2", Kind.BAR, turn, 8 * P, barY - swing * 1.5f * P, 8 * P, 14 * P, 2 * P, P));
        out.add(box("shuttle_bar", Kind.BAR, turn, 8 * P, BASE_Y + 2 * P, 11 * P + swing * P, 16 * P, 2 * P, P));
        if (weaving) {
            out.add(box("weft", Kind.BAR, turn, 8 * P - (swing == 0f ? 1f : swing) * 6 * P, BASE_Y + 0.5f * P, 10 * P, 2 * P, P, P));
        }
        if (f.product()) {
            out.add(cloth("cloth", Kind.CLOTH, turn, 2 * P, 12 * P, BASE_Y));
        } else if (weaving) {
            float strip = 12 * P / f.maxYarn();
            int yarn = Math.min(f.yarn(), f.maxYarn());
            int done = f.steps() > 0 ? Math.min(yarn, (int) ((float) f.progress() / f.steps() * yarn)) : 0;
            out.add(cloth("yarn", Kind.YARN, turn, 2 * P, yarn * strip, BASE_Y));
            if (done > 0) {
                out.add(cloth("cloth", Kind.CLOTH, turn, 2 * P, done * strip, BASE_Y + 0.02f * P));
            }
        }
        return out;
    }

    private static Part box(String key, Kind kind, Quaternionf turn, float x, float y, float z, float w, float h, float d) {
        return box(key, kind, turn, x, y, z, w, h, d, new Quaternionf());
    }

    private static Part box(String key, Kind kind, Quaternionf turn, float x, float y, float z, float w, float h, float d,
            Quaternionf own) {
        return new Part(key, kind, at(turn, x, y, z), new Quaternionf(turn).mul(own), new Vector3f(w, h, d));
    }

    /** A flat sprite lying on the loom: from {@code x0}, {@code width} wide, the whole depth. */
    private static Part cloth(String key, Kind kind, Quaternionf turn, float x0, float width, float y) {
        Quaternionf flat = new Quaternionf(turn).rotateX((float) (-Math.PI / 2));
        return new Part(key, kind, at(turn, x0 + width / 2, y, 8 * P), flat, new Vector3f(width, 1f, 0.25f));
    }

    private static Vector3f at(Quaternionf turn, float x, float y, float z) {
        return turn.transform(new Vector3f(x - 0.5f, y - 0.5f, z - 0.5f));
    }
}
