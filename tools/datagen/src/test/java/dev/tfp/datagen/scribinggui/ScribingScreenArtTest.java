/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.scribinggui;

import static org.assertj.core.api.Assertions.assertThat;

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

/** PAR-PROC-56: the scribing screen art on the real checkout. */
class ScribingScreenArtTest {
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
        assertThat(ScribingScreenArt.available(checkout)).isTrue();
        out = new OutputTree();
        images = ScribingScreenArt.run(checkout, out);
        tfc = ScribingScreenArt.read(checkout.read(ScribingScreenArt.TEXTURE), "scribing_table.png");
    }

    private static BufferedImage background() {
        return ScribingScreenArt.read(out.get(ScribingScreenArt.RP + ScribingScreenArt.IMAGE.packPath()), "scribing");
    }

    @Test
    @SuppressWarnings("unchecked")
    void writesOneImageInTheGuiFont() {
        assertThat(images).isEqualTo(1);
        Map<String, Object> root = new Yaml().load(new String(out.get(ScribingScreenArt.CONFIG), StandardCharsets.UTF_8));
        Map<String, Object> entries = (Map<String, Object>) root.get("images");
        assertThat(entries).containsOnlyKeys("tfp:gui/scribing_table");
        Map<String, Object> e = (Map<String, Object>) entries.get("tfp:gui/scribing_table");
        assertThat(e).containsEntry("font", "tfp:gui").containsEntry("file", "tfp:font/gui/scribing_table.png")
            .containsEntry("height", 166).containsEntry("ascent", ScribingScreenArt.IMAGE.ascent());
    }

    @Test
    void pngIsTheAnvilWindowWithTfcsSlotFramesUnderTheAnvilSlots() {
        BufferedImage bg = background();
        assertThat(bg.getWidth()).isEqualTo(176);
        assertThat(bg.getHeight()).isEqualTo(166);
        // the anvil's slots: item (27, 47), ink (76, 47), result (134, 47); the frame is one pixel up and left
        for (int sx : new int[] {27, 76, 134}) {
            for (int j = -1; j < 17; j++) {
                for (int i = -1; i < 17; i++) {
                    assertThat(bg.getRGB(sx + i, 47 + j)).as("slot %d (%d, %d)", sx, i, j).isEqualTo(tfc.getRGB(sx + i, 47 + j));
                }
            }
        }
    }

    @Test
    void theRedPlaceholderIsReplacedByTfcsFieldTile() {
        BufferedImage bg = background();
        for (int j = 0; j < 16; j++) {
            for (int i = 0; i < 110; i++) {
                assertThat(bg.getRGB(59 + i, 20 + j)).isEqualTo(tfc.getRGB(i, 182 + j));
                assertThat(bg.getRGB(59 + i, 20 + j)).isNotEqualTo(0xFFFF0000);
            }
        }
    }
}
