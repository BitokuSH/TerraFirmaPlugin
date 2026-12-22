/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.weather;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.testing.MockServerTest;
import java.util.Map;
import java.util.TreeMap;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

class KrummholzSnowTest extends MockServerTest {
    static final String PINE = "tfp:plant/pine_krummholz";

    @Test
    void snowCoversAndUncoversTheColumnBelowTheSurface() {
        World world = server.addSimpleWorld("w");
        FakeCustomBlocks blocks = new FakeCustomBlocks().known(PINE);
        Block bottom = world.getBlockAt(0, 65, 0);
        Block tip = world.getBlockAt(0, 66, 0);
        for (Block b : new Block[] {bottom, tip}) {
            blocks.place(b, new BlockStateRef(PINE, new TreeMap<>(Map.of("snowy", "false"))), false);
        }
        KrummholzSnow snow = new KrummholzSnow(blocks);

        assertThat(snow.weather(world.getBlockAt(0, 67, 0), true)).isEqualTo(2);
        assertThat(blocks.stateAt(bottom).orElseThrow().properties()).containsEntry("snowy", "true");
        assertThat(snow.weather(tip, true)).isZero();
        assertThat(snow.weather(tip, false)).isEqualTo(2);
        assertThat(snow.weather(world.getBlockAt(5, 70, 5), true)).isZero();
    }
}
