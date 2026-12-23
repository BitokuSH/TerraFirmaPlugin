/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/client/render/blockentity/WindmillBlockEntityRenderer.java @ c3b4d9536 (BLADE_MODELS,
 *       hasFullIdenticalSet and renderWindmillExtras, a blade without a model is skipped but keeps its place)
 */
package dev.tfp.paper.rotation.spin;

import dev.tfp.core.power.Windmill;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a spinning block draws (PAR-MECH-29): one display per part, all turning together. The first part of an axle or a windmill
 * is its shaft. Pure.
 */
public record SpinLook(List<SpinPart> parts) {
    static final String WHEEL_PREFIX = "tfp:wood/water_wheel/";
    static final String WHEEL_RENDER_PREFIX = "tfp:render/power/water_wheel/";
    static final String WINDMILL_PREFIX = "tfp:wood/windmill/";
    static final String WINDMILL_AXLE_RENDER_PREFIX = "tfp:render/power/windmill_axle/";
    static final String BLADE_PREFIX = "tfp:windmill_blade/";
    static final String WHITE_BLADE = "tfp:windmill_blade/white";
    static final String LATTICE_BLADE = "tfp:lattice_windmill_blade";
    static final String RUSTIC_BLADE = "tfp:rustic_windmill_blade";
    static final String BLADE_RENDER = "tfp:render/power/windmill_blade";
    static final String LATTICE_RENDER = "tfp:render/power/windmill_blade_lattice";
    static final String RUSTIC_RENDER = "tfp:render/power/windmill_blade_rustic";
    /** The rustic blade with TFC's {@code renderWindmillExtras}. */
    static final String RUSTIC_FULL_RENDER = "tfp:render/power/windmill_blade_rustic_full";

    public SpinLook {
        parts = List.copyOf(parts);
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("a look without parts");
        }
    }

    public static SpinLook shaft(String item) {
        return new SpinLook(List.of(SpinPart.shaft(item)));
    }

    /** Whether the look of {@code blockId} depends on its blades. */
    public static boolean isWindmill(String blockId) {
        return suffix(blockId, WINDMILL_PREFIX).isPresent();
    }

    /**
     * The look of a block; empty when it does not spin.
     *
     * @param blades a windmill's filled slots in slot order, each the blade's item id (empty when unknown); ignored otherwise
     */
    public static Optional<SpinLook> of(String blockId, List<Optional<String>> blades) {
        Optional<String> wheel = suffix(blockId, WHEEL_PREFIX);
        if (wheel.isPresent()) {
            return Optional.of(new SpinLook(List.of(SpinPart.wheel(WHEEL_RENDER_PREFIX + wheel.get()))));
        }
        Optional<String> mill = suffix(blockId, WINDMILL_PREFIX);
        if (mill.isEmpty()) {
            return SpinVisuals.renderItem(blockId).map(SpinLook::shaft);
        }
        List<SpinPart> parts = new ArrayList<>();
        parts.add(SpinPart.shaft(WINDMILL_AXLE_RENDER_PREFIX + mill.get()));
        // TFC: extras for five blades of one model; only the rustic model has any
        boolean extras = blades.size() == Windmill.SLOTS && blades.stream().allMatch(b -> b.filter(RUSTIC_BLADE::equals).isPresent());
        for (int i = 0; i < blades.size(); i++) {
            Optional<String> item = blades.get(i).flatMap(SpinLook::bladeItem);
            if (item.isPresent()) {
                parts.add(SpinPart.blade(extras ? RUSTIC_FULL_RENDER : item.get(), i, blades.size()));
            }
        }
        return Optional.of(new SpinLook(parts));
    }

    /** TFC {@code BLADE_MODELS}: the render item of a blade item, empty when it is no windmill blade. */
    public static Optional<String> bladeItem(String itemId) {
        return switch (itemId) {
            case WHITE_BLADE -> Optional.of(BLADE_RENDER);
            case LATTICE_BLADE -> Optional.of(LATTICE_RENDER);
            case RUSTIC_BLADE -> Optional.of(RUSTIC_RENDER);
            default -> suffix(itemId, BLADE_PREFIX).map(colour -> BLADE_RENDER + "/" + colour);
        };
    }

    /**
     * The plain axle's render item of the wood of a look's first item (TFC draws a connected block's extension with its axle's
     * texture); empty for anything else.
     */
    static Optional<String> plainAxle(String firstItem) {
        for (String prefix : List.of(SpinVisuals.RENDER_PREFIX, SpinVisuals.BLADED_RENDER_PREFIX, WINDMILL_AXLE_RENDER_PREFIX,
            WHEEL_RENDER_PREFIX)) {
            Optional<String> wood = suffix(firstItem, prefix);
            if (wood.isPresent()) {
                return Optional.of(SpinVisuals.RENDER_PREFIX + wood.get());
            }
        }
        return Optional.empty();
    }

    private static Optional<String> suffix(String id, String prefix) {
        return id != null && id.startsWith(prefix) && id.length() > prefix.length() ? Optional.of(id.substring(prefix.length()))
            : Optional.empty();
    }
}
