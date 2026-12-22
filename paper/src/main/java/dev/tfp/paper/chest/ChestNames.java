/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/TFCChestBlockEntity.java @ c3b4d9536,
 *       src/main/resources/data/minecraft/loot_table/blocks/chest.json @ c3b4d9536
 */
package dev.tfp.paper.chest;

import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * PAR-DECO-27: a chest's custom name goes onto the chest item it drops, and a vanilla chest block drops TFC's oak chest
 * (TFC's override of vanilla's loot table).
 */
final class ChestNames implements Listener {
    static final String OAK_CHEST = "tfp:wood/chest/oak";

    private record Spot(java.util.UUID world, int x, int y, int z) {
        static Spot of(org.bukkit.Location at) {
            return new Spot(at.getWorld().getUID(), at.getBlockX(), at.getBlockY(), at.getBlockZ());
        }
    }

    private record Pending(String itemId, String name) {
    }

    private final CustomBlocks blocks;
    private final CustomItems items;
    private final BiConsumer<Block, Runnable> expire;
    private final Map<Spot, Pending> pending = new ConcurrentHashMap<>();

    ChestNames(CustomBlocks blocks, CustomItems items, BiConsumer<Block, Runnable> expire) {
        this.blocks = blocks;
        this.items = items;
        this.expire = expire;
    }

    /** The custom name of {@code stack} as JSON, empty when unnamed. */
    String of(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return "";
        }
        ItemMeta meta = stack.getItemMeta();
        Component name = meta == null ? null : meta.customName();
        return name == null ? "" : GsonComponentSerializer.gson().serialize(name);
    }

    static void name(ItemStack stack, String json) {
        stack.editMeta(meta -> meta.customName(GsonComponentSerializer.gson().deserialize(json)));
    }

    /** A named chest block went away: the chest item dropping there takes the name. Region thread. */
    void removed(Block block, String blockId, String name) {
        if (name.isEmpty()) {
            return;
        }
        Spot spot = Spot.of(block.getLocation());
        pending.put(spot, new Pending(blockId, name));
        expire.accept(block, () -> pending.remove(spot));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent event) {
        if (pending.isEmpty()) {
            return;
        }
        Spot spot = Spot.of(event.getLocation());
        Pending chest = pending.get(spot);
        if (chest == null) {
            return;
        }
        ItemStack stack = event.getEntity().getItemStack();
        if (items.idOf(stack).filter(chest.itemId()::equals).isEmpty()) {
            return;
        }
        pending.remove(spot);
        name(stack, chest.name());
        event.getEntity().setItemStack(stack);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVanillaChest(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.CHEST || blocks.stateAt(block).isPresent() || !event.isDropItems()
                || event.getPlayer().getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Optional<ItemStack> oak = items.create(OAK_CHEST, 1);
        if (oak.isEmpty()) {
            return;
        }
        event.setDropItems(false); // the contents still spill, as they are not the block's loot
        if (block.getState(false) instanceof Chest chest && chest.customName() != null) {
            name(oak.get(), GsonComponentSerializer.gson().serialize(chest.customName()));
        }
        block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), oak.get());
    }
}
