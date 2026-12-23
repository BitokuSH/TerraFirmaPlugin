/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/ChiselItem.java @ c3b4d9536 (useOn),
 *       src/main/java/net/dries007/tfc/common/recipes/ChiselRecipe.java @ c3b4d9536 (computeResult),
 *       src/main/java/net/dries007/tfc/network/CycleChiselModePacket.java @ c3b4d9536
 */
package dev.tfp.paper.chisel;

import dev.tfp.core.chisel.ChiselMode;
import dev.tfp.core.chisel.ChiselPlacement;
import dev.tfp.core.chisel.ChiselPlacement.Facing;
import dev.tfp.core.chisel.ChiselPlacement.Stair;
import dev.tfp.core.chisel.ChiselRules;
import dev.tfp.core.chisel.ChiselRules.HitFace;
import dev.tfp.core.chisel.ChiselRules.SlabHalf;
import dev.tfp.paper.integration.BlockStateRef;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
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
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/**
 * PAR-TOOL-09: right-clicking a block with a chisel in the main hand and a hammer in the off hand performs the chisel recipe of
 * the block and the player's mode; sneak + swap hands with a chisel in the main hand moves to the next mode (NP-CLIENT-01: TFC
 * has a key for it) and shows it on the action bar.
 *
 * <p>The click must answer at once whether it is a chisel use, which is a hash lookup in the immutable recipe index. The rest is
 * decide async, apply sync: the event starts the cooldown and snapshots the block, the hit and the stairs around it; a worker
 * computes the placed state ({@link ChiselPlacement}); the block's owner thread checks that the block is still the clicked one
 * and that the player still holds the tools, then asks for the collapse check, and once that is decided (with the same checks
 * again) places the state, gives the extra item, damages the chisel and tells the advancements. A stale use is dropped without
 * any cost. A use that starts a real collapse only makes its hit sound, as TFC's {@code useOn} returns there: nothing is
 * placed, given or damaged and there is no cooldown.
 *
 * <p>As in TFC the extra item is given in creative too and only the durability is spared there. Adventure and spectator players
 * do not chisel, as the game does not let them use items on blocks.
 */
public final class ChiselListener implements Listener {
    private final ChiselServices services;
    private final Executor workers;
    private final BiConsumer<Block, Runnable> owner;

