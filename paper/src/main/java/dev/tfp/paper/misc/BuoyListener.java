/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/BuoyBlock.java @ c3b4d9536 (primary; full list below)
 * file: src/main/java/net/dries007/tfc/common/blocks/BuoyBlock.java, blockentities/BuoyBlockEntity.java, items/PlaceOnWaterBlockItem.java @ c3b4d9536
 */
package dev.tfp.paper.misc;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import java.util.Optional;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-DECO-29: buoys float on source water and hold the line of a lobster trap below them. A lobster trap put on a buoy
 * sits under it, rope sinks it, an empty hand recalls it, and a line whose trap is gone gives its rope back.
 */
final class BuoyListener implements Listener {
    static final String PREFIX = "tfp:buoy/";
    static final String TRAP_ID = "tfp:lobster_trap";
    static final String ROPE_ID = "tfp:rope";

    /** Moves the lobster trap (its contents too) from one water source to another; false when it could not. */
    @FunctionalInterface
    interface TrapMover {
        boolean move(Block from, Block to);
    }

    /** Runs a task one tick later on the block's region. */
    @FunctionalInterface
    interface Later {
        void run(Block block, Runnable task);
    }

    private final CustomBlocks blocks;
    private final CustomItems items;
    private final BuoyStore store;
    private final TrapMover mover;
    private final Later later;

    BuoyListener(CustomBlocks blocks, CustomItems items, BuoyStore store, TrapMover mover, Later later) {
        this.blocks = blocks;
        this.items = items;
        this.store = store;
        this.mover = mover;
        this.later = later;
    }

    static boolean isSource(Block block) {
        return block.getType() == Material.WATER
            && (!(block.getBlockData() instanceof Levelled level) || level.getLevel() == 0);
    }

    private boolean isBuoy(Block block) {
        return blocks.stateAt(block).map(s -> s.id().startsWith(PREFIX)).orElse(false);
    }

    private boolean isTrap(Block block) {
        return blocks.stateAt(block).map(s -> s.id().equals(TRAP_ID)).orElse(false);
    }

    private static Block trapPos(Block buoy, BuoyStore.Line line) {
        return buoy.getRelative(BlockFace.DOWN, 1 + line.ropes());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Action action = event.getAction();
        if ((action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) || event.getHand() == null) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ItemStack held = event.getItem();
        Optional<String> id = held == null || held.getType().isAir() ? Optional.empty() : items.idOf(held);
        Block clicked = event.getClickedBlock();
        if (clicked != null && isBuoy(clicked) && event.useInteractedBlock() != Event.Result.DENY) {
            useBuoy(event, player, clicked, held, id);
        } else if (event.getHand() != null && id.filter(i -> i.startsWith(PREFIX)).isPresent()
                && player.getGameMode() != GameMode.ADVENTURE) {
            placeOnWater(event, player, held, id.get());
        }
    }

    private void placeOnWater(PlayerInteractEvent event, Player player, ItemStack held, String id) {
        var hit = player.rayTraceBlocks(5, FluidCollisionMode.SOURCE_ONLY);
        if (hit == null || hit.getHitBlock() == null || !isSource(hit.getHitBlock())) {
            return;
        }
        Block target = hit.getHitBlock().getRelative(BlockFace.UP);
        if (!target.getType().isAir() || !blocks.place(target, BlockStateRef.of(id), false)) {
            return;
        }
        event.setCancelled(true);
        consume(player, event.getHand(), held, 1);
        sound(target, Sound.BLOCK_WOOD_PLACE);
    }

