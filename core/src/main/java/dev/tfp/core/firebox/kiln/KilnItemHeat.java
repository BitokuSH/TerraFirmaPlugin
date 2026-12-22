/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/FireboxBlockEntity.java @ c3b4d9536 (performHeating,
 *       tryApplyRecipe),
 *       src/main/java/net/dries007/tfc/common/component/heat/HeatCapability.java @ c3b4d9536 (addTemp)
 */
package dev.tfp.core.firebox.kiln;

import dev.tfp.core.heat.HeatConfig;
import dev.tfp.core.heat.HeatState;
import java.util.List;
import java.util.Objects;

/**
 * PAR-HEAT-32: one item of a firebox kiln, TFC's {@code performHeating} replayed over the ticks the kiln heated. Each tick
 * adds heat ({@code addTemp} with the firebox temperature), and every {@value #RECIPE_PERIOD}th tick an item at its recipe
 * temperature is converted; the result is heated on. Heat and conversions depend only on the ticks covered, not on how the
 * span is cut up. Pure; works on any stack type through {@link Items}.
 */
public final class KilnItemHeat {
    /** TFC tries the recipe when {@code gameTime % 20 == 0}. */
    public static final int RECIPE_PERIOD = 20;
    /** The most conversions of one slot per call: stops a recipe that makes its own input. */
    static final int MAX_CONVERSIONS = 8;

    private KilnItemHeat() {
    }

    /**
     * The item operations; the platform layer implements them on its stacks. No method changes its argument.
     *
     * @param <S> the stack type
     */
    public interface Items<S> {
        boolean isEmpty(S stack);

        /** The heat capacity, 0 or less when the item cannot be heated (TFC: no heat capability). */
        float capacity(S stack);

        /** The stored heat, cold at {@code tick} when the stack has none. */
        HeatState heat(S stack, long tick);

        S withHeat(S stack, HeatState heat);

        /** The temperature of the heating recipe of {@code stack}, {@code NaN} without one. */
        float recipeTemperature(S stack);

        /** TFC {@code recipe.assembleItem(stack)}, keeping the heat; an empty stack when the recipe makes no item. */
        S convert(S stack);
    }

    /**
     * @param stack     the slot after the runs, the very instance given when nothing changed
     * @param converted whether a recipe was applied (TFC: {@code markForSync} and {@code updateBlock} follow)
     */
    public record Result<S>(S stack, boolean converted) {
    }

    /**
     * {@code stack} after {@code runs}. Ticks up to the stack's own heat stamp are skipped, so a run that was applied before
     * is never applied twice.
     */
    public static <S> Result<S> apply(S stack, List<KilnRun> runs, HeatConfig config, Items<S> items) {
        Objects.requireNonNull(items, "items");
        S current = stack;
        int conversions = 0;
        for (KilnRun run : runs) {
            long t = run.fromTick();
            while (t <= run.toTick()) {
                float capacity = items.isEmpty(current) ? 0f : items.capacity(current);
                if (!(capacity > 0f)) {
                    return new Result<>(current, conversions > 0);
                }
                HeatState heat = items.heat(current, t - 1);
                t = Math.max(t, heat.lastTick() + 1);
                if (t > run.toTick()) {
                    break;
                }
                float recipe = conversions < MAX_CONVERSIONS ? items.recipeTemperature(current) : Float.NaN;
                boolean ready = false;
                for (; t <= run.toTick() && !ready; t++) {
                    HeatState before = heat;
                    heat = heat.heat(run.temperature(), t, capacity, config);
                    boolean hot = heat.temperature() >= recipe; // false for NaN
                    if (heat.temperature() == before.temperature() && before.lastTick() == t - 1) {
                        // the same step repeats from here: go to the tick that can change something
                        long next = hot ? Math.min(run.toTick(), Math.ceilDiv(t, RECIPE_PERIOD) * RECIPE_PERIOD) : run.toTick();
                        heat = new HeatState(heat.temperature(), next);
                        t = next;
                    }
                    ready = hot && t % RECIPE_PERIOD == 0;
                }
                current = items.withHeat(current, heat);
                if (ready) {
                    current = items.convert(current);
                    conversions++;
                }
            }
        }
        return new Result<>(current, conversions > 0);
    }
}
