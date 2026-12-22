/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/TFCBoatItem.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/items/TFCMinecartItem.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/entities/misc/TFCBoat.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/entities/misc/TFCChestBoat.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/entities/misc/TFCMinecartChest.java @ c3b4d9536
 */
package dev.tfp.paper.vehicle;

import dev.tfp.core.vehicle.BoatRules;
import java.util.Optional;
import java.util.function.Predicate;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.Rail;
import org.bukkit.entity.Boat;
import org.bukkit.entity.ChestBoat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vehicle;
import org.bukkit.entity.minecart.StorageMinecart;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * PAR-DECO-32: placing TFC boats and chest minecarts, turning a boat into its chest boat and their drops. All of it
 * runs on direct player actions, on the owning region thread.
 */
public final class BoatListener implements Listener {
    /** The boat's size (vanilla {@code EntityType.OAK_BOAT}: 1.375 x 0.5625). */
    private static final double BOAT_HALF_WIDTH = 1.375 / 2;
    private static final double BOAT_HEIGHT = 0.5625;

    private final VehicleData data;
    private final Predicate<ItemStack> chestItem;

    public BoatListener(VehicleData data, Predicate<ItemStack> chestItem) {
        this.data = data;
        this.chestItem = chestItem;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onUse(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (event.getHand() == null || player.getGameMode() == GameMode.SPECTATOR
                || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        ItemStack stack = event.getItem();
        Block clicked = event.getClickedBlock();
        if (clicked != null && !player.isSneaking() && clicked.getType().isInteractable()) {
            return; // the block's own use comes first
        }
        Optional<String> cart = data.cartItem(stack);
        if (cart.isPresent()) {
            event.setCancelled(true);
            if (clicked != null && player.getGameMode() != GameMode.ADVENTURE) {
                placeCart(player, event.getHand(), stack, clicked, cart.get());
            }
            return;
        }
        Optional<String> boat = data.boatItem(stack);
        if (boat.isPresent()) {
            event.setCancelled(true);
            placeBoat(player, event.getHand(), stack, boat.get());
        }
    }

    /** TFC {@code TFCBoatItem.use}. */
    void placeBoat(Player player, EquipmentSlot hand, ItemStack stack, String wood) {
        Location eye = player.getEyeLocation();
        var reach = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        double range = reach == null ? 5.0 : reach.getValue();
        RayTraceResult ray = player.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.ALWAYS);
        BoatRules.Hit hit = ray == null ? BoatRules.Hit.MISS : BoatRules.Hit.BLOCK;
        Location at = null;
        boolean free = false;
        if (ray != null) {
            Vector p = ray.getHitPosition();
            at = new Location(player.getWorld(), p.getX(), p.getY(), p.getZ(), eye.getYaw(), 0);
            free = noCollision(at);
        }
        if (BoatRules.use(hit, eyeInsideEntity(player), free) != BoatRules.Use.PLACE) {
            return;
        }
        Entity boat = at.getWorld().spawnEntity(at, VehicleData.boatType(wood, false));
        data.wood(boat, wood);
        consume(player, hand, stack);
    }

    private static boolean eyeInsideEntity(Player player) {
        Vector eye = player.getEyeLocation().toVector();
        for (Entity e : player.getNearbyEntities(5, 5, 5)) {
            if (!(e instanceof Player p && p.getGameMode() == GameMode.SPECTATOR) && e.getBoundingBox().contains(eye)) {
                return true;
            }
        }
        return false;
    }

    /** {@code level.noCollision(boat, box.inflate(-0.1))}: no block shape and no other boat in the way. */
    static boolean noCollision(Location at) {
        BoundingBox box = new BoundingBox(at.getX() - BOAT_HALF_WIDTH + 0.1, at.getY() + 0.1,
            at.getZ() - BOAT_HALF_WIDTH + 0.1, at.getX() + BOAT_HALF_WIDTH - 0.1, at.getY() + BOAT_HEIGHT - 0.1,
            at.getZ() + BOAT_HALF_WIDTH - 0.1);
        World world = at.getWorld();
        for (int x = (int) Math.floor(box.getMinX()); x <= (int) Math.floor(box.getMaxX()); x++) {
            for (int y = (int) Math.floor(box.getMinY()) - 1; y <= (int) Math.floor(box.getMaxY()); y++) {
                for (int z = (int) Math.floor(box.getMinZ()); z <= (int) Math.floor(box.getMaxZ()); z++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.getType() == Material.AIR || block.isLiquid()) {
                        continue;
                    }
                    for (BoundingBox shape : block.getCollisionShape().getBoundingBoxes()) {
                        if (shape.clone().shift(x, y, z).overlaps(box)) {
                            return false;
                        }
                    }
                }
            }
        }
        return world.getNearbyEntities(box).stream().noneMatch(e -> e instanceof Boat);
    }

