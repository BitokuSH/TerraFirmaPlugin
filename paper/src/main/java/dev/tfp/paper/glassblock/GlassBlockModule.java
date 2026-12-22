/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/TFCTags.java @ c3b4d9536 (GLASS_POURING_TABLE, GLASS_BASIN_BLOCKS)
 */
package dev.tfp.paper.glassblock;

import dev.tfp.core.catchup.LazyBlockIndex;
import dev.tfp.core.glass.GlassRecipes;
import dev.tfp.core.world.BlockPos;
import dev.tfp.paper.catchup.CatchUpModule;
import dev.tfp.paper.catchup.CatchUpService;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.heat.ItemHeatHooks;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.scheduler.Scheduler;
import dev.tfp.paper.tags.Tags;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;

/**
 * PAR-PROC-17: pouring glass into basins and onto pouring tables. Registers the two cooling blocks as device kinds, the pour
 * click and the hot floor. Needs the device, tags, heat and catch-up modules before it. The settled poured glass is a plain
 * CraftEngine block (datagen {@code GlassBlocks}).
 */
public final class GlassBlockModule implements FeatureModule {
    public static final String ID = "glassblock";
    /** TFC {@code TFCTags.Blocks}. */
    static final String POURING_TABLE = "tfc:glass_pouring_table";
    static final String BASIN_BLOCKS = "tfc:glass_basin_blocks";
    static final String SOLID_TOP_FACE = "tfc:solid_top_face";
    static final String PADDLE = "tfp:paddle";
    /** TFC {@code hotFloor} damage. */
    static final double BURN = 1.0;

    private volatile Scheduler.TaskHandle task;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        Tags tags = context.services().require(Tags.class);
        ItemHeatHooks heat = context.services().require(ItemHeatHooks.class);
        DeviceService devices = context.services().require(DeviceService.class);
        CustomBlocks blocks = context.integrations().customBlocks();
        Scheduler scheduler = context.scheduler();
        CoolingGlass glass = new CoolingGlass(new CoolingGlass.Services(blocks, devices,
            (block, state) -> context.integrations().blockVisuals().blockData(state).ifPresent(d -> block.setBlockData(d, false)),
            b -> tags.is(b, POURING_TABLE), b -> tags.is(b, BASIN_BLOCKS), b -> sturdy(b, tags),
            stack -> tags.itemId(stack).filter(PADDLE::equals).isPresent(), () -> context.clock().get().playerTicks(), scheduler,
            new PaperGlassEffects(scheduler), e -> e.damage(BURN, DamageSource.builder(DamageType.HOT_FLOOR).build())));
        context.listen(new PourListener(glass, new PourListener.Services(stack -> tags.itemId(stack).orElse(""), heat::temperature,
            id -> context.integrations().customItems().create(id, 1).orElse(null), GlassRecipes.ALL,
            () -> ThreadLocalRandom.current().nextDouble(), context.messages(), scheduler)));
        Optional<CatchUpService> catchUp = context.services().get(CatchUpService.class);
        blocks.onChunkLoad(chunk -> catchUp.ifPresent(c -> chunkLoaded(chunk, c, blocks, glass)));
        blocks.onChunkUnload(chunk -> glass.untrackChunk(chunk.getWorld(), chunk.getX(), chunk.getZ()));
        task = scheduler.globalRepeating(CoolingGlass.HURT_PERIOD, CoolingGlass.HURT_PERIOD, glass::burnAll);
    }

    @Override
    public void disable() {
        Scheduler.TaskHandle t = task;
        task = null;
        if (t != null) {
            t.cancel();
        }
    }

    /** TFC {@code BottomSupportedDeviceBlock.canSurvive}. */
    static boolean sturdy(Block at, Tags tags) {
        Block below = at.getRelative(BlockFace.DOWN);
        return below.getBlockData().isFaceSturdy(BlockFace.UP, BlockSupport.FULL) || tags.is(below, SOLID_TOP_FACE);
    }

    /** The cooling glass of a loaded chunk is brought up to date and drawn again. */
    static void chunkLoaded(Chunk chunk, CatchUpService catchUp, CustomBlocks blocks, CoolingGlass glass) {
        Optional<LazyBlockIndex> index = catchUp.index(chunk);
        if (index.isEmpty()) {
            return;
        }
        World world = chunk.getWorld();
        for (Map.Entry<BlockPos, String> e : index.get().entries().entrySet()) {
            if (!CatchUpModule.DEVICE_KIND.equals(e.getValue())) {
                continue;
            }
            Block block = world.getBlockAt(e.getKey().x(), e.getKey().y(), e.getKey().z());
            if (blocks.stateAt(block).filter(CoolingGlass::isCooling).isPresent()) {
                glass.later(block);
            }
        }
    }
}
