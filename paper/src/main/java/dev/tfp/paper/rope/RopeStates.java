/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/AbstractRopeBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/RopeAnchorBlock.java @ c3b4d9536
 */
package dev.tfp.paper.rope;

import dev.tfp.core.rope.RopeCell;
import dev.tfp.core.world.Direction;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;

/** The rope blocks as CraftEngine states and as the {@link RopeCell}s of the core rules. */
final class RopeStates {
    static final String ROPE = "tfp:rope";
    static final String HANGING = "tfp:hanging_rope";
    static final String STEEL_ANCHOR = "tfp:steel_rope_anchor";
    static final String ROPE_ITEM = "tfp:rope";
    static final String HAS_ROPE = "has_rope";
    static final String WATERLOGGED = "waterlogged";
    /** Vanilla blocks that hold water without a {@code waterlogged} property. */
    private static final Set<Material> WATER_PLANTS = Set.of(Material.KELP, Material.KELP_PLANT, Material.SEAGRASS,
        Material.TALL_SEAGRASS, Material.BUBBLE_COLUMN);

    private RopeStates() {
    }

    /** One block: its custom state (null for a vanilla block) and its cell. */
    record Sight(BlockStateRef state, RopeCell cell) {
    }

    /** What the rules need of a block that is no rope: replaceable, fluid and a sturdy top (centre support). Region thread. */
    static RopeCell plain(Block block) {
        BlockData data = block.getBlockData();
        boolean fluid = block.isLiquid() || WATER_PLANTS.contains(block.getType()) || data instanceof Waterlogged w && w.isWaterlogged();
        return new RopeCell(RopeCell.Kind.OTHER, null, false, block.isReplaceable(), fluid,
            data.isFaceSturdy(BlockFace.UP, BlockSupport.CENTER));
    }

    /** Reads a block. Region thread. */
    static Sight read(Block block, CustomBlocks blocks, Function<Block, RopeCell> plain) {
        Optional<BlockStateRef> state = blocks.stateAt(block);
        Optional<RopeCell> rope = state.flatMap(RopeStates::cell);
        return new Sight(state.orElse(null), rope.orElseGet(() -> {
            RopeCell c = plain.apply(block);
            boolean wet = state.map(RopeStates::wet).orElse(false);
            return wet && !c.hasFluid() ? new RopeCell(c.kind(), null, false, c.replaceable(), true, c.sturdyTop()) : c;
        }));
    }

    /** The cell of a rope or anchor state; empty for any other block. */
    static Optional<RopeCell> cell(BlockStateRef state) {
        Map<String, String> p = state.properties();
        return switch (state.id()) {
            case HANGING -> Optional.of(RopeCell.hanging(facing(p)));
            case ROPE -> Optional.of(RopeCell.grounded(facing(p), Boolean.parseBoolean(p.get("ascending"))));
            case STEEL_ANCHOR -> Optional.of(RopeCell.anchor(facing(p)));
            default -> Optional.empty();
        };
    }

    private static Direction facing(Map<String, String> properties) {
        return Direction.valueOf(properties.getOrDefault("facing", "north").toUpperCase(Locale.ROOT));
    }

    /** The state of a thrown rope. */
    static BlockStateRef state(RopeCell rope) {
        String facing = rope.facing().name().toLowerCase(Locale.ROOT);
        return switch (rope.kind()) {
            case HANGING -> BlockStateRef.of(HANGING, Map.of("facing", facing));
            case GROUNDED -> BlockStateRef.of(ROPE, Map.of("facing", facing, "ascending", Boolean.toString(rope.ascending())));
            default -> throw new IllegalArgumentException("not a rope: " + rope);
        };
    }

    static boolean hasRope(BlockStateRef anchor) {
        return Boolean.parseBoolean(anchor.properties().get(HAS_ROPE));
    }

    static boolean wet(BlockStateRef state) {
        String fluid = state.properties().get("fluid");
        return Boolean.parseBoolean(state.properties().get(WATERLOGGED)) || fluid != null && !fluid.equals("empty");
    }

    /** {@code RopeItem.canPlaceRopeOn} for the metal anchor: bare and dry. */
    static boolean canTie(BlockStateRef state) {
        return state.id().equals(STEEL_ANCHOR) && !hasRope(state) && !wet(state);
    }
}
