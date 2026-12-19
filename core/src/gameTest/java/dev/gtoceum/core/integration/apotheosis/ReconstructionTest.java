// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.apotheosis;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import dev.gtoceum.core.common.item.EssenceItem;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;

/** Takes a sword through every mode of the Primordial Reconstructor and back. */
public final class ReconstructionTest {
    private static final Identifier THUNDERSTRUCK = Identifier.parse("apotheosis:melee/thunderstruck");

    private ReconstructionTest() {}

    public static void check(GameTestHelper helper) {
        var sharpness = enchantment(helper, Enchantments.SHARPNESS);
        var sword = new ItemStack(Items.DIAMOND_SWORD);

        // Essences to books: 1, 2, 4, 8 and 16 for each level.
        var book = only(run(helper, 5, EssenceItem.enchantment(Enchantments.SHARPNESS.identifier(), 16), stack(Items.BOOK, 1)));
        helper.assertValueEqual(level(book, sharpness), 5, "Sixteen essences write the fifth level");
        helper.assertTrue(run(helper, 5, EssenceItem.ENCHANTMENT.asStack(16), stack(Items.BOOK, 1)) == null,
                "A blank essence writes nothing");
        var low = only(run(helper, 5, EssenceItem.enchantment(Enchantments.SHARPNESS.identifier(), 3), stack(Items.BOOK, 1)));
        helper.assertValueEqual(level(low, sharpness), 2, "Three essences write the second level");
        var merged = run(helper, 6, low.copyWithCount(2));
        helper.assertTrue(merged.size() == 2 && level(merged.getFirst(), sharpness) == 3 && merged.getLast().is(Items.BOOK),
                "Two books merge into one and give a plain book back");
        helper.assertValueEqual(level(run(helper, 6, book.copyWithCount(2)).getFirst(), sharpness), 6,
                "Merging goes past the level an enchanting table stops at");
        var strongest = only(run(helper, 5, EssenceItem.enchantment(Enchantments.SHARPNESS.identifier(), 1 << 16), stack(Items.BOOK, 1)));
        helper.assertValueEqual(level(strongest, sharpness), 16, "Essences write up to level 16");
        helper.assertTrue(run(helper, 6, strongest.copyWithCount(2)) == null, "Books that cannot merge stay");
        var mending = only(run(helper, 5, EssenceItem.enchantment(Enchantments.MENDING.identifier(), 64), stack(Items.BOOK, 1)));
        helper.assertValueEqual(level(mending, enchantment(helper, Enchantments.MENDING)), 1, "Mending has only one level to write");

        // Books, canvases, sockets and gems onto the sword
        var enchanted = run(helper, 10, sword, book).getFirst();
        helper.assertValueEqual(level(enchanted, sharpness), 5, "The book's enchantment goes on the sword");
        helper.assertTrue(run(helper, 10, enchanted, book) == null, "An enchantment does not go on twice");
        var smite = only(run(helper, 5, EssenceItem.enchantment(Enchantments.SMITE.identifier(), 1), stack(Items.BOOK, 1)));
        helper.assertValueEqual(level(run(helper, 10, enchanted, smite).getFirst(), enchantment(helper, Enchantments.SMITE)), 1,
                "Conflicting enchantments go on one item");
        helper.assertValueEqual(level(run(helper, 10, stack(Items.STICK, 3), book).getFirst(), sharpness), 5, "Any item can be enchanted");
        var full = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(each -> !each.is(Enchantments.SHARPNESS)).limit(10).forEach(each -> full.set(each, 1));
        var crowded = sword.copy();
        EnchantmentHelper.setEnchantments(crowded, full.toImmutable());
        helper.assertTrue(run(helper, 10, crowded, book) == null, "An item holds ten enchantments");
        var canvas = only(run(helper, 7, EssenceItem.affix(THUNDERSTRUCK, 1), EssenceItem.CANVAS.asStack()));
        helper.assertValueEqual(EssenceItem.affixes(canvas), List.of(THUNDERSTRUCK), "The canvas takes the affix");
        var engraved = run(helper, 11, enchanted, canvas).getFirst();
        helper.assertTrue(AffixHelper.getRarity(engraved).isBound() && !hasThunderstruck(engraved),
                "The sword becomes common, where this epic affix does nothing yet");
        var mythic = engraved.copy();
        AffixHelper.setRarity(mythic, RarityRegistry.getSortedRarities().getLast());
        helper.assertTrue(hasThunderstruck(mythic), "The affix works once the rarity is high enough");
        var raised = only(run(helper, 12, engraved, stack(Apoth.Items.SIGIL_OF_REBIRTH.value(), 1),
                stack(item("apotheosis:timeworn_fabric"), 2)));
        helper.assertTrue(AffixHelper.getRarity(raised).get().sortIndex() > AffixHelper.getRarity(engraved).get().sortIndex(),
                "The rarity rises by one");
        var socketed = only(run(helper, 13, raised, stack(Apoth.Items.SIGIL_OF_SOCKETING.value(), 1)));
        helper.assertTrue(run(helper, 13, stack(Items.COBBLESTONE, 1), stack(Apoth.Items.SIGIL_OF_SOCKETING.value(), 1)) == null,
                "A block gets no socket");
        helper.assertValueEqual(SocketHelper.getSockets(socketed), SocketHelper.getSockets(raised) + 1, "The sword gets a socket");
        var sealed = raised.copy();
        SocketHelper.setSockets(sealed, 8);
        helper.assertTrue(run(helper, 13, sealed, stack(Apoth.Items.SIGIL_OF_SOCKETING.value(), 1)) == null, "Eight sockets are enough");
        helper.assertValueEqual(SocketHelper.getSockets(only(run(helper, 13, sealed, socketed,
                stack(Apoth.Items.SIGIL_OF_SOCKETING.value(), 1)))), SocketHelper.getSockets(socketed) + 1, "The next item is taken instead");
        var gem = Reconstruction.gem("apotheosis:core/brawlers");
        helper.assertTrue(GemItem.getGem(gem).isBound(), "The recipe's gem exists");
        var complete = only(run(helper, 14, socketed, gem));
        helper.assertTrue(SocketHelper.getGems(complete).stream().anyMatch(found -> found.isValid()), "The gem fits the socket");

        // Apart again
        var sigil = stack(Apoth.Items.SIGIL_OF_WITHDRAWAL.value(), 1);
        helper.assertTrue(run(helper, 1, complete, stack(Items.BOOK, 1), EssenceItem.CANVAS.asStack()) == null,
                "Without a Sigil of Withdrawal the sword stays whole");
        var parts = run(helper, 1, complete, stack(Items.BOOK, 1), EssenceItem.CANVAS.asStack(), sigil);
        helper.assertTrue(parts.stream().anyMatch(part -> level(part, sharpness) == 5) &&
                parts.stream().anyMatch(part -> EssenceItem.affixes(part).equals(List.of(THUNDERSTRUCK))) &&
                parts.stream().anyMatch(part -> ItemStack.isSameItemSameComponents(part, gem)),
                "The sword gives back its book, canvas and gem: " + parts);
        var crushed = run(helper, 4, complete);
        helper.assertTrue(crushed.stream().anyMatch(part -> part.is(EssenceItem.ENCHANTMENT.asItem()) && part.getCount() == 16 &&
                Enchantments.SHARPNESS.identifier().equals(EssenceItem.power(part))) &&
                crushed.stream().anyMatch(part -> part.is(EssenceItem.AFFIX.asItem()) &&
                        THUNDERSTRUCK.equals(EssenceItem.power(part))) &&
                crushed.stream().noneMatch(part -> part.getItem() instanceof GemItem),
                "Crushed whole, the sword leaves essences and no gem: " + crushed);
        helper.assertTrue(run(helper, 4, sword) == null, "A plain sword is left alone");

        // Gems
        var cracked = gem.copyWithCount(5);
        GemItem.setPurity(cracked, Purity.CRACKED);
        var better = only(run(helper, 8, cracked, stack(Apoth.Items.GEM_DUST.value(), 64),
                stack(item("apotheosis:mysterious_scrap_metal"), 64)));
        helper.assertTrue(better.getCount() == 2 && GemItem.getPurity(better) == Purity.CHIPPED, "Two pairs of gems get purer");
        helper.assertValueEqual(only(run(helper, 9, cracked)).getCount(), 10, "Five cracked gems make ten dust");
        helper.succeed();
    }

