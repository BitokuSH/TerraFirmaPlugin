/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.bed;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.bed.ThatchBedRules;
import dev.tfp.core.device.ItemBlob;
import dev.tfp.core.world.Direction;
import dev.tfp.paper.blockdata.ChunkDataKey;
import dev.tfp.paper.blockdata.ChunkDataStore;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.testing.MockServerTest;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Bed;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-DECO-34 on MockBukkit. Stand-ins: hay block = thatch, leather = large raw hide. */
class BedMockBukkitTest extends MockServerTest {
    static final class MemoryChunks implements ChunkDataStore {
        final Map<String, byte[]> data = new HashMap<>();

        private static String key(Chunk c, ChunkDataKey<?> k) {
            return c.getX() + "," + c.getZ() + "," + k.id();
        }

        @Override
        public Optional<byte[]> read(Chunk chunk, ChunkDataKey<?> key) {
            return Optional.ofNullable(data.get(key(chunk, key)));
        }

        @Override
        public void write(Chunk chunk, ChunkDataKey<?> key, byte[] bytes) {
            data.put(key(chunk, key), bytes);
        }

        @Override
        public void remove(Chunk chunk, ChunkDataKey<?> key) {
            data.remove(key(chunk, key));
        }

        @Override
        public Set<String> ids(Chunk chunk) {
            return Set.of();
        }
    }

    static final class TableCodec implements StackCodec {
        final List<ItemStack> table = new ArrayList<>();

        @Override
        public ItemBlob encode(ItemStack stack) {
            table.add(stack.clone());
            return ItemBlob.of(ByteBuffer.allocate(4).putInt(table.size() - 1).array());
        }

        @Override
        public ItemStack decode(ItemBlob blob) {
            return table.get(ByteBuffer.wrap(blob.bytes()).getInt()).clone();
        }
    }

    final MemoryChunks chunks = new MemoryChunks();
    final List<String> messages = new ArrayList<>();
    final TableCodec codec = new TableCodec();
    final ItemStack bedItem = new ItemStack(Material.PAPER, 2);
    FakeCustomItems items;
    BedListener listener;
    World world;
    PlayerMock player;
    Block base;

    @BeforeEach
    void build() {
        world = server.addSimpleWorld("bed");
        items = new FakeCustomItems()
            .define(BedListener.BED_ITEM, n -> bedItem.clone())
            .define(BedListener.DEFAULT_HIDE, n -> new ItemStack(Material.LEATHER, n));
        listener = new BedListener(ThatchBedRules.Config.DEFAULTS, new BedStore(chunks), new BedDisplays(items), items,
            new FakeCustomBlocks(), b -> b.getType() == Material.HAY_BLOCK, s -> s.getType() == Material.LEATHER,
            codec, (p, key) -> messages.add(key));
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        base = world.getBlockAt(3, 70, 3);
        player.teleport(base.getRelative(BlockFace.NORTH, 2).getLocation()); // yaw 0: looking south
        base.setType(Material.HAY_BLOCK);
        base.getRelative(BlockFace.SOUTH).setType(Material.HAY_BLOCK);
    }

