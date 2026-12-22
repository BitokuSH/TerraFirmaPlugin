/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCLightBlock.java @ c3b4d9536
 */
package dev.tfp.paper.misc;

import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.GameMode;
import org.bukkit.GameRule;

/** PAR-DECO-35: the light block's right click and removal. */
public final class LightBlockModule implements FeatureModule {
    public static final String ID = "light_block";

    @Override
    public String id() {
        return ID;
    }

    @Override
    @SuppressWarnings("removal") // GameRule.RANDOM_TICK_SPEED, the only name on 1.21.x
    public void enable(ModuleContext context) {
        var blocks = context.integrations().customBlocks();
        var listener = new LightBlockListener(blocks, new LightStore(context.chunkData()),
            player -> player.getGameMode() == GameMode.CREATIVE && player.isOp(),
            world -> world.getGameTime(),
            world -> {
                Integer speed = world.getGameRuleValue(GameRule.RANDOM_TICK_SPEED);
                return speed == null ? 3 : speed;
            },
            () -> ThreadLocalRandom.current().nextDouble(),
            (block, ticks, task) -> context.scheduler().regionDelayed(block.getWorld(), block.getX() >> 4,
                block.getZ() >> 4, ticks, task));
        context.listen(listener);
        blocks.onChunkLoad(listener::onChunkLoad);
    }
}
