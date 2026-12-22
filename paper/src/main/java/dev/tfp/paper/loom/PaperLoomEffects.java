/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/LoomBlockEntity.java @ c3b4d9536 (onRightClick, isItemValid,
 * getSlotStackLimit, tick),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCLoomBlock.java @ c3b4d9536 (useItemOn, getStateForPlacement)
 */
package dev.tfp.paper.loom;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.BlockVisuals;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The loom's world effects on Paper (PAR-PROC-06). */
public final class PaperLoomEffects implements LoomEffects {
    private record Key(UUID world, int x, int y, int z) {
        static Key of(Block b) {
            return new Key(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
        }
    }

    /** The cloth display's marker: the loom's position, so the display is found again after a restart and removed with the loom. */
    public static final NamespacedKey MARKER = new NamespacedKey("tfp", "loom_cloth");
    /** TFC's cloth plane (LoomBlockEntityRenderer.drawProduct): x 0.1875 to 0.8125, from y 0.9375 down 0.625, at z 0.75. */
    static final double CLOTH_WIDTH = 0.625;
    static final double CLOTH_TOP = 0.9375;
    static final double CLOTH_BACK = 0.25;

    private final Scheduler scheduler;
    private final CustomBlocks blocks;
    private final Supplier<BlockVisuals> visuals;
    private final Consumer<Block> waker;
    private final Set<Key> pending = ConcurrentHashMap.newKeySet();

    public PaperLoomEffects(Scheduler scheduler, CustomBlocks blocks, Supplier<BlockVisuals> visuals, Consumer<Block> waker) {
        this.scheduler = scheduler;
        this.blocks = blocks;
        this.visuals = visuals;
        this.waker = waker;
    }

    @Override
    public void weave(Block block) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float pitch = 1 + (r.nextFloat() - r.nextFloat()) / 16;
        block.getWorld().playSound(block.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_WOOL_PLACE, SoundCategory.BLOCKS, 1f, pitch);
    }

    @Override
    public void wake(Block block, long ticks) {
        Key key = Key.of(block);
        if (!pending.add(key)) {
            return;
        }
        scheduler.regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, Math.max(1, ticks), () -> {
            pending.remove(key);
            waker.accept(block);
        });
    }

    @Override
    public void state(Block block, BlockStateRef wanted) {
        scheduler.region(block.getLocation(), () -> {
            Optional<BlockStateRef> now = blocks.stateAt(block);
            if (now.isEmpty() || !now.get().id().equals(wanted.id()) || now.get().equals(wanted)) {
                return;
            }
            Optional<BlockData> data = visuals.get().blockData(wanted);
            data.ifPresent(d -> block.setBlockData(d, false));
        });
    }

    @Override
    public void show(Block block, BlockFace facing, ItemStack cloth, double fraction) {
        List<ItemDisplay> found = displays(block);
        Transformation t = transformation(fraction);
        ItemStack shown = cloth.clone();
        shown.setAmount(1);
        if (found.isEmpty()) {
            Location at = location(block, facing);
            block.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setItemStack(shown);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setTransformation(t);
                d.setPersistent(true);
                d.getPersistentDataContainer().set(MARKER, PersistentDataType.STRING, marker(block));
            });
            return;
        }
        ItemDisplay kept = found.getFirst();
        if (!shown.equals(kept.getItemStack())) {
            kept.setItemStack(shown);
        }
        kept.setTransformation(t);
        for (int i = 1; i < found.size(); i++) {
            found.get(i).remove();
        }
    }

    /** The plane's centre on the loom's back (TFC z 0.75 is the side away from the player for the facing), turned for the axis. */
    static Location location(Block block, BlockFace facing) {
        BlockFace back = facing.getOppositeFace();
        float yaw = facing == BlockFace.EAST || facing == BlockFace.WEST ? 90f : 0f;
        return new Location(block.getWorld(), block.getX() + 0.5 + back.getModX() * CLOTH_BACK, block.getY() + 0.5,
            block.getZ() + 0.5 + back.getModZ() * CLOTH_BACK, yaw, 0f);
    }

    /** A sprite is 1 x 1: 0.625 wide, 0.625 x {@code fraction} high, hanging from the top of the plane. */
    static Transformation transformation(double fraction) {
        double h = Math.max(0.01, CLOTH_WIDTH * Math.min(1.0, fraction));
        float ty = (float) (CLOTH_TOP - h / 2 - 0.5);
        return new Transformation(new Vector3f(0f, ty, 0f), new Quaternionf(),
            new Vector3f((float) CLOTH_WIDTH, (float) h, 1f), new Quaternionf());
    }

    @Override
    public void hide(Block block) {
        displays(block).forEach(Entity::remove);
    }

    static List<ItemDisplay> displays(Block block) {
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
