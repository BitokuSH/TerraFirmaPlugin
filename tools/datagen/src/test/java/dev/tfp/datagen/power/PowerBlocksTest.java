/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.power;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.rendered.RenderedTemplates;
import dev.tfp.datagen.rotation.RotationBlocks;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-MECH-18: the water wheel and windmill block families, the blade items and the baked TFC models on the real checkout. */
class PowerBlocksTest {
    private static final String RP = "craftengine/tfp/resourcepack/assets/tfp/";
    private static OutputTree out;
    private static long states;

    @BeforeAll
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        TfcCheckout tfc;
        try {
            tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        } catch (RuntimeException e) {
            Assumptions.abort("TFC checkout is not at the pinned commit: " + e.getMessage());
            return;
        }
        assertThat(PowerBlocks.available(tfc)).isTrue();
        out = new OutputTree();
        states = PowerBlocks.run(tfc, out);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> yaml(String file) {
        return new Yaml().load(new String(out.get(file), StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> block(String file, String id) {
        return (Map<String, Object>) ((Map<String, Object>) yaml(file).get("blocks")).get(id);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> states(Map<String, Object> block) {
        return (Map<String, Object>) block.get("states");
    }

    private static JsonObject model(String path) {
        return Json.parse(new String(out.get(RP + "models/" + path + ".json"), StandardCharsets.UTF_8), path).getAsJsonObject();
    }

    @Test
    void stateCountsAreTfcsOnCraftEnginesAxis() {
        // 20 woods x (wheel: axis x|y|z; windmill: axis x|y|z x count 1..5); y is CraftEngine's axis type, never used
        assertThat(states).isEqualTo(20L * (3 + 3 * 5));
        assertThat((Map<?, ?>) yaml(PowerBlocks.WHEEL_FILE).get("blocks")).hasSize(20);
        assertThat((Map<?, ?>) yaml(PowerBlocks.WINDMILL_FILE).get("blocks")).hasSize(20);
    }

    /** Wood.BlockType.WATER_WHEEL: strength 9, wood sounds, the axe, the wheel drops itself; a barrier drawn by the model. */
    @Test
    @SuppressWarnings("unchecked")
    void theWheelIsABarrierCubeDrawnByTfcsModel() {
        Map<String, Object> wheel = block(PowerBlocks.WHEEL_FILE, "tfp:wood/water_wheel/oak");
        Map<String, Object> s = (Map<String, Object>) wheel.get("settings");
        assertThat(s.get("hardness")).isEqualTo(9.0);
        assertThat(s.get("tags")).isEqualTo(List.of("minecraft:mineable/axe"));
        assertThat(wheel.get("behavior")).isEqualTo(Map.of("type", "tfp:device"));
        assertThat(wheel.get("loot").toString()).contains("tfp:loot_table/self");
        Map<String, Object> props = (Map<String, Object>) states(wheel).get("properties");
        assertThat(props.get("axis")).isEqualTo(Map.of("type", "axis", "default", "x"));
        Map<String, Object> x = (Map<String, Object>) ((Map<String, Object>) states(wheel).get("appearances")).get("x");
        assertThat(x.get("state")).isEqualTo(RenderedTemplates.CARRIER);
        assertThat(x).as("PAR-MECH-29: drawn by the spinning display").doesNotContainKey("entity_renderer");
        Map<String, Object> variants = (Map<String, Object>) states(wheel).get("variants");
        assertThat(variants.get("axis=y")).isEqualTo(Map.of("appearance", "x"));
        assertThat(variants.get("axis=z")).isEqualTo(Map.of("appearance", "z"));
        Map<String, Object> items = (Map<String, Object>) yaml(PowerBlocks.WHEEL_FILE).get("items");
        assertThat(items).containsKeys("tfp:wood/water_wheel/oak", "tfp:render/power/water_wheel/oak");
        assertThat(model("item/wood/water_wheel/oak").getAsJsonObject("textures").get("layer0").getAsString())
            .isEqualTo("tfp:item/wood/water_wheel_oak");
        assertThat(out.contains(RP + "textures/item/wood/water_wheel_oak.png")).isTrue();
        assertThat(out.contains(RP + "textures/block/power/water_wheel/oak.png")).isTrue();
    }

    /** WindmillBlock: the axle's outline and loot, count 1..5; PAR-MECH-29: only the carrier, the shaft and blades spin. */
    @Test
    @SuppressWarnings("unchecked")
    void theWindmillIsACarrierWithItsRenderItems() {
        Map<String, Object> mill = block(PowerBlocks.WINDMILL_FILE, "tfp:wood/windmill/oak");
        assertThat(mill.get("loot").toString()).contains("tfp:wood/axle/oak").doesNotContain("windmill_blade");
        Map<String, Object> props = (Map<String, Object>) states(mill).get("properties");
        assertThat(props.get("count")).isEqualTo(Map.of("type", "int", "range", "1~5", "default", 1));
        Map<String, Object> appearances = (Map<String, Object>) states(mill).get("appearances");
        assertThat(appearances).containsOnlyKeys("x", "z");
        Map<String, Object> z = (Map<String, Object>) appearances.get("z");
        assertThat(z.get("state")).isEqualTo(RotationBlocks.axleCarrier("z").state());
        assertThat(z.get("transparent")).isEqualTo(true);
        assertThat(z).doesNotContainKey("entity_renderer");
        Map<String, Object> variants = (Map<String, Object>) states(mill).get("variants");
        assertThat(variants.get("axis=y,count=5")).isEqualTo(Map.of("appearance", "x"));
        Map<String, Object> items = (Map<String, Object>) yaml(PowerBlocks.WINDMILL_FILE).get("items");
        assertThat(items).doesNotContainKey("tfp:wood/windmill/oak"); // TFC registers no windmill item
        assertThat(items).containsKeys("tfp:render/power/windmill_axle/oak", PowerBlocks.BLADE_RENDER,
            PowerBlocks.LATTICE_RENDER, PowerBlocks.RUSTIC_RENDER, PowerBlocks.RUSTIC_FULL_RENDER);
    }

    /** PAR-MECH-29: the 15 dyed blades tint the default model's sail, white is untinted (TFC {@code -1}). */
    @Test
    @SuppressWarnings("unchecked")
    void theDyedBladesTintTheSail() {
        Map<String, Object> items = (Map<String, Object>) yaml(PowerBlocks.WINDMILL_FILE).get("items");
        assertThat(items.keySet().stream().filter(k -> k.startsWith(PowerBlocks.BLADE_RENDER + "/"))).hasSize(15);
        Map<String, Object> white = (Map<String, Object>) ((Map<String, Object>) items.get(PowerBlocks.BLADE_RENDER)).get("model");
        assertThat(white).isEqualTo(Map.of("type", "minecraft:model", "path", "tfp:block/power/windmill_blade"));
        // vanilla DyeColor.getTextureDiffuseColor
        Map.of("red", 0xB02E26, "blue", 0x3C44AA, "black", 0x1D1D21, "light_gray", 0x9D9D97).forEach((colour, rgb) -> {
            Map<String, Object> model = (Map<String, Object>) ((Map<String, Object>) items.get(PowerBlocks.BLADE_RENDER + "/" + colour))
                .get("model");
            assertThat(model.get("path")).isEqualTo("tfp:block/power/windmill_blade");
            assertThat(model.get("tints")).isEqualTo(List.of(Map.of("type", "minecraft:constant", "value", rgb)));
        });
        JsonArray elements = model("block/power/windmill_blade").getAsJsonArray("elements");
        for (JsonElement f : elements.get(0).getAsJsonObject().getAsJsonObject("faces").asMap().values()) { // blade: the sail
            assertThat(f.getAsJsonObject().get("tintindex").getAsInt()).isZero();
        }
        for (JsonElement f : elements.get(1).getAsJsonObject().getAsJsonObject("faces").asMap().values()) { // main: the spar
            assertThat(f.getAsJsonObject().has("tintindex")).isFalse();
        }
        assertThat(new String(out.get(RP + "models/block/power/windmill_blade_lattice.json"), StandardCharsets.UTF_8))
            .doesNotContain("tintindex");
    }

    /** PAR-MECH-29: the rustic blade is a composite of one model per cube part; a full set adds TFC's two extras. */
    @Test
    @SuppressWarnings("unchecked")
    void theRusticBladeIsAComposite() {
        Map<String, Object> items = (Map<String, Object>) yaml(PowerBlocks.WINDMILL_FILE).get("items");
        List<String> plain = paths(items, PowerBlocks.RUSTIC_RENDER);
        assertThat(plain).containsExactly("cube_r1", "cube_r2", "cube_r3", "cube_r4", "cube_r5", "cube_r6");
        assertThat(paths(items, PowerBlocks.RUSTIC_FULL_RENDER)).startsWith(plain.toArray(String[]::new)).hasSize(8)
            .endsWith("cube_r7", "cube_r8");
        assertThat(out.contains(RP + "textures/block/power/windmill_blade_rustic.png")).isTrue();
        assertThat(out.contains(RP + "textures/block/power/windmill_blade_rustic_spar.png")).isTrue();
        // the spar's texOffs(-2, -2) lands inside the rolled copy
        for (int r = 1; r <= 8; r++) {
            for (JsonElement e : model("block/power/windmill_blade_rustic/cube_r" + r).getAsJsonArray("elements")) {
                for (JsonElement f : e.getAsJsonObject().getAsJsonObject("faces").asMap().values()) {
                    f.getAsJsonObject().getAsJsonArray("uv").forEach(v -> assertThat(v.getAsDouble()).isBetween(0.0, 16.0));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> paths(Map<String, Object> items, String id) {
        Map<String, Object> model = (Map<String, Object>) ((Map<String, Object>) items.get(id)).get("model");
        assertThat(model.get("type")).isEqualTo("minecraft:composite");
        String dir = "tfp:block/power/windmill_blade_rustic/";
        return ((List<Map<String, Object>>) model.get("models")).stream().map(m -> (String) m.get("path"))
            .peek(p -> assertThat(p).startsWith(dir)).map(p -> p.substring(dir.length())).toList();
    }

    /**
     * WindmillBladeRusticModel: the corners of its cubes, turned part by part as ModelPart does and put in the blade frame
     * (XN 90, translate(0.5, -2, 0.5)), are where the baked model with its {@code fixed} transform and the display scale puts them.
     */
    @Test
    void theRusticCubesLandWhereTfcDrawsThem() {
        // cube_r1: main (0, 24, 0), x 0.3142; box (-0.5, -1, -97) + (1, 2, 98)
        assertCorners("cube_r1", 0, new double[] {-0.5, -1, -97}, new double[] {1, 2, 98}, p -> turnX(p, 0.3142));
        // cube_r3: blade1 (0, 0, 1) x -0.3142; x 0.096 then z 0.3491; box (-1, -9, -97) + (1, 15, 71)
        assertCorners("cube_r3", 0, new double[] {-1, -9, -97}, new double[] {1, 15, 71},
            p -> move(turnX(turnZ(turnX(p, 0.096), 0.3491), -0.3142), 0, 0, 1));
        // cube_r6: blade2 x 0.3142; (0, 0, 1) x -0.096 then z 0.3491; box (-1, -5, -97) + (1, 15, 71)
        assertCorners("cube_r6", 0, new double[] {-1, -5, -97}, new double[] {1, 15, 71},
            p -> turnX(move(turnZ(turnX(p, -0.096), 0.3491), 0, 0, 1), 0.3142));
        // cube_r7's second box: extras1 x -0.3142; (0.5, 21.5, -17) x -0.3142; box (-0.5, -49, -64) + (1, 47, 2)
        assertCorners("cube_r7", 1, new double[] {-0.5, -49, -64}, new double[] {1, 47, 2},
            p -> turnX(move(turnX(p, -0.3142), 0.5, 21.5, -17), -0.3142));
    }

    private static void assertCorners(String part, int element, double[] from, double[] size, UnaryOperator<double[]> pose) {
        JsonObject m = model("block/power/windmill_blade_rustic/" + part);
        JsonObject e = m.getAsJsonArray("elements").get(element).getAsJsonObject();
        JsonObject fixed = m.getAsJsonObject("display").getAsJsonObject("fixed");
        double[] rot = vec(fixed.getAsJsonArray("rotation"));
        double scale = vec(fixed.getAsJsonArray("scale"))[0] * PowerBlocks.SCALE;
        double[] lo = vec(e.getAsJsonArray("from"));
        double[] hi = vec(e.getAsJsonArray("to"));
        for (int i = 0; i < 8; i++) {
            double[] p = new double[3];
            double[] q = new double[3];
            for (int k = 0; k < 3; k++) {
                boolean far = (i >> k & 1) != 0;
                p[k] = from[k] + (far ? size[k] : 0);
                q[k] = ((far ? hi[k] : lo[k]) - 8) * scale;
            }
            // the top part 24 px up, translate(8, -32, 8), XN 90; relative to the block centre
            double[] tfc = move(turnX(move(pose.apply(p), 8, 24 - 32, 8), -Math.PI / 2), -8, -8, -8);
            // ItemTransform: rotationXYZ, z first
            double[] ours = turnX(turnY(turnZ(q, Math.toRadians(rot[2])), Math.toRadians(rot[1])), Math.toRadians(rot[0]));
            assertThat(ours).as(part + " corner " + i).containsExactly(tfc, within(0.01));
        }
    }

    private static double[] vec(JsonArray a) {
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    private static double[] move(double[] p, double x, double y, double z) {
        return new double[] {p[0] + x, p[1] + y, p[2] + z};
    }

    private static double[] turnX(double[] p, double r) {
        return new double[] {p[0], p[1] * Math.cos(r) - p[2] * Math.sin(r), p[1] * Math.sin(r) + p[2] * Math.cos(r)};
    }

    private static double[] turnY(double[] p, double r) {
        return new double[] {p[0] * Math.cos(r) + p[2] * Math.sin(r), p[1], -p[0] * Math.sin(r) + p[2] * Math.cos(r)};
    }

    private static double[] turnZ(double[] p, double r) {
        return new double[] {p[0] * Math.cos(r) - p[1] * Math.sin(r), p[0] * Math.sin(r) + p[1] * Math.cos(r), p[2]};
    }

    @Test
    @SuppressWarnings("unchecked")
    void bladeItemsAreTfcs() {
        Map<String, Object> items = (Map<String, Object>) yaml(PowerBlocks.BLADE_FILE).get("items");
        assertThat(items).hasSize(18).containsKeys("tfp:windmill_blade/white", "tfp:windmill_blade/black", PowerBlocks.LATTICE,
            PowerBlocks.RUSTIC);
        assertThat(items.get("tfp:windmill_blade/red").toString()).contains("tfp:item/simple", "item.tfp.windmill_blade.red");
        assertThat(model("item/windmill_blade/red").getAsJsonObject("textures").get("layer0").getAsString())
            .isEqualTo("tfp:item/windmill_blade/red");
        JsonObject en = Json.parse(new String(out.get("craftengine/tfp/resourcepack/assets/tfp_power/lang/en_us.json"),
            StandardCharsets.UTF_8), "en").getAsJsonObject();
        assertThat(en.get("item.tfp.windmill_blade.light_blue").getAsString()).isEqualTo("Light Blue Windmill Blade");
        assertThat(en.get("item.tfp.lattice_windmill_blade").getAsString()).isNotBlank();
        assertThat(en.get("block.tfp.wood.water_wheel.oak").getAsString()).isEqualTo("Oak Water Wheel");
        assertThat(en.get("block.tfp.wood.windmill.oak").getAsString()).isEqualTo("Oak Windmill");
    }

    /** WaterWheelModel: the hub's 7 cubes and 8 arms of 10, every cube in the element range, turns of 22.5 degree steps. */
    @Test
    void theWheelModelIsTfcsCubes() {
        JsonArray elements = model("block/power/water_wheel").getAsJsonArray("elements");
        assertThat(elements).hasSize(7 + 8 * 10);
        Set<Double> angles = Set.of(-45.0, -22.5, 22.5, 45.0);
        for (JsonElement e : elements) {
            JsonObject o = e.getAsJsonObject();
            for (String k : List.of("from", "to")) {
                for (JsonElement c : o.getAsJsonArray(k)) {
                    assertThat(c.getAsDouble()).isBetween(-16.0, 32.0);
                }
            }
            if (o.has("rotation")) {
                assertThat(angles).contains(o.getAsJsonObject("rotation").get("angle").getAsDouble());
                assertThat(o.getAsJsonObject("rotation").get("axis").getAsString()).isEqualTo("x");
            }
            assertThat(o.getAsJsonObject("faces").keySet()).hasSize(6);
        }
        assertThat(model("block/power/water_wheel/oak").get("parent").getAsString()).isEqualTo("tfp:block/power/water_wheel");
    }

    /** WindmillBladeModel at rest: the spar and the sail hang down from the centre along the frame's y. */
    @Test
    void theBladeModelHangsFromTheCentre() {
        JsonArray elements = model("block/power/windmill_blade").getAsJsonArray("elements");
        assertThat(elements).hasSize(2);
        JsonObject main = elements.get(1).getAsJsonObject(); // main: box(-2, -1.5, -94.5, 4, 3, 96) 24 px up
        // XN 90 turns -z to -y: y from 8 - 94.5 / 4 to 8 + 1.5 / 4; x 8 -+ 2 / 4; z 8 -+ 1.5 / 4
        assertThat(main.getAsJsonArray("from").toString()).isEqualTo("[7.5,-15.625,7.625]");
        assertThat(main.getAsJsonArray("to").toString()).isEqualTo("[8.5,8.375,8.375]");
        assertThat(model("block/power/windmill_blade_lattice").getAsJsonArray("elements")).hasSize(5);
    }

    /** ModelPart.Cube's box layout on a vanilla element: a plain 2x2x2 cube at texOffs(0, 0) on a 16 px texture. */
    @Test
    void boxUvsLandOnTheirCorners() {
        String src = "PartDefinition a = partdefinition.addOrReplaceChild(\"a\", CubeListBuilder.create().texOffs(0, 0)"
            + ".addBox(0.0F, 0.0F, 0.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));"
            + " LayerDefinition.create(meshdefinition, 16, 16)";
        JsonObject faces = EntityModelBaker.read("test", src).bake(List.of("a"), EntityModelBaker.Affine.IDENTITY, 1, "#t")
            .getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
        // f4..f9 = 0, 2, 4, 6, 6, 8; f10..f12 = 0, 2, 4. North (u f5..f6, v f11..f12): u runs -x, v runs +y, as vanilla's
        // north (u = 16 - x) with v flipped (vanilla v = 16 - y)
        assertThat(faces.getAsJsonObject("north").getAsJsonArray("uv").toString()).isEqualTo("[4.0,4.0,2.0,2.0]");
        assertThat(faces.getAsJsonObject("south").getAsJsonArray("uv").toString()).isEqualTo("[8.0,4.0,6.0,2.0]");
        assertThat(faces.getAsJsonObject("down").getAsJsonArray("uv").toString()).isEqualTo("[2.0,0.0,4.0,2.0]");
        assertThat(faces.getAsJsonObject("up").getAsJsonArray("uv").toString()).isEqualTo("[4.0,2.0,6.0,0.0]");
        assertThat(faces.getAsJsonObject("west").getAsJsonArray("uv").toString()).isEqualTo("[2.0,4.0,0.0,2.0]");
        assertThat(faces.getAsJsonObject("east").getAsJsonArray("uv").toString()).isEqualTo("[6.0,4.0,4.0,2.0]");
    }
}
