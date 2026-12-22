/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/HoldingMinecart.java @ c3b4d9536
 */
package dev.tfp.paper.vehicle;

import dev.tfp.core.device.DeviceRecord;
import dev.tfp.core.device.DeviceRecordCodec;
import dev.tfp.core.persist.VersionedCodec;
import dev.tfp.core.powderkeg.PowderkegConfig;
import dev.tfp.core.powderkeg.PowderkegRules;
import dev.tfp.core.powderkeg.PowderkegState;
import dev.tfp.core.vehicle.HoldingMinecartRules;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.tags.Tags;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;

/** PAR-DECO-32: TFC's boats, chest boats, chest minecarts and holding minecart. */
public final class VehicleModule implements FeatureModule {
    public static final String ID = "vehicle";
    static final String HOLDABLE_TAG = "tfc:minecart_holdable";
    static final String KEG = "tfp:powderkeg";

    private volatile HoldingCartListener carts;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        Tags tags = context.services().require(Tags.class);
        DeviceService devices = context.services().require(DeviceService.class);
        CustomItems items = context.integrations().customItems();
        VehicleData data = new VehicleData(context.plugin(), items);
        context.listen(new BoatListener(data, stack -> isChest(items, stack)));
        context.listen(new VehicleChestListener(data));
        VehicleBlasts blasts = new VehicleBlasts(tags, PowderkegConfig.DEFAULTS);
        context.listen(blasts);
        VersionedCodec<DeviceRecord<PowderkegState>> keg =
            DeviceRecordCodec.of("device " + KEG, PowderkegState.CODEC, PowderkegRules.SLOTS);
        PowderkegConfig config = PowderkegConfig.DEFAULTS;
        HoldingCartListener.Env env = new HoldingCartListener.Env(
            stack -> tags.is(stack, HOLDABLE_TAG),
            stack -> kegStrength(items, devices, keg, config, context.logger(), stack),
            held -> display(context, items, held),
            blasts::explode);
        carts = new HoldingCartListener(data, env, context.scheduler());
        context.listen(carts);
    }

    @Override
    public void disable() {
        HoldingCartListener current = carts;
        if (current != null) {
            current.shutdown();
        }
        carts = null;
    }

    /** TFC {@code item instanceof ChestBlockItem}: TFC's chests and the vanilla ones. */
    static boolean isChest(CustomItems items, ItemStack stack) {
        Optional<String> id = items.idOf(stack);
        if (id.isPresent()) {
            return id.get().startsWith("tfp:wood/chest/") || id.get().startsWith("tfp:wood/trapped_chest/");
        }
        return stack.getType() == Material.CHEST || stack.getType() == Material.TRAPPED_CHEST;
    }

    /** TFC {@code getPowderkegStrength}: the strength of a sealed keg item's contents. */
    static int kegStrength(CustomItems items, DeviceService devices,
            VersionedCodec<DeviceRecord<PowderkegState>> codec, PowderkegConfig config, Logger logger,
            ItemStack stack) {
        if (!config.enabled() || !items.idOf(stack).filter(KEG::equals).isPresent()) {
            return HoldingMinecartRules.NO_KEG;
        }
        Optional<byte[]> saved = DeviceService.savedRecord(stack);
        if (saved.isEmpty()) {
            return HoldingMinecartRules.NO_KEG;
        }
        try {
            DeviceRecord<PowderkegState> record = codec.fromBytes(saved.get());
            if (!record.state().sealed()) {
                return HoldingMinecartRules.NO_KEG;
            }
            int count = record.slots().stream().filter(b -> !b.isEmpty())
                .mapToInt(b -> devices.stacks().decode(b).getAmount()).sum();
            return config.strength(count);
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "unreadable powder keg record", e);
            return HoldingMinecartRules.NO_KEG;
        }
    }

    /** TFC {@code getDisplayBlockState}. */
    private static Optional<BlockData> display(ModuleContext context, CustomItems items, HoldingCartListener.Held held) {
        Optional<String> id = items.idOf(held.stack());
        if (id.isEmpty()) {
            return Optional.empty();
        }
        BlockStateRef plain = BlockStateRef.of(id.get());
        BlockStateRef wanted = plain;
        if (held.sealed()) {
            wanted = wanted.with("sealed", "true");
        }
        if (held.lit() && id.get().equals(KEG)) {
            wanted = wanted.with("lit", "true");
        }
        for (BlockStateRef state : List.of(wanted, plain)) {
            Optional<BlockData> data = context.integrations().blockVisuals().blockData(state);
            if (data.isPresent()) {
                return data;
            }
        }
        return Optional.empty();
    }
}
