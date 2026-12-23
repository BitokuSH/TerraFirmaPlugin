/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/RopeItem.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/RopeAnchorBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/MetalRopeAnchorBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/entities/misc/RopeKnot.java @ c3b4d9536
 */
package dev.tfp.paper.rope;

import dev.tfp.core.world.Direction;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityUnleashEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** The rope item, the right click on an anchor and the block events that ropes react to. */
final class RopeListener implements Listener {
    /** {@code RopeItem.getKnotAt}: the box around the player in which a knot can be thrown. */
    static final double THROW_REACH = 7;
    /** {@code RopeKnot.survives}. */
    static final double KEEP_REACH = 16;
    /** One click reaches the server up to twice (block, then item; main hand, then off hand): it must not tie and throw. */
    static final long SAME_CLICK_NANOS = 150_000_000L;

    private record Tied(Block anchor, Knots.Knot knot, long nanos) {
    }

    private final RopeService ropes;
    private final CustomBlocks blocks;
    private final CustomItems items;
    private final Knots knots;
    private final Consumer<Player> hint;
    private final BiConsumer<Block, Runnable> later;
    private final LongSupplier nanos;
    private final Map<UUID, Tied> tied = new ConcurrentHashMap<>();

    /**
     * @param hint shows "right click again to throw"
     * @param later runs a task on the block's region one tick later
     */
    RopeListener(RopeService ropes, CustomBlocks blocks, CustomItems items, Knots knots, Consumer<Player> hint,
            BiConsumer<Block, Runnable> later, LongSupplier nanos) {
        this.ropes = ropes;
        this.blocks = blocks;
        this.items = items;
        this.knots = knots;
        this.hint = hint;
        this.later = later;
        this.nanos = nanos;
    }

    private static boolean builds(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.CREATIVE;
    }

    private boolean isRopeItem(ItemStack stack) {
        return stack != null && items.idOf(stack).filter(RopeStates.ROPE_ITEM::equals).isPresent();
    }

    private static boolean empty(ItemStack stack) {
        return stack == null || stack.getType().isAir();
    }

