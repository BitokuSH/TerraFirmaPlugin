/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/client/render/blockentity/HotPouredGlassBlockEntityRenderer.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/client/render/blockentity/GlassBasinBlockEntityRenderer.java @ c3b4d9536 (what is drawn)
 */
package dev.tfp.paper.glassblock;

import dev.tfp.core.glassblock.BasinState;
import dev.tfp.core.glassblock.HotGlassState;
import org.bukkit.block.Block;

/** The looks and sounds of cooling glass. Region thread of the block. */
public interface GlassEffects {
    /** Draws hot poured glass as it is at {@code now}; an unchanged look is left alone. */
    void show(Block block, HotGlassState state, long now);

    /** Draws the glass of a basin as it is at {@code now}. */
    void show(Block block, BasinState state, long now);

    /** Removes what is drawn at {@code block}. */
    void hide(Block block);

    /** TFC {@code SoundEvents.FIRE_EXTINGUISH}: the glass has cooled. */
    void settled(Block block);

    /** TFC {@code SoundEvents.GLASS_BREAK}: a pour nobody flattened breaks. */
    void broke(Block block);
}
