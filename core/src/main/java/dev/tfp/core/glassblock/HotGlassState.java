/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/HotPouredGlassBlockEntity.java @ c3b4d9536 (tick, setGlassItem,
 *       flattenFirstBlock, doFloodFill, TICKS_TO_DESTROY)
 */
package dev.tfp.core.glassblock;

import dev.tfp.core.persist.VersionedCodec;
import java.util.Objects;

/**
 * One block of hot poured glass as timestamps, so nothing ticks and a pour that cooled while its chunk was unloaded is settled
 * at once. TFC counts {@code animationTicks} down in the block entity's tick; the constants here are the ticks that takes.
 *
 * <ul>
 *   <li>A fresh pour (a blob) breaks once more than {@value #TICKS_TO_DESTROY} calendar ticks pass without a paddle.</li>
 *   <li>The paddle starts a {@value #FLATTEN_TICKS}-tick flattening; on the tick after it the glass spreads
 *       ({@link GlassSpread}) and every block of it is flat.</li>
 *   <li>A flat block at path cost {@code c} cools for {@code 40 + 10 c} ticks and turns into its result on the tick after.</li>
 * </ul>
 *
 * @param result  the block it becomes ({@code tfp:red_poured_glass}), {@code ""} for none (TFC: air)
 * @param phase   what the glass is doing
 * @param since   the tick the phase began: the pour, the paddle click or, for flat glass, the spread
 * @param cost    flat glass: its path cost from the centre of the pour
 */
public record HotGlassState(String result, Phase phase, long since, int cost) {
    /** TFC {@code ICalendar.CALENDAR_TICKS_IN_HOUR * 4}. */
    public static final int TICKS_TO_DESTROY = 4000;
    /** TFC {@code flattenFirstBlock}: {@code animationTicks = 20}. */
    public static final int FLATTEN_TICKS = 20;
    /** TFC {@code doFloodFill}: {@code animationTicks = 40 + cost * 10}. */
    public static final int COOL_TICKS = 40;
    public static final int COOL_TICKS_PER_COST = 10;
    /** The state of a block nobody poured (worldgen, a command): unset, it starts at its first look. */
    public static final HotGlassState FRESH = new HotGlassState("", Phase.POURED, -1, 0);

    /** What a block of hot glass is doing. */
    public enum Phase {
        /** Poured, waiting for the paddle. */
        POURED,
        /** Hit with the paddle, about to spread. */
        FLATTENING,
        /** Spread, cooling. */
        FLAT
    }

    /** What must happen to the block now. */
    public enum Step {
        NOTHING, BREAK, SPREAD, SETTLE
    }

    public static final VersionedCodec<HotGlassState> CODEC = VersionedCodec.<HotGlassState>builder("hot_poured_glass", 1)
        .build((s, out) -> out.putString("result", s.result()).putInt("phase", s.phase().ordinal()).putLong("since", s.since())
                .putInt("cost", s.cost()),
            in -> new HotGlassState(in.getString("result", ""), phase(in.getInt("phase", 0)), in.getLong("since", -1),
                in.getInt("cost", 0)));

    public HotGlassState {
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(phase, "phase");
        if (cost < 0) {
            throw new IllegalArgumentException("cost must not be negative: " + cost);
        }
    }

    private static Phase phase(int ordinal) {
        Phase[] all = Phase.values();
        return all[Math.max(0, Math.min(all.length - 1, ordinal))];
    }

    /** TFC {@code setGlassItem}. */
    public static HotGlassState poured(String result, long now) {
        return new HotGlassState(result, Phase.POURED, now, 0);
    }

    /** One block of the spread glass (TFC {@code doFloodFill} on each side entity). */
    public HotGlassState spread(int pathCost) {
        return new HotGlassState(result, Phase.FLAT, dueTick(), pathCost);
    }

    /** TFC {@code flattenFirstBlock}. Another click before the spread starts the flattening again, as in TFC. */
    public HotGlassState flatten(long now) {
        return phase == Phase.FLAT ? this : new HotGlassState(result, Phase.FLATTENING, now, 0);
    }

    /** A state that was never stamped starts at {@code now}; a calendar set back does too. */
    public HotGlassState stamped(long now) {
        return since < 0 || since > now ? new HotGlassState(result, phase, now, cost) : this;
    }

    public boolean flat() {
        return phase == Phase.FLAT;
    }

    /** The tick the current phase ends at. */
    public long dueTick() {
        return since + switch (phase) {
            case POURED -> TICKS_TO_DESTROY + 1L;
            case FLATTENING -> FLATTEN_TICKS + 1L;
            case FLAT -> COOL_TICKS + (long) COOL_TICKS_PER_COST * cost + 1L;
        };
    }

    /** What must happen at {@code now}. */
    public Step step(long now) {
        if (since < 0 || now < dueTick()) {
            return Step.NOTHING;
        }
        return switch (phase) {
            case POURED -> Step.BREAK;
            case FLATTENING -> Step.SPREAD;
            case FLAT -> Step.SETTLE;
        };
    }

    /**
     * Flat glass is drawn only for its last {@value #COOL_TICKS} ticks (TFC's renderer draws nothing while
     * {@code animationTicks > 40}): the tick it appears, so the glass seems to run outwards.
     */
    public long visibleTick() {
        return since + (long) COOL_TICKS_PER_COST * cost;
    }
}
