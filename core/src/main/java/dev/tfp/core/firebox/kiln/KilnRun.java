/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/FireboxBlockEntity.java @ c3b4d9536 (serverTick: performHeating
 *       every tick once getTimeLeft() <= 0)
 */
package dev.tfp.core.firebox.kiln;

import dev.tfp.core.persist.DataMap;
import java.util.ArrayList;
import java.util.List;

/**
 * PAR-HEAT-32: every tick from {@code fromTick} to {@code toTick} (inclusive) the firebox ran TFC's {@code performHeating}
 * at {@code temperature}. {@code FireboxSim} appends them to {@code FireboxData.kilnRuns} during any catch-up; the next
 * device callback applies them to the placed items and clears the list. Stored, because a catch-up can run without a
 * callback (chunk load, the periodic sweep). Immutable.
 */
public record KilnRun(long fromTick, long toTick, float temperature) {
    /** The most runs kept (the temperature changes every tick only with bellows air). */
    public static final int MAX_RUNS = 64;

    public KilnRun {
        if (toTick < fromTick) {
            throw new IllegalArgumentException("toTick < fromTick: " + toTick + " < " + fromTick);
        }
        if (!Float.isFinite(temperature)) {
            throw new IllegalArgumentException("temperature must be finite");
        }
    }

    /**
     * Adds {@code run} to {@code runs} (in tick order): a run that continues the last one at the same temperature extends
     * it. When {@link #MAX_RUNS} is reached the last run takes the new one in, at the higher temperature of the two.
     */
    public static void add(List<KilnRun> runs, KilnRun run) {
        KilnRun last = runs.isEmpty() ? null : runs.getLast();
        if (last != null && last.toTick() + 1 == run.fromTick() && last.temperature() == run.temperature()) {
            runs.set(runs.size() - 1, new KilnRun(last.fromTick(), run.toTick(), run.temperature()));
        } else if (runs.size() < MAX_RUNS) {
            runs.add(run);
        } else {
            runs.set(runs.size() - 1, new KilnRun(last.fromTick(), run.toTick(),
                Math.max(last.temperature(), run.temperature())));
        }
    }

    public static List<DataMap> write(List<KilnRun> runs) {
        List<DataMap> out = new ArrayList<>(runs.size());
        for (KilnRun r : runs) {
            out.add(new DataMap().putLong("from", r.fromTick()).putLong("to", r.toTick())
                .putFloat("temperature", r.temperature()));
        }
        return out;
    }

    public static List<KilnRun> read(List<DataMap> maps) {
        List<KilnRun> out = new ArrayList<>(maps.size());
        for (DataMap m : maps) {
            out.add(new KilnRun(m.requireLong("from"), m.requireLong("to"), m.requireFloat("temperature")));
        }
        return out;
    }
}
