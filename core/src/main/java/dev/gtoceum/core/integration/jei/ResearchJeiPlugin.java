// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.jei;

import appeng.menu.me.items.PatternEncodingTermMenu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.integration.recipeviewer.CategoryIcon;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.item.EssenceItem;
import dev.gtoceum.core.common.recipe.NaniteCategories;
import dev.gtoceum.core.common.recipe.RecipeMark;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.placement.VerticalAlignment;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

@JeiPlugin
public final class ResearchJeiPlugin implements IModPlugin {
    public static final RecipeType<ResearchGuide> TYPE = new RecipeType<>(GtoceumCore.id("research"), ResearchGuide.class);

    @Override public Identifier getPluginUid() { return TYPE.getUid(); }

    @Override public void registerCategories(IRecipeCategoryRegistration registry) {
        // Item components are bound by the time JEI starts. Common setup is too early for machine stacks.
        var modules = NaniteCategories.modules();
        for (int i = 0; i < modules.size(); i++)
            NaniteCategories.forModule(i + 1).setIcon(new CategoryIcon(modules.get(i).asStack()));
        var gui = registry.getJeiHelpers().getGuiHelper();
        var icon = gui.createDrawableItemStack(ExResearchMachines.DATA_CENTER.asStack());
        var sample = gui.drawableBuilder(RecipeMark.SAMPLE.location, 0, 0, 18, 18).setTextureSize(18, 18).build();
        var carrier = gui.drawableBuilder(RecipeMark.CARRIER.location, 0, 0, 18, 18).setTextureSize(18, 18).build();
        registry.addRecipeCategories(new Category(icon, sample, carrier));
    }

    @Override public void registerItemSubtypes(ISubtypeRegistration registry) {
        // One essence item holds every affix or enchantment.
        var power = new ISubtypeInterpreter<ItemStack>() {
            @Override public Object getSubtypeData(ItemStack stack, UidContext context) { return EssenceItem.power(stack); }
        };
        registry.registerSubtypeInterpreter(EssenceItem.AFFIX.get(), power);
        registry.registerSubtypeInterpreter(EssenceItem.ENCHANTMENT.get(), power);
    }

    @Override public void registerRecipes(IRecipeRegistration registry) {
        registry.addRecipes(TYPE, ResearchGuide.collect());
        registry.addItemStackInfo(GTOItems.SPACETIME_CATALYST.asStack(), text("spacetime_power"));
        registry.addItemStackInfo(GTOItems.ETERNITY_CATALYST.asStack(), text("eternity_power"));
        registry.addItemStackInfo(GTOItems.INFINITY_SINGULARITY.asStack(), text("singularity_power"));
        var metals = List.of(GTOMaterials.Hypogen, GTOMaterials.ChaosInfinityAlloy, GTOMaterials.Eternity,
                GTOMaterials.HexaphaseCopper, GTOMaterials.Shirabon);
        registry.addItemStackInfo(metals.stream().map(m -> ChemicalHelper.get(TagPrefix.ingotHot, m)).toList(),
                text("hot_ingot_power"));
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registry) {
        registry.addRecipeCatalyst(ExResearchMachines.DATA_CENTER.asStack(), TYPE);
        registry.addRecipeCatalyst(ExResearchMachines.PRIMORDIAL_SCANNING_STATION.asStack(), TYPE);
    }

