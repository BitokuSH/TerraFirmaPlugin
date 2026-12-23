/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.crop.wild;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.clock.ClockSnapshot;
import dev.tfp.core.registry.DataLoader;
import dev.tfp.core.registry.KnownIds;
import dev.tfp.core.device.ItemBlob;
import dev.tfp.core.persist.DataMap;
import dev.tfp.core.registry.Registries;
import dev.tfp.paper.device.DeviceKinds;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.device.DeviceStore;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.tags.ServerTags;
import dev.tfp.paper.tags.TagRules;
import dev.tfp.paper.tags.Tags;
import dev.tfp.paper.testing.MockServerTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** PAR-DATA-26: a hand-placed double wild crop has both halves, and the top half stands on the bottom one. */
class WildCropPlaceTest extends MockServerTest {
    static final String MAIZE = "tfp:wild_crop/maize";

    static final DeviceStore STORE = new DeviceStore() {
        private final Map<FakeCustomBlocks.At, DataMap> data = new ConcurrentHashMap<>();

        @Override
        public Optional<DataMap> read(Block block) {
            return Optional.ofNullable(data.get(FakeCustomBlocks.at(block))).map(DataMap::copy);
        }

        @Override
        public boolean write(Block block, DataMap map) {
            data.put(FakeCustomBlocks.at(block), map.copy());
            return true;
        }
    };
    static final StackCodec NO_STACKS = new StackCodec() {
        @Override
        public ItemBlob encode(ItemStack stack) {
            return ItemBlob.EMPTY;
        }

        @Override
        public ItemStack decode(ItemBlob blob) {
            return ItemStack.empty();
        }
    };

    private final FakeCustomBlocks blocks = new FakeCustomBlocks();
    private WildCropDevice.Services services;
    private World world;

    @BeforeEach
    void setUp(@TempDir Path data) throws IOException {
        blocks.known(MAIZE);
        world = server.addSimpleWorld("wild_place");
        Path tag = data.resolve("tfp/tags/block/wild_crop_grows_on.json");
        Files.createDirectories(tag.getParent());
        Files.writeString(tag, "{\"values\": [\"minecraft:dirt\"]}");
        Registries registries = new Registries();
        registries.reload(Runnable::run, () -> DataLoader.standard(KnownIds.permissive(Set.of("minecraft", "c")))
            .load(List.of(data))).join();
        TagRules rules = TagRules.load(data);
        Tags tags = new Tags(registries, new FakeCustomItems(), blocks, ServerTags.NONE, rules, () -> rules, Runnable::run,
            error -> {
                throw new AssertionError(error);
            });
        services = new WildCropDevice.Services(new WildWorld(blocks, () -> null, tags, Optional::empty),
            () -> ClockSnapshot.UNSET);
    }

    /** A state already at the month of the clock, so settling it rewrites nothing (no visuals here). */
    private BlockStateRef maize(String part) {
        boolean mature = WildRules.isMature(WildWorld.month(world.getBlockAt(0, 64, 0), ClockSnapshot.UNSET));
        return new BlockStateRef(MAIZE, new TreeMap<>(Map.of("mature", Boolean.toString(mature), "part", part)));
    }

    @Test
    void theTopHalfStandsOnTheBottomHalfNotOnTheGround() {
        Block ground = world.getBlockAt(0, 63, 0);
        Block bottom = ground.getRelative(BlockFace.UP);
        Block top = bottom.getRelative(BlockFace.UP);
        ground.setType(Material.DIRT);
        blocks.place(bottom, maize("bottom"), false);
        blocks.place(top, maize("top"), false);
        assertThat(WildCropDevice.settle(services, top, maize("top"))).isTrue();
        assertThat(blocks.stateAt(top)).isPresent();

        blocks.remove(bottom);
        assertThat(WildCropDevice.settle(services, top, maize("top"))).isFalse();
        assertThat(blocks.stateAt(top)).isEmpty();
    }

    @Test
    void placingTheBottomHalfPlacesTheTopWhenTheCellIsFree() {
        DeviceService devices = new DeviceService(new DeviceKinds(), blocks, () -> STORE, () -> 1L, NO_STACKS,
            new FakeCustomItems(), Logger.getLogger("test"));
        devices.register(WildCropDevice.kind(services));
        Block ground = world.getBlockAt(0, 63, 0);
        Block bottom = ground.getRelative(BlockFace.UP);
        ground.setType(Material.DIRT);
        blocks.place(bottom, maize("bottom"), false);

        STORE.write(bottom, devices.created(MAIZE).orElseThrow()); // CraftEngine stamps the block entity on placement
        devices.placed(bottom, server.addPlayer(), EquipmentSlot.HAND, ItemStack.empty());

        assertThat(blocks.stateAt(bottom.getRelative(BlockFace.UP))).contains(maize("top"));
    }
}
