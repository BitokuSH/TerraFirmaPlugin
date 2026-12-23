/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/rock/AqueductBlock.java @ c3b4d9536
 */
package dev.tfp.paper.aqueduct;

import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;

/** PAR-DECO-39: the aqueduct runtime. */
public final class AqueductModule implements FeatureModule {
    @Override
    public String id() {
        return "aqueduct";
    }

    @Override
    public void enable(ModuleContext context) {
        var scheduler = context.scheduler();
        context.listen(new AqueductListener(context.integrations().customBlocks(),
            (block, ticks, task) -> scheduler.regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, ticks, task),
            block -> scheduler.isOwner(block.getWorld(), block.getX() >> 4, block.getZ() >> 4)
                && block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)));
    }

    @Override
    public void disable() {
        // the listener goes with the plugin's listeners
    }
}
