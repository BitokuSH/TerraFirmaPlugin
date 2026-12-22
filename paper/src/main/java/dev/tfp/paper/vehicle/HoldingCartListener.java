/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/HoldingMinecart.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/ForgeEventHandler.java @ c3b4d9536 (loading a minecart)
 */
package dev.tfp.paper.vehicle;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import dev.tfp.core.vehicle.HoldingMinecartRules;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Powerable;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleBlockCollisionEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-DECO-32: TFC's holding minecart as a vanilla minecart that carries a block item in its PDC and shows it. Only a
 * cart carrying a sealed powder keg gets a task of its own (the fuse, activator rails, falls); nothing scans the world.
 */
public final class HoldingCartListener implements Listener {
    /** What the cart needs from the rest of the plugin. */
    public record Env(
            // TFC #tfc:minecart_holdable
            Predicate<ItemStack> holdable,
            // TFC getPowderkegStrength: HoldingMinecartRules.NO_KEG without a sealed keg
            ToIntFunction<ItemStack> kegStrength,
            // the look of the held block (sealed, and lit while primed), if it is known
            Function<Held, Optional<BlockData>> display,
            Blast blast) {
    }

    public record Held(ItemStack stack, boolean sealed, boolean lit) {
    }

    @FunctionalInterface
    public interface Blast {
        void explode(Location at, int strength);
    }

    /** The per-cart runtime state of a keg cart (the fuse is lost on a restart: it lasts 4 s). */
    static final class Fuse {
        int ticks = HoldingMinecartRules.NO_FUSE;
        double speedSqr;
        float fall;
        Scheduler.TaskHandle task;
    }

    private final VehicleData data;
    private final Env env;
    private final Scheduler scheduler;
    private final Map<UUID, Fuse> kegs = new ConcurrentHashMap<>();

