/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCCakeBlock.java @ c3b4d9536
 */
package dev.tfp.paper.misc;

import dev.tfp.core.misc.CakeRules;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.light.candle.CandleDevice;
import java.util.OptionalInt;
import java.util.function.Consumer;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Eating TFC's cake, and the slice a candle cake gives ({@link CandleDevice.CakeEating}). PAR-DECO-29. */
final class CakeListener implements Listener, CandleDevice.CakeEating {
    static final String CAKE = "tfp:cake";
    static final String BITES = "bites";

    private final CustomBlocks blocks;
    private final CustomItems items;
    private final Consumer<Player> feed;

    /** @param feed records one slice of cake in the player's nutrition and hunger */
    CakeListener(CustomBlocks blocks, CustomItems items, Consumer<Player> feed) {
        this.blocks = blocks;
        this.items = items;
        this.feed = feed;
    }

    @Override
    public boolean eat(Player player) {
        boolean invulnerable = player.getGameMode() == GameMode.CREATIVE;
        if (!CakeRules.canEat(player.getFoodLevel(), invulnerable)) {
            return false;
        }
        feed.accept(player);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        BlockStateRef state = blocks.stateAt(block).filter(s -> s.id().equals(CAKE)).orElse(null);
        if (state == null || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        var held = event.getItem();
        boolean holding = held != null && !held.getType().isAir();
        // a candle goes onto the cake (the candle module); sneaking with an item uses the item
        if (holding && (player.isSneaking() || items.idOf(held).filter(id -> id.startsWith("tfp:candle")).isPresent())) {
            return;
        }
        if (!eat(player)) {
            return;
        }
        event.setCancelled(true);
        OptionalInt next = CakeRules.afterBite(Integer.parseInt(state.properties().getOrDefault(BITES, "0")));
        if (next.isPresent()) {
            blocks.place(block, state.with(BITES, Integer.toString(next.getAsInt())), false);
        } else {
            blocks.remove(block);
        }
        player.swingHand(EquipmentSlot.HAND);
        block.getWorld().playSound(block.getLocation().add(0.5, 0.5, 0.5), Sound.ENTITY_GENERIC_EAT, SoundCategory.BLOCKS, 1f, 1f);
    }
}
