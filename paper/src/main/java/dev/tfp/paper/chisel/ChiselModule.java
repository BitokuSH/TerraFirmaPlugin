/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.chisel;

import dev.tfp.paper.collapse.CollapseService;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.recipe.Recipes;
import dev.tfp.paper.tags.Tags;

/** PAR-TOOL-09: the chisel. Needs the tags, recipe, device and collapse modules before it. */
public final class ChiselModule implements FeatureModule {
    public static final String ID = "chisel";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        PaperChiselServices services = new PaperChiselServices(context.services().require(Tags.class),
                context.services().require(Recipes.class), context.integrations().customBlocks(),
                context.services().require(DeviceService.class), context.playerData(),
                context.services().require(CollapseService.class), context.messages(),
                new ChiselRelight(context.scheduler()));
        context.listen(new ChiselListener(services, context.scheduler().cpuExecutor(),
                (block, task) -> context.scheduler().region(block.getLocation(), task)));
    }
}
