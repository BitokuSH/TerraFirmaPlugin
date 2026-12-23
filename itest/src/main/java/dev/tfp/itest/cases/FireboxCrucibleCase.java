/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/FireboxBlockEntity.java @ c3b4d9536 (serverTick: provideHeatTo,
 *       performHeating; floodfill),
 *       src/main/java/net/dries007/tfc/common/blocks/FireboxBlock.java @ c3b4d9536 (getAnalogOutputSignal)
 */
package dev.tfp.itest.cases;

import dev.tfp.core.calendar.TimeCommand;
import dev.tfp.core.crucible.CrucibleData;
import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.firebox.FireboxData;
import dev.tfp.core.firebox.FireboxSim;
import dev.tfp.core.heat.HeatState;
import dev.tfp.itest.SelfTestCase;
import dev.tfp.itest.SelfTestContext;
import dev.tfp.paper.TfpPlugin;
import dev.tfp.paper.crucible.CrucibleDevice;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.firebox.FireboxDevice;
import dev.tfp.paper.heat.HeatPdc;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.module.ModuleServices;
import dev.tfp.paper.placed.PlacedItemDevice;
import dev.tfp.paper.scheduler.Scheduler;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.AnaloguePowerable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Comparator;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-HEAT-32, two cases on one site builder (a site is saved and restored; no player is needed):
 * <ul>
 *   <li>{@code firebox.crucible} (this class): a lit {@code tfp:firebox} with coal under a {@code tfp:crucible} brings it to
 *       the coal's 1415 C, live over a few seconds and then over a calendar jump; a vanilla comparator beside the firebox
 *       reads TFC's signal for the fuel left.</li>
 *   <li>{@code firebox.kiln} ({@link Kiln}): a 3 x 3 x 3 chamber of {@code tfp:fire_bricks} over the firebox holds an
 *       unfired vessel in a {@code tfp:placed_item}; the flood fill counts 27 blocks and after TFC's getTimeToHeat the
 *       vessel is fired.</li>
 * </ul>
 */
public class FireboxCrucibleCase implements SelfTestCase {
    static final String UNFIRED = "tfp:ceramic/unfired_vessel";
    static final String FIRED = "tfp:ceramic/vessel";
    static final String WALL = "tfp:fire_bricks";
    /** Chunks east of spawn, away from the other cases' chunks. */
    static final int CHUNK_OFFSET = 84;
    private static final Duration STEP = Duration.ofSeconds(20);
    private static final float COAL = 1415f;

    @Override
    public String name() {
        return "firebox.crucible: a lit tfp:firebox heats the tfp:crucible above it, a comparator reads its fuel (PAR-HEAT-32)";
    }

    @Override
    public Duration timeout() {
        return CraftEngineBlockRoundTripCase.REBUILD.plusSeconds(90 + 10 * STEP.toSeconds());
    }

    String script(Site site) throws Exception {
        return crucible(site);
    }

    /** {@code firebox.kiln}. */
    public static final class Kiln extends FireboxCrucibleCase {
        @Override
        public String name() {
            return "firebox.kiln: a placed unfired vessel in a fire brick chamber over a lit tfp:firebox is fired (PAR-HEAT-32)";
        }

        @Override
        String script(Site site) throws Exception {
            return kiln(site);
        }
    }

