/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/TFCBoat.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/entities/misc/TFCChestBoat.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/entities/misc/HoldingMinecart.java @ c3b4d9536
 */
package dev.tfp.paper.vehicle;

import dev.tfp.paper.integration.CustomItems;
import java.util.Map;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * PAR-DECO-32: how a TFC vehicle is stored: a vanilla boat or minecart whose PDC holds the wood, the chest it was made
 * with, or the block item a holding minecart carries.
 */
public final class VehicleData {
    static final String BOAT_PREFIX = "tfp:wood/boat/";
    static final String CART_PREFIX = "tfp:wood/chest_minecart/";

    /** The vanilla boat wood closest in colour to each TFC wood (palm is a raft, as in TFC). */
    static final Map<String, String> VANILLA_WOOD = Map.ofEntries(
        Map.entry("acacia", "ACACIA"), Map.entry("ash", "BIRCH"), Map.entry("aspen", "BIRCH"),
        Map.entry("birch", "BIRCH"), Map.entry("blackwood", "DARK_OAK"), Map.entry("chestnut", "SPRUCE"),
        Map.entry("douglas_fir", "ACACIA"), Map.entry("hickory", "DARK_OAK"), Map.entry("kapok", "CHERRY"),
        Map.entry("mangrove", "MANGROVE"), Map.entry("maple", "JUNGLE"), Map.entry("oak", "OAK"),
        Map.entry("palm", "BAMBOO"), Map.entry("pine", "SPRUCE"), Map.entry("rosewood", "MANGROVE"),
        Map.entry("sequoia", "MANGROVE"), Map.entry("spruce", "SPRUCE"), Map.entry("sycamore", "OAK"),
        Map.entry("white_cedar", "PALE_OAK"), Map.entry("willow", "OAK"));

    private final NamespacedKey wood;
    private final NamespacedKey chest;
    private final NamespacedKey held;
    private final CustomItems items;

    public VehicleData(Plugin plugin, CustomItems items) {
        this.wood = new NamespacedKey(plugin, "vehicle_wood");
        this.chest = new NamespacedKey(plugin, "vehicle_chest");
        this.held = new NamespacedKey(plugin, "vehicle_held");
        this.items = items;
    }

    /** The wood of a boat item id, empty for any other item. */
    Optional<String> boatItem(ItemStack stack) {
        return woodOf(stack, BOAT_PREFIX);
    }

    Optional<String> cartItem(ItemStack stack) {
        return woodOf(stack, CART_PREFIX);
    }

    private Optional<String> woodOf(ItemStack stack, String prefix) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        return items.idOf(stack).filter(id -> id.startsWith(prefix))
            .map(id -> id.substring(prefix.length())).filter(VANILLA_WOOD::containsKey);
    }

    static EntityType boatType(String wood, boolean chest) {
        String vanilla = VANILLA_WOOD.getOrDefault(wood, "OAK");
        String suffix = vanilla.equals("BAMBOO") ? (chest ? "_CHEST_RAFT" : "_RAFT") : (chest ? "_CHEST_BOAT" : "_BOAT");
        return EntityType.valueOf(vanilla + suffix);
    }

    Optional<String> wood(Entity entity) {
        return Optional.ofNullable(entity.getPersistentDataContainer().get(wood, PersistentDataType.STRING));
    }

    void wood(Entity entity, String value) {
        entity.getPersistentDataContainer().set(wood, PersistentDataType.STRING, value);
    }

    Optional<ItemStack> chest(Entity entity) {
        return stack(entity, chest);
    }

    void chest(Entity entity, ItemStack value) {
        entity.getPersistentDataContainer().set(chest, PersistentDataType.BYTE_ARRAY, value.serializeAsBytes());
    }

    Optional<ItemStack> held(Entity entity) {
        return stack(entity, held);
    }

    boolean holds(Entity entity) {
        return entity.getPersistentDataContainer().has(held);
    }

    void held(Entity entity, ItemStack value) {
        if (value == null) {
            entity.getPersistentDataContainer().remove(held);
        } else {
            entity.getPersistentDataContainer().set(held, PersistentDataType.BYTE_ARRAY, value.serializeAsBytes());
        }
    }

    private static Optional<ItemStack> stack(Entity entity, NamespacedKey key) {
        byte[] bytes = entity.getPersistentDataContainer().get(key, PersistentDataType.BYTE_ARRAY);
        return bytes == null ? Optional.empty() : Optional.of(ItemStack.deserializeBytes(bytes));
    }

    Optional<ItemStack> create(String id) {
        return items.create(id, 1);
    }

    /** TFC {@code ItemHandlerHelper.giveItemToPlayer}: into the inventory, else dropped at the player. */
    static void give(Player player, ItemStack stack) {
        for (ItemStack rest : player.getInventory().addItem(stack).values()) {
            player.getWorld().dropItem(player.getLocation(), rest);
        }
    }
}