    /** TFC {@code TFCMinecartItem.useOn}: on a rail only. */
    void placeCart(Player player, EquipmentSlot hand, ItemStack stack, Block rail, String wood) {
        if (!Tag.RAILS.isTagged(rail.getType())) {
            return;
        }
        double offset = rail.getBlockData() instanceof Rail r && r.getShape().name().startsWith("ASCENDING") ? 0.5 : 0;
        Location at = rail.getLocation().add(0.5, 0.0625 + offset, 0.5);
        Entity cart = at.getWorld().spawnEntity(at, EntityType.CHEST_MINECART);
        data.wood(cart, wood);
        var meta = stack.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            cart.customName(meta.displayName());
        }
        consume(player, hand, stack);
    }

    private static void consume(Player player, EquipmentSlot hand, ItemStack stack) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            ItemStack left = stack.clone();
            left.setAmount(stack.getAmount() - 1);
            player.getInventory().setItem(hand, left.getAmount() == 0 ? null : left);
        }
    }

    /** TFC {@code TFCBoat.interact}: a chest in hand turns the boat into its chest boat. */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBoatUse(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        Entity target = event.getRightClicked();
        if (!(target instanceof Boat) || target instanceof ChestBoat || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Optional<String> wood = data.wood(target);
        ItemStack held = player.getInventory().getItem(event.getHand());
        if (wood.isEmpty() || !BoatRules.convertsToChestBoat(held != null && !held.isEmpty() && chestItem.test(held))) {
            return;
        }
        event.setCancelled(true);
        ItemStack one = held.clone();
        one.setAmount(1);
        Location at = target.getLocation();
        Vector velocity = target.getVelocity();
        Entity chestBoat = at.getWorld().spawnEntity(at, VehicleData.boatType(wood.get(), true));
        data.wood(chestBoat, wood.get());
        data.chest(chestBoat, one);
        chestBoat.setVelocity(velocity);
        chestBoat.customName(target.customName());
        target.remove();
        consume(player, event.getHand(), held);
    }

    /** Vanilla would drop its own boat or minecart: drop TFC's instead. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDestroy(VehicleDestroyEvent event) {
        Vehicle vehicle = event.getVehicle();
        Optional<String> wood = data.wood(vehicle);
        if (wood.isEmpty() || !(vehicle instanceof Boat || vehicle instanceof StorageMinecart)) {
            return;
        }
        event.setCancelled(true);
        boolean drops = !Boolean.FALSE.equals(vehicle.getWorld().getGameRuleValue(GameRule.DO_ENTITY_DROPS));
        boolean creative = event.getAttacker() instanceof Player p && p.getGameMode() == GameMode.CREATIVE;
        Location at = vehicle.getLocation();
        if (vehicle instanceof InventoryHolder holder) {
            Inventory contents = holder.getInventory();
            if (drops) {
                for (ItemStack s : contents.getContents()) {
                    if (s != null && !s.isEmpty()) {
                        at.getWorld().dropItemNaturally(at, s);
                    }
                }
            }
            contents.clear(); // removing a container vehicle would drop them a second time
        }
        if (drops && !creative) {
            String id = (vehicle instanceof Boat ? VehicleData.BOAT_PREFIX : VehicleData.CART_PREFIX) + wood.get();
            data.create(id).ifPresent(s -> at.getWorld().dropItemNaturally(at, s));
            data.chest(vehicle).ifPresent(s -> at.getWorld().dropItemNaturally(at, s));
        }
        vehicle.remove();
    }
}
