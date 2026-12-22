/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/GlassBlowpipeItem.java @ c3b4d9536 (useOn, consumeBlowpipe)
 */
package dev.tfp.paper.glassblock;

import dev.tfp.core.glass.GlassBlowpipes;
import dev.tfp.core.glass.GlassOperation;
import dev.tfp.core.glass.GlassRecipe;
import dev.tfp.core.glass.GlassState;
import dev.tfp.core.glassblock.GlassPour;
import dev.tfp.paper.advancement.criteria.AdvancementTriggerEvent;
import dev.tfp.paper.advancement.criteria.CriteriaMap;
import dev.tfp.paper.glass.GlassPdc;
import dev.tfp.paper.i18n.Messages;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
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

/**
 * PAR-PROC-17: a right click with a glass blowpipe on a block pours the glass into a basin or onto a pouring table, when a
 * recipe ends with that pour. Runs before {@code GlassListener} (PAR-PROC-16), as TFC's {@code useOn} runs before
 * {@code use}: a click that pours nothing goes on to the blowpipe's operations.
 *
 * <p>Runs on the thread of the event; when that thread does not own the target block (Folia, never within reach in practice)
 * the click is left alone.
 */
public final class PourListener implements Listener {
    /**
     * @param ids         the custom or vanilla id of a stack, {@code ""} for none
     * @param temperature the temperature of a stack
     * @param create      a new stack of one of our items, null when it does not exist
     */
    public record Services(Function<ItemStack, String> ids, ToDoubleFunction<ItemStack> temperature,
            Function<String, ItemStack> create, Collection<GlassRecipe> recipes, DoubleSupplier random, Messages messages,
            Scheduler scheduler) {
        public Services {
            Objects.requireNonNull(ids, "ids");
            Objects.requireNonNull(temperature, "temperature");
            Objects.requireNonNull(create, "create");
            Objects.requireNonNull(recipes, "recipes");
            Objects.requireNonNull(random, "random");
            Objects.requireNonNull(messages, "messages");
            Objects.requireNonNull(scheduler, "scheduler");
        }
    }

    private final CoolingGlass glass;
    private final Services services;

    public PourListener(CoolingGlass glass, Services services) {
        this.glass = Objects.requireNonNull(glass, "glass");
        this.services = Objects.requireNonNull(services, "services");
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || clicked == null || event.getHand() == null
                || event.useItemInHand() == Event.Result.DENY || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        if (pour(event.getPlayer(), event.getHand(), clicked, event.getBlockFace())) {
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            event.setCancelled(true);
        }
    }

    private static String toTfc(String id) {
        return id.startsWith("tfp:") ? "tfc:" + id.substring(4) : id;
    }

    private static String toOurs(String id) {
        return id.startsWith("tfc:") ? "tfp:" + id.substring(4) : id;
    }

    /** TFC {@code useOn}. Returns whether glass was poured. */
    boolean pour(Player player, EquipmentSlot hand, Block clicked, BlockFace face) {
        // vanilla: an item cannot be used on a block in adventure mode, by a spectator or while it cools down
        if (player.getGameMode() == GameMode.ADVENTURE || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        ItemStack held = player.getInventory().getItem(hand);
        if (held == null || held.isEmpty()) {
            return false;
        }
        String pipe = toTfc(services.ids().apply(held));
        Block center = clicked.getRelative(face);
        if (!GlassBlowpipes.isGlassBlowpipe(pipe) || player.hasCooldown(held) || !owns(clicked) || !owns(center)) {
            return false;
        }
        GlassState state = GlassPdc.read(held).orElse(GlassState.EMPTY);
        float temperature = (float) services.temperature().applyAsDouble(held);
        if (glass.isBasin(center)) {
            Optional<String> result = result(player, state, GlassOperation.BASIN_POUR, temperature);
            if (result.isPresent() && glass.pourBasin(center, result.get())) {
                consume(player, hand, pipe);
                AdvancementTriggerEvent.publish(player, CriteriaMap.BASIN_POUR); // TFC BASIN_POUR
                return true;
            }
        }
        if (face == BlockFace.UP && glass.isTable(clicked)) {
            Optional<String> result = result(player, state, GlassOperation.TABLE_POUR, temperature);
            if (result.isPresent() && glass.pourTable(center, result.get())) {
                consume(player, hand, pipe);
                player.sendActionBar(Component.text(services.messages().get(player, "glassblock.flatten_me")));
                AdvancementTriggerEvent.publish(player, CriteriaMap.TABLE_POUR); // TFC TABLE_POUR
                return true;
            }
        }
        return false;
    }

    /** What {@code op} makes of the glass; empty without a recipe, or when it is too cold (the player is told). */
    private Optional<String> result(Player player, GlassState state, GlassOperation op, float temperature) {
        Optional<GlassPour.Attempt> attempt = GlassPour.attempt(services.recipes(), state, op, temperature);
        if (attempt.isPresent() && !attempt.get().hot()) {
            player.sendActionBar(Component.text(services.messages().get(player, "glass.not_hot_enough"), NamedTextColor.RED));
            return Optional.empty();
        }
        return attempt.map(a -> toOurs(a.result().item()));
    }

    /** TFC {@code consumeBlowpipe}: the hand holds the empty blowpipe, or nothing when it broke. In every game mode. */
    private void consume(Player player, EquipmentSlot hand, String pipe) {
        boolean broke = services.random().getAsDouble() < GlassBlowpipes.breakChance(pipe);
        player.getInventory().setItem(hand, broke ? null : services.create().apply(toOurs(GlassBlowpipes.transform(pipe))));
    }

    private boolean owns(Block block) {
        return services.scheduler().isOwner(block.getWorld(), block.getX() >> 4, block.getZ() >> 4);
    }
}
