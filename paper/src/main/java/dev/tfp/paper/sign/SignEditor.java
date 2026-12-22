/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.sign;

import dev.tfp.core.sign.SignFont;
import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignText;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.scheduler.Scheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * PAR-DECO-28: who is writing on which sign (vanilla {@code SignBlockEntity.playerWhoMayEdit}). One editor per sign and per
 * player; the client always answers with the update packet when the screen closes.
 */
final class SignEditor implements Listener {
    /** The client applies a block change at a clicked position only after the click is acknowledged, at the end of the tick. */
    static final long OPEN_DELAY = 2;
    /** Vanilla lets go of a sign at 4 blocks beyond the reach (4.5); a little more here for the box edges. */
    private static final double MAX_DISTANCE = 10;

    private record Session(SignTexts.Pos pos, boolean front) {
    }

    private final SignTexts texts;
    private final SignScreen screen;
    private final Scheduler scheduler;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    SignEditor(SignTexts texts, SignScreen screen, Scheduler scheduler) {
        this.texts = texts;
        this.screen = screen;
        this.scheduler = scheduler;
    }

    /** Opens the editor of a side shortly after. Region thread of the block. */
    void open(Player player, Block block, boolean front) {
        Session session = new Session(SignTexts.Pos.of(block), front);
        sessions.put(player.getUniqueId(), session);
        scheduler.regionDelayed(block.getWorld(), block.getX() >> 4, block.getZ() >> 4, OPEN_DELAY, () -> {
            Optional<BlockStateRef> state = texts.sign(block);
            SignText text = texts.get(block);
            if (state.isEmpty() || text.waxed() || !player.isOnline() || !near(player, block)) {
                sessions.remove(player.getUniqueId(), session);
            } else if (session.equals(sessions.get(player.getUniqueId()))) {
                screen.open(player, block, state.get(), text, front);
            }
        });
    }

    /** Whether someone else has the editor of this sign open. */
    boolean otherEditing(Player player, Block block) {
        SignTexts.Pos pos = SignTexts.Pos.of(block);
        for (Map.Entry<UUID, Session> e : sessions.entrySet()) {
            if (e.getValue().pos().equals(pos) && !e.getKey().equals(player.getUniqueId())) {
                Player other = Bukkit.getPlayer(e.getKey());
                if (other != null && near(other, block)) {
                    return true;
                }
                sessions.remove(e.getKey(), e.getValue());
            }
        }
        return false;
    }

    private static boolean near(Player player, Block block) {
        return player.getWorld().equals(block.getWorld())
            && player.getLocation().distanceSquared(block.getLocation().toCenterLocation()) <= MAX_DISTANCE * MAX_DISTANCE;
    }

    /**
     * The client's sign update packet. Any thread.
     *
     * @return whether it answers one of our editors (the server must not see it then)
     */
    boolean submit(UUID player, int x, int y, int z, List<String> lines) {
        Session session = sessions.get(player);
        if (session == null) {
            return false;
        }
        SignTexts.Pos pos = session.pos();
        if (pos.x() != x || pos.y() != y || pos.z() != z || !sessions.remove(player, session)) {
            return false;
        }
        World world = Bukkit.getWorld(pos.world());
        if (world != null) {
            List<String> copy = new ArrayList<>(lines);
            scheduler.region(world, x >> 4, z >> 4, () -> {
                Player writer = Bukkit.getPlayer(player);
                if (writer != null && world.isChunkLoaded(x >> 4, z >> 4)) {
                    write(writer, world.getBlockAt(x, y, z), session.front(), copy);
                }
            });
        }
        return true;
    }

    /** {@code SignBlockEntity.updateSignText}. Region thread of the block. */
    private void write(Player player, Block block, boolean front, List<String> raw) {
        if (!player.getWorld().equals(block.getWorld())) {
            return;
        }
        screen.close(player, block);
        Optional<BlockStateRef> state = texts.sign(block);
        SignText text = texts.get(block);
        if (state.isEmpty() || text.waxed() || !near(player, block)) {
            return;
        }
        int width = SignKind.of(state.get().id()).orElseThrow().lineWidth();
        List<Component> lines = new ArrayList<>();
        SignText.sanitize(raw, SignFont::width, width).forEach(line -> lines.add(Component.text(line)));
        SignChangeEvent event = new SignChangeEvent(block, player, lines, front ? Side.FRONT : Side.BACK);
        if (!event.callEvent()) {
            return;
        }
        List<String> accepted = event.lines().stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
        SignText.Side old = text.side(front);
        SignText.Side side = new SignText.Side(SignText.sanitize(accepted, SignFont::width, width), old.color(), old.glowing());
        if (!side.equals(old)) {
            texts.put(block, state.get(), text.withSide(front, side));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }
}
