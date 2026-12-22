/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCLightBlock.java @ c3b4d9536
 */
package dev.tfp.core.misc;

/** TFC's light block: the level a right click moves to, and when its 1 in 20 random tick removes it. */
public final class LightBlockRules {
    public static final String ID = "tfp:light";
    public static final int MAX_LEVEL = 15;
    /** A random tick removes the block with chance 1 / this. */
    public static final int REMOVAL_CHANCE = 20;
    private static final double SECTION_BLOCKS = 4096;

    private LightBlockRules() {
    }

    /** {@code state.cycle(LEVEL)}: 0..15, wrapping. */
    public static int nextLevel(int level) {
        return level >= MAX_LEVEL || level < 0 ? 0 : level + 1;
    }

    /**
     * Game ticks until a block placed now is removed: the number of random ticks up to the first 1 in 20 hit (geometric),
     * times the mean interval between random ticks of one block. {@link Long#MAX_VALUE} with random ticks off.
     *
     * @param uniform a sample in [0, 1)
     */
    public static long lifetime(double uniform, int randomTickSpeed) {
        if (randomTickSpeed <= 0) {
            return Long.MAX_VALUE;
        }
        double ticks = Math.max(1, Math.ceil(Math.log1p(-uniform) / Math.log1p(-1.0 / REMOVAL_CHANCE)));
        return (long) Math.ceil(ticks * SECTION_BLOCKS / randomTickSpeed);
    }
}
