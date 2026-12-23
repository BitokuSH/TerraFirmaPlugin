/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/RopeItem.java @ c3b4d9536
 */
package dev.tfp.paper.rope;

import dev.tfp.core.rope.RopeCell;
import dev.tfp.core.rope.RopeRules;
import dev.tfp.core.world.BlockPos;
import dev.tfp.core.world.Direction;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * The snapshot a throw is decided on: only the blocks the rope can touch, read once on the owner thread. The rope follows the
 * terrain, so each column is read from one block above the height the rope enters it down to the first block that stops it,
 * and the next column is entered on top of that block: about two reads per rope instead of the whole triangle below the anchor.
 */
final class ThrowSnapshot {
    private final Map<BlockPos, RopeCell> cells = new HashMap<>();

    private ThrowSnapshot() {
    }

    /**
     * @param read the live cell, or null where the position is not loaded or owned by another region
     * @param count the ropes to throw
     */
    static ThrowSnapshot capture(BlockPos origin, Direction dir, int count, Function<BlockPos, RopeCell> read) {
        ThrowSnapshot s = new ThrowSnapshot();
        for (int dy = -1; dy <= 1; dy++) {
            s.add(origin.offset(0, dy, 0), read);
        }
        int entry = origin.y();
        int left = count;
        for (int i = 1; i <= count && left > 0; i++) {
            int x = origin.x() + dir.dx() * i;
            int z = origin.z() + dir.dz() * i;
            s.add(new BlockPos(x, entry + 1, z), read);
            if (!passable(s.add(new BlockPos(x, entry, z), read))) {
                break;
            }
            int y = entry - 1;
            while (entry - y <= left + 1 && passable(s.add(new BlockPos(x, y, z), read))) {
                y--;
            }
            left -= Math.max(1, entry - 1 - y); // one rope along flat ground, one per block of a drop
            entry = y + 1;
        }
        return s;
    }

    private static boolean passable(RopeCell cell) {
        return cell != null && RopeRules.canRopeReplace(cell);
    }

    private RopeCell add(BlockPos pos, Function<BlockPos, RopeCell> read) {
        RopeCell c = read.apply(pos);
        if (c != null) {
            cells.put(pos, c);
        }
        return c;
    }

    /** The cell, solid where nothing was read: a rope never goes where the snapshot does not know the block. */
    RopeCell get(int x, int y, int z) {
        return cells.getOrDefault(new BlockPos(x, y, z), RopeCell.SOLID);
    }
}
