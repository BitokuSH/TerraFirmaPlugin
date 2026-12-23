/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.device;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.crankshaft.CrankshaftRules.Part;
import dev.tfp.core.crankshaft.CrankshaftRules.Piece;
import dev.tfp.core.world.Direction;
import dev.tfp.paper.blockdata.PdcChunkDataStore;
import dev.tfp.paper.crankshaft.CrankshaftBlocks;
import dev.tfp.paper.crankshaft.CrankshaftDevices;
import dev.tfp.paper.crankshaft.CrankshaftChunkIndex;
import dev.tfp.paper.crankshaft.CrankshaftService;
import dev.tfp.paper.firepit.FirepitDevice;
import dev.tfp.paper.firepit.PaperFirepitEffects;
import dev.tfp.paper.grill.GrillDevice;
import dev.tfp.paper.grill.PaperGrillEffects;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.lamp.PaperLampEffects;
import dev.tfp.paper.pot.PaperPotEffects;
import dev.tfp.paper.pot.PotDevice;
import dev.tfp.paper.scheduler.Scheduler;
import dev.tfp.paper.testing.MockServerTest;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

/**
 * PAR-INFRA-70: a device that loses its support is destroyed with its loot (TFC {@code updateShape} to air), although
 * CraftEngine's removal drops nothing. The loot itself is the block's generated {@code loot:}.
 */
class SupportLossDropMockBukkitTest extends MockServerTest {
    /** Region tasks run now; nothing else is needed. */
    private final Scheduler scheduler = (Scheduler) Proxy.newProxyInstance(Scheduler.class.getClassLoader(),
        new Class<?>[] {Scheduler.class}, (proxy, method, args) -> {
            if (method.getName().equals("region")) {
                ((Runnable) args[args.length - 1]).run();
            }
            return method.getReturnType() == boolean.class ? Boolean.TRUE : null;
        });

    private void dropsItsLoot(String id, LootRemoval removal) {
        final World world = server.addSimpleWorld("support" + server.getWorlds().size());
        final FakeCustomBlocks blocks = new FakeCustomBlocks().known(id);
        final Block block = world.getBlockAt(0, 64, 0);
        blocks.place(block, BlockStateRef.of(id), true);
        final Consumer<Block> breakBlock = removal.of(blocks);

        breakBlock.accept(block);
        breakBlock.accept(block); // already gone: nothing more

        assertThat(blocks.stateAt(block)).as(id).isEmpty();
        assertThat(world.getEntitiesByClass(Item.class)).as(id).extracting(i -> i.getItemStack().getType())
            .containsExactly(Material.FLOWER_POT);
    }

    private interface LootRemoval {
        Consumer<Block> of(FakeCustomBlocks blocks);
    }

    private static List<ItemStack> loot(Block block) {
        return List.of(new ItemStack(Material.FLOWER_POT));
    }

    @Test
    void thePotDropsItsLoot() {
        dropsItsLoot(PotDevice.ID, blocks -> new PaperPotEffects(scheduler, blocks, () -> null, () -> 0L, b -> { },
            b -> false, (p, b) -> { }, SupportLossDropMockBukkitTest::loot)::breakBlock);
    }

    @Test
    void theGrillDropsItsLoot() {
        dropsItsLoot(GrillDevice.ID, blocks -> new PaperGrillEffects(scheduler, blocks, () -> null,
            new PaperFirepitEffects(scheduler, blocks, () -> null, b -> { }), (p, b) -> { }, () -> null,
            SupportLossDropMockBukkitTest::loot)::breakBlock);
    }

    @Test
    void theFirepitDropsItsLoot() {
        dropsItsLoot(FirepitDevice.ID, blocks -> new PaperFirepitEffects(scheduler, blocks, () -> null, () -> 0L, b -> { },
            SupportLossDropMockBukkitTest::loot)::breakBlock);
    }

    @Test
    void theShaftWithoutItsBaseDropsItsLoot() {
        final BlockStateRef shaft = CrankshaftBlocks.state(new Piece(Part.SHAFT, Direction.EAST));
        final World world = server.addSimpleWorld("shaft");
        final FakeCustomBlocks blocks = new FakeCustomBlocks().known(CrankshaftBlocks.ID);
        final Block block = world.getBlockAt(0, 64, 0);
        blocks.place(block, shaft, true);
        final CrankshaftDevices devices = new CrankshaftDevices(
            new CrankshaftService(scheduler, blocks, () -> null, Optional::empty, b -> { }),
            new CrankshaftChunkIndex(new PdcChunkDataStore()), blocks, scheduler, s -> false,
            SupportLossDropMockBukkitTest::loot);
        final DeviceKind<CrankshaftDevices.Nothing> kind = devices.kind();
        final DeviceContext<CrankshaftDevices.Nothing> ctx = new DeviceContext<>(kind, block, shaft, null, null,
            ItemStack.empty(), kind.fresh(), 0L, StackCodec.PAPER);

        kind.handler().neighbourChanged(ctx);
        kind.handler().neighbourChanged(ctx); // already gone: nothing more

        assertThat(blocks.stateAt(block)).isEmpty();
        assertThat(world.getEntitiesByClass(Item.class)).extracting(i -> i.getItemStack().getType())
            .containsExactly(Material.FLOWER_POT);
    }

    @Test
    void theLampDropsItsLoot() {
        dropsItsLoot("tfp:metal/lamp/copper", blocks -> new PaperLampEffects(scheduler, blocks, () -> null, () -> 0L,
            b -> { }, SupportLossDropMockBukkitTest::loot)::breakBlock);
    }
}
