/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.sign;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.sign.SignKind;
import dev.tfp.core.sign.SignText;
import dev.tfp.paper.blockdata.InMemoryChunkDataStore;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-DECO-28: writing, dye, wax, the shown text and the support of signs. */
class SignRuntimeMockBukkitTest extends MockServerTest {
    private static final String STANDING = "tfp:wood/sign/oak";
    private static final String HANGING = "tfp:wood/hanging_sign/copper/oak";
    private static final String WALL_HANGING = "tfp:wood/wall_hanging_sign/copper/oak";

    /** What each client shows, by entity id. */
    private final Map<Integer, SignText.Side> shown = new HashMap<>();
    private final List<String> screens = new ArrayList<>();
    private final List<String> drops = new ArrayList<>();
    private final FakeCustomBlocks blocks = new FakeCustomBlocks().known(STANDING, HANGING, WALL_HANGING);
    private final InMemoryChunkDataStore data = new InMemoryChunkDataStore();
    private World world;
    private Block block;
    private PlayerMock player;
    private SignTexts texts;
    private SignEditor editor;
    private SignUseListener use;
    private SignSupport support;

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("signs");
        world.getChunkAt(0, 0).load();
        block = world.getBlockAt(4, 64, 4);
        blocks.place(block, BlockStateRef.parse(STANDING + "[rotation=0,waterlogged=false]"), true);
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(new Location(world, 4.5, 64, 6.5)); // south of it: before the front
        texts = texts();
        SignScreen screen = new SignScreen() {
            @Override
            public void open(Player p, Block b, BlockStateRef state, SignText text, boolean front) {
                screens.add("open " + front);
            }

            @Override
            public void close(Player p, Block b) {
                screens.add("close");
            }
        };
        editor = new SignEditor(texts, screen, new SignScheduler());
        use = new SignUseListener(texts, editor, new FakeCustomItems());
        support = new SignSupport(blocks, new SignScheduler(), new SignSupport.Faces() {
            @Override
            public boolean solid(Block b) {
                return b.getType() == Material.STONE;
            }

            @Override
            public boolean sturdy(Block b, BlockFace face, BlockSupport kind) {
                return b.getType() == Material.STONE;
            }
        }, (b, state) -> drops.add(state.id()));
    }

    private SignTexts texts() {
        AtomicInteger ids = new AtomicInteger();
        SignTextWire wire = new SignTextWire() {
            @Override
            public void spawn(Player viewer, int entityId, Block b, SignKind.Pose pose, SignText.Side side) {
                shown.put(entityId, side);
            }

            @Override
            public void remove(Player viewer, int... entityIds) {
                for (int id : entityIds) {
                    shown.remove(id);
                }
            }
        };
        return new SignTexts(blocks, new SignTextStore(data), wire, ids::incrementAndGet, new SignScheduler(),
            c -> List.of(player));
    }

    private PlayerInteractEvent click(ItemStack held) {
        player.getInventory().setItemInMainHand(held);
        PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, held, block, BlockFace.SOUTH,
            EquipmentSlot.HAND);
        use.onUse(event);
        return event;
    }

    private boolean submit(String... lines) {
        return editor.submit(player.getUniqueId(), 4, 64, 4, List.of(lines));
    }

    private void write(String line) {
        click(null);
        assertThat(submit(line, "", "", "")).isTrue();
    }

    @Test
    void writingShowsTheTextAndSurvivesAReload() {
        assertThat(submit("stray")).as("no editor open").isFalse();
        click(null);
        assertThat(screens).containsExactly("open true");
        assertThat(submit("hello", "", "", "")).isTrue();
        assertThat(screens).containsExactly("open true", "close");
        assertThat(shown.values()).singleElement().satisfies(s -> assertThat(s.lines()).startsWith("hello"));
        assertThat(submit("again")).as("the editor is closed").isFalse();

        shown.clear();
        texts().chunkSent(player, block.getChunk());
        assertThat(shown.values()).singleElement().satisfies(s -> assertThat(s.lines()).startsWith("hello"));
    }

    @Test
    void theBackIsItsOwnSide() {
        write("front");
        player.teleport(new Location(world, 4.5, 64, 2.5));
        write("back");
        assertThat(texts.get(block).front().lines()).startsWith("front");
        assertThat(texts.get(block).back().lines()).startsWith("back");
        assertThat(shown).hasSize(2);
    }

    @Test
    void dyeAndGlowChangeTheShownTextAndUseOneItem() {
        write("hello");
        assertThat(click(new ItemStack(Material.RED_DYE, 2)).isCancelled()).isTrue();
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(1);
        click(new ItemStack(Material.GLOW_INK_SAC));
        assertThat(player.getInventory().getItemInMainHand().getType()).isEqualTo(Material.AIR);
        assertThat(shown.values()).singleElement().satisfies(s -> {
            assertThat(s.color()).isEqualTo("red");
            assertThat(s.glowing()).isTrue();
        });
    }

    @Test
    void aWaxedSignRefusesEdits() {
        click(new ItemStack(Material.HONEYCOMB));
        assertThat(texts.get(block).waxed()).isTrue();
        assertThat(click(null).isCancelled()).isTrue();
        assertThat(screens).isEmpty();
        assertThat(submit("no")).isFalse();
    }

    @Test
    void onePlayerWritesAtATime() {
        click(null);
        PlayerMock other = server.addPlayer();
        other.teleport(player.getLocation());
        assertThat(editor.otherEditing(other, block)).isTrue();
        assertThat(editor.otherEditing(player, block)).isFalse();
        player.teleport(new Location(world, 100, 64, 100));
        assertThat(editor.otherEditing(other, block)).isFalse();
    }

    @Test
    void aCancelledSignChangeKeepsTheText() {
        Listener deny = new Listener() {
            @EventHandler
            public void on(SignChangeEvent event) {
                event.setCancelled(true);
            }
        };
        server.getPluginManager().registerEvents(deny, MockBukkit.createMockPlugin());
        write("hello");
        assertThat(texts.get(block)).isEqualTo(SignText.EMPTY);
        assertThat(shown).isEmpty();
    }

    @Test
    void aSignThatIsGoneLosesItsText() {
        write("hello");
        texts.blockSent(4, 64, 4);
        assertThat(shown).as("still there").hasSize(1);
        blocks.remove(block);
        texts.blockSent(4, 64, 4);
        assertThat(shown).isEmpty();
        assertThat(texts.showsAny()).isFalse();
        assertThat(texts.get(block)).isEqualTo(SignText.EMPTY);
    }

    @Test
    void aStandingSignFallsWithItsFloorAndAWallHangingSignStays() {
        Block floor = block.getRelative(BlockFace.DOWN);
        floor.setType(Material.STONE);
        support.check(block);
        assertThat(blocks.stateAt(block)).isPresent();
        floor.setType(Material.AIR);
        support.onBreak(new BlockBreakEvent(floor, player));
        assertThat(blocks.stateAt(block)).isEmpty();
        assertThat(drops).containsExactly(STANDING);

        blocks.place(block, BlockStateRef.parse(WALL_HANGING + "[facing=north,waterlogged=false]"), true);
        support.check(block);
        assertThat(blocks.stateAt(block)).isPresent();
    }

    @Test
    void aChainOfHangingSignsFallsTogether() {
        Block above = block.getRelative(BlockFace.UP);
        blocks.place(above, BlockStateRef.parse(HANGING + "[rotation=0,attached=false,waterlogged=true]"), true);
        blocks.place(block, BlockStateRef.parse(HANGING + "[rotation=0,attached=false,waterlogged=false]"), true);
        support.check(block);
        assertThat(drops).isEmpty();
        support.check(above);
        assertThat(drops).containsExactly(HANGING, HANGING);
        assertThat(above.getType()).as("the water stays").isEqualTo(Material.WATER);
    }

    @Test
    void aWallHangingSignNeedsAnEndOfItsBeamHeld() {
        blocks.place(block, BlockStateRef.parse(WALL_HANGING + "[facing=north,waterlogged=false]"), true);
        Block wall = block.getRelative(BlockFace.EAST);
        assertThat(place(wall).isCancelled()).isTrue();
        wall.setType(Material.STONE);
        assertThat(place(wall).isCancelled()).isFalse();
        assertThat(support.beamAxis(block, wall, 0f)).isEqualTo("x");
        assertThat(support.beamAxis(block, block.getRelative(BlockFace.NORTH), 0f)).as("clicked across").isNull();
        wall.setType(Material.AIR);
        blocks.place(wall, BlockStateRef.parse(WALL_HANGING + "[facing=south,waterlogged=false]"), true);
        assertThat(support.beamAxis(block, wall, 0f)).as("beside a sign in line").isEqualTo("x");
    }

    private BlockPlaceEvent place(Block against) {
        BlockPlaceEvent event = new BlockPlaceEvent(block, block.getState(), against, new ItemStack(Material.STONE), player, true,
            EquipmentSlot.HAND);
        support.onPlace(event);
        return event;
    }
}
