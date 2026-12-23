/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.packet.sign;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenSignEditor;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import dev.tfp.core.sign.SignColors;
import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignText;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.packet.display.OverlayDisplayPackets;
import dev.tfp.paper.sign.SignScreen;
import dev.tfp.paper.sign.SignTextWire;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;

/**
 * PAR-DECO-28: {@link SignTextWire} and {@link SignScreen} over PacketEvents.
 *
 * <p>Text display metadata of 1.21.4 to 1.21.11 (after the display indices of {@link OverlayDisplayPackets}): 15 billboard,
 * 16 brightness, 23 text, 24 line width, 25 background, 26 opacity, 27 flags. A text display hangs its lines, 10 font pixels
 * each at 1/40 block, above its origin and one pixel right of it.
 *
 * <p>The client opens the editor only on a sign block entity of its own, so it gets a vanilla sign (block and texts) at the
 * position first and the real block back when the editor closes.
 */
public final class SignPacketWire implements SignTextWire, SignScreen {
    static final int BRIGHTNESS = 16;
    static final int TEXT = 23;
    static final int LINE_WIDTH = 24;
    static final int BACKGROUND = 25;
    static final int FULL_BRIGHT = 15 << 4 | 15 << 20;
    private static final double DISPLAY_PIXEL = 0.025;
    private static final int LINE_HEIGHT = 10;
    /** Vanilla draws sign text up to 64 blocks away. */
    private static final float VIEW_RANGE = 1f;
    /** TFC's woods that vanilla has a sign for; the editor shows oak for the others. */
    private static final Set<String> VANILLA_WOODS = Set.of("acacia", "birch", "mangrove", "oak", "spruce");

    @Override
    public void spawn(Player viewer, int entityId, Block block, SignKind.Pose pose, SignText.Side side) {
        send(viewer, spawnPacket(entityId, new Vector3d(block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5), pose.yaw()));
        send(viewer, new WrapperPlayServerEntityMetadata(entityId, data(pose, side)));
    }

    @Override
    public void remove(Player viewer, int... entityIds) {
        if (entityIds.length > 0) {
            send(viewer, OverlayDisplayPackets.remove(entityIds));
        }
    }

    static WrapperPlayServerSpawnEntity spawnPacket(int entityId, Vector3d position, float yaw) {
        return new WrapperPlayServerSpawnEntity(entityId, Optional.of(UUID.randomUUID()), EntityTypes.TEXT_DISPLAY, position, 0f,
            yaw, yaw, 0, Optional.empty());
    }

    static List<EntityData<?>> data(SignKind.Pose pose, SignText.Side side) {
        float scale = (float) (pose.pixel() / DISPLAY_PIXEL);
        double bottom = pose.y() - 0.5 - SignText.LINES * LINE_HEIGHT / 2.0 * pose.pixel();
        return List.of(
            new EntityData<>(OverlayDisplayPackets.TRANSLATION, EntityDataTypes.VECTOR3F,
                new Vector3f((float) -pose.pixel(), (float) bottom, (float) pose.z())),
            new EntityData<>(OverlayDisplayPackets.SCALE, EntityDataTypes.VECTOR3F, new Vector3f(scale, scale, scale)),
            new EntityData<>(BRIGHTNESS, EntityDataTypes.INT, side.glowing() ? FULL_BRIGHT : -1),
            new EntityData<>(OverlayDisplayPackets.VIEW_RANGE, EntityDataTypes.FLOAT, VIEW_RANGE),
            new EntityData<>(TEXT, EntityDataTypes.ADV_COMPONENT, text(side)),
            new EntityData<>(LINE_WIDTH, EntityDataTypes.INT, 1000),
            new EntityData<>(BACKGROUND, EntityDataTypes.INT, 0));
    }

    /** The four lines as one text; a blank line is a space so that it keeps its height. */
    static Component text(SignText.Side side) {
        return Component.text(side.lines().stream().map(line -> line.isEmpty() ? " " : line).collect(Collectors.joining("\n")),
            TextColor.color(SignColors.rgb(side)));
    }

    /** The vanilla sign with the shape of ours. */
    static String vanillaSign(BlockStateRef state) {
        SignKind kind = SignKind.of(state.id()).orElseThrow();
        String wood = state.id().substring(state.id().lastIndexOf('/') + 1);
        String name = "minecraft:" + (VANILLA_WOODS.contains(wood) ? wood : "oak");
        Map<String, String> p = state.properties();
        return switch (kind) {
            case STANDING -> name + "_sign[rotation=" + p.get("rotation") + "]";
            case WALL -> name + "_wall_sign[facing=" + p.get("facing") + "]";
            case HANGING -> name + "_hanging_sign[attached=" + p.get("attached") + ",rotation=" + p.get("rotation") + "]";
            case WALL_HANGING -> name + "_wall_hanging_sign[facing=" + p.get("facing") + "]";
        };
    }

    @Override
    public void open(Player player, Block block, BlockStateRef state, SignText text, boolean front) {
        BlockData data = Bukkit.createBlockData(vanillaSign(state));
        Sign sign = (Sign) data.createBlockState();
        fill(sign.getSide(Side.FRONT), text.front());
        fill(sign.getSide(Side.BACK), text.back());
        Location at = block.getLocation();
        player.sendBlockChange(at, data);
        player.sendBlockUpdate(at, sign);
        send(player, new WrapperPlayServerOpenSignEditor(new Vector3i(block.getX(), block.getY(), block.getZ()), front));
    }

    private static void fill(SignSide to, SignText.Side side) {
        for (int i = 0; i < SignText.LINES; i++) {
            to.line(i, Component.text(side.lines().get(i)));
        }
        to.setColor(DyeColor.valueOf(side.color().toUpperCase(java.util.Locale.ROOT)));
        to.setGlowingText(side.glowing());
    }

    @Override
    public void close(Player player, Block block) {
        player.sendBlockChange(block.getLocation(), block.getBlockData());
    }

    private static void send(Player player, PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(player, packet);
    }
}
