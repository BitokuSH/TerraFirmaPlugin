/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/RopeItem.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/AbstractRopeBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/GroundedRopeBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/HangingRopeBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/RopeAnchorBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/MetalRopeAnchorBlock.java @ c3b4d9536
 */
package dev.tfp.paper.rope;

import dev.tfp.core.rope.RopeCell;
import dev.tfp.core.rope.RopeRules;
import dev.tfp.core.rope.RopeWorld;
import dev.tfp.core.world.BlockPos;
import dev.tfp.core.world.Direction;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.pipeline.AsyncDecisionPipeline;
import dev.tfp.paper.pipeline.BlockAccess;
import dev.tfp.paper.pipeline.BlockChange;
import dev.tfp.paper.pipeline.CommitBudget;
import dev.tfp.paper.pipeline.NeighbourSnapshot;
import dev.tfp.paper.pipeline.RegionExecutor;
import dev.tfp.paper.rope.RopeStates.Sight;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Ropes in the world over the core {@link RopeRules}. A throw and the survival of a rope are decided on the CPU pool from a
 * snapshot and applied, re-validated, on the owning region; a recall reads two blocks per rope and runs on the region.
 */
final class RopeService {
    private static final RopeCell REMOVED = RopeCell.AIR;

    private final CustomBlocks blocks;
    private final CustomItems items;
    private final Scheduler scheduler;
    private final Function<World, RegionExecutor> regions;
    private final CommitBudget budget;
    private final Function<Block, RopeCell> plain;
    private final BiConsumer<Block, BlockStateRef> drop;
    private final Map<UUID, AsyncDecisionPipeline<Sight, NeighbourSnapshot<Sight>>> updates = new ConcurrentHashMap<>();

    /**
     * @param plain the cell of a block that is no rope ({@link RopeStates#plain})
     * @param drop drops the loot of a rope block of that state at the block
     */
    RopeService(CustomBlocks blocks, CustomItems items, Scheduler scheduler, Function<World, RegionExecutor> regions,
            CommitBudget budget, Function<Block, RopeCell> plain, BiConsumer<Block, BlockStateRef> drop) {
        this.blocks = blocks;
        this.items = items;
        this.scheduler = scheduler;
        this.regions = regions;
        this.budget = budget;
        this.plain = plain;
        this.drop = drop;
    }

    Sight read(Block block) {
        return RopeStates.read(block, blocks, plain);
    }

    Optional<RopeCell> rope(Block block) {
        return blocks.stateAt(block).flatMap(RopeStates::cell);
    }

    /** Null where the block is outside the world, not loaded or owned by another region. */
    private Sight readOwned(World world, BlockPos pos) {
        if (pos.y() < world.getMinHeight() || pos.y() >= world.getMaxHeight()
                || !scheduler.isOwner(world, pos.chunkX(), pos.chunkZ()) || !world.isChunkLoaded(pos.chunkX(), pos.chunkZ())) {
            return null;
        }
        return read(world.getBlockAt(pos.x(), pos.y(), pos.z()));
    }

    /** The live world of the rules; {@code unknown} where it cannot be read. Region thread. */
    private RopeWorld live(World world, RopeCell unknown) {
        return (x, y, z) -> {
            Sight s = readOwned(world, new BlockPos(x, y, z));
            return s == null ? unknown : s.cell();
        };
    }

    private static BlockPos pos(Block block) {
        return new BlockPos(block.getX(), block.getY(), block.getZ());
    }

    /** Whether the block under {@code block} has a sturdy top (a rock spike needs it to take a rope). */
    boolean sturdyBelow(Block block) {
        return plain.apply(block.getRelative(org.bukkit.block.BlockFace.DOWN)).sturdyTop();
    }

    // ---- throw and recall ----

    /** {@code RopeItem.placeRopes} from the bare anchor at {@code anchor}. The player's thread, near the anchor. */
    void throwRope(Player player, EquipmentSlot hand, Block anchor, Direction dir) {
        World world = anchor.getWorld();
        Location at = anchor.getLocation().toCenterLocation();
        play(at, Sound.ENTITY_FISHING_BOBBER_THROW, 1f + ThreadLocalRandom.current().nextFloat(),
            1f + ThreadLocalRandom.current().nextFloat());
        int count = player.getInventory().getItem(hand).getAmount();
        BlockPos origin = pos(anchor);
        ThrowSnapshot snapshot = ThrowSnapshot.capture(origin, dir, count, p -> {
            Sight s = readOwned(world, p);
            return s == null ? null : s.cell();
        });
        scheduler.cpu(() -> {
            RopeRules.Throw thrown = RopeRules.throwRope(snapshot::get, origin.x(), origin.y(), origin.z(), dir, count, true);
            scheduler.entity(player, () -> apply(player, hand, anchor, thrown, snapshot), () -> { });
        });
    }

