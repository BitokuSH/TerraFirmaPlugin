/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.datagen.category;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.tfp.datagen.Datagen;
import dev.tfp.datagen.TfcCheckout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** PAR-DATA-15: TFC's creative tabs as CE item browser categories, on the real pinned checkout. */
class CreativeTabsTest {
    private static TfcCheckout tfc;
    private static Datagen.Result full;
    private static String source;
    private static Map<String, List<String>> members;
    private static Map<String, Map<String, Object>> categories;

    @BeforeAll
    static void generate() {
        Path path = Path.of(System.getProperty("tfc.checkout", "/opt/tfc"));
        Assumptions.assumeTrue(Files.isDirectory(path.resolve(".git")), "no TFC checkout at " + path);
        try {
            tfc = TfcCheckout.open(path, TfcCheckout.PINNED_COMMIT);
        } catch (RuntimeException e) {
            Assumptions.abort("TFC checkout is not at the pinned commit: " + e.getMessage());
        }
        source = tfc.readString("src/main/java/net/dries007/tfc/common/TFCCreativeTabs.java");
        members = new TabMembers(tfc).all();
        full = Datagen.generate(tfc.root(), TfcCheckout.PINNED_COMMIT);
        Map<String, Object> root = new Yaml().load(text(CreativeTabs.CONFIG));
        categories = cast(root.get("categories"));
    }

    @SuppressWarnings("unchecked")
    private static <T> T cast(Object o) {
        return (T) o;
    }

    private static String text(String path) {
        return new String(full.tree().get(path), StandardCharsets.UTF_8);
    }

    private static List<String> list(Map<String, Object> category) {
        return cast(((Map<String, Object>) category.get("source")).get("list"));
    }

    private static List<String> all(String regex, String in) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile(regex).matcher(in);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    @Test
    void tenCategoriesInTfcOrderWithTfcNamesAndIcons() {
        List<String> names = all("register\\(\"(0\\d_tfc_\\w+)\"", source);
        assertThat(names).hasSize(10);
        assertThat(members.keySet()).containsExactlyElementsOf(names);
        assertThat(categories.keySet()).containsExactlyElementsOf(names.stream().map(n -> "tfp:" + n).toList());
        JsonObject en = JsonParser.parseString(text(CreativeTabs.LANG_DIR + "en_us.json")).getAsJsonObject();
        int priority = 0;
        for (String name : names) {
            Map<String, Object> c = categories.get("tfp:" + name);
            assertThat(c.get("priority")).isEqualTo(priority++);
            assertThat(c.get("name")).isEqualTo("<!i><lang:tfc.creative_mode_tab." + name + ">");
            assertThat(en.has("tfc.creative_mode_tab." + name)).isTrue();
            assertThat(c.get("icon")).isEqualTo("tfp:" + CreativeTabs.ICONS.get(name));
            // the icon names the same enum constants as TFC's icon supplier
            String supplier = source.substring(source.indexOf("register(\"" + name + "\""),
                source.indexOf("TFCCreativeTabs::fill", source.indexOf("register(\"" + name + "\"")));
            for (String constant : all("\\b(?:Rock|Wood|Metal|Food|Plant|DyeColor|SoilBlockType|Variant|BlockType|ItemType|"
                + "TFCEntities)\\.([A-Z][A-Z_]+)", supplier)) {
                if (!constant.equals("VESSEL")) {
                    assertThat((String) c.get("icon")).as(name).containsAnyOf(constant.toLowerCase(java.util.Locale.ROOT)
                        .split("_and_"));
                }
            }
        }
    }

