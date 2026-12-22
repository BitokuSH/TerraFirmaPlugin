/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.sign;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientUpdateSign;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange;
import dev.tfp.paper.packet.PacketContext;
import dev.tfp.paper.packet.PacketDecision;
import dev.tfp.paper.packet.PacketHandler;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;

/**
 * PAR-DECO-28: takes the sign update packets that answer {@link SignEditor} (the server knows no sign there) and passes the
 * positions of changed blocks to {@link SignTexts#blockSent}. Netty thread; no world access.
 */
final class SignPacketHandler implements PacketHandler {
    static final String NAME = "sign";

    private final SignEditor editor;
    private final SignTexts texts;

    SignPacketHandler(SignEditor editor, SignTexts texts) {
        this.editor = editor;
        this.texts = texts;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<String> receiveTypes() {
        return Set.of("UPDATE_SIGN");
    }

    @Override
    public Set<String> sendTypes() {
        return Set.of("BLOCK_CHANGE", "MULTI_BLOCK_CHANGE");
    }

    @Override
    public PacketDecision onReceive(PacketContext packet) {
        UUID player = packet.playerId();
        if (player == null) {
            return PacketDecision.PASS;
        }
        WrapperPlayClientUpdateSign w = new WrapperPlayClientUpdateSign(packet.nativeEvent(PacketReceiveEvent.class));
        Vector3i p = w.getBlockPosition();
        return editor.submit(player, p.getX(), p.getY(), p.getZ(), Arrays.asList(w.getTextLines()))
            ? PacketDecision.CANCEL : PacketDecision.PASS;
    }

    @Override
    public PacketDecision onSend(PacketContext packet) {
        if (!texts.showsAny()) {
            return PacketDecision.PASS;
        }
        PacketSendEvent event = packet.nativeEvent(PacketSendEvent.class);
        if (packet.packetType().equals("BLOCK_CHANGE")) {
            Vector3i p = new WrapperPlayServerBlockChange(event).getBlockPosition();
            texts.blockSent(p.getX(), p.getY(), p.getZ());
        } else {
            for (WrapperPlayServerMultiBlockChange.EncodedBlock b : new WrapperPlayServerMultiBlockChange(event).getBlocks()) {
                texts.blockSent(b.getX(), b.getY(), b.getZ());
            }
        }
        return PacketDecision.PASS;
    }
}
