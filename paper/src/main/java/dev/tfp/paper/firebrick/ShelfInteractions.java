/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ShelfBlock.java @ c3b4d9536 (useItemOn),
 *       blockentities/PlacedItemBlockEntity.java @ c3b4d9536 (onRightClick, insertItem)
 */
package dev.tfp.paper.firebrick;

import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.placed.PlacedRules;
import dev.tfp.core.placed.PlacedState;
import dev.tfp.paper.device.DeviceInventory;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.placed.PlacedItemEffects;
import dev.tfp.paper.placed.PlacedItems;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/**
 * PAR-DECO-16: the clicks of the fire brick shelf. TFC's items stand at the bottom of the shelf's cell, where the client
 * targets their 1 px outline; a vanilla client sees only the plate under the ceiling, so the same click lands on the top face
 * of the block below the shelf: that click puts into or takes from the quadrant under the cursor. A click on the shelf's own
 * top face with an item places it above (a placed item), as TFC.
 */
public final class ShelfInteractions implements Listener {
    private final CustomBlocks blocks;
    private final DeviceService devices;
    private final DeviceKind<PlacedState> kind;
    private final PlacedItems shelf;
    private final PlacedItems above;
    private final PlacedItems.Support support;
    private final PlacedItemEffects effects;
    private final Scheduler scheduler;

    /**
     * @param shelf the insertion into shelf slots ({@link PlacedItems#insert} on the shelf kind)
     * @param above the placed item block of the space above a shelf; null when placed items are off
     */
    public ShelfInteractions(CustomBlocks blocks, DeviceService devices, DeviceKind<PlacedState> kind, PlacedItems shelf,
            PlacedItems above, PlacedItems.Support support, PlacedItemEffects effects, Scheduler scheduler) {
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.shelf = Objects.requireNonNull(shelf, "shelf");
        this.above = above;
        this.support = Objects.requireNonNull(support, "support");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() == null || event.getBlockFace() != BlockFace.UP
                || event.useInteractedBlock() == Event.Result.DENY || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Block clicked = event.getClickedBlock();
        Vector relative = event.getClickedPosition();
        Player player = event.getPlayer();
        if (clicked == null || relative == null || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Block over = clicked.getRelative(BlockFace.UP);
        if (!owns(clicked) || !owns(over)) {
            return;
        }
        Location at = clicked.getLocation();
        double x = at.getX() + relative.getX();
        double z = at.getZ() + relative.getZ();
        if (isShelf(over)) {
            if (click(player, event.getHand(), over, x, z)) {
                deny(event);
            }
        } else if (above != null && isShelf(clicked) && player.getGameMode() != GameMode.ADVENTURE && !sneakingWithItem(player)
                && above.place(player, event.getHand(), clicked, x, z)) {
            deny(event);
        }
    }

    boolean isShelf(Block block) {
        return blocks.stateAt(block).map(s -> s.id().equals(FireBrickShelf.ID)).orElse(false);
    }

    /**
     * TFC {@code onRightClick} on the slot under {@code (x, z)}: an empty main hand or sneaking takes back, anything else
     * puts one item in. A quadrant the block below does not support has no outline in TFC and takes no click.
     *
     * @return whether an item moved
     */
    boolean click(Player player, EquipmentSlot hand, Block block, double x, double z) {
        boolean[] supported = support.supported(block.getRelative(BlockFace.DOWN));
        if (!supported[PlacedRules.slotSelected(x, z)]) {
            return false;
        }
        if (PlacedRules.takes(StackCodec.isEmpty(player.getInventory().getItemInMainHand()), player.isSneaking())) {
            return take(player, block, x, z);
        }
        return shelf.insert(player, hand, block, x, z);
    }

    /** As {@link PlacedItems#take}, but the empty shelf stays. */
    private boolean take(Player player, Block block, double x, double z) {
        int slot = PlacedRules.slotSelected(x, z);
        ItemStack[] taken = {null};
        Optional<DeviceRecord<PlacedState>> stored = devices.edit(block, kind, (record, now) -> {
            DeviceInventory<PlacedState> inv = new DeviceInventory<>(kind, record, devices.stacks());
            boolean[] occupied = new boolean[PlacedRules.SLOTS];
            for (int i = 0; i < occupied.length; i++) {
                occupied[i] = !StackCodec.isEmpty(inv.get(i));
            }
            Optional<PlacedRules.Take> t = PlacedRules.take(record.state(), occupied, slot);
            if (t.isEmpty()) {
                return record;
            }
            taken[0] = inv.get(t.get().slot());
            return inv.set(t.get().slot(), ItemStack.empty()).record().withState(t.get().state());
        });
        if (stored.isEmpty() || taken[0] == null) {
            return false;
        }
        for (ItemStack rest : player.getInventory().addItem(taken[0]).values()) {
            player.getWorld().dropItem(player.getLocation(), rest);
        }
        DeviceInventory<PlacedState> inv = new DeviceInventory<>(kind, stored.get(), devices.stacks());
        List<ItemStack> slots = new ArrayList<>(PlacedRules.SLOTS);
        for (int i = 0; i < PlacedRules.SLOTS; i++) {
            slots.add(inv.get(i));
        }
        effects.show(block, stored.get().state(), slots);
        return true;
    }

    private static boolean sneakingWithItem(Player player) {
        return player.isSneaking() && !(StackCodec.isEmpty(player.getInventory().getItemInMainHand())
            && StackCodec.isEmpty(player.getInventory().getItemInOffHand()));
    }

    private boolean owns(Block block) {
        return scheduler.isOwner(block.getWorld(), block.getX() >> 4, block.getZ() >> 4);
    }

    private static void deny(PlayerInteractEvent event) {
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
    }
}
