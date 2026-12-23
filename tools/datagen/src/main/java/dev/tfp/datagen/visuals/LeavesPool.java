/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.visuals;

import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.visuals.VanillaSupply.Behaviour;
import dev.tfp.datagen.visuals.VanillaSupply.Source;
import dev.tfp.datagen.visuals.VanillaSupply.State;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PAR-WORLD-71: the carriers of TFC's tree leaves, and the budget of CraftEngine's dry {@code leaves} pool.
 *
 * <p>The leaves are written as explicit states, not as {@code auto_state: tintable_leaves}: the appearances of other
 * blocks on the general {@code leaves} pool share these states, and on a server with an older
 * {@code cache/visual_block_states.json} they already hold all of them. CE gives an explicit state priority over cached
 * and new {@code auto_state} requests, which then move to the other leaves.
 */
public final class LeavesPool {
    /** Pool label in {@link VisualAllocator#POOLS}. */
    public static final String POOL = "leaves";
    /** Dry leaves states CE frees on every supported version: 9 blocks x 13 (research report §2.1). */
    public static final int DRY_POOL = 117;
    /** Leaves blocks the vanilla client tints with the biome's foliage colour. */
    static final List<String> TINTED_BLOCKS = List.of("oak", "jungle", "acacia", "dark_oak", "mangrove");
    /** The 65 dry states of CE's {@code tintable_leaves} group: CE keeps {@code distance=7,persistent=true} vanilla. */
    public static final List<State> TINTABLE = tintable();
    private static final Map<String, State> BY_STATE = new HashMap<>();

    static {
        TINTABLE.forEach(s -> BY_STATE.put(s.state(), s));
    }

    /** {@code auto_state: <pool>}, or the map form with {@code type} and a shared {@code id}. */
    private static final Pattern AUTO_STATE = Pattern.compile(
        "auto_state:(?: +(\\S+)| *\\n +type: (\\S+)(?:\\n +id: (\\S+))?)");
    private static final Pattern DRY_LEAVES = Pattern.compile("(non_tintable_|no_tint_|tintable_)?leaves|leaves_no_tint");

    private static final String CONFIG = "craftengine/tfp/configuration/";

    private LeavesPool() {
    }

    private static List<State> tintable() {
        List<State> out = new ArrayList<>();
        for (String block : TINTED_BLOCKS) {
            for (int distance = 1; distance <= 7; distance++) {
                for (boolean persistent : new boolean[] {false, true}) {
                    if (distance < 7 || !persistent) {
                        out.add(new State("minecraft:" + block + "_leaves[distance=" + distance + ",persistent=" + persistent
                            + ",waterlogged=false]", Source.LEAVES, Behaviour.CLEAN, ""));
                    }
                }
            }
        }
        return List.copyOf(out);
    }

    static State byState(String state) {
        return BY_STATE.get(state);
    }

    /** Dry leaves pool states the CraftEngine configuration requests with {@code auto_state} (a shared id counts once). */
    public static int autoStates(Map<String, byte[]> files) {
        int own = 0;
        TreeSet<String> shared = new TreeSet<>();
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            if (!e.getKey().startsWith(CONFIG) || !e.getKey().endsWith(".yml")) {
                continue;
            }
            Matcher m = AUTO_STATE.matcher(new String(e.getValue(), StandardCharsets.UTF_8));
            while (m.find()) {
                String pool = m.group(1) != null ? m.group(1) : m.group(2);
                if (!DRY_LEAVES.matcher(pool).matches()) {
                    continue;
                }
                if (m.group(3) == null) {
                    own++;
                } else {
                    shared.add(pool + "/" + m.group(3));
                }
            }
        }
        return own + shared.size();
    }

    /** Fails the build when the tree leaves and every other family together need more than {@link #DRY_POOL} states. */
    static void check(OutputTree out, List<VisualAllocator.Allocation> all) {
        int auto = autoStates(out.files());
        int trees = all.stream().mapToInt(VisualAllocator.Allocation::leavesUsed).max().orElse(0);
        if (auto + trees > DRY_POOL) {
            throw new DatagenException("CE's dry leaves pool overflows: " + trees + " tree leaves + " + auto
                + " auto_state appearances > " + DRY_POOL);
        }
    }
}
