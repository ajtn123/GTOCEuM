// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/VoidMinerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use registered dimension veins and a reusable record in the item bus.
package dev.gtoceum.core.common.machine.multiblock.electric.voidseries;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

public class VoidMinerMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    public VoidMinerMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), m -> 1);
        getRecipeLogic().setKeepSubscribing(true);
    }

    protected ServerLevel survey() {
        if (!(getLevel() instanceof ServerLevel level)) return null;
        var record = new ItemStack[]{ItemStack.EMPTY};
        forEachInputItem(stack -> {
            if (stack.is(GTOItems.DIMENSION_DATA.get()) && record[0].isEmpty()) record[0] = stack;
        });
        return DimensionRecords.resolve(level, record[0]);
    }

    protected GTRecipeBuilder job(ServerLevel survey) {
        return dev.gtoceum.core.common.data.GTORecipeTypes.EXTRACTION_JOB.recipeBuilder("void_extraction")
                .duration(20).EUt(GTValues.VA[getTier()])
                .notConsumable(DataComponentIngredient.of(true, DimensionRecords.stack(survey.dimension())));
    }

    @Override public GTRecipe createCustomRecipe() {
        if (getTier() < GTValues.EV) return null;
        var target = survey();
        if (target == null) return null;
        var ores = target.registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .map(holder -> holder.value()).filter(vein -> vein.dimensionFilter().contains(target.dimension()))
                .flatMap(vein -> vein.veinGenerator().getAllEntries().stream())
                .flatMap(entry -> entry.vein().right().stream())
                .map(material -> ChemicalHelper.get(TagPrefix.rawOre, material))
                .filter(stack -> !stack.isEmpty()).toList();
        if (ores.isEmpty()) return null;
        var builder = job(target).inputFluids(GTMaterials.DrillingFluid, 1000);
        var random = getLevel().getRandom();
        for (int i = 0; i < 4; i++) {
            int count = (int) Math.pow(getTier() - 3, random.nextDouble() + 1);
            builder.outputItems(ores.get(random.nextInt(ores.size())).copyWithCount(count));
        }
        return builder.build();
    }
}
