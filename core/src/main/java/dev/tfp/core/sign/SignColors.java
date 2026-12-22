/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.sign;

import java.util.Map;

/** PAR-DECO-28: the colours of sign text (vanilla {@code DyeColor.getTextColor} and {@code SignRenderer.getDarkColor}). */
public final class SignColors {
    private static final Map<String, Integer> TEXT = Map.ofEntries(Map.entry("white", 0xFFFFFF), Map.entry("orange", 0xFF681F),
        Map.entry("magenta", 0xFF00FF), Map.entry("light_blue", 0x9AC0CD), Map.entry("yellow", 0xFFFF00),
        Map.entry("lime", 0xBFFF00), Map.entry("pink", 0xFF69B4), Map.entry("gray", 0x808080),
        Map.entry("light_gray", 0xD3D3D3), Map.entry("cyan", 0x00FFFF), Map.entry("purple", 0xA020F0),
        Map.entry("blue", 0x0000FF), Map.entry("brown", 0x8B4513), Map.entry("green", 0x00FF00),
        Map.entry("red", 0xFF0000), Map.entry("black", 0x000000));

    private SignColors() {
    }

    /** The RGB a side is drawn in: the dye's text colour when glowing, 0.4 of it otherwise. */
    public static int rgb(SignText.Side side) {
        int c = TEXT.get(side.color());
        return side.glowing() ? c : dark(c >> 16 & 255) << 16 | dark(c >> 8 & 255) << 8 | dark(c & 255);
    }

    private static int dark(int channel) {
        return (int) (channel * 0.4f);
    }
}
