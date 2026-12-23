/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.firebrick;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.chest.ChestSide;
import dev.tfp.core.device.ItemBlob;
import dev.tfp.core.item.ContainerRules.PlacedSlot;
import dev.tfp.core.neighbour.Neighbourhood;
import dev.tfp.core.persist.DataMap;
import dev.tfp.core.placed.PlacedState;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceKinds;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.DeviceStore;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.grill.TickScheduler;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.placed.PlacedItemEffects;
import dev.tfp.paper.placed.PlacedItems;
import dev.tfp.paper.testing.MockServerTest;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * PAR-DECO-16 on MockBukkit with the in-memory CraftEngine fake: put and take on the fire brick shelf's four quadrants (the
 * shelf stays when empty), unsupported quadrants, the ejection when the block below goes, the facing and the support rule.
 */
class FireBrickShelfMockBukkitTest extends MockServerTest {
    static final class MemoryStore implements DeviceStore {
        final Map<FakeCustomBlocks.At, DataMap> data = new ConcurrentHashMap<>();

        @Override
        public Optional<DataMap> read(Block block) {
            DataMap m = data.get(FakeCustomBlocks.at(block));
            return m == null ? Optional.empty() : Optional.of(m.copy());
        }

        @Override
        public boolean write(Block block, DataMap map) {
            if (!data.containsKey(FakeCustomBlocks.at(block))) {
                return false;
            }
            data.put(FakeCustomBlocks.at(block), map.copy());
            return true;
        }
    }

    static final class TableCodec implements StackCodec {
        final List<ItemStack> table = new ArrayList<>();

        @Override
        public ItemBlob encode(ItemStack stack) {
            if (StackCodec.isEmpty(stack)) {
                return ItemBlob.EMPTY;
            }
            table.add(stack.clone());
            return ItemBlob.of(ByteBuffer.allocate(4).putInt(table.size() - 1).array());
        }

        @Override
        public ItemStack decode(ItemBlob blob) {
            return blob.isEmpty() ? ItemStack.empty() : table.get(ByteBuffer.wrap(blob.bytes()).getInt()).clone();
        }
    }

    static final class Effects implements PlacedItemEffects {
        List<ItemStack> shown = List.of();

        @Override
        public void show(Block block, PlacedState state, List<ItemStack> slots) {
            shown = List.copyOf(slots);
        }

        @Override
        public void hide(Block block) {
            shown = List.of();
        }

        @Override
        public void placed(Block block) {
        }
    }

