/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/CrateBlock.java @ c3b4d9536 (primary; full list below)
 * file: src/main/java/net/dries007/tfc/common/blocks/CrateBlock.java, blockentities/CrateBlockEntity.java @ c3b4d9536
 */
package dev.tfp.paper.misc;

import dev.tfp.core.misc.CrateRules;
import dev.tfp.core.persist.DataMap;
import dev.tfp.core.persist.VersionedCodec;
import dev.tfp.paper.device.DeviceContext;
import dev.tfp.paper.device.DeviceHandler;
import dev.tfp.paper.device.DeviceInventory;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.core.device.DeviceRecord;
import dev.tfp.paper.device.DeviceResult;
import dev.tfp.paper.device.StackCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * The crate (PAR-DECO-29): 36 slots of one item. Holding an item inserts it, a second empty-handed click within 10 game
 * ticks puts in everything that matches, an empty hand takes one stack and a sneaking empty hand takes all.
 */
final class CrateDevice implements DeviceHandler<Long> {
    static final String ID = "tfp:wood/crate";
    static final VersionedCodec<Long> CODEC = VersionedCodec.<Long>builder("crate", 1).build(
        (click, out) -> out.putString("click", Long.toString(click)),
        in -> Long.parseLong(in.requireString("click")));

    private final Predicate<ItemStack> allowed;
    private final ToLongFunction<Block> gameTime;

    /** @param allowed fits a chest and is no container */
    CrateDevice(Predicate<ItemStack> allowed, ToLongFunction<Block> gameTime) {
        this.allowed = allowed;
        this.gameTime = gameTime;
    }

    DeviceKind<Long> kind() {
        return DeviceKind.builder(ID, CODEC, CrateRules.NO_CLICK)
            .slots(CrateRules.SLOTS)
            .filter((slot, stack) -> allowed.test(stack))
            .removal(DeviceKind.RemoveBehaviour.DROP)
            .comparator(record -> comparator(record))
            .handler(this)
            .build();
    }

    private static int comparator(DeviceRecord<Long> record) {
        double fill = 0;
        int used = 0;
        for (var blob : record.nonEmptySlots()) {
            ItemStack stack = StackCodec.PAPER.decode(blob);
            fill += stack.getAmount() / (double) Math.min(64, stack.getMaxStackSize());
            used++;
        }
        return CrateRules.comparatorSignal(fill, used);
    }

    /** {@code CrateBlockEntity.isItemValid}, against the first filled slot. */
    boolean accepts(DeviceInventory<Long> inventory, ItemStack candidate) {
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < CrateRules.SLOTS; i++) {
            ItemStack stack = inventory.get(i);
            slots.add(StackCodec.isEmpty(stack) ? null : stack);
        }
        return CrateRules.accepts(candidate, slots, allowed, stack -> false, ItemStack::isSimilar);
    }

    @Override
    public DeviceResult<Long> useWithItem(DeviceContext<Long> ctx) {
        Player player = ctx.player();
        DeviceInventory<Long> inventory = ctx.inventory();
        long now = gameTime.applyAsLong(ctx.block());
        if (StackCodec.isEmpty(ctx.item())) {
            if (ctx.hand() != EquipmentSlot.HAND) {
                return DeviceResult.pass();
            }
            if (CrateRules.isDoubleClick(now, ctx.deviceState())) {
                sound(ctx.block(), Sound.BLOCK_WOOD_PLACE);
                return DeviceResult.consume(insertAll(inventory, player).record().withState(CrateRules.NO_CLICK));
            }
            sound(ctx.block(), Sound.BLOCK_WOOD_HIT);
            return DeviceResult.consume(take(inventory, player, player.isSneaking()).record());
        }
        if (!accepts(inventory, ctx.item())) {
            return DeviceResult.pass();
        }
        var inserted = inventory.insert(ctx.item());
        player.getInventory().setItem(ctx.hand(), inserted.remainder());
        sound(ctx.block(), Sound.BLOCK_WOOD_PLACE);
        return DeviceResult.consume(inserted.inventory().record().withState(now));
    }

    private DeviceInventory<Long> insertAll(DeviceInventory<Long> inventory, Player player) {
        ItemStack[] stacks = player.getInventory().getStorageContents();
        for (int i = 0; i < stacks.length; i++) {
            if (stacks[i] == null || stacks[i].getType().isAir() || !accepts(inventory, stacks[i])) {
                continue;
            }
            var inserted = inventory.insert(stacks[i]);
            inventory = inserted.inventory();
            stacks[i] = inserted.remainder().isEmpty() ? null : inserted.remainder();
        }
        player.getInventory().setStorageContents(stacks);
        return inventory;
    }

    /** One stack of items, or with {@code all} everything. */
    private DeviceInventory<Long> take(DeviceInventory<Long> inventory, Player player, boolean all) {
        ItemStack gathered = null;
        for (int i = 0; i < CrateRules.SLOTS; i++) {
            ItemStack slot = inventory.get(i);
            if (StackCodec.isEmpty(slot)) {
                continue;
            }
            int want = all ? slot.getAmount() : slot.getMaxStackSize() - (gathered == null ? 0 : gathered.getAmount());
            if (want <= 0) {
                break;
            }
            var out = inventory.extract(i, want);
            inventory = out.inventory();
            if (all) {
                give(player, out.extracted());
            } else if (gathered == null) {
                gathered = out.extracted();
            } else {
                gathered.setAmount(gathered.getAmount() + out.extracted().getAmount());
            }
        }
        if (gathered != null) {
            give(player, gathered);
        }
        return inventory;
    }

    private static void give(Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values()
            .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    private static void sound(Block block, Sound sound) {
        block.getWorld().playSound(block.getLocation().add(0.5, 0.5, 0.5), sound, SoundCategory.BLOCKS, 1f, 1f);
    }
}