    @Override
    public final CompletableFuture<String> run(SelfTestContext ctx) {
        TfpPlugin tfp = ctx.tfp();
        if (!tfp.integrations().activePlugins().contains("CraftEngine")) {
            throw new Skip("CraftEngine is not installed or its adapter is disabled");
        }
        ModuleServices services = tfp.moduleServices();
        if (services == null || services.get(DeviceService.class).isEmpty() || services.get(FireboxDevice.class).isEmpty()) {
            throw new Skip("the device or firebox module is not enabled");
        }
        DeviceService devices = services.require(DeviceService.class);
        FireboxDevice firebox = services.require(FireboxDevice.class);
        return OnThread.script("firebox", () -> {
            OnThread.awaitPackRebuild(tfp, CraftEngineBlockRoundTripCase.REBUILD);
            CustomBlocks blocks = tfp.integrations().customBlocks();
            for (String id : List.of(FireboxDevice.ID, CrucibleDevice.ID, PlacedItemDevice.ID, WALL)) {
                check(blocks.exists(id), id + " is not a loaded CraftEngine block");
            }
            check(OnThread.poll(STEP, () -> tfp.clock().get().isSet()), "the calendar was never published");
            World world = Bukkit.getWorlds().getFirst();
            Location spawn = world.getSpawnLocation();
            int cx = (spawn.getBlockX() >> 4) + CHUNK_OFFSET;
            int cz = spawn.getBlockZ() >> 4;
            OnThread.await(world.getChunkAtAsync(cx, cz), STEP, "loading chunk " + cx + "," + cz);
            OnThread.global(tfp.scheduler(), STEP, () -> {
                world.setChunkForceLoaded(cx, cz, true);
                return null;
            });
            Site site = new Site(tfp, devices, firebox, blocks, world, cx, cz);
            // the self-test server is empty, which stops the calendar (enableTimeStopWhenServerEmpty): nothing would burn
            boolean ranWhenEmpty = tfp.calendar().setRunWhenEmpty(true);
            try {
                site.on(() -> {
                    List<String> log = new ArrayList<>();
                    int y = CraftEngineBlockRoundTripCase.freeY(world, blocks, site.x, world.getHighestBlockYAt(site.x, site.z) + 4,
                        site.z, log);
                    check(y + 6 < world.getMaxHeight(), "no room above y " + y);
                    site.box = world.getBlockAt(site.x, y, site.z);
                    return null;
                });
                return script(site);
            } finally {
                tfp.calendar().setRunWhenEmpty(ranWhenEmpty);
                site.restore();
                OnThread.global(tfp.scheduler(), STEP, () -> {
                    world.setChunkForceLoaded(cx, cz, false);
                    return null;
                });
            }
        });
    }

    /** The test spot in one chunk: every change goes through {@link #set}, so {@link #restore} puts the blocks back. */
    static final class Site {
        final TfpPlugin tfp;
        final DeviceService devices;
        final FireboxDevice firebox;
        final CustomBlocks blocks;
        final World world;
        final int cx;
        final int cz;
        final int x;
        final int z;
        final Map<Block, BlockData> saved = new LinkedHashMap<>();
        volatile Block box;

        Site(TfpPlugin tfp, DeviceService devices, FireboxDevice firebox, CustomBlocks blocks, World world, int cx, int cz) {
            this.tfp = tfp;
            this.devices = devices;
            this.firebox = firebox;
            this.blocks = blocks;
            this.world = world;
            this.cx = cx;
            this.cz = cz;
            this.x = (cx << 4) + 8;
            this.z = (cz << 4) + 8;
        }

        <T> T on(Callable<T> body) throws Exception {
            return OnThread.region(tfp.scheduler(), world, cx, cz, STEP, body);
        }

        void set(Block block, String id) {
            saved.putIfAbsent(block, block.getBlockData());
            check(blocks.place(block, BlockStateRef.of(id), false), "place(" + id + ") at " + block + " returned false");
        }

        void set(Block block, BlockData data) {
            saved.putIfAbsent(block, block.getBlockData());
            block.setBlockData(data, false);
        }

        /** The firebox with {@code coal} coal, lit. */
        void light(int coal) {
            check(devices.edit(box, firebox.kind(), (r, now) -> {
                DeviceRecord<FireboxData> next = r;
                for (int i = 0; i < coal; i++) {
                    next = next.withSlot(i, devices.stacks().encode(new ItemStack(Material.COAL)));
                }
                return next;
            }).isPresent(), "the firebox has no device record");
            check(firebox.lightAt(devices, box), "the firebox did not light from its coal");
        }

        FireboxData state() {
            return devices.edit(box, firebox.kind(), (r, now) -> r)
                .orElseThrow(() -> new AssertionError("no firebox record")).state();
        }

