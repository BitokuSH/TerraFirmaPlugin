/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ThatchBedBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blockentities/ThatchBedBlockEntity.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/util/InteractionManager.java @ c3b4d9536 (THATCH_BED_HIDES)
 */
package dev.tfp.paper.bed;

import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.tags.Tags;
import java.io.IOException;
import net.kyori.adventure.text.Component;

/** PAR-DECO-34: the thatch bed. Needs the tags module before it in the service file. */
public final class BedModule implements FeatureModule {
    public static final String ID = "bed";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) throws IOException {
        Tags tags = context.services().require(Tags.class);
        var items = context.integrations().customItems();
        context.listen(new BedListener(
            BedSettings.load(context.plugin().getDataFolder().toPath().resolve("thatch_bed.yml")),
            new BedStore(context.chunkData()), new BedDisplays(items), items, context.integrations().customBlocks(),
            block -> tags.is(block, "tfp:thatch_bed_thatch"), stack -> tags.is(stack, "tfp:thatch_bed_hides"),
            StackCodec.PAPER,
            (player, key) -> player.sendActionBar(Component.text(context.messages().get(player, key)))));
    }
}