    @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration registry) {
        registry.addRecipeTransferHandler(new GuideOnly(registry.getTransferHelper()), TYPE);
    }

    /** Override AE2's universal processing transfer. A scan unlocks a recipe, it never produces that item. */
    private record GuideOnly(IRecipeTransferHandlerHelper helper)
            implements IRecipeTransferHandler<PatternEncodingTermMenu, ResearchGuide> {
        @Override public Class<PatternEncodingTermMenu> getContainerClass() { return PatternEncodingTermMenu.class; }
        @Override public Optional<MenuType<PatternEncodingTermMenu>> getMenuType() { return Optional.of(PatternEncodingTermMenu.TYPE); }
        @Override public RecipeType<ResearchGuide> getRecipeType() { return TYPE; }
        @Override public IRecipeTransferError transferRecipe(PatternEncodingTermMenu menu, ResearchGuide page,
                IRecipeSlotsView slots, Player player, boolean max, boolean transfer) {
            return helper.createInternalError();
        }
    }

    private static Component text(String name, Object... args) {
        return Component.translatable("gtoceum_core.jei." + name, args);
    }

    private record Category(IDrawable icon, IDrawable sample, IDrawable carrier) implements IRecipeCategory<ResearchGuide> {
        @Override public RecipeType<ResearchGuide> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return text("research"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 172; }
        @Override public int getHeight() { return 110; }
        @Override public Identifier getIdentifier(ResearchGuide page) {
            return GtoceumCore.id("research/" + page.node.getSerializedName());
        }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, ResearchGuide page, IFocusGroup focuses) {
            if (page.hasSample()) {
                var input = layout.addInputSlot(4, 33).setStandardSlotBackground();
                if (!page.samples.isEmpty()) input.addItemStacks(page.samples);
                if (!page.liquids.isEmpty()) input.addIngredients(NeoForgeTypes.FLUID_STACK, page.liquids);
                input.addRichTooltipCallback((slot, tip) -> tip.add(text("discount")));
            }
            if (page.recordsTemplates) {
                layout.addSlot(RecipeIngredientRole.CRAFTING_STATION, 64, 33).setStandardSlotBackground()
                        .addItemStack(ResearchTemplate.carrier(page.node))
                        .addRichTooltipCallback((slot, tip) -> tip.add(text("record")));
            }
            if (page.hasProducts()) {
                var output = layout.addOutputSlot(125, 33).setStandardSlotBackground();
                if (!page.products.isEmpty()) output.addItemStacks(page.products);
                if (!page.fluids.isEmpty()) output.addIngredients(NeoForgeTypes.FLUID_STACK, page.fluids);
                output.addRichTooltipCallback((slot, tip) -> tip.add(text("gated")));
            }
        }

        @Override public void createRecipeExtras(IRecipeExtrasBuilder extras, ResearchGuide page, IFocusGroup focuses) {
            var node = page.node;
            var details = new ArrayList<Component>();
            details.add(node.title());
            for (var parent : node.prerequisites()) details.add(Component.translatable("gtoceum_core.tree.parent", parent.title()));
            node.requirements().values().forEach((tag, points) -> details.add(tag.describe(points)));
            details.add(Component.translatable("gtoceum_core.tree.scan", node.scanName()));
            details.add(Component.translatable("gtoceum_core.tree.work", formatNumbers(node.requiredWork(false)),
                    formatNumbers(node.requiredWork(true))));
            // Long titles take two lines
            extras.addText(node.title(), 166, 20).setLineSpacing(1).setTextAlignment(VerticalAlignment.CENTER)
                    .setPosition(3, 2).setTooltip(details);
            if (page.hasSample()) {
                extras.addText(text("scan"), 57, 10).setPosition(3, 22).setTooltip(node.scanName());
                extras.addDrawableWidget(sample).setPosition(24, 32).setTooltip(text("discount"));
            }
            if (page.recordsTemplates) {
                extras.addText(text("carrier"), 56, 10).setPosition(63, 22);
                extras.addDrawableWidget(carrier).setPosition(84, 32).setTooltip(text("record"));
            }
            if (page.hasProducts()) extras.addText(text("unlocks"), 48, 10).setPosition(123, 22);
            extras.addText(text("work", formatNumbers(node.requiredWork(false))), 166, 10)
                    .setPosition(3, 54).setTooltip(details);
            extras.addText(text("scanned", formatNumbers(node.requiredWork(true))), 166, 10)
                    .setPosition(3, 64).setTooltip(details);
            extras.addText(text("needs", node.prerequisites().size(), node.requirements().values().size()), 166, 10)
                    .setPosition(3, 74).setTooltip(details);
            extras.addButton(166, 20, () -> {
                var player = Minecraft.getInstance().player;
                if (player != null) player.connection.sendCommand("gto_research tree " + node.getSerializedName());
            }).setPosition(3, 87).setMessage(text("tree")).setTooltip(details);
        }
    }
}
