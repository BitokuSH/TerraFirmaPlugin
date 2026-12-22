/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.glassblock;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.advancement.CriterionRef;
import dev.tfp.core.glass.GlassOperation;
import dev.tfp.core.glass.GlassRecipes;
import dev.tfp.core.glass.GlassState;
import dev.tfp.core.glassblock.BasinState;
import dev.tfp.core.glassblock.HotGlassState;
import dev.tfp.core.persist.DataMap;
import dev.tfp.paper.advancement.criteria.AdvancementTriggerEvent;
import dev.tfp.paper.advancement.criteria.CriteriaMap;
import dev.tfp.paper.device.DeviceKinds;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.DeviceStore;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.glass.GlassListener;
import dev.tfp.paper.glass.GlassPdc;
import dev.tfp.paper.glass.GlassWork;
import dev.tfp.paper.i18n.Messages;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import dev.tfp.paper.testing.MockServerTest;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * PAR-PROC-17 on MockBukkit with fakes of the CraftEngine adapter, a memory device store and a scheduler that runs with the
 * calendar: the two pours, the paddle, the spread, the settling (after an unload too), the break after four hours, the support
 * and the hot floor.
 *
 * <p>Stand-ins: iron block = the brass block (table and basin), blaze rod = a blowpipe with glass, stick = the empty one,
 * paper = the paddle.
 */
class CoolingGlassMockBukkitTest extends MockServerTest {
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
        public dev.tfp.core.device.ItemBlob encode(ItemStack stack) {
            if (StackCodec.isEmpty(stack)) {
                return dev.tfp.core.device.ItemBlob.EMPTY;
            }
            table.add(stack.clone());
            return dev.tfp.core.device.ItemBlob.of(ByteBuffer.allocate(4).putInt(table.size() - 1).array());
        }

