/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-DECO-32: the boat and chest minecart items on the real checkout. */
class VehicleItemsTest {
    private static TfcCheckout tfc;
    private static OutputTree out;

    @BeforeAll
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        try {
            tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        } catch (RuntimeException e) {
            Assumptions.abort("TFC checkout is not at the pinned commit: " + e.getMessage());
            return;
        }
        assertThat(VehicleItems.available(tfc)).isTrue();
        out = new OutputTree();
        VehicleItems.run(tfc, out);
    }

    @Test
    @SuppressWarnings("unchecked")
    void twentyWoodsHaveABoatAndAChestMinecart() {
        assertThat(VehicleItems.woods(tfc)).hasSize(20).contains("maple", "palm");
        Map<String, Object> root = new Yaml().load(new String(out.get(VehicleItems.CONFIG), StandardCharsets.UTF_8));
        Map<String, Map<String, Object>> items = (Map<String, Map<String, Object>>) root.get("items");
        assertThat(items).hasSize(40);
        Map<String, Object> boat = (Map<String, Object>) items.get("tfp:wood/boat/maple").get("data");
        assertThat(boat.get("max_stack_size")).as("item_size/boats: heavy").isEqualTo(4);
        Map<String, Object> cart = (Map<String, Object>) items.get("tfp:wood/chest_minecart/maple").get("data");
        assertThat(cart.get("max_stack_size")).as("item_size/minecarts: very heavy").isEqualTo(1);
    }

    @Test
    void texturesModelsAndBothLocalesAreWritten() {
        for (String wood : VehicleItems.woods(tfc)) {
            assertThat(out.files()).containsKey(VehicleItems.RP + "models/item/wood/boat/" + wood + ".json");
            assertThat(out.files()).containsKey(VehicleItems.RP + "textures/item/wood/boat_" + wood + ".png");
            assertThat(out.files())
                .containsKey(VehicleItems.RP + "textures/item/wood/chest_minecart_cover_" + wood + ".png");
        }
        assertThat(out.files()).containsKey(VehicleItems.LANG_RP + "en_us.json")
            .containsKey(VehicleItems.LANG_RP + "tr_tr.json");
    }
}
