/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/client/screen/PotScreen.java @ c3b4d9536 (renderBg: the fluid band, the output's
 *       render texture or fluid colour, else the tank fluid's colour; -1 draws nothing),
 * file: src/main/java/net/dries007/tfc/common/recipes/SoupPotRecipe.java @ c3b4d9536 (getFluidColor)
 */
package dev.tfp.paper.pot.gui;

import dev.tfp.core.fluid.TfcFluid;
import dev.tfp.core.fluid.TfcFluids;
import dev.tfp.core.pot.PotOutput;
import dev.tfp.core.vessel.FluidAmount;
import java.util.List;
import java.util.stream.Stream;

/**
 * PAR-HEAT-39: which frame of the {@code tfp:gui/pot_band} strip TFC's fluid band shows. The frames are every colour the
 * band can take ({@link #COLOURS}), then the jam textures ({@link #JAMS}); datagen ({@code potgui/PotScreenArt}) builds the
 * strip in the same order. A title glyph cannot be tinted per screen, so each colour is baked into its own frame.
 */
public final class PotBand {
    /** No band (an empty tank and no output): the layer is hidden. */
    public static final int NONE = -1;
    /** TFC {@code SoupPotRecipe.SoupOutput.getFluidColor}. */
    public static final int SOUP_COLOUR = 0xFFA64214;
    /** TFC's "no colour": an untinted fluid (lava, milk) draws no band either. */
    private static final int NO_COLOUR = -1;

    /** The distinct fluid colours in {@link TfcFluids#all()} order, then the soup's. */
    public static final List<Integer> COLOURS = Stream.concat(TfcFluids.all().stream().map(TfcFluid::colour),
        Stream.of(SOUP_COLOUR)).filter(c -> c != NO_COLOUR).distinct().toList();
    /** The names of TFC's {@code textures/block/jar/*.png}, sorted. */
    public static final List<String> JAMS = List.of("banana", "blackberry", "blueberry", "bunchberry", "cherry",
        "cloudberry", "cranberry", "elderberry", "gooseberry", "green_apple", "lemon", "melon_slice", "olive", "orange",
        "peach", "peanut", "plum", "raspberry", "red_apple", "snowberry", "strawberry", "wintergreen_berry");
    public static final int FRAMES = COLOURS.size() + JAMS.size();

    private PotBand() {
    }

    /** The frame the output draws by itself, or {@link #NONE} (no output, or a jam texture TFC does not have). */
    public static int outputFrame(PotOutput output) {
        if (output.isEmpty()) {
            return NONE;
        }
        return switch (output) {
            case PotOutput.Soup s -> COLOURS.indexOf(SOUP_COLOUR);
            case PotOutput.Jam j -> {
                int jam = JAMS.indexOf(j.texture().substring(j.texture().lastIndexOf('/') + 1));
                yield jam < 0 ? NONE : COLOURS.size() + jam;
            }
            case PotOutput.None n -> NONE;
        };
    }

    /** The output's frame if it has one, else the tank fluid's colour, else {@link #NONE}. */
    public static int frame(int outputFrame, FluidAmount tank) {
        if (outputFrame != NONE) {
            return outputFrame;
        }
        if (tank.isEmpty()) {
            return NONE;
        }
        return TfcFluids.get(tank.fluid()).map(f -> COLOURS.indexOf(f.colour())).orElse(NONE);
    }
}
