/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/plant/KrummholzBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (registerFlowerPotFlowers)
 */
package dev.tfp.paper.krummholz;

import dev.tfp.paper.loot.LootContext;
import dev.tfp.paper.loot.LootService;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;

/** PAR-DECO-33: krummholz and flower pots. Needs the loot module before it in the service file. */
public final class KrummholzModule implements FeatureModule {
    public static final String ID = "krummholz";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        LootService loot = context.services().require(LootService.class);
        var blocks = context.integrations().customBlocks();
        context.listen(new KrummholzListener(blocks, context.integrations().customItems(),
            below -> below.getBlockData().isFaceSturdy(BlockFace.UP, BlockSupport.FULL),
            block -> {
                blocks.stateAt(block).ifPresent(state -> loot.tables().forBlock(state.id()).ifPresent(table ->
                    loot.dropBlock(block, table, LootContext.builder().block(state.id(), state.properties()).build())));
                blocks.remove(block);
                if (!block.getType().isAir()) {
                    block.setType(Material.AIR, false);
                }
            },
            (block, task) -> context.scheduler().regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, 1,
                task)));
    }
}
