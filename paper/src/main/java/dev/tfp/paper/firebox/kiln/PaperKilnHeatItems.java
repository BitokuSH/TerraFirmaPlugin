/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/FireboxBlockEntity.java @ c3b4d9536 (performHeating,
 *       tryApplyRecipe)
 */
package dev.tfp.paper.firebox.kiln;

import dev.tfp.core.firebox.kiln.KilnItemHeat;
import dev.tfp.core.heat.HeatState;
import dev.tfp.core.heat.HeatingRecipe;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.heat.HeatPdc;
import dev.tfp.paper.heat.HeatingService;
import dev.tfp.paper.heat.ItemHeatHooks;
import java.util.Objects;
import org.bukkit.inventory.ItemStack;

/**
 * {@link KilnItemHeat.Items} on Bukkit stacks: item heat data, the {@link HeatPdc} record and the shared heating recipes. A
 * fluid result is lost, as in TFC. Region thread of the kiln.
 */
public final class PaperKilnHeatItems implements KilnItemHeat.Items<ItemStack> {
    private final HeatingService heating;
    private final ItemHeatHooks.Capacities capacities;

    public PaperKilnHeatItems(HeatingService heating, ItemHeatHooks.Capacities capacities) {
        this.heating = Objects.requireNonNull(heating, "heating");
        this.capacities = Objects.requireNonNull(capacities, "capacities");
    }

    @Override
    public boolean isEmpty(ItemStack stack) {
        return StackCodec.isEmpty(stack);
    }

    @Override
    public float capacity(ItemStack stack) {
        return capacities.of(stack);
    }

    @Override
    public HeatState heat(ItemStack stack, long tick) {
        return HeatPdc.read(stack).orElseGet(() -> HeatState.cold(tick));
    }

    @Override
    public ItemStack withHeat(ItemStack stack, HeatState heat) {
        ItemStack copy = stack.clone();
        HeatPdc.write(copy, heat);
        return copy;
    }

    @Override
    public float recipeTemperature(ItemStack stack) {
        return heating.recipe(stack).map(HeatingRecipe::temperature).orElse(Float.NaN);
    }

    @Override
    public ItemStack convert(ItemStack stack) {
        float temperature = HeatPdc.read(stack).map(HeatState::temperature).orElse(0f);
        return heating.convertIfReady(stack, temperature).map(HeatingService.Conversion::item).orElse(stack);
    }
}
