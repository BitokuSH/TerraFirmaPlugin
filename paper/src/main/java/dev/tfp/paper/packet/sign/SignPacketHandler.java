/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.packet.sign;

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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * PAR-DECO-28: takes the sign update packets that answer the sign editor (the server knows no sign there) and passes the
 * positions of changed blocks to the text displays. Netty thread; no world access.
 */
public final class SignPacketHandler implements PacketHandler {
    static final String NAME = "sign";

    /** The editor's side of an {@code UPDATE_SIGN}: true when it answers an open editor. */
    public interface Submit {
        boolean submit(UUID player, int x, int y, int z, List<String> lines);
    }

    /** A block the server sent to a client. */
    public interface BlockSent {
        void blockSent(int x, int y, int z);
    }

    private final Submit editor;
    private final BooleanSupplier showsAny;
    private final BlockSent sent;

    public SignPacketHandler(Submit editor, BooleanSupplier showsAny, BlockSent sent) {
        this.editor = editor;
        this.showsAny = showsAny;
        this.sent = sent;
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
        if (!showsAny.getAsBoolean()) {
            return PacketDecision.PASS;
        }
        PacketSendEvent event = packet.nativeEvent(PacketSendEvent.class);
        if (packet.packetType().equals("BLOCK_CHANGE")) {
            Vector3i p = new WrapperPlayServerBlockChange(event).getBlockPosition();
            sent.blockSent(p.getX(), p.getY(), p.getZ());
        } else {
            for (WrapperPlayServerMultiBlockChange.EncodedBlock b : new WrapperPlayServerMultiBlockChange(event).getBlocks()) {
                sent.blockSent(b.getX(), b.getY(), b.getZ());
            }
        }
        return PacketDecision.PASS;
    }
}
