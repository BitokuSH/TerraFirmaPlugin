/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.light;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.light.TorchRules;
import dev.tfp.core.light.TorchRules.Kind;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** PAR-HEAT-22: torch.torch-ticks is TFC's torchTicks (default 86,400, -1 never burns out, bad values fall back). */
class TorchConfigTest {
    private static final Logger LOG = Logger.getLogger("torch-config-test");

    private static YamlConfiguration yaml(String text) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(text);
        return y;
    }

    @Test
    void absentKeyIsTfcDefault() throws Exception {
        assertThat(TorchModule.torchTicks(yaml(""), LOG)).isEqualTo(86_400);
    }

    @Test
    void valueIsReadFromConfig() throws Exception {
        assertThat(TorchModule.torchTicks(yaml("torch:\n  torch-ticks: 1200\n"), LOG)).isEqualTo(1200);
    }

    @Test
    void minusOneNeverBurnsOut() throws Exception {
        int ticks = TorchModule.torchTicks(yaml("torch:\n  torch-ticks: -1\n"), LOG);
        assertThat(ticks).isEqualTo(-1);
        assertThat(TorchRules.afterCatchUp(Kind.TORCH, 0, Long.MAX_VALUE / 2, ticks)).isEqualTo(Kind.TORCH);
    }

    @Test
    void outOfRangeFallsBackToDefault() throws Exception {
        assertThat(TorchModule.torchTicks(yaml("torch:\n  torch-ticks: -5\n"), LOG)).isEqualTo(86_400);
        assertThat(TorchModule.torchTicks(yaml("torch:\n  torch-ticks: 9999999999\n"), LOG)).isEqualTo(86_400);
    }
}
