/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.krummholz;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.krummholz.KrummholzRules.State;
import org.junit.jupiter.api.Test;

class KrummholzRulesTest {
    @Test
    void placementUpdatesAndSurvival() {
        assertThat(KrummholzRules.placed(false)).isEqualTo(new State(true, false, true));
        assertThat(KrummholzRules.placed(true)).isEqualTo(new State(true, false, false));
        assertThat(KrummholzRules.updated(new State(true, true, true), false, true)).isEqualTo(new State(false, true, true));
        assertThat(KrummholzRules.canSurvive(false, false)).isFalse();
        assertThat(KrummholzRules.canSurvive(true, false)).isTrue();
        assertThat(KrummholzRules.canSurvive(false, true)).isTrue();
    }

    @Test
    void snowAndColumnFreezing() {
        assertThat(KrummholzRules.snowed(new State(true, false, true))).contains(new State(true, true, true));
        assertThat(KrummholzRules.snowed(new State(true, true, true))).isEmpty();
        assertThat(KrummholzRules.freezing(true, o -> o > -3, o -> o == -1)).containsExactly(0, -2);
        assertThat(KrummholzRules.freezing(false, o -> o > -3, o -> o == -1)).containsExactly(-1);
    }

    @Test
    void pots() {
        assertThat(KrummholzRules.pottedBlock("tfp:plant/allium")).contains("tfp:plant/potted/allium");
        assertThat(KrummholzRules.pottedBlock("tfp:wood/sapling/oak")).contains("tfp:wood/potted_sapling/oak");
        assertThat(KrummholzRules.pottedBlock("tfp:plant/potted/allium")).isEmpty();
        assertThat(KrummholzRules.pottedBlock("minecraft:stick")).isEmpty();
        assertThat(KrummholzRules.plantOf("tfp:plant/potted/spruce_krummholz")).contains("tfp:plant/pine_krummholz");
        assertThat(KrummholzRules.plantOf("tfp:plant/potted/allium")).contains("tfp:plant/allium");
        assertThat(KrummholzRules.isKrummholz("tfp:plant/pine_krummholz")).isTrue();
        assertThat(KrummholzRules.isKrummholz("tfp:plant/potted/pine_krummholz")).isFalse();
    }
}
