// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/voidseries/StarcoreMinerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Derive the ore set from the current server's GregTech vein registry.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.server.level.ServerLevel;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.integration.ae2.machine.MEOutputBusPartMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class StarcoreMiner extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    public StarcoreMiner(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), machine -> 1);
        getRecipeLogic().setKeepSubscribing(true);
    }

    static List<ItemStack> outputs(ServerLevel level) {
        return level.registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements()
                .map(holder -> holder.value())
                .filter(vein -> vein.dimensionFilter().contains(level.dimension()))
                .flatMap(vein -> vein.veinGenerator().getAllEntries().stream())
                .flatMap(entry -> entry.vein().right().stream()).distinct()
                .map(material -> ChemicalHelper.get(TagPrefix.ore, material, 65536))
                .filter(stack -> !stack.isEmpty()).toList();
    }

    @Override
    public GTRecipe createCustomRecipe() {
        if (!(getLevel() instanceof ServerLevel level)) return null;
        // GregTech's ME bus accepts an unlimited queue even when its grid cannot store another item.
        for (var part : getParts()) {
            if (part instanceof MEOutputBusPartMachine bus && bus.storageIterator().hasNext()) {
                idle(Component.translatable("gtoceum_core.space.storage_backlog"));
                return null;
            }
        }
        var ores = outputs(level);
        if (ores.isEmpty()) {
            idle(Component.translatable("gtoceum_core.space.no_ores"));
            return null;
        }
        var builder = GTRecipeBuilder.ofRaw().duration(20).EUt(GTValues.VA[GTValues.MAX]);
        ores.forEach(builder::outputItems);
        return builder.build();
    }
}
