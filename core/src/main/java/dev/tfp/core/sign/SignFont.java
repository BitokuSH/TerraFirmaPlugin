/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.sign;

/** PAR-DECO-28: advance widths of the default font, for the editor's limit on what a client sends. */
public final class SignFont {
    /** The narrowest glyph: characters outside ASCII are never judged wider than they are. */
    private static final int NARROWEST = 2;

    private SignFont() {
    }

    public static int width(String line) {
        return line.codePoints().map(SignFont::advance).sum();
    }

    private static int advance(int c) {
        if (c > 126) {
            return NARROWEST;
        }
        return switch (c) {
            case '!', '\'', ',', '.', ':', ';', 'i', '|' -> 2;
            case '`', 'l' -> 3;
            case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}' -> 4;
            case '<', '>', 'f', 'k' -> 5;
            case '@', '~' -> 7;
            default -> 6;
        };
    }
}