        @Override
        public ItemStack decode(dev.tfp.core.device.ItemBlob blob) {
            return blob.isEmpty() ? ItemStack.empty() : table.get(ByteBuffer.wrap(blob.bytes()).getInt()).clone();
        }
    }

    /** CraftEngine stand-in: removing a block runs its device removal. */
    final class Blocks implements CustomBlocks {
        final FakeCustomBlocks fake = new FakeCustomBlocks().known(CoolingGlass.HOT).known(CoolingGlass.BASIN).known("tfp:poured_glass")
            .known("tfp:red_poured_glass");

        @Override
        public boolean exists(String id) {
            return fake.exists(id);
        }

        @Override
        public Optional<BlockStateRef> stateAt(Block block) {
            return fake.stateAt(block);
        }

        @Override
        public boolean place(Block block, BlockStateRef state, boolean applyPhysics) {
            if (!fake.exists(state.id())) {
                return false;
            }
            fake.place(block, state, applyPhysics);
            block.setType(Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
            devices.created(state.id()).ifPresent(d -> store.data.put(FakeCustomBlocks.at(block), d));
            return true;
        }

        @Override
        public boolean remove(Block block) {
            Optional<BlockStateRef> was = fake.stateAt(block);
            if (was.isEmpty() || !fake.remove(block)) {
                return false;
            }
            block.setType(Material.AIR);
            DataMap data = store.data.remove(FakeCustomBlocks.at(block));
            if (data != null) {
                devices.removed(block.getWorld(), block.getX(), block.getY(), block.getZ(), was.get().id(), data);
            }
            return true;
        }

        @Override
        public void onChunkLoad(Consumer<Chunk> hook) {
        }

        @Override
        public void onChunkUnload(Consumer<Chunk> hook) {
        }
    }

    /** Region tasks wait in a queue; delayed ones until {@link #advance}. */
    static final class QueueScheduler implements Scheduler {
        record Later(long at, Runnable task) {
        }

        final List<Runnable> queue = new ArrayList<>();
        final List<Later> later = new ArrayList<>();
        final AtomicLong clock;

        QueueScheduler(AtomicLong clock) {
            this.clock = clock;
        }

        /** Lets the server tick on (the calendar runs with it): region tasks at once, delayed ones when due. */
        void advance(int ticks) {
            for (int i = 0; i < ticks; i++) {
                drain();
                long t = clock.incrementAndGet();
                List<Later> due = later.stream().filter(l -> l.at() <= t).toList();
                later.removeAll(due);
                due.forEach(l -> l.task().run());
            }
            drain();
        }

        void drain() {
            for (int i = 0; i < 100 && !queue.isEmpty(); i++) {
                List<Runnable> now = new ArrayList<>(queue);
                queue.clear();
                now.forEach(Runnable::run);
            }
        }

        @Override
        public void region(Location location, Runnable task) {
            queue.add(task);
        }

        @Override
        public void region(World world, int chunkX, int chunkZ, Runnable task) {
            queue.add(task);
        }

        @Override
        public TaskHandle regionDelayed(World world, int chunkX, int chunkZ, long delayTicks, Runnable task) {
            later.add(new Later(clock.get() + delayTicks, task));
            return null;
        }

        @Override
        public TaskHandle regionRepeating(World world, int chunkX, int chunkZ, long initialDelayTicks, long periodTicks,
                Runnable task) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean entity(Entity entity, Runnable task, Runnable retired) {
            task.run();
            return true;
        }

        @Override
        public boolean entityDelayed(Entity entity, long delayTicks, Runnable task, Runnable retired) {
            throw new UnsupportedOperationException();
        }

        @Override
        public TaskHandle entityRepeating(Entity entity, long initialDelayTicks, long periodTicks, Runnable task,
                Runnable retired) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void global(Runnable task) {
            task.run();
        }

        @Override
        public TaskHandle globalRepeating(long initialDelayTicks, long periodTicks, Runnable task) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void cpu(Runnable task) {
            task.run();
        }

        @Override
        public Executor cpuExecutor() {
            return Runnable::run;
        }

        @Override
        public CompletableFuture<Void> io(Runnable task) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Executor ioExecutor() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isOwner(World world, int chunkX, int chunkZ) {
            return true;
        }

        @Override
        public void shutdown() {
        }
    }

    /** What was drawn and heard. */
    static final class Effects implements GlassEffects {
        final List<String> log = new ArrayList<>();

        @Override
        public void show(Block block, HotGlassState state, long now) {
        }

        @Override
        public void show(Block block, BasinState state, long now) {
        }

        @Override
        public void hide(Block block) {
        }

        @Override
        public void settled(Block block) {
            log.add("settled");
        }

        @Override
        public void broke(Block block) {
            log.add("broke");
        }
    }

    private static final Map<Material, String> IDS = Map.of(Material.BLAZE_ROD, "tfp:blowpipe_with_glass",
        Material.STICK, "tfp:blowpipe", Material.BONE, "tfp:ceramic_blowpipe_with_glass", Material.CLAY_BALL,
        "tfp:ceramic_blowpipe",
        Material.PAPER, "tfp:paddle", Material.SAND, "tfp:silica_glass_batch");

    final MemoryStore store = new MemoryStore();
    final AtomicLong now = new AtomicLong(10_000);
    final QueueScheduler scheduler = new QueueScheduler(now);
    final Effects effects = new Effects();
    final List<LivingEntity> burnt = new ArrayList<>();
    final AtomicReference<Double> temperature = new AtomicReference<>(1500.0);
    final AtomicReference<Double> random = new AtomicReference<>(0.99);
    DeviceService devices;
    Blocks blocks;
    CoolingGlass glass;
    World world;
    Block table;
    PlayerMock player;

    static String id(ItemStack s) {
        return s == null || s.isEmpty() ? "" : IDS.getOrDefault(s.getType(), s.getType().getKey().toString());
    }

    static ItemStack create(String id) {
        return IDS.entrySet().stream().filter(e -> e.getValue().equals(id)).findFirst().map(e -> new ItemStack(e.getKey())).orElse(null);
    }

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("glass");
        world.loadChunk(0, 0);
        blocks = new Blocks();
        CustomItems items = new CustomItems() {
            @Override
            public boolean exists(String id) {
                return CoolingGlassMockBukkitTest.create(id) != null;
            }

            @Override
            public Optional<ItemStack> create(String id, int amount) {
                return Optional.ofNullable(CoolingGlassMockBukkitTest.create(id));
            }

            @Override
            public Optional<String> idOf(ItemStack stack) {
                return Optional.of(id(stack)).filter(i -> i.startsWith("tfp:"));
            }
        };
        devices = new DeviceService(new DeviceKinds(), blocks, () -> store, now::get, new TableCodec(), items, Logger.getLogger("test"));
        glass = new CoolingGlass(new CoolingGlass.Services(blocks, devices, (b, state) -> blocks.fake.place(b, state, false),
            b -> b.getType() == Material.IRON_BLOCK, b -> b.getType() == Material.IRON_BLOCK,
            b -> b.getRelative(BlockFace.DOWN).getType().isSolid(), s -> id(s).equals("tfp:paddle"), now::get, scheduler, effects,
            burnt::add));
        server.getPluginManager().registerEvents(new GlassListener(new GlassWork(new GlassWork.Services(
            CoolingGlassMockBukkitTest::id, s -> temperature.get(), CoolingGlassMockBukkitTest::create,
            out -> new ItemStack(Material.DIRT), GlassRecipes.ALL, () -> random.get(), Messages.fromJar()))), plugin);
        server.getPluginManager().registerEvents(new PourListener(glass, new PourListener.Services(CoolingGlassMockBukkitTest::id,
            s -> temperature.get(), CoolingGlassMockBukkitTest::create, GlassRecipes.ALL, () -> random.get(), Messages.fromJar(),
            scheduler)), plugin);
        table = world.getBlockAt(8, 63, 8);
        table.setType(Material.IRON_BLOCK);
        player = server.addPlayer();
        player.teleport(new Location(world, 8.5, 64, 12.5));
        player.setGameMode(GameMode.SURVIVAL);
    }

    Block above() {
        return table.getRelative(BlockFace.UP);
    }

    void holdGlass(GlassOperation... steps) {
        ItemStack pipe = new ItemStack(Material.BLAZE_ROD);
        GlassPdc.write(pipe, new GlassState(List.of(steps), "tfc:silica_glass_batch"));
        player.getInventory().setItemInMainHand(pipe);
    }

    Material held() {
        return player.getInventory().getItemInMainHand().getType();
    }

    PlayerInteractEvent click(Block block, BlockFace face) {
        PlayerInteractEvent e = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, player.getInventory().getItemInMainHand(),
            block, face, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(e);
        scheduler.drain();
        return e;
    }

    /** The device behaviour hands the click to the kind's handler. */
    void paddle(Block block) {
        player.getInventory().setItemInMainHand(new ItemStack(Material.PAPER));
        devices.use(block, player, EquipmentSlot.HAND, player.getInventory().getItemInMainHand());
        scheduler.drain();
    }

    String at(Block block) {
        return blocks.stateAt(block).map(BlockStateRef::toString).orElse(block.getType().name());
    }

    void basinWalls(Block center) {
        for (BlockFace f : List.of(BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST)) {
            center.getRelative(f).setType(Material.IRON_BLOCK);
        }
    }

    // ---- pours -----------------------------------------------------------------------------------------------------------

    @Test
    void aPourOnATableMakesABlobAndLeavesTheEmptyBlowpipe() {
        holdGlass();
        PlayerInteractEvent e = click(table, BlockFace.UP);
        assertThat(e.isCancelled()).isTrue();
        assertThat(blocks.stateAt(above())).contains(CoolingGlass.hotState(false));
        assertThat(held()).isEqualTo(Material.STICK);
        HotGlassState s = glass.hotKind().codec().decode(store.read(above()).orElseThrow()).state();
        assertThat(s).isEqualTo(HotGlassState.poured("tfp:poured_glass", 10_000));
    }

    @Test
    void aCeramicBlowpipeMayBreakOnThePour() {
        ItemStack pipe = new ItemStack(Material.BONE);
        GlassPdc.write(pipe, new GlassState(List.of(), "tfc:silica_glass_batch"));
        player.getInventory().setItemInMainHand(pipe.clone());
        click(table, BlockFace.UP);
        assertThat(held()).isEqualTo(Material.CLAY_BALL);
        blocks.remove(above());
        random.set(0.0);
        player.getInventory().setItemInMainHand(pipe);
        click(table, BlockFace.UP);
        assertThat(held()).isEqualTo(Material.AIR);
        assertThat(blocks.stateAt(above())).isPresent();
    }

    /** The click that poured must not start the blowpipe's own operations with the pipe it left. */
    @Test
    void aBatchInTheOtherHandStaysThereAfterAPour() {
        holdGlass();
        player.getInventory().setItemInOffHand(new ItemStack(Material.SAND));
        click(table, BlockFace.UP);
        assertThat(held()).isEqualTo(Material.STICK);
        assertThat(player.getInventory().getItemInOffHand().getType()).isEqualTo(Material.SAND);
    }

    @Test
    void coldGlassOrGlassWithOtherStepsPoursNothing() {
        temperature.set(20.0);
        holdGlass();
        click(table, BlockFace.UP);
        assertThat(above().getType()).isEqualTo(Material.AIR);
        assertThat(held()).isEqualTo(Material.BLAZE_ROD);
        temperature.set(1500.0);
        holdGlass(GlassOperation.PINCH);
        click(table, BlockFace.UP);
        assertThat(above().getType()).isEqualTo(Material.AIR);
        assertThat(held()).isEqualTo(Material.BLAZE_ROD);
    }

    @Test
    void onlyTheTopOfATableWithAirAboveTakesThePour() {
        holdGlass();
        click(table, BlockFace.NORTH);
        above().setType(Material.STONE);
        click(table, BlockFace.UP);
        table.getRelative(BlockFace.EAST).setType(Material.STONE);
        click(table.getRelative(BlockFace.EAST), BlockFace.UP);
        assertThat(blocks.fake.stateAt(above())).isEmpty();
        assertThat(store.data).isEmpty();
    }

    @Test
    void adventureSpectatorAndACoolingBlowpipeDoNotPour() {
        for (GameMode mode : List.of(GameMode.ADVENTURE, GameMode.SPECTATOR)) {
            player.setGameMode(mode);
            holdGlass();
            click(table, BlockFace.UP);
            assertThat(store.data).isEmpty();
        }
        player.setGameMode(GameMode.SURVIVAL);
        holdGlass();
        player.setCooldown(player.getInventory().getItemInMainHand(), 20);
        click(table, BlockFace.UP);
        assertThat(store.data).isEmpty();
    }

    @Test
    void creativeUsesTheBlowpipeUpAsTfcDoes() {
        player.setGameMode(GameMode.CREATIVE);
        holdGlass();
        click(table, BlockFace.UP);
        assertThat(held()).isEqualTo(Material.STICK);
    }

    /** PAR-DATA-24: each pour publishes TFC's trigger, a refused one does not. */
    @Test
    void thePoursPublishTheirAdvancementTriggers() {
        List<CriterionRef> published = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void on(AdvancementTriggerEvent e) {
                published.add(e.criterion());
            }
        }, plugin);
        temperature.set(20.0);
        holdGlass();
        click(table, BlockFace.UP);
        assertThat(published).isEmpty();
        temperature.set(1500.0);
        click(table, BlockFace.UP);
        assertThat(published).containsExactly(CriteriaMap.TABLE_POUR);
        Block center = world.getBlockAt(8, 70, 8);
        basinWalls(center);
        holdGlass();
        click(center.getRelative(BlockFace.DOWN), BlockFace.UP);
        assertThat(published).containsExactly(CriteriaMap.TABLE_POUR, CriteriaMap.BASIN_POUR);
    }

    // ---- basin -----------------------------------------------------------------------------------------------------------

    @Test
    void aBasinBecomesVanillaGlassOnThe102ndTick() {
        Block center = world.getBlockAt(8, 70, 8);
        basinWalls(center);
        holdGlass();
        click(center.getRelative(BlockFace.DOWN), BlockFace.UP);
        assertThat(blocks.stateAt(center).map(BlockStateRef::id)).contains(CoolingGlass.BASIN);
        assertThat(held()).isEqualTo(Material.STICK);
        scheduler.advance(101);
        assertThat(blocks.stateAt(center)).isPresent();
        scheduler.advance(1);
        assertThat(blocks.stateAt(center)).isEmpty();
        assertThat(center.getType()).isEqualTo(Material.GLASS);
        assertThat(store.data).isEmpty();
        assertThat(effects.log).containsExactly("settled");
    }

    @Test
    void aBasinWithAMissingWallOfTheTableTagIsNoBasin() {
        Block center = world.getBlockAt(8, 70, 8);
        basinWalls(center);
        assertThat(glass.isBasin(center)).isTrue();
        center.getRelative(BlockFace.EAST).setType(Material.AIR);
        assertThat(glass.isBasin(center)).isFalse();
        // its floor is a table all the same
        holdGlass();
        click(center.getRelative(BlockFace.DOWN), BlockFace.UP);
        assertThat(blocks.stateAt(center)).contains(CoolingGlass.hotState(false));
    }

    // ---- the table -------------------------------------------------------------------------------------------------------

    @Test
    void thePaddleSpreadsTheGlassOverTheTableAndItSettlesFromTheCentreOut() {
        Block east = table.getRelative(BlockFace.EAST);
        east.setType(Material.IRON_BLOCK);
        glass.pourTable(above(), "tfp:red_poured_glass");
        paddle(above());
        scheduler.advance(20);
        assertThat(blocks.stateAt(above())).contains(CoolingGlass.hotState(false));
        scheduler.advance(1);
        assertThat(blocks.stateAt(above())).contains(CoolingGlass.hotState(true));
        assertThat(blocks.stateAt(east.getRelative(BlockFace.UP))).contains(CoolingGlass.hotState(true));
        assertThat(blocks.stateAt(table.getRelative(BlockFace.WEST).getRelative(BlockFace.UP))).isEmpty();
        scheduler.advance(41);
        assertThat(blocks.stateAt(above()).map(BlockStateRef::id)).contains("tfp:red_poured_glass");
        assertThat(blocks.stateAt(east.getRelative(BlockFace.UP))).contains(CoolingGlass.hotState(true));
        scheduler.advance(10);
        assertThat(blocks.stateAt(east.getRelative(BlockFace.UP)).map(BlockStateRef::id)).contains("tfp:red_poured_glass");
        assertThat(effects.log).containsExactly("settled", "settled");
        scheduler.advance(4001); // the look at the end of the four hours finds nothing to do
        assertThat(scheduler.later).isEmpty();
        assertThat(effects.log).hasSize(2);
    }

    @Test
    void onlyAPaddleFlattens() {
        glass.pourTable(above(), "tfp:poured_glass");
        devices.use(above(), player, EquipmentSlot.HAND, new ItemStack(Material.STONE));
        scheduler.advance(100);
        assertThat(blocks.stateAt(above())).contains(CoolingGlass.hotState(false));
    }

    @Test
    void aPourLeftAloneBreaksAfterFourHours() {
        glass.pourTable(above(), "tfp:poured_glass");
        scheduler.advance(4000);
        assertThat(blocks.stateAt(above())).isPresent();
        scheduler.advance(1);
        assertThat(blocks.stateAt(above())).isEmpty();
        assertThat(above().getType()).isEqualTo(Material.AIR);
        assertThat(effects.log).containsExactly("broke");
    }

    /** settle catch-up: the chunk was unloaded while everything was due, and its delayed tasks are gone. */
    @Test
    void glassThatCooledInAnUnloadedChunkSettlesAtTheNextLook() {
        Block center = world.getBlockAt(8, 70, 8);
        glass.pourBasin(center, "minecraft:red_stained_glass");
        glass.pourTable(above(), "tfp:red_poured_glass");
        paddle(above());
        scheduler.later.clear();
        now.addAndGet(48_000);
        glass.evaluate(center);
        assertThat(center.getType()).isEqualTo(Material.RED_STAINED_GLASS);
        glass.evaluate(above()); // the spread was due long ago, and so was the settling after it
        assertThat(blocks.stateAt(above()).map(BlockStateRef::id)).contains("tfp:red_poured_glass");
    }

    @Test
    void hotGlassWithoutItsTableGoes() {
        glass.pourTable(above(), "tfp:poured_glass");
        table.setType(Material.AIR);
        devices.neighbourChanged(above());
        scheduler.drain();
        assertThat(blocks.stateAt(above())).isEmpty();
        assertThat(glass.tracked(above())).isFalse();
    }

    // ---- hot floor -------------------------------------------------------------------------------------------------------

    @Test
    void whoStandsOnHotGlassIsBurntButNotInCreative() {
        glass.pourTable(above(), "tfp:poured_glass");
        assertThat(glass.tracked(above())).isTrue();
        player.teleport(new Location(world, 8.5, 64.0625, 8.5));
        player.setOnGround(true);
        glass.burnAll();
        scheduler.drain();
        assertThat(burnt).containsExactly(player);
        player.setGameMode(GameMode.CREATIVE);
        glass.burnAll();
        scheduler.drain();
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(new Location(world, 9.5, 64, 8.5));
        glass.burnAll();
        scheduler.drain();
        assertThat(burnt).hasSize(1);
        glass.untrackChunk(world, 0, 0);
        assertThat(glass.tracked(above())).isFalse();
    }
}
