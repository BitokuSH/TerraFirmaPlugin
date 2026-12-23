/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java @ c3b4d9536 (primary; full list below)
 * file: src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java (CRATE, CAKE, BUOYS) @ c3b4d9536
 */
package dev.tfp.paper.misc;

import dev.tfp.core.device.automation.Face;
import dev.tfp.core.device.automation.PartialSlots;
import dev.tfp.core.device.automation.SideTable;
import dev.tfp.core.misc.CrateRules;
import dev.tfp.core.recipe.food.FoodData;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.device.automation.DeviceAutomation;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.itemsize.ItemSizes;
import dev.tfp.paper.light.candle.CandleDevice;
import dev.tfp.core.lobstertrap.LobsterTrapState;
import dev.tfp.paper.lookinfo.LookInfoOverlay;
import dev.tfp.paper.lookinfo.LookInfoText;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.player.NutritionEating;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;

/** PAR-DECO-29: crates, buoys and cake. Needs the device, item size, look info, food and lobster trap modules before it. */
public final class MiscDevicesModule implements FeatureModule {
    public static final String ID = "misc_devices";
    /** TFC {@code FoodData.CAKE}: {@code of(2, 2f).grain(0.8f).dairy(0.5f)}. */
    static final FoodData CAKE_FOOD = new FoodData(2, 0f, 2f, 0, 0.8f, 0f, 0f, 0f, 0.5f, 0f);

    private final List<AutoCloseable> registrations = new java.util.ArrayList<>();

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        CustomBlocks blocks = context.integrations().customBlocks();
        var items = context.integrations().customItems();
        DeviceService devices = context.services().require(DeviceService.class);
        ItemSizes sizes = context.services().require(ItemSizes.class);

        CrateDevice crate = new CrateDevice(stack -> sizes.fitsChest(stack) && !isContainer(stack),
            block -> block.getWorld().getGameTime());
        devices.register(crate.kind());
        context.services().get(DeviceAutomation.class).ifPresent(a -> registrations.add(a.register(
            DeviceAutomation.Spec.of(CrateDevice.ID, state -> SideTable.NONE
                .on(PartialSlots.of(CrateRules.SLOTS).insertAll(), face -> face != Face.DOWN)
                .on(PartialSlots.of(CrateRules.SLOTS).extractAll(), Face.DOWN)))));
        context.services().get(LookInfoOverlay.class).ifPresent(overlay -> overlay.register(CrateDevice.ID,
            record -> Optional.of(crateLines(record.nonEmptySlots().stream().map(StackCodec.PAPER::decode).toList()))));

        CakeListener cake = new CakeListener(blocks, items, player -> feed(context, player));
        context.services().provide(CandleDevice.CakeEating.class, cake);
        context.listen(cake);

        context.listen(new BuoyListener(blocks, items, new BuoyStore(context.chunkData()),
            (from, to) -> moveTrap(devices, blocks, from, to),
            (block, task) -> context.scheduler().regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, 1,
                task)));
    }

    @Override
    public void disable() {
        for (AutoCloseable registration : registrations) {
            try {
                registration.close();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
        registrations.clear();
    }

    static boolean isContainer(ItemStack stack) {
        var meta = stack.getItemMeta();
        return meta instanceof BundleMeta || meta instanceof BlockStateMeta state && state.hasBlockState()
            && state.getBlockState() instanceof org.bukkit.inventory.InventoryHolder
            || DeviceService.savedRecord(stack).isPresent();
    }

    static List<LookInfoText.Line> crateLines(List<ItemStack> contents) {
        if (contents.isEmpty()) {
            return List.of(new LookInfoText.Line("lookinfo.crate.empty", List.of()));
        }
        int count = contents.stream().mapToInt(ItemStack::getAmount).sum();
        String name = PlainTextComponentSerializer.plainText().serialize(contents.get(0).effectiveName());
        return List.of(new LookInfoText.Line("lookinfo.crate.contents", List.of(count, name)));
    }

    private static void feed(ModuleContext context, Player player) {
        long now = context.clock().get().playerTicks();
        int food = player.getFoodLevel();
        float saturation = player.getSaturation();
        if (context.playerData().isLoaded(player.getUniqueId())) {
            context.playerData().update(player.getUniqueId(),
                d -> NutritionEating.eat(d, Optional.of(CAKE_FOOD), false, food, saturation, now));
        }
        var after = NutritionEating.vanillaAfterEating(food, saturation, Optional.of(CAKE_FOOD), false);
        player.setFoodLevel(after.food());
        player.setSaturation(after.saturation());
    }

    /** TFC {@code moveTrap}: the block and its contents go to {@code to}, water comes back at {@code from}. */
    private static boolean moveTrap(DeviceService devices, CustomBlocks blocks, Block from, Block to) {
        Optional<BlockStateRef> state = blocks.stateAt(from);
        @SuppressWarnings("unchecked")
        DeviceKind<LobsterTrapState> kind = (DeviceKind<LobsterTrapState>) devices.kinds().find(BuoyListener.TRAP_ID).orElse(null);
        if (state.isEmpty() || kind == null || !blocks.place(to, state.get(), false)) {
            return false;
        }
        var cleared = new Object() {
            dev.tfp.core.device.DeviceRecord<LobsterTrapState> record;
        };
        devices.edit(from, kind, (record, now) -> {
            cleared.record = record;
            return record.cleared();
        });
        if (cleared.record != null) {
            devices.edit(to, kind, (record, now) -> cleared.record);
        }
        blocks.remove(from);
        from.setType(org.bukkit.Material.WATER, false);
        return true;
    }
}
