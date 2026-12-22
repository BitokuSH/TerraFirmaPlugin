/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/GlassBlowpipeItem.java @ c3b4d9536 (useOn: the copy, the recipe, the heat)
 */
package dev.tfp.core.glassblock;

import dev.tfp.core.craft.CraftOutput;
import dev.tfp.core.glass.GlassOperation;
import dev.tfp.core.glass.GlassRecipe;
import dev.tfp.core.glass.GlassRules;
import dev.tfp.core.glass.GlassState;
import java.util.Collection;
import java.util.Optional;

/** The two pours of a glass blowpipe: whether its glass has a recipe that ends with the pour, and whether it is hot enough. */
public final class GlassPour {
    /**
     * @param result what the pour makes
     * @param hot    false: TFC says "not hot enough" and leaves the blowpipe as it is
     */
    public record Attempt(CraftOutput result, boolean hot) {
    }

    private GlassPour() {
    }

    /**
     * @param op {@link GlassOperation#BASIN_POUR} or {@link GlassOperation#TABLE_POUR}
     * @return empty when no recipe matches the glass with {@code op} as its next step
     */
    public static Optional<Attempt> attempt(Collection<GlassRecipe> recipes, GlassState glass, GlassOperation op, float temperature) {
        return GlassRules.output(recipes, GlassRules.apply(glass, op))
            .map(out -> new Attempt(out, GlassRules.isHotEnough(op, temperature)));
    }
}
