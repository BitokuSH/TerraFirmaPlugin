/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.glassblock;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.glass.GlassBatches;
import dev.tfp.core.glass.GlassOperation;
import dev.tfp.core.glass.GlassRecipe;
import dev.tfp.core.glass.GlassRecipes;
import dev.tfp.core.glass.GlassState;
import dev.tfp.core.glassblock.HotGlassState.Phase;
import dev.tfp.core.glassblock.HotGlassState.Step;
import dev.tfp.core.world.BlockPos;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** PAR-PROC-17: the ticks of HotPouredGlassBlockEntity and GlassBasinBlockEntity, the flood fill, and the two pours. */
class GlassBlockRulesTest {
    private static final BlockPos O = new BlockPos(0, 64, 0);

    @Test
    void aPourNobodyFlattensBreaksAfterFourHours() {
        HotGlassState s = HotGlassState.poured("tfp:poured_glass", 1000);
        assertThat(s.step(1000 + 4000)).isEqualTo(Step.NOTHING); // TFC: ticksSince > 4000
        assertThat(s.step(1000 + 4001)).isEqualTo(Step.BREAK);
        assertThat(s.step(1_000_000)).isEqualTo(Step.BREAK);
    }

    @Test
    void thePaddleSpreadsTheGlassOnThe21stTickAndFartherGlassCoolsLonger() {
        HotGlassState s = HotGlassState.poured("tfp:red_poured_glass", 1000).flatten(2000);
        assertThat(s.phase()).isEqualTo(Phase.FLATTENING);
        assertThat(s.step(2020)).isEqualTo(Step.NOTHING);
        assertThat(s.step(2021)).isEqualTo(Step.SPREAD);
        HotGlassState center = s.spread(0);
        HotGlassState far = s.spread(3);
        assertThat(center.result()).isEqualTo("tfp:red_poured_glass");
        assertThat(center.step(2021 + 40)).isEqualTo(Step.NOTHING);
        assertThat(center.step(2021 + 41)).isEqualTo(Step.SETTLE);
        assertThat(far.step(2021 + 70)).isEqualTo(Step.NOTHING);
        assertThat(far.step(2021 + 71)).isEqualTo(Step.SETTLE);
        assertThat(center.visibleTick()).isEqualTo(2021);
        assertThat(far.visibleTick()).isEqualTo(2021 + 30);
        assertThat(far.flatten(9999)).isEqualTo(far);
    }

    @Test
    void anUnstampedBlockAndACalendarSetBackStartNow() {
        assertThat(HotGlassState.FRESH.step(1_000_000)).isEqualTo(Step.NOTHING);
        assertThat(HotGlassState.FRESH.stamped(50).since()).isEqualTo(50);
        assertThat(HotGlassState.poured("a", 500).stamped(100).since()).isEqualTo(100);
        assertThat(HotGlassState.poured("a", 500).stamped(600).since()).isEqualTo(500);
        assertThat(BasinState.poured("a", 500).stamped(100).since()).isEqualTo(100);
        assertThat(BasinState.FRESH.stamped(100)).isEqualTo(BasinState.FRESH);
    }

    @Test
    void theBasinSettlesOnThe102ndTick() {
        BasinState s = BasinState.poured("minecraft:glass", 0);
        assertThat(s.settled(101)).isFalse();
        assertThat(s.settled(102)).isTrue();
        assertThat(BasinState.FRESH.settled(1_000_000)).isFalse();
    }

    @Test
    void theRecordsRoundTrip() {
        HotGlassState h = new HotGlassState("tfp:red_poured_glass", Phase.FLAT, 1234, 3);
        assertThat(HotGlassState.CODEC.decode(HotGlassState.CODEC.encode(h))).isEqualTo(h);
        BasinState b = new BasinState("minecraft:glass", 77);
        assertThat(BasinState.CODEC.decode(BasinState.CODEC.encode(b))).isEqualTo(b);
    }

