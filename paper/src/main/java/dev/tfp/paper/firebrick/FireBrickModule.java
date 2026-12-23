/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (FIRE_BRICK_SHELF)
 */
package dev.tfp.paper.firebrick;

import dev.tfp.core.item.ContainerRules;
import dev.tfp.core.placed.PlacedState;
import dev.tfp.core.placed.QuadrantSupport;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.BlockVisuals;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.itemsize.ItemSizes;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.neighbour.NeighbourService;
import dev.tfp.paper.placed.PaperPlacedItemEffects;
import dev.tfp.paper.placed.PlacedItemDevice;
import dev.tfp.paper.placed.PlacedItemEffects;
import dev.tfp.paper.placed.PlacedItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

/**
 * PAR-DECO-16: the fire brick shelf (items, facing, support). The fireproof door is CraftEngine's {@code door_block} and the
 * three cubes are plain blocks: nothing to wire. Needs the device, tags, neighbour, item size and placed item modules before
 * it in the service file.
 */
public final class FireBrickModule implements FeatureModule {
    public static final String ID = "firebrick";

    private final List<NeighbourService.Registration> registrations = new ArrayList<>();

    @Override
    public String id() {
        return ID;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void enable(ModuleContext context) {
        DeviceService devices = context.services().require(DeviceService.class);
        ItemSizes sizes = context.services().require(ItemSizes.class);
        CustomBlocks blocks = context.integrations().customBlocks();
        CustomItems items = context.integrations().customItems();
        PlacedItemEffects effects = new PaperPlacedItemEffects(stack -> items.idOf(stack).isEmpty() && stack.getType().isBlock());
        PlacedItems.Support support = FireBrickModule::supported;
        DeviceKind<PlacedState> kind = devices.register(FireBrickShelf.kind(effects, support));
        PlacedItems shelf = new PlacedItems(blocks, devices, kind,
            stack -> ContainerRules.placed(sizes.sizing(stack), sizes.limits()), support, effects);
        PlacedItems above = devices.kinds().find(PlacedItemDevice.ID)
            .map(k -> new PlacedItems(blocks, devices, (DeviceKind<PlacedState>) k,
                stack -> ContainerRules.placed(sizes.sizing(stack), sizes.limits()), support, effects))
            .orElse(null);
        context.listen(new ShelfInteractions(blocks, devices, kind, shelf, above, support, effects, context.scheduler()));
        BiConsumer<Block, BlockStateRef> writer = (block, next) -> {
            BlockVisuals visuals = context.integrations().blockVisuals();
            visuals.blockData(next).ifPresent(d -> block.setBlockData(d, false));
        };
        context.listen(new ShelfPlacement(blocks, context.scheduler(), writer,
            (n, face) -> n.getBlockData().isFaceSturdy(face, org.bukkit.block.BlockSupport.FULL)));
        context.services().get(NeighbourService.class)
            .ifPresent(n -> registrations.add(n.register(new ShelfSupport(ShelfSupport::solidId))));
    }

    @Override
    public void disable() {
        registrations.forEach(NeighbourService.Registration::unregister);
        registrations.clear();
    }

    /** TFC {@code updateStateValues}: the quadrants the up face of {@code below} covers. Region thread. */
    static boolean[] supported(Block below) {
        List<QuadrantSupport.Box> boxes = new ArrayList<>();
        for (BoundingBox b : below.getCollisionShape().getBoundingBoxes()) {
            boxes.add(new QuadrantSupport.Box(b.getMinX(), b.getMinY(), b.getMinZ(), b.getMaxX(), b.getMaxY(), b.getMaxZ()));
        }
        return QuadrantSupport.supported(boxes);
    }
}
