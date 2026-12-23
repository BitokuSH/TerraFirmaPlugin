/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.powerloom;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** PAR-MECH-30: the display set follows the yarn count and progress. */
class PowerLoomVisualsTest {
    private static List<PowerLoomVisuals.Part> parts(int yarn, int progress, boolean product, boolean turning, int phase) {
        return PowerLoomVisuals.parts(new PowerLoomVisuals.Frame("north", yarn, 16, progress, 16, product, turning, phase));
    }

    private static PowerLoomVisuals.Part part(List<PowerLoomVisuals.Part> parts, String key) {
        return parts.stream().filter(p -> p.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void anEmptyLoomShowsOnlyItsShaftAndBars() {
        assertThat(parts(0, 0, false, false, 0)).extracting(PowerLoomVisuals.Part::key)
            .containsExactly("shaft", "bar1", "bar2", "shuttle_bar");
    }

    @Test
    void theYarnWidensWithTheCountAndTheClothGrowsWithTheProgress() {
        assertThat(part(parts(4, 0, false, false, 0), "yarn").scale().x).isEqualTo(3f / 16f);
        assertThat(parts(4, 0, false, false, 0)).extracting(PowerLoomVisuals.Part::key).doesNotContain("cloth");
        List<PowerLoomVisuals.Part> half = parts(16, 8, false, false, 0);
        assertThat(part(half, "yarn").scale().x).isEqualTo(12f / 16f);
        assertThat(part(half, "cloth").scale().x).isEqualTo(6f / 16f);
        assertThat(part(parts(0, 16, true, false, 0), "cloth").scale().x).isEqualTo(12f / 16f);
    }

    @Test
    void onlyATurningLoomMovesAndTheBarsSwingAgainstEachOther() {
        assertThat(parts(16, 0, false, false, 1)).usingRecursiveComparison().isEqualTo(parts(16, 0, false, false, 0));
        List<PowerLoomVisuals.Part> a = parts(16, 0, false, true, 0);
        List<PowerLoomVisuals.Part> b = parts(16, 0, false, true, 1);
        assertThat(part(a, "bar1").translation().y).isGreaterThan(part(b, "bar1").translation().y);
        assertThat(part(a, "bar2").translation().y).isLessThan(part(b, "bar2").translation().y);
        assertThat(part(a, "weft").translation().x).isLessThan(part(b, "weft").translation().x);
        assertThat(part(a, "shaft").rotation()).isNotEqualTo(part(b, "shaft").rotation());
    }

    @Test
    void theFacingTurnsThePartsAsTfcsRenderer() {
        PowerLoomVisuals.Part north = part(parts(0, 0, false, false, 0), "bar1");
        PowerLoomVisuals.Part south = part(PowerLoomVisuals.parts(
            new PowerLoomVisuals.Frame("south", 0, 0, 0, 0, false, false, 0)), "bar1");
        assertThat(south.translation().z).isCloseTo(-north.translation().z, org.assertj.core.data.Offset.offset(1e-6f));
    }
}