    // Not ignoreCancelled: Bukkit fires a click in the air as cancelled.
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Action action = event.getAction();
        if (event.getHand() == null || !action.isRightClick() || !builds(player)) {
            return;
        }
        Block clicked = action == Action.RIGHT_CLICK_BLOCK ? event.getClickedBlock() : null;
        Optional<BlockStateRef> state = clicked == null ? Optional.empty() : blocks.stateAt(clicked);
        if (clicked != null && event.getHand() == EquipmentSlot.HAND && event.useInteractedBlock() != Event.Result.DENY
                && !(player.isSneaking() && !(empty(player.getInventory().getItemInMainHand())
                    && empty(player.getInventory().getItemInOffHand())))
                && state.filter(s -> RopeStates.isAnchor(s.id()) && RopeStates.hasRope(s)).isPresent()) {
            event.setCancelled(true);
            player.swingHand(EquipmentSlot.HAND);
            ropes.recall(player, clicked, state.get());
            return;
        }
        if (event.useItemInHand() == Event.Result.DENY || !isRopeItem(event.getItem())) {
            return;
        }
        if (clicked != null && state.isEmpty() && !player.isSneaking() && clicked.getType().isInteractable()) {
            return; // the block's own use comes first
        }
        if (held(player) != null) {
            event.setCancelled(true);
            finish(player, event.getHand());
        } else if (clicked != null && state.filter(RopeStates::canTie).isPresent() && supported(clicked, state.get())) {
            event.setCancelled(true);
            tie(player, clicked);
        }
    }

    /** A rock spike takes a rope only on a sturdy block; the steel anchor stands where it survives. */
    private boolean supported(Block block, BlockStateRef state) {
        return !RopeStates.isSpikeTip(state) || ropes.sturdyBelow(block);
    }

    /** The knot the player can throw: tied by them and at most 7 blocks away. */
    private Tied held(Player player) {
        Tied t = tied.get(player.getUniqueId());
        if (t == null || !t.anchor().getWorld().equals(player.getWorld())) {
            return null;
        }
        Location p = player.getLocation();
        boolean near = Math.abs(t.anchor().getX() - p.getBlockX()) <= THROW_REACH && Math.abs(t.anchor().getY() - p.getBlockY()) <= THROW_REACH
            && Math.abs(t.anchor().getZ() - p.getBlockZ()) <= THROW_REACH;
        return near ? t : null;
    }

    private void tie(Player player, Block anchor) {
        if (tied.values().stream().anyMatch(t -> t.anchor().equals(anchor))) {
            return; // one knot per anchor
        }
        UUID id = player.getUniqueId();
        untie(id);
        Knots.Knot knot = knots.tie(anchor, player, () -> keeps(player, anchor),
            () -> tied.computeIfPresent(id, (k, t) -> t.anchor().equals(anchor) ? null : t));
        tied.put(id, new Tied(anchor, knot, nanos.getAsLong()));
        player.swingHand(EquipmentSlot.HAND);
        hint.accept(player);
    }

    /** {@code RopeKnot.survives}. Region thread of the knot. */
    private boolean keeps(Player player, Block anchor) {
        return player.isOnline() && !player.isDead() && player.getWorld().equals(anchor.getWorld())
            && player.getLocation().distanceSquared(LeashKnots.at(anchor)) <= KEEP_REACH * KEEP_REACH
            && blocks.stateAt(anchor).filter(RopeStates::canTie).isPresent();
    }

    /** {@code RopeItem.use}: throws, or only lets go of the knot while sneaking. */
    private void finish(Player player, EquipmentSlot hand) {
        Tied t = tied.get(player.getUniqueId());
        if (nanos.getAsLong() - t.nanos() < SAME_CLICK_NANOS) {
            return;
        }
        untie(player.getUniqueId());
        player.swingHand(hand);
        if (!player.isSneaking()) {
            ropes.throwRope(player, hand, t.anchor(), direction(player.getLocation().getYaw()));
        }
    }

    /** Vanilla {@code Direction.fromYRot}. */
    static Direction direction(float yaw) {
        return switch (Math.floorMod((int) Math.floor(yaw / 90.0 + 0.5), 4)) {
            case 0 -> Direction.SOUTH;
            case 1 -> Direction.WEST;
            case 2 -> Direction.NORTH;
            default -> Direction.EAST;
        };
    }

    private void untie(UUID player) {
        Tied t = tied.remove(player);
        if (t != null) {
            t.knot().remove();
        }
    }

    void untieAll() {
        tied.keySet().forEach(this::untie);
    }

    /** A click that hits the knot entity is a click with the rope. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onUseKnot(PlayerInteractEntityEvent event) {
        if (tied.values().stream().noneMatch(t -> t.knot().is(event.getRightClicked()))) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (builds(player) && isRopeItem(player.getInventory().getItem(event.getHand())) && held(player) != null) {
            finish(player, event.getHand());
        }
    }

    /** The knot never drops a lead, whatever breaks the leash. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onUnleash(EntityUnleashEvent event) {
        tied.forEach((player, t) -> {
            if (t.knot().is(event.getEntity())) {
                event.setDropLeash(false);
                untie(player);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        untie(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        if (blocks.stateAt(placed).filter(s -> s.id().equals(RopeStates.STEEL_ANCHOR)).isPresent() && !ropes.anchorSurvives(placed)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent event) {
        ropes.changed(event.getBlock());
    }

    /** A block is going away: when it is a rope, break what hung on it once it is gone. */
    private void leaving(Block block) {
        ropes.rope(block).ifPresent(cell -> later.accept(block, () -> {
            if (ropes.rope(block).isEmpty()) {
                ropes.removed(block, cell);
            }
        }));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        leaving(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        leaving(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().forEach(this::leaving);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().forEach(this::leaving);
    }
}
