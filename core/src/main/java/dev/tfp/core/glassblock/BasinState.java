/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blockentities/GlassBasinBlockEntity.java @ c3b4d9536 (ticks, setGlassItem),
 * file: src/main/java/net/dries007/tfc/client/render/blockentity/GlassBasinBlockEntityRenderer.java @ c3b4d9536 (the rise)
 */
package dev.tfp.core.glassblock;

import dev.tfp.core.persist.VersionedCodec;
import java.util.Objects;

/**
 * The glass poured into a basin, as the tick it was poured. TFC counts up in the block entity's tick and sets the block on the
 * tick that finds the counter above 100, which is the {@value #SETTLE_TICKS}nd.
 *
 * <p>TFC does not save its counter, so a basin that is unloaded while it cools stays hot for ever; here it settles (ledger).
 *
 * @param result the block it becomes ({@code minecraft:glass}), {@code ""} for none (TFC: air)
 * @param since  the tick of the pour, {@code -1} for a block nobody poured (TFC {@code animationTicks = -1}: it stays)
 */
public record BasinState(String result, long since) {
    public static final int SETTLE_TICKS = 102;
    /** The glass rises to the full block in this many ticks. */
    public static final int RISE_TICKS = 60;
    public static final BasinState FRESH = new BasinState("", -1);

    public static final VersionedCodec<BasinState> CODEC = VersionedCodec.<BasinState>builder("glass_basin", 1)
        .build((s, out) -> out.putString("result", s.result()).putLong("since", s.since()),
            in -> new BasinState(in.getString("result", ""), in.getLong("since", -1)));

    public BasinState {
        Objects.requireNonNull(result, "result");
    }

    public static BasinState poured(String result, long now) {
        return new BasinState(result, now);
    }

    public boolean poured() {
        return since >= 0;
    }

    /** A calendar set back starts the cooling again at {@code now}. */
    public BasinState stamped(long now) {
        return since > now ? new BasinState(result, now) : this;
    }

    public long dueTick() {
        return since + SETTLE_TICKS;
    }

    public boolean settled(long now) {
        return poured() && now >= dueTick();
    }
}
