/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCLightBlock.java @ c3b4d9536
 */
package dev.tfp.paper.misc;

import dev.tfp.core.misc.LightBlockRules;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import java.util.Optional;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * PAR-DECO-35: the light block. Game masters cycle its level by right clicking it; it disappears on its own as TFC's random
 * tick removes it, as one deadline per block (checked on a delayed task and when the chunk loads), not by ticking.
 */
final class LightBlockListener implements Listener {
    /** Runs a task on the block's region after a delay in ticks. */
    @FunctionalInterface
    interface Later {
        void run(Block block, long ticks, Runnable task);
    }

    private final CustomBlocks blocks;
    private final LightStore store;
    private final Predicate<Player> gameMaster;
    private final ToLongFunction<World> gameTime;
    private final ToIntFunction<World> randomTickSpeed;
    private final DoubleSupplier random;
    private final Later later;

    LightBlockListener(CustomBlocks blocks, LightStore store, Predicate<Player> gameMaster, ToLongFunction<World> gameTime,
            ToIntFunction<World> randomTickSpeed, DoubleSupplier random, Later later) {
        this.blocks = blocks;
        this.store = store;
        this.gameMaster = gameMaster;
        this.gameTime = gameTime;
        this.randomTickSpeed = randomTickSpeed;
        this.random = random;
        this.later = later;
    }

    private Optional<BlockStateRef> light(Block block) {
        return blocks.stateAt(block).filter(s -> s.id().equals(LightBlockRules.ID));
    }

    /** Gives the light at {@code block} its removal time. */
    void track(Block block) {
        World world = block.getWorld();
        long lifetime = LightBlockRules.lifetime(random.getAsDouble(), randomTickSpeed.applyAsInt(world));
        if (lifetime == Long.MAX_VALUE) {
            return;
        }
        store.put(block, gameTime.applyAsLong(world) + lifetime);
        later.run(block, lifetime, () -> check(block));
    }

    /** Removes a due light, forgets a record whose block is gone, else waits for the rest of the time. */
    void check(Block block) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return;
        }
        Long due = store.all(block.getChunk()).get(LightStore.pack(block));
        if (due == null) {
            return;
        }
        if (light(block).isEmpty()) {
            store.remove(block);
            return;
        }
        long left = due - gameTime.applyAsLong(block.getWorld());
        if (left > 0) {
            later.run(block, left, () -> check(block));
            return;
        }
        store.remove(block);
        blocks.remove(block);
    }

    void onChunkLoad(Chunk chunk) {
        for (int packed : store.all(chunk).keySet()) {
            Block block = LightStore.unpack(chunk, packed);
            later.run(block, 1, () -> check(block));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (light(event.getBlockPlaced()).isPresent()) {
            track(event.getBlockPlaced());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (light(event.getBlock()).isPresent()) {
            store.remove(event.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        boolean empty = event.getItem() == null || event.getItem().getType().isAir();
        if (player.isSneaking() && !empty) {
            return;
        }
        Optional<BlockStateRef> state = light(block);
        if (state.isEmpty() || !gameMaster.test(player)) {
            return;
        }
        int level = Integer.parseInt(state.get().properties().getOrDefault("level", "15"));
        event.setCancelled(true);
        blocks.place(block, state.get().with("level", Integer.toString(LightBlockRules.nextLevel(level))), false);
        player.swingHand(EquipmentSlot.HAND);
        if (!store.all(block.getChunk()).containsKey(LightStore.pack(block))) {
            track(block);
        }
    }
}
