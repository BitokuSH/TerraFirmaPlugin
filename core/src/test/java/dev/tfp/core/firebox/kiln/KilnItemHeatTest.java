/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.firebox.kiln;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.cooking.FirepitRules;
import dev.tfp.core.firebox.FireboxData;
import dev.tfp.core.firebox.FireboxSim;
import dev.tfp.core.fuel.Fuel;
import dev.tfp.core.heat.HeatConfig;
import dev.tfp.core.heat.HeatState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** PAR-HEAT-32: the kiln heating runs of the firebox and TFC's performHeating replayed over them, lazy against stepped. */
class KilnItemHeatTest {
    static final Fuel COAL = new Fuel("minecraft:coal", 2000, 1415f, 1f);
    static final int CHAMBER = 27;
    static final long LIT = 1000;

    /** A slot: a kind of item and its heat. */
    record Item(String kind, HeatState heat) {
    }

    /** {@code raw} fires to {@code fired} at 1399 C; {@code ore} melts away at 600 C; {@code rock} has no heat. */
    static final KilnItemHeat.Items<Item> ITEMS = new KilnItemHeat.Items<>() {
        @Override
        public boolean isEmpty(Item stack) {
            return stack == null;
        }

        @Override
        public float capacity(Item stack) {
            return stack.kind().equals("rock") ? 0f : 1.4f;
        }

        @Override
        public HeatState heat(Item stack, long tick) {
            return stack.heat() == null ? HeatState.cold(tick) : stack.heat();
        }

        @Override
        public Item withHeat(Item stack, HeatState heat) {
            return new Item(stack.kind(), heat);
        }

        @Override
        public float recipeTemperature(Item stack) {
            return switch (stack.kind()) {
                case "raw" -> 1399f;
                case "ore" -> 600f;
                case "loop" -> 100f;
                default -> Float.NaN;
            };
        }

        @Override
        public Item convert(Item stack) {
            return switch (stack.kind()) {
                case "raw" -> new Item("fired", stack.heat());
                case "loop" -> stack;
                default -> null;
            };
        }
    };

    private static FireboxData lit(int count, int fuel, List<Optional<Fuel>> queue) {
        queue.addAll(Collections.nCopies(fuel, Optional.of(COAL)));
        FireboxSim.Result r = FireboxSim.light(new FireboxData(0, 0f, 0f, 0, false, count, LIT), queue);
        queue.removeFirst();
        return r.data();
    }

    private static FireboxData run(FireboxData data, long from, long to, List<Optional<Fuel>> queue) {
        FireboxSim.Result r = FireboxSim.advance(data, from, to, queue, FirepitRules.DeviceConfig.DEFAULT, FireboxSim.HeatSink.NONE);
        for (int i = 0; i < r.consumed(); i++) {
            queue.removeFirst();
        }
        return r.data();
    }

    /** TFC serverTick + performHeating, one tick at a time, written out independently of the replay. */
    private static Item tfcTick(Item item, FireboxData after, long t) {
        if (item == null || ITEMS.capacity(item) <= 0 || after.temperature() <= 0 || FireboxSim.timeLeft(after, t) > 0) {
            return item;
        }
        HeatState h = ITEMS.heat(item, t - 1).heat(after.temperature(), t, ITEMS.capacity(item), HeatConfig.DEFAULT);
        Item next = ITEMS.withHeat(item, h);
        return t % 20 == 0 && h.temperature() >= ITEMS.recipeTemperature(item) ? ITEMS.convert(next) : next;
    }

    @Test
    void oneLongGapEqualsTfcsTicks() {
        List<Optional<Fuel>> q1 = new ArrayList<>();
        List<Optional<Fuel>> q2 = new ArrayList<>();
        FireboxData lazy = run(lit(CHAMBER, 5, q1), LIT, LIT + 12_000, q1);
        assertThat(lazy.lit()).isFalse();
        Map<String, Item> stepped = new TreeMap<>(Map.of("raw", new Item("raw", null), "rock", new Item("rock", null),
            "hot", new Item("fired", new HeatState(900f, LIT - 50))));
        FireboxData data = lit(CHAMBER, 5, q2);
        long firedAt = -1;
        for (long t = LIT + 1; t <= LIT + 12_000; t++) {
            data = run(data, t - 1, t, q2);
            for (Map.Entry<String, Item> e : stepped.entrySet()) {
                e.setValue(tfcTick(e.getValue(), data, t));
            }
            if (firedAt < 0 && stepped.get("raw").kind().equals("fired")) {
                firedAt = t;
            }
        }
        assertThat(lazy).isEqualTo(data);
        assertThat(lazy.kilnRuns()).hasSize(1);
        KilnRun run = lazy.kilnRuns().getFirst();
        assertThat(run.temperature()).isEqualTo(1415f);
        assertThat(run.toTick()).isEqualTo(LIT + 9_999); // out on tick 10000
        assertThat(firedAt).isGreaterThan(run.fromTick()).isLessThan(run.toTick());

        for (Item start : List.of(new Item("raw", null), new Item("rock", null), new Item("fired", new HeatState(900f, LIT - 50)))) {
            String key = start.kind().equals("fired") ? "hot" : start.kind();
            assertThat(KilnItemHeat.apply(start, lazy.kilnRuns(), HeatConfig.DEFAULT, ITEMS).stack()).isEqualTo(stepped.get(key));
        }
        assertThat(stepped.get("raw").heat().temperature()).isEqualTo(1415f);
    }

