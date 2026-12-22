/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.chisel;

import dev.tfp.core.advancement.CriterionRef;
import dev.tfp.core.chisel.ChiselMode;
import dev.tfp.core.chisel.ChiselRules;
import dev.tfp.core.recipe.output.ItemStackProvider;
import dev.tfp.core.tag.TagType;
import dev.tfp.paper.advancement.criteria.AdvancementTriggerEvent;
import dev.tfp.paper.collapse.CollapseService;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.i18n.Messages;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.player.PlayerData;
import dev.tfp.paper.player.PlayerDataStore;
import dev.tfp.paper.recipe.ItemIngredientContext;
import dev.tfp.paper.recipe.RecipeEntry;
import dev.tfp.paper.recipe.RecipeIndex;
import dev.tfp.paper.recipe.RecipeTypes;
import dev.tfp.paper.recipe.Recipes;
import dev.tfp.paper.tags.Tags;
import dev.tfp.paper.tool.ToolListener;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@link ChiselListener.ChiselServices} over the plugin's tags, recipes, player data and CraftEngine blocks. */
record PaperChiselServices(Tags tags, Recipes recipes, CustomBlocks blocks, DeviceService devices, PlayerDataStore players,
        CollapseService collapse, Messages messages, ChiselRelight relight) implements ChiselListener.ChiselServices {
    static final String CHISELS = "c:tools/chisel";
    static final String HAMMERS = "c:tools/hammer";
    /** The blocks of TFC's {@code story/smooth_stone} condition. */
    static final String SMOOTH_STONES = "c:stones/smooth";
    /** Awarded once PAR-DATA-24 lists it as an event criterion in {@code CriteriaMap}. */
    static final CriterionRef SMOOTH_STONE = CriterionRef.parse("tfp:story/smooth_stone#special_condition");

    @Override
    public boolean isChisel(ItemStack stack) {
        return stack != null && !stack.isEmpty() && tags.is(stack, CHISELS);
    }

    @Override
    public boolean isHammer(ItemStack stack) {
        return stack != null && !stack.isEmpty() && tags.is(stack, HAMMERS);
    }

    @Override
    public ChiselMode mode(UUID player) {
        return players.get(player).map(PlayerData::chiselMode).flatMap(ChiselMode::byPath).orElse(ChiselMode.SMOOTH);
    }

    @Override
    public void setMode(UUID player, ChiselMode mode) {
        if (players.isLoaded(player)) {
            players.update(player, d -> d.withChiselMode("tfp:" + mode.path()));
        }
    }

    @Override
    public Component modeMessage(Player player, ChiselMode mode) {
        return Component.text(messages.get(player, "chisel.mode", messages.get(player, "chisel.mode." + mode.path())));
    }

    @Override
    public BlockStateRef state(Block block) {
        return blocks.stateAt(block).orElseGet(() -> BlockStateRef.parse(block.getBlockData().getAsString()));
    }

    @Override
    public boolean hasOwnUse(Block block) {
        return devices.inspect(block).isPresent() || blocks.stateAt(block).isEmpty() && block.getType().isInteractable();
    }

    @Override
    public Optional<Recipe> recipe(String blockId, ChiselMode mode) {
        return find(recipes.index(), ItemIngredientContext.lookup(tags.snapshot()), blockId, mode);
    }

    /** The recipe of the block and mode in {@code index}. */
    static Optional<Recipe> find(RecipeIndex index, dev.tfp.core.tag.TagLookup lookup, String blockId, ChiselMode mode) {
        return index.firstForBlock(RecipeTypes.CHISEL, blockId, lookup, r -> r.recipe().get("mode", String.class)
                        .flatMap(ChiselMode::byPath).filter(m -> m == mode).isPresent())
                .map(PaperChiselServices::recipe);
    }

    private static Recipe recipe(RecipeEntry entry) {
        var result = entry.recipe().require("result", dev.tfp.core.recipe.block.BlockStateRef.class);
        return new Recipe(entry.id(), BlockStateRef.of(result.block(), result.properties()));
    }

    @Override
    public boolean exists(String blockId) {
        return blocks.exists(blockId);
    }

    @Override
    public Optional<ItemStack> extraItem(Recipe recipe, ItemStack chisel) {
        return recipes.index().byId(recipe.id()).flatMap(r -> r.recipe().get("item_output", ItemStackProvider.class))
                .map(p -> recipes.singleOutput(p, chisel)).filter(s -> !s.isEmpty());
    }

    @Override
    public void triggerCollapse(Block block) {
        if (collapse.config().chiselsStartCollapses()) {
            collapse.trigger(block);
        }
    }

    @Override
    public boolean place(Block block, BlockStateRef state) {
        return blocks.place(block, state, true);
    }

    @Override
    public void relight(Block block) {
        relight.after(block);
    }

    @Override
    public void playHitSound(Block block) {
        block.getWorld().playSound(block.getLocation().add(0.5, 0.5, 0.5), block.getBlockData().getSoundGroup().getHitSound(),
                SoundCategory.PLAYERS, 1f, 1f);
    }

    @Override
    public void chiseled(Player player, BlockStateRef result) {
        if (tags.is(TagType.BLOCK, result.id(), SMOOTH_STONES)) {
            AdvancementTriggerEvent.publish(player, SMOOTH_STONE);
        }
    }

    @Override
    public void damage(Player player, ItemStack chisel) {
        ToolListener.damageTool(player, chisel, ChiselRules.DAMAGE_PER_USE);
    }
}
