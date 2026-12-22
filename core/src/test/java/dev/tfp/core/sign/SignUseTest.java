/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.sign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** PAR-DECO-28: golden values of the text pose and colours, and the click rules. */
class SignUseTest {
    private static final SignText WRITTEN = SignText.EMPTY.withSide(true, SignText.Side.EMPTY.withLine(0, "hello"));

    private static SignUse.Result use(SignText text, SignUse.Tool tool, String dye) {
        return SignUse.use(text, true, tool, dye, true, false);
    }

    @Test
    void dyeAndInkNeedAWrittenSideAndAChange() {
        SignUse.Result red = use(WRITTEN, SignUse.Tool.DYE, "red");
        assertThat(red.outcome()).isEqualTo(SignUse.Outcome.APPLIED);
        assertThat(red.text().front().color()).isEqualTo("red");
        assertThat(red.text().back()).isEqualTo(SignText.Side.EMPTY);
        assertThat(use(red.text(), SignUse.Tool.DYE, "red").outcome()).isEqualTo(SignUse.Outcome.EDIT);
        assertThat(use(SignText.EMPTY, SignUse.Tool.DYE, "red").outcome()).isEqualTo(SignUse.Outcome.EDIT);
        SignUse.Result glow = use(WRITTEN, SignUse.Tool.GLOW_INK, null);
        assertThat(glow.text().front().glowing()).isTrue();
        assertThat(use(WRITTEN, SignUse.Tool.INK, null).outcome()).isEqualTo(SignUse.Outcome.EDIT);
        assertThat(use(glow.text(), SignUse.Tool.INK, null).text()).isEqualTo(WRITTEN);
    }

    @Test
    void waxWorksOnABlankSignAndThenRefusesEverything() {
        SignUse.Result wax = use(SignText.EMPTY, SignUse.Tool.WAX, null);
        assertThat(wax.outcome()).isEqualTo(SignUse.Outcome.APPLIED);
        for (SignUse.Tool tool : SignUse.Tool.values()) {
            assertThat(use(wax.text(), tool, "red").outcome()).isEqualTo(SignUse.Outcome.WAXED);
        }
    }

    @Test
    void anotherEditorOrAdventureModeLeavesTheSignAlone() {
        assertThat(SignUse.use(WRITTEN, true, SignUse.Tool.WAX, null, true, true).outcome()).isEqualTo(SignUse.Outcome.PASS);
        assertThat(SignUse.use(WRITTEN, true, SignUse.Tool.NONE, null, false, false).outcome()).isEqualTo(SignUse.Outcome.PASS);
    }

    @Test
    void coloursAreDarkenedUnlessGlowing() {
        SignText.Side white = SignText.Side.EMPTY.withColor("white");
        assertThat(SignColors.rgb(white)).isEqualTo(0x666666);
        assertThat(SignColors.rgb(white.withGlowing(true))).isEqualTo(0xFFFFFF);
        assertThat(SignColors.rgb(SignText.Side.EMPTY.withColor("orange").withGlowing(true))).isEqualTo(16738335);
        for (String color : SignText.COLORS) {
            assertThat(SignColors.rgb(SignText.Side.EMPTY.withColor(color))).isBetween(0, 0xFFFFFF);
        }
    }

    @Test
    void textPosesAreVanillas() {
        SignKind.Pose standing = SignKind.STANDING.textPose(90f, true);
        assertThat(standing.yaw()).isEqualTo(90f);
        assertThat(standing.y()).isEqualTo(0.833333, within(1e-5));
        assertThat(standing.z()).isEqualTo(0.046667, within(1e-5));
        assertThat(standing.pixel()).isEqualTo(0.0104167, within(1e-6));
        assertThat(SignKind.WALL.textPose(0f, true).z()).isEqualTo(-0.390833, within(1e-5));
        assertThat(SignKind.WALL.textPose(270f, false)).satisfies(p -> {
            assertThat(p.yaw()).isEqualTo(90f);
            assertThat(p.y()).isEqualTo(0.520833, within(1e-5));
            assertThat(p.z()).isEqualTo(0.484167, within(1e-5));
        });
        assertThat(SignKind.HANGING.textPose(0f, true)).satisfies(p -> {
            assertThat(p.y()).isEqualTo(0.305, within(1e-9));
            assertThat(p.pixel()).isEqualTo(0.0140625, within(1e-9));
        });
    }

    @Test
    void kindsKnowTheirItemAndYaw() {
        SignKind wall = SignKind.of("tfp:wood/wall_sign/oak").orElseThrow();
        assertThat(wall.itemId("tfp:wood/wall_sign/oak")).isEqualTo("tfp:wood/sign/oak");
        SignKind hanging = SignKind.of("tfp:wood/wall_hanging_sign/copper/oak").orElseThrow();
        assertThat(hanging.itemId("tfp:wood/wall_hanging_sign/copper/oak")).isEqualTo("tfp:wood/hanging_sign/copper/oak");
        assertThat(wall.yaw(Map.of("facing", "south"))).isEqualTo(0f);
        assertThat(SignKind.of("tfp:wood/planks/oak")).isEmpty();
        assertThat(wall.facesFront(0f, 0, 0, 0.5, 3)).isTrue();
        assertThat(wall.facesFront(0f, 0, 0, 0.5, -3)).isFalse();
        // in the block's plane, in front of the board at its back
        assertThat(wall.facesFront(0f, 0, 0, 0.5, 0.4)).isTrue();
        assertThat(SignKind.STANDING.facesFront(0f, 0, 0, 0.5, 0.4)).isFalse();
    }

    @Test
    void linesAreCutToTheSignsWidthAndLoseTheirCodes() {
        assertThat(SignFont.width("iW ")).isEqualTo(12);
        List<String> lines = SignText.sanitize(List.of("\u00A7cred", "WWWWWWWWWWW", "WWWWWWWWWW"), SignFont::width, 60);
        assertThat(lines.get(0)).isEqualTo("red");
        assertThat(lines.get(2)).isEqualTo("WWWWWWWWWW");
        assertThat(SignFont.width(lines.get(1))).isLessThanOrEqualTo(60);
    }

    @Test
    void aWallHangingSignFacesItsPlacerAcrossTheBeam() {
        assertThat(SignPlacement.wallHangingFacing(0f, "x")).isEqualTo("north");
        assertThat(SignPlacement.wallHangingFacing(170f, "x")).isEqualTo("south");
        assertThat(SignPlacement.wallHangingFacing(-60f, "z")).isEqualTo("west");
        assertThat(SignPlacement.wallHangingFacing(60f, "z")).isEqualTo("east");
        assertThat(SignPlacement.attaches(false, "south", "north")).isTrue();
        assertThat(SignPlacement.attaches(true, "east", "north")).isFalse();
        assertThat(SignPlacement.attaches(true, null, "north")).isTrue();
    }
}
