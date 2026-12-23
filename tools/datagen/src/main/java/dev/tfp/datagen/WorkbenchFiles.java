/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/wood/TFCCraftingTableBlock.java @ c3b4d9536,
 *       src/main/java/net/dries007/tfc/common/container/TFCWorkbenchContainer.java @ c3b4d9536
 */
package dev.tfp.datagen;

/** PAR-DECO-17: package access for {@code dev.tfp.datagen.workbench}: copies the block and item models. */
public final class WorkbenchFiles {
    private WorkbenchFiles() {
    }

    /** Copies TFC's block and item model of {@code path} and returns the renamed block model id. */
    public static String model(TfcCheckout tfc, OutputTree out, String path) {
        String model = MetalFamilies.cubeModel(tfc, path);
        WoodFamilies.loot(tfc, "block", path); // TFC's table must still be the plain self drop
        WoodFamilies.copyModel(tfc, out, model.substring(Json.TO_NS.length() + 1));
        WoodFamilies.copyModel(tfc, out, "item/" + path);
        return model;
    }
}