    /** Places the ropes while the blocks are what the decision saw, and takes one rope item for each. */
    private void apply(Player player, EquipmentSlot hand, Block anchor, RopeRules.Throw thrown, ThrowSnapshot seen) {
        World world = anchor.getWorld();
        BlockPos origin = pos(anchor);
        Sight now = player.getWorld().equals(world) ? readOwned(world, origin) : null;
        if (now == null || now.state() == null || !RopeStates.canTie(now.state())) {
            return;
        }
        ItemStack held = player.getInventory().getItem(hand);
        int available = items.idOf(held).filter(RopeStates.ROPE_ITEM::equals).isPresent() ? held.getAmount() : 0;
        int placed = 0;
        for (RopeRules.Placement rope : thrown.ropes()) {
            Sight there = readOwned(world, new BlockPos(rope.x(), rope.y(), rope.z()));
            if (placed >= available || there == null || !there.cell().equals(seen.get(rope.x(), rope.y(), rope.z()))
                    || !blocks.place(world.getBlockAt(rope.x(), rope.y(), rope.z()), RopeStates.state(rope.cell()), true)) {
                break;
            }
            placed++;
        }
        // TFC sets has_rope and corrects it a tick later when no rope could be placed
        if (RopeStates.isSpikeTip(now.state())) {
            if (placed > 0) { // a spike only becomes an anchor with a rope on it
                blocks.place(anchor, RopeStates.anchorFor(now.state(), thrown.anchorFacing()), false);
            }
        } else {
            blocks.place(anchor, now.state().with("facing", thrown.anchorFacing().name().toLowerCase(java.util.Locale.ROOT))
                .with(RopeStates.HAS_ROPE, Boolean.toString(placed > 0)), false);
        }
        if (placed > 0 && player.getGameMode() != GameMode.CREATIVE) {
            held.setAmount(held.getAmount() - placed);
            player.getInventory().setItem(hand, held.getAmount() <= 0 ? null : held);
        }
    }

    /** {@code RopeAnchorBlock.removeRope}: takes the rope in, far end first, and gives it to the player. Region thread. */
    void recall(Player player, Block anchor, BlockStateRef state) {
        World world = anchor.getWorld();
        Direction facing = RopeStates.cell(state).orElseThrow().facing();
        List<int[]> ropes = RopeRules.recall(live(world, RopeCell.SOLID), anchor.getX(), anchor.getY(), anchor.getZ(), facing);
        int taken = 0;
        for (int[] p : ropes.reversed()) {
            Block block = world.getBlockAt(p[0], p[1], p[2]);
            if (blocks.stateAt(block).map(BlockStateRef::id).filter(RopeStates::isAnchor).isPresent()) {
                continue; // an anchor that happens to stand in the line is not rope
            }
            clear(block, false);
            taken++;
        }
        blocks.place(anchor, RopeStates.isRockAnchor(state.id()) ? RopeStates.spikeFor(state)
            : state.with(RopeStates.HAS_ROPE, "false"), false);
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        while (taken > 0) {
            int n = Math.min(taken, 64);
            taken -= n;
            items.create(RopeStates.ROPE_ITEM, n).ifPresent(stack -> player.getInventory().addItem(stack).values()
                .forEach(rest -> world.dropItemNaturally(player.getLocation(), rest)));
        }
    }

    // ---- survival ----

    /** Whether an anchor can stand at {@code block}. Region thread. */
    boolean anchorSurvives(Block block) {
        return RopeRules.anchorCanSurvive(live(block.getWorld(), RopeCell.AIR), block.getX(), block.getY(), block.getZ());
    }

    /** A block next to {@code block} changed: decide a rope or anchor there again. Region thread. */
    void changed(Block block) {
        if (rope(block).isPresent()) {
            updates(block.getWorld()).submit(pos(block));
        }
    }

