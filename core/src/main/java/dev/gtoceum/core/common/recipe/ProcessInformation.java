// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.screen.RichTooltip;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.space.PlanetDiscovery;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceTravel;
import dev.gtoceum.core.common.chemistry.ChamberInformation;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.mana.CelestialLight;
import dev.gtoceum.core.common.machine.mana.ResonanceFlowerMachine;
import dev.gtoceum.core.common.machine.multiblock.part.BallHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SpoolHatchPartMachine;
import net.minecraft.nbt.NumericTag;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;

import static dev.gtoceum.core.common.data.GTORecipeDataKeys.*;

/** Add the controller's own recipe metadata to the GT viewer without altering its transferable ingredients. */
public final class ProcessInformation {
    private ProcessInformation() {}

    private static final List<String> PARAMETERS = List.of(POWER_MODULE_TIER, COMPONENT_ASSEMBLY_CASING_TIER,
            STELLAR_CONTAINMENT_TIER, HERMETIC_CASING_TIER, GLASS_TIER, MACHINE_CASING_TIER, NANO_FORGE_TIER,
            FILTER_CASING, GRINDBALL, SPOOL, MODULE, DATA_TESTING_CAPACITY, RADIOACTIVITY, RADIOACTIVITY_END,
            FR_HEAT, NEUTRON_FLUX, NEUTRON_FLUX_CHANGE, HEAT, EV_MIN, EV_MAX, EVT,
            RAY_INTENSITY, RAY_WAVELENGTH, RAY_POLARIZATION, CONVERTED_ENERGY);

    static void init() {
        GTRegistries.RECIPE_CATEGORIES.stream().map(category -> category.getRecipeType()).distinct()
                .forEach(type -> {
                    RecipeMark.install(type);
                    if (type == GTORecipeTypes.CHEMICAL_RECIPES.get() || type == GTORecipeTypes.LARGE_CHEMICAL_RECIPES.get()) {
                        type.getUiLayout().getRecipeUIModifiers().add((recipe, widget) -> {
                            var settings = ChamberInformation.guide(recipe);
                            if (settings.isEmpty()) return;
                            var tip = new RichTooltip();
                            for (var line : settings) tip.addLine(Text.comp(line));
                            widget.textComponents.child(Text.of(settings.getFirst()).asWidget().tooltip(tip));
                        });
                        return;
                    }
                    if (!type.id.getNamespace().equals(GtoceumCore.ID) && type != GTORecipeTypes.SCANNER_RECIPES.get()) return;
                    type.getUiLayout().getRecipeUIModifiers().add((recipe, widget) -> {
                        var details = lines(recipe, true);
                        if (details.isEmpty()) return;
                        var tip = new RichTooltip();
                        for (var line : details) tip.addLine(Text.comp(line));
                        var summary = details.size() == 1 ? details.getFirst() : label("parameters", details.size());
                        widget.textComponents.child(Text.of(summary).asWidget().tooltip(tip));
                    });
                });
    }

    public static List<Component> lines(GTRecipe recipe) {
        return lines(recipe, false);
    }

    private static List<Component> lines(GTRecipe recipe, boolean withPanels) {
        var lines = new ArrayList<Component>();
        if (recipe.data.contains("survey_body") && ModList.get().isLoaded("stellaris"))
            survey(recipe, lines);
        if (recipe.recipeType == GTORecipeTypes.DRILLING_MODULE_RECIPES.get() ||
                recipe.recipeType == GTORecipeTypes.MINER_MODULE_RECIPES.get()) {
            if (recipe.data.contains(TIER)) lines.add(label("drone", TierCasings.mark(recipe.data.getIntOr(TIER, 0))));
            if (recipe.recipeType == GTORecipeTypes.MINER_MODULE_RECIPES.get())
                lines.add(Component.translatable("gtoceum_core.space.mining_limit"));
        }
        if (!withPanels || recipe.recipeType != GTORecipeTypes.ELEMENTAL_RESONANCE.get()) {
            var resonance = ResonanceFlowerMachine.describe(recipe);
            if (resonance != null) lines.add(resonance);
        }
        for (var kind : CelestialLight.KINDS) light(recipe, kind, lines);
        light(recipe, CelestialLight.ANY, lines);
        for (var key : PARAMETERS) {
            if (!(recipe.data.get(key) instanceof NumericTag value)) continue;
            if (withPanels && key.equals(SPOOL) && recipe.recipeType == GTORecipeTypes.DRAWING_RECIPES.get()) continue;
            if (withPanels && key.equals(CONVERTED_ENERGY) && RecipeDetails.hasChargeData(recipe)) continue;
            if (key.equals(MODULE) && value.intValue() >= 1 && value.intValue() <= NaniteCategories.modules().size())
                lines.add(NaniteCategories.forModule(value.intValue()).getName());
            else lines.add(label(key, value(key, value.box())));
        }
        return lines;
    }

    /** The machines match the spool and the grinding ball exactly, so the page names the item instead of its tier. */
    private static Object value(String key, Number value) {
        return switch (key) {
            case SPOOL -> SpoolHatchPartMachine.spool(value.intValue()).getHoverName();
            case GRINDBALL -> BallHatchPartMachine.grindBall(value.intValue()).getHoverName();
            case RAY_POLARIZATION -> FormattingUtil.formatNumbers(Math.toDegrees(value.doubleValue()));
            default -> TierCasings.tierName(key, value);
        };
    }

    private static void light(GTRecipe recipe, String kind, List<Component> lines) {
        int cost = recipe.data.getIntOr(kind, 0);
        if (cost > 0) lines.add(Component.translatable("gtoceum_core.machine.celestial_condenser.held." + kind,
                FormattingUtil.formatNumbers(cost)));
    }

    private static void survey(GTRecipe recipe, List<Component> lines) {
        String name = recipe.data.getStringOr("survey_body", "");
        for (var body : SpaceBody.values()) {
            if (!body.name().equals(name) || body == SpaceBody.EARTH) continue;
            var destination = Component.translatable(body.translationKey());
            if (recipe.recipeType == GTORecipeTypes.SCANNER_RECIPES.get()) {
                lines.add(label("discovery", destination, FormattingUtil.formatNumbers(PlanetDiscovery.points(body))));
                lines.add(label("once"));
            } else {
                lines.add(label("survey", destination, body.tier()));
                lines.add(label("reader"));
            }
            var module = SpaceTravel.requiredModule(body);
            if (module != null) lines.add(label("travel", module.asItem().getDefaultInstance().getHoverName()));
            return;
        }
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gtoceum_core.jei." + key, args);
    }
}
