/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.sewinggui;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.gui.ChestGeometry;
import dev.tfp.core.sewing.SewingScreen;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-PROC-57: the sewing screen art on the real checkout. */
class SewingScreenArtTest {
    private static OutputTree out;
    private static BufferedImage tfc;
    private static int images;

    @BeforeAll
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout checkout;
        try {
            checkout = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        } catch (RuntimeException e) {
            Assumptions.abort("TFC checkout is not at the pinned commit: " + e.getMessage());
            return;
        }
        assertThat(SewingScreenArt.available(checkout)).isTrue();
        out = new OutputTree();
        images = SewingScreenArt.run(checkout, out);
        tfc = SewingScreenArt.read(checkout.read(SewingScreenArt.TEXTURE), "sewing.png");
    }

    private static BufferedImage background() {
        return SewingScreenArt.read(out.get(SewingScreenArt.RP + SewingScreen.BACKGROUND.packPath()), "sewing");
    }

    @Test
    @SuppressWarnings("unchecked")
    void writesOneImageInTheGuiFont() {
        assertThat(images).isEqualTo(1);
        Map<String, Object> root = new Yaml().load(new String(out.get(SewingScreenArt.CONFIG), StandardCharsets.UTF_8));
        Map<String, Object> entries = (Map<String, Object>) root.get("images");
        assertThat(entries).containsOnlyKeys("tfp:gui/sewing");
        Map<String, Object> e = (Map<String, Object>) entries.get("tfp:gui/sewing");
        assertThat(e).containsEntry("font", "tfp:gui").containsEntry("file", SewingScreen.BACKGROUND.file())
            .containsEntry("height", SewingScreen.BACKGROUND.height())
            .containsEntry("ascent", SewingScreen.BACKGROUND.ascent());
    }

    @Test
    void pngIsTheSixRowChestWindow() {
        BufferedImage bg = background();
        assertThat(bg.getWidth()).isEqualTo(176);
        assertThat(bg.getHeight()).isEqualTo(SewingScreen.CHEST.height()).isEqualTo(222);
        assertThat(SewingScreen.DY_PLAYER).isEqualTo(25);
    }

    @Test
    void lastRowFramesAreTfcsAndSitUnderTheChestSlots() {
        BufferedImage bg = background();
        ChestGeometry chest = SewingScreen.CHEST;
        for (int t = 0; t < SewingScreen.TFC_SLOT_X.length; t++) {
            int slot = SewingScreen.SLOT_YARN + t;
            for (int j = -1; j < 17; j++) {
                for (int i = -1; i < 17; i++) {
                    assertThat(bg.getRGB(chest.slotX(slot) + i, chest.slotY(slot) + j))
                        .as("slot %d pixel (%d, %d)", t, i, j)
                        .isEqualTo(tfc.getRGB(SewingScreen.TFC_SLOT_X[t] + i, SewingScreen.TFC_SLOT_Y + j));
                }
            }
        }
        // the four button slots carry TFC's plain frame
        for (int slot = SewingScreen.BUTTON_BURLAP; slot <= SewingScreen.BUTTON_NEEDLE; slot++) {
            for (int j = -1; j < 17; j++) {
                for (int i = -1; i < 17; i++) {
                    assertThat(bg.getRGB(chest.slotX(slot) + i, chest.slotY(slot) + j))
                        .isEqualTo(tfc.getRGB(SewingScreen.TFC_SLOT_X[2] + i, SewingScreen.TFC_SLOT_Y + j));
                }
            }
        }
    }

    @Test
    void playerInventoryAndHotbarLandOnTheChestRows() {
        BufferedImage bg = background();
        ChestGeometry chest = SewingScreen.CHEST;
        for (int i = -1; i < 17; i++) {
            for (int j = -1; j < 17; j++) {
                assertThat(bg.getRGB(8 + i, chest.playerRowY(0) + j)).isEqualTo(tfc.getRGB(8 + i, 114 + j));
                assertThat(bg.getRGB(8 + i, chest.hotbarY() + j)).isEqualTo(tfc.getRGB(8 + i, 172 + j));
            }
        }
    }

    @Test
    void canvasFrameSurroundsTheGridWithTfcsBorderPixels() {
        BufferedImage bg = background();
        int dark = tfc.getRGB(SewingScreenArt.CANVAS_X + 1, SewingScreenArt.CANVAS_Y + 4 + (40 - 17) % 56); // left border column
        // the left border column next to the first grid slot, and the top border row above it, hold TFC's border colours
        assertThat(bg.getRGB(3 + 1, 40)).isEqualTo(dark);
        assertThat(bg.getRGB(60, 13 + 1)).isEqualTo(tfc.getRGB(SewingScreenArt.CANVAS_X + 4 + (60 - 7) % 104, SewingScreenArt.CANVAS_Y + 1));
        // the cloth under the slots is TFC's cloth, not the panel grey
        int panel = tfc.getRGB(4, SewingScreenArt.PLAIN_ROW);
        for (int y = 17; y < 107; y += 7) {
            for (int x = 7; x < 169; x += 7) {
                assertThat(bg.getRGB(x, y)).as("cloth (%d, %d)", x, y).isNotEqualTo(panel);
            }
        }
    }
}
