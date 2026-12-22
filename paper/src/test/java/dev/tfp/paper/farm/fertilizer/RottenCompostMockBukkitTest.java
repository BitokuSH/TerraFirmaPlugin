/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.farm.fertilizer;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.advancement.CriterionRef;
import dev.tfp.core.clock.ClockSnapshot;
import dev.tfp.core.crop.CropPlant;
import dev.tfp.core.crop.CropState;
import dev.tfp.core.farm.FarmlandState;
import dev.tfp.core.farm.Nutrients;
import dev.tfp.core.persist.DataMap;
import dev.tfp.core.persist.VersionedCodec;
import dev.tfp.core.registry.Registries;
import dev.tfp.paper.advancement.criteria.AdvancementTriggerEvent;
import dev.tfp.paper.advancement.criteria.CriteriaMap;
import dev.tfp.paper.crop.CropWorld;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceKinds;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.DeviceStore;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.farm.FarmlandDevice;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.tags.ServerTags;
import dev.tfp.paper.tags.TagRules;
import dev.tfp.paper.tags.Tags;
import dev.tfp.paper.testing.MockServerTest;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** PAR-DATA-24 on MockBukkit: rotten compost (stand-in: brown dye) kills a crop, uses one item and publishes TFC's trigger. */
class RottenCompostMockBukkitTest extends MockServerTest {
    static final String FARMLAND = "tfp:farmland/loam";
    /** The growth of a crop, all this feature reads (the full codec is the crop module's). */
    static final VersionedCodec<CropPlant> CROP_CODEC = VersionedCodec.<CropPlant>builder("crop", 1)
        .build((c, out) -> out.putFloat("growth", c.state().growth()),
            in -> new CropPlant(new CropState(in.getFloat("growth", 0f), 0f, 0f, 0L), CropPlant.planted(0L).absorbed()));

    static final class MemoryStore implements DeviceStore {
        final Map<FakeCustomBlocks.At, DataMap> data = new ConcurrentHashMap<>();

        @Override
        public Optional<DataMap> read(Block block) {
            DataMap m = data.get(FakeCustomBlocks.at(block));
            return m == null ? Optional.empty() : Optional.of(m.copy());
        }

        @Override
        public boolean write(Block block, DataMap map) {
            if (!data.containsKey(FakeCustomBlocks.at(block))) {
                return false;
            }
            data.put(FakeCustomBlocks.at(block), map.copy());
            return true;
        }
    }

    static final class TableCodec implements StackCodec {
        final List<ItemStack> table = new ArrayList<>();

        @Override
        public dev.tfp.core.device.ItemBlob encode(ItemStack stack) {
            if (StackCodec.isEmpty(stack)) {
                return dev.tfp.core.device.ItemBlob.EMPTY;
            }
            table.add(stack.clone());
            return dev.tfp.core.device.ItemBlob.of(ByteBuffer.allocate(4).putInt(table.size() - 1).array());
        }

        @Override
        public ItemStack decode(dev.tfp.core.device.ItemBlob blob) {
            return blob.isEmpty() ? ItemStack.empty() : table.get(ByteBuffer.wrap(blob.bytes()).getInt()).clone();
        }
    }

    /** CraftEngine stand-in: removing a block runs its device removal. */
    final class Blocks implements CustomBlocks {
        final FakeCustomBlocks fake = new FakeCustomBlocks().known("tfp:crop/wheat", "tfp:dead_crop/wheat", "tfp:crop/jute", "tfp:dead_crop/jute",
            "tfp:crop/tomato", "tfp:dead_crop/tomato", FARMLAND);

        @Override
        public boolean exists(String id) {
            return fake.exists(id);
        }

        @Override
        public Optional<BlockStateRef> stateAt(Block block) {
            return fake.stateAt(block);
        }