        void skip(int ticks) throws Exception {
            long before = tfp.clock().get().playerTicks();
            OnThread.global(tfp.scheduler(), STEP, () -> tfp.calendar().skip(TimeCommand.add(TimeCommand.Unit.TICKS, ticks)));
            long moved = tfp.clock().get().playerTicks() - before;
            check(moved >= ticks, "the calendar skip moved " + moved + " player ticks, expected " + ticks);
        }

        void restore() {
            if (box == null) {
                return;
            }
            try {
                on(() -> {
                    for (Map.Entry<Block, BlockData> e : saved.entrySet()) {
                        if (blocks.stateAt(e.getKey()).isPresent()) {
                            blocks.remove(e.getKey());
                        }
                        e.getKey().setBlockData(e.getValue(), false);
                    }
                    for (var e : world.getNearbyEntities(box.getLocation().add(0.5, 2, 0.5), 5, 5, 5)) {
                        if (e instanceof Item || e instanceof org.bukkit.entity.ItemDisplay) {
                            e.remove();
                        }
                    }
                    return null;
                });
            } catch (Exception | AssertionError e) {
                tfp.getLogger().warning("firebox case cleanup failed: " + e);
            }
        }
    }

    // ---- firebox.crucible -------------------------------------------------------------------------------

    private static String crucible(Site site) throws Exception {
        List<String> log = new ArrayList<>();
        Block above = site.on(() -> {
            site.set(site.box.getRelative(BlockFace.DOWN), Material.STONE.createBlockData());
            site.set(site.box.getRelative(BlockFace.EAST).getRelative(BlockFace.DOWN), Material.STONE.createBlockData());
            site.set(site.box, FireboxDevice.ID);
            site.set(site.box.getRelative(BlockFace.UP), CrucibleDevice.ID);
            // a comparator east of the firebox with its back (the reading side) toward it
            Comparator data = (Comparator) Material.COMPARATOR.createBlockData();
            data.setFacing(BlockFace.WEST);
            site.set(site.box.getRelative(BlockFace.EAST), data);
            Block wire = site.box.getRelative(BlockFace.EAST, 2);
            site.set(wire.getRelative(BlockFace.DOWN), Material.STONE.createBlockData());
            site.set(wire, Material.REDSTONE_WIRE.createBlockData());
            site.light(5);
            return site.box.getRelative(BlockFace.UP);
        });
        log.add("a lit firebox with 5 coal under a crucible");
        // live: the firebox re-runs every 20 ticks while a consumer stands above it
        check(OnThread.poll(STEP, () -> degrees(site, above) >= 40f), "the crucible stayed at " + degrees(site, above)
            + " C while the firebox burned");
        log.add("live: crucible " + degrees(site, above) + " C");
        site.skip(1_500);
        check(OnThread.poll(STEP, () -> degrees(site, above) >= COAL - 5f), "after 1500 ticks the crucible is at "
            + degrees(site, above) + " C, expected the coal's " + COAL);
        log.add("+1500 ticks: crucible " + degrees(site, above) + " C, firebox " + site.on(() -> site.state().temperature()) + " C");
        // four coal wait: 4 * 15 / 16 = 3
        int expected = site.on(() -> site.devices.comparator(site.box));
        check(expected == FireboxSim.analogOutput(java.util.stream.IntStream.range(0, 16).mapToObj(i -> i < 4).toList()),
            "the firebox signal is " + expected);
        check(OnThread.poll(STEP, () -> comparatorPower(site) == expected), "the comparator gives " + comparatorPower(site)
            + ", the firebox signal is " + expected);
        log.add("comparator " + expected);
        // the other order: a crucible put onto the firebox while it already burns is supplied too
        site.on(() -> {
            site.set(above, Material.AIR.createBlockData());
            return null;
        });
        Thread.sleep(2_000);
        site.on(() -> {
            site.set(above, CrucibleDevice.ID);
            return null;
        });
        check(OnThread.poll(STEP, () -> degrees(site, above) >= 40f), "a crucible put onto the burning firebox stayed at "
            + degrees(site, above) + " C");
        log.add("placed onto the burning firebox: " + degrees(site, above) + " C");
        return String.join("; ", log);
    }

