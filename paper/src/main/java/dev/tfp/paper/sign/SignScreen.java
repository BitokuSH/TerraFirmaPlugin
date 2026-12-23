/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.sign;

import dev.tfp.core.sign.SignText;
import dev.tfp.paper.integration.BlockStateRef;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/** PAR-DECO-28: the vanilla sign editor on a player's client. */
public interface SignScreen {
    /** Opens the editor for the sign {@code state} at {@code block} with its present text. */
    void open(Player player, Block block, BlockStateRef state, SignText text, boolean front);

    /** Puts the real block back on the client after the editor closed. Region thread of the block. */
    void close(Player player, Block block);
}
