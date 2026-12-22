/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/HotPouredGlassBlockEntity.java @ c3b4d9536 (tick, doFloodFill,
 *       canFloodFillAt),
 *       src/main/java/net/dries007/tfc/common/blockentities/GlassBasinBlockEntity.java @ c3b4d9536 (ticks),
 *       src/main/java/net/dries007/tfc/common/blocks/GlassBasinBlock.java @ c3b4d9536 (isValid, stepOn),
 *       src/main/java/net/dries007/tfc/common/blocks/HotPouredGlassBlock.java @ c3b4d9536 (stepOn),
 *       src/main/java/net/dries007/tfc/common/blocks/devices/BottomSupportedDeviceBlock.java @ c3b4d9536 (updateShape)
 */
package dev.tfp.paper.glassblock;

import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.glassblock.BasinState;
import dev.tfp.core.glassblock.GlassSpread;
import dev.tfp.core.glassblock.HotGlassState;
import dev.tfp.core.world.BlockPos;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

/**
 * PAR-PROC-17: the hot poured glass and the glass basin in the world. Nothing ticks: each block keeps timestamps
 * ({@link HotGlassState}, {@link BasinState}), and {@link #evaluate} brings it up to date when its next step is due (one
 * delayed region task), when a neighbour changes and when its chunk loads, so glass that cooled in an unloaded chunk settles
 * at once.
 *
 * <p>The decisions are pure and small (at most 16 blocks around the pour), so they are taken inline on the region thread, as
 * the drying bricks do. The table around a pour is within reach of its region: Folia regions hold a margin of whole chunks
 * around every ticking chunk. Blocks of chunks that are not loaded are not filled.
 */
public final class CoolingGlass {
    public static final String HOT = "tfp:hot_poured_glass";
    public static final String BASIN = "tfp:glass_basin";
    /** TFC {@code HotPouredGlassBlock.FLAT}. */
    public static final String FLAT = "flat";
    /** How often the hot floor hurts (the hurt cooldown, in ticks). */
    public static final long HURT_PERIOD = 10;

    /**
     * @param writer  sets another state of the same custom block without physics (its device record stays)
     * @param table   TFC {@code glass_pouring_table}
     * @param basin   TFC {@code glass_basin_blocks}
     * @param sturdy  TFC {@code BottomSupportedDeviceBlock.canSurvive} for a block position
     * @param paddle  whether a stack is TFC's paddle
     * @param now     player ticks
     * @param burn    TFC {@code hurt(hotFloor(), 1)}
     */
    public record Services(CustomBlocks blocks, DeviceService devices, BiConsumer<Block, BlockStateRef> writer,
            Predicate<Block> table, Predicate<Block> basin, Predicate<Block> sturdy, Predicate<ItemStack> paddle,
            LongSupplier now, Scheduler scheduler, GlassEffects effects, Consumer<LivingEntity> burn) {
        public Services {
            Objects.requireNonNull(blocks, "blocks");
            Objects.requireNonNull(devices, "devices");
            Objects.requireNonNull(writer, "writer");
            Objects.requireNonNull(table, "table");
            Objects.requireNonNull(basin, "basin");
            Objects.requireNonNull(sturdy, "sturdy");
            Objects.requireNonNull(paddle, "paddle");
            Objects.requireNonNull(now, "now");
            Objects.requireNonNull(scheduler, "scheduler");
            Objects.requireNonNull(effects, "effects");
            Objects.requireNonNull(burn, "burn");
        }
    }

    private record Key(UUID world, int x, int y, int z) {
        static Key of(Block b) {
            return new Key(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
        }
    }

    private final Services s;
    private final DeviceKind<HotGlassState> hotKind;
    private final DeviceKind<BasinState> basinKind;
    /** The hot blocks of loaded chunks: what {@link #burnAll} looks at. */
    private final Set<Key> hot = ConcurrentHashMap.newKeySet();

    public CoolingGlass(Services services) {
        this.s = Objects.requireNonNull(services, "services");
        this.hotKind = services.devices().register(GlassDevices.hot(this));
        this.basinKind = services.devices().register(GlassDevices.basin(this));
    }

    DeviceKind<HotGlassState> hotKind() {
        return hotKind;
    }

    DeviceKind<BasinState> basinKind() {
        return basinKind;
    }

