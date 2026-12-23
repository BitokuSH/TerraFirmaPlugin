/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ShelfBlock.java @ c3b4d9536 (getStateForPlacement via
 *       Helpers.getSupportedDirectionalStateForPlacement)
 */
package dev.tfp.paper.firebrick;

import dev.tfp.core.chest.ChestSide;
import dev.tfp.core.rack.LookingOrder;
import dev.tfp.core.rack.ToolRackRules;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * PAR-DECO-16: the facing of a placed fire brick shelf, with the rule of the wood shelves (PAR-DECO-05,
 * {@code ToolRackRules.shelfFacing}); nothing is placed when there is nothing to hang on.
 */
public final class ShelfPlacement implements Listener {
    private final CustomBlocks blocks;
    private final Scheduler scheduler;
    private final BiConsumer<Block, BlockStateRef> writer;
    private final BiPredicate<Block, BlockFace> vanillaSturdy;

    public ShelfPlacement(CustomBlocks blocks, Scheduler scheduler, BiConsumer<Block, BlockStateRef> writer,
            BiPredicate<Block, BlockFace> vanillaSturdy) {
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.writer = Objects.requireNonNull(writer, "writer");
        this.vanillaSturdy = Objects.requireNonNull(vanillaSturdy, "vanillaSturdy");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (!blocks.stateAt(block).map(s -> s.id().equals(FireBrickShelf.ID)).orElse(false)) {
            return;
        }
        Player player = event.getPlayer();
        Optional<ChestSide> facing = facing(block, player.getLocation().getYaw(), player.getLocation().getPitch());
        if (facing.isEmpty()) {
            event.setCancelled(true);
            return;
        }
        BlockStateRef next = BlockStateRef.of(FireBrickShelf.ID).with("facing", facing.get().id());
        scheduler.region(block.getLocation(), () -> {
            Optional<BlockStateRef> now = blocks.stateAt(block);
            if (now.isPresent() && now.get().id().equals(next.id()) && !now.get().equals(next)) {
                writer.accept(block, next);
            }
        });
    }

    /** The facing a placement takes, or empty when no side carries the shelf. Region thread. */
    Optional<ChestSide> facing(Block block, float yaw, float pitch) {
        return Optional.ofNullable(ToolRackRules.shelfFacing(LookingOrder.horizontal(yaw, pitch), side -> sturdy(block, side)));
    }

    private boolean sturdy(Block block, ChestSide side) {
        Block n = block.getRelative(side.dx(), 0, side.dz());
        Optional<BlockStateRef> custom = blocks.stateAt(n);
        if (custom.isPresent()) {
            return ShelfSupport.solidId(custom.get().id());
        }
        BlockFace towards = switch (side) {
            case NORTH -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.NORTH;
            case EAST -> BlockFace.WEST;
            case WEST -> BlockFace.EAST;
        };
        return vanillaSturdy.test(n, towards);
    }
}
