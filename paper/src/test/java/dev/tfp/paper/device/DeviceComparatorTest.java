/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.device;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.device.ItemBlob;
import dev.tfp.core.persist.DataMap;
import dev.tfp.core.placed.PlacedState;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

/** PAR-HEAT-32: the comparator signal of a device kind: comparators are told when a stored change moved the signal. */
class DeviceComparatorTest extends MockServerTest {
    private DataMap stored = new DataMap();

    @Test
    void onlyAChangedSignalIsAnnounced() {
        FakeCustomBlocks blocks = new FakeCustomBlocks().known("tfp:signal");
        DeviceStore store = new DeviceStore() {
            @Override
            public Optional<DataMap> read(Block block) {
                return Optional.of(stored.copy());
            }

            @Override
            public boolean write(Block block, DataMap map) {
                stored = map.copy();
                return true;
            }
        };
        DeviceService devices = new DeviceService(new DeviceKinds(), blocks, () -> store, () -> 5L, StackCodec.PAPER,
            new FakeCustomItems(), Logger.getLogger("test"));
        List<Block> told = new ArrayList<>();
        devices.comparatorChanged = told::add;
        DeviceKind<PlacedState> kind = devices.register(DeviceKind.builder("tfp:signal", PlacedState.CODEC, PlacedState.EMPTY)
            .slots(2).comparator(r -> r.nonEmptySlots().size() * 20).build());
        Block block = server.addSimpleWorld("signal").getBlockAt(0, 64, 0);
        blocks.place(block, BlockStateRef.of("tfp:signal"), true);
        assertThat(devices.comparator(block)).isZero();

        devices.edit(block, kind, (r, now) -> r.withSlot(0, ItemBlob.of(new byte[] {1})));
        assertThat(told).containsExactly(block);
        assertThat(devices.comparator(block)).as("clamped to 15").isEqualTo(15);
        devices.edit(block, kind, (r, now) -> r.withSlot(0, ItemBlob.of(new byte[] {2})));
        assertThat(told).as("the same signal").hasSize(1);
        devices.edit(block, kind, (r, now) -> r.cleared());
        assertThat(told).hasSize(2);
    }
}
