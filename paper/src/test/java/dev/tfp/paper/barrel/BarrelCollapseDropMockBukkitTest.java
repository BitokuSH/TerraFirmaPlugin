/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.barrel;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.testing.MockServerTest;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

/**
 * PAR-INFRA-69: a barrel on its side that loses its support is destroyed with its loot (TFC {@code updateShape} to air),
 * although CraftEngine's removal drops nothing; the drop follows the removal (a sealed barrel's saved record waits for it)
 * and a racked barrel's rack item spawns too (TFC {@code onRemove}).
 */
class BarrelCollapseDropMockBukkitTest extends MockServerTest {
    @Test
    void theCollapsedBarrelDropsItsLootAndTheRack() {
        final World world = server.addSimpleWorld("collapse");
        final String id = BarrelDevice.ID + "/oak";
        final FakeCustomBlocks blocks = new FakeCustomBlocks().known(id);
        final Block block = world.getBlockAt(0, 64, 0);
        blocks.place(block, BlockStateRef.of(id), true);
        final List<Boolean> presentAtLoot = new ArrayList<>();
        final PaperBarrelEffects effects = new PaperBarrelEffects(new BarrelTestScheduler(), blocks, () -> null, b -> {
            presentAtLoot.add(blocks.stateAt(b).isPresent());
            return List.of(new ItemStack(Material.BARREL));
        });

        effects.collapse(block, new ItemStack(Material.STICK));
        effects.collapse(block, new ItemStack(Material.STICK)); // already gone: nothing more

        assertThat(blocks.stateAt(block)).isEmpty();
        assertThat(presentAtLoot).containsExactly(true);
        assertThat(world.getEntitiesByClass(Item.class)).extracting(i -> i.getItemStack().getType())
            .containsExactlyInAnyOrder(Material.BARREL, Material.STICK);
    }
}
