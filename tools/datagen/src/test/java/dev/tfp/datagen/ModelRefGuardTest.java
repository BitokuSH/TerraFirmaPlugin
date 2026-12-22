/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** PAR-WORLD-69: {@link ModelRefGuard} on small trees; the real output passes it in every full generation. */
class ModelRefGuardTest {
    static final String CONFIG = "craftengine/tfp/configuration/a.yml";
    static final String VISUALS = "visuals/1.21/level-2/nether-end-off/visual_templates.yml";
    static final String ASSETS = "craftengine/tfp/resourcepack/assets/tfp/";

    /** A tree with one model, {@code tfp:block/a}, and its texture. */
    static OutputTree tree() {
        OutputTree out = new OutputTree();
        out.put(ASSETS + "textures/block/a.png", new byte[] {1});
        out.put(ASSETS + "models/block/a.json",
            "{\"parent\": \"minecraft:block/cube_all\", \"textures\": {\"all\": \"tfp:block/a\", \"side\": \"#all\"}}");
        return out;
    }

    @Test
    void resolvedVanillaAndTemplatedReferencesPass() {
        OutputTree out = tree();
        out.put(CONFIG, "a:\n  template: tfp:block/device\n  model: tfp:block/a\n  render_model: 'tfp:block/a'\n"
            + "b:\n  model: minecraft:block/empty\n  path: tfp:block/${wood}\n  model: ${render_model}\n"
            + "c:\n  model:\n    path: tfp:item/made_by_ce\n    generation:\n      parent: minecraft:block/cube_all\n");
        out.put(VISUALS, "v:\n  model:\n    path: tfp:block/a\n    x: 90\n");
        out.put(ASSETS + "items/a.json", "{\"model\": {\"type\": \"minecraft:model\", \"model\": \"tfp:block/a\"}}");
        assertThat(ModelRefGuard.unresolved(out)).isEmpty();
        assertThatCode(() -> ModelRefGuard.check(out)).doesNotThrowAnyException();
    }

    @Test
    void theTwoCausesOfTheMagentaTreesFail() {
        OutputTree out = tree();
        out.put(CONFIG, "items:\n  tfp:render/crop:\n    arguments:\n      render_model: tfc:block/a\n");
        out.put(VISUALS, "v:\n  axis_y:\n    model: tfp:block/wood/log/oak\n  axis_z:\n    model:\n      path: tfp:block/wood/wood/oak\n");
        assertThat(ModelRefGuard.unresolved(out)).containsOnlyKeys(
            "model tfc:block/a", "model tfp:block/wood/log/oak", "model tfp:block/wood/wood/oak");
        assertThatThrownBy(() -> ModelRefGuard.check(out)).isInstanceOf(DatagenException.class)
            .hasMessageContaining("3 model/texture references").hasMessageContaining("tfc:block/a in " + CONFIG);
    }

    @Test
    void packJsonParentsTexturesItemsAndFontsAreChecked() {
        OutputTree out = tree();
        out.put(ASSETS + "models/block/b.json", "{\"parent\": \"tfp:block/no_parent\", \"textures\": {\"all\": \"tfp:block/no_texture\"}}");
        out.put(ASSETS + "items/b.json", "{\"model\": {\"cases\": [{\"model\": {\"model\": \"tfp:item/no_item\"}}]}}");
        out.put(ASSETS + "font/b.json", "{\"providers\": [{\"file\": \"tfp:block/a.png\"}, {\"file\": \"tfp:gui/no_font.png\"}]}");
        out.put(CONFIG, "images:\n  tfp:x:\n    file: tfp:block/a.png\n  tfp:y:\n    file: tfp:gui/no_image.png\n");
        assertThat(ModelRefGuard.unresolved(out)).containsOnlyKeys("model tfp:block/no_parent", "texture tfp:block/no_texture",
            "model tfp:item/no_item", "texture tfp:gui/no_font", "texture tfp:gui/no_image");
    }
}