    private final FakeCustomBlocks blocks = new FakeCustomBlocks().known(FireBrickShelf.ID);
    private final MemoryStore store = new MemoryStore();
    private final TableCodec stacks = new TableCodec();
    private final Effects effects = new Effects();
    private boolean[] support = {true, true, true, true};
    private DeviceService devices;
    private DeviceKind<PlacedState> kind;
    private ShelfInteractions interactions;
    private Block shelf;
    private PlayerMock player;
    private World world;

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("shelf");
        world.getChunkAt(0, 0).load();
        devices = new DeviceService(new DeviceKinds(), blocks, () -> store, new AtomicLong(100)::get, stacks,
            new FakeCustomItems(), Logger.getLogger("test"));
        PlacedItems.Support below = b -> support.clone();
        kind = devices.register(FireBrickShelf.kind(effects, below));
        PlacedItems insert = new PlacedItems(blocks, devices, kind,
            s -> s.getType() == Material.SADDLE ? PlacedSlot.SINGLE : PlacedSlot.GROUP, below, effects);
        interactions = new ShelfInteractions(blocks, devices, kind, insert, null, below, effects,
            new TickScheduler());
        shelf = world.getBlockAt(2, 65, 2);
        blocks.place(shelf, BlockStateRef.of(FireBrickShelf.ID).with("facing", "north"), true);
        store.data.put(FakeCustomBlocks.at(shelf), devices.created(FireBrickShelf.ID).orElseThrow());
        player = server.addPlayer();
        player.teleport(new Location(world, 2.5, 65, 4.5));
        player.setGameMode(GameMode.SURVIVAL);
    }

    private ItemStack slot(int slot) {
        var record = devices.inspect(shelf).orElseThrow().record().orElseThrow();
        return record.slot(slot).isEmpty() ? null : stacks.decode(record.slot(slot));
    }

    private boolean click(double dx, double dz) {
        return interactions.click(player, org.bukkit.inventory.EquipmentSlot.HAND, shelf, 2 + dx, 2 + dz);
    }

    @Test
    void oneItemPerQuadrantGoesInAndAnEmptyHandTakesItBackAndTheShelfStays() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_INGOT, 3));
        assertThat(click(0.25, 0.25)).isTrue();
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(2);
        assertThat(click(0.75, 0.75)).isTrue();
        assertThat(click(0.25, 0.25)).as("occupied").isFalse();
        assertThat(effects.shown.stream().filter(s -> !StackCodec.isEmpty(s))).hasSize(2);

        player.getInventory().setItemInMainHand(ItemStack.empty());
        assertThat(click(0.75, 0.75)).isTrue();
        assertThat(click(0.25, 0.25)).isTrue();
        assertThat(click(0.25, 0.25)).as("nothing left").isFalse();
        assertThat(player.getInventory().all(Material.IRON_INGOT).values().stream().mapToInt(ItemStack::getAmount).sum())
            .isEqualTo(2); // the two taken back (the third was in the hand the test emptied)
        assertThat(blocks.stateAt(shelf)).isPresent();
    }

    @Test
    void anUnsupportedQuadrantTakesNothing() {
        support = new boolean[] {false, false, false, false};
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_INGOT));
        assertThat(click(0.25, 0.25)).isFalse();
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(1);
    }

    @Test
    void aLargeItemNeedsTheWholeShelf() {
        support = new boolean[] {true, true, true, false};
        player.getInventory().setItemInMainHand(new ItemStack(Material.SADDLE));
        assertThat(click(0.25, 0.25) && slot(0) != null).isFalse();
        support = new boolean[] {true, true, true, true};
        assertThat(click(0.25, 0.25)).isTrue();
        assertThat(slot(0).getType()).isEqualTo(Material.SADDLE);
    }

    @Test
    void theItemsDropWhenTheBlockBelowNoLongerCarriesThem() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_INGOT, 2));
        click(0.25, 0.25);
        click(0.75, 0.75);
        support = new boolean[] {false, false, false, false};
        devices.neighbourChanged(shelf);
        for (int i = 0; i < 4; i++) {
            assertThat(slot(i)).isNull();
        }
        assertThat(world.getEntitiesByClass(Item.class)).hasSize(2);
    }

    @Test
    void theShelfHangsOnTheBlockBehindOrIsNotPlaced() {
        ShelfPlacement placement = new ShelfPlacement(blocks, new TickScheduler(),
            (b, s) -> blocks.place(b, s, false), (n, face) -> n.getType().isSolid());
        assertThat(placement.facing(shelf, 0f, 0f)).isEmpty();
        shelf.getRelative(BlockFace.NORTH).setType(Material.STONE);
        assertThat(placement.facing(shelf, 0f, 0f)).contains(ChestSide.NORTH); // looking south, the wall behind
    }

    @Test
    void theSupportRuleRemovesAShelfOnNothing() {
        ShelfSupport rule = new ShelfSupport(ShelfSupport::solidId);
        BlockStateRef self = BlockStateRef.of(FireBrickShelf.ID).with("facing", "north");
        assertThat(rule.appliesTo(self)).isTrue();
        assertThat(rule.decide(around(self, "minecraft:stone"))).isNull();
        assertThat(rule.decide(around(self, "minecraft:air"))).isEqualTo(BlockStateRef.of("minecraft:air"));
        assertThat(ShelfSupport.solidId(FireBrickShelf.ID)).isFalse();
    }

    private static Neighbourhood<BlockStateRef> around(BlockStateRef centre, String other) {
        BlockStateRef behind = BlockStateRef.of(other);
        return Neighbourhood.of((dx, dy, dz) -> dx == 0 && dy == 0 && dz == 0 ? centre : behind);
    }
}
