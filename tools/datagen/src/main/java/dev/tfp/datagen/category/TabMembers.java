/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/TFCCreativeTabs.java @ c3b4d9536 (the ten fill methods, in order)
 */
package dev.tfp.datagen.category;

import dev.tfp.datagen.DatagenException;
import dev.tfp.datagen.TfcCheckout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The members of TFC's ten creative tabs, in TFC's order. Each {@code fillX} below follows the method of the same name in
 * {@code TFCCreativeTabs}; enum orders are read from TFC's own sources. Members are TFC item paths ({@code wood/log/oak})
 * or vanilla ids ({@code minecraft:bricks}).
 *
 * <p>TFC's {@code accept(out, map, key)} adds nothing for a key the map lacks. A map lacks a key exactly when TFC
 * registers no item for it, and TFC writes an item model for every registered item, so {@link #opt} keeps a member only
 * when TFC has that item model. {@link #add} is TFC's direct {@code out.accept}: the member is always listed.
 * Like the vanilla tab, a tab lists a member once (the first time).
 */
final class TabMembers {
    static final String VANILLA = "minecraft:";
    private static final String JAVA = "src/main/java/net/dries007/tfc/";
    private static final String MODELS = TfcCheckout.ASSETS + "models/item/";

    private final TfcCheckout tfc;
    private final Set<String> models = new LinkedHashSet<>();
    private final Map<String, List<String>> enums = new LinkedHashMap<>();
    private Set<String> out;

    TabMembers(TfcCheckout tfc) {
        this.tfc = tfc;
        for (String f : tfc.list(MODELS)) {
            if (f.endsWith(".json")) {
                models.add(f.substring(MODELS.length(), f.length() - ".json".length()));
            }
        }
    }

    /** Tab name (TFC's registry name) to its members, in TFC's tab order. */
    Map<String, List<String>> all() {
        Map<String, List<String>> tabs = new LinkedHashMap<>();
        tabs.put("00_tfc_building_blocks", tab(this::fillBuildingBlocks));
        tabs.put("01_tfc_colored_blocks", tab(this::fillColoredBlocks));
        tabs.put("02_tfc_natural_blocks", tab(this::fillNaturalBlocks));
        tabs.put("03_tfc_flora_crops", tab(this::fillFloraCrops));
        tabs.put("04_tfc_functional_blocks", tab(this::fillFunctionalBlocks));
        tabs.put("05_tfc_tools_utilities", tab(this::fillToolsUtilities));
        tabs.put("06_tfc_combat", tab(this::fillCombat));
        tabs.put("07_tfc_foods_drinks", tab(this::fillFoodsDrinks));
        tabs.put("08_tfc_metals_ingredients", tab(this::fillMetalsIngredients));
        tabs.put("09_tfc_spawn_eggs", tab(this::fillSpawnEggs));
        return tabs;
    }

    private List<String> tab(Consumer<Set<String>> fill) {
        out = new LinkedHashSet<>();
        fill.accept(out);
        return List.copyOf(out);
    }

    private void add(String... ids) {
        out.addAll(List.of(ids));
    }

    private void opt(String id) {
        if (models.contains(id)) {
            out.add(id);
        }
    }

    private void vanilla(String... names) {
        for (String n : names) {
            out.add(VANILLA + n);
        }
    }

    /** Vanilla items TFC lists once per dye colour, in the order TFC writes them. */
    private void vanillaColors(String suffix) {
        for (String c : List.of("white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow", "lime", "green",
            "cyan", "light_blue", "blue", "purple", "magenta", "pink")) {
            vanilla(c + "_" + suffix);
        }
    }

    private void decorations(String base) {
        opt(base + "_stairs");
        opt(base + "_slab");
        opt(base + "_wall");
    }

    // ---- TFC enums ----

    private static final List<String> DYES = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
        "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    private List<String> values(String file, String name) {
        return enums.computeIfAbsent(file + "#" + name, k -> enumConstants(tfc.readString(JAVA + file), name));
    }

    /** The lower-case constant names of {@code enum name} in {@code source}, in declaration order. */
    static List<String> enumConstants(String source, String name) {
        String src = source.replace("\r\n", "\n").replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\n]*", "");
        Matcher m = Pattern.compile("\\benum " + name + "\\b[^{]*\\{").matcher(src);
        if (!m.find()) {
            throw new DatagenException("enum " + name + " not found");
        }
        List<String> result = new ArrayList<>();
        StringBuilder head = new StringBuilder();
        int depth = 0;
        for (int i = m.end(); i < src.length(); i++) {
            char c = src.charAt(i);
            if (c == '(' || c == '{') {
                depth++;
            } else if ((c == ')' || c == '}') && depth > 0) {
                depth--;
            } else if (depth == 0 && (c == ',' || c == ';' || c == '}')) {
                Matcher n = Pattern.compile("^\\s*(?:@\\w+\\s*)*([A-Z][A-Z0-9_]*)\\b").matcher(head);
                if (n.find()) {
                    result.add(n.group(1).toLowerCase(Locale.ROOT));
                }
                head.setLength(0);
                if (c != ',') {
                    break;
                }
            } else if (depth == 0) {
                head.append(c);
            }
        }
        if (result.isEmpty()) {
            throw new DatagenException("enum " + name + " has no constants");
        }
        return List.copyOf(result);
    }

    private List<String> woods() {
        return values("common/blocks/wood/Wood.java", "Wood");
    }

    private List<String> rocks() {
        return values("common/blocks/rock/Rock.java", "Rock");
    }

    private List<String> ores() {
        return values("common/blocks/rock/Ore.java", "Ore");
    }

    private List<String> grades() {
        return values("common/blocks/rock/Ore.java", "Grade");
    }

    /** TFC {@code Ore.isGraded}: the ores TFC registers graded item models for. */
    private boolean graded(String ore) {
        return models.contains("ore/poor_" + ore);
    }

    private List<String> metals() {
        return values("util/Metal.java", "Metal");
    }

    private List<String> metalItemTypes() {
        return values("util/Metal.java", "ItemType");
    }

    private List<String> categories() {
        return values("common/blocks/rock/RockCategory.java", "RockCategory");
    }

    private List<String> soilVariants() {
        return values("common/blocks/soil/SoilBlockType.java", "Variant");
    }

    private List<String> sands() {
        return values("common/blocks/soil/SandBlockType.java", "SandBlockType");
    }

    private List<String> crops() {
        return values("common/blocks/crop/Crop.java", "Crop");
    }

    private List<String> foods() {
        return values("common/items/Food.java", "Food");
    }

    private List<String> fish() {
        return values("common/entities/aquatic/Fish.java", "Fish");
    }

    /** The rock block types TFC gives stair, slab and wall variants ({@code BlockType(..., true)}). */
    private Set<String> rockVariantTypes() {
        String src = tfc.readString(JAVA + "common/blocks/rock/Rock.java");
        Set<String> result = new LinkedHashSet<>();
        Matcher m = Pattern.compile("(?m)^\\s+([A-Z_]+)\\(\\(rock, self\\) -> .*, true\\)[,;]\\s*$").matcher(src);
        while (m.find()) {
            result.add(m.group(1).toLowerCase(Locale.ROOT));
        }
        if (result.isEmpty()) {
            throw new DatagenException("Rock.BlockType has no variant types");
        }
        return result;
    }

    // ---- the tabs ----

    private void fillBuildingBlocks(Set<String> unused) {
        for (String w : woods()) {
            add("wood/log/" + w, "wood/wood/" + w, "wood/stripped_log/" + w, "wood/stripped_wood/" + w);
            opt("wood/support/" + w);
            add("wood/planks/" + w, "wood/planks/" + w + "_stairs", "wood/planks/" + w + "_slab");
            if (w.equals("palm")) {
                add("wood/planks/palm_mosaic", "wood/planks/palm_mosaic_stairs", "wood/planks/palm_mosaic_slab");
            }
            for (String t : List.of("log_fence", "fence", "fence_gate", "door", "trapdoor", "pressure_plate", "button")) {
                add("wood/" + t + "/" + w);
            }
        }
        add("golden_bamboo_block");
        vanilla("bamboo_block");
        Set<String> variants = rockVariantTypes();
        for (String rock : rocks()) {
            for (String t : List.of("raw", "cobble", "mossy_cobble", "bricks", "cracked_bricks", "mossy_bricks", "smooth",
                "chiseled", "aqueduct", "pressure_plate", "button")) {
                opt("rock/" + t + "/" + rock);
                if (variants.contains(t)) {
                    decorations("rock/" + t + "/" + rock);
                }
            }
        }
        vanilla("bricks", "brick_stairs", "brick_slab", "brick_wall");
        add("wattle", "wattle/unstained", "thatch", "aggregate");
        vanilla("clay", "terracotta");
        add("fire_clay_block", "alabaster/raw", "alabaster/bricks", "alabaster/polished");
        for (String v : soilVariants()) {
            opt("mud_bricks/" + v);
            decorations("mud_bricks/" + v);
        }
        add("smooth_mud_bricks");
        for (String color : sands()) {
            List<String> types = values("common/blocks/SandstoneBlockType.java", "SandstoneBlockType");
            for (String t : types) {
                add(t + "_sandstone/" + color);
            }
            for (String t : types) {
                decorations(t + "_sandstone/" + color);
            }
        }
        for (String metal : metals()) {
            for (String t : List.of("block", "exposed_block", "weathered_block", "oxidized_block", "block_slab",
                "exposed_block_slab", "weathered_block_slab", "oxidized_block_slab", "block_stairs", "exposed_block_stairs",
                "weathered_block_stairs", "oxidized_block_stairs", "grate", "exposed_grate", "weathered_grate",
                "oxidized_grate", "bars", "chain", "trapdoor")) {
                opt(metalBlock(t, metal));
            }
        }
    }

    /** TFC {@code Metal.BlockType.createName}: slabs and stairs are {@code metal/<type>/<metal>_slab|_stairs}. */
    private static String metalBlock(String type, String metal) {
        for (String suffix : List.of("_slab", "_stairs")) {
            if (type.endsWith("block" + suffix)) {
                return "metal/" + type.substring(0, type.length() - suffix.length()) + "/" + metal + suffix;
            }
        }
        return "metal/" + type + "/" + metal;
    }

    private void fillColoredBlocks(Set<String> unused) {
        add("wattle", "wattle/unstained");
        for (String c : DYES) {
            add("wattle/" + c);
        }
        add("alabaster/raw", "alabaster/bricks", "alabaster/polished");
        for (String c : DYES) {
            opt("alabaster/raw/" + c);
            opt("alabaster/bricks/" + c);
            decorations("alabaster/bricks/" + c);
            opt("alabaster/polished/" + c);
            decorations("alabaster/polished/" + c);
        }
        add("ceramic/vessel");
        for (String c : DYES) {
            add("ceramic/" + c + "_glazed_vessel");
        }
        add("ceramic/large_vessel");
        for (String c : DYES) {
            add("ceramic/large_vessel/" + c);
        }
        add("candle");
        for (String c : DYES) {
            opt("candle/" + c);
        }
        for (String c : DYES) {
            add("windmill_blade/" + c);
        }
        for (String c : DYES) {
            add("bucket/" + c + "_dye");
        }
        vanillaColors("wool");
        vanillaColors("carpet");
        vanilla("terracotta");
        vanillaColors("terracotta");
        vanillaColors("concrete");
        add("aggregate");
        vanillaColors("concrete_powder");
        vanillaColors("glazed_terracotta");
        vanilla("glass", "tinted_glass");
        vanillaColors("stained_glass");
        vanillaColors("stained_glass_pane");
        vanillaColors("bed");
        vanillaColors("banner");
    }

    private void fillNaturalBlocks(Set<String> unused) {
        for (String v : soilVariants()) {
            for (String t : values("common/blocks/soil/SoilBlockType.java", "SoilBlockType")) {
                if (!t.equals("mud_bricks") && !t.equals("drying_bricks")) {
                    opt(t + "/" + v);
                }
            }
        }
        add("peat", "peat_grass", "white_kaolin_clay", "pink_kaolin_clay", "red_kaolin_clay", "kaolin_clay_grass",
            "hardened_clay");
        for (String c : sands()) {
            opt("sand/" + c);
        }
        for (String rock : rocks()) {
            for (String t : List.of("hardened", "spike", "raw", "cobble", "mossy_cobble", "gravel", "loose", "mossy_loose")) {
                opt("rock/" + t + "/" + rock);
            }
        }
        for (String ore : ores()) {
            if (graded(ore)) {
                opt("ore/small_" + ore);
            }
        }
        for (String ore : ores()) {
            if (!graded(ore)) {
                opt("ore/" + ore);
            }
        }
        for (String deposit : values("common/blocks/OreDeposit.java", "OreDeposit")) {
            for (String rock : rocks()) {
                opt("deposit/" + deposit + "/" + rock);
            }
        }
        for (String ore : ores()) {
            for (String rock : rocks()) {
                if (graded(ore)) {
                    for (String g : grades()) {
                        add("ore/" + g + "_" + ore + "/" + rock);
                    }
                } else {
                    opt("ore/" + ore + "/" + rock);
                }
            }
        }
        for (String rock : rocks()) {
            opt("rock/magma/" + rock);
        }
        add("lignite", "bituminous_coal", "halite", "calcite", "icicle");
        vanilla("ice");
        add("sea_ice");
        vanilla("packed_ice", "blue_ice");
        groundcover();
        vanilla("water_bucket");
        add("bucket/salt_water", "bucket/spring_water");
        vanilla("lava_bucket");
    }

    /** TFC {@code GroundcoverBlockType}: the vanilla item of a type, else its block. */
    private void groundcover() {
        String src = tfc.readString(JAVA + "common/blocks/GroundcoverBlockType.java");
        for (String type : values("common/blocks/GroundcoverBlockType.java", "GroundcoverBlockType")) {
            Matcher m = Pattern.compile("(?m)^\\s+" + type.toUpperCase(Locale.ROOT) + "\\([^,\\n]*, (Items\\.([A-Z_]+)|TFCItems)")
                .matcher(src);
            if (!m.find()) {
                add("groundcover/" + type);
            } else if (m.group(2) != null) {
                vanilla(m.group(2).toLowerCase(Locale.ROOT));
            } else {
                add("powder/salt"); // SALT_LICK: TFCItems.POWDERS.get(Powder.SALT)
            }
        }
    }

    private void fillFloraCrops(Set<String> unused) {
        for (String p : values("common/blocks/plant/Plant.java", "Plant")) {
            opt("plant/" + p);
        }
        vanilla("bamboo");
        add("sea_pickle");
        for (String w : woods()) {
            add("wood/sapling/" + w);
            if (List.of("pine", "spruce", "white_cedar", "douglas_fir", "aspen").contains(w)) {
                add("plant/" + w + "_krummholz");
            }
            add("wood/leaves/" + w, "wood/fallen_leaves/" + w, "wood/twig/" + w);
        }
        for (String c : crops()) {
            opt("wild_crop/" + c);
            if (c.equals("pumpkin") || c.equals("melon")) {
                add(c);
            }
            opt("seeds/" + c);
        }
        String fruit = "common/blocks/plant/fruit/FruitBlocks.java";
        for (String b : values(fruit, "SpreadingBush")) {
            add("plant/" + b + "_bush");
        }
        for (String b : values(fruit, "StationaryBush")) {
            add("plant/" + b + "_bush");
        }
        add("plant/cranberry_bush");
        for (String t : values(fruit, "Tree")) {
            add("plant/" + t + "_sapling", "plant/" + t + "_leaves");
        }
        add("plant/banana_sapling");
        String coral = "common/blocks/plant/coral/Coral.java";
        for (String c : values(coral, "Coral")) {
            for (String t : values(coral, "BlockType")) {
                if (!t.endsWith("wall_fan")) { // a wall fan block's item is the fan item: the tab already has it
                    opt("coral/" + c + "_" + t);
                }
            }
            opt("coral/" + c + "_coral_fan");
            opt("coral/" + c + "_dead_coral_fan");
        }
        add("tree_roots");
    }

    private void fillFunctionalBlocks(Set<String> unused) {
        add("torch", "dead_torch");
        for (String m : metals()) {
            opt("metal/lamp/" + m);
        }
        add("bucket/olive_oil", "bucket/canola_oil");
        for (String m : metals()) {
            opt("metal/anvil/" + m);
        }
        add("thatch_bed", "firepit", "wrought_iron_grill", "grill", "pot", "stove", "stove_pot", "powderkeg", "ceramic/bowl");
        vanilla("bowl", "flower_pot", "decorated_pot");
        add("quern", "handstone", "bronze_bell", "brass_bell");
        vanilla("bell");
        add("metal/block/brass", "creative_motor");
        for (String c : DYES) {
            add("windmill_blade/" + c);
        }
        add("rustic_windmill_blade", "lattice_windmill_blade", "crankshaft", "trip_hammer", "power_loom", "steel_pipe",
            "steel_pump", "vane", "anemometer", "calendar_clock", "thermometer");
        for (String c : DYES) {
            add("buoy/" + c);
        }
        add("lobster_trap", "bellows", "crucible", "channel", "mold_table", "bloomery", "blast_furnace", "composter",
            "nest_box");
        vanilla("carved_pumpkin");
        add("jack_o_lantern", "fire_bricks", "reinforced_fire_bricks", "fire_brick_shelf", "fireproof_door", "firebox");
        vanilla("ladder", "scaffolding", "item_frame", "glow_item_frame", "painting", "tinted_glass", "note_block", "jukebox");
        add("barrel_rack");
        for (String w : woods()) {
            for (String t : List.of("workbench", "chest", "trapped_chest", "crate", "barrel", "scribing_table", "sewing_table",
                "loom", "sluice", "lectern", "bookshelf", "shelf", "tool_rack")) {
                add("wood/" + t + "/" + w);
            }
            opt("wood/support/" + w);
            add("wood/sign/" + w);
            for (String m : metals()) {
                opt("wood/hanging_sign/" + m + "/" + w);
            }
            for (String t : List.of("axle", "bladed_axle", "encased_axle", "gear_box", "clutch", "water_wheel")) {
                add("wood/" + t + "/" + w);
            }
        }
        add("ceramic/large_vessel");
        for (String c : DYES) {
            add("ceramic/large_vessel/" + c);
        }
        add("candle");
        for (String c : DYES) {
            opt("candle/" + c);
        }
        vanillaColors("bed");
    }

    /** TFC loops {@code RockCategory.ItemType} outside the categories; the repeats add nothing. */
    private void rockTools(String... types) {
        for (String c : categories()) {
            for (String t : types) {
                opt("stone/" + t + "/" + c);
            }
        }
    }

    private void fillToolsUtilities(Set<String> unused) {
        add("basket", "ceramic/vessel", "wooden_bucket", "ceramic/jug", "silica_glass_bottle", "firestarter",
            "flint_and_pyrite");
        vanilla("flint_and_steel");
        rockTools("axe", "hammer", "hoe", "knife", "shovel");
        add("obsidian_axe", "obsidian_hammer", "obsidian_hoe", "obsidian_shovel", "obsidian_knife");
        for (String m : metals()) {
            if (m.equals("red_steel") || m.equals("blue_steel")) {
                add("metal/bucket/" + m);
            }
            for (String t : List.of("tuyere", "pickaxe", "propick", "axe", "shovel", "hoe", "chisel", "hammer", "saw", "knife",
                "scythe", "fishing_rod", "shears")) {
                opt("metal/" + t + "/" + m);
            }
        }
        // TFC's eight loaded-blowpipe stacks differ only in the glass batch data, which a browser entry cannot carry
        add("blowpipe", "ceramic_blowpipe", "blowpipe_with_glass", "ceramic_blowpipe_with_glass", "jacks", "gem_saw", "paddle",
            "wool_cloth", "bone_needle");
        vanilla("writable_book", "spyglass", "map", "clock", "compass", "lead", "saddle");
        add("rope", "steel_rope_anchor", "spindle", "jute_net", "handstone");
        vanilla("bowl");
        add("ceramic/bowl", "pan/empty");
        for (String w : woods()) {
            opt("wood/boat/" + w);
        }
        vanilla("minecart");
        for (String w : woods()) {
            opt("wood/chest_minecart/" + w);
        }
        vanilla("rail", "powered_rail", "detector_rail", "activator_rail");
        for (String c : DYES) {
            opt("ceramic/" + c + "_glazed_vessel");
        }
        add("hematitic_glass_bottle", "olivine_glass_bottle", "volcanic_glass_bottle", "empty_jar", "empty_jar_with_lid",
            "jar_lid", "flower_cutting");
        for (String f : fish()) {
            add("bucket/" + f);
        }
        add("bucket/cod", "bucket/jellyfish", "bucket/tropical_fish", "bucket/pufferfish");
    }

    private void fillCombat(Set<String> unused) {
        rockTools("axe", "javelin", "knife");
        add("obsidian_javelin", "obsidian_macuahuitl");
        vanilla("leather_helmet", "leather_chestplate", "leather_leggings", "leather_boots", "shield", "leather_horse_armor");
        for (String m : metals()) {
            for (String t : List.of("axe", "hammer", "knife", "javelin", "sword", "mace", "helmet", "chestplate", "greaves",
                "boots", "shield", "horse_armor")) {
                opt("metal/" + t + "/" + m);
            }
        }
        vanilla("gunpowder");
        add("powderkeg");
        vanilla("snowball", "bow", "crossbow", "arrow");
        add("glow_arrow");
    }

    private void fillFoodsDrinks(Set<String> unused) {
        add("cake");
        vanilla("sugar");
        for (String f : foods()) {
            add("food/" + f);
        }
        List<String> nutrients = values("common/component/food/Nutrient.java", "Nutrient");
        for (String n : nutrients) {
            add("food/" + n + "_soup");
        }
        for (String n : nutrients) {
            add("food/" + n + "_salad");
        }
        for (String f : foods()) {
            opt("jar/" + f);
            opt("jar/" + f + "_unsealed");
            opt(f + "_jam");
        }
        vanilla("water_bucket", "milk_bucket");
        for (String fluid : simpleFluids()) {
            if (List.of("beer", "cider", "rum", "sake", "vodka", "whiskey").stream().anyMatch(fluid::endsWith)) {
                add("bucket/" + fluid);
            }
        }
    }

    private List<String> simpleFluids() {
        return values("common/fluids/SimpleFluid.java", "SimpleFluid");
    }

    private void fillMetalsIngredients(Set<String> unused) {
        vanilla("charcoal", "leather", "gunpowder", "clay_ball", "clay");
        add("soot", "sandpaper");
        vanilla("paper", "book", "stick");
        add("stick_bunch", "stick_bundle");
        vanilla("flint");
        add("groundcover/obsidian_shard");
        vanilla("bone", "bone_meal");
        add("blank_disc", "brass_mechanisms", "burlap_cloth", "silk_cloth", "wool_cloth", "wool", "wool_yarn");
        vanilla("string", "feather", "snowball", "ink_sac", "glow_ink_sac");
        add("compost", "rotten_compost", "pure_nitrogen", "pure_potassium", "pure_phosphorus", "daub", "dirty_jute_net",
            "cactus_wood", "dried_cactus_wood", "aggregate", "fire_clay_block", "fire_clay", "kaolin_clay", "glue");
        vanilla("slime_ball");
        add("goat_horn", "alfalfa", "canola", "jute", "jute_fiber", "olive_paste", "canola_paste", "mortar", "papyrus",
            "papyrus_strip", "soaked_papyrus_strip", "unrefined_paper");
        vanilla("bowl");
        add("ceramic/bowl", "straw");
        for (String p : values("common/items/Powder.java", "Powder")) {
            add("powder/" + p);
        }
        for (String ore : ores()) {
            opt("powder/" + ore);
        }
        add("blubber");
        for (String type : values("common/items/HideItemType.java", "HideItemType")) {
            for (String size : values("common/items/HideItemType.java", "Size")) {
                add(size + "_" + type + "_hide");
            }
        }
        add("treated_hide");
        vanilla("ink_sac", "glow_ink_sac");
        add("alabaster_brick", "ceramic/unfired_brick");
        vanilla("brick");
        add("ceramic/unfired_fire_brick", "ceramic/fire_brick", "ceramic/unfired_crucible", "ceramic/unfired_flower_pot",
            "ceramic/unfired_bowl", "ceramic/unfired_pan", "ceramic/unfired_spindle_head", "ceramic/spindle_head",
            "ceramic/unfired_pot", "ceramic/unfired_vessel", "ceramic/unfired_large_vessel", "ceramic/unfired_jug");
        for (String c : DYES) {
            opt("ceramic/" + c + "_unfired_vessel");
        }
        for (String c : DYES) {
            opt("ceramic/unfired_large_vessel/" + c);
        }
        for (String t : metalItemTypes()) {
            opt("ceramic/unfired_" + t + "_mold");
            if (t.equals("ingot")) {
                add("ceramic/unfired_fire_ingot_mold");
            }
        }
        add("ceramic/unfired_bell_mold");
        for (String t : metalItemTypes()) {
            opt("ceramic/" + t + "_mold");
            if (t.equals("ingot")) {
                add("ceramic/fire_ingot_mold");
            }
        }
        add("ceramic/bell_mold", "ceramic/unfired_channel", "ceramic/unfired_mold_table", "ceramic/unfired_blowpipe",
            "silica_glass_batch", "hematitic_glass_batch", "olivine_glass_batch", "volcanic_glass_batch", "lamp_glass", "lens",
            "silica_glass_bottle", "hematitic_glass_bottle", "olivine_glass_bottle", "volcanic_glass_bottle", "empty_jar",
            "empty_jar_with_lid", "jar_lid");
        for (String w : woods()) {
            opt("wood/lumber/" + w);
        }
        for (String c : DYES) {
            vanilla(c + "_dye");
        }
        for (String ore : ores()) {
            opt("gem/" + ore);
        }
        rockTools("axe_head", "hoe_head", "hammer_head", "javelin_head", "shovel_head", "knife_head");
        add("obsidian_axe_head", "obsidian_hammer_head", "obsidian_hoe_head", "obsidian_shovel_head", "obsidian_knife_head",
            "obsidian_javelin_head");
        for (String m : metals()) {
            opt("bucket/metal/" + m);
            opt("metal/anvil/" + m);
            if (m.equals("wrought_iron")) {
                add("raw_iron_bloom", "refined_iron_bloom");
            }
            for (String t : List.of("ingot", "double_ingot", "sheet", "double_sheet", "rod", "unfinished_lamp", "pickaxe_head",
                "propick_head", "axe_head", "shovel_head", "hoe_head", "chisel_head", "hammer_head", "saw_blade", "knife_blade",
                "scythe_blade", "javelin_head", "sword_blade", "mace_head", "fish_hook", "unfinished_helmet",
                "unfinished_chestplate", "unfinished_greaves", "unfinished_boots")) {
                opt("metal/" + t + "/" + m);
            }
        }
        for (String v : List.of("aridisol", "oxisol", "fluvisol", "entisol", "andisol", "mollisol", "alfisol", "podzol")) {
            add("mud_brick/" + v);
        }
        for (String v : soilVariants()) {
            opt("drying_bricks/" + v);
        }
        for (String rock : rocks()) {
            opt("brick/" + rock);
        }
        for (String ore : ores()) {
            if (graded(ore)) {
                opt("ore/small_" + ore);
                for (String g : grades()) {
                    opt("ore/" + g + "_" + ore);
                }
            }
        }
        for (String p : List.of("flower", "creeper", "skull", "mojang", "globe", "piglin", "flow", "guster")) {
            vanilla(p + "_banner_pattern");
        }
        for (String t : List.of("sentry", "vex", "wild", "coast", "dune", "wayfinder", "raiser", "shaper", "host", "ward",
            "silence", "tide", "snout", "rib", "eye", "spire", "flow", "bolt")) {
            vanilla(t + "_armor_trim_smithing_template");
        }
        // every fluid bucket, in TFCFluids registration order: metals, salt and spring water, simple fluids, dyes
        for (String m : metals()) {
            opt("bucket/metal/" + m);
        }
        add("bucket/salt_water", "bucket/spring_water");
        for (String fluid : simpleFluids()) {
            add("bucket/" + fluid);
        }
        for (String c : DYES) {
            add("bucket/" + c + "_dye");
        }
    }

    /** Spawn eggs in TFC's entity registration order ({@code TFCEntities}; the fish map registers in {@code Fish} order). */
    private void fillSpawnEggs(Set<String> unused) {
        String src = tfc.readString(JAVA + "common/entities/TFCEntities.java");
        Matcher m = Pattern.compile("(?m)^\\s*public static final [^=]*?\\b(\\w+)\\s*=\\s*(?:register\\(\"(\\w+)\"|Helpers\\.mapOf\\(Fish\\.class)")
            .matcher(src);
        while (m.find()) {
            if (m.group(2) != null) {
                opt("spawn_egg/" + m.group(2));
            } else {
                for (String f : fish()) {
                    opt("spawn_egg/" + f);
                }
            }
        }
    }
}
