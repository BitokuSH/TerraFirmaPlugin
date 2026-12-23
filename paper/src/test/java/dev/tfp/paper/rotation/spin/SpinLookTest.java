/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.rotation.spin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.tfp.core.rotation.RotationAxis;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** PAR-MECH-29: the looks of the water wheel and the windmill, and how TFC's renderer lays the blades. */
class SpinLookTest {
    private static final String MILL = "tfp:wood/windmill/ash";

    private static List<String> items(SpinLook look) {
        return look.parts().stream().map(SpinPart::item).toList();
    }

    @Test
    void eachBladeKindHasItsRenderItem() {
        assertThat(SpinLook.bladeItem("tfp:windmill_blade/white")).contains("tfp:render/power/windmill_blade");
        assertThat(SpinLook.bladeItem("tfp:windmill_blade/light_blue")).contains("tfp:render/power/windmill_blade/light_blue");
        assertThat(SpinLook.bladeItem("tfp:lattice_windmill_blade")).contains("tfp:render/power/windmill_blade_lattice");
        assertThat(SpinLook.bladeItem("tfp:rustic_windmill_blade")).contains("tfp:render/power/windmill_blade_rustic");
        assertThat(SpinLook.bladeItem("tfp:ingot/steel")).isEmpty();
    }

    @Test
    void looksOfTheSpinningBlocks() {
        assertThat(SpinLook.of("tfp:wood/axle/oak", List.of())).contains(SpinLook.shaft("tfp:render/rotation/wood/axle/oak"));
        assertThat(items(SpinLook.of("tfp:wood/water_wheel/oak", List.of()).orElseThrow()))
            .containsExactly("tfp:render/power/water_wheel/oak");
        assertThat(SpinLook.of("tfp:wood/encased_axle/oak", List.of())).isEmpty();
        // before its first blade is stored a windmill is its shaft; an unknown blade is skipped but keeps its place
        assertThat(items(SpinLook.of(MILL, List.of()).orElseThrow())).containsExactly("tfp:render/power/windmill_axle/ash");
        SpinLook odd = SpinLook.of(MILL, List.of(Optional.empty(), Optional.of("tfp:lattice_windmill_blade"))).orElseThrow();
        assertThat(odd.parts()).containsExactly(SpinPart.shaft("tfp:render/power/windmill_axle/ash"),
            SpinPart.blade("tfp:render/power/windmill_blade_lattice", 1, 2));
    }

    /** TFC hasFullIdenticalSet: only five rustic blades have extras. */
    @Test
    void fiveRusticBladesDrawTheExtras() {
        Optional<String> rustic = Optional.of("tfp:rustic_windmill_blade");
        assertThat(items(SpinLook.of(MILL, Collections.nCopies(5, rustic)).orElseThrow()).subList(1, 6))
            .containsOnly("tfp:render/power/windmill_blade_rustic_full");
        assertThat(items(SpinLook.of(MILL, Collections.nCopies(4, rustic)).orElseThrow()).subList(1, 5))
            .containsOnly("tfp:render/power/windmill_blade_rustic");
        assertThat(items(SpinLook.of(MILL, List.of(rustic, rustic, rustic, rustic, Optional.of("tfp:windmill_blade/red")))
            .orElseThrow())).doesNotContain("tfp:render/power/windmill_blade_rustic_full");
    }

    /** The crankshaft's stub next to a windmill or water wheel is the plain axle of its wood. */
    @Test
    void theStubItemOfASource() {
        assertThat(CrankFeed.stubItem("tfp:render/power/windmill_axle/oak")).contains("tfp:render/rotation/wood/axle/oak");
        assertThat(CrankFeed.stubItem("tfp:render/power/water_wheel/oak")).contains("tfp:render/rotation/wood/axle/oak");
        assertThat(CrankFeed.stubItem("tfp:render/power/windmill_blade")).isEmpty();
    }

    /** The point {@code p} of a model (from the block centre) as the client draws it: left, right, then its half turn about y. */
    private static double[] shown(SpinPart part, RotationAxis axis, double phi, double[] p) {
        double[] q = SpinQuaternions.mul(SpinQuaternions.about(axis, phi / 2), SpinQuaternions.mul(
            SpinQuaternions.mul(SpinQuaternions.about(axis, phi / 2), part.base(axis)), SpinQuaternions.about(0, 1, 0, Math.PI)));
        double[] v = SpinQuaternions.mul(SpinQuaternions.mul(q, new double[] {p[0], p[1], p[2], 0}),
            new double[] {-q[0], -q[1], -q[2], q[3]});
        return new double[] {v[0], v[1], v[2]};
    }

    /**
     * WindmillBlockEntityRenderer: blade i turns by -(angle + 2 pi / count i) about the model's x, then YN 90 for axis z. The
     * blade hangs down (0, -1, 0) and its sail's face looks along x.
     */
    @Test
    void theBladesLieAsTfcTurnsThem() {
        for (int count : new int[] {1, 3, 5}) {
            for (int i = 0; i < count; i++) {
                for (double angle : new double[] {0, 0.7, 4}) {
                    SpinPart blade = SpinPart.blade("tfp:b", i, count);
                    double t = -(angle + 2 * Math.PI / count * i);
                    // Rx(t) (0, -1, 0) = (0, -cos t, -sin t); YN 90 maps (x, y, z) to (-z, y, x)
                    assertThat(shown(blade, RotationAxis.X, -angle, new double[] {0, -1, 0}))
                        .containsExactly(new double[] {0, -Math.cos(t), -Math.sin(t)}, within(1e-9));
                    assertThat(shown(blade, RotationAxis.Z, -angle, new double[] {0, -1, 0}))
                        .containsExactly(new double[] {Math.sin(t), -Math.cos(t), 0}, within(1e-9));
                    assertThat(shown(blade, RotationAxis.Z, -angle, new double[] {1, 0, 0}))
                        .containsExactly(new double[] {0, 0, 1}, within(1e-9));
                }
            }
        }
        // WaterWheelBlockEntityRenderer: main.xRot = -angle, YN 90 for axis z
        SpinPart wheel = SpinPart.wheel("tfp:w");
        assertThat(shown(wheel, RotationAxis.X, -0.7, new double[] {0, 1, 0}))
            .containsExactly(new double[] {0, Math.cos(-0.7), Math.sin(-0.7)}, within(1e-9));
        assertThat(shown(wheel, RotationAxis.Z, -0.7, new double[] {0, 1, 0}))
            .containsExactly(new double[] {-Math.sin(-0.7), Math.cos(-0.7), 0}, within(1e-9));
        assertThat(wheel.scale()).isEqualTo(4f);
        assertThat(SpinPart.shaft("tfp:s").scale()).isEqualTo(1f);
    }
}
