/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCStandingSignBlock.java @ c3b4d9536 (canSurvive),
 *       src/main/java/net/dries007/tfc/common/blocks/wood/{TFCCeilingHangingSignBlock,TFCWallHangingSignBlock}.java @ c3b4d9536
 *       (vanilla canSurvive and canPlace, inherited)
 */
package dev.tfp.paper.sign;

import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignPlacement;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.Optional;
import java.util.function.BiConsumer;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * PAR-DECO-28: what holds a sign. A standing sign needs a solid block or a standing sign below, a ceiling hanging sign the
 * centre of the face above or a hanging sign; both fall when it goes. A wall hanging sign needs one end of its beam against a
 * full face or a wall hanging sign on the same axis when it is placed, and stays afterwards (vanilla's {@code canPlace}; it has
 * no {@code canSurvive}). The wall sign keeps CraftEngine's {@code directional_attached_block}.
 *
 * <p>A changed neighbour only asks for a check, which runs in a later task of the block's region; it reads one block of the
 * same chunk.
 */
final class SignSupport implements Listener {
    /** The faces of the blocks around a sign (a seam for tests: MockBukkit has no shapes). */
    interface Faces {
        boolean solid(Block block);

        boolean sturdy(Block block, BlockFace face, BlockSupport support);

        Faces WORLD = new Faces() {
            @Override
            public boolean solid(Block block) {
                return block.isSolid();
            }

            @Override
            public boolean sturdy(Block block, BlockFace face, BlockSupport support) {
                return block.getBlockData().isFaceSturdy(face, support);
            }
        };
    }

    private final CustomBlocks blocks;
    private final Scheduler scheduler;
    private final Faces faces;
    private final BiConsumer<Block, BlockStateRef> drop;

    /** @param drop drops the item of the sign that was just removed from the block */
    SignSupport(CustomBlocks blocks, Scheduler scheduler, Faces faces, BiConsumer<Block, BlockStateRef> drop) {
        this.blocks = blocks;
        this.scheduler = scheduler;
        this.faces = faces;
        this.drop = drop;
    }

    private Optional<SignKind> kind(Block block) {
        return blocks.stateAt(block).flatMap(state -> SignKind.of(state.id()));
    }

    /** Whether the standing or ceiling hanging sign at {@code block} is held (other kinds: always true). */
    private boolean held(Block block, SignKind kind) {
        return switch (kind) {
            case STANDING -> {
                Block below = block.getRelative(BlockFace.DOWN);
                yield faces.solid(below) || kind(below).filter(k -> k == SignKind.STANDING).isPresent();
            }
            case HANGING -> {
                Block above = block.getRelative(BlockFace.UP);
                yield faces.sturdy(above, BlockFace.DOWN, BlockSupport.CENTER) || kind(above).filter(SignKind::hanging).isPresent();
            }
            default -> true;
        };
    }

    /** {@code WallHangingSignBlock.canPlace} for a beam along {@code axis}. */
    private boolean beamHeld(Block block, String axis) {
        return axis.equals("x") ? attaches(block, BlockFace.EAST) || attaches(block, BlockFace.WEST)
            : attaches(block, BlockFace.SOUTH) || attaches(block, BlockFace.NORTH);
    }

    private boolean attaches(Block block, BlockFace side) {
        Block beside = block.getRelative(side);
        if (!scheduler.isOwner(beside.getWorld(), beside.getX() >> 4, beside.getZ() >> 4)) {
            return false;
        }
        String neighbour = blocks.stateAt(beside).filter(s -> SignKind.of(s.id()).filter(k -> k == SignKind.WALL_HANGING).isPresent())
            .map(s -> s.properties().get("facing")).orElse(null);
        return SignPlacement.attaches(neighbour == null && faces.sturdy(beside, side.getOppositeFace(), BlockSupport.FULL),
            neighbour, side.getModX() != 0 ? "north" : "east");
    }

    /** The axis of the face a block was placed against, or null (placed into a replaceable block, or against a floor). */
    static String clickedAxis(Block placed, Block against) {
        BlockFace face = against.getFace(placed);
        if (face == null || face == BlockFace.SELF || face.getModY() != 0) {
            return null;
        }
        return face.getModX() != 0 ? "x" : "z";
    }

    /** The axis of the beam of a wall hanging sign placed here, or null when neither has a hold. */
    String beamAxis(Block placed, Block against, float yaw) {
        String clicked = clickedAxis(placed, against);
        if (clicked != null) {
            return beamHeld(placed, clicked) ? clicked : null;
        }
        String along = SignPlacement.axis(SignPlacement.horizontal(yaw));
        String across = along.equals("x") ? "z" : "x";
        if (beamHeld(placed, across)) {
            return across;
        }
        return beamHeld(placed, along) ? along : null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        Optional<SignKind> kind = kind(placed);
        if (kind.isEmpty()) {
            return;
        }
        boolean ok = kind.get() == SignKind.WALL_HANGING
            ? beamAxis(placed, event.getBlockAgainst(), event.getPlayer().getLocation().getYaw()) != null
            : held(placed, kind.get());
        if (!ok) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent event) {
        request(event.getBlock());
    }

    /** A broken hitbox-only block sends no update to its neighbours. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        requestAround(event.getBlock());
    }

    private void requestAround(Block block) {
        request(block.getRelative(BlockFace.UP));
        request(block.getRelative(BlockFace.DOWN));
    }

    private void request(Block block) {
        if (kind(block).filter(k -> k == SignKind.STANDING || k == SignKind.HANGING).isPresent()) {
            scheduler.regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, 1, () -> check(block));
        }
    }

    /** Region thread. */
    void check(Block block) {
        Optional<BlockStateRef> state = blocks.stateAt(block);
        Optional<SignKind> kind = state.flatMap(s -> SignKind.of(s.id()));
        if (kind.isEmpty() || held(block, kind.get())) {
            return;
        }
        blocks.remove(block);
        block.setType("true".equals(state.get().properties().get("waterlogged")) ? Material.WATER : Material.AIR, true);
        drop.accept(block, state.get());
        requestAround(block);
    }
}
