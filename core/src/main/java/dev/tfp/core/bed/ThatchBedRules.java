/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ThatchBedBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/util/InteractionManager.java @ c3b4d9536 (THATCH_BED_HIDES interaction)
 * file: src/main/java/net/dries007/tfc/config/ServerConfig.java @ c3b4d9536 (thatchBed)
 */
package dev.tfp.core.bed;

import dev.tfp.core.world.Direction;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * PAR-DECO-14: the thatch bed's decisions as pure code: what a right click does ({@code ThatchBedBlock.useItemOn}), what is
 * told to the player after a sleep attempt, and how a hide placed on two thatch blocks builds the bed
 * ({@code InteractionManager}'s {@code THATCH_BED_HIDES} interaction).
 */
public final class ThatchBedRules {
    private ThatchBedRules() {
    }

    /** TFC's {@code thatchBed} server config section. */
    public record Config(boolean enableSpawnSetting, boolean enableSleeping, boolean noSleepInThunderstorms) {
        /** {@code enableThatchBedSpawnSetting} true, {@code enableThatchBedSleeping} false, {@code thatchBedNoSleepInThunderstorms} true. */
        public static final Config DEFAULTS = new Config(true, false, true);
    }

    /** What a right click on a bed does. */
    public enum Use {
        /** Client side: consume the click, the server decides. */
        CONSUME_CLIENT,
        /** The foot was clicked and the block at the head is not a thatch bed: nothing happens. */
        CONSUME_NO_HEAD,
        /** The dimension has no working beds: both halves are removed and the spot explodes (power 7, fire). */
        EXPLODE,
        /** Occupied; a sleeping villager in the bed is kicked out. */
        KICK_VILLAGER,
        /** Occupied: the message {@code block.minecraft.bed.occupied}. */
        OCCUPIED_MESSAGE,
        /** Message {@code tfc.thatch_bed.thundering}. */
        THUNDERING_MESSAGE,
        /** Sleeping is off, spawn setting on: message {@code tfc.thatch_bed.use_no_sleep_spawn} and spawn set at the bed (angle 0). */
        SET_SPAWN_ONLY,
        /** Sleeping and spawn setting both off: message {@code tfc.thatch_bed.use_no_sleep_no_spawn}. */
        NOTHING,
        /** Try to sleep (vanilla {@code startSleepInBed}), then {@link #afterSleep}. */
        SLEEP
    }

    /**
     * {@code useItemOn} on the server for the head (the caller has moved a foot click to the head).
     *
     * @param canSetSpawn  {@code BedBlock.canSetSpawn(level)}: the dimension's beds work
     * @param occupied     the bed's {@code occupied} state
     * @param villagerAsleep a villager sleeps in the bed ({@code kickVillagerOutOfBed} would find one)
     */
    public static Use use(boolean clientSide, boolean canSetSpawn, boolean occupied, boolean villagerAsleep, boolean thundering,
        Config config) {
        if (clientSide) {
            return Use.CONSUME_CLIENT;
        }
        if (!canSetSpawn) {
            return Use.EXPLODE;
        }
        if (occupied) {
            return villagerAsleep ? Use.KICK_VILLAGER : Use.OCCUPIED_MESSAGE;
        }
        if (thundering && config.noSleepInThunderstorms()) {
            return Use.THUNDERING_MESSAGE;
        }
        if (!config.enableSleeping()) {
            return config.enableSpawnSetting() ? Use.SET_SPAWN_ONLY : Use.NOTHING;
        }
        return Use.SLEEP;
    }

    /** A click on the foot: the head is one block towards {@code facing}; without a thatch bed there the click does nothing. */
    public static Use useOnFoot(boolean clientSide, boolean headIsThatchBed) {
        if (clientSide) {
            return Use.CONSUME_CLIENT;
        }
        return headIsThatchBed ? null : Use.CONSUME_NO_HEAD;
    }

    /** What happens after a successful {@code startSleepInBed}. */
    public enum AfterSleep {
        /** Message {@code tfc.thatch_bed.use_sleep_spawn}: vanilla set the spawn. */
        SPAWN_SET_MESSAGE,
        /** Restore the previous respawn position, then message {@code tfc.thatch_bed.use_sleep_no_spawn}. */
        RESTORE_SPAWN
    }

    public static AfterSleep afterSleep(Config config) {
        return config.enableSpawnSetting() ? AfterSleep.SPAWN_SET_MESSAGE : AfterSleep.RESTORE_SPAWN;
    }

    private static Direction clockWise(Direction d) {
        return switch (d) {
            case NORTH -> Direction.EAST;
            case EAST -> Direction.SOUTH;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.NORTH;
            default -> throw new IllegalArgumentException("horizontal direction expected: " + d);
        };
    }

    private static Direction counterClockWise(Direction d) {
        return clockWise(clockWise(clockWise(d)));
    }

    /** The order the hide interaction tries for the head: the player's direction, clockwise, behind, counter clockwise. */
    public static List<Direction> headOrder(Direction facing) {
        List<Direction> l = new ArrayList<>(4);
        l.add(facing);
        l.add(clockWise(facing));
        l.add(facing.opposite());
        l.add(counterClockWise(facing));
        return l;
    }

    /**
     * The hide interaction on a thatch block: the first direction, in {@link #headOrder}, whose neighbour is also a thatch
     * block ({@code thatch_bed_thatch} tag) while the player stands on neither half; null when there is none. The clicked block
     * must itself be thatch and the player must be allowed to build.
     *
     * @param headIsThatch whether the block one step in a direction is thatch
     */
    public static Direction buildBed(boolean mayBuild, boolean baseIsThatch, boolean playerOnBase, Direction facing,
        Predicate<Direction> headIsThatch, Predicate<Direction> playerOnHead) {
        if (!mayBuild || !baseIsThatch || playerOnBase) {
            return null;
        }
        for (Direction d : headOrder(facing)) {
            if (headIsThatch.test(d) && !playerOnHead.test(d)) {
                return d;
            }
        }
        return null;
    }
}
