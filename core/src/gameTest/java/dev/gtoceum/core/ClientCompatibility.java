// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.integration.recipeviewer.jei.recipe.GTRecipeJEICategory;
import dev.gtoceum.core.common.recipe.NaniteCategories;
import dev.gtoceum.core.client.SecondaryNames;
import dev.gtoceum.core.integration.jade.SecondaryTitle;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import pageqwq.bilingualtooltips.TranslationHolder;
import snownee.jade.api.JadeIds;
import snownee.jade.impl.Tooltip;
import vazkii.patchouli.client.jei.PatchouliJeiPlugin;
import vazkii.patchouli.common.book.BookRegistry;

/** Exercise the loaded integrations in a real world with a fully initialized JEI runtime. */
final class ClientCompatibility {
    static void check(Minecraft mc) {
        ExternalPacks.client(mc.getResourceManager());
        new me.cominixo.betterf3.modules.LocationModule().update(mc);
        var books = BookRegistry.INSTANCE.books.values();
        int entries = books.stream().mapToInt(book -> book.getContents().entries.size()).sum();
        if (entries == 0 || books.stream().anyMatch(book -> book.advancementsEnabled()
                || book.getContents().entries.values().stream().anyMatch(entry -> !entry.isSecret() && entry.isLocked())))
            throw new AssertionError("Missing or locked Patchouli entries " + entries);

        var table = TranslationHolder.get();
        String dodge = "apothic_attributes.subtitle.dodge";
        if (!net.minecraft.client.resources.language.I18n.exists(dodge) || table.get(dodge) == null)
            throw new AssertionError("Missing Apothic Attributes dodge subtitle");
        var diamond = Component.translatable("item.minecraft.diamond");
        String other = table.get("item.minecraft.diamond");
        var nested = Component.translatableWithFallback("test.gtoceum_core.mineral", "[%1$s]", diamond)
                .append(" • ").append(diamond);
        var expected = "[" + other + "] • " + other;
        if (other == null || !expected.equals(SecondaryNames.translate(nested))
                || !appeng.client.gui.me.search.ExtraNameSearch.matches(nested, other.toLowerCase(java.util.Locale.ROOT)))
            throw new AssertionError("Nested secondary name " + SecondaryNames.translate(nested) + " vs " + expected);
        if (!appeng.client.gui.me.search.ExtraNameSearch.matches(Component.literal("4A §5EV§r能源仓"), "ev能源仓"))
            throw new AssertionError("Color codes hide a name from the terminal's search");
        var tip = new Tooltip();
        tip.add(diamond, JadeIds.CORE_OBJECT_NAME);
        SecondaryTitle.append(tip, null);
        SecondaryTitle.append(tip, null);
        if (tip.size() != 2) throw new AssertionError("Missing or duplicate Jade secondary name " + tip.size());
        var pos = new net.minecraft.core.BlockPos(mc.player.getBlockX(), 201, 52);
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.NORTH, pos, false);
        var machine = snownee.jade.impl.WailaClientRegistration.instance().blockAccessor().hit(hit)
                .blockState(mc.level.getBlockState(pos)).blockEntity(mc.level.getBlockEntity(pos)).build();
        var flattened = new Tooltip();
        flattened.add(Component.literal(net.minecraft.ChatFormatting.stripFormatting(machine.getBlock().getName().getString())),
                JadeIds.CORE_OBJECT_NAME);
        SecondaryTitle.append(flattened, machine);
        if (flattened.size() != 2) throw new AssertionError("Missing flattened machine title translation");
        var renamed = new Tooltip();
        renamed.add(Component.literal("My custom machine"), JadeIds.CORE_OBJECT_NAME);
        SecondaryTitle.append(renamed, machine);
        if (renamed.size() != 1) throw new AssertionError("A renamed machine exposed another title");
        var fluid = new FluidStack(Fluids.WATER, 1000);
        var water = SecondaryNames.translate(fluid.getHoverName());
        if (water == null || fluid.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)
                .stream().noneMatch(line -> line.getString().equals(water)))
            throw new AssertionError("Missing fluid secondary translation " + water);
        GtoceumCore.LOGGER.info("BetterF3, global resources and bilingual Jade and fluid names passed, {} book entries", entries);
    }

    static void nanites(mezz.jei.api.recipe.IRecipeManager manager) {
        var modules = NaniteCategories.modules();
        var center = dev.gtoceum.core.common.data.machines.MultiBlockC.NANITES_INTEGRATED_PROCESSING_CENTER.asItem();
        int total = 0;
        for (int i = 0; i < modules.size(); i++) {
            var category = NaniteCategories.forModule(i + 1);
            var type = GTRecipeJEICategory.TYPES.apply(category);
            var jobs = manager.createRecipeLookup(type).get().toList();
            var catalysts = manager.createCraftingStationLookup(type).getItemStack().map(ItemStack::getItem).toList();
            if (jobs.isEmpty() || jobs.stream().anyMatch(job -> job.recipeCategory != category)
                    || !catalysts.contains(center) || !catalysts.contains(modules.get(i).asItem())
                    || modules.stream().filter(entry -> catalysts.contains(entry.asItem())).count() != 1)
                throw new AssertionError("Invalid module tab " + category.id + " jobs=" + jobs.size() + " " + catalysts);
            total += jobs.size();
        }
        GtoceumCore.LOGGER.info("Three JEI nanite tabs passed with {} jobs", total);
    }

    static void guidebook() {
        try {
            // Exercise the actual shaded client JAR, which is built independently of the core compile classpath.
            var type = Class.forName("com.hollingsworth.arsnouveau.api.documentation.search.Search");
            var results = (java.util.List<?>) type.getMethod("search", String.class).invoke(null, "mana");
            if (results.isEmpty()) throw new AssertionError("Ars guidebook search returned no entries");
            GtoceumCore.LOGGER.info("Ars guidebook search passed with {} results", results.size());
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Ars guidebook search unavailable", failure);
        }
    }

    static void bookKeys(Minecraft mc) {
        var parent = mc.screen;
        for (var code : new int[]{82, 85}) {
            if (!PatchouliJeiPlugin.handleRecipeKeybind(new KeyEvent(code, 0, 0), Items.STICK.getDefaultInstance())
                    || !(mc.screen instanceof IRecipesGui))
                throw new AssertionError("No Patchouli recipe lookup for key " + code);
            mc.screen.onClose();
            if (mc.screen != parent) mc.setScreen(parent);
        }
        GtoceumCore.LOGGER.info("Patchouli JEI recipe and usage shortcuts passed");
    }
}