    @Test
    void theHeatingStartsWhenTheTimerIsUp() {
        List<Optional<Fuel>> q = new ArrayList<>();
        FireboxData data = lit(CHAMBER, 8, q);
        // the timer runs from the first tick within 601 C of the fuel (814 C); its length follows the temperature
        int needed = FireboxSim.timeToHeat(CHAMBER, 1415f);
        long started = LIT + 813;
        data = run(data, LIT, started + needed - 1, q);
        assertThat(data.heatingTimestamp()).isEqualTo(started);
        assertThat(data.kilnRuns()).isEmpty();
        data = run(data, started + needed - 1, started + needed, q);
        assertThat(data.kilnRuns()).containsExactly(new KilnRun(started + needed, started + needed, 1415f));
        assertThat(FireboxSim.timeLeft(data, started + needed)).isZero();
    }

    @Test
    void aChamberOfFewerThanFourBlocksHeatsNothing() {
        List<Optional<Fuel>> q = new ArrayList<>();
        assertThat(run(lit(3, 8, q), LIT, LIT + 12_000, q).kilnRuns()).isEmpty();
    }

    @Test
    void cutsOfTheSpanDoNotChangeTheItem() {
        List<KilnRun> whole = List.of(new KilnRun(5_003, 8_000, 1415f));
        Item once = KilnItemHeat.apply(new Item("raw", null), whole, HeatConfig.DEFAULT, ITEMS).stack();
        Item cut = new Item("raw", null);
        for (long t = 5_003; t <= 8_000; t += 97) {
            cut = KilnItemHeat.apply(cut, List.of(new KilnRun(t, Math.min(8_000, t + 96), 1415f)), HeatConfig.DEFAULT, ITEMS).stack();
        }
        assertThat(cut).isEqualTo(once);
        // a run that was already applied changes nothing
        KilnItemHeat.Result<Item> again = KilnItemHeat.apply(once, whole, HeatConfig.DEFAULT, ITEMS);
        assertThat(again.stack()).isSameAs(once);
        assertThat(again.converted()).isFalse();
    }

    @Test
    void conversionsHappenOnTheTwentiethTicksOnly() {
        // 2 / 1.4 C net per tick: 600 C is reached after about 420 ticks
        KilnItemHeat.Result<Item> r = KilnItemHeat.apply(new Item("ore", null), List.of(new KilnRun(1, 1_000, 1415f)),
            HeatConfig.DEFAULT, ITEMS);
        assertThat(r.stack()).isNull();
        assertThat(r.converted()).isTrue();
        // saturated at the recipe temperature before a 20th tick: nothing yet
        Item saturated = new Item("raw", new HeatState(1415f, 1_001));
        assertThat(KilnItemHeat.apply(saturated, List.of(new KilnRun(1_002, 1_019, 1415f)), HeatConfig.DEFAULT, ITEMS)
            .stack()).isEqualTo(new Item("raw", new HeatState(1415f, 1_019)));
        assertThat(KilnItemHeat.apply(saturated, List.of(new KilnRun(1_002, 1_020, 1415f)), HeatConfig.DEFAULT, ITEMS)
            .stack()).isEqualTo(new Item("fired", new HeatState(1415f, 1_020)));
    }

    @Test
    void aColderFireNeverReachesTheRecipe() {
        KilnItemHeat.Result<Item> r = KilnItemHeat.apply(new Item("raw", null), List.of(new KilnRun(1, 50_000, 1350f)),
            HeatConfig.DEFAULT, ITEMS);
        assertThat(r.stack()).isEqualTo(new Item("raw", new HeatState(1350f, 50_000)));
    }

    @Test
    void aRecipeThatMakesItsOwnInputStops() {
        assertThat(KilnItemHeat.apply(new Item("loop", null), List.of(new KilnRun(1, 1_000_000, 1415f)), HeatConfig.DEFAULT,
            ITEMS).stack()).isEqualTo(new Item("loop", new HeatState(1415f, 1_000_000)));
    }

    @Test
    void runsMergeAndStayBounded() {
        List<KilnRun> runs = new ArrayList<>();
        KilnRun.add(runs, new KilnRun(1, 10, 1415f));
        KilnRun.add(runs, new KilnRun(11, 20, 1415f));
        assertThat(runs).containsExactly(new KilnRun(1, 20, 1415f));
        for (int i = 21; i < 200; i++) {
            KilnRun.add(runs, new KilnRun(i, i, 1415f - i));
        }
        assertThat(runs).hasSize(KilnRun.MAX_RUNS);
        assertThat(runs.getLast().toTick()).isEqualTo(199);
        assertThat(runs.getLast().temperature()).isEqualTo(runs.get(KilnRun.MAX_RUNS - 2).temperature() - 1);
    }

    @Test
    void waitingRunsArePersistedAndSurviveTheFireGoingOut() {
        FireboxData data = new FireboxData(5, 1415f, 1415f, 0, true, CHAMBER, 7L,
            List.of(new KilnRun(100, 200, 1415f), new KilnRun(201, 210, 700f)));
        assertThat(FireboxData.CODEC.decode(FireboxData.CODEC.encode(data))).isEqualTo(data);
        assertThat(FireboxSim.extinguish(data).kilnRuns()).isEqualTo(data.kilnRuns());
        assertThat(FireboxSim.intakeAir(data, 5).kilnRuns()).isEqualTo(data.kilnRuns());
        assertThat(data.withHeatingCount(3, 300L).kilnRuns()).isEqualTo(data.kilnRuns());
        assertThat(data.withoutKilnRuns().kilnRuns()).isEmpty();
    }
}
