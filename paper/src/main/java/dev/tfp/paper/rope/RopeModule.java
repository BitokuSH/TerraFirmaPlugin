/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.rope;

import dev.tfp.paper.loot.LootContext;
import dev.tfp.paper.loot.LootService;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.neighbour.NeighbourService;
import dev.tfp.paper.pipeline.CommitBudget;
import net.kyori.adventure.text.Component;

/** PAR-DECO-31: ropes, the steel rope anchor and the rope item over the core rope rules. */
public final class RopeModule implements FeatureModule {
    public static final String ID = "rope";
    static final String THROW_HINT = "tooltip.rope.throw_me";

    private volatile RopeListener listener;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        LootService loot = context.services().require(LootService.class);
        var blocks = context.integrations().customBlocks();
        var items = context.integrations().customItems();
        RopeService ropes = new RopeService(blocks, items, context.scheduler(), context::regions,
            new CommitBudget(NeighbourService.BUDGET_NANOS, System::nanoTime), RopeStates::plain,
            (block, state) -> loot.tables().forBlock(state.id()).ifPresent(table ->
                loot.dropBlock(block, table, LootContext.builder().block(state.id(), state.properties()).build())));
        listener = new RopeListener(ropes, blocks, items, new LeashKnots(context.scheduler()),
            player -> player.sendActionBar(Component.text(context.messages().get(player, THROW_HINT))),
            (block, task) -> context.scheduler().regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, 1, task),
            System::nanoTime);
        context.listen(listener);
    }

    @Override
    public void disable() {
        RopeListener l = listener;
        listener = null;
        if (l != null) {
            l.untieAll();
        }
    }
}
