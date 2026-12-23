/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.visuals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.tfp.datagen.CeBlockStates.ModelRef;
import dev.tfp.datagen.Datagen;
import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.visuals.VisualAllocator.Allocation;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-WORLD-71: tree leaves take see-through, biome-tinted leaves states, and the dry leaves pool holds everything. */
class LeavesPoolTest {
    private static final String CONFIG = "craftengine/tfp/configuration/";

    private static VisualDemand cube(String id, String model) {
        return new VisualDemand(id, "", List.of(new ModelRef(model, 0, 0, false, 1)));
    }

    private static List<VisualDemand> leaves(int n) {
        List<VisualDemand> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(cube("wood/leaves/w" + i, "tfp:block/wood/leaves/dense_leaves/w" + i));
        }
        return out;
    }

    private static Allocation allocate(List<VisualDemand> demand) {
        return VisualAllocator.allocate(demand, Function.identity(), Profile.LEVEL_2, VersionFamily.V1_21, false,
            VanillaSupply.load());
    }

    private static OutputTree config(String yml) {
        OutputTree out = new OutputTree();
        out.put(CONFIG + "x.yml", yml);
        return out;
    }

    @Test
    void theTintedStatesAreTheOnesCraftEngineFrees() {
        assertThat(LeavesPool.TINTABLE).hasSize(65).doesNotHaveDuplicates()
            .allMatch(s -> s.state().endsWith(",waterlogged=false]"))
            .noneMatch(s -> s.state().contains("distance=7,persistent=true")); // the look CE maps the real leaves to
        for (VersionFamily f : VersionFamily.values()) {
            assertThat(LeavesPool.TINTABLE).noneMatch(s -> VanillaSupply.load().all(f).containsKey(s.state()));
        }
    }

    @Test
    void leavesNeverTakeAFullCubeNorAMappingAndLeaveTheCubesAlone() {
        List<VisualDemand> cubes = List.of(cube("a", "tfp:a"), cube("same_model_as_leaves", "tfp:block/wood/leaves/dense_leaves/w0"));
        List<VisualDemand> demand = new ArrayList<>(leaves(2));
        demand.addAll(cubes);
        Allocation with = allocate(demand);
        Allocation without = allocate(cubes);
        assertThat(with.leavesUsed()).isEqualTo(2);
        assertThat(with.explicitUsed()).isEqualTo(2);
        assertThat(with.mappings()).isEqualTo(without.mappings());
        assertThat(with.unitByDemand().get("wood/leaves/w0").visual())
            .containsExactly(Map.entry("state", LeavesPool.TINTABLE.getFirst().state()));
        for (VisualDemand c : cubes) {
            assertThat(with.unitByDemand().get(c.key()).state()).isEqualTo(without.unitByDemand().get(c.key()).state());
        }
        assertThat(VisualOutputs.suppression(with)).isEqualTo(VisualOutputs.suppression(without));
    }

    @Test
    void moreTreeLeavesThanTintedStatesFailTheBuild() {
        assertThat(allocate(leaves(65)).leavesUsed()).isEqualTo(65);
        assertThatThrownBy(() -> allocate(leaves(66))).isInstanceOf(DatagenException.class).hasMessageContaining("overflow");
    }

    @Test
    void autoStatesCountEveryDryRequestAndASharedIdOnce() {
        String shared = "    auto_state:\n      type: tintable_leaves\n      id: one\n    model: tfp:x\n";
        OutputTree out = config("a:\n    auto_state: leaves\n    auto_state: solid\n    auto_state: waterlogged_leaves\n" + shared
            + shared + "    auto_state:\n      type: waterlogged_tintable_leaves\n      id: two\n    auto_state: leaves\n");
        assertThat(LeavesPool.autoStates(out.files())).isEqualTo(3);
    }

    @Test
    void anOverfullDryPoolFailsTheBuild() {
        List<Allocation> trees = List.of(allocate(leaves(20)));
        LeavesPool.check(config("    auto_state: leaves\n".repeat(97)), trees);
        assertThatThrownBy(() -> LeavesPool.check(config("    auto_state: leaves\n".repeat(98)), trees))
            .isInstanceOf(DatagenException.class).hasMessageContaining("dry leaves pool overflows");
    }

    /** The real content: all 20 woods, every shipped allocation, plus the pool total over every family. */
    @Test
    @SuppressWarnings("unchecked")
    void everyTreeLeavesBlockIsOnATintedLeavesStateOnTheRealCheckout() {
        Path checkout = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(checkout.resolve(".git")), "no TFC checkout at " + checkout);
        Map<String, byte[]> files = Datagen.generate(checkout, TfcCheckout.PINNED_COMMIT).tree().files();
        Set<String> tinted = new HashSet<>();
        LeavesPool.TINTABLE.forEach(s -> tinted.add(s.state()));
        int allocations = 0;
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            if (!e.getKey().startsWith("visuals/") || !e.getKey().endsWith("/visual_templates.yml")) {
                continue;
            }
            Map<String, Object> root = new Yaml().load(new String(e.getValue(), StandardCharsets.UTF_8));
            Set<Object> states = new HashSet<>();
            ((Map<String, Object>) root.get("templates#visuals")).forEach((id, v) -> {
                if (id.startsWith("tfp:visual/wood/leaves/")) {
                    Map<String, Object> look = (Map<String, Object>) v;
                    String wood = id.substring(id.lastIndexOf('/') + 1);
                    assertThat(tinted).as(e.getKey() + " " + id).contains((String) look.get("state"));
                    assertThat(look.get("model")).isEqualTo("tfp:block/wood/leaves/dense_leaves/" + wood);
                    states.add(look.get("state"));
                    assertThat(tinted(files, "block/wood/leaves/dense_leaves/" + wood)).as(wood + " takes the foliage tint").isTrue();
                }
            });
            assertThat(states).as(e.getKey() + ": one state per wood").hasSize(20);
            allocations++;
        }
        assertThat(allocations).isEqualTo(12);
        int auto = LeavesPool.autoStates(files);
        System.out.println("dry leaves pool: 20 tree leaves + " + auto + " auto_state appearances of " + LeavesPool.DRY_POOL);
        assertThat(auto + 20).isLessThanOrEqualTo(LeavesPool.DRY_POOL);
    }

    /** True when every face of our block model carries tint index 0: vanilla's {@code block/leaves}, or its own elements. */
    private static boolean tinted(Map<String, byte[]> files, String model) {
        JsonObject o = JsonParser.parseString(new String(files.get("craftengine/tfp/resourcepack/assets/tfp/models/" + model
            + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
        if (o.has("elements")) {
            return o.getAsJsonArray("elements").asList().stream()
                .flatMap(e -> e.getAsJsonObject().getAsJsonObject("faces").entrySet().stream())
                .allMatch(f -> f.getValue().getAsJsonObject().has("tintindex")
                    && f.getValue().getAsJsonObject().get("tintindex").getAsInt() == 0);
        }
        String parent = o.get("parent").getAsString();
        return parent.equals("block/leaves") || parent.startsWith("tfp:") && tinted(files, parent.substring(4));
    }
}
