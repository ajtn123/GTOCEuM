// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/common/machine/mana/multiblock/ThePrimordialReconstructor.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Use Apotheosis' current components and registries. Gems have a purity in place of a rarity, with the dust and the
//   materials GTOCore gave the rarity of the same rank. There is no ancient rarity.
// - Every affix and enchantment has an essence, so none is lost or becomes a blank one.
// - Items are taken with exactly their own enchantments, affixes and damage, never another item of the same kind.
// - A gem goes only into equipment it works in. GTOCore put it in regardless, where it did nothing.
// - Sigils, materials, gems, books and canvases are never taken for the equipment to change. Affixes, rarities,
//   sockets and gems go only onto equipment that Apotheosis gives them to.
package dev.gtoceum.core.integration.apotheosis;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.common.item.EssenceItem;
import dev.gtoceum.core.config.GTORules;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.affix.ItemAffixes;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What the Primordial Reconstructor does with Apotheosis equipment in each of its modes. */
public final class Reconstruction {
    private static final int MAX_ESSENCE_LEVEL = 30, MAX_AFFIXES = 3, MAX_BOOKS = 16, MAX_UPGRADES = 16,
            MAX_CRUSHED = 64, MAX_INSERTED = 3;
    /** The dust a gem crushes into, by purity. */
    private static final int[] DUST = {2, 3, 4, 5, 6, 10};

    private Reconstruction() {}

    /** Every affix, for the creative tab. */
    public static Collection<Identifier> affixes() { return AffixRegistry.INSTANCE.getKeys().stream().sorted().toList(); }

    /** A perfect gem, for recipes: they load before the gems do, so it only names the gem. */
    public static ItemStack gem(String id) {
        var stack = new ItemStack(Apoth.Items.GEM.value());
        stack.set(Apoth.Components.GEM, GemRegistry.INSTANCE.holder(Identifier.parse(id)));
        GemItem.setPurity(stack, Purity.PERFECT);
        return stack;
    }

    /** The work of a mode on the inputs, whose equal stacks are merged, or null when there is none. */
    public static @Nullable GTRecipe recipe(int mode, List<ItemStack> inputs, RegistryAccess registries) {
        return switch (mode) {
            case 1, 2, 3, 4 -> disassemble(mode, inputs);
            case 5 -> writeBook(inputs, registries);
            case 6 -> mergeBooks(inputs);
            case 7 -> writeCanvas(inputs);
            case 8 -> upgradeGems(inputs);
            case 9 -> crushGems(inputs);
            case 10 -> enchant(inputs);
            case 11 -> engrave(inputs);
            case 12 -> raiseRarity(inputs);
            case 13 -> addSocket(inputs);
            case 14 -> insertGems(inputs);
            default -> null;
        };
    }

    // Shared parts

    private static SizedIngredient exactly(ItemStack stack, int count) {
        return new SizedIngredient(DataComponentIngredient.of(true, stack), count);
    }

    private static int count(List<ItemStack> inputs, ItemLike item) {
        return inputs.stream().filter(stack -> stack.is(item.asItem()) && stack.isComponentsPatchEmpty())
                .mapToInt(ItemStack::getCount).sum();
    }

    private static boolean isEquipment(ItemStack stack) {
        return !stack.is(Items.BOOK) && !stack.is(Items.ENCHANTED_BOOK) && !stack.is(EssenceItem.CANVAS.asItem()) &&
                !(stack.getItem() instanceof EssenceItem) && !(stack.getItem() instanceof GemItem) &&
                !stack.is(Apoth.Items.GEM_DUST.value()) && !stack.is(Apoth.Items.SIGIL_OF_SOCKETING.value()) &&
                !stack.is(Apoth.Items.SIGIL_OF_WITHDRAWAL.value()) && !stack.is(Apoth.Items.SIGIL_OF_REBIRTH.value()) &&
                !RarityRegistry.isMaterial(stack.getItem());
    }

    private static @Nullable ItemStack equipment(List<ItemStack> inputs) {
        return inputs.stream().filter(Reconstruction::isEquipment).findFirst().map(stack -> stack.copyWithCount(1)).orElse(null);
    }