    /** What a mode makes, or null. Every input it takes must be one it was given. */
    private static List<ItemStack> run(GameTestHelper helper, int mode, ItemStack... inputs) {
        GTRecipe recipe = Reconstruction.recipe(mode, List.of(inputs), helper.getLevel().registryAccess());
        if (recipe == null) return null;
        for (var content : recipe.getInputContents(ItemRecipeCapability.CAP)) {
            var ingredient = ItemRecipeCapability.CAP.of(content.content());
            helper.assertTrue(List.of(inputs).stream().anyMatch(input -> ingredient.ingredient().test(input) &&
                    input.getCount() >= ingredient.count()), "Mode " + mode + " takes only what it has: " + ingredient);
        }
        return new ArrayList<>(RecipeHelper.getOutputItems(recipe));
    }

    private static boolean hasThunderstruck(ItemStack stack) {
        return AffixHelper.getAffixes(stack).keySet().stream().anyMatch(affix -> affix.getId().equals(THUNDERSTRUCK));
    }

    private static ItemStack only(List<ItemStack> outputs) {
        if (outputs == null || outputs.size() != 1) throw new IllegalStateException("Expected one output: " + outputs);
        return outputs.getFirst();
    }

    private static int level(ItemStack stack, Holder<Enchantment> enchantment) {
        return EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(enchantment);
    }

    private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static ItemStack stack(ItemLike item, int count) { return new ItemStack(item, count); }

    private static net.minecraft.world.item.Item item(String id) {
        return dev.gtoceum.core.api.recipe.CoreRecipes.modItem(id);
    }
}