    /**
     * @param workers the CPU pool, for the decision
     * @param owner   runs a task on the thread that owns the block
     */
    public ChiselListener(ChiselServices services, Executor workers, BiConsumer<Block, Runnable> owner) {
        this.services = Objects.requireNonNull(services, "services");
        this.workers = Objects.requireNonNull(workers, "workers");
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!player.isSneaking() || player.getGameMode() == GameMode.SPECTATOR
                || !services.isChisel(player.getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
        ChiselMode next = services.mode(player.getUniqueId()).next();
        services.setMode(player.getUniqueId(), next);
        player.sendActionBar(services.modeMessage(player, next));
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        Player player = event.getPlayer();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || block == null
                || event.useItemInHand() == Event.Result.DENY || event.useInteractedBlock() == Event.Result.DENY
                || player.getGameMode() == GameMode.ADVENTURE || player.getGameMode() == GameMode.SPECTATOR
                || !holdsTools(player) || !Bukkit.isOwnedByCurrentRegion(block.getLocation())) {
            return;
        }
        ItemStack chisel = player.getInventory().getItemInMainHand();
        if (player.hasCooldown(chisel) || !player.isSneaking() && services.hasOwnUse(block)) {
            return;
        }
        BlockStateRef state = services.state(block);
        ChiselMode mode = services.mode(player.getUniqueId());
        Optional<ChiselServices.Recipe> recipe = services.recipe(state.id(), mode);
        if (recipe.isEmpty()) {
            player.sendActionBar(Component.translatable("tfc.chisel.no_recipe"));
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        if (!services.exists(recipe.get().result().id())) {
            player.sendActionBar(Component.translatable("tfc.chisel.cannot_place"));
            return;
        }
        player.setCooldown(chisel, ChiselRules.COOLDOWN_TICKS);
        ChiselPlacement.Context context = context(block, state, event, player);
        workers.execute(() -> {
            BlockStateRef result = recipe.get().result();
            BlockStateRef target = BlockStateRef.of(result.id(),
                    ChiselPlacement.properties(mode, result.properties(), context));
            owner.accept(block, () -> apply(player, block, state, target, recipe.get(), mode));
        });
    }

    /** Runs the collapse check when nothing changed since the click, then the use. Thread that owns the block. */
    private void apply(Player player, Block block, BlockStateRef expected, BlockStateRef target, ChiselServices.Recipe recipe,
            ChiselMode mode) {
        if (!unchanged(player, block, expected)) {
            return;
        }
        CompletableFuture<Boolean> collapses = services.triggerCollapse(block);
        if (collapses.isDone()) {
            finish(collapses.join(), player, block, expected, target, recipe, mode);
        } else {
            collapses.thenAccept(real -> owner.accept(block,
                    () -> finish(real, player, block, expected, target, recipe, mode)));
        }
    }

    private boolean unchanged(Player player, Block block, BlockStateRef expected) {
        return player.isOnline() && Bukkit.isOwnedByCurrentRegion(player) && holdsTools(player)
                && services.state(block).equals(expected);
    }

    /** Performs the use, unless it started a real collapse. Thread that owns the block. */
    private void finish(boolean collapses, Player player, Block block, BlockStateRef expected, BlockStateRef target,
            ChiselServices.Recipe recipe, ChiselMode mode) {
        if (!unchanged(player, block, expected)) {
            return;
        }
        if (collapses) {
            services.playHitSound(block);
            player.setCooldown(player.getInventory().getItemInMainHand(), 0);
            return;
        }
        if (!services.place(block, target)) {
            player.sendActionBar(Component.translatable("tfc.chisel.cannot_place"));
            return;
        }
        ItemStack chisel = player.getInventory().getItemInMainHand();
        services.extraItem(recipe, chisel).ifPresent(extra -> player.getInventory().addItem(extra).values()
                .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest)));
        if (mode != ChiselMode.SMOOTH) {
            services.relight(block);
        }
        services.playHitSound(block);
        services.chiseled(player, target);
        player.swingMainHand();
        if (player.getGameMode() != GameMode.CREATIVE) {
            services.damage(player, chisel);
        }
    }

    private boolean holdsTools(Player player) {
        return services.isChisel(player.getInventory().getItemInMainHand())
                && services.isHammer(player.getInventory().getItemInOffHand());
    }

    private ChiselPlacement.Context context(Block block, BlockStateRef state, PlayerInteractEvent event, Player player) {
        Map<Facing, Stair> stairs = new EnumMap<>(Facing.class);
        for (Facing side : Facing.values()) {
            Block next = block.getRelative(BlockFace.valueOf(side.name()));
            if (Bukkit.isOwnedByCurrentRegion(next.getLocation())) {
                stair(services.state(next)).ifPresent(s -> stairs.put(side, s));
            }
        }
        Vector hit = event.getClickedPosition();
        return new ChiselPlacement.Context(HitFace.valueOf(event.getBlockFace().name()), hit == null ? 0.5 : hit.getY(),
                Facing.fromYaw(player.getLocation().getYaw()), "true".equals(state.properties().get("waterlogged")), stairs);
    }

    /** The stair a state is, by the three properties only stairs have together. */
    static Optional<Stair> stair(BlockStateRef state) {
        Map<String, String> p = state.properties();
        if (!p.containsKey("facing") || !p.containsKey("half") || !p.containsKey("shape")) {
            return Optional.empty();
        }
        return Optional.of(new Stair(Facing.valueOf(p.get("facing").toUpperCase(Locale.ROOT)),
                "top".equals(p.get("half")) ? SlabHalf.TOP : SlabHalf.BOTTOM));
    }

    /** What the listener needs from the server; {@link PaperChiselServices} in the plugin. */
    public interface ChiselServices {
        /**
         * A chisel recipe that matched.
         *
         * @param id     the recipe id
         * @param result the state it places, before the mode's properties
         */
        record Recipe(String id, BlockStateRef result) {
        }

        boolean isChisel(ItemStack stack);

        boolean isHammer(ItemStack stack);

        /** The player's mode; smooth for a player whose data is not loaded. */
        ChiselMode mode(UUID player);

        void setMode(UUID player, ChiselMode mode);

        Component modeMessage(Player player, ChiselMode mode);

        /** The state at {@code block}, custom or vanilla. Block's thread. */
        BlockStateRef state(Block block);

        /** Whether a click on the block uses the block itself (a device, a door). Block's thread. */
        boolean hasOwnUse(Block block);

        /** TFC {@code ChiselRecipe.getRecipe}. Any thread. */
        Optional<Recipe> recipe(String blockId, ChiselMode mode);

        /** Whether the block exists on this server. Any thread. */
        boolean exists(String blockId);

        /** The recipe's {@code item_output} for the chisel used. */
        Optional<ItemStack> extraItem(Recipe recipe, ItemStack chisel);

        /**
         * TFC's collapse chance of a chisel use, when the config allows it. Block's thread. Completes, on any thread, with
         * whether a real collapse started.
         */
        CompletableFuture<Boolean> triggerCollapse(Block block);

        /** Block's thread; false when the state was refused. */
        boolean place(Block block, BlockStateRef state);

        /** Sends the light at a block that stopped being a full cube ({@link ChiselRelight}). Block's thread. */
        void relight(Block block);

        void playHitSound(Block block);

        /** TFC {@code TFCAdvancements.CHISELED.trigger}. Player's thread. */
        void chiseled(Player player, BlockStateRef result);

        /** Takes one durability from the chisel. Player's thread. */
        void damage(Player player, ItemStack chisel);
    }
}
