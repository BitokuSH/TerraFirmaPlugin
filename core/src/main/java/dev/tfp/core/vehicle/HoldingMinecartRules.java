/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/entities/misc/HoldingMinecart.java @ c3b4d9536
 */
package dev.tfp.core.vehicle;

/**
 * PAR-DECO-11: the holding minecart's rules as pure code: the powder keg fuse, when it explodes and what it drops. The
 * strength comes from the powder keg ({@code PowderkegBlockEntity.getStrength}); -1 means "no sealed keg inside".
 */
public final class HoldingMinecartRules {
    public static final int NO_FUSE = -1;
    /** {@code primeFuse}: {@code this.fuse = 80}. */
    public static final int FUSE_TICKS = 80;
    /** {@code causeFallDamage}: a fall of at least 3 blocks sets a keg off. */
    public static final float EXPLODE_FALL_DISTANCE = 3.0F;
    /** {@code tick}: {@code delta >= (double) 0.01F} after a horizontal collision. */
    public static final double COLLISION_SPEED_SQR = (double) 0.01F;
    /** {@code getPowderkegStrength}: no sealed keg. */
    public static final int NO_KEG = -1;

    private HoldingMinecartRules() {
    }

    /** The cart after one tick: the new fuse, whether it explodes and whether it smokes. */
    public record Tick(int fuse, boolean explode, boolean smoke) {
    }

    /**
     * {@code HoldingMinecart.tick} (after {@code super.tick()}) inside {@code ifPowderkeg}: a fuse above 0 counts down and
     * smokes, a fuse at 0 explodes; then a horizontal collision at speed (squared horizontal motion at least 0.01F) also
     * explodes. Nothing happens without a keg ({@code strength == NO_KEG}).
     */
    public static Tick tick(int fuse, int strength, boolean horizontalCollision, double horizontalSpeedSqr) {
        if (strength == NO_KEG) {
            return new Tick(fuse, false, false);
        }
        boolean explode = false;
        boolean smoke = false;
        if (fuse > 0) {
            fuse--;
            smoke = true;
        } else if (fuse == 0) {
            explode = true;
        }
        if (horizontalCollision && horizontalSpeedSqr >= COLLISION_SPEED_SQR) {
            explode = true;
        }
        return new Tick(fuse, explode, smoke);
    }

    /** {@code activateMinecart}: a powered activator rail primes an unprimed cart; {@code primeFuse} needs a keg. */
    public static int activate(int fuse, boolean powered, int strength) {
        return powered && fuse < 0 ? prime(fuse, strength) : fuse;
    }

    /** {@code primeFuse} (also the entity event 10): sets the fuse to 80 when a keg is inside. */
    public static int prime(int fuse, int strength) {
        return strength == NO_KEG ? fuse : FUSE_TICKS;
    }

    /** {@code isPrimed}. */
    public static boolean isPrimed(int fuse) {
        return fuse > NO_FUSE;
    }

    /** {@code hurt}: a burning arrow sets a keg off. */
    public static boolean explodesOnArrow(boolean arrowOnFire, int strength) {
        return arrowOnFire && strength != NO_KEG;
    }

    /** {@code causeFallDamage}. */
    public static boolean explodesOnFall(float distance, int strength) {
        return distance >= EXPLODE_FALL_DISTANCE && strength != NO_KEG;
    }

    /**
     * {@code destroy}: a fire or explosion kills the cart: a keg explodes instead of dropping the held item. Otherwise the
     * held item drops when the {@code doEntityDrops} rule is on.
     */
    public static Destroyed destroy(boolean fireOrExplosion, int strength, boolean doEntityDrops) {
        if (fireOrExplosion && strength != NO_KEG) {
            return Destroyed.EXPLODES;
        }
        return doEntityDrops ? Destroyed.DROPS_HELD_ITEM : Destroyed.NOTHING;
    }

    public enum Destroyed { EXPLODES, DROPS_HELD_ITEM, NOTHING }

    /**
     * {@code interact}: sneaking with an empty main hand (even when the passed hand is the off hand) takes the held block
     * back and turns the cart into a plain minecart; server side only.
     */
    public static boolean picksUpHeldBlock(boolean secondaryUse, boolean sneaking, boolean mainHandEmpty, boolean clientSide) {
        return secondaryUse && sneaking && mainHandEmpty && !clientSide;
    }

    /**
     * {@code getDisplayBlockState}: the held block shows sealed when its stack carries barrel or contents data, and lit when
     * it is a powder keg and the cart is primed.
     */
    public static boolean displaysSealed(boolean blockHasSealed, boolean stackHasBarrelOrContents) {
        return blockHasSealed && stackHasBarrelOrContents;
    }

    public static boolean displaysLit(boolean blockHasLit, int fuse) {
        return blockHasLit && isPrimed(fuse);
    }
}