    public HoldingCartListener(VehicleData data, Env env, Scheduler scheduler) {
        this.data = data;
        this.env = env;
        this.scheduler = scheduler;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onUse(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Minecart cart) || cart.getType() != EntityType.MINECART) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ItemStack inHand = player.getInventory().getItem(event.getHand());
        if (data.holds(cart)) {
            event.setCancelled(true); // TFC's holding cart cannot be ridden
            ItemStack main = player.getInventory().getItemInMainHand();
            if (event.getHand() == EquipmentSlot.HAND && HoldingMinecartRules.picksUpHeldBlock(player.isSneaking(),
                    player.isSneaking(), main.isEmpty(), false)) {
                unload(player, cart);
            }
        } else if (player.isSneaking() && inHand != null && !inHand.isEmpty() && env.holdable().test(inHand)) {
            event.setCancelled(true);
            load(player, event.getHand(), inHand, cart);
        }
    }

    void load(Player player, EquipmentSlot hand, ItemStack inHand, Minecart cart) {
        ItemStack one = inHand.clone();
        one.setAmount(1);
        if (player.getGameMode() != GameMode.CREATIVE) {
            ItemStack left = inHand.clone();
            left.setAmount(inHand.getAmount() - 1);
            player.getInventory().setItem(hand, left.getAmount() == 0 ? null : left);
        }
        cart.eject();
        data.held(cart, one);
        show(cart, one, false);
        watch(cart);
    }

    void unload(Player player, Minecart cart) {
        data.held(cart).ifPresent(s -> VehicleData.give(player, s));
        data.held(cart, null);
        forget(cart.getUniqueId());
        cart.setDisplayBlockData(null);
    }

    private void show(Minecart cart, ItemStack held, boolean lit) {
        boolean sealed = env.kegStrength().applyAsInt(held) != HoldingMinecartRules.NO_KEG;
        env.display().apply(new Held(held, sealed, lit)).ifPresent(cart::setDisplayBlockData);
    }

    private int strength(Entity cart) {
        return data.held(cart).map(env.kegStrength()::applyAsInt).orElse(HoldingMinecartRules.NO_KEG);
    }

    /** Starts the task of a cart that carries a sealed keg. */
    void watch(Entity entity) {
        if (!(entity instanceof Minecart cart) || strength(cart) == HoldingMinecartRules.NO_KEG) {
            return;
        }
        kegs.computeIfAbsent(cart.getUniqueId(), id -> {
            Fuse fuse = new Fuse();
            fuse.task = scheduler.entityRepeating(cart, 1, 1, () -> tick(cart), () -> kegs.remove(id));
            return fuse;
        });
    }

    private void forget(UUID id) {
        Fuse fuse = kegs.remove(id);
        if (fuse != null && fuse.task != null) {
            fuse.task.cancel();
        }
    }

    boolean primed(Entity cart) {
        Fuse fuse = kegs.get(cart.getUniqueId());
        return fuse != null && HoldingMinecartRules.isPrimed(fuse.ticks);
    }

    void tick(Minecart cart) {
        Fuse fuse = kegs.get(cart.getUniqueId());
        if (fuse == null) {
            return;
        }
        int strength = strength(cart);
        Block block = cart.getLocation().getBlock();
        if (block.getType() == Material.ACTIVATOR_RAIL && block.getBlockData() instanceof Powerable p) {
            int next = HoldingMinecartRules.activate(fuse.ticks, p.isPowered(), strength);
            if (next != fuse.ticks) {
                prime(cart, fuse, next);
            }
        }
        float fall = cart.getFallDistance();
        boolean landed = cart.isOnGround() || fall < fuse.fall;
        if (landed && HoldingMinecartRules.explodesOnFall(Math.max(fall, fuse.fall), strength)) {
            explode(cart, strength);
            return;
        }
        fuse.fall = landed ? 0 : fall;
        var velocity = cart.getVelocity();
        fuse.speedSqr = velocity.getX() * velocity.getX() + velocity.getZ() * velocity.getZ();
        HoldingMinecartRules.Tick result = HoldingMinecartRules.tick(fuse.ticks, strength, false, 0);
        fuse.ticks = result.fuse();
        if (result.smoke()) {
            cart.getWorld().spawnParticle(Particle.SMOKE, cart.getLocation().add(0, 0.5, 0), 1, 0, 0, 0, 0);
        }
        if (result.explode()) {
            explode(cart, strength);
        }
    }

    private void prime(Minecart cart, Fuse fuse, int ticks) {
        fuse.ticks = ticks;
        data.held(cart).ifPresent(s -> show(cart, s, true));
        cart.getWorld().playSound(cart.getLocation(), Sound.ENTITY_TNT_PRIMED, SoundCategory.BLOCKS, 1f, 1f);
    }

    void explode(Entity cart, int strength) {
        if (strength == HoldingMinecartRules.NO_KEG) {
            return;
        }
        Location at = cart.getLocation();
        data.held(cart, null);
        forget(cart.getUniqueId());
        cart.remove();
        env.blast().explode(at, strength);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCollision(VehicleBlockCollisionEvent event) {
        Fuse fuse = kegs.get(event.getVehicle().getUniqueId());
        if (fuse == null) {
            return;
        }
        var v = event.getVehicle().getVelocity();
        double speed = Math.max(fuse.speedSqr, v.getX() * v.getX() + v.getZ() * v.getZ());
        // the block beside the cart, not the one it rolls on
        if (event.getBlock().getY() >= event.getVehicle().getLocation().getBlockY()
                && speed >= HoldingMinecartRules.COLLISION_SPEED_SQR) {
            explode(event.getVehicle(), strength(event.getVehicle()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(VehicleDamageEvent event) {
        if (event.getAttacker() instanceof AbstractArrow arrow && kegs.containsKey(event.getVehicle().getUniqueId())) {
            int strength = strength(event.getVehicle());
            if (HoldingMinecartRules.explodesOnArrow(arrow.getFireTicks() > 0, strength)) {
                event.setCancelled(true);
                explode(event.getVehicle(), strength);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDestroy(VehicleDestroyEvent event) {
        Entity cart = event.getVehicle();
        if (!data.holds(cart)) {
            return;
        }
        event.setCancelled(true);
        Entity attacker = event.getAttacker();
        boolean drops = !Boolean.FALSE.equals(cart.getWorld().getGameRuleValue(GameRule.DO_ENTITY_DROPS));
        boolean creative = attacker instanceof Player p && p.getGameMode() == GameMode.CREATIVE;
        int strength = strength(cart);
        HoldingMinecartRules.Destroyed result = HoldingMinecartRules.destroy(
            !creative && fireOrExplosion(cart, attacker), strength, drops && !creative);
        if (result == HoldingMinecartRules.Destroyed.EXPLODES) {
            explode(cart, strength);
            return;
        }
        Location at = cart.getLocation();
        if (result == HoldingMinecartRules.Destroyed.DROPS_HELD_ITEM) {
            at.getWorld().dropItemNaturally(at, new ItemStack(Material.MINECART));
            data.held(cart).ifPresent(s -> at.getWorld().dropItemNaturally(at, s));
        }
        data.held(cart, null);
        forget(cart.getUniqueId());
        cart.remove();
    }

    /** The destroy event carries no damage source: burning, an explosive attacker, or damage without an attacker. */
    private static boolean fireOrExplosion(Entity cart, Entity attacker) {
        return cart.getFireTicks() > 0 || attacker == null || attacker instanceof TNTPrimed || attacker instanceof Creeper
            || attacker instanceof Fireball || attacker instanceof EnderCrystal;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEnter(VehicleEnterEvent event) {
        if (data.holds(event.getVehicle())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof Minecart cart && data.holds(cart)) {
            scheduler.entityDelayed(cart, 1, () -> watch(cart), () -> { });
        }
    }

    void shutdown() {
        kegs.keySet().forEach(this::forget);
    }
}
