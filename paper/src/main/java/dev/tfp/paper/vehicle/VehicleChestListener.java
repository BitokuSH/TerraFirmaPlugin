/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/TFCChestBoat.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/entities/misc/TFCMinecartChest.java @ c3b4d9536
 */
package dev.tfp.paper.vehicle;

import dev.tfp.core.vehicle.BoatRules;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-DECO-32: TFC's chest boat and chest minecart have 18 slots. The vanilla carrier has 27, so the third row takes no
 * items. What an item may be is the chest rule of PAR-SURV-06 ({@code ContainerSizeListener}), which runs first.
 */
public final class VehicleChestListener implements Listener {
    static final int SLOTS = BoatRules.CHEST_BOAT_SLOTS;

    private final VehicleData data;

    public VehicleChestListener(VehicleData data) {
        this.data = data;
    }

    private boolean restricted(Inventory inventory) {
        return inventory.getHolder() instanceof Entity e && data.wood(e).isPresent();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!restricted(top)) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= SLOTS && raw < top.getSize()) {
            event.setCancelled(true);
        } else if (raw >= top.getSize() && event.getClick().isShiftClick()) {
            // vanilla would fill the third row
            event.setCancelled(true);
            ItemStack stack = event.getCurrentItem();
            if (stack != null && !stack.isEmpty()) {
                ItemStack rest = moveIn(top, stack.clone());
                event.setCurrentItem(rest);
            }
        } else if (event.getClick() == ClickType.DOUBLE_CLICK) {
            return; // collecting only takes items out
        }
    }

    /** Merges then fills the first 18 slots; returns what is left, or null. */
    static ItemStack moveIn(Inventory inventory, ItemStack stack) {
        int amount = stack.getAmount();
        int max = Math.min(stack.getMaxStackSize(), inventory.getMaxStackSize());
        for (int i = 0; i < SLOTS && amount > 0; i++) {
            ItemStack there = inventory.getItem(i);
            if (there != null && !there.isEmpty() && there.isSimilar(stack) && there.getAmount() < max) {
                int moved = Math.min(amount, max - there.getAmount());
                there.setAmount(there.getAmount() + moved);
                inventory.setItem(i, there);
                amount -= moved;
            }
        }
        for (int i = 0; i < SLOTS && amount > 0; i++) {
            ItemStack there = inventory.getItem(i);
            if (there == null || there.isEmpty()) {
                ItemStack put = stack.clone();
                put.setAmount(Math.min(amount, max));
                inventory.setItem(i, put);
                amount -= put.getAmount();
            }
        }
        if (amount <= 0) {
            return null;
        }
        stack.setAmount(amount);
        return stack;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (restricted(top) && event.getRawSlots().stream().anyMatch(s -> s >= SLOTS && s < top.getSize())) {
            event.setCancelled(true);
        }
    }

    /** Hoppers fill the first free slot: refuse when only the third row has room. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        Inventory destination = event.getDestination();
        if (restricted(destination) && !fits(destination, event.getItem())) {
            event.setCancelled(true);
        }
    }

    private static boolean fits(Inventory inventory, ItemStack stack) {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack there = inventory.getItem(i);
            if (there == null || there.isEmpty()
                    || there.isSimilar(stack) && there.getAmount() < there.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }
}
