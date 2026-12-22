/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.firebox.kiln;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.crucible.CrucibleData;
import dev.tfp.core.crucible.CrucibleRecipe;
import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.device.ItemBlob;
import dev.tfp.core.device.automation.Face;
import dev.tfp.core.firebox.FireboxData;
import dev.tfp.core.firebox.FireboxKiln;
import dev.tfp.core.firebox.FireboxSim;
import dev.tfp.core.firebox.kiln.KilnItemHeat;
import dev.tfp.core.fuel.Fuel;
import dev.tfp.core.heat.HeatConfig;
import dev.tfp.core.heat.HeatState;
import dev.tfp.core.persist.DataMap;
import dev.tfp.core.placed.PlacedState;
import dev.tfp.paper.crucible.CrucibleDevice;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceKinds;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.DeviceStore;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.device.automation.DeviceAutomation;
import dev.tfp.paper.firebox.FireboxDevice;
import dev.tfp.paper.firebox.FireboxEffects;
import dev.tfp.paper.firebox.HeatConsumers;
import dev.tfp.paper.heat.HeatPdc;
import dev.tfp.paper.heat.ItemHeatHooks;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.placed.PlacedItemDevice;
import dev.tfp.paper.placed.PlacedItemEffects;
import dev.tfp.paper.testing.MockServerTest;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * PAR-HEAT-32 on MockBukkit: the placed items in a closed 3 x 3 x 3 chamber over a lit firebox. A clay ball is an unfired
 * item that becomes a brick at 1399 C, an iron ingot melts away at 1000 C, a stick has no heat. Coal burns 2000 ticks at
 * 1415 C.
 */
class FireboxKilnMockBukkitTest extends MockServerTest {
    static final long START = 10_000;
    /** The first tick the 27 block kiln heats: the timer runs from tick 814 (within 601 C of the coal's 1415 C). */
    static final long HOT = 814 + FireboxSim.timeToHeat(27, 1415f);

    private final FakeCustomBlocks blocks = new FakeCustomBlocks().known(FireboxDevice.ID, PlacedItemDevice.ID,
        CrucibleDevice.ID);
    private final Map<FakeCustomBlocks.At, DataMap> data = new HashMap<>();
    private final List<ItemStack> table = new ArrayList<>();
    private final Map<Block, List<ItemStack>> shown = new HashMap<>();
    private final AtomicLong clock = new AtomicLong(START);
    private final HeatConsumers consumers = new HeatConsumers();
    private boolean walls = true;
    private DeviceService devices;
    private FireboxDevice device;
    private DeviceKind<PlacedState> placed;
    private World world;
    private Block box;

    private final DeviceStore store = new DeviceStore() {
        @Override
        public Optional<DataMap> read(Block block) {
            return Optional.ofNullable(data.get(FakeCustomBlocks.at(block))).map(DataMap::copy);
        }

        @Override
        public boolean write(Block block, DataMap map) {
            return data.replace(FakeCustomBlocks.at(block), map.copy()) != null;
        }
    };

    private final StackCodec stacks = new StackCodec() {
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
    };

    private static final KilnItemHeat.Items<ItemStack> ITEMS = new KilnItemHeat.Items<>() {
        @Override
        public boolean isEmpty(ItemStack stack) {
            return StackCodec.isEmpty(stack);
        }

        @Override
        public float capacity(ItemStack stack) {
            return stack.getType() == Material.STICK ? 0f : 1.2f;
        }

        @Override
        public HeatState heat(ItemStack stack, long tick) {
            return HeatPdc.read(stack).orElseGet(() -> HeatState.cold(tick));
        }

        @Override
        public ItemStack withHeat(ItemStack stack, HeatState heat) {
            ItemStack copy = stack.clone();
            HeatPdc.write(copy, heat);
            return copy;
        }

        @Override
        public float recipeTemperature(ItemStack stack) {
            return switch (stack.getType()) {
                case CLAY_BALL -> 1399f;
                case IRON_INGOT -> 1000f;
                default -> Float.NaN;
            };
        }

        @Override
        public ItemStack convert(ItemStack stack) {
            if (stack.getType() != Material.CLAY_BALL) {
                return ItemStack.empty();
            }
            ItemStack out = new ItemStack(Material.BRICK, 2); // a slot holds one
            HeatPdc.write(out, HeatPdc.read(stack).orElseThrow());
            return out;
        }
    };

