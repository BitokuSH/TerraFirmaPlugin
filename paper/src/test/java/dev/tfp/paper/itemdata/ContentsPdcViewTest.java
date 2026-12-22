/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.itemdata;

import static org.assertj.core.api.Assertions.assertThat;

import dev.tfp.core.food.FoodState;
import dev.tfp.core.food.FoodTrait;
import dev.tfp.core.item.feature.ItemCount;
import dev.tfp.paper.food.FoodPdc;
import dev.tfp.paper.testing.MockServerTest;
import dev.tfp.paper.tooltip.TooltipData;
import dev.tfp.paper.tooltip.feature.FeatureData;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** PAR-INFRA-57: ContentsPdc writes the {@code tfp:view} summary the tooltip's contents lines read. */
class ContentsPdcViewTest extends MockServerTest {
    private final List<ItemStack> store = new ArrayList<>();

    @BeforeEach
    void content() {
        // MockBukkit cannot serialize nested PDC; this codec is a deterministic function of the stack's item and food data
        ContentsPdc.codec = new ContentsPdc.StackCodec() {
            @Override
            public byte[] encode(ItemStack stack) {
                store.add(stack.clone());
                return (stack.getType() + "|" + stack.getAmount() + "|" + FoodPdc.read(stack)).getBytes(StandardCharsets.UTF_8);
            }

            @Override
            public ItemStack decode(byte[] bytes) {
                throw new UnsupportedOperationException();
            }
        };
    }

    @AfterEach
    void restore() {
        ContentsPdc.codec = ContentsPdc.PAPER;
        ContentsPdc.setItemIdResolver(null);
    }

    private static ItemStack food(Material m, int amount, long created, FoodTrait... traits) {
        ItemStack s = new ItemStack(m, amount);
        FoodPdc.write(s, new FoodState(created, List.of(traits)));
        return s;
    }

    private static List<String> view(ItemStack holder) {
        return holder.getItemMeta().getPersistentDataContainer()
            .get(new org.bukkit.NamespacedKey("tfp", "contents"), PersistentDataType.TAG_CONTAINER)
            .get(new org.bukkit.NamespacedKey("tfp", "view"), PersistentDataType.LIST.strings());
    }

    @Test
    void viewHoldsNonEmptySlotsInOrderWithCounts() {
        ItemStack holder = new ItemStack(Material.BARREL);
        List<ItemStack> slots = new ArrayList<>();
        slots.add(food(Material.BREAD, 3, 100));
        slots.add(null);
        slots.add(new ItemStack(Material.STICK, 7));
        assertThat(ContentsPdc.write(holder, slots)).isTrue();
        List<String> v = view(holder);
        assertThat(v).hasSize(2);
        assertThat(v.get(0)).startsWith("3\tminecraft:bread\tminecraft:bread#");
        assertThat(v.get(1)).startsWith("7\tminecraft:stick\tminecraft:stick#");
    }

    @Test
    void identityIsEqualForEqualStacksAndDiffersByData() {
        ItemStack holder = new ItemStack(Material.BARREL);
        ContentsPdc.write(holder, List.of(food(Material.BREAD, 1, 100), food(Material.BREAD, 5, 100),
            food(Material.BREAD, 1, 200), food(Material.BREAD, 1, 100, FoodTrait.SALTED)));
        List<String> ids = view(holder).stream().map(e -> e.split("\t")[2]).toList();
        assertThat(ids.get(0)).isEqualTo(ids.get(1));
        assertThat(ids.get(0)).isNotEqualTo(ids.get(2));
        assertThat(ids.get(0)).isNotEqualTo(ids.get(3));
    }

    @Test
    void resolverSuppliesTheItemId() {
        ContentsPdc.setItemIdResolver(s -> "tfp:food/barley_grain");
        ItemStack holder = new ItemStack(Material.BARREL);
        ContentsPdc.write(holder, List.of(new ItemStack(Material.WHEAT, 3)));
        assertThat(view(holder).get(0)).startsWith("3\ttfp:food/barley_grain\ttfp:food/barley_grain#");
    }

    @Test
    void featureDataReadsTheSummaryBack() {
        ItemStack holder = new ItemStack(Material.BARREL);
        ContentsPdc.write(holder, List.of(new ItemStack(Material.STICK, 4)));
        List<String> v = view(holder);
        TooltipData data = TooltipData.of(Map.of("tfp:contents", Map.of("tfp:v", 1, "tfp:view", v)));
        List<ItemCount> counts = FeatureData.contents(data).orElseThrow();
        assertThat(counts).hasSize(1);
        assertThat(counts.get(0).itemId()).isEqualTo("minecraft:stick");
        assertThat(counts.get(0).count()).isEqualTo(4);
    }

    @Test
    void emptyListHasEmptyView() {
        ItemStack holder = new ItemStack(Material.BARREL);
        ContentsPdc.write(holder, new ArrayList<>(java.util.Arrays.asList((ItemStack) null, null)));
        assertThat(view(holder)).isEmpty();
    }
}
