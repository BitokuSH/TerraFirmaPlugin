/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/plant/KrummholzBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (registerFlowerPotFlowers)
 */
package dev.tfp.paper.krummholz;

import dev.tfp.core.krummholz.KrummholzRules;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-DECO-33: krummholz columns and flower pot filling. Direct player actions, on the block's region thread; neighbour
 * updates after a removal run one tick later, when the event's block is gone.
 */
final class KrummholzListener implements Listener {
    private final CustomBlocks blocks;
    private final CustomItems items;
    private final Predicate<Block> sturdyTop;
    private final Consumer<Block> dropAndRemove;
    private final BiConsumer<Block, Runnable> later;

    KrummholzListener(CustomBlocks blocks, CustomItems items, Predicate<Block> sturdyTop, Consumer<Block> dropAndRemove,
            BiConsumer<Block, Runnable> later) {
        this.blocks = blocks;
        this.items = items;
        this.sturdyTop = sturdyTop;
        this.dropAndRemove = dropAndRemove;
        this.later = later;
    }

    private Optional<BlockStateRef> krummholz(Block block) {
        return blocks.stateAt(block).filter(s -> KrummholzRules.isKrummholz(s.id()));
    }

    private boolean same(Block block, String id) {
        return blocks.stateAt(block).map(s -> s.id().equals(id)).orElse(false);
    }

    private static KrummholzRules.State read(BlockStateRef state) {
        return new KrummholzRules.State(Boolean.parseBoolean(state.properties().get("tip")),
            Boolean.parseBoolean(state.properties().get("snowy")), Boolean.parseBoolean(state.properties().get("bottom")));
    }

    private void write(Block block, String id, KrummholzRules.State state) {
        java.util.SortedMap<String, String> properties = new java.util.TreeMap<>();
        properties.put("tip", Boolean.toString(state.tip()));
        properties.put("snowy", Boolean.toString(state.snowy()));
        properties.put("bottom", Boolean.toString(state.bottom()));
        blocks.place(block, new BlockStateRef(id, properties), false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        Optional<BlockStateRef> state = krummholz(placed);
        if (state.isEmpty()) {
            return;
        }
        String id = state.get().id();
        Block below = placed.getRelative(BlockFace.DOWN);
        boolean sameBelow = same(below, id);
        if (!KrummholzRules.canSurvive(sameBelow, sturdyTop.test(below))) {
            event.setCancelled(true);
            return;
        }
        write(placed, id, KrummholzRules.placed(sameBelow));
        if (sameBelow) {
            refresh(below);
        }
    }

    /** {@code updateShape} and {@code tick} of the block at {@code block} against its vertical neighbours. */
    void refresh(Block block) {
        Optional<BlockStateRef> state = krummholz(block);
        if (state.isEmpty()) {
            return;
        }
        String id = state.get().id();
        Block below = block.getRelative(BlockFace.DOWN);
        boolean sameBelow = same(below, id);
        if (!KrummholzRules.canSurvive(sameBelow, sturdyTop.test(below))) {
            dropAndRemove.accept(block);
            refresh(block.getRelative(BlockFace.UP)); // the column above has lost its support too
            return;
        }
        KrummholzRules.State now = read(state.get());
        KrummholzRules.State next = KrummholzRules.updated(now, sameBelow, same(block.getRelative(BlockFace.UP), id));
        if (!next.equals(now)) {
            write(block, id, next);
        }
    }

    /** A block is going away: update its vertical neighbours once it is gone. */
    private void removed(Block block) {
        Block above = block.getRelative(BlockFace.UP);
        Block below = block.getRelative(BlockFace.DOWN);
        if (krummholz(above).isEmpty() && krummholz(below).isEmpty()) {
            return;
        }
        later.accept(block, () -> {
            refresh(above);
            refresh(below);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        removed(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        removed(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().forEach(this::removed);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().forEach(this::removed);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getHand() == null
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        GameMode mode = player.getGameMode();
        if (mode != GameMode.SURVIVAL && mode != GameMode.CREATIVE) {
            return;
        }
        ItemStack held = event.getItem();
        boolean empty = held == null || held.getType().isAir();
        if (player.isSneaking() && !empty) {
            return;
        }
        if (!empty && snow(event, player, block, held)) {
            return;
        }
        if (!empty && block.getType() == Material.FLOWER_POT) {
            fillPot(event, player, block, held);
        } else if (empty && event.getHand() == EquipmentSlot.HAND) {
            emptyPot(event, player, block);
        }
    }

    private boolean snow(PlayerInteractEvent event, Player player, Block block, ItemStack held) {
        if (held.getType() != Material.SNOW || items.idOf(held).isPresent()) {
            return false;
        }
        Optional<BlockStateRef> state = krummholz(block);
        if (state.isEmpty()) {
            return false;
        }
        Optional<KrummholzRules.State> snowed = KrummholzRules.snowed(read(state.get()));
        if (snowed.isEmpty()) {
            return false;
        }
        event.setCancelled(true);
        write(block, state.get().id(), snowed.get());
        block.getWorld().playSound(block.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_SNOW_PLACE, SoundCategory.BLOCKS, 1f, 0.8f);
        consume(event, player, held);
        return true;
    }

    private void fillPot(PlayerInteractEvent event, Player player, Block pot, ItemStack held) {
        Optional<String> potted = items.idOf(held).flatMap(KrummholzRules::pottedBlock).filter(blocks::exists);
        if (potted.isEmpty() || !blocks.place(pot, BlockStateRef.of(potted.get()), true)) {
            return;
        }
        event.setCancelled(true);
        consume(event, player, held);
    }

    private void emptyPot(PlayerInteractEvent event, Player player, Block block) {
        Optional<ItemStack> plant = blocks.stateAt(block).flatMap(s -> KrummholzRules.plantOf(s.id()))
            .flatMap(id -> items.create(id, 1));
        if (plant.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        blocks.remove(block);
        block.setType(Material.FLOWER_POT);
        player.getInventory().addItem(plant.get()).values()
            .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    private static void consume(PlayerInteractEvent event, Player player, ItemStack held) {
        player.swingHand(event.getHand());
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        held.setAmount(held.getAmount() - 1);
        player.getInventory().setItem(event.getHand(), held.getAmount() <= 0 ? null : held);
    }
}
