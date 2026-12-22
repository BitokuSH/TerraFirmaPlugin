/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/FireboxBlockEntity.java @ c3b4d9536 (performHeating; sidedInventory
 *       of fireboxEnableAutomation)
 */
package dev.tfp.paper.firebox.kiln;

import dev.tfp.core.device.automation.AutomationRules;
import dev.tfp.core.device.automation.Face;
import dev.tfp.core.device.automation.PartialSlots;
import dev.tfp.core.device.automation.SideTable;
import dev.tfp.core.firebox.FireboxSim;
import dev.tfp.core.heat.HeatConfig;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.automation.DeviceAutomation;
import dev.tfp.paper.device.automation.ViewerSync;
import dev.tfp.paper.firebox.FireboxDevice;
import dev.tfp.paper.firebox.FireboxLink;
import dev.tfp.paper.firebox.FireboxScreens;
import dev.tfp.paper.gui.GuiSession;
import dev.tfp.paper.heat.HeatingService;
import dev.tfp.paper.heat.ItemHeatDefinitionsCache;
import dev.tfp.paper.heat.ItemHeatHooks;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.module.ModuleServices;
import dev.tfp.paper.placed.PaperPlacedItemEffects;
import dev.tfp.paper.tags.Tags;

/**
 * PAR-HEAT-32: what the firebox does to the things around it: the kiln heating of placed items ({@link PlacedKilnHeater})
 * and TFC's hopper sides. The hot floor is in {@code FirepitWorldListener}, the comparator signal in {@link FireboxDevice}.
 * Needs the device, heating, firebox and automation modules before it in the service file.
 */
public final class FireboxKilnModule implements FeatureModule {
    public static final String ID = "firebox_kiln";
    /** TFC: fuel into any slot from the four sides, slot 0 out below. */
    static final SideTable SIDES = SideTable.NONE
        .on(PartialSlots.of(FireboxSim.SLOTS).insertAll(), Face::horizontal)
        .on(PartialSlots.of(FireboxSim.SLOTS).extract(0), Face.DOWN);

    private volatile FireboxDevice device;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        ModuleServices services = context.services();
        DeviceService devices = services.require(DeviceService.class);
        FireboxDevice firebox = services.require(FireboxDevice.class);
        CustomItems items = context.integrations().customItems();
        firebox.kilnHeater(new PlacedKilnHeater(context.integrations().customBlocks(), devices,
            new PaperKilnHeatItems(services.require(HeatingService.class),
                ItemHeatHooks.Capacities.byId(services.require(Tags.class)::itemId,
                    services.require(ItemHeatDefinitionsCache.class))),
            HeatConfig.DEFAULT,
            new PaperPlacedItemEffects(stack -> items.idOf(stack).isEmpty() && stack.getType().isBlock())));
        device = firebox;
        services.get(DeviceAutomation.class).ifPresent(a -> a.register(automation(new ViewerSync(
            b -> services.get(FireboxScreens.class).flatMap(s -> s.viewer(FireboxLink.Key.of(b))).map(GuiSession::viewer),
            b -> services.get(FireboxScreens.class).ifPresent(s -> s.edit(FireboxLink.Key.of(b))),
            b -> services.get(FireboxScreens.class).ifPresent(s -> s.reload(FireboxLink.Key.of(b))),
            context.scheduler()))));
    }

    static DeviceAutomation.Spec automation(DeviceAutomation.ScreenSync screens) {
        return DeviceAutomation.Spec.of(FireboxDevice.ID, state -> SIDES)
            .withAfterMove(slots -> AutomationRules.cascadeFuel(slots, 0, FireboxSim.SLOTS - 1))
            .withScreens(screens);
    }

    @Override
    public void disable() {
        FireboxDevice d = device;
        device = null;
        if (d != null) {
            d.kilnHeater(FireboxDevice.KilnHeater.NONE);
        }
    }
}
