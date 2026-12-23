/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.misc;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.device.ItemBlob;
import dev.tfp.paper.device.DeviceInventory;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.testing.MockServerTest;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-DECO-29 on MockBukkit with fakes of the CraftEngine adapter. */
class MiscDevicesMockBukkitTest extends MockServerTest {
    static final class TableCodec implements StackCodec {
        final List<ItemStack> table = new ArrayList<>();

        @Override
        public ItemBlob encode(ItemStack stack) {
            table.add(stack.clone());
            return ItemBlob.of(ByteBuffer.allocate(4).putInt(table.size() - 1).array());
        }

        @Override
        public ItemStack decode(ItemBlob blob) {
            if (blob.bytes().length < 4) {
                return ItemStack.empty();
            }
            return table.get(ByteBuffer.wrap(blob.bytes()).getInt()).clone();
        }
    }

    final FakeCustomBlocks blocks = new FakeCustomBlocks().known("tfp:cake", "tfp:buoy/red", "tfp:lobster_trap");
    World world;
    PlayerMock player;
    FakeCustomItems items;

    @BeforeEach
    void build() {
        world = server.addSimpleWorld("misc");
        player = server.addPlayer();
        items = new FakeCustomItems().define("tfp:rope", n -> new ItemStack(Material.STRING, n))
            .define("tfp:lobster_trap", n -> new ItemStack(Material.IRON_INGOT, n));
    }

    @Test
    void aCakeIsEatenSliceBySliceByHungryPlayers() {
        CakeListener cake = new CakeListener(blocks, items, p -> p.setFoodLevel(p.getFoodLevel() + 2));
        Block block = world.getBlockAt(0, 70, 0);
        blocks.place(block, new BlockStateRef("tfp:cake", new TreeMap<>(Map.of("bites", "5"))), false);
        player.setGameMode(GameMode.SURVIVAL);
        player.setFoodLevel(20);
        click(cake::onUse, block);
        assertThat(blocks.stateAt(block).orElseThrow().properties()).containsEntry("bites", "5");

        player.setFoodLevel(10);
        click(cake::onUse, block);
        assertThat(blocks.stateAt(block).orElseThrow().properties()).containsEntry("bites", "6");
        click(cake::onUse, block);
        assertThat(blocks.stateAt(block)).isEmpty();
        assertThat(player.getFoodLevel()).isEqualTo(14);
    }

    @Test
    void aBuoyHoldsItsTrapLine() {
        Block buoy = world.getBlockAt(0, 70, 0);
        for (int y = 65; y < 70; y++) {
            world.getBlockAt(0, y, 0).setType(Material.WATER);
        }
        blocks.place(buoy, BlockStateRef.of("tfp:buoy/red"), false);
        BuoyListener listener = new BuoyListener(blocks, items, new BuoyStore(new LightBlockMockBukkitTest.MemoryChunks()),
            (from, to) -> {
                blocks.place(to, blocks.stateAt(from).orElseThrow(), false);
                blocks.remove(from);
                return true;
            }, (b, task) -> task.run());
        player.setGameMode(GameMode.SURVIVAL);

        use(listener, buoy, items.create("tfp:lobster_trap", 1).orElseThrow());
        assertThat(blocks.stateAt(world.getBlockAt(0, 69, 0))).isPresent();

        use(listener, buoy, items.create("tfp:rope", 3).orElseThrow());
        assertThat(blocks.stateAt(world.getBlockAt(0, 66, 0))).isPresent();

        player.getInventory().setItemInMainHand(null);
        click(listener::onUse, buoy);
        assertThat(blocks.stateAt(world.getBlockAt(0, 69, 0))).isPresent();
        assertThat(player.getInventory().contains(Material.STRING, 3)).isTrue();
    }

    @Test
    void aCrateHoldsOneKindOfItem() {
        CrateDevice crate = new CrateDevice(stack -> true, b -> 0);
        var kind = crate.kind();
        var codec = new TableCodec();
        var inventory = new DeviceInventory<>(kind, DeviceRecord.fresh(0L, kind.slots()), codec);
        assertThat(crate.accepts(inventory, new ItemStack(Material.STONE))).isTrue();
        inventory = inventory.insert(new ItemStack(Material.STONE, 3)).inventory();
        assertThat(crate.accepts(inventory, new ItemStack(Material.STONE))).isTrue();
        assertThat(crate.accepts(inventory, new ItemStack(Material.DIRT))).isFalse();
    }

    private void use(BuoyListener listener, Block block, ItemStack held) {
        player.getInventory().setItemInMainHand(held);
        listener.onUse(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, held, block, BlockFace.UP, EquipmentSlot.HAND));
    }

    private void click(java.util.function.Consumer<PlayerInteractEvent> handler, Block block) {
        ItemStack held = player.getInventory().getItemInMainHand();
        handler.accept(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, held.getType().isAir() ? null : held, block,
            BlockFace.UP, EquipmentSlot.HAND));
    }
}
