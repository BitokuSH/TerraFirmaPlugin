/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/plant/KrummholzBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (registerFlowerPotFlowers)
 */
package dev.tfp.core.krummholz;

import java.util.Optional;
import java.util.function.IntPredicate;

/**
 * PAR-DECO-33: TFC's {@code KrummholzBlock} as pure decisions, and what a flower pot takes. A column is addressed by the
 * offset from the block asked about: {@code -1} below, {@code 1} above.
 */
public final class KrummholzRules {
    private KrummholzRules() {
    }

    /** The blockstate. */
    public record State(boolean tip, boolean snowy, boolean bottom) {
    }

    /** {@code getStateForPlacement}: a new block is a tip; it is the bottom when no krummholz of its kind is below. */
    public static State placed(boolean sameBelow) {
        return new State(true, false, !sameBelow);
    }

    /** {@code canSurvive}: standing on the same krummholz or on a sturdy top face. */
    public static boolean canSurvive(boolean sameBelow, boolean sturdyBelow) {
        return sameBelow || sturdyBelow;
    }

    /** {@code updateShape} for both vertical neighbours: {@code bottom} and {@code tip} follow them. */
    public static State updated(State state, boolean sameBelow, boolean sameAbove) {
        return new State(!sameAbove, state.snowy(), !sameBelow);
    }

    /** A snow layer item used on a block without snow covers it ({@code useItemOn}); empty when nothing happens. */
    public static Optional<State> snowed(State state) {
        return state.snowy() ? Optional.empty() : Optional.of(new State(state.tip(), true, state.bottom()));
    }

    /**
     * {@code updateFreezingInColumn}: walking down from the block while there is krummholz, the offsets (0 or negative) whose
     * snow differs from {@code frozen} and must change.
     *
     * @param snowy     the snow of the block at an offset
     * @param krummholz whether the block at an offset is any krummholz (TFC checks the class, not the wood)
     */
    public static java.util.List<Integer> freezing(boolean frozen, IntPredicate krummholz, IntPredicate snowy) {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int offset = 0; krummholz.test(offset); offset--) {
            if (snowy.test(offset) != frozen) {
                out.add(offset);
            }
        }
        return out;
    }

    /**
     * The potted block of a plant item id ({@code tfp:plant/x} → {@code tfp:plant/potted/x}, {@code tfp:wood/sapling/x} →
     * {@code tfp:wood/potted_sapling/x}); empty for other ids. Whether that block exists is the caller's question.
     */
    public static Optional<String> pottedBlock(String item) {
        if (item.startsWith("tfp:wood/sapling/")) {
            return Optional.of("tfp:wood/potted_sapling/" + item.substring("tfp:wood/sapling/".length()));
        }
        if (item.startsWith("tfp:plant/") && item.indexOf('/', "tfp:plant/".length()) < 0) {
            return Optional.of("tfp:plant/potted/" + item.substring("tfp:plant/".length()));
        }
        return Optional.empty();
    }

    /**
     * The plant item taken out of a potted block; TFC registers every potted krummholz with the pine krummholz as its
     * plant.
     */
    public static Optional<String> plantOf(String block) {
        if (block.startsWith("tfp:wood/potted_sapling/")) {
            return Optional.of("tfp:wood/sapling/" + block.substring("tfp:wood/potted_sapling/".length()));
        }
        if (block.startsWith("tfp:plant/potted/")) {
            String name = block.substring("tfp:plant/potted/".length());
            return Optional.of("tfp:plant/" + (name.endsWith("_krummholz") ? "pine_krummholz" : name));
        }
        return Optional.empty();
    }

    public static boolean isKrummholz(String block) {
        return block.startsWith("tfp:plant/") && block.endsWith("_krummholz") && block.indexOf('/', "tfp:plant/".length()) < 0;
    }
}
