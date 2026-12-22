/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/HotPouredGlassBlockEntity.java @ c3b4d9536 (doFloodFill)
 */
package dev.tfp.core.glassblock;

import dev.tfp.core.world.BlockPos;
import dev.tfp.core.world.Direction;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.function.Predicate;

/**
 * How flattened glass spreads over the pouring table: TFC's flood fill over the horizontal neighbours, nearest first, at most
 * {@value #MAX_BLOCKS} blocks with the centre. Pure.
 *
 * <p>TFC sorts by path cost, then by distance to the centre; blocks equal in both come in the order of its hash map. Here they
 * keep the order the fill found them (north, east, south, west), so the result is deterministic (ledger).
 */
public final class GlassSpread {
    /** TFC {@code flattenFirstBlock}: {@code capacity = 15}. */
    public static final int CAPACITY = 15;
    /** TFC {@code limit(16)}. */
    public static final int MAX_BLOCKS = 16;
    private static final List<Direction> HORIZONTAL = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    /** One block of the spread glass and its path length from the centre. */
    public record Cell(BlockPos pos, int cost) {
    }

    private GlassSpread() {
    }

    /**
     * @param fillable TFC {@code canFloodFillAt}: the block is air and the one below is a pouring table
     * @return the blocks that become flat hot glass, the centre first
     */
    public static List<Cell> fill(BlockPos center, Predicate<BlockPos> fillable) {
        Map<BlockPos, Integer> filled = new LinkedHashMap<>();
        Queue<Cell> queue = new ArrayDeque<>();
        filled.put(center, 0);
        queue.add(new Cell(center, 0));
        int maxCost = -1;
        int capacity = CAPACITY;
        while (!queue.isEmpty()) {
            Cell current = queue.remove();
            capacity--;
            if (capacity >= 0 && current.cost() > maxCost) {
                maxCost = current.cost();
            }
            if (capacity <= 0 && current.cost() > maxCost) {
                break;
            }
            for (Direction d : HORIZONTAL) {
                BlockPos next = current.pos().offset(d);
                if (!filled.containsKey(next) && fillable.test(next)) {
                    filled.put(next, current.cost() + 1);
                    queue.add(new Cell(next, current.cost() + 1));
                }
            }
        }
        List<Cell> out = new ArrayList<>();
        filled.forEach((pos, cost) -> out.add(new Cell(pos, cost)));
        out.sort(Comparator.comparingInt(Cell::cost).thenComparingInt(c -> distSqr(c.pos(), center)));
        return List.copyOf(out.subList(0, Math.min(MAX_BLOCKS, out.size())));
    }

    private static int distSqr(BlockPos a, BlockPos b) {
        int dx = a.x() - b.x();
        int dz = a.z() - b.z();
        return dx * dx + dz * dz;
    }
}
