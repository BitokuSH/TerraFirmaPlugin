/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.blockitems;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-DATA-26: the items of the creative tab members that had none. */
class TabBlockItemsTest {
    private static OutputTree out;
    private static TfcCheckout tfc;
    private static Map<String, Map<String, Object>> items;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        out = new OutputTree();
        TabBlockItems.run(tfc, out);
        Map<String, Object> root = new Yaml().load(new String(out.get(TabBlockItems.CONFIG), StandardCharsets.UTF_8));
        assertThat(root).containsOnlyKeys("items"); // no block, so no block state
        items = (Map<String, Map<String, Object>>) root.get("items");
    }

    @Test
    void everyGroupOfTheReportHasItsItems() {
        assertThat(items).hasSize(21 + 20 + 9 + 29 + 10 + 7);
        assertThat(items).containsKeys("tfp:brick/granite", "tfp:wood/lumber/ash", "tfp:metal/unfinished_lamp/copper",
            "tfp:wild_crop/wheat", "tfp:coral/tube_dead_coral_fan", "tfp:firepit", "tfp:grill", "tfp:pot",
            "tfp:stove_pot", "tfp:plant/dead_bush", "tfp:sea_ice", "tfp:icicle");
        assertThat(items.get("tfp:brick/granite")).doesNotContainKey("behavior");
    }

    @Test
    void coralFansPlaceTheWallFanOrTheStandingFan() {
        assertThat(items.get("tfp:coral/tube_coral_fan").get("behavior")).isEqualTo(List.of(
            Map.of("type", "wall_block_item", "block", "tfp:coral/tube_coral_wall_fan"),
            Map.of("type", "block_item", "block", "tfp:coral/tube_coral_fan")));
        assertThat(items.get("tfp:firepit").get("behavior"))
            .isEqualTo(List.of(Map.of("type", "block_item", "block", "tfp:firepit")));
    }

    @Test
    void modelsNamesAndPaintedLumber() throws IOException {
        for (String id : items.keySet()) {
            assertThat(out.contains(TabBlockItems.RP + "models/item/" + id.substring("tfp:".length()) + ".json")).as(id).isTrue();
        }
        String lang = new String(out.get(TabBlockItems.LANG_RP + "en_us.json"), StandardCharsets.UTF_8);
        assertThat(lang).contains("\"item.tfp.wood.lumber.ash\"", "\"item.tfp.wild_crop.wheat\"", "\"item.tfp.firepit\"");
        byte[] ash = out.get(TabBlockItems.RP + "textures/item/wood/lumber_ash.png");
        byte[] oak = out.get(TabBlockItems.RP + "textures/item/wood/lumber_oak.png");
        assertThat(ash).isNotEqualTo(oak);
        assertThat(ImageIO.read(new ByteArrayInputStream(ash)).getWidth()).isEqualTo(16);
    }
}