    private static int comparatorPower(Site site) {
        try {
            // the wire in front of the comparator carries its output
            return site.on(() -> ((AnaloguePowerable) site.box.getRelative(BlockFace.EAST, 2).getBlockData()).getPower());
        } catch (Exception e) {
            return -1;
        }
    }

    private static float degrees(Site site, Block crucible) {
        try {
            return site.on(() -> {
                DeviceRecord<?> record = site.devices.inspect(crucible).flatMap(DeviceService.Inspection::record)
                    .orElseThrow(() -> new AssertionError("no crucible record"));
                return ((CrucibleData) record.state()).degrees();
            });
        } catch (Exception e) {
            return -1f;
        }
    }

    // ---- firebox.kiln -----------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private static String kiln(Site site) throws Exception {
        List<String> log = new ArrayList<>();
        ItemStack unfired = site.tfp.integrations().customItems().create(UNFIRED, 1)
            .orElseThrow(() -> new AssertionError(UNFIRED + " is not a CraftEngine item"));
        Block vessel = site.on(() -> {
            Block box = site.box;
            site.set(box, FireboxDevice.ID);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = 0; dy <= 4; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        Block b = box.getRelative(dx, dy, dz);
                        boolean inside = Math.abs(dx) < 2 && Math.abs(dz) < 2 && dy > 0 && dy < 4;
                        if (inside) {
                            site.set(b, Material.AIR.createBlockData());
                        } else if (!b.equals(box)) {
                            site.set(b, WALL);
                        }
                    }
                }
            }
            Block placed = box.getRelative(1, 1, 1);
            site.set(placed, PlacedItemDevice.ID);
            DeviceKind<Object> kind = (DeviceKind<Object>) site.devices.kinds().find(PlacedItemDevice.ID)
                .orElseThrow(() -> new AssertionError("no device kind " + PlacedItemDevice.ID));
            check(site.devices.edit(placed, kind, (r, now) -> r.withSlot(0, site.devices.stacks().encode(unfired))).isPresent(),
                "the placed item block has no device record");
            site.light(8);
            return placed;
        });
        check(OnThread.poll(STEP, () -> {
            try {
                return site.on(() -> site.state().heatingCount()) == 27;
            } catch (Exception e) {
                return false;
            }
        }), "the kiln counts " + site.on(() -> site.state().heatingCount()) + " blocks, expected 27");
        log.add("a 27 block kiln with " + UNFIRED + ", 8 coal");
        site.skip(1_600);
        check(OnThread.poll(STEP, () -> UNFIRED.equals(held(site, vessel, new float[1]))), "before the time to heat the slot holds "
            + held(site, vessel, new float[1]));
        int needed = FireboxSim.timeToHeat(27, COAL);
        site.skip(needed + 1_500);
        float[] heat = {0f};
        check(OnThread.poll(STEP, () -> FIRED.equals(held(site, vessel, heat))), needed + " ticks later the slot holds "
            + held(site, vessel, heat) + " at " + heat[0] + " C");
        // the heating recipe needs 1399 C, so firing proves the heat; the fired vessel itself has no TFC item heat and is cold
        log.add("+" + needed + " + 1500 ticks: " + FIRED);
        return String.join("; ", log);
    }

    /** The item id in slot 0 of the placed item block at {@code block}; its stored temperature goes into {@code heat}. */
    private static String held(Site site, Block block, float[] heat) {
        try {
            return site.on(() -> {
                DeviceRecord<?> record = site.devices.inspect(block).flatMap(DeviceService.Inspection::record)
                    .orElseThrow(() -> new AssertionError("no placed item record"));
                ItemStack stack = site.devices.stacks().decode(record.slot(0));
                heat[0] = HeatPdc.read(stack).map(HeatState::temperature).orElse(0f);
                return site.tfp.integrations().customItems().idOf(stack).orElse(stack.getType().getKey().toString());
            });
        } catch (Exception e) {
            return "nothing readable (" + e + ")";
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