    private final PlacedItemEffects displays = new PlacedItemEffects() {
        @Override
        public void show(Block block, PlacedState state, List<ItemStack> slots) {
            shown.put(block, List.copyOf(slots));
        }

        @Override
        public void hide(Block block) {
            shown.remove(block);
        }

        @Override
        public void placed(Block block) {
        }
    };

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("kiln");
        devices = new DeviceService(new DeviceKinds(), blocks, () -> store, clock::get, stacks, new FakeCustomItems(),
            Logger.getLogger("test"));
        device = new FireboxDevice(new FireboxDevice.Services(
            s -> s.getType() == Material.COAL ? Optional.of(new Fuel("minecraft:coal", 2000, 1415f, 1f)) : Optional.empty(),
            s -> FireboxEffects.Douse.NONE, b -> new Chamber(), consumers,
            b -> blocks.stateAt(b).map(BlockStateRef::id), new Effects(), (p, b) -> { }), stacks);
        device.kilnHeater(new PlacedKilnHeater(blocks, devices, ITEMS, HeatConfig.DEFAULT, displays));
        devices.register(device.kind());
        placed = devices.register(PlacedItemDevice.kind(displays));
        box = world.getBlockAt(0, 64, 0);
        put(box, FireboxDevice.state(false));
    }

    /** One closed 3 x 3 x 3 chamber over the firebox at (0, 64, 0), open to the air without its walls. */
    private final class Chamber implements FireboxKiln.World {
        @Override
        public boolean exterior(FireboxKiln.Pos p, FireboxKiln.Dir moved) {
            return walls && !interior(p);
        }

        @Override
        public boolean interior(FireboxKiln.Pos p) {
            return !walls || p.x() >= 0 && p.x() < 3 && p.y() >= 65 && p.y() < 68 && p.z() >= 0 && p.z() < 3;
        }
    }

    private final class Effects implements FireboxEffects {
        @Override
        public void show(Block block, boolean lit) {
            blocks.place(block, FireboxDevice.state(lit), false);
        }

        @Override
        public void give(Player player, ItemStack stack) {
        }

        @Override
        public void useDouse(Player player, EquipmentSlot hand, Douse douse) {
        }

        @Override
        public void callbackIn(Block block, long ticks) {
        }
    }

    private void put(Block block, BlockStateRef state) {
        blocks.place(block, state, true);
        data.put(FakeCustomBlocks.at(block), devices.created(state.id()).orElseThrow());
    }

    private Block place(int x, int y, int z, Material... items) {
        Block b = world.getBlockAt(x, y, z);
        put(b, BlockStateRef.of(PlacedItemDevice.ID));
        devices.edit(b, placed, (r, now) -> {
            DeviceRecord<PlacedState> next = r;
            for (int i = 0; i < items.length; i++) {
                next = next.withSlot(i, stacks.encode(items[i] == Material.AIR ? null : new ItemStack(items[i])));
            }
            return next;
        });
        return b;
    }

    private List<ItemStack> items(Block block) {
        return placed.codec().decode(data.get(FakeCustomBlocks.at(block))).slots().stream().map(stacks::decode).toList();
    }

    private void light(int coal) {
        devices.edit(box, device.kind(), (r, now) -> {
            DeviceRecord<FireboxData> next = r;
            for (int i = 0; i < coal; i++) {
                next = next.withSlot(i, stacks.encode(new ItemStack(Material.COAL)));
            }
            return next;
        });
        assertThat(device.lightAt(devices, box)).isTrue();
    }

    private void at(long ticks) {
        clock.set(START + ticks);
        devices.neighbourChanged(box); // the firebox's callback
    }

    private static float heat(ItemStack stack) {
        return HeatPdc.read(stack).map(HeatState::temperature).orElse(0f);
    }

    @Test
    void placedItemsReachTheFireboxTemperatureAndFireAfterTheTimer() {
        Block near = place(0, 65, 0, Material.CLAY_BALL, Material.STICK);
        Block far = place(2, 67, 2, Material.CLAY_BALL);
        light(5);
        at(200);
        at(HOT - 2);
        assertThat(items(near).getFirst().getType()).as("the timer still runs").isEqualTo(Material.CLAY_BALL);
        assertThat(heat(items(near).getFirst())).isZero();
        at(HOT + 200);
        float warming = heat(items(near).getFirst());
        assertThat(warming).isBetween(300f, 400f);
        at(HOT + 1_500);
        for (Block b : List.of(near, far)) {
            ItemStack fired = items(b).getFirst();
            assertThat(fired.getType()).isEqualTo(Material.BRICK);
            assertThat(fired.getAmount()).isEqualTo(1);
            assertThat(heat(fired)).isEqualTo(1415f);
            assertThat(shown.get(b).getFirst().getType()).isEqualTo(Material.BRICK);
        }
        assertThat(items(near).get(1)).isEqualTo(new ItemStack(Material.STICK));
    }

    /** performSkippedHeating: the chunk was unloaded, the fire went out meanwhile, the plain catch-up of the chunk load ran first. */
    @Test
    void aLongGapFiresTheItemsAndLeavesThemCooling() {
        Block b = place(1, 65, 1, Material.CLAY_BALL);
        light(5);
        at(200);
        clock.set(START + 60_000);
        assertThat(devices.catchUp(box)).isPresent();
        assertThat(items(b).getFirst().getType()).isEqualTo(Material.CLAY_BALL);
        at(60_001);
        ItemStack fired = items(b).getFirst();
        assertThat(fired.getType()).isEqualTo(Material.BRICK);
        HeatState heat = HeatPdc.read(fired).orElseThrow();
        assertThat(heat.temperature()).isEqualTo(1415f);
        assertThat(heat.lastTick()).as("hot until the fuel ran out").isEqualTo(START + 9_999);
        assertThat(heat.temperatureAt(START + 60_001, 1.2f, HeatConfig.DEFAULT)).isZero();
        FireboxData state = device.kind().codec().decode(data.get(FakeCustomBlocks.at(box))).state();
        assertThat(state.lit()).isFalse();
        assertThat(state.kilnRuns()).isEmpty();
        assertThat(state.heatingCount()).isZero();
    }

    @Test
    void anItemThatMeltsAwayEmptiesAndRemovesItsBlock() {
        Block only = place(1, 65, 1, Material.IRON_INGOT);
        Block both = place(1, 66, 1, Material.IRON_INGOT, Material.CLAY_BALL);
        light(5);
        at(200);
        at(HOT + 1_500);
        assertThat(blocks.stateAt(only)).isEmpty();
        assertThat(shown).doesNotContainKey(only);
        assertThat(blocks.stateAt(both)).isPresent();
        assertThat(items(both).get(0).isEmpty()).isTrue();
        assertThat(items(both).get(1).getType()).isEqualTo(Material.BRICK);
    }

    @Test
    void anOpenChamberHeatsNothing() {
        Block b = place(1, 65, 1, Material.CLAY_BALL);
        light(5);
        at(200);
        walls = false;
        at(HOT + 1_500);
        assertThat(heat(items(b).getFirst())).isZero();
        assertThat(items(b).getFirst().getType()).isEqualTo(Material.CLAY_BALL);
    }

    /** The crucible gets every run of one catch-up: after a calendar jump it is at the firebox temperature at once. */
    @Test
    void theCrucibleAboveFollowsTheFireboxOverOneLongGap() {
        CrucibleDevice crucible = new CrucibleDevice(new CrucibleDevice.Services(ItemHeatHooks.Capacities.UNIT,
            new CrucibleDevice.Heating() {
                @Override
                public Optional<CrucibleRecipe> recipe(ItemStack stack) {
                    return Optional.of(new CrucibleRecipe("copper", 1080f, "tfc:metal/copper", 100, false, false));
                }

                @Override
                public ItemStack melted(ItemStack heated) {
                    return ItemStack.empty();
                }
            }, HeatConfig.DEFAULT, 4000, s -> false, (p, b) -> { }, b -> { }), stacks);
        devices.register(crucible.kind());
        consumers.register(CrucibleDevice.ID, crucible.consumer(devices));
        Block above = world.getBlockAt(0, 65, 0);
        put(above, BlockStateRef.of(CrucibleDevice.ID));
        devices.edit(above, crucible.kind(), (r, now) -> r.withSlot(0, stacks.encode(new ItemStack(Material.COPPER_INGOT))));
        light(3);
        at(700);
        DeviceRecord<CrucibleData> warm = crucible.kind().codec().decode(data.get(FakeCustomBlocks.at(above)));
        assertThat(warm.state().degrees()).isBetween(698f, 700f);
        at(4_000);
        DeviceRecord<CrucibleData> hot = crucible.kind().codec().decode(data.get(FakeCustomBlocks.at(above)));
        assertThat(hot.state().degrees()).isBetween(1414f, 1415f);
        assertThat(hot.state().alloy().amount()).isEqualTo(100);
        assertThat(stacks.decode(hot.slot(0)).isEmpty()).isTrue();
    }

    @Test
    void theComparatorReadsTheFuelSlots() {
        assertThat(devices.hasComparator(FireboxDevice.ID)).isTrue();
        assertThat(devices.hasComparator(PlacedItemDevice.ID)).isFalse();
        assertThat(devices.comparator(box)).isZero();
        light(3); // one burns, two stay: 2 * 15 / 16
        assertThat(devices.comparator(box)).isEqualTo(1);
        devices.edit(box, device.kind(), (r, now) -> {
            DeviceRecord<FireboxData> next = r;
            for (int i = 0; i < FireboxSim.SLOTS; i++) {
                next = next.withSlot(i, stacks.encode(new ItemStack(Material.COAL)));
            }
            return next;
        });
        assertThat(devices.comparator(box)).isEqualTo(15);
        clock.set(START + 2_001); // the next fuel item was taken; the read itself stores nothing
        assertThat(devices.comparator(box)).isEqualTo(14);
        assertThat(device.kind().codec().decode(data.get(FakeCustomBlocks.at(box))).lastUpdateTick()).isEqualTo(START);
    }

    @Test
    void hoppersFeedTheSidesAndEmptySlotZeroBelow() {
        for (Face f : List.of(Face.NORTH, Face.SOUTH, Face.EAST, Face.WEST)) {
            assertThat(FireboxKilnModule.SIDES.insertSlots(f)).hasSize(16);
            assertThat(FireboxKilnModule.SIDES.extractSlots(f)).isEmpty();
        }
        assertThat(FireboxKilnModule.SIDES.insertSlots(Face.UP)).isEmpty();
        assertThat(FireboxKilnModule.SIDES.extractSlots(Face.DOWN)).containsExactly(0);
        ItemBlob coal = stacks.encode(new ItemStack(Material.COAL));
        List<ItemBlob> slots = new ArrayList<>(java.util.Collections.nCopies(16, ItemBlob.EMPTY));
        slots.set(3, coal);
        List<ItemBlob> after = FireboxKilnModule.automation(DeviceAutomation.ScreenSync.NONE).afterMove().apply(slots);
        assertThat(after.getFirst()).isEqualTo(coal);
        assertThat(after.get(3).isEmpty()).isTrue();
    }
}
