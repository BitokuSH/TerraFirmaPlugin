/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.packet.sign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.injector.ChannelInjector;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.netty.NettyManager;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignText;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.packet.display.OverlayDisplayPackets;
import java.util.Map;
import java.util.stream.Collectors;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** PAR-DECO-28: golden values of the text display packets (field values, as OverlayDisplayPacketsTest). */
class SignPacketWireTest {
    private PacketEventsAPI<?> previous;

    private void install(ServerVersion version) {
        previous = PacketEvents.getAPI();
        ServerManager server = () -> version;
        PacketEvents.setAPI(new PacketEventsAPI<Object>() {
            @Override
            public boolean isLoaded() {
                return true;
            }

            @Override
            public void init() {
            }

            @Override
            public boolean isInitialized() {
                return true;
            }

            @Override
            public boolean isTerminated() {
                return false;
            }

            @Override
            public Object getPlugin() {
                return null;
            }

            @Override
            public ServerManager getServerManager() {
                return server;
            }

            @Override
            public ProtocolManager getProtocolManager() {
                return null;
            }

            @Override
            public PlayerManager getPlayerManager() {
                return null;
            }

            @Override
            public NettyManager getNettyManager() {
                return null;
            }

            @Override
            public ChannelInjector getInjector() {
                return null;
            }
        });
    }

    @AfterEach
    void restore() {
        PacketEvents.setAPI(previous);
    }

    enum Version {
        V1_21_11(ServerVersion.V_1_21_11), V26_3(ServerVersion.V_26_3);

        final ServerVersion server;

        Version(ServerVersion server) {
            this.server = server;
        }
    }

    @ParameterizedTest
    @EnumSource(value = ServerVersion.class, names = {"V_1_21_11", "V_26_3"})
    void theTextDisplayStandsWhereVanillaDrawsTheText(ServerVersion version) {
        install(version);
        WrapperPlayServerSpawnEntity spawn = SignPacketWire.spawnPacket(7, new Vector3d(1.5, 64.5, 2.5), 90f);
        assertThat(spawn.getEntityType()).isEqualTo(EntityTypes.TEXT_DISPLAY);
        assertThat(spawn.getYaw()).isEqualTo(90f);

        SignText.Side side = SignText.Side.EMPTY.withLine(1, "hello").withColor("red").withGlowing(true);
        Map<Integer, Object> data = SignPacketWire.data(SignKind.STANDING.textPose(0f, true), side).stream()
            .collect(Collectors.toMap(EntityData::getIndex, EntityData::getValue));
        Vector3f at = (Vector3f) data.get(OverlayDisplayPackets.TRANSLATION);
        assertThat(at.getX()).isEqualTo(-0.0104167f, within(1e-6f));
        assertThat(at.getY()).isEqualTo(0.125f, within(1e-6f));
        assertThat(at.getZ()).isEqualTo(0.0466667f, within(1e-6f));
        assertThat(((Vector3f) data.get(OverlayDisplayPackets.SCALE)).getX()).isEqualTo(0.4166667f, within(1e-6f));
        assertThat(data).containsEntry(SignPacketWire.BRIGHTNESS, SignPacketWire.FULL_BRIGHT)
            .containsEntry(SignPacketWire.BACKGROUND, 0);
        TextComponent text = (TextComponent) data.get(SignPacketWire.TEXT);
        assertThat(text.content()).isEqualTo(" \nhello\n \n ");
        assertThat(text.color()).isEqualTo(TextColor.color(0xFF0000));
    }

    @Test
    void theEditorShowsAVanillaSignOfTheSameShape() {
        assertThat(SignPacketWire.vanillaSign(BlockStateRef.parse("tfp:wood/sign/birch[rotation=5,waterlogged=true]")))
            .isEqualTo("minecraft:birch_sign[rotation=5]");
        assertThat(SignPacketWire.vanillaSign(
            BlockStateRef.parse("tfp:wood/hanging_sign/copper/kapok[attached=true,rotation=4,waterlogged=false]")))
            .isEqualTo("minecraft:oak_hanging_sign[attached=true,rotation=4]");
        assertThat(SignPacketWire.vanillaSign(BlockStateRef.parse("tfp:wood/wall_hanging_sign/copper/oak[facing=east]")))
            .isEqualTo("minecraft:oak_wall_hanging_sign[facing=east]");
    }
}
