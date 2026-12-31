// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/research/computer/ExResearchComputationPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech Modern HPCA grids, matching active coolers and progressive assembly recipes.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.hpca.HPCAComponentPartMachine;
import com.gregtechceu.gtceu.common.machine.trait.hpca.HPCAComputationProviderTrait;
import com.gregtechceu.gtceu.common.machine.trait.hpca.HPCAComponentTrait;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.common.machine.trait.hpca.HPCACoolantProviderTrait;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.world.level.ItemLike;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.machine;

public final class OrbitalComputing {
    private OrbitalComputing() {}
    public static void init() {}

    public record Pair(MachineEntry<MachineDefinition> processor, MachineEntry<MachineDefinition> cooler) {}

    public static final Pair NICH = register("nich", LuV, UV, 64, 16);
    public static final Pair GWCA = register("gwca", UV, UEV, 1024, 64);
    public static final Pair STELLAR = register("stellar", UEV, OpV, 16384, 512);

    public static HPCAComponentPartMachine empty(BlockEntityCreationInfo info) {
        return new HPCAComponentPartMachine(info, true, GTGuiTextures.HPCA_EMPTY_COMPONENT,
                GTGuiTextures.HPCA_EMPTY_COMPONENT, new HPCAComponentTrait(0, 0, false, false));
    }

    public static HPCAComponentPartMachine bridge(BlockEntityCreationInfo info) {
        return new HPCAComponentPartMachine(info, true, GTGuiTextures.HPCA_BRIDGE_COMPONENT,
                GTGuiTextures.HPCA_BRIDGE_COMPONENT, new HPCAComponentTrait(VA[UHV], VA[UHV], false, true));
    }

    private static Pair register(String name, int standby, int peak, int cwu, int fluid) {
        int cooling = cwu / 4;
        var processor = machine(name + "_computing_components", null, info ->
                new HPCAComponentPartMachine(info, true, GTGuiTextures.HPCA_ADVANCED_COMPUTATION_COMPONENT,
                        GTGuiTextures.HPCA_DAMAGED_ADVANCED_COMPUTATION_COMPONENT,
                        new HPCAComputationProviderTrait(VA[standby], VA[peak], true, false, cwu, cooling)))
                .tier(peak).allRotation().abilities(PartAbility.HPCA_COMPONENT).notAllowSharedTooltips()
                .tooltipsKey("gtoceum_core.space.processor", formatNumbers(cwu), formatNumbers(VA[standby]),
                        formatNumbers(VA[peak]), formatNumbers(cooling)).register();
        var cooler = machine(name + "_cooling_components", null, info ->
                new HPCAComponentPartMachine(info, true, GTGuiTextures.HPCA_ACTIVE_COOLER_COMPONENT,
                        GTGuiTextures.HPCA_ACTIVE_COOLER_COMPONENT,
                        new HPCACoolantProviderTrait(VA[standby], VA[standby], false, false, cooling, fluid, true)))
                .tier(standby).allRotation().abilities(PartAbility.HPCA_COMPONENT).notAllowSharedTooltips()
                .tooltipsKey("gtoceum_core.space.cooler", formatNumbers(cooling), formatNumbers(fluid),
                        formatNumbers(VA[standby])).register();
        return new Pair(processor, cooler);
    }

    public static void recipes() {
        var base = new Pair(GTResearchMachines.HPCA_ADVANCED_COMPUTATION_COMPONENT,
                GTResearchMachines.HPCA_ACTIVE_COOLER_COMPONENT);
        upgrade(base, NICH, GTItems.FIELD_GENERATOR_UV.asItem(), GTItems.ELECTRIC_PUMP_UV.asItem(), UV);
        upgrade(NICH, GWCA, GTItems.FIELD_GENERATOR_UHV.asItem(), GTItems.ELECTRIC_PUMP_UHV.asItem(), UHV);
        upgrade(GWCA, STELLAR, GTItems.FIELD_GENERATOR_UIV.asItem(), GTItems.ELECTRIC_PUMP_UIV.asItem(), UIV);
    }

    private static void upgrade(Pair from, Pair to, ItemLike field, ItemLike pump, int tier) {
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id(to.processor.getId().getPath()))
                .inputItems(from.processor.asItem(), 4).inputItems(field, 2).inputItems(GTItems.TOOL_DATA_MODULE, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 2304).duration(1200).EUt(VA[tier])
                .outputItems(to.processor.asItem()).save(CoreRecipes.output());
        GTORecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id(to.cooler.getId().getPath()))
                .inputItems(from.cooler.asItem(), 4).inputItems(pump, 4)
                .inputFluids(GTMaterials.PCBCoolant, 8000).duration(600).EUt(VA[tier])
                .outputItems(to.cooler.asItem()).save(CoreRecipes.output());
    }
}