    public static boolean isCooling(BlockStateRef state) {
        return state.id().equals(HOT) || state.id().equals(BASIN);
    }

    static BlockStateRef hotState(boolean flat) {
        return BlockStateRef.of(HOT).with(FLAT, Boolean.toString(flat));
    }

    // ---- pouring ---------------------------------------------------------------------------------------------------------

    /** TFC {@code GlassBasinBlock.isValid}: air with basin blocks on every side but the top. */
    public boolean isBasin(Block center) {
        if (!center.getType().isAir()) {
            return false;
        }
        for (BlockFace f : List.of(BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST)) {
            if (!s.basin().test(center.getRelative(f))) {
                return false;
            }
        }
        return true;
    }

    /** TFC {@code useOn}: a pouring table with air above it. */
    public boolean isTable(Block clicked) {
        return s.table().test(clicked) && clicked.getRelative(BlockFace.UP).getType().isAir();
    }

    /** Fills the basin at {@code center}; {@code result} is the block it becomes. False when the block was not placed. */
    public boolean pourBasin(Block center, String result) {
        if (!s.blocks().place(center, BlockStateRef.of(BASIN), true)) {
            return false;
        }
        s.devices().edit(center, basinKind, (r, now) -> r.withState(BasinState.poured(result, now)));
        evaluate(center);
        return true;
    }

    /** Puts a blob of hot glass at {@code above} (over the table). False when the block was not placed. */
    public boolean pourTable(Block above, String result) {
        if (!s.blocks().place(above, hotState(false), true)) {
            return false;
        }
        s.devices().edit(above, hotKind, (r, now) -> r.withState(HotGlassState.poured(result, now)));
        evaluate(above);
        return true;
    }

    // ---- cooling ---------------------------------------------------------------------------------------------------------

    /** Hands {@code block} to {@link #evaluate} on its region thread, after the current callback. */
    void later(Block block) {
        s.scheduler().region(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, () -> evaluate(block));
    }

    private void laterAt(Block block, long due, long now) {
        // the calendar may stand still while the server runs: never poll faster than every second tick
        long delay = Math.max(2, due - now);
        s.scheduler().regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, delay, () -> {
            if (block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                evaluate(block);
            }
        });
    }

    /** Does what is due at {@code block} now, draws it and schedules the next look. Region thread; idempotent. */
    public void evaluate(Block block) {
        Optional<BlockStateRef> state = s.blocks().stateAt(block);
        if (state.isEmpty() || !isCooling(state.get())) {
            hot.remove(Key.of(block));
            return;
        }
        if (state.get().id().equals(BASIN)) {
            evaluateBasin(block);
        } else {
            evaluateHot(block);
        }
    }

    private void evaluateBasin(Block block) {
        long now = s.now().getAsLong();
        Optional<BasinState> read = s.devices().edit(block, basinKind, (r, t) -> r.withState(r.state().stamped(now)))
            .map(DeviceRecord::state);
        if (read.isEmpty()) {
            return;
        }
        BasinState state = read.get();
        if (state.settled(now)) {
            settle(block, state.result());
            return;
        }
        hot.add(Key.of(block));
        s.effects().show(block, state, now);
        if (state.poured()) {
            laterAt(block, state.dueTick(), now);
        }
    }

    private void evaluateHot(Block block) {
        if (!s.sturdy().test(block)) {
            s.blocks().remove(block);
            return;
        }
        long now = s.now().getAsLong();
        Optional<HotGlassState> read = s.devices().edit(block, hotKind, (r, t) -> r.withState(r.state().stamped(now)))
            .map(DeviceRecord::state);
        if (read.isEmpty()) {
            return;
        }
        HotGlassState state = read.get();
        switch (state.step(now)) {
            case NOTHING -> {
                hot.add(Key.of(block));
                s.effects().show(block, state, now);
                if (state.flat() && now < state.visibleTick()) {
                    laterAt(block, state.visibleTick(), now);
                } else {
                    laterAt(block, state.dueTick(), now);
                }
            }
            case BREAK -> {
                s.blocks().remove(block);
                s.effects().broke(block);
            }
            case SPREAD -> spread(block, state);
            case SETTLE -> settle(block, state.result());
        }
    }