    private void useBuoy(PlayerInteractEvent event, Player player, Block buoy, ItemStack held, Optional<String> id) {
        BuoyStore.Line line = store.get(buoy);
        boolean connected = line.trap() && isTrap(trapPos(buoy, line));
        boolean disconnected = line.trap() && !connected;
        if (disconnected) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                release(player, buoy, line);
            }
        } else if (!line.trap() && id.filter(TRAP_ID::equals).isPresent()) {
            event.setCancelled(true);
            attach(player, event.getHand(), buoy, held);
        } else if (connected && id.filter(ROPE_ID::equals).isPresent()) {
            event.setCancelled(true);
            sink(player, event.getHand(), buoy, line, held);
        } else if (held == null || held.getType().isAir()) {
            if (connected && line.ropes() > 0 && event.getHand() == EquipmentSlot.HAND) {
                event.setCancelled(true);
                recall(player, buoy, line);
            }
        } else {
            event.setCancelled(true); // TFC: any other item does nothing on a buoy (no placing against it)
        }
    }

    private void attach(Player player, EquipmentSlot hand, Block buoy, ItemStack held) {
        Block below = buoy.getRelative(BlockFace.DOWN);
        if (!isSource(below)) {
            return;
        }
        BlockStateRef trap = BlockStateRef.of(TRAP_ID)
            .with("facing", opposite(player.getLocation().getYaw())).with("trap", "open").with("fluid", "water");
        if (!blocks.place(below, trap, false)) {
            return;
        }
        store.put(buoy, new BuoyStore.Line(0, true));
        consume(player, hand, held, 1);
        sound(below, Sound.BLOCK_METAL_PLACE);
    }

    static String opposite(float yaw) {
        String[] facing = {"north", "east", "south", "west"}; // yaw 0 looks south
        return facing[Math.floorMod(Math.round(yaw / 90f), 4)];
    }

    private void sink(Player player, EquipmentSlot hand, Block buoy, BuoyStore.Line line, ItemStack held) {
        Block from = trapPos(buoy, line);
        int steps = 0;
        while (steps < held.getAmount() && isSource(from.getRelative(BlockFace.DOWN, steps + 1))) {
            steps++;
        }
        if (steps == 0 || !mover.move(from, from.getRelative(BlockFace.DOWN, steps))) {
            return;
        }
        store.put(buoy, new BuoyStore.Line(line.ropes() + steps, true));
        consume(player, hand, held, steps);
        sound(buoy, Sound.ENTITY_FISHING_BOBBER_SPLASH);
    }

    private void recall(Player player, Block buoy, BuoyStore.Line line) {
        Block from = trapPos(buoy, line);
        int steps = 0;
        while (steps < line.ropes() && isSource(from.getRelative(BlockFace.UP, steps + 1))) {
            steps++;
        }
        if (steps == 0 || !mover.move(from, from.getRelative(BlockFace.UP, steps))) {
            return;
        }
        store.put(buoy, new BuoyStore.Line(line.ropes() - steps, true));
        giveRopes(player, steps);
        sound(buoy, Sound.ENTITY_FISHING_BOBBER_RETRIEVE);
    }

    private void release(Player player, Block buoy, BuoyStore.Line line) {
        sound(buoy, Sound.ITEM_LEAD_BREAK);
        giveRopes(player, line.ropes());
        store.put(buoy, BuoyStore.Line.NONE);
    }

    private void giveRopes(Player player, int count) {
        if (player.getGameMode() == GameMode.CREATIVE || count <= 0) {
            return;
        }
        items.create(ROPE_ID, count).ifPresent(stack -> player.getInventory().addItem(stack).values()
            .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest)));
    }

    private void dropLine(Block buoy) {
        BuoyStore.Line line = store.get(buoy);
        if (line.ropes() > 0) {
            items.create(ROPE_ID, line.ropes())
                .ifPresent(stack -> buoy.getWorld().dropItemNaturally(buoy.getLocation().add(0.5, 0.5, 0.5), stack));
        }
        store.put(buoy, BuoyStore.Line.NONE);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        if (isBuoy(placed) && (!isSource(placed.getRelative(BlockFace.DOWN))
                || event.getBlockReplacedState().getType() == Material.WATER)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isBuoy(event.getBlock())) {
            dropLine(event.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        Block water = event.getBlock();
        Block above = water.getRelative(BlockFace.UP);
        if (isBuoy(above)) {
            later.run(above, () -> {
                if (isBuoy(above) && !isSource(water)) {
                    dropLine(above);
                    blocks.stateAt(above).flatMap(s -> items.create(s.id(), 1)).ifPresent(stack -> above.getWorld()
                        .dropItemNaturally(above.getLocation().add(0.5, 0.5, 0.5), stack));
                    blocks.remove(above);
                }
            });
        }
    }

    private static void consume(Player player, EquipmentSlot hand, ItemStack held, int count) {
        player.swingHand(hand);
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        held.setAmount(held.getAmount() - count);
        player.getInventory().setItem(hand, held.getAmount() <= 0 ? null : held);
    }

    private static void sound(Block block, Sound sound) {
        block.getWorld().playSound(block.getLocation().add(0.5, 0.5, 0.5), sound, SoundCategory.BLOCKS, 1f, 1f);
    }
}
