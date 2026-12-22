/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/HotPouredGlassBlock.java @ c3b4d9536 (useItemOn, InventoryRemoveBehavior),
 *       src/main/java/net/dries007/tfc/common/blocks/GlassBasinBlock.java @ c3b4d9536 (InventoryRemoveBehavior)
 */
package dev.tfp.paper.glassblock;

import dev.tfp.core.glassblock.BasinState;
import dev.tfp.core.glassblock.HotGlassState;
import dev.tfp.paper.device.DeviceContext;
import dev.tfp.paper.device.DeviceHandler;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceResult;

/** The hot poured glass and the glass basin as device kinds: no slots, nothing dropped, {@link CoolingGlass} does the rest. */
final class GlassDevices {
    private GlassDevices() {
    }

    static DeviceKind<HotGlassState> hot(CoolingGlass glass) {
        return DeviceKind.builder(CoolingGlass.HOT, HotGlassState.CODEC, HotGlassState.FRESH)
            .removal(DeviceKind.RemoveBehaviour.NOOP)
            .handler(new DeviceHandler<>() {
                @Override
                public DeviceResult<HotGlassState> useWithItem(DeviceContext<HotGlassState> ctx) {
                    if (!glass.isPaddle(ctx.item())) {
                        return DeviceResult.pass();
                    }
                    return glass.flatten(ctx.block(), ctx.deviceState())
                        .map(next -> DeviceResult.consume(ctx.record().withState(next))).orElseGet(DeviceResult::pass);
                }

                /** TFC {@code BottomSupportedDeviceBlock.updateShape}. */
                @Override
                public DeviceResult<HotGlassState> neighbourChanged(DeviceContext<HotGlassState> ctx) {
                    glass.later(ctx.block());
                    return DeviceResult.pass();
                }

                @Override
                public void removed(DeviceContext<HotGlassState> ctx) {
                    glass.removed(ctx.block());
                }
            })
            .build();
    }

    static DeviceKind<BasinState> basin(CoolingGlass glass) {
        return DeviceKind.builder(CoolingGlass.BASIN, BasinState.CODEC, BasinState.FRESH)
            .removal(DeviceKind.RemoveBehaviour.NOOP)
            .handler(new DeviceHandler<>() {
                @Override
                public void removed(DeviceContext<BasinState> ctx) {
                    glass.removed(ctx.block());
                }
            })
            .build();
    }
}
