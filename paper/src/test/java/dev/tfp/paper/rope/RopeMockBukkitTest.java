/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.rope;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.rope.RopeCell;
import dev.tfp.core.world.BlockPos;
import dev.tfp.core.world.Direction;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomItems;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.pipeline.CommitBudget;
import dev.tfp.paper.pipeline.RegionExecutor;
import dev.tfp.paper.scheduler.Scheduler;
import dev.tfp.paper.testing.MockServerTest;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-DECO-31 on MockBukkit with fakes of the CraftEngine adapter; the rope item is a string here. */
class RopeMockBukkitTest extends MockServerTest {
    static final int Y = 65;
    final FakeCustomBlocks blocks = new FakeCustomBlocks().known(RopeStates.ROPE, RopeStates.HANGING, RopeStates.STEEL_ANCHOR,
        "tfp:rock/spike/granite", "tfp:rock/rope_anchor/granite");
    final Deque<Runnable> queue = new ArrayDeque<>();
    final List<String> dropped = new ArrayList<>();
    final List<BooleanSupplier> knotChecks = new ArrayList<>();
    int knotsAlive;
    int hints;
    long nanos;
    RopeListener listener;
    PlayerMock player;
    World world;

    private static final CustomItems ITEMS = new CustomItems() {
        @Override
        public boolean exists(String id) {
            return true;
        }

        @Override
        public Optional<ItemStack> create(String id, int amount) {
            return Optional.of(new ItemStack(Material.STRING, amount));
        }

        @Override
        public Optional<String> idOf(ItemStack stack) {
            return stack != null && stack.getType() == Material.STRING ? Optional.of(RopeStates.ROPE_ITEM) : Optional.empty();
        }
    };

