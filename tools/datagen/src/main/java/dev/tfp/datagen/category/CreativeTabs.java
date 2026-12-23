/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/TFCCreativeTabs.java @ c3b4d9536 (tab names, icons, order)
 */
package dev.tfp.datagen.category;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.Json;
import dev.tfp.datagen.OutputTree;
import dev.tfp.datagen.TfcCheckout;
import dev.tfp.datagen.Yaml;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PAR-DATA-15: TFC's ten creative tabs as CraftEngine item browser categories ({@code /ce item browser}). A vanilla
 * client cannot show custom creative tabs, so each tab is a category with TFC's translated title, icon and member order.
 * Items the browser hands out are built by CraftEngine, so their item processors apply (a food gets its creation date).
 *
 * <p>Runs after every generator that defines items. A TFC member we ship no item for is left out and written to
 * {@code reports/creative-tabs.json} with the parity item or NOT-PARITY entry that owns it; a member with no owner fails
 * the run.
 */
public final class CreativeTabs {
    static final String CONFIG = "craftengine/tfp/configuration/category/creative_tabs.yml";
    static final String REPORT = "reports/creative-tabs.json";
    static final String LANG_DIR = "craftengine/tfp/resourcepack/assets/tfp_category/lang/";
    static final String LANG_KEY = "tfc.creative_mode_tab.";

    /** TFC's tab icons ({@code TFCCreativeTabs} registrations) as tab members. */
    static final Map<String, String> ICONS = Map.of(
        "00_tfc_building_blocks", "rock/chiseled/shale",
        "01_tfc_colored_blocks", "ceramic/large_vessel/cyan",
        "02_tfc_natural_blocks", "clay_grass/aridisol",
        "03_tfc_flora_crops", "plant/king_fern",
        "04_tfc_functional_blocks", "wood/barrel/ash",
        "05_tfc_tools_utilities", "metal/saw/steel",
        "06_tfc_combat", "metal/javelin/red_steel",
        "07_tfc_foods_drinks", "food/green_apple",
        "08_tfc_metals_ingredients", "metal/ingot/black_bronze",
        "09_tfc_spawn_eggs", "spawn_egg/caribou");

    /** The follow-up item for members whose block or item work is finished but left them without a CE item. */
    static final String FOLLOW_UP = "PAR-DATA-26";

    /** Done parity items the coverage reports still name as owner of a member that has no CE item. */
    static final Set<String> DONE_WITHOUT_ITEM = Set.of("PAR-DECO-01", "PAR-DECO-06", "PAR-DECO-10", "PAR-DECO-11",
        "PAR-METAL-19", "PAR-WORLD-13");

    /** One category: TFC's tab name, the CE id of its icon, its CE (or vanilla) ids and the members we lack. */
    record Tab(String name, String icon, List<String> items, List<String> unmapped) {
    }

    private CreativeTabs() {
    }

    /** The fixtures of other tests have no creative tabs. */
    public static boolean available(TfcCheckout tfc) {
        return tfc.exists("src/main/java/net/dries007/tfc/common/TFCCreativeTabs.java");
    }

    /** The CE id of a TFC member: most ids are TFC's; bushes and the two fruits have their own families here. */
    static String ceId(String member, Set<String> ids) {
        if (member.startsWith(TabMembers.VANILLA)) {
            return member;
        }
        String path = member;
        if (member.startsWith("plant/") && member.endsWith("_bush")) {
            String bush = member.substring("plant/".length(), member.length() - "_bush".length());
            String spreading = "spreading_bush/" + bush;
            path = ids.contains(Json.TO_NS + ":" + spreading) ? spreading : "berry_bush/" + bush;
        } else if (member.equals("pumpkin") || member.equals("melon")) {
            path = "fruit/" + member;
        }
        String id = Json.TO_NS + ":" + path;
        return ids.contains(id) ? id : null;
    }