        @Override
        public boolean place(Block block, BlockStateRef state, boolean applyPhysics) {
            if (!fake.exists(state.id())) {
                return false;
            }
            fake.place(block, state, applyPhysics);
            block.setType(Material.HEAVY_WEIGHTED_PRESSURE_PLATE);
            devices.created(state.id()).ifPresent(d -> store.data.put(FakeCustomBlocks.at(block), d));
            return true;
        }

        @Override
        public boolean remove(Block block) {
            Optional<BlockStateRef> was = fake.stateAt(block);
            if (was.isEmpty() || !fake.remove(block)) {
                return false;
            }
            block.setType(Material.AIR);
            DataMap data = store.data.remove(FakeCustomBlocks.at(block));
            if (data != null) {
                devices.removed(block.getWorld(), block.getX(), block.getY(), block.getZ(), was.get().id(), data);
            }
            return true;
        }

        @Override
        public void onChunkLoad(Consumer<Chunk> hook) {
        }

        @Override
        public void onChunkUnload(Consumer<Chunk> hook) {
        }
    }

    final MemoryStore store = new MemoryStore();
    final List<CriterionRef> published = new ArrayList<>();
    DeviceService devices;
    DeviceKind<CropPlant> kind;
    Blocks blocks;
    World world;
    Block crop;
    PlayerMock player;

