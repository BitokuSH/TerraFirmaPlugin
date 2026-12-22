/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ThatchBedBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blockentities/ThatchBedBlockEntity.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/util/InteractionManager.java @ c3b4d9536 (THATCH_BED_HIDES)
 */
package dev.tfp.paper.bed;

import dev.tfp.paper.integration.CustomItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * TFC's look over the vanilla bed: one persistent item display per half, drawing TFC's {@code thatch_bed_head/foot}
 * model slightly larger than the vanilla bed so that it is hidden. Region thread of the bed.
 */
class BedDisplays {
    static final NamespacedKey MARKER = new NamespacedKey("tfp", "thatch_bed");
    static final String HEAD_ITEM = "tfp:render/thatch_bed_head";
    static final String FOOT_ITEM = "tfp:render/thatch_bed_foot";
    /** Covers the white bed (which also ends at 9/16) without z-fighting. */
    static final float SCALE = 1.004f;

    private final CustomItems items;

    BedDisplays(CustomItems items) {
        this.items = Objects.requireNonNull(items, "items");
    }

    /** TFC's blockstate {@code y} turn of one half; {@code facing} is from the foot to the head. */
    static int turn(boolean head, BlockFace facing) {
        int north = switch (facing) {
            case NORTH -> 0;
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> throw new IllegalArgumentException("horizontal facing expected: " + facing);
        };
        // the foot model is drawn for north, the head model for south
        return head ? (north + 180) % 360 : north;
    }

    void show(Block head, Block foot, BlockFace facing) {
        hide(head);
        hide(foot);
        spawn(head, HEAD_ITEM, turn(true, facing));
        spawn(foot, FOOT_ITEM, turn(false, facing));
    }

    private void spawn(Block block, String item, int turn) {
        items.create(item, 1).ifPresent(stack -> block.getWorld().spawn(
            block.getLocation().add(0.5, 0.5, 0.5), ItemDisplay.class, d -> {
                d.setItemStack(stack);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                // item displays draw turned by 180 degrees, so the blockstate turn y becomes 180 - y (as for CE renderers)
                Quaternionf rotation = new Quaternionf().rotateY((float) Math.toRadians(180 - turn));
                d.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(SCALE, SCALE, SCALE),
                    new Quaternionf()));
                d.setPersistent(true);
                d.getPersistentDataContainer().set(MARKER, PersistentDataType.STRING, marker(block));
            }));
    }

    void hide(Block block) {
        find(block).forEach(Entity::remove);
    }

    private static List<ItemDisplay> find(Block block) {
        String key = marker(block);
        List<ItemDisplay> out = new ArrayList<>();
        for (Entity e : block.getWorld().getNearbyEntities(BoundingBox.of(block).expand(0.5), ItemDisplay.class::isInstance)) {
            if (key.equals(e.getPersistentDataContainer().get(MARKER, PersistentDataType.STRING))) {
                out.add((ItemDisplay) e);
            }
        }
        return out;
    }

    static String marker(Block block) {
        return block.getX() + "," + block.getY() + "," + block.getZ();
    }
}
