/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/FireboxBlockEntity.java @ c3b4d9536 (performHeating),
 *       src/main/java/net/dries007/tfc/common/blockentities/PlacedItemBlockEntity.java @ c3b4d9536 (updateBlock: an empty
 *       block is removed; one item per slot)
 */
package dev.tfp.paper.firebox.kiln;

import dev.tfp.core.firebox.FireboxKiln;
import dev.tfp.core.firebox.kiln.KilnItemHeat;
import dev.tfp.core.firebox.kiln.KilnRun;
import dev.tfp.core.heat.HeatConfig;
import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.placed.PlacedRules;
import dev.tfp.core.placed.PlacedState;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.firebox.FireboxDevice;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.placed.PlacedItemDevice;
import dev.tfp.paper.placed.PlacedItemEffects;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-HEAT-32: gives a firebox kiln's heat to the placed items inside it, one device edit per placed item block. The flood
 * fill reads no block outside this region or in an unloaded chunk, so every position is safe to write. Region thread.
 */
public final class PlacedKilnHeater implements FireboxDevice.KilnHeater {
    private final CustomBlocks blocks;
    private final DeviceService devices;
    private final KilnItemHeat.Items<ItemStack> items;
    private final HeatConfig config;
    private final PlacedItemEffects effects;

    public PlacedKilnHeater(CustomBlocks blocks, DeviceService devices, KilnItemHeat.Items<ItemStack> items,
            HeatConfig config, PlacedItemEffects effects) {
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.items = Objects.requireNonNull(items, "items");
        this.config = Objects.requireNonNull(config, "config");
        this.effects = Objects.requireNonNull(effects, "effects");
    }

    @Override
    @SuppressWarnings("unchecked")
    public void heat(Block firebox, List<FireboxKiln.Pos> positions, List<KilnRun> runs) {
        Optional<DeviceKind<PlacedState>> kind = devices.kinds().find(PlacedItemDevice.ID).map(k -> (DeviceKind<PlacedState>) k);
        if (kind.isEmpty()) {
            return; // placed items are off
        }
        for (FireboxKiln.Pos p : positions) {
            Block block = firebox.getWorld().getBlockAt(p.x(), p.y(), p.z());
            if (blocks.stateAt(block).filter(s -> s.id().equals(PlacedItemDevice.ID)).isPresent()) {
                heat(block, kind.get(), runs);
            }
        }
    }

    private void heat(Block block, DeviceKind<PlacedState> kind, List<KilnRun> runs) {
        StackCodec stacks = devices.stacks();
        List<ItemStack> after = new ArrayList<>(PlacedRules.SLOTS);
        boolean[] occupied = new boolean[PlacedRules.SLOTS];
        boolean[] converted = {false};
        Optional<DeviceRecord<PlacedState>> stored = devices.edit(block, kind, (record, now) -> {
            DeviceRecord<PlacedState> next = record;
            for (int slot = 0; slot < PlacedRules.SLOTS; slot++) {
                ItemStack stack = stacks.decode(record.slot(slot));
                KilnItemHeat.Result<ItemStack> r = KilnItemHeat.apply(stack, runs, config, items);
                ItemStack result = r.stack();
                if (r.converted()) {
                    converted[0] = true;
                    if (!StackCodec.isEmpty(result) && result.getAmount() > 1) {
                        result = result.asOne(); // TFC inserts the output into a slot of one item; the rest is lost
                    }
                }
                if (result != stack) {
                    next = next.withSlot(slot, stacks.encode(result));
                }
                after.add(result);
                occupied[slot] = !StackCodec.isEmpty(result);
            }
            return next;
        });
        if (stored.isEmpty() || !converted[0]) {
            return;
        }
        if (PlacedRules.isEmpty(stored.get().state(), occupied)) {
            effects.hide(block);
            blocks.remove(block);
        } else {
            effects.show(block, stored.get().state(), after);
        }
    }
}
