/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/RopeKnot.java @ c3b4d9536
 */
package dev.tfp.paper.rope;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/** The leash a player holds between tying a rope to an anchor and throwing it. {@link LeashKnots} on a server. */
interface Knots {
    /** Ties a leash from {@code anchor} to {@code holder}; {@code check} runs every second and unties when it is false. */
    Knot tie(Block anchor, Player holder, java.util.function.BooleanSupplier check, Runnable untied);

    interface Knot {
        /** Removes the leash; no lead drops. Any thread. */
        void remove();

        boolean is(Entity entity);
    }
}