    @Test
    void aSingleTableHoldsOneBlockAndALineRunsOutwards() {
        assertThat(GlassSpread.fill(O, p -> false)).containsExactly(new GlassSpread.Cell(O, 0));
        List<GlassSpread.Cell> line = GlassSpread.fill(O, p -> p.z() == 0 && p.y() == 64 && p.x() >= 0 && p.x() < 4);
        assertThat(line).extracting(GlassSpread.Cell::cost).containsExactly(0, 1, 2, 3);
        assertThat(line).extracting(c -> c.pos().x()).containsExactly(0, 1, 2, 3);
    }

    @Test
    void anOpenTableIsFilledWithSixteenBlocksNearestFirst() {
        List<GlassSpread.Cell> all = GlassSpread.fill(O, p -> p.y() == 64);
        assertThat(all).hasSize(16).doesNotHaveDuplicates();
        // 1 + 4 + 8 blocks at cost 0, 1 and 2, then three of the twelve at cost 3, those nearest to the centre
        assertThat(all.stream().filter(c -> c.cost() == 2)).hasSize(8);
        assertThat(all.subList(13, 16)).allSatisfy(c -> {
            assertThat(c.cost()).isEqualTo(3);
            assertThat(Set.of(Math.abs(c.pos().x()), Math.abs(c.pos().z()))).containsExactlyInAnyOrder(1, 2);
        });
        assertThat(all).allSatisfy(c -> assertThat(Math.abs(c.pos().x()) + Math.abs(c.pos().z())).isEqualTo(c.cost()));
    }

    /** Every pour recipe is found from the steps before the pour, cold glass is told apart, other glass is not. */
    @Test
    void everyPourRecipeIsFoundHotAndCold() {
        int table = 0;
        int basin = 0;
        for (GlassRecipe r : GlassRecipes.ALL) {
            List<GlassOperation> ops = r.operations().stream().map(GlassBlockRulesTest::op).toList();
            GlassOperation last = ops.getLast();
            if (last != GlassOperation.TABLE_POUR && last != GlassOperation.BASIN_POUR) {
                continue;
            }
            GlassState before = new GlassState(ops.subList(0, ops.size() - 1), batch(r));
            assertThat(GlassPour.attempt(GlassRecipes.ALL, before, last, 1500)).hasValueSatisfying(a -> {
                assertThat(a.hot()).isTrue();
                assertThat(a.result()).isEqualTo(r.result());
            });
            assertThat(GlassPour.attempt(GlassRecipes.ALL, before, last, 20)).hasValueSatisfying(a -> assertThat(a.hot()).isFalse());
            GlassOperation other = last == GlassOperation.TABLE_POUR ? GlassOperation.BASIN_POUR : GlassOperation.TABLE_POUR;
            assertThat(GlassPour.attempt(GlassRecipes.ALL, before, other, 1500).map(a -> a.result().item()))
                .isNotEqualTo(Optional.of(r.result().item()));
            if (last == GlassOperation.TABLE_POUR) {
                table++;
                assertThat(r.result().item()).matches("tfc:([a-z_]+_)?poured_glass");
            } else {
                basin++;
                assertThat(r.result().item()).matches("minecraft:([a-z_]+_)?glass");
            }
        }
        assertThat(table).isGreaterThanOrEqualTo(17);
        assertThat(basin).isGreaterThanOrEqualTo(17);
        assertThat(GlassPour.attempt(GlassRecipes.ALL, GlassState.EMPTY, GlassOperation.TABLE_POUR, 1500)).isEmpty();
    }

    private static String batch(GlassRecipe r) {
        return List.of("silica", "hematitic", "olivine", "volcanic").stream().map(b -> "tfc:" + b + "_glass_batch")
            .filter(b -> GlassBatches.accepts(r.batch(), b)).findFirst().orElseThrow();
    }

    private static GlassOperation op(String id) {
        return Arrays.stream(GlassOperation.values()).filter(o -> o.id().equals(id)).findFirst().orElseThrow();
    }
}