    /**
     * {@code onRemove} of the rope {@code cell} that was at {@code block}: the rope hanging from it breaks at once, every rope
     * around it (attached ones may be diagonal, which no block update reaches) is decided again. Region thread.
     */
    void removed(Block block, RopeCell cell) {
        World world = block.getWorld();
        RopeWorld live = live(world, RopeCell.SOLID);
        RopeRules.Placement below = switch (cell.kind()) {
            case ANCHOR -> RopeRules.ropeAfterAnchorRemoved(live, block.getX(), block.getY(), block.getZ(), cell.facing());
            case GROUNDED -> RopeRules.ropeAfterGroundedRemoved(live, block.getX(), block.getY(), block.getZ(), cell.facing());
            default -> null;
        };
        if (below != null) {
            destroy(world.getBlockAt(below.x(), below.y(), below.z()));
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Block near = block.getRelative(dx, dy, dz);
                    int cx = near.getX() >> 4;
                    int cz = near.getZ() >> 4;
                    if (scheduler.isOwner(world, cx, cz)) {
                        changed(near);
                    } else {
                        scheduler.region(world, cx, cz, () -> changed(near));
                    }
                }
            }
        }
    }

    /** {@code level.destroyBlock(pos, true)} of a rope or anchor, with what depends on it. Region thread. */
    private void destroy(Block block) {
        rope(block).ifPresent(cell -> {
            clear(block, true);
            removed(block, cell);
        });
    }

    private void clear(Block block, boolean drops) {
        BlockStateRef state = blocks.stateAt(block).orElseThrow();
        if (drops) {
            drop.accept(block, state);
        }
        play(block.getLocation().toCenterLocation(),
            state.id().equals(RopeStates.STEEL_ANCHOR) ? Sound.BLOCK_METAL_BREAK
                : RopeStates.isRockAnchor(state.id()) ? Sound.BLOCK_STONE_BREAK : Sound.BLOCK_WOOL_BREAK, 1f, 0.8f);
        blocks.remove(block);
        Material left = RopeStates.wet(state) ? Material.WATER : Material.AIR;
        if (block.getType() != left) {
            block.setType(left, true);
        }
    }

    private AsyncDecisionPipeline<Sight, NeighbourSnapshot<Sight>> updates(World world) {
        return updates.computeIfAbsent(world.getUID(), id -> AsyncDecisionPipeline.neighbourhood("rope/" + world.getName(),
            regions.apply(world), new BlockAccess<Sight>() {
                @Override
                public Sight read(BlockPos pos) {
                    if (!world.isChunkLoaded(pos.chunkX(), pos.chunkZ())) {
                        return null;
                    }
                    return pos.y() < world.getMinHeight() || pos.y() >= world.getMaxHeight() ? new Sight(null, RopeCell.AIR)
                        : RopeService.this.read(world.getBlockAt(pos.x(), pos.y(), pos.z()));
                }

                @Override
                public void write(BlockPos pos, Sight next) {
                    Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
                    if (next.state() == null) {
                        destroy(block);
                    } else {
                        blocks.place(block, next.state(), false);
                    }
                }
            }, scheduler.cpuExecutor(), budget, 1, NeighbourSnapshot.Shape.CUBE, RopeService::decide));
    }

    /** {@code updateShape} of a rope or anchor: broken, {@code has_rope} corrected, or nothing. Pure; worker thread. */
    static List<BlockChange<Sight>> decide(NeighbourSnapshot<Sight> snap) {
        BlockPos c = snap.center();
        Sight centre = snap.at(c);
        if (centre == null || !centre.cell().isRope()) {
            return List.of();
        }
        boolean[] unknown = new boolean[1];
        RopeWorld w = (x, y, z) -> {
            Sight s = snap.at(new BlockPos(x, y, z));
            unknown[0] |= s == null;
            return s == null ? RopeCell.SOLID : s.cell();
        };
        boolean survives = RopeRules.canSurvive(w, c.x(), c.y(), c.z(), centre.cell());
        Sight next = null;
        if (!survives) {
            next = new Sight(null, REMOVED);
        } else if (centre.cell().kind() == RopeCell.Kind.ANCHOR) {
            boolean roped = RopeRules.anchorHasRope(w, c.x(), c.y(), c.z(), centre.cell().facing());
            if (!RopeStates.isRockAnchor(centre.state().id()) && roped != RopeStates.hasRope(centre.state())) {
                next = new Sight(centre.state().with(RopeStates.HAS_ROPE, Boolean.toString(roped)), centre.cell());
            }
        }
        // a neighbour in an unloaded chunk may be the rope's support: keep the rope
        return next == null || unknown[0] ? List.of() : List.of(new BlockChange<>(c, centre, next, snap.capturedNanos()));
    }

    static void play(Location at, Sound sound, float volume, float pitch) {
        at.getWorld().playSound(at, sound, SoundCategory.BLOCKS, volume, pitch);
    }
}
