/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.paper.chisel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.tfp.core.chisel.ChiselMode;
import dev.tfp.core.recipe.block.BlockIngredient;
import dev.tfp.core.recipe.output.ItemStackProvider;
import dev.tfp.core.registry.DataLoader;
import dev.tfp.core.registry.KnownIds;
import dev.tfp.core.registry.Registries;
import dev.tfp.core.tag.TagLookup;
import dev.tfp.paper.integration.FakeCustomBlocks;
import dev.tfp.paper.integration.FakeCustomItems;
import dev.tfp.paper.recipe.ItemIngredientContext;
import dev.tfp.paper.recipe.RecipeEntry;
import dev.tfp.paper.recipe.RecipeIndex;
import dev.tfp.paper.recipe.RecipeModule;
import dev.tfp.paper.recipe.RecipeTypes;
import dev.tfp.paper.recipe.TagMembers;
import dev.tfp.paper.tags.ServerTags;
import dev.tfp.paper.tags.TagRules;
import dev.tfp.paper.tags.Tags;
import dev.tfp.paper.testing.MockServerTest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** PAR-TOOL-09: the generated chisel recipes through the lookup the listener uses. */
class ChiselContentDataTest extends MockServerTest {
    @Test
    void everyRecipeIsFoundByItsBlockAndMode() {
        String configured = System.getProperty("tfp.contentData");
        assumeTrue(configured != null && Files.isDirectory(Path.of(configured)), "no generated content");
        Path root = Path.of(configured);
        Registries registries = new Registries();
        registries.reload(Runnable::run, () -> {
            try {
                return DataLoader.standard(KnownIds.fromDataRoot(root)).load(List.of(root));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).join();
        TagRules rules = TagRules.load(root);
        Tags tags = new Tags(registries, new FakeCustomItems(), new FakeCustomBlocks(), ServerTags.BUKKIT, rules, () -> rules,
                Runnable::run, err -> {
                    throw new AssertionError(err);
                });
        RecipeIndex index = RecipeIndex.build(registries.get(), new TagMembers(tags.snapshot(), RecipeModule.vanillaIds()));
        TagLookup lookup = ItemIngredientContext.lookup(tags.snapshot());

        List<RecipeEntry> all = index.all(RecipeTypes.CHISEL);
        assertThat(all).hasSize(513);
        for (RecipeEntry entry : all) {
            ChiselMode mode = ChiselMode.byPath(entry.recipe().require("mode", String.class)).orElseThrow();
            for (String block : entry.recipe().require("ingredient", BlockIngredient.class).blocks()) {
                assertThat(PaperChiselServices.find(index, lookup, block, mode)).as(entry.id())
                        .hasValueSatisfying(r -> assertThat(r.id()).isEqualTo(entry.id()));
            }
            assertThat(entry.recipe().get("item_output", ItemStackProvider.class).isPresent()).as(entry.id())
                    .isEqualTo(mode == ChiselMode.SLAB);
        }
        assertThat(PaperChiselServices.find(index, lookup, "tfp:rock/raw/granite", ChiselMode.SMOOTH))
                .hasValueSatisfying(r -> assertThat(r.result().id()).isEqualTo("tfp:rock/smooth/granite"));
        assertThat(PaperChiselServices.find(index, lookup, "tfp:rock/smooth/granite", ChiselMode.SLAB))
                .hasValueSatisfying(r -> assertThat(r.result().id()).isEqualTo("tfp:rock/smooth/granite_slab"));
        assertThat(tags.is(dev.tfp.core.tag.TagType.BLOCK, "tfp:rock/smooth/granite", PaperChiselServices.SMOOTH_STONES)).isTrue();
        assertThat(PaperChiselServices.find(index, lookup, "tfp:rock/smooth/granite", ChiselMode.SMOOTH)).isEmpty();
    }
}
