/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.bed;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.bed.ThatchBedRules.AfterSleep;
import dev.tfp.core.bed.ThatchBedRules.Config;
import dev.tfp.core.bed.ThatchBedRules.Use;
import dev.tfp.core.world.Direction;
import java.util.List;
import org.junit.jupiter.api.Test;

/** PAR-DECO-14: the thatch bed's decisions against TFC's {@code ThatchBedBlock} and the hide interaction. */
class ThatchBedRulesTest {
    private static final Config DEF = Config.DEFAULTS;

    @Test
    void defaultsAreTfcs() {
        assertThat(DEF).isEqualTo(new Config(true, false, true));
    }

    @Test
    void useFollowsTfcsOrderOfChecks() {
        assertThat(ThatchBedRules.use(true, false, true, true, true, DEF)).isEqualTo(Use.CONSUME_CLIENT);
        // a dimension without working beds explodes before anything else, occupied or not
        assertThat(ThatchBedRules.use(false, false, true, false, true, DEF)).isEqualTo(Use.EXPLODE);
        assertThat(ThatchBedRules.use(false, true, true, true, true, DEF)).isEqualTo(Use.KICK_VILLAGER);
        assertThat(ThatchBedRules.use(false, true, true, false, true, DEF)).isEqualTo(Use.OCCUPIED_MESSAGE);
        // thunderstorms, with the config on
        assertThat(ThatchBedRules.use(false, true, false, false, true, DEF)).isEqualTo(Use.THUNDERING_MESSAGE);
        assertThat(ThatchBedRules.use(false, true, false, false, true, new Config(true, true, false))).isEqualTo(Use.SLEEP);
        // sleeping off (the default): the bed only sets the spawn
        assertThat(ThatchBedRules.use(false, true, false, false, false, DEF)).isEqualTo(Use.SET_SPAWN_ONLY);
        assertThat(ThatchBedRules.use(false, true, false, false, false, new Config(false, false, true))).isEqualTo(Use.NOTHING);
        assertThat(ThatchBedRules.use(false, true, false, false, false, new Config(false, true, true))).isEqualTo(Use.SLEEP);
    }

    @Test
    void afterSleepKeepsOrRestoresTheSpawn() {
        assertThat(ThatchBedRules.afterSleep(DEF)).isEqualTo(AfterSleep.SPAWN_SET_MESSAGE);
        assertThat(ThatchBedRules.afterSleep(new Config(false, true, true))).isEqualTo(AfterSleep.RESTORE_SPAWN);
    }

    @Test
    void aFootClickGoesToTheHead() {
        assertThat(ThatchBedRules.useOnFoot(true, true)).isEqualTo(Use.CONSUME_CLIENT);
        assertThat(ThatchBedRules.useOnFoot(false, false)).isEqualTo(Use.CONSUME_NO_HEAD);
        assertThat(ThatchBedRules.useOnFoot(false, true)).isNull();
    }

    @Test
    void headOrderIsFacingClockwiseBehindCounterClockwise() {
        assertThat(ThatchBedRules.headOrder(Direction.NORTH))
            .isEqualTo(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST));
        assertThat(ThatchBedRules.headOrder(Direction.EAST))
            .isEqualTo(List.of(Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH));
    }

    @Test
    void buildBedPicksTheFirstThatchNeighbourTheWayThePlayerIsNotStanding() {
        // thatch to the south and west: facing north the order is N, E, S, W, so south wins
        assertThat(ThatchBedRules.buildBed(true, true, false, Direction.NORTH,
            d -> d == Direction.SOUTH || d == Direction.WEST, d -> false)).isEqualTo(Direction.SOUTH);
        // the player stands on the south head: the next candidate, west
        assertThat(ThatchBedRules.buildBed(true, true, false, Direction.NORTH,
            d -> d == Direction.SOUTH || d == Direction.WEST, d -> d == Direction.SOUTH)).isEqualTo(Direction.WEST);
        assertThat(ThatchBedRules.buildBed(true, true, true, Direction.NORTH, d -> true, d -> false)).isNull();
        assertThat(ThatchBedRules.buildBed(true, false, false, Direction.NORTH, d -> true, d -> false)).isNull();
        assertThat(ThatchBedRules.buildBed(false, true, false, Direction.NORTH, d -> true, d -> false)).isNull();
        assertThat(ThatchBedRules.buildBed(true, true, false, Direction.NORTH, d -> false, d -> false)).isNull();
    }
}
