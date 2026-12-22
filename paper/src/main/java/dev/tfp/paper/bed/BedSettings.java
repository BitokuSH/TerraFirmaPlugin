/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ThatchBedBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blockentities/ThatchBedBlockEntity.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/util/InteractionManager.java @ c3b4d9536 (THATCH_BED_HIDES)
 */
package dev.tfp.paper.bed;

import dev.tfp.core.bed.ThatchBedRules;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;

/** TFC's {@code thatchBed} server config section, kept in this module's own {@code thatch_bed.yml}. */
final class BedSettings {
    static final String DEFAULT_TEXT = """
        # TerraFirmaCraft's thatch bed settings. Changes need a restart.
        # Right click sets your spawn point.
        enable-spawn-setting: true
        # The bed can be slept in (skips the night).
        enable-sleeping: false
        # No sleeping while it thunders.
        no-sleep-in-thunderstorms: true
        """;

    private BedSettings() {
    }

    /** Reads {@code file}, writing the defaults first when it is missing. */
    static ThatchBedRules.Config load(Path file) throws IOException {
        if (!Files.exists(file)) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, DEFAULT_TEXT);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        ThatchBedRules.Config d = ThatchBedRules.Config.DEFAULTS;
        return new ThatchBedRules.Config(yaml.getBoolean("enable-spawn-setting", d.enableSpawnSetting()),
            yaml.getBoolean("enable-sleeping", d.enableSleeping()),
            yaml.getBoolean("no-sleep-in-thunderstorms", d.noSleepInThunderstorms()));
    }
}
