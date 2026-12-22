/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/client/render/blockentity/HotPouredGlassBlockEntityRenderer.java @ c3b4d9536 (render),
 *       src/main/java/net/dries007/tfc/client/render/blockentity/GlassBasinBlockEntityRenderer.java @ c3b4d9536 (render),
 *       src/main/java/net/dries007/tfc/util/Helpers.java @ c3b4d9536 (playSound: volume and pitch)
 */
package dev.tfp.paper.glassblock;

import dev.tfp.core.glassblock.BasinState;
import dev.tfp.core.glassblock.HotGlassState;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws cooling glass with one item display per block. TFC renders a growing cuboid every frame; here the display is given its
 * size now and, two ticks later, its final size with the ticks that are left as the interpolation time, so the client animates
 * it and the server sends two packets.
 *
 * <p>The displays are not saved with the chunk: {@link CoolingGlass} evaluates its blocks when a chunk loads and draws them
 * again, so no display can outlive its block.
 */
public final class PaperGlassEffects implements GlassEffects {
    /** PDC key on a display: {@code "x,y,z"} of its block. */
    static final NamespacedKey MARKER = new NamespacedKey("tfp", "cooling_glass");
    /** PDC key on a display: the {@link Look} it shows. */
    static final NamespacedKey LOOK = new NamespacedKey("tfp", "cooling_glass_look");
    /** The item models of datagen's {@code GlassBlocks}: full cubes of {@code glass/3} and {@code glass/1}, a plane of {@code glass/3}. */
    static final String BLOB_MODEL = "tfp:render/glass/blob";
    static final String SHEET_MODEL = "tfp:render/glass/sheet";
    static final String BASIN_MODEL = "tfp:render/glass/basin";
    /** Ticks after which a new display can animate (the client needs its first state). */
    static final long ANIMATE_DELAY = 2;

    /** The drawn shapes, with TFC's sizes. */
    enum Look {
        BLOB(BLOB_MODEL), FLATTENING(BLOB_MODEL), SHEET(SHEET_MODEL), BASIN(BASIN_MODEL);

        final String model;

        Look(String model) {
            this.model = model;
        }

        /** The size at {@code progress} 0..1. TFC: the blob from 8 x 8 x 8 px to the plate, the sheet from 0.025 to 1 px. */
        Transformation at(float progress) {
            float t = Math.clamp(progress, 0f, 1f);
            return switch (this) {
                case BLOB -> cube(0.5f, 0.5f);
                case FLATTENING -> cube(lerp(t, 0.5f, 1f), lerp(t, 0.5f, 1f / 16f));
                case SHEET -> cube(1f, lerp(t, 0.025f, 1f / 16f));
                case BASIN -> new Transformation(new Vector3f(0f, t - 0.5f, 0f), new Quaternionf(), new Vector3f(1f, 1f, 1f), new Quaternionf());
            };
        }

        private static float lerp(float t, float from, float to) {
            return from + t * (to - from);
        }

        /** A box standing on the block's floor (the display and its model are centred in the block). */
        private static Transformation cube(float width, float height) {
            return new Transformation(new Vector3f(0f, height / 2f - 0.5f, 0f), new Quaternionf(), new Vector3f(width, height, width),
                new Quaternionf());
        }
    }

    private final Scheduler scheduler;

    public PaperGlassEffects(Scheduler scheduler) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @Override
    public void show(Block block, HotGlassState state, long now) {
        switch (state.phase()) {
            case POURED -> show(block, Look.BLOB, 0, 0);
            case FLATTENING -> show(block, Look.FLATTENING, now - state.since(), HotGlassState.FLATTEN_TICKS);
            case FLAT -> {
                if (now >= state.visibleTick()) {
                    show(block, Look.SHEET, now - state.visibleTick(), HotGlassState.COOL_TICKS);
                } else {
                    hide(block); // TFC draws nothing until the glass arrives here
                }
            }
        }
    }

    @Override
    public void show(Block block, BasinState state, long now) {
        if (state.poured()) {
            show(block, Look.BASIN, now - state.since(), BasinState.RISE_TICKS);
        } else {
            hide(block);
        }
    }

    /** @param age ticks since the look began; @param length ticks it takes to reach its final size */
    private void show(Block block, Look look, long age, int length) {
        List<ItemDisplay> found = displays(block);
        for (ItemDisplay d : found) {
            if (look.name().equals(d.getPersistentDataContainer().get(LOOK, PersistentDataType.STRING))) {
                return; // drawn already, and animating
            }
        }
        found.forEach(Entity::remove);
        Location at = new Location(block.getWorld(), block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5);
        ItemDisplay display = block.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(item(look.model));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(look.at(length == 0 ? 0f : (float) age / length));
            d.getPersistentDataContainer().set(MARKER, PersistentDataType.STRING, marker(block));
            d.getPersistentDataContainer().set(LOOK, PersistentDataType.STRING, look.name());
        });
        long left = length - age - ANIMATE_DELAY;
        if (left > 0) {
            scheduler.entityDelayed(display, ANIMATE_DELAY, () -> {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration((int) left);
                display.setTransformation(look.at(1f));
            }, () -> { });
        }
    }

    @Override
    public void hide(Block block) {
        displays(block).forEach(Entity::remove);
    }

    @Override
    public void settled(Block block) {
        sound(block, Sound.BLOCK_FIRE_EXTINGUISH);
    }

    @Override
    public void broke(Block block) {
        sound(block, Sound.BLOCK_GLASS_BREAK);
    }

    /** TFC {@code Helpers.playSound}: volume 1..2, pitch 1..2. */
    private static void sound(Block block, Sound sound) {
        Location at = new Location(block.getWorld(), block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        block.getWorld().playSound(at, sound, SoundCategory.BLOCKS, 1f + r.nextFloat(), 1f + r.nextFloat());
    }

    static ItemStack item(String model) {
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString(model));
        stack.setItemMeta(meta);
        return stack;
    }

    static List<ItemDisplay> displays(Block block) {
        String key = marker(block);
        List<ItemDisplay> out = new ArrayList<>();
        for (Entity e : block.getWorld().getNearbyEntities(BoundingBox.of(block), ItemDisplay.class::isInstance)) {
            if (key.equals(e.getPersistentDataContainer().get(MARKER, PersistentDataType.STRING))) {
                out.add((ItemDisplay) e);
            }
        }
        return out;
    }

    private static String marker(Block block) {
        return block.getX() + "," + block.getY() + "," + block.getZ();
    }
}
