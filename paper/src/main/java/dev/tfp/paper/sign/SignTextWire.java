/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.sign;

import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignText;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/** PAR-DECO-28: sends one written side of a sign to one viewer as a text display that exists only in packets. Any thread. */
public interface SignTextWire {
    void spawn(Player viewer, int entityId, Block block, SignKind.Pose pose, SignText.Side side);

    void remove(Player viewer, int... entityIds);
}