    /** The first item that Apotheosis gives affixes and sockets to, so that no sigil goes to waste on a block. */
    private static @Nullable ItemStack affixable(List<ItemStack> inputs) {
        return equipment(inputs.stream().filter(stack -> !LootCategory.forItem(stack).isNone()).toList());
    }

    /** The item's rarity. An item without one becomes common. */
    private static @Nullable LootRarity ensureRarity(ItemStack stack) {
        var rarity = AffixHelper.getRarity(stack);
        if (rarity.isBound()) return rarity.get();
        var rarities = RarityRegistry.getSortedRarities();
        if (rarities.isEmpty()) return null;
        AffixHelper.setRarity(stack, rarities.getFirst());
        return rarities.getFirst();
    }

    private static int essenceLevels() { return Math.min(GTORules.RECONSTRUCTOR_ENCHANTMENT_LEVELS.get(), MAX_ESSENCE_LEVEL); }

    private static int essences(int level) { return level <= 0 ? 0 : 1 << Math.min(level, essenceLevels()) - 1; }

    // Modes 1 to 4

    private static @Nullable GTRecipe disassemble(int mode, List<ItemStack> inputs) {
        boolean crushEnchantments = mode == 2 || mode == 4, crushAffixes = mode == 3 || mode == 4;
        var builder = GTRecipeBuilder.ofRaw().duration(20);
        var supplies = new HashMap<Item, Integer>();
        for (ItemLike item : List.of(Items.BOOK, EssenceItem.CANVAS, Apoth.Items.SIGIL_OF_WITHDRAWAL.value()))
            supplies.put(item.asItem(), count(inputs, item));
        boolean found = false;
        for (var input : inputs) {
            if (crushEnchantments && input.is(Items.ENCHANTED_BOOK)) {
                var essences = enchantmentEssences(input);
                if (essences.isEmpty()) continue;
                builder.inputItems(exactly(input, 1));
                essences.forEach(builder::outputItems);
                builder.outputItems(Items.BOOK);
                found = true;
            } else if (crushAffixes && input.is(EssenceItem.CANVAS.asItem())) {
                var affixes = EssenceItem.affixes(input);
                if (affixes.isEmpty()) continue;
                builder.inputItems(exactly(input, 1));
                affixes.forEach(affix -> builder.outputItems(EssenceItem.affix(affix, 1)));
                builder.outputItems(EssenceItem.CANVAS.asStack());
                found = true;
            } else if (isEquipment(input) && takeApart(input, mode, supplies, builder)) {
                found = true;
            }
        }
        return found ? builder.build() : null;
    }

