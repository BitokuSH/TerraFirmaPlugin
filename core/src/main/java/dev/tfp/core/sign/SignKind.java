/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCStandingSignBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/blocks/wood/{TFCWallSignBlock,TFCCeilingHangingSignBlock,TFCWallHangingSignBlock}.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/blockentities/{TFCSignBlockEntity,TFCHangingSignBlockEntity}.java @ c3b4d9536
 */
package dev.tfp.core.sign;

import java.util.Map;
import java.util.Optional;

/** PAR-DECO-28: the four sign blocks and what vanilla's sign classes, which TFC's extend, say about their text. */
public enum SignKind {
    STANDING("tfp:wood/sign/", 90),
    WALL("tfp:wood/wall_sign/", 90),
    HANGING("tfp:wood/hanging_sign/", 60),
    WALL_HANGING("tfp:wood/wall_hanging_sign/", 60);

    /** {@code SignRenderer}: the text of the plain signs is drawn at 2/3, that of the hanging signs at 0.9, of 1/64 block. */
    private static final double PLAIN_SCALE = 2.0 / 3.0 / 64.0;
    private static final double HANGING_SCALE = 0.9 / 64.0;

    private final String prefix;
    private final int lineWidth;

    SignKind(String prefix, int lineWidth) {
        this.prefix = prefix;
        this.lineWidth = lineWidth;
    }

    public static Optional<SignKind> of(String blockId) {
        for (SignKind kind : values()) {
            if (blockId.startsWith(kind.prefix)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }

    /** Whether the block id is a ceiling or a wall hanging sign. */
    public static boolean isHanging(String blockId) {
        return of(blockId).filter(SignKind::hanging).isPresent();
    }

    public boolean hanging() {
        return this == HANGING || this == WALL_HANGING;
    }

    /** {@code getMaxTextLineWidth}: the font pixels of a line. */
    public int lineWidth() {
        return lineWidth;
    }

    /** The item that places and drops from a block: a wall block's is its standing or ceiling block's. */
    public String itemId(String blockId) {
        return switch (this) {
            case STANDING, HANGING -> blockId;
            case WALL -> STANDING.prefix + blockId.substring(prefix.length());
            case WALL_HANGING -> HANGING.prefix + blockId.substring(prefix.length());
        };
    }

    /** The yaw the front faces, from the block's {@code rotation} or {@code facing}. */
    public float yaw(Map<String, String> properties) {
        return switch (this) {
            case STANDING, HANGING -> SignGeometry.standingYaw(Integer.parseInt(properties.getOrDefault("rotation", "0")));
            case WALL, WALL_HANGING -> SignGeometry.wallYaw(properties.getOrDefault("facing", "north"));
        };
    }

    /**
     * Whether a player at (px, pz) faces the front ({@code isFacingFrontText}). The angle is taken from the centre of the
     * outline ({@code getSignHitboxCenterPosition}), which for a wall sign is the board's, 7 px behind the block's centre.
     */
    public boolean facesFront(float yaw, int blockX, int blockZ, double px, double pz) {
        double back = this == WALL ? 7.0 / 16.0 : 0;
        double rad = Math.toRadians(yaw);
        return SignGeometry.isFacingFront(yaw, blockX + 0.5 + Math.sin(rad) * back, blockZ + 0.5 - Math.cos(rad) * back, px, pz);
    }

    /**
     * Where the text of one side goes, in a frame turned to the side's yaw (z towards the reader).
     *
     * @param yaw    the yaw of the side
     * @param y      height of the middle of the four lines above the block's floor
     * @param z      distance of the text plane in front of the block's centre
     * @param pixel  the size of a font pixel in blocks
     */
    public record Pose(float yaw, double y, double z, double pixel) {
    }

    /** {@code SignRenderer.translateSignText} and {@code HangingSignRenderer}: base translation, text offset and scale. */
    public Pose textPose(float signYaw, boolean front) {
        float yaw = front ? signYaw : (signYaw + 180f) % 360f;
        return switch (this) {
            case STANDING -> new Pose(yaw, 0.5 + 0.33333334, 0.046666667, PLAIN_SCALE);
            case WALL -> new Pose(yaw, 0.5 - 0.3125 + 0.33333334, (front ? -0.4375 : 0.4375) + 0.046666667, PLAIN_SCALE);
            case HANGING, WALL_HANGING -> new Pose(yaw, 0.9375 - 0.3125 - 0.32, 0.073, HANGING_SCALE);
        };
    }
}
