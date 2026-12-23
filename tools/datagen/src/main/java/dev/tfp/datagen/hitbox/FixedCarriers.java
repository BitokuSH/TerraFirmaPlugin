/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.hitbox;

import java.util.List;

/**
 * The carrier states a generator takes by name instead of from {@link HitboxAllocation}: hitbox-only carriers whose look is
 * an {@code entity_renderer}, on blocks vanilla items never put into a TFC world. They are listed here, in the selector's
 * package, so that every vanilla state we draw on can be read in one place ({@code HardcodedCarrierTest} forbids literals
 * elsewhere; {@code CarrierPolicyWorldgenTest} checks none of these is a worldgen placeholder).
 */
public final class FixedCarriers {
    /** The invisible full-collision carrier of renderer blocks (chests, bookshelves, woven wattle). */
    public static final String BARRIER = "minecraft:barrier";
    /** {@link #BARRIER} holding water. */
    public static final String WET_BARRIER = "minecraft:barrier[waterlogged=true]";
    /** PAR-DECO-05: the open trapdoor (the board on one edge) of PAR-DECO-02's shared twin carries the tool rack. */
    public static final String TOOL_RACK = "minecraft:oak_trapdoor[facing=%s,half=bottom,open=true,powered=false,waterlogged=false]";
    /** PAR-DECO-05: the closed top trapdoor (a plate under the ceiling of the block) carries the shelf. */
    public static final String SHELF = "minecraft:oak_trapdoor[facing=%s,half=top,open=false,powered=false,waterlogged=false]";
    /** PAR-DECO-05: vanilla's lectern state, never in a TFC world, carries the lectern with its real outline. */
    public static final String LECTERN = "minecraft:lectern[facing=%s,has_book=false,powered=false]";
    /** PAR-DECO-28: a vanilla button at the board's centre carries the wall sign (PAR-DECO-02's shared button twin). */
    public static final String WALL_SIGN = "minecraft:jungle_button[face=wall,facing=%s,powered=false]";

    /** Every state above ({@code %s} is the facing). */
    public static final List<String> ALL = List.of(BARRIER, WET_BARRIER, TOOL_RACK, SHELF, LECTERN, WALL_SIGN);

    private FixedCarriers() {
    }
}