    private static List<ItemStack> enchantmentEssences(ItemStack stack) {
        var essences = new ArrayList<ItemStack>();
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            var key = entry.getKey().unwrapKey();
            int count = essences(entry.getIntValue());
            if (key.isPresent() && count > 0) essences.add(EssenceItem.enchantment(key.get().identifier(), count));
        }
        return essences;
    }

    private static boolean takeApart(ItemStack input, int mode, Map<Item, Integer> supplies, GTRecipeBuilder builder) {
        var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(input);
        // Affixes that the rarity is too low for come out too. AffixHelper hides them.
        var affixes = input.getOrDefault(Apoth.Components.AFFIXES, ItemAffixes.EMPTY).keySet().stream()
                .filter(affix -> affix.isBound()).map(affix -> affix.getId()).sorted().toList();
        var rarity = AffixHelper.getRarity(input);
        var gems = new ArrayList<>(SocketHelper.getGems(input).stream().filter(GemInstance::isValid)
                .map(gem -> gem.gemStack().copyWithCount(1)).toList());
        if (enchantments.isEmpty() && affixes.isEmpty() && !rarity.isBound() && SocketHelper.getSockets(input) == 0) {
            // The fourth mode also destroys damaged items that have nothing to give.
            if (mode != 4 || !input.isDamaged()) return false;
            builder.inputItems(exactly(input, input.getCount()));
            return true;
        }
        boolean crushEnchantments = mode == 2 || mode == 4, crushAffixes = mode == 3 || mode == 4;
        var needed = new ArrayList<Item>();
        if (!enchantments.isEmpty() && !crushEnchantments) needed.add(Items.BOOK);
        if (!affixes.isEmpty() && !crushAffixes) needed.add(EssenceItem.CANVAS.asItem());
        var sigil = Apoth.Items.SIGIL_OF_WITHDRAWAL.value().asItem();
        if (!gems.isEmpty()) {
            // Without a sigil the fourth mode destroys the gems. The others leave the item alone.
            if (mode == 4 && supplies.get(sigil) == 0) gems.clear();
            else needed.add(sigil);
        }
        if (needed.stream().anyMatch(item -> supplies.get(item) == 0)) return false;
        if (mode != 4 && enchantments.isEmpty() && affixes.isEmpty() && gems.isEmpty() && !rarity.isBound()) return false;

        for (var item : needed) {
            supplies.merge(item, -1, Integer::sum);
            builder.inputItems(exactly(item.getDefaultInstance(), 1));
        }
        builder.inputItems(exactly(input, 1));
        if (!enchantments.isEmpty()) {
            if (crushEnchantments) enchantmentEssences(input).forEach(builder::outputItems);
            else builder.outputItems(book(enchantments));
        }
        if (!affixes.isEmpty()) {
            if (crushAffixes) affixes.forEach(affix -> builder.outputItems(EssenceItem.affix(affix, 1)));
            else builder.outputItems(EssenceItem.canvas(affixes));
        }
        gems.forEach(builder::outputItems);
        if (rarity.isBound()) builder.outputItems(rarity.get().getMaterial(), 2);
        return true;
    }

    // Modes 5 to 7

    private static ItemStack book(ItemEnchantments enchantments) {
        var book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.setEnchantments(book, enchantments);
        return book;
    }

    private static @Nullable GTRecipe writeBook(List<ItemStack> inputs, RegistryAccess registries) {
        for (var essence : inputs) {
            var power = essence.is(EssenceItem.ENCHANTMENT.asItem()) ? EssenceItem.power(essence) : null;
            if (power == null) continue;
            var enchantment = registries.lookupOrThrow(Registries.ENCHANTMENT)
                    .get(ResourceKey.create(Registries.ENCHANTMENT, power));
            if (enchantment.isEmpty()) continue;
            // An enchantment without levels of its own gets no more from a book, but it can still be merged.
            int max = enchantment.get().value().getMaxLevel() <= 1 ? 1 : essenceLevels();
            int level = Math.min(32 - Integer.numberOfLeadingZeros(essence.getCount()), max);
            var written = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            written.set(enchantment.get(), level);
            return GTRecipeBuilder.ofRaw().inputItems(exactly(Items.BOOK.getDefaultInstance(), 1))
                    .inputItems(exactly(essence, essences(level)))
                    .outputItems(book(written.toImmutable())).duration(20).MANAt(256).build();
        }
        return null;
    }

    private static @Nullable GTRecipe mergeBooks(List<ItemStack> inputs) {
        var builder = GTRecipeBuilder.ofRaw().duration(20).MANAt(512);
        // Books of each enchantment by level
        var levels = new LinkedHashMap<Holder<Enchantment>, TreeMap<Integer, Integer>>();
        int books = 0;
        for (var input : inputs) {
            if (books == MAX_BOOKS || !input.is(Items.ENCHANTED_BOOK)) continue;
            var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(input);
            if (enchantments.isEmpty()) continue;
            int count = Math.min(input.getCount(), MAX_BOOKS - books);
            books += count;
            builder.inputItems(exactly(input, count));
            for (var entry : enchantments.entrySet())
                levels.computeIfAbsent(entry.getKey(), key -> new TreeMap<>()).merge(entry.getIntValue(), count, Integer::sum);
        }
        if (books < 2) return null;
        // Two of a level make one of the next. Each output book holds one level of each enchantment.
        var outputs = new ArrayList<ItemEnchantments.Mutable>();
        boolean changed = false;
        for (var entry : levels.entrySet()) {
            int max = GTORules.RECONSTRUCTOR_ENCHANTMENT_LEVELS.get(), next = 0;
            var counts = entry.getValue();
            for (int level = counts.firstKey(); level < max; level++) {
                int pairs = counts.getOrDefault(level, 0) / 2;
                if (pairs == 0) continue;
                counts.merge(level, -2 * pairs, Integer::sum);
                counts.merge(level + 1, pairs, Integer::sum);
                changed = true;
            }
            for (var count : counts.descendingMap().entrySet()) for (int i = 0; i < count.getValue(); i++) {
                if (next == outputs.size()) outputs.add(new ItemEnchantments.Mutable(ItemEnchantments.EMPTY));
                outputs.get(next++).set(entry.getKey(), count.getKey());
            }
        }
        // Books that only come out as they went in would run forever.
        if (!changed && outputs.size() >= books) return null;
        outputs.forEach(output -> builder.outputItems(book(output.toImmutable())));
        if (outputs.size() < books) builder.outputItems(Items.BOOK, books - outputs.size());
        else if (outputs.size() > books) builder.inputItems(exactly(Items.BOOK.getDefaultInstance(), outputs.size() - books));
        return builder.build();
    }

    private static @Nullable GTRecipe writeCanvas(List<ItemStack> inputs) {
        var essences = inputs.stream().filter(stack -> stack.is(EssenceItem.AFFIX.asItem()) && EssenceItem.power(stack) != null)
                .limit(MAX_AFFIXES).toList();
        if (essences.isEmpty()) return null;
        var builder = GTRecipeBuilder.ofRaw().duration(20).MANAt(512).inputItems(exactly(EssenceItem.CANVAS.asStack(), 1));
        essences.forEach(essence -> builder.inputItems(exactly(essence, 1)));
        return builder.outputItems(EssenceItem.canvas(essences.stream().map(EssenceItem::power).toList())).build();
    }

    // Modes 8 and 9

    private static boolean isGem(ItemStack stack) {
        return stack.getItem() instanceof GemItem && GemItem.getGem(stack).isBound();
    }

    private static @Nullable GTRecipe upgradeGems(List<ItemStack> inputs) {
        var builder = GTRecipeBuilder.ofRaw().duration(20);
        var rarities = RarityRegistry.getSortedRarities();
        var supplies = new HashMap<Item, Integer>();
        int left = MAX_UPGRADES;
        for (var input : inputs) {
            if (!isGem(input) || GemItem.getPurity(input) == Purity.PERFECT) continue;
            int rank = GemItem.getPurity(input).ordinal();
            if (rank >= rarities.size()) continue;
            var material = rarities.get(rank).getMaterial();
            var dust = Apoth.Items.GEM_DUST.value().asItem();
            int dustCost = 2 * rank + 1;
            // Only as many as the materials allow, so that one kind of gem never holds up another.
            int made = Math.min(Math.min(input.getCount() / 2, left), Math.min(
                    supplies.computeIfAbsent(material, item -> count(inputs, item)) / 3,
                    supplies.computeIfAbsent(dust, item -> count(inputs, item)) / dustCost));
            if (made == 0) continue;
            supplies.merge(material, -3 * made, Integer::sum);
            supplies.merge(dust, -dustCost * made, Integer::sum);
            var output = input.copyWithCount(made);
            GemItem.setPurity(output, GemItem.getPurity(input).next());
            builder.inputItems(exactly(input, 2 * made)).inputItems(exactly(material.getDefaultInstance(), 3 * made))
                    .inputItems(exactly(dust.getDefaultInstance(), dustCost * made)).outputItems(output);
            left -= made;
        }
        return left == MAX_UPGRADES ? null : builder.build();
    }

    private static @Nullable GTRecipe crushGems(List<ItemStack> inputs) {
        var builder = GTRecipeBuilder.ofRaw().duration(10);
        int left = MAX_CRUSHED, dust = 0;
        for (var input : inputs) {
            if (left == 0 || !isGem(input)) continue;
            int count = Math.min(input.getCount(), left);
            builder.inputItems(exactly(input, count));
            dust += count * DUST[GemItem.getPurity(input).ordinal()];
            left -= count;
        }
        return dust == 0 ? null : builder.outputItems(Apoth.Items.GEM_DUST.value(), dust).build();
    }

    // Modes 10 to 14

    private static GTRecipeBuilder change(ItemStack before, ItemStack after) {
        return GTRecipeBuilder.ofRaw().duration(5).MANAt(512).inputItems(exactly(before, 1)).outputItems(after);
    }

    /** Enchants an item with a book, whether or not the enchantments suit the item and each other. */
    private static @Nullable GTRecipe enchant(List<ItemStack> inputs) {
        var before = equipment(inputs);
        var book = inputs.stream().filter(stack -> stack.is(Items.ENCHANTED_BOOK) &&
                !EnchantmentHelper.getEnchantmentsForCrafting(stack).isEmpty()).findFirst();
        if (before == null || book.isEmpty()) return null;
        var enchantments = new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(before));
        boolean changed = false;
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(book.get()).entrySet()) {
            var enchantment = entry.getKey();
            int current = enchantments.getLevel(enchantment);
            int level = Math.min(entry.getIntValue(), GTORules.RECONSTRUCTOR_ENCHANTMENT_LEVELS.get());
            if (current == 0 && enchantments.keySet().size() >= GTORules.RECONSTRUCTOR_ENCHANTMENTS.get()) continue;
            if (level <= current) continue;
            enchantments.set(enchantment, level);
            changed = true;
        }
        if (!changed) return null;
        var after = before.copy();
        EnchantmentHelper.setEnchantments(after, enchantments.toImmutable());
        return change(before, after).inputItems(exactly(book.get(), 1)).outputItems(Items.BOOK).build();
    }

    private static @Nullable GTRecipe engrave(List<ItemStack> inputs) {
        var before = affixable(inputs);
        var canvas = inputs.stream().filter(stack -> !EssenceItem.affixes(stack).isEmpty()).findFirst();
        if (before == null || canvas.isEmpty()) return null;
        var after = before.copy();
        if (ensureRarity(after) == null) return null;
        var affixes = after.getOrDefault(Apoth.Components.AFFIXES, ItemAffixes.EMPTY).toBuilder();
        boolean changed = false;
        for (var id : EssenceItem.affixes(canvas.get())) {
            var affix = AffixRegistry.INSTANCE.holder(id);
            if (!affix.isBound() || affixes.size() >= MAX_AFFIXES || affixes.keySet().contains(affix)) continue;
            affixes.put(affix, 1);
            changed = true;
        }
        if (!changed) return null;
        AffixHelper.setAffixes(after, affixes.build());
        return change(before, after).inputItems(exactly(canvas.get(), 1)).outputItems(EssenceItem.CANVAS.asStack()).build();
    }

    private static @Nullable GTRecipe raiseRarity(List<ItemStack> inputs) {
        var before = affixable(inputs);
        if (before == null) return null;
        var after = before.copy();
        var rarity = ensureRarity(after);
        var rarities = RarityRegistry.getSortedRarities();
        int next = rarities.indexOf(rarity) + 1;
        if (next < 1 || next >= rarities.size()) return null;
        AffixHelper.setRarity(after, rarities.get(next));
        return change(before, after).inputItems(exactly(rarities.get(next).getMaterial().getDefaultInstance(), 2))
                .inputItems(exactly(Apoth.Items.SIGIL_OF_REBIRTH.value().asItem().getDefaultInstance(), 1)).build();
    }

    private static @Nullable GTRecipe addSocket(List<ItemStack> inputs) {
        var before = affixable(inputs.stream()
                .filter(stack -> SocketHelper.getSockets(stack) < GTORules.RECONSTRUCTOR_SOCKETS.get()).toList());
        if (before == null) return null;
        var after = before.copy();
        if (ensureRarity(after) == null) return null;
        SocketHelper.setSockets(after, SocketHelper.getSockets(before) + 1);
        return change(before, after)
                .inputItems(exactly(Apoth.Items.SIGIL_OF_SOCKETING.value().asItem().getDefaultInstance(), 1)).build();
    }

    private static @Nullable GTRecipe insertGems(List<ItemStack> inputs) {
        var before = affixable(inputs);
        if (before == null) return null;
        var after = before.copy();
        ensureRarity(after);
        var used = new LinkedHashMap<ItemStack, Integer>();
        int left = MAX_INSERTED;
        for (var gem : inputs) {
            if (!isGem(gem)) continue;
            for (int i = 0; i < gem.getCount() && left > 0 && SocketHelper.canSocketGemInItem(after, gem); i++) {
                after = SocketHelper.socketGemInItem(after, gem.copyWithCount(1));
                used.merge(gem, 1, Integer::sum);
                left--;
            }
        }
        if (used.isEmpty()) return null;
        var builder = change(before, after);
        used.forEach((gem, count) -> builder.inputItems(exactly(gem, count)));
        return builder.build();
    }
}
