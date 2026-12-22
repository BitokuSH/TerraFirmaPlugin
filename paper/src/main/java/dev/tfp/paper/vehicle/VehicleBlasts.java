/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/HoldingMinecart.java @ c3b4d9536 (explode),
 *       src/main/java/net/dries007/tfc/util/PowderKegExplosion.java @ c3b4d9536
 */
package dev.tfp.paper.vehicle;

import dev.tfp.core.powderkeg.PowderkegConfig;
import dev.tfp.core.powderkeg.PowderkegRules;
import dev.tfp.paper.tags.Tags;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

/**
 * PAR-DECO-32: a keg cart's explosion drops every block it breaks and spares what the keg's tags spare. Kegs it hits
 * are lit by the powder keg module's own listener.
 */
final class VehicleBlasts implements Listener {
    private final Tags tags;
    private final PowderkegConfig config;
    /** Set while our explosion runs on this thread. */
    private final ThreadLocal<Boolean> active = new ThreadLocal<>();

    VehicleBlasts(Tags tags, PowderkegConfig config) {
        this.tags = tags;
        this.config = config;
    }

    void explode(Location at, int strength) {
        if (strength <= 0) {
            return;
        }
        active.set(Boolean.TRUE);
        try {
            at.getWorld().createExplosion(at, strength, false, true);
        } finally {
            active.remove();
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (active.get() != null) {
            spare(event.blockList());
            event.setYield(1f);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (active.get() != null) {
            spare(event.blockList());
            event.setYield(1f);
        }
    }

    private void spare(List<Block> blocks) {
        boolean natural = config.onlyBreaksNaturalBlocks();
        blocks.removeIf(b -> !PowderkegRules.breaks(natural, tags.is(b, PowderkegRules.CANNOT_BREAK_TAG),
            natural && tags.is(b, PowderkegRules.CAN_BREAK_TAG)));
    }
}