    /** The vanilla items each TFC fill method accepts, in order, equal our tab's vanilla entries. */
    @Test
    void vanillaMembersMatchTfcSourceOrder() {
        List<String> methods = List.of("fillBuildingBlocksTab", "fillColoredBlocksTab", "fillNaturalBlocks",
            "fillFloraCropsTab", "fillFunctionalBlocksTab", "fillToolsUtilitiesTab", "fillCombatTab", "fillFoodsDrinksTab",
            "fillMetalsIngredientsTab");
        List<List<String>> tabs = new ArrayList<>(members.values());
        for (int i = 0; i < methods.size(); i++) {
            int from = source.indexOf("private static void " + methods.get(i));
            String body = source.substring(from, source.indexOf("\n    }\n", from));
            Set<String> expected = new LinkedHashSet<>();
            for (String n : all("out\\.accept\\((?:Blocks|Items)\\.([A-Z_]+)\\)", body)) {
                expected.add("minecraft:" + n.toLowerCase(java.util.Locale.ROOT));
            }
            List<String> ours = new ArrayList<>(tabs.get(i).stream().filter(m -> m.startsWith("minecraft:")).toList());
            // vanilla items TFC reaches without a literal: dyes (DyeItem.byColor) and groundcover's vanilla items
            ours.removeIf(m -> !expected.contains(m) && (m.endsWith("_dye") || body.contains("getVanillaItem")));
            assertThat(ours).as(methods.get(i)).containsExactlyElementsOf(expected);
        }
    }

    @Test
    void everyMemberIsListedOrAccountedFor() {
        Set<String> ids = CreativeTabs.itemIds(full.tree());
        JsonObject report = JsonParser.parseString(text(CreativeTabs.REPORT)).getAsJsonObject();
        for (var tab : members.entrySet()) {
            List<String> listed = list(categories.get("tfp:" + tab.getKey()));
            assertThat(listed).doesNotHaveDuplicates().isNotEmpty();
            assertThat(listed).allMatch(id -> id.startsWith("minecraft:") || ids.contains(id));
            JsonObject unmapped = report.getAsJsonObject(tab.getKey()).getAsJsonObject("unmapped");
            List<String> expected = new ArrayList<>();
            for (String member : tab.getValue()) {
                String id = CreativeTabs.ceId(member, ids);
                if (id == null) {
                    assertThat(unmapped.has(member)).as(member).isTrue();
                } else {
                    expected.add(id);
                }
            }
            assertThat(listed).containsExactlyElementsOf(expected.stream().distinct().toList());
            for (var e : unmapped.entrySet()) {
                String owner = e.getValue().getAsString();
                assertThat(owner).as(e.getKey()).matches("(PAR-[A-Z]+-\\d+|np:.+)");
                if (owner.startsWith("PAR-")) {
                    assertThat(Path.of("../../plans/parity/items", owner.split("-")[1], owner + ".md")).exists();
                }
                // PAR-DATA-26: the only member left without an item is the thatch bed, owned by its follow-up
                assertThat(e.getKey() + " " + owner).isEqualTo("thatch_bed PAR-DECO-42");
            }
        }
    }

    /** An item from the browser is built by CraftEngine, so a food needs the stamp processor to get its creation date. */
    @Test
    void everyFoodInTheFoodTabIsStampedOnBuild() {
        Map<String, Object> items = new LinkedHashMap<>();
        for (var f : full.tree().files().entrySet()) {
            if (f.getKey().startsWith("craftengine/tfp/configuration/") && f.getKey().endsWith(".yml")) {
                Object root = new Yaml().load(new String(f.getValue(), StandardCharsets.UTF_8));
                if (root instanceof Map<?, ?> m && m.get("items") instanceof Map<?, ?> section) {
                    section.forEach((k, v) -> items.put((String) k, v));
                }
            }
        }
        List<String> foods = list(categories.get("tfp:07_tfc_foods_drinks")).stream()
            .filter(id -> id.startsWith("tfp:food/") || id.startsWith("tfp:jar/") || id.endsWith("_jam")).toList();
        assertThat(foods.size()).isGreaterThan(100);
        for (String id : foods) {
            if (id.startsWith("tfp:food/") || id.endsWith("_jam")) {
                assertThat(String.valueOf(items.get(id))).as(id).contains("tfp:food_stamp");
            }
        }
    }
}