    /** TFC {@code doFloodFill}. Every block is set first and looked at after, so a late spread does not fill cooled blocks. */
    private void spread(Block center, HotGlassState state) {
        World world = center.getWorld();
        BlockPos origin = new BlockPos(center.getX(), center.getY(), center.getZ());
        List<GlassSpread.Cell> cells = GlassSpread.fill(origin, p -> fillable(world, p));
        for (GlassSpread.Cell cell : cells) {
            Block b = world.getBlockAt(cell.pos().x(), cell.pos().y(), cell.pos().z());
            if (cell.pos().equals(origin)) {
                s.writer().accept(b, hotState(true));
            } else {
                s.blocks().place(b, hotState(true), true);
            }
            s.devices().edit(b, hotKind, (r, t) -> r.withState(state.spread(cell.cost())));
        }
        for (GlassSpread.Cell cell : cells) {
            evaluate(world.getBlockAt(cell.pos().x(), cell.pos().y(), cell.pos().z()));
        }
    }

    /** TFC {@code canFloodFillAt}. */
    private boolean fillable(World world, BlockPos p) {
        return world.isChunkLoaded(p.chunkX(), p.chunkZ()) && s.scheduler().isOwner(world, p.chunkX(), p.chunkZ())
            && world.getBlockAt(p.x(), p.y(), p.z()).getType().isAir() && s.table().test(world.getBlockAt(p.x(), p.y() - 1, p.z()));
    }

    private void settle(Block block, String result) {
        s.effects().hide(block);
        hot.remove(Key.of(block));
        s.blocks().remove(block); // the device record goes with it
        Material vanilla = result.startsWith("minecraft:") ? Material.matchMaterial(result) : null;
        if (vanilla != null && vanilla.isBlock()) {
            block.setType(vanilla, true);
        } else if (!result.isEmpty()) {
            s.blocks().place(block, BlockStateRef.of(result), true);
        } // TFC: a result that is no block leaves air
        s.effects().settled(block);
    }

    boolean isPaddle(ItemStack stack) {
        return s.paddle().test(stack);
    }

    /** TFC {@code HotPouredGlassBlock.useItemOn} with a paddle: the record after it, empty for glass that is flat already. */
    Optional<HotGlassState> flatten(Block block, HotGlassState state) {
        if (state.flat()) {
            return Optional.empty();
        }
        later(block);
        return Optional.of(state.flatten(s.now().getAsLong()));
    }

    /** The block went (broken, cooled, replaced): nothing drops (TFC {@code noLootTable}). */
    void removed(Block block) {
        hot.remove(Key.of(block));
        s.effects().hide(block);
    }

    // ---- hot floor -------------------------------------------------------------------------------------------------------

    /** Forgets the blocks of an unloading chunk. */
    public void untrackChunk(World world, int chunkX, int chunkZ) {
        UUID id = world.getUID();
        hot.removeIf(k -> k.world().equals(id) && (k.x() >> 4) == chunkX && (k.z() >> 4) == chunkZ);
    }

    boolean tracked(Block block) {
        return hot.contains(Key.of(block));
    }

    /** Hands every hot block to its region thread for {@link #burn}. Global thread, every {@value #HURT_PERIOD} ticks. */
    public void burnAll() {
        for (Key k : hot) {
            World world = Bukkit.getWorld(k.world());
            if (world != null) {
                s.scheduler().region(world, k.x() >> 4, k.z() >> 4, () -> burn(world, k));
            }
        }
    }

    private void burn(World world, Key k) {
        if (!hot.contains(k) || !world.isChunkLoaded(k.x() >> 4, k.z() >> 4)) {
            return;
        }
        BoundingBox box = new BoundingBox(k.x(), k.y(), k.z(), k.x() + 1, k.y() + 1, k.z() + 1);
        for (Entity e : world.getNearbyEntities(box, LivingEntity.class::isInstance)) {
            if (stands(e, k)) {
                s.burn().accept((LivingEntity) e);
            }
        }
    }

    /** TFC {@code stepOn}: a living entity on the ground of this block; players in creative or spectator take nothing. */
    @SuppressWarnings("deprecation") // a player's own report of the ground, as vanilla's stepOn uses
    private static boolean stands(Entity e, Key k) {
        if (!e.isOnGround() || e.isInvulnerable() || e.getLocation().getBlockX() != k.x() || e.getLocation().getBlockY() != k.y()
                || e.getLocation().getBlockZ() != k.z()) {
            return false;
        }
        return !(e instanceof Player p) || (p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR);
    }
}