    static List<Tab> tabs(TfcCheckout tfc, Set<String> ids) {
        List<Tab> out = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : new TabMembers(tfc).all().entrySet()) {
            List<String> items = new ArrayList<>();
            List<String> unmapped = new ArrayList<>();
            for (String member : e.getValue()) {
                String id = ceId(member, ids);
                if (id == null) {
                    unmapped.add(member);
                } else if (!items.contains(id)) {
                    items.add(id);
                }
            }
            String icon = ceId(ICONS.get(e.getKey()), ids);
            if (icon == null) {
                throw new DatagenException("creative tab " + e.getKey() + ": no item for its icon " + ICONS.get(e.getKey()));
            }
            out.add(new Tab(e.getKey(), icon, items, unmapped));
        }
        return out;
    }

    private static final Pattern ITEM_KEY = Pattern.compile("^ {2}\"?([a-z0-9_]+:[a-z0-9_/.\\-]+)\"?:\\s*$");

    /** The keys of every {@code items:} section of the generated CE configuration. */
    static Set<String> itemIds(OutputTree out) {
        Set<String> ids = new TreeSet<>();
        for (Map.Entry<String, byte[]> f : out.files().entrySet()) {
            if (!f.getKey().startsWith("craftengine/tfp/configuration/") || !f.getKey().endsWith(".yml")) {
                continue;
            }
            boolean inItems = false;
            for (String line : new String(f.getValue(), StandardCharsets.UTF_8).split("\n")) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (!line.startsWith(" ")) {
                    inItems = line.equals("items:");
                    continue;
                }
                Matcher m = ITEM_KEY.matcher(line);
                if (inItems && m.matches()) {
                    ids.add(m.group(1));
                }
            }
        }
        return ids;
    }

    public static void run(TfcCheckout tfc, OutputTree out) {
        List<Tab> tabs = tabs(tfc, itemIds(out));
        Map<String, Object> categories = new LinkedHashMap<>();
        JsonObject report = new JsonObject();
        report.addProperty("comment", "Generated by tools/datagen (PAR-DATA-15). TFC's creative tabs: items listed per "
            + "category and the TFC members without a CE item, each with the parity item that accounts for it. Do not edit.");
        List<String> unowned = new ArrayList<>();
        JsonObject items = section(out, "reports/tfc-item-coverage.json", "items");
        JsonObject blocks = section(out, "reports/tfc-block-coverage.json", "blocks");
        for (int i = 0; i < tabs.size(); i++) {
            Tab tab = tabs.get(i);
            Map<String, Object> category = new LinkedHashMap<>();
            category.put("name", "<!i><lang:" + LANG_KEY + tab.name() + ">");
            category.put("icon", tab.icon());
            category.put("priority", i);
            category.put("source", Map.of("type", "list", "list", tab.items()));
            categories.put(Json.TO_NS + ":" + tab.name(), category);

            JsonObject row = new JsonObject();
            row.addProperty("items", tab.items().size());
            JsonObject missing = new JsonObject();
            for (String member : tab.unmapped()) {
                String owner = owner(coverage(items, member), coverage(blocks, member));
                if (owner == null) {
                    unowned.add(member);
                } else {
                    missing.addProperty(member, owner);
                }
            }
            row.add("unmapped", missing);
            report.add(tab.name(), row);
        }
        if (!unowned.isEmpty()) {
            throw new DatagenException("creative tab members with no CE item and no owner (" + unowned.size() + "): "
                + new TreeSet<>(unowned));
        }
        JsonArray order = new JsonArray();
        tabs.forEach(t -> order.add(t.name()));
        report.add("order", order);
        out.put(CONFIG, Yaml.write("Generated by tools/datagen from TerraFirmaCraft @ " + TfcCheckout.PINNED_COMMIT.substring(0, 9)
            + " (PAR-DATA-15, TFCCreativeTabs). Do not edit: fix the generator and regenerate.", Map.of("categories", categories)));
        out.put(REPORT, Json.write(report));
        lang(tfc, out, tabs);
    }

    /**
     * Who accounts for a member without a CE item, from its item and block coverage values: an unfinished parity item or a
     * NOT-PARITY entry they name; {@link #FOLLOW_UP} for any other covered member (a block without an item, an unloaded
     * family block, a vanilla stand-in, a done item); null when neither report knows the member.
     */
    static String owner(String item, String block) {
        for (String value : new String[] {item, block}) {
            if (value != null && (value.startsWith("PAR-") || value.startsWith("np:")) && !DONE_WITHOUT_ITEM.contains(value)) {
                return value;
            }
        }
        return item == null && block == null ? null : FOLLOW_UP;
    }

    /** A coverage report's rows; empty when the run wrote no such report. */
    private static JsonObject section(OutputTree out, String report, String section) {
        byte[] bytes = out.get(report);
        return bytes == null ? new JsonObject()
            : JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject(section);
    }

    private static String coverage(JsonObject rows, String member) {
        return rows.has("tfc:" + member) ? rows.get("tfc:" + member).getAsString() : null;
    }

    /** The tab titles in every TFC language that translates them. */
    private static void lang(TfcCheckout tfc, OutputTree out, List<Tab> tabs) {
        String dir = TfcCheckout.ASSETS + "lang/";
        for (String file : tfc.list(dir)) {
            JsonObject source = JsonParser.parseString(tfc.readString(file)).getAsJsonObject();
            JsonObject target = new JsonObject();
            for (Tab tab : tabs) {
                String key = LANG_KEY + tab.name();
                if (source.has(key)) {
                    target.add(key, source.get(key));
                }
            }
            if (file.equals(dir + "en_us.json") && target.size() != tabs.size()) {
                throw new DatagenException(file + " does not name every creative tab");
            }
            if (target.size() > 0) {
                out.put(LANG_DIR + file.substring(dir.length()), Json.write(target));
            }
        }
    }
}
