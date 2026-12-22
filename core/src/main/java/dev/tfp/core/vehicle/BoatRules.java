/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/TFCBoatItem.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/entities/misc/TFCBoat.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/entities/misc/TFCChestBoat.java @ c3b4d9536
 */
package dev.tfp.core.vehicle;

/** PAR-DECO-11: the decisions of TFC's boat item, boat and chest boat as pure code. */
public final class BoatRules {
    /** {@code TFCChestBoat.getContainerSize}: 18 slots (the 9 x 2 chest menu). */
    public static final int CHEST_BOAT_SLOTS = 18;

    private BoatRules() {
    }

    /** What the boat item does on a use. */
    public enum Use { PASS, FAIL, PLACE }

    /** What the player's ray hit ({@code HitResult.Type}). */
    public enum Hit { MISS, BLOCK, ENTITY }

    /**
     * {@code TFCBoatItem.use}: no hit passes; the player's eye inside the pick box of a pickable entity along the view
     * passes; a block hit places the boat unless it collides with something (fail); any other hit passes.
     *
     * @param eyeInsideEntityPickBox some non-spectator pickable entity in the 5 block view segment contains the eye
     * @param noCollision            {@code level.noCollision(boat, boat.getBoundingBox().inflate(-0.1))}
     */
    public static Use use(Hit hit, boolean eyeInsideEntityPickBox, boolean noCollision) {
        if (hit == Hit.MISS) {
            return Use.PASS;
        }
        if (eyeInsideEntityPickBox) {
            return Use.PASS;
        }
        if (hit == Hit.BLOCK) {
            return noCollision ? Use.PLACE : Use.FAIL;
        }
        return Use.PASS;
    }

    /** {@code TFCBoat.interact}: a chest in hand turns the boat into its chest boat (one chest is taken from the stack). */
    public static boolean convertsToChestBoat(boolean holdingChestItem) {
        return holdingChestItem;
    }

    /** {@code TFCChestBoat.canPlaceItem}: the same filter as TFC's chests ({@code TFCChestBlockEntity.isValid}). */
    public static boolean chestBoatAccepts(boolean validChestItem) {
        return validChestItem;
    }
}
