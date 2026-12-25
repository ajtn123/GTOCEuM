// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public final class PlanetScanner implements GTRecipeType.ICustomRecipeLogic {
    public static final String SCAN = "gtoceum_core:planet_scan";

    @Override
    public GTRecipe createCustomRecipe(IRecipeCapabilityHolder holder) {
        if (!(holder instanceof MetaMachine machine) || !(machine.getLevel() instanceof ServerLevel level)) return null;
        for (var handler : holder.getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
            for (Object value : handler.getContents()) {
                if (!(value instanceof ItemStack stack) || stack.isEmpty()) continue;
                for (var body : SpaceBody.values()) {
                    if (body == SpaceBody.EARTH || !stack.is(SpaceTravel.chip(body))) continue;
                    var found = recipe(TeamResearch.get(level), TeamResearch.team(machine.getOwnerUUID()), body);
                    if (found != null) return found;
                }
            }
        }
        return null;
    }

    static GTRecipe recipe(TeamResearch history, UUID team, SpaceBody body) {
        if (team == null || !body.installed() || PlanetDiscovery.unlocked(history, team, body)) return null;
        var recipe = chipRecipe(body);
        var scan = new CompoundTag();
        scan.putString("body", body.name());
        scan.putString("team", team.toString());
        recipe.data.put(SCAN, scan);
        return recipe;
    }

    /** The display has no team, completion payload or entry in the machine lookup. */
    @Override public void buildRepresentativeRecipes() {
        var type = GTRecipeTypes.SCANNER_RECIPES.get();
        for (var body : SpaceBody.values()) {
            if (body != SpaceBody.EARTH && body.installed()) type.addToMainCategory(chipRecipe(body));
        }
    }

    private static GTRecipe chipRecipe(SpaceBody body) {
        return GTRecipeTypes.SCANNER_RECIPES.recipeBuilder(GtoceumCore.id("read_" + body.path()))
                .inputItems(SpaceTravel.chip(body)).outputItems(SpaceTravel.BLANK.get())
                .EUt(120).duration(600).addData("survey_body", body.name()).build();
    }

    public static void finish(TeamResearch history, CompoundTag scan) {
        var body = SpaceBody.valueOf(scan.getStringOr("body", "EARTH"));
        if (body != SpaceBody.EARTH) PlanetDiscovery.unlock(history, UUID.fromString(scan.getStringOr("team", "")), body);
    }
}
