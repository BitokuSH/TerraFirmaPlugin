/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/client/render/blockentity/PowerLoomBlockEntityRenderer.java @ c3b4d9536
 */
package dev.tfp.paper.powerloom;

import dev.tfp.paper.integration.CustomItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;

/** PAR-MECH-30: keeps a power loom's persistent item displays equal to {@link PowerLoomVisuals#parts}. Region thread. */
final class PowerLoomDisplays {
    /** Value {@code x,y,z/part}. */
    static final NamespacedKey MARKER = new NamespacedKey("tfp", "power_loom_part");
    static final String BAR_ITEM = "tfp:render/power_loom_bar";
    static final String SHAFT_ITEM = "tfp:render/power_loom_shaft";

    private final CustomItems items;

    PowerLoomDisplays(CustomItems items) {
        this.items = items;
    }

    /** {@code yarn}/{@code cloth} may be empty when no part of that kind is drawn. */
    void draw(Block block, List<PowerLoomVisuals.Part> parts, ItemStack yarn, ItemStack cloth) {
        Map<String, ItemDisplay> found = displays(block);
        for (PowerLoomVisuals.Part part : parts) {
            Function<String, ItemStack> made = id -> items.create(id, 1).orElse(null);
            ItemStack stack = switch (part.kind()) {
                case BAR -> made.apply(BAR_ITEM);
                case SHAFT -> made.apply(SHAFT_ITEM);
                case YARN -> one(yarn);
                case CLOTH -> one(cloth);
            };
            if (stack == null) {
                continue;
            }
            Transformation t = new Transformation(part.translation(), part.rotation(), part.scale(), new Quaternionf());
            ItemDisplay kept = found.remove(part.key());
            if (kept == null) {
                Location at = block.getLocation().add(0.5, 0.5, 0.5);
                block.getWorld().spawn(at, ItemDisplay.class, d -> {
                    d.setItemStack(stack);
                    d.setTransformation(t);
                    d.setPersistent(true);
                    d.getPersistentDataContainer().set(MARKER, PersistentDataType.STRING, marker(block) + "/" + part.key());
                });
                continue;
            }
            if (!stack.equals(kept.getItemStack())) {
                kept.setItemStack(stack);
            }
            if (!t.equals(kept.getTransformation())) {
                kept.setInterpolationDelay(0);
                kept.setInterpolationDuration((int) PowerLoomService.LOOK_PERIOD);
                kept.setTransformation(t);
            }
        }
        found.values().forEach(Entity::remove);
    }

    void erase(Block block) {
        displays(block).values().forEach(Entity::remove);
    }

    private static ItemStack one(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ItemStack copy = stack.clone();
        copy.setAmount(1);
        return copy;
    }

    private static String marker(Block b) {
        return b.getX() + "," + b.getY() + "," + b.getZ();
    }

    /** The loom's displays by part; duplicates are removed. */
    private static Map<String, ItemDisplay> displays(Block block) {
        String prefix = marker(block) + "/";
        Map<String, ItemDisplay> out = new HashMap<>();
        for (Entity e : block.getWorld().getNearbyEntities(block.getLocation().add(0.5, 0.5, 0.5), 1.0, 1.0, 1.0)) {
            String tag = e instanceof ItemDisplay ? e.getPersistentDataContainer().get(MARKER, PersistentDataType.STRING) : null;
            if (tag != null && tag.startsWith(prefix)) {
                if (out.putIfAbsent(tag.substring(prefix.length()), (ItemDisplay) e) != null) {
                    e.remove();
                }
            }
        }
        return out;
    }
}
