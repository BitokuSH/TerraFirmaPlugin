/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ShelfBlock.java @ c3b4d9536 (updateShape, canSurvive)
 */
package dev.tfp.paper.firebrick;

import dev.tfp.core.chest.ChestSide;
import dev.tfp.core.neighbour.Neighbourhood;
import dev.tfp.core.neighbour.ShapeRule;
import dev.tfp.core.rack.ToolRackRules;
import dev.tfp.core.world.Direction;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.rack.RackSupport;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * TFC {@code ShelfBlock.updateShape} of the fire brick shelf: without a sturdy block on its facing side it becomes air (its
 * items drop with it). Decided async from block ids, as the wood shelves' rule.
 */
public record ShelfSupport(Predicate<String> solid) implements ShapeRule<BlockStateRef> {
    public static final String RULE_ID = "tfp:fire_brick_shelf/support";
    static final BlockStateRef AIR = BlockStateRef.of("minecraft:air");

    public ShelfSupport {
        Objects.requireNonNull(solid, "solid");
    }

    /** Whether a block id carries a shelf: as the wood racks', and no fire brick shelf itself. Any thread. */
    public static boolean solidId(String id) {
        return !FireBrickShelf.ID.equals(id) && RackSupport.solidId(id);
    }

    @Override
    public String id() {
        return RULE_ID;
    }

    @Override
    public Set<String> blockIds() {
        return Set.of(FireBrickShelf.ID);
    }

    @Override
    public boolean appliesTo(BlockStateRef state) {
        return FireBrickShelf.ID.equals(state.id());
    }

    @Override
    public BlockStateRef decide(Neighbourhood<BlockStateRef> n) {
        BlockStateRef centre = n.center();
        if (centre == null || !appliesTo(centre)) {
            return null;
        }
        ChestSide side = ToolRackRules.shelfAttached(ChestSide.of(centre.properties().getOrDefault("facing", "north")));
        Direction d = switch (side) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
        if (!n.known(d)) {
            return null;
        }
        BlockStateRef behind = n.at(d);
        return behind != null && solid.test(behind.id()) ? null : AIR;
    }
}
