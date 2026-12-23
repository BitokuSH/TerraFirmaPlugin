/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.chisel;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.chisel.ChiselMode;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.scheduler.Scheduler;
import dev.tfp.paper.testing.MockServerTest;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-TOOL-09 on MockBukkit: a stone pickaxe stands in for the chisel, an iron pickaxe for the hammer, a brick for the slab. */
class ChiselMockBukkitTest extends MockServerTest {
    private static final String RAW = "tfp:rock/raw/granite";
    private static final String SMOOTH = "tfp:rock/smooth/granite";

    private final FakeCustomBlocks blocks = new FakeCustomBlocks().known(RAW, SMOOTH, RAW + "_slab", RAW + "_stairs",
            SMOOTH + "_slab", SMOOTH + "_stairs", "tfp:dirt/loam");
    private final Services services = new Services();
    /** Block-owner tasks, run by {@link #settle}. */
    private final List<Runnable> queue = new ArrayList<>();
    private ChiselListener listener;
    private Block block;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        World world = server.addSimpleWorld("chisel");
        block = world.getBlockAt(0, 64, 0);
        blocks.place(block, BlockStateRef.of(RAW), false);
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.setLocation(new org.bukkit.Location(world, 0.5, 65, 0.5, 180f, 0f));
        player.getInventory().setItemInMainHand(new ItemStack(Material.STONE_PICKAXE));
        player.getInventory().setItemInOffHand(new ItemStack(Material.IRON_PICKAXE));
        listener = new ChiselListener(services, Runnable::run, (b, task) -> queue.add(task));
    }

    private PlayerInteractEvent click(BlockFace face, double y) {
        PlayerInteractEvent e = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK,
                player.getInventory().getItemInMainHand(), block, face, EquipmentSlot.HAND, new Vector(0.5, y, 0.5));
        listener.onInteract(e);
        return e;
    }

    private void run() {
        List<Runnable> tasks = List.copyOf(queue);
        queue.clear();
        tasks.forEach(Runnable::run);
    }

    /** {@link #run}, then ends the cooldown. */
    private void settle() {
        run();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!held.isEmpty()) {
            player.setCooldown(held, 0);
        }
    }

    private void chisel(BlockFace face, double y) {
        click(face, y);
        settle();
    }

    private BlockStateRef state() {
        return blocks.stateAt(block).orElseThrow();
    }

    private PlayerSwapHandItemsEvent swap() {
        PlayerSwapHandItemsEvent e = new PlayerSwapHandItemsEvent(player, player.getInventory().getItemInOffHand(),
                player.getInventory().getItemInMainHand());
        listener.onSwap(e);
        return e;
    }

    @Test
    void sneakSwapCyclesTheModesAndShowsThem() {
        assertThat(swap().isCancelled()).as("not sneaking: vanilla's swap").isFalse();
        player.setSneaking(true);
        assertThat(swap().isCancelled()).isTrue();
        assertThat(services.mode(player.getUniqueId())).isEqualTo(ChiselMode.SLAB);
        assertThat(player.nextActionBar()).isEqualTo(Component.text("slab"));
        swap();
        assertThat(services.mode(player.getUniqueId())).isEqualTo(ChiselMode.STAIR);
        swap();
        assertThat(services.mode(player.getUniqueId())).isEqualTo(ChiselMode.SMOOTH);
        player.getInventory().setItemInMainHand(new ItemStack(Material.STICK));
        assertThat(swap().isCancelled()).as("no chisel in the main hand").isFalse();
    }

    @Test
    void rawBecomesSmoothThenASlab() {
        PlayerInteractEvent e = click(BlockFace.UP, 1);
        assertThat(e.useItemInHand()).isEqualTo(Event.Result.DENY);
        assertThat(player.hasCooldown(player.getInventory().getItemInMainHand())).isTrue();
        assertThat(state().id()).as("applied on the owner thread, not in the event").isEqualTo(RAW);
        settle();
        assertThat(state()).isEqualTo(BlockStateRef.of(SMOOTH));
        assertThat(services.chiseled).containsExactly(SMOOTH);
        assertThat(player.getInventory().contains(Material.BRICK)).isFalse();

        services.setMode(player.getUniqueId(), ChiselMode.SLAB);
        chisel(BlockFace.NORTH, 0.8);
        assertThat(state()).isEqualTo(BlockStateRef.parse(SMOOTH + "_slab[type=top,waterlogged=false]"));
        assertThat(player.getInventory().contains(Material.BRICK)).as("the other half").isTrue();
        assertThat(services.damage).isEqualTo(2);
        assertThat(services.collapses).isEqualTo(2);
        assertThat(services.relights).as("only the slab stops being a full cube").isEqualTo(1);
    }

    @Test
    void stairsFaceThePlayerAndTurnToTheirNeighbour() {
        services.setMode(player.getUniqueId(), ChiselMode.STAIR);
        blocks.place(block.getRelative(BlockFace.NORTH),
                BlockStateRef.parse(RAW + "_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]"), false);
        chisel(BlockFace.UP, 1);
        assertThat(state()).isEqualTo(
                BlockStateRef.parse(RAW + "_stairs[facing=north,half=bottom,shape=outer_left,waterlogged=false]"));
    }

    @Test
    void aSecondClickDuringTheCooldownDoesNothing() {
        click(BlockFace.UP, 1);
        click(BlockFace.UP, 1);
        assertThat(queue).hasSize(1);
    }

    @Test
    void aStaleUseCostsNothing() {
        click(BlockFace.UP, 1);
        blocks.place(block, BlockStateRef.of("tfp:dirt/loam"), false);
        settle();
        assertThat(state().id()).isEqualTo("tfp:dirt/loam");
        blocks.place(block, BlockStateRef.of(RAW), false);
        click(BlockFace.UP, 1);
        player.getInventory().setItemInOffHand(null);
        settle();
        assertThat(state().id()).isEqualTo(RAW);
        assertThat(services.damage).isZero();
        assertThat(services.collapses).isZero();
    }

    @Test
    void noRecipePassesAndAMissingResultFails() {
        blocks.place(block, BlockStateRef.of("tfp:dirt/loam"), false);
        assertThat(click(BlockFace.UP, 1).useItemInHand()).isNotEqualTo(Event.Result.DENY);
        assertThat(player.nextActionBar()).isEqualTo(Component.translatable("tfc.chisel.no_recipe"));
        services.missing = true;
        blocks.place(block, BlockStateRef.of(RAW), false);
        assertThat(click(BlockFace.UP, 1).useItemInHand()).isEqualTo(Event.Result.DENY);
        assertThat(player.nextActionBar()).isEqualTo(Component.translatable("tfc.chisel.cannot_place"));
        assertThat(queue).isEmpty();
    }

    @Test
    void creativeKeepsTheChiselAndAdventureAndSpectatorDoNotChisel() {
        player.setGameMode(GameMode.CREATIVE);
        chisel(BlockFace.UP, 1);
        assertThat(state().id()).isEqualTo(SMOOTH);
        assertThat(services.damage).isZero();
        for (GameMode mode : List.of(GameMode.ADVENTURE, GameMode.SPECTATOR)) {
            player.setGameMode(mode);
            services.setMode(player.getUniqueId(), ChiselMode.SLAB);
            chisel(BlockFace.UP, 1);
            assertThat(state().id()).as(mode.name()).isEqualTo(SMOOTH);
        }
    }

    @Test
    void aHammerIsNeededAndABlocksOwnUseComesFirst() {
        player.getInventory().setItemInOffHand(null);
        chisel(BlockFace.UP, 1);
        player.getInventory().setItemInOffHand(new ItemStack(Material.IRON_PICKAXE));
        services.ownUse = true;
        chisel(BlockFace.UP, 1);
        assertThat(state().id()).isEqualTo(RAW);
        player.setSneaking(true);
        chisel(BlockFace.UP, 1);
        assertThat(state().id()).as("sneaking skips the block's use").isEqualTo(SMOOTH);
    }

    @Test
    void aRealCollapseAbortsTheUse() {
        services.setMode(player.getUniqueId(), ChiselMode.SLAB);
        services.collapse = new CompletableFuture<>();
        click(BlockFace.UP, 1);
        run();
        assertThat(state().id()).as("waits for the decision").isEqualTo(RAW);
        assertThat(services.damage).isZero();
        services.collapse.complete(true);
        run();
        assertThat(state()).isEqualTo(BlockStateRef.of(RAW));
        assertThat(player.getInventory().contains(Material.BRICK)).isFalse();
        assertThat(services.damage).isZero();
        assertThat(services.relights).isZero();
        assertThat(services.chiseled).isEmpty();
        assertThat(player.hasCooldown(player.getInventory().getItemInMainHand())).isFalse();
        assertThat(services.sounds).as("TFC's hit sound comes before its collapse check").isEqualTo(1);
    }

    @Test
    void aFakeOrNoCollapseChiselsOnceDecidedAndChecksAgain() {
        services.collapse = new CompletableFuture<>();
        chisel(BlockFace.UP, 1);
        services.collapse.complete(false);
        assertThat(state().id()).as("applied on the owner thread").isEqualTo(RAW);
        settle();
        assertThat(state().id()).isEqualTo(SMOOTH);
        assertThat(services.damage).isEqualTo(1);

        blocks.place(block, BlockStateRef.of(RAW), false);
        services.collapse = new CompletableFuture<>();
        chisel(BlockFace.UP, 1);
        player.getInventory().setItemInOffHand(null);
        services.collapse.complete(false);
        settle();
        assertThat(state().id()).as("the hammer is gone").isEqualTo(RAW);
        assertThat(services.damage).isEqualTo(1);
    }

    /** A scheduler that only queues {@code regionDelayed} tasks. */
    private Scheduler delayed() {
        return (Scheduler) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Scheduler.class}, (p, m, args) -> {
            assertThat(m.getName()).isEqualTo("regionDelayed");
            queue.add((Runnable) args[4]);
            return null;
        });
    }

    @Test
    void relightWaitsForTheServersLightAndSendsOnce() {
        block.getChunk().load();
        int[] light = {0};
        List<Block> sent = new ArrayList<>();
        ChiselRelight relight = new ChiselRelight(delayed(), b -> light[0], sent::add);
        relight.after(block);
        settle();
        assertThat(sent).isEmpty();
        light[0] = 15;
        settle();
        assertThat(sent).containsExactly(block);
        assertThat(queue).isEmpty();

        light[0] = 0;
        relight.after(block);
        int polls = 0;
        while (!queue.isEmpty()) {
            settle();
            polls++;
        }
        assertThat(polls).as("gives up in a dark place").isEqualTo((int) (ChiselRelight.MAX_TICKS / ChiselRelight.POLL_TICKS));
        assertThat(sent).hasSize(1);
    }

    private final class Services implements ChiselListener.ChiselServices {
        private final Map<UUID, ChiselMode> modes = new HashMap<>();
        private final List<String> chiseled = new ArrayList<>();
        private int damage;
        private int collapses;
        private CompletableFuture<Boolean> collapse = CompletableFuture.completedFuture(false);
        private int sounds;
        private int relights;
        private boolean missing;
        private boolean ownUse;

        @Override
        public boolean isChisel(ItemStack stack) {
            return stack.getType() == Material.STONE_PICKAXE;
        }

        @Override
        public boolean isHammer(ItemStack stack) {
            return stack.getType() == Material.IRON_PICKAXE;
        }

        @Override
        public ChiselMode mode(UUID id) {
            return modes.getOrDefault(id, ChiselMode.SMOOTH);
        }

        @Override
        public void setMode(UUID id, ChiselMode mode) {
            modes.put(id, mode);
        }

        @Override
        public Component modeMessage(Player p, ChiselMode mode) {
            return Component.text(mode.path());
        }

        @Override
        public BlockStateRef state(Block b) {
            return blocks.stateAt(b).orElse(BlockStateRef.of("minecraft:air"));
        }

        @Override
        public boolean hasOwnUse(Block b) {
            return ownUse;
        }

        @Override
        public Optional<Recipe> recipe(String id, ChiselMode mode) {
            if (!id.startsWith("tfp:rock/") || mode == ChiselMode.SMOOTH && !id.equals(RAW)) {
                return Optional.empty();
            }
            String result = switch (mode) {
                case SMOOTH -> SMOOTH;
                case SLAB -> id + "_slab";
                case STAIR -> id + "_stairs";
            };
            return Optional.of(new Recipe(mode.path(), BlockStateRef.of(result)));
        }

        @Override
        public boolean exists(String id) {
            return !missing && blocks.exists(id);
        }

        @Override
        public Optional<ItemStack> extraItem(Recipe recipe, ItemStack chisel) {
            return recipe.id().equals("slab") ? Optional.of(new ItemStack(Material.BRICK)) : Optional.empty();
        }

        @Override
        public CompletableFuture<Boolean> triggerCollapse(Block b) {
            collapses++;
            return collapse;
        }

        @Override
        public boolean place(Block b, BlockStateRef state) {
            return blocks.place(b, state, true);
        }

        @Override
        public void relight(Block b) {
            relights++;
        }

        @Override
        public void playHitSound(Block b) {
            sounds++;
        }

        @Override
        public void chiseled(Player p, BlockStateRef result) {
            chiseled.add(result.id());
        }

        @Override
        public void damage(Player p, ItemStack chisel) {
            damage++;
        }
    }
}
