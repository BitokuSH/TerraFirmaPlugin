/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ShelfBlock.java @ c3b4d9536,
 *       blockentities/PlacedItemBlockEntity.java @ c3b4d9536 (a placed item block that stays when empty; PlacedItemBlock.updateShape ejects the items of unsupported quadrants)
 */
package dev.tfp.paper.firebrick;

import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.placed.PlacedRules;
import dev.tfp.core.placed.PlacedState;
import dev.tfp.paper.device.DeviceContext;
import dev.tfp.paper.device.DeviceHandler;
import dev.tfp.paper.device.DeviceInventory;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceResult;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.placed.PlacedItemEffects;
import dev.tfp.paper.placed.PlacedItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-DECO-16: {@code tfp:fire_brick_shelf} as a device kind: the four slots and the {@link PlacedState} of a placed item
 * block (TFC's {@code ShelfBlockEntity} extends {@code PlacedItemBlockEntity}), dropped with the block. A neighbour change
 * ejects the items whose quadrant the block below no longer supports.
 */
public final class FireBrickShelf {
    public static final String ID = "tfp:fire_brick_shelf";

    private FireBrickShelf() {
    }

    public static DeviceKind<PlacedState> kind(PlacedItemEffects effects, PlacedItems.Support support) {
        Objects.requireNonNull(effects, "effects");
        Objects.requireNonNull(support, "support");
        return DeviceKind.builder(ID, PlacedState.CODEC, PlacedState.EMPTY)
            .slots(PlacedRules.SLOTS)
            .slotLimit(1)
            .removal(DeviceKind.RemoveBehaviour.DROP)
            .handler(new DeviceHandler<>() {
                @Override
                public DeviceResult<PlacedState> neighbourChanged(DeviceContext<PlacedState> ctx) {
                    return eject(ctx, support, effects);
                }

                @Override
                public void removed(DeviceContext<PlacedState> ctx) {
                    effects.hide(ctx.block());
                }
            })
            .build();
    }

    /** TFC {@code ejectInventoryIfNeeded}: a small item needs its quadrant, a large one all four. Region thread. */
    static DeviceResult<PlacedState> eject(DeviceContext<PlacedState> ctx, PlacedItems.Support support,
            PlacedItemEffects effects) {
        Block block = ctx.block();
        boolean[] supported = support.supported(block.getRelative(BlockFace.DOWN));
        boolean large = ctx.deviceState().large();
        DeviceInventory<PlacedState> inv = ctx.inventory();
        List<ItemStack> ejected = new ArrayList<>();
        for (int slot = 0; slot < PlacedRules.SLOTS; slot++) {
            ItemStack stack = inv.get(slot);
            boolean held = large ? PlacedRules.isFullContents(supported) : supported[slot];
            if (!held && !StackCodec.isEmpty(stack)) {
                ejected.add(stack);
                inv = inv.set(slot, ItemStack.empty());
            }
        }
        if (ejected.isEmpty()) {
            return DeviceResult.pass();
        }
        DeviceRecord<PlacedState> record = inv.record();
        if (large) {
            record = record.withState(record.state().withLarge(false));
        }
        ejected.forEach(s -> block.getWorld().dropItemNaturally(new Location(block.getWorld(), block.getX() + 0.5, block.getY() + 0.5,
            block.getZ() + 0.5), s));
        List<ItemStack> left = new ArrayList<>(PlacedRules.SLOTS);
        for (int slot = 0; slot < PlacedRules.SLOTS; slot++) {
            left.add(inv.get(slot));
        }
        effects.show(block, record.state(), left);
        return DeviceResult.update(record);
    }
}