    /** A scheduler that queues everything, so that decisions really happen after the event. */
    private Scheduler scheduler() {
        return (Scheduler) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Scheduler.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "isOwner":
                    return true;
                case "cpu":
                    queue.add((Runnable) a[0]);
                    return null;
                case "entity":
                    queue.add((Runnable) a[1]);
                    return true;
                case "cpuExecutor":
                    return (Executor) queue::add;
                default:
                    throw new UnsupportedOperationException(m.getName());
            }
        });
    }

    @BeforeEach
    void build() {
        world = server.addSimpleWorld("r");
        RegionExecutor regions = new RegionExecutor() {
            @Override
            public void run(int chunkX, int chunkZ, Runnable task) {
                queue.add(task);
            }

            @Override
            public void runNextTick(int chunkX, int chunkZ, Runnable task) {
                queue.add(task);
            }

            @Override
            public boolean isOwner(int chunkX, int chunkZ) {
                return true;
            }
        };
        RopeService ropes = new RopeService(blocks, ITEMS, scheduler(), w -> regions, new CommitBudget(Long.MAX_VALUE / 4, System::nanoTime),
            b -> b.getType() == Material.STONE ? RopeCell.SOLID : b.getType() == Material.WATER ? RopeCell.FLUID : RopeCell.AIR,
            (b, state) -> dropped.add(state.id()));
        Knots knots = (anchor, holder, check, untied) -> {
            knotsAlive++;
            knotChecks.add(check);
            return new Knots.Knot() {
                @Override
                public void remove() {
                    knotsAlive--;
                }

                @Override
                public boolean is(Entity entity) {
                    return false;
                }
            };
        };
        listener = new RopeListener(ropes, blocks, ITEMS, knots, p -> hints++, (b, task) -> queue.add(task), () -> nanos);
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        world.loadChunk(0, 0);
        world.loadChunk(-1, 0);
        // a ledge: ground at x <= 1, a shaft of four blocks from x = 2 east of it
        for (int x = -2; x <= 8; x++) {
            world.getBlockAt(x, Y, 0).setType(Material.AIR);
            for (int y = Y - 8; y < Y; y++) {
                world.getBlockAt(x, y, 0).setType(x <= 1 || y < Y - 4 ? Material.STONE : Material.AIR);
            }
        }
        blocks.place(at(0, Y), BlockStateRef.of(RopeStates.STEEL_ANCHOR,
            Map.of("facing", "north", "has_rope", "false", "waterlogged", "false")), false);
        player.teleport(new Location(world, -0.5, Y, 0.5, -90f, 0f)); // facing east
    }

    private Block at(int x, int y) {
        return world.getBlockAt(x, y, 0);
    }

    private String state(int x, int y) {
        return blocks.stateAt(at(x, y)).map(BlockStateRef::toString).orElse("none");
    }

    private void settle() {
        while (!queue.isEmpty()) {
            queue.poll().run();
        }
    }

    private void hold(int count) {
        player.getInventory().setItemInMainHand(count == 0 ? null : new ItemStack(Material.STRING, count));
    }

    private int held() {
        ItemStack s = player.getInventory().getItemInMainHand();
        return s.getType() == Material.STRING ? s.getAmount() : 0;
    }

    private PlayerInteractEvent click(Block block) {
        nanos += 1_000_000_000L;
        PlayerInteractEvent e = new PlayerInteractEvent(player, block == null ? Action.RIGHT_CLICK_AIR : Action.RIGHT_CLICK_BLOCK,
            player.getInventory().getItemInMainHand(), block, BlockFace.UP, EquipmentSlot.HAND);
        listener.onUse(e);
        return e;
    }

    private void throwRope(int count) {
        hold(count);
        click(at(0, Y));
        click(null);
        settle();
    }

    @Test
    void theSecondClickThrowsTheRopeOverTheLedgeAndDownTheShaft() {
        hold(10);
        click(at(0, Y));
        assertThat(knotsAlive).isEqualTo(1);
        assertThat(hints).isEqualTo(1);
        assertThat(knotChecks.getFirst().getAsBoolean()).isTrue();

        click(null);
        assertThat(state(1, Y)).as("decided async").isEqualTo("none");
        settle();

        assertThat(knotsAlive).isZero();
        assertThat(state(0, Y)).contains("facing=east").contains("has_rope=true");
        assertThat(state(1, Y)).isEqualTo("tfp:rope[ascending=false,facing=west]");
        for (int y = Y - 1; y > Y - 4; y--) {
            assertThat(state(2, y)).isEqualTo("tfp:hanging_rope[facing=west]");
        }
        assertThat(state(2, Y - 4)).as("the last rope lies against the shaft's floor").isEqualTo("tfp:rope[ascending=true,facing=west]");
        assertThat(state(3, Y - 4)).isEqualTo("tfp:rope[ascending=false,facing=west]");
        assertThat(held()).as("one item per rope").isEqualTo(10 - (blocks.placed().size() - 1));
    }

    @Test
    void sneakingLetsGoWithoutThrowingAndOneClickNeverDoesBoth() {
        hold(5);
        click(at(0, Y));
        nanos -= 1_000_000_000L; // the item half of the same click
        click(null);
        assertThat(knotsAlive).isEqualTo(1);

        player.setSneaking(true);
        click(null);
        settle();

        assertThat(knotsAlive).isZero();
        assertThat(blocks.placed()).hasSize(1);
        assertThat(held()).isEqualTo(5);
    }

    @Test
    void anAnchorWithRopeGivesItBackWhenUsed() {
        throwRope(4);
        assertThat(held()).isZero();
        assertThat(blocks.placed()).hasSize(5);

        PlayerInteractEvent e = click(at(0, Y));
        settle();

        assertThat(e.useInteractedBlock()).isEqualTo(org.bukkit.event.Event.Result.DENY);
        assertThat(blocks.placed()).hasSize(1);
        assertThat(state(0, Y)).contains("has_rope=false");
        assertThat(player.getInventory().all(Material.STRING).values().stream().mapToInt(ItemStack::getAmount).sum()).isEqualTo(4);
        assertThat(dropped).isEmpty();
    }

    @Test
    void creativeThrowsForFreeAndGetsNothingBack() {
        player.setGameMode(GameMode.CREATIVE);
        throwRope(4);
        assertThat(held()).isEqualTo(4);
        assertThat(blocks.placed()).hasSize(5);

        click(at(0, Y));
        settle();

        assertThat(blocks.placed()).hasSize(1);
        assertThat(held()).isEqualTo(4);
    }

    @Test
    void breakingARopeDropsEverythingThatHungOnIt() {
        throwRope(6);
        assertThat(blocks.placed()).hasSize(7);

        Block first = at(1, Y);
        listener.onBreak(new BlockBreakEvent(first, player));
        blocks.remove(first);
        settle();

        assertThat(blocks.placed()).as("only the anchor is left").hasSize(1);
        assertThat(state(0, Y)).contains("has_rope=false");
        assertThat(dropped).as("the broken rope drops through the break itself").hasSize(5)
            .containsOnly(RopeStates.ROPE, RopeStates.HANGING);
    }

    @Test
    void anAnchorThatLosesItsSupportFallsWithItsRope() {
        throwRope(3);
        at(0, Y - 1).setType(Material.AIR);

        listener.onPhysics(new org.bukkit.event.block.BlockPhysicsEvent(at(0, Y), at(0, Y).getBlockData()));
        settle();

        assertThat(blocks.placed()).isEmpty();
        assertThat(dropped).hasSize(4).contains(RopeStates.STEEL_ANCHOR);
    }

    @Test
    void aBlockPlacedInTheWayAfterTheDecisionStopsTheRope() {
        hold(10);
        click(at(0, Y));
        click(null);
        at(2, Y - 2).setType(Material.STONE);
        settle();

        assertThat(blocks.placed()).as("the anchor, one flat rope and one hanging rope").hasSize(3);
        assertThat(held()).isEqualTo(8);
    }

    @Test
    void aWetAnchorOrADistantOneIsNotTied() {
        blocks.place(at(0, Y), BlockStateRef.of(RopeStates.STEEL_ANCHOR,
            Map.of("facing", "north", "has_rope", "false", "waterlogged", "true")), false);
        hold(5);
        click(at(0, Y));
        assertThat(knotsAlive).isZero();
    }

    @Test
    void theKnotGivesWayWhenTheHolderWalksOff() {
        hold(5);
        click(at(0, Y));
        player.teleport(new Location(world, -12, Y, 0.5));
        click(null);
        settle();
        assertThat(blocks.placed()).as("out of throwing reach").hasSize(1);
        assertThat(knotChecks.getFirst().getAsBoolean()).isTrue();

        player.teleport(new Location(world, -20, Y, 0.5));
        assertThat(knotChecks.getFirst().getAsBoolean()).isFalse();
    }

    /** The narrow snapshot must decide exactly like the whole world, whatever the terrain. */
    @Test
    void theSnapshotHoldsEveryBlockAThrowReads() {
        java.util.Random random = new java.util.Random(31);
        for (int run = 0; run < 3000; run++) {
            Map<BlockPos, RopeCell> terrain = new java.util.HashMap<>();
            int height = 0;
            for (int x = 0; x <= 24; x++) {
                height += random.nextInt(4) == 0 ? random.nextInt(9) - 6 : 0;
                for (int y = -80; y <= 20; y++) {
                    boolean hole = random.nextInt(60) == 0;
                    terrain.put(new BlockPos(x, y, 0), y < (x == 0 ? 0 : height) != hole ? RopeCell.SOLID
                        : random.nextInt(80) == 0 ? RopeCell.FLUID : RopeCell.AIR);
                }
            }
            BlockPos origin = new BlockPos(0, 0, 0);
            int count = 1 + random.nextInt(20);
            ThrowSnapshot snap = ThrowSnapshot.capture(origin, Direction.EAST, count, terrain::get);
            var expected = dev.tfp.core.rope.RopeRules.throwRope((x, y, z) -> terrain.getOrDefault(new BlockPos(x, y, z), RopeCell.SOLID),
                0, 0, 0, Direction.EAST, count, true);
            var actual = dev.tfp.core.rope.RopeRules.throwRope(snap::get, 0, 0, 0, Direction.EAST, count, true);
            assertThat(actual).as("run " + run).isEqualTo(expected);
        }
    }

    @Test
    void directionsFollowTheYaw() {
        assertThat(List.of(RopeListener.direction(0), RopeListener.direction(90), RopeListener.direction(-180), RopeListener.direction(-90),
            RopeListener.direction(44))).containsExactly(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH);
    }

    @Test
    void aRopeThrownFromASpikeTipMakesARockAnchorAndRecallGivesTheSpikeBack() {
        blocks.place(at(0, Y), BlockStateRef.of("tfp:rock/spike/granite", Map.of("part", "tip", "waterlogged", "false")), false);
        throwRope(4);

        assertThat(state(0, Y)).isEqualTo("tfp:rock/rope_anchor/granite[facing=east,waterlogged=false]");
        assertThat(state(1, Y)).startsWith("tfp:rope[");

        hold(0);
        click(at(0, Y));
        settle();

        assertThat(state(0, Y)).isEqualTo("tfp:rock/spike/granite[part=tip,waterlogged=false]");
    }
}
