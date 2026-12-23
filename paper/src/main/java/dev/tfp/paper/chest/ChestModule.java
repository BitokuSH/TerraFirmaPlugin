/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCChestBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/blocks/wood/TFCTrappedChestBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/container/RestrictedChestContainer.java @ c3b4d9536
 */
package dev.tfp.paper.chest;

import dev.tfp.core.chest.ChestState;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.gui.GuiService;
import dev.tfp.paper.integration.BlockVisuals;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.itemsize.ItemSizes;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.scheduler.Scheduler;
import dev.tfp.core.critter.PestInfestation;
import dev.tfp.core.device.automation.Face;
import dev.tfp.core.device.automation.PartialSlots;
import dev.tfp.core.device.automation.SideTable;
import dev.tfp.paper.critter.CritterModule;
import dev.tfp.paper.device.automation.DeviceAutomation;
import dev.tfp.paper.tags.Tags;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-DECO-04: the chests and trapped chests of the 20 woods (blocks written by datagen {@code chest/ChestBlocks}): the
 * two device kinds, the screen of a chest or a double chest ({@link ChestScreens}, items above TFC's chest size refused
 * through {@link ItemSizes#fitsChest}) and the placement and pairing ({@link ChestPlacement}). Needs the device, GUI and
 * item size modules before it in the service file.
 */
public final class ChestModule implements FeatureModule {
    public static final String ID = "chest";

    private volatile List<AutoCloseable> hooks = List.of();
    private final List<AutoCloseable> automation = new java.util.ArrayList<>();

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        DeviceService devices = context.services().require(DeviceService.class);
        ItemSizes sizes = context.services().require(ItemSizes.class);
        Optional<GuiService> gui = context.services().get(GuiService.class);
        CustomBlocks blocks = context.integrations().customBlocks();
        Scheduler scheduler = context.scheduler();
        Predicate<ItemStack> fits = sizes::fitsChest;
        var items = context.integrations().customItems();
        Optional<Tags> tags = context.services().get(Tags.class);

        BiConsumer<Block, dev.tfp.paper.integration.BlockStateRef> writer = (block, next) -> {
            BlockVisuals visuals = context.integrations().blockVisuals();
            visuals.blockData(next).ifPresent(d -> block.setBlockData(d, false));
        };
        ChestPlacement placement = new ChestPlacement(blocks, scheduler, writer);
        ChestLid lid = new ChestLid(blocks, scheduler, writer, (block, state) -> blocks.place(block, state, true));
        ChestScreens screens = gui.map(g -> new ChestScreens(g, scheduler, context.messages(), fits, lid)).orElse(null);
        BiConsumer<Player, Block> open = (player, block) -> {
            if (screens == null) {
                return;
            }
            scheduler.entityDelayed(player, 1, () -> {
                if (!player.isOnline()) {
                    return;
                }
                ChestLink.resolve(devices, blocks, scheduler, block, fits).ifPresent(link -> {
                    if (screens.open(player, link).isPresent()) {
                        link.snapshot().ifPresent(chest -> pests(context, tags, player, block, chest.slots()));
                    }
                });
            }, () -> { });
        };
        ChestNames names = new ChestNames(blocks, items, (block, task) -> scheduler.regionDelayed(block.getWorld(),
            block.getX() >> 4, block.getZ() >> 4, 2, task));
        context.listen(names);
        List<DeviceKind<ChestState>> kinds = List.of(
            devices.register(ChestDevice.kind(ChestBlocks.CHEST, fits, open, placement, names)),
            devices.register(ChestDevice.kind(ChestBlocks.TRAPPED_CHEST, fits, open, placement, names)));
        // PAR-DECO-27: TFC's chest item handler: hoppers insert from any side but below and extract from below.
        context.services().get(DeviceAutomation.class).ifPresent(a -> kinds.forEach(k -> automation.add(a.register(
            DeviceAutomation.Spec.of(k.id(), state -> SideTable.NONE
                .on(PartialSlots.of(ChestDevice.SLOTS).insertAll(), face -> face != Face.DOWN)
                .on(PartialSlots.of(ChestDevice.SLOTS).extractAll(), Face.DOWN))))));
        context.listen(placement);
        if (screens != null) {
            context.listen(screens);
            hooks = kinds.stream().map(k -> devices.hook(k.id(), new ScreenSync(screens, scheduler, blocks))).toList();
        }
    }

    @Override
    public void disable() {
        List<AutoCloseable> h = new java.util.ArrayList<>(hooks);
        h.addAll(automation);
        automation.clear();
        hooks = List.of();
        for (AutoCloseable c : h) {
            try {
                c.close();
            } catch (Exception e) {
                java.util.logging.Logger.getLogger("tfp").log(Level.FINE, "chest: close failed", e);
            }
        }
    }

    /** TFC's {@code PestContainer}: opening one of our chests rolls an infestation with the food stacks in it. */
    private static void pests(ModuleContext context, Optional<Tags> tags, Player player, Block block,
            List<ItemStack> slots) {
        context.services().get(CritterModule.class).ifPresent(critters -> {
            boolean[] food = new boolean[slots.size()];
            for (int i = 0; i < food.length; i++) {
                ItemStack stack = slots.get(i);
                food[i] = stack != null && !stack.isEmpty() && tags.map(t -> t.is(stack, "c:foods")).orElse(false);
            }
            critters.infest(block.getLocation(), PestInfestation.clickLevel(PestInfestation.countFood(food)), player);
        });
    }

    /** Keeps an open screen in step with the other writers of a chest (a neighbour update, a removal). */
    record ScreenSync(ChestScreens screens, Scheduler scheduler, CustomBlocks blocks) implements DeviceService.AccessHook {
        @Override
        public void before(Block block) {
            withViewer(block, false, screens::edit);
        }

        @Override
        public void after(Block block) {
            withViewer(block, true, screens::reload);
        }

        private void withViewer(Block block, boolean queue, java.util.function.Consumer<ChestLink.Key> action) {
            ChestLink.Key key = ChestLink.Key.of(block);
            Optional<dev.tfp.paper.gui.GuiSession> session = screens.viewer(key);
            if (session.isEmpty()) {
                return;
            }
            Player viewer = session.get().viewer();
            org.bukkit.Location at = viewer.getLocation();
            if (scheduler.isOwner(at.getWorld(), at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
                action.accept(key);
            } else if (queue) {
                scheduler.entity(viewer, () -> action.accept(key), () -> { });
            }
        }
    }
}
