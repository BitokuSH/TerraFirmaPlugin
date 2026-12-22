/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.vehicle.BoatRules.Hit;
import dev.tfp.core.vehicle.BoatRules.Use;
import dev.tfp.core.vehicle.HoldingMinecartRules.Destroyed;
import dev.tfp.core.vehicle.HoldingMinecartRules.Tick;
import org.junit.jupiter.api.Test;

/** PAR-DECO-11: boat and holding minecart rules against TFC's source. */
class VehicleRulesTest {
    private static final int KEG = 5;

    @Test
    void boatItemPassesOnMissAndEntitiesAndFailsOnACollision() {
        assertThat(BoatRules.use(Hit.MISS, false, true)).isEqualTo(Use.PASS);
        assertThat(BoatRules.use(Hit.BLOCK, true, true)).isEqualTo(Use.PASS);
        assertThat(BoatRules.use(Hit.ENTITY, false, true)).isEqualTo(Use.PASS);
        assertThat(BoatRules.use(Hit.BLOCK, false, false)).isEqualTo(Use.FAIL);
        assertThat(BoatRules.use(Hit.BLOCK, false, true)).isEqualTo(Use.PLACE);
        assertThat(BoatRules.CHEST_BOAT_SLOTS).isEqualTo(18);
        assertThat(BoatRules.convertsToChestBoat(true)).isTrue();
    }

    @Test
    void fuseCountsDownFromEightyAndExplodesAtZero() {
        int fuse = HoldingMinecartRules.prime(HoldingMinecartRules.NO_FUSE, KEG);
        assertThat(fuse).isEqualTo(80);
        int ticks = 0;
        Tick t;
        do {
            t = HoldingMinecartRules.tick(fuse, KEG, false, 0);
            fuse = t.fuse();
            ticks++;
        } while (!t.explode());
        // 80 smoking ticks (80 -> 0) and the explosion on the 81st
        assertThat(ticks).isEqualTo(81);
        assertThat(fuse).isZero();
        assertThat(HoldingMinecartRules.tick(5, KEG, false, 0)).isEqualTo(new Tick(4, false, true));
    }

    @Test
    void unprimedCartWithoutAFuseDoesNothingUntilItHitsSomething() {
        assertThat(HoldingMinecartRules.tick(-1, KEG, false, 0)).isEqualTo(new Tick(-1, false, false));
        assertThat(HoldingMinecartRules.tick(-1, KEG, true, 0.0099).explode()).isFalse();
        assertThat(HoldingMinecartRules.tick(-1, KEG, true, 0.01).explode()).isTrue(); // (double) 0.01F is 0.00999999977..., just below 0.01
        assertThat(HoldingMinecartRules.tick(-1, KEG, true, 0.00999999).explode()).isFalse();
        assertThat(HoldingMinecartRules.tick(-1, KEG, false, 1.0).explode()).isFalse();
        assertThat(HoldingMinecartRules.tick(0, HoldingMinecartRules.NO_KEG, true, 1.0)).isEqualTo(new Tick(0, false, false));
    }

    @Test
    void activationPrimesOnlyAnUnprimedCartWithAKeg() {
        assertThat(HoldingMinecartRules.activate(-1, true, KEG)).isEqualTo(80);
        assertThat(HoldingMinecartRules.activate(-1, false, KEG)).isEqualTo(-1);
        assertThat(HoldingMinecartRules.activate(30, true, KEG)).isEqualTo(30);
        assertThat(HoldingMinecartRules.activate(-1, true, HoldingMinecartRules.NO_KEG)).isEqualTo(-1);
        assertThat(HoldingMinecartRules.isPrimed(0)).isTrue();
        assertThat(HoldingMinecartRules.isPrimed(-1)).isFalse();
    }

    @Test
    void damageFallAndDestroyRules() {
        assertThat(HoldingMinecartRules.explodesOnArrow(true, KEG)).isTrue();
        assertThat(HoldingMinecartRules.explodesOnArrow(false, KEG)).isFalse();
        assertThat(HoldingMinecartRules.explodesOnFall(3.0F, KEG)).isTrue();
        assertThat(HoldingMinecartRules.explodesOnFall(2.9F, KEG)).isFalse();
        assertThat(HoldingMinecartRules.explodesOnFall(10F, HoldingMinecartRules.NO_KEG)).isFalse();
        assertThat(HoldingMinecartRules.destroy(true, KEG, true)).isEqualTo(Destroyed.EXPLODES);
        assertThat(HoldingMinecartRules.destroy(true, HoldingMinecartRules.NO_KEG, true)).isEqualTo(Destroyed.DROPS_HELD_ITEM);
        assertThat(HoldingMinecartRules.destroy(false, KEG, true)).isEqualTo(Destroyed.DROPS_HELD_ITEM);
        assertThat(HoldingMinecartRules.destroy(false, KEG, false)).isEqualTo(Destroyed.NOTHING);
    }

    @Test
    void pickUpAndDisplay() {
        assertThat(HoldingMinecartRules.picksUpHeldBlock(true, true, true, false)).isTrue();
        assertThat(HoldingMinecartRules.picksUpHeldBlock(true, true, false, false)).isFalse();
        assertThat(HoldingMinecartRules.picksUpHeldBlock(true, true, true, true)).isFalse();
        assertThat(HoldingMinecartRules.displaysSealed(true, true)).isTrue();
        assertThat(HoldingMinecartRules.displaysSealed(true, false)).isFalse();
        assertThat(HoldingMinecartRules.displaysLit(true, 40)).isTrue();
        assertThat(HoldingMinecartRules.displaysLit(true, -1)).isFalse();
    }
}
