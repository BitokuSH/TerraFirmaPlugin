/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/RopeKnot.java @ c3b4d9536
 */
package dev.tfp.paper.rope;

import dev.tfp.paper.scheduler.Scheduler;
import java.util.function.BooleanSupplier;
import org.bukkit.GameEvent;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Allay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;

/**
 * The knot as an invisible, tiny, motionless allay leashed to the player: vanilla clients draw a leash only from a leashable
 * entity, and the vanilla leash knot is not one. It is never saved, takes no damage and drops no lead.
 */
final class LeashKnots implements Knots {
    static final long CHECK_TICKS = 20;
    /** The smallest vanilla scale: the entity must not catch the clicks meant for the anchor. */
    private static final double SCALE = 0.0625;

    /** {@code LeashFenceKnotEntity.playPlacementSound}; by name, since Bukkit renamed the constant with the sound (1.21.6). */
    private static final String KNOT_SOUND = Registry.SOUNDS.get(NamespacedKey.minecraft("item.lead.tied")) != null
        ? "minecraft:item.lead.tied" : "minecraft:entity.leash_knot.place";

    private final Scheduler scheduler;

    LeashKnots(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    /** Where {@code LeashFenceKnotEntity} hangs in its block. */
    static Location at(Block anchor) {
        return new Location(anchor.getWorld(), anchor.getX() + 0.5, anchor.getY() + 0.375, anchor.getZ() + 0.5);
    }

    @Override
    public Knot tie(Block anchor, Player holder, BooleanSupplier check, Runnable untied) {
        Location at = at(anchor);
        Allay entity = anchor.getWorld().spawn(at, Allay.class, CreatureSpawnEvent.SpawnReason.CUSTOM, e -> {
            e.setAI(false);
            e.setGravity(false);
            e.setSilent(true);
            e.setInvulnerable(true);
            e.setInvisible(true);
            e.setCollidable(false);
            e.setCanPickupItems(false);
            e.setPersistent(false);
            AttributeInstance scale = e.getAttribute(Attribute.SCALE);
            if (scale != null) {
                scale.setBaseValue(SCALE);
            }
        });
        entity.setLeashHolder(holder);
        anchor.getWorld().playSound(at, KNOT_SOUND, SoundCategory.NEUTRAL, 1f, 1f);
        anchor.getWorld().sendGameEvent(holder, GameEvent.BLOCK_ATTACH, at.toVector());
        scheduler.entityRepeating(entity, CHECK_TICKS, CHECK_TICKS, () -> {
            if (!check.getAsBoolean()) {
                discard(entity);
                untied.run();
            }
        }, untied);
        return new Knot() {
            @Override
            public void remove() {
                scheduler.entity(entity, () -> discard(entity), () -> { });
            }

            @Override
            public boolean is(Entity other) {
                return entity.getUniqueId().equals(other.getUniqueId());
            }
        };
    }

    private static void discard(Allay entity) {
        if (entity.isValid()) {
            entity.setLeashHolder(null); // before the removal: a leashed entity drops its lead
            entity.remove();
        }
    }
}
