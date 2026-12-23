/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/WattleBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/blocks/StainedWattleBlock.java @ c3b4d9536
 */
package dev.tfp.paper.wattle;

import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.tags.Tags;
import java.util.Optional;

/** PAR-DECO-40: the wattle and daub building steps. */
public final class WattleModule implements FeatureModule {
    @Override
    public String id() {
        return "wattle";
    }

    @Override
    public void enable(ModuleContext context) {
        Optional<Tags> tags = context.services().get(Tags.class);
        context.listen(new WattleListener(context.integrations().customBlocks(), context.integrations().customItems(),
            stack -> tags.map(t -> t.is(stack, "c:rods/wooden")).orElse(false)));
    }

    @Override
    public void disable() {
        // the listener goes with the plugin's listeners
    }
}
