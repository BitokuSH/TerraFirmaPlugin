/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCStandingSignBlock.java @ c3b4d9536
 */
package dev.tfp.paper.sign;

import dev.tfp.core.sign.SignKind;
import dev.tfp.paper.integration.BlockVisuals;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.module.FeatureModule;
import dev.tfp.paper.module.ModuleContext;
import dev.tfp.paper.packet.PacketLayers;
import dev.tfp.paper.packet.sign.SignPacketHandler;
import dev.tfp.paper.packet.sign.SignPacketWire;
import dev.tfp.paper.scheduler.Scheduler;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;
import org.bukkit.Bukkit;
import org.bukkit.UnsafeValues;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/**
 * The sign runtime: placement (PAR-DECO-25), support, the editor, dye, ink and wax, and the text displays (PAR-DECO-28).
 * Without PacketEvents a sign can be placed but not written on.
 */
public final class SignModule implements FeatureModule {
    public static final String ID = "sign";
    /** First id of our own range when the server has no shared entity id counter (26.x), clear of the other display ranges. */
    private static final int OWN_ID_BASE = 0x74000000;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void enable(ModuleContext context) {
        CustomBlocks blocks = context.integrations().customBlocks();
        CustomItems items = context.integrations().customItems();
        Scheduler scheduler = context.scheduler();
        SignSupport support = new SignSupport(blocks, scheduler, SignSupport.Faces.WORLD, (block, state) ->
            SignKind.of(state.id()).flatMap(kind -> items.create(kind.itemId(state.id()), 1)).ifPresent(stack ->
                block.getWorld().dropItemNaturally(block.getLocation().toCenterLocation(), stack)));
        context.listen(support);

        SignTexts texts = null;
        SignEditor editor = null;
        if (context.plugin().getServer().getPluginManager().getPlugin(PacketLayers.PACKETEVENTS) == null) {
            context.logger().warning("Signs: PacketEvents is not installed; signs cannot be written on");
        } else {
            SignPacketWire wire = new SignPacketWire();
            texts = new SignTexts(blocks, new SignTextStore(context.chunkData()), wire, entityIds(), scheduler,
                chunk -> chunk.getWorld().getPlayersSeeingChunk(chunk.getX(), chunk.getZ()));
            editor = new SignEditor(texts, wire, scheduler);
            context.packets().register(new SignPacketHandler(editor::submit, texts::showsAny, texts::blockSent));
            context.listen(texts);
            context.listen(editor);
            context.listen(new SignUseListener(texts, editor, items));
        }
        SignTexts shown = texts;
        SignEditor writing = editor;
        context.listen(new SignPlacementListener(blocks, scheduler, (block, next) -> {
            BlockVisuals visuals = context.integrations().blockVisuals();
            visuals.blockData(next).ifPresent(d -> block.setBlockData(d, false));
        }, support::beamAxis, (player, block) -> placed(shown, writing, player, block)));
    }

    private static void placed(SignTexts texts, SignEditor editor, Player player, Block block) {
        if (texts != null) {
            texts.clear(block);
            editor.open(player, block, true);
        }
    }

    /** The server's entity id counter ({@code UnsafeValues#nextEntityId}, 1.21.x) or our own range, as the ore overlays do. */
    @SuppressWarnings("deprecation")
    private static IntSupplier entityIds() {
        try {
            Object unsafe = Bukkit.getUnsafe();
            Method next = UnsafeValues.class.getMethod("nextEntityId");
            if ((int) next.invoke(unsafe) > 0) {
                return () -> {
                    try {
                        return (int) next.invoke(unsafe);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                };
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // no shared counter: our own range
        }
        AtomicInteger own = new AtomicInteger();
        return () -> OWN_ID_BASE + (own.incrementAndGet() & 0xFFFFFF);
    }
}
