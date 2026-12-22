/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.testing.MockServerTest;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Boat;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** PAR-DECO-32: the vanilla carriers, spawning a boat from its item and the 18 slots. */
class VehicleTest extends MockServerTest {
    private final FakeCustomItems items = new FakeCustomItems()
        .define("tfp:wood/boat/maple", n -> new ItemStack(Material.PAPER, n))
        .define("tfp:wood/chest_minecart/maple", n -> new ItemStack(Material.MAP, n));

    @Test
    void everyWoodHasACarrierAndPalmIsARaft() {
        assertThat(VehicleData.VANILLA_WOOD).hasSize(20);
        for (String wood : VehicleData.VANILLA_WOOD.keySet()) {
            assertThat(VehicleData.boatType(wood, false)).isNotNull();
            assertThat(VehicleData.boatType(wood, true)).isNotNull();
        }
        assertThat(VehicleData.boatType("palm", false)).isEqualTo(EntityType.BAMBOO_RAFT);
        assertThat(VehicleData.boatType("palm", true)).isEqualTo(EntityType.BAMBOO_CHEST_RAFT);
        assertThat(VehicleData.boatType("maple", true)).isEqualTo(EntityType.JUNGLE_CHEST_BOAT);
    }

    @Test
    void itemIdsAreRecognised() {
        VehicleData data = new VehicleData(plugin(), items);
        ItemStack boat = items.create("tfp:wood/boat/maple", 1).orElseThrow();
        assertThat(data.boatItem(boat)).contains("maple");
        assertThat(data.cartItem(boat)).isEmpty();
        assertThat(data.boatItem(new ItemStack(Material.PAPER))).isEmpty();
    }

    @Test
    void placingACartSpawnsAChestMinecartOfItsWoodAndConsumesInSurvivalOnly() {
        VehicleData data = new VehicleData(plugin(), items);
        BoatListener listener = new BoatListener(data, s -> false);
        WorldMock world = server.addSimpleWorld("w");
        PlayerMock player = server.addPlayer();
        world.getBlockAt(0, 70, 0).setType(Material.RAIL);
        for (GameMode mode : new GameMode[] {GameMode.SURVIVAL, GameMode.CREATIVE}) {
            player.setGameMode(mode);
            ItemStack stack = items.create("tfp:wood/chest_minecart/maple", 1).orElseThrow();
            player.getInventory().setItemInMainHand(stack);
            listener.placeCart(player, EquipmentSlot.HAND, stack, world.getBlockAt(0, 70, 0), "maple");
            assertThat(player.getInventory().getItemInMainHand().isEmpty()).isEqualTo(mode == GameMode.SURVIVAL);
        }
        assertThat(world.getEntities().stream().filter(e -> e.getType() == EntityType.CHEST_MINECART))
            .hasSize(2).allMatch(e -> data.wood(e).orElseThrow().equals("maple"));
    }

    @Test
    void aCartNeedsARail() {
        VehicleData data = new VehicleData(plugin(), items);
        WorldMock world = server.addSimpleWorld("w");
        PlayerMock player = server.addPlayer();
        world.getBlockAt(0, 70, 0).setType(Material.STONE);
        ItemStack stack = items.create("tfp:wood/chest_minecart/maple", 1).orElseThrow();
        new BoatListener(data, s -> false)
            .placeCart(player, EquipmentSlot.HAND, stack, world.getBlockAt(0, 70, 0), "maple");
        assertThat(world.getEntities()).noneMatch(e -> e.getType() == EntityType.CHEST_MINECART);
    }

    @Test
    void aBoatIsSpawnedWithItsWood() {
        VehicleData data = new VehicleData(plugin(), items);
        WorldMock world = server.addSimpleWorld("w");
        var boat = world.spawnEntity(world.getSpawnLocation(), VehicleData.boatType("maple", false));
        data.wood(boat, "maple");
        assertThat(boat).isInstanceOf(Boat.class);
        assertThat(data.wood(boat)).contains("maple");
    }

    @Test
    void shiftClickFillsOnlyTheFirstEighteenSlots() {
        Inventory inv = server.createInventory(null, 27);
        for (int i = 0; i < 17; i++) {
            inv.setItem(i, new ItemStack(Material.STONE, 64));
        }
        inv.setItem(17, new ItemStack(Material.DIRT, 60));
        ItemStack rest = VehicleChestListener.moveIn(inv, new ItemStack(Material.DIRT, 10));
        assertThat(inv.getItem(17).getAmount()).isEqualTo(64);
        assertThat(rest.getAmount()).isEqualTo(6);
        assertThat(inv.getItem(18)).isNull();
    }
}
