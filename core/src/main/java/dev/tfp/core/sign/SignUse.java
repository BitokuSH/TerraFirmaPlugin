/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.sign;

import java.util.Objects;

/**
 * PAR-DECO-28: what a right click on a sign does (vanilla {@code SignBlock.useItemOn} and {@code useWithoutItem}, which TFC's
 * signs inherit; {@code DyeItem}, {@code InkSacItem}, {@code GlowInkSacItem} and {@code HoneycombItem} as sign applicators).
 * Pure rules.
 */
public final class SignUse {
    /** The held item as a sign applicator. */
    public enum Tool {
        NONE, DYE, GLOW_INK, INK, WAX
    }

    public enum Outcome {
        /** The tool changed the sign: use {@link Result#text()} and one item. */
        APPLIED,
        /** The sign is waxed: only the refusal sound. */
        WAXED,
        /** Open the editor. */
        EDIT,
        /** The click does nothing here. */
        PASS
    }

    public record Result(Outcome outcome, SignText text) {
    }

    private SignUse() {
    }

    /**
     * @param front        the side the player faces
     * @param dye          the dye colour for {@link Tool#DYE}, else null
     * @param mayBuild     survival or creative
     * @param otherEditing another player has the editor of this sign open
     */
    public static Result use(SignText text, boolean front, Tool tool, String dye, boolean mayBuild, boolean otherEditing) {
        Objects.requireNonNull(text, "text");
        if (text.waxed()) {
            return new Result(Outcome.WAXED, text);
        }
        if (!mayBuild || otherEditing) {
            return new Result(Outcome.PASS, text);
        }
        SignText next = apply(text, front, tool, dye);
        return next.equals(text) ? new Result(Outcome.EDIT, text) : new Result(Outcome.APPLIED, next);
    }

    private static SignText apply(SignText text, boolean front, Tool tool, String dye) {
        SignText.Side side = text.side(front);
        if (tool == Tool.WAX) {
            return text.withWaxed(true);
        }
        if (tool == Tool.NONE || side.isEmpty()) {
            return text; // SignApplicator.canApplyToSign: only a written side takes ink and dye
        }
        return text.withSide(front, switch (tool) {
            case DYE -> side.withColor(dye);
            case GLOW_INK -> side.withGlowing(true);
            default -> side.withGlowing(false);
        });
    }
}