    private PlayerInteractEvent click(Block block, ItemStack held) {
        player.getInventory().setItemInMainHand(held);
        PlayerInteractEvent e = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK,
            player.getInventory().getItemInMainHand(), block, BlockFace.UP, EquipmentSlot.HAND);
        listener.onUse(e);
        return e;
    }

    @Test
    void aHideOnTwoThatchBlocksBuildsTheBedAndBreakingItDropsItsParts() {
        click(base, new ItemStack(Material.LEATHER, 2));

        Block head = base.getRelative(BlockFace.SOUTH);
        Bed foot = (Bed) base.getBlockData();
        assertThat(foot.getPart()).isEqualTo(Bed.Part.FOOT);
        assertThat(foot.getFacing()).isEqualTo(BlockFace.SOUTH);
        assertThat(((Bed) head.getBlockData()).getPart()).isEqualTo(Bed.Part.HEAD);
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(1);
        assertThat(listener.headOf(base)).contains(head);
        assertThat(listener.headOf(head)).contains(head);

        BlockBreakEvent broken = new BlockBreakEvent(base, player);
        listener.onBreak(broken);

        assertThat(broken.isDropItems()).isFalse();
        assertThat(head.getType()).isEqualTo(Material.AIR);
        assertThat(listener.headOf(head)).isEmpty();
        assertThat(chunks.data).isEmpty();
    }

    @Test
    void noSecondThatchBlockNoBed() {
        base.getRelative(BlockFace.SOUTH).setType(Material.STONE);

        click(base, new ItemStack(Material.LEATHER));

        assertThat(base.getType()).isEqualTo(Material.HAY_BLOCK);
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(1);
    }

    @Test
    void adventureCannotBuildAndCreativeKeepsTheHide() {
        player.setGameMode(GameMode.ADVENTURE);
        click(base, new ItemStack(Material.LEATHER));
        assertThat(base.getType()).isEqualTo(Material.HAY_BLOCK);

        player.setGameMode(GameMode.CREATIVE);
        click(base, new ItemStack(Material.LEATHER));
        assertThat(base.getType()).isEqualTo(Material.WHITE_BED);
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(1);
    }

    @Test
    void withSleepingOffAClickOnlySetsTheSpawn() {
        click(base, new ItemStack(Material.LEATHER));
        messages.clear();

        PlayerInteractEvent e = click(base, ItemStack.empty());

        assertThat(e.useInteractedBlock()).isEqualTo(org.bukkit.event.Event.Result.DENY);
        assertThat(messages).containsExactly("thatch_bed.use_no_sleep_spawn");
    }

    @Test
    void anOrdinaryWhiteBedIsLeftAlone() {
        base.setType(Material.WHITE_BED);

        PlayerInteractEvent e = click(base, ItemStack.empty());

        assertThat(e.useInteractedBlock()).isNotEqualTo(org.bukkit.event.Event.Result.DENY);
        assertThat(messages).isEmpty();
    }

    @Test
    void theSettingsFileIsWrittenWithTfcDefaultsAndRead(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("thatch_bed.yml");

        assertThat(BedSettings.load(file)).isEqualTo(ThatchBedRules.Config.DEFAULTS);

        Files.writeString(file, "enable-sleeping: true\n");
        assertThat(BedSettings.load(file)).isEqualTo(new ThatchBedRules.Config(true, true, true));
    }

    /** A stack the fake knows as the bed item (it remembers stacks by identity, the inventory copies them). */
    private PlayerInteractEvent place(Block block, BlockFace face) {
        ItemStack held = items.create(BedListener.BED_ITEM, 2).orElseThrow();
        PlayerInteractEvent e = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, held, block, face,
            EquipmentSlot.HAND);
        listener.onUse(e);
        listener.onPlaceItem(e);
        return e;
    }

    @Test
    void theBedItemPlacesATrackedThatchBedInThePlayersDirection() {
        base.getRelative(BlockFace.SOUTH).setType(Material.AIR);

        place(base, BlockFace.UP);

        Block foot = base.getRelative(BlockFace.UP);
        Block head = foot.getRelative(BlockFace.SOUTH);
        assertThat(((Bed) foot.getBlockData()).getPart()).isEqualTo(Bed.Part.FOOT);
        assertThat(((Bed) head.getBlockData()).getPart()).isEqualTo(Bed.Part.HEAD);
        assertThat(listener.headOf(foot)).contains(head);
        BedStore.Bed record = new BedStore(chunks).get(head).orElseThrow();
        assertThat(record.headThatch()).isEqualTo("tfp:thatch");
        assertThat(record.footThatch()).isEqualTo("tfp:thatch");
        assertThat(codec.table).extracting(ItemStack::getType).containsExactly(Material.LEATHER);
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(1);
    }

    @Test
    void theBedItemNeedsTwoFreeBlocksAndAPlayerWhoMayBuild() {
        Block foot = base.getRelative(BlockFace.UP);
        foot.getRelative(BlockFace.SOUTH).setType(Material.STONE);
        place(base, BlockFace.UP);
        assertThat(foot.getType()).isEqualTo(Material.AIR);

        foot.getRelative(BlockFace.SOUTH).setType(Material.AIR);
        player.setGameMode(GameMode.ADVENTURE);
        place(base, BlockFace.UP);
        player.setGameMode(GameMode.SPECTATOR);
        place(base, BlockFace.UP);
        assertThat(foot.getType()).isEqualTo(Material.AIR);
        assertThat(chunks.data).isEmpty();

        player.setGameMode(GameMode.CREATIVE);
        place(base, BlockFace.UP);
        assertThat(foot.getType()).isEqualTo(Material.WHITE_BED);
    }

    @Test
    void facingAndModelTurns() {
        assertThat(BedListener.facing(0f)).isEqualTo(Direction.SOUTH);
        assertThat(BedListener.facing(90f)).isEqualTo(Direction.WEST);
        assertThat(BedDisplays.turn(false, BlockFace.NORTH)).isEqualTo(0);
        assertThat(BedDisplays.turn(true, BlockFace.SOUTH)).isEqualTo(0);
        assertThat(BedDisplays.turn(true, BlockFace.WEST)).isEqualTo(90);
    }
}