    @BeforeEach
    void setUp() {
        world = server.addSimpleWorld("compost");
        blocks = new Blocks();
        devices = new DeviceService(new DeviceKinds(), blocks, () -> store, () -> 100L, new TableCodec(), new FakeCustomItems(), Logger.getLogger("test"));
        kind = devices.register(DeviceKind.builder("tfp:crop", CROP_CODEC, CropPlant.planted(0L)).slots(0)
            .removal(DeviceKind.RemoveBehaviour.NOOP).build());
        CropWorld crops = new CropWorld(null, blocks, null, () -> null, null, () -> devices, Optional::empty);
        server.getPluginManager().registerEvents(new RottenCompostListener(blocks, () -> devices, crops,
            s -> s.getType() == Material.BROWN_DYE ? RottenCompostListener.ITEM : s.getType().getKey().toString()), plugin);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void on(AdvancementTriggerEvent e) {
                published.add(e.criterion());
            }
        }, plugin);
        crop = world.getBlockAt(4, 64, 4);
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().setItemInMainHand(new ItemStack(Material.BROWN_DYE, 3));
    }

    void plant(BlockStateRef state, float growth) {
        blocks.place(crop, state, false);
        devices.edit(crop, kind, (r, now) -> r.withState(new CropPlant(new CropState(growth, 0f, 0f, 0L), r.state().absorbed())));
    }

    PlayerInteractEvent click(Block block) {
        PlayerInteractEvent e = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, player.getInventory().getItemInMainHand(),
            block, BlockFace.UP, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(e);
        return e;
    }

    int left() {
        return player.getInventory().getItemInMainHand().getAmount();
    }

    static BlockStateRef dead(String crop, boolean mature) {
        return BlockStateRef.of("tfp:dead_crop/" + crop).with("mature", Boolean.toString(mature));
    }

    @Test
    void aYoungCropDiesAndOneItemIsUsed() {
        plant(BlockStateRef.of("tfp:crop/wheat").with("age", "3"), 0.5f);
        assertThat(click(crop).isCancelled()).isTrue();
        assertThat(blocks.stateAt(crop)).contains(dead("wheat", false));
        assertThat(left()).isEqualTo(2);
        assertThat(published).containsExactly(CriteriaMap.ROTTEN_COMPOST);
        // a dead crop takes no more
        click(crop);
        assertThat(left()).isEqualTo(2);
        assertThat(published).hasSize(1);
    }

    @Test
    void aFullGrownCropLeavesItsMatureDeadBlockAndCreativeKeepsTheItem() {
        player.setGameMode(GameMode.CREATIVE);
        plant(BlockStateRef.of("tfp:crop/wheat").with("age", "7"), 1f);
        click(crop);
        assertThat(blocks.stateAt(crop)).contains(dead("wheat", true));
        assertThat(left()).isEqualTo(3);
    }

    @Test
    void theTopOfATwoBlockCropKillsItsBottom() {
        BlockStateRef jute = BlockStateRef.of("tfp:crop/jute").with("age", "5").with("part", "bottom");
        plant(jute, 1f);
        Block top = crop.getRelative(BlockFace.UP);
        blocks.place(top, jute.with("part", "top"), false);
        click(top);
        assertThat(blocks.stateAt(crop)).contains(dead("jute", true).with("part", "bottom"));
        assertThat(blocks.stateAt(top)).contains(dead("jute", true).with("part", "top"));
        assertThat(published).containsExactly(CriteriaMap.ROTTEN_COMPOST);
    }

    @Test
    void aRipePickableCropIsPickedUnlessSneaking() {
        int max = dev.tfp.core.crop.CropType.TOMATO.stages().maxAge();
        plant(BlockStateRef.of("tfp:crop/tomato").with("age", Integer.toString(max)).with("part", "bottom").with("stick", "true"), 1f);
        assertThat(click(crop).isCancelled()).isFalse();
        assertThat(left()).isEqualTo(3);
        player.setSneaking(true);
        click(crop);
        assertThat(blocks.stateAt(crop).map(BlockStateRef::id)).contains("tfp:dead_crop/tomato");
        assertThat(left()).isEqualTo(2);
    }

    @Test
    void adventureSpectatorAndOtherItemsOrBlocksDoNothing() {
        plant(BlockStateRef.of("tfp:crop/wheat").with("age", "3"), 0.5f);
        player.setGameMode(GameMode.ADVENTURE);
        click(crop);
        player.setGameMode(GameMode.SPECTATOR);
        click(crop);
        player.setGameMode(GameMode.SURVIVAL);
        blocks.place(crop.getRelative(BlockFace.DOWN), BlockStateRef.of(FARMLAND), false);
        click(crop.getRelative(BlockFace.DOWN));
        player.getInventory().setItemInMainHand(new ItemStack(Material.STICK));
        click(crop);
        assertThat(blocks.stateAt(crop).map(BlockStateRef::id)).contains("tfp:crop/wheat");
        assertThat(published).isEmpty();
    }

    /** The fertilizer use publishes TFC's trigger only when it leaves all three nutrients at 1. */
    @Test
    void aFertilizerUseThatFillsTheSoilPublishesFullFertilizer() {
        DeviceKind<FarmlandState> soil = devices.register(FarmlandDevice.kind(() -> new ClockSnapshot(1, 100L, 100L, 8, true)));
        Tags tags = new Tags(new Registries(), new FakeCustomItems(), blocks, ServerTags.BUKKIT, TagRules.EMPTY, () -> TagRules.EMPTY,
            Runnable::run, err -> { });
        FertilizerListener listener = new FertilizerListener(null, blocks, tags, () -> devices, null);
        Fertilizers.Fertilizer all = new Fertilizers.Fertilizer("test", null, 0.3f, 0.3f, 0.3f);
        blocks.place(crop, BlockStateRef.of(FARMLAND), false);
        devices.edit(crop, soil, (r, now) -> r.withState(r.state().withNutrients(new Nutrients(0.5f, 0.5f, 0.5f))));
        ItemStack stack = new ItemStack(Material.BONE_MEAL, 5);
        assertThat(listener.use(player, EquipmentSlot.HAND, stack, crop, all)).isTrue();
        assertThat(published).isEmpty();
        assertThat(listener.use(player, EquipmentSlot.HAND, stack, crop, all)).isTrue();
        assertThat(published).containsExactly(CriteriaMap.FULL_FERTILIZER);
        // the full soil takes nothing
        assertThat(listener.use(player, EquipmentSlot.HAND, stack, crop, all)).isFalse();
        assertThat(published).hasSize(1);
    }
}
