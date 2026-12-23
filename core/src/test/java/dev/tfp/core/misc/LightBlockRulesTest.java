/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.misc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LightBlockRulesTest {
    @Test
    void levelsCycleAndWrap() {
        assertThat(LightBlockRules.nextLevel(0)).isEqualTo(1);
        assertThat(LightBlockRules.nextLevel(14)).isEqualTo(15);
        assertThat(LightBlockRules.nextLevel(15)).isZero();
    }

    @Test
    void removalFollowsTheOneInTwentyRandomTick() {
        assertThat(LightBlockRules.lifetime(0, 3)).isEqualTo(1366);
        double sum = 0;
        for (int i = 0; i < 100_000; i++) {
            sum += LightBlockRules.lifetime((i + 0.5) / 100_000, 3);
        }
        assertThat(sum / 100_000).isBetween(20 * 4096 / 3.0 * 0.98, 20 * 4096 / 3.0 * 1.02);
        assertThat(LightBlockRules.lifetime(0.5, 0)).isEqualTo(Long.MAX_VALUE);
    }
}
