// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/FishingGroundMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use reloadable loot tables and Modern's input and output simulation. Preserve breeding without a circuit.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

public final class FishingGroundMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    public FishingGroundMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), machine -> 1);
    }

    @Override
    public @Nullable GTRecipe createCustomRecipe() {
        if (!(getLevel() instanceof ServerLevel level) || !isFormed()) return null;
        int[] circuit = {0};
        forEachInputItem(stack -> {
            if (IntCircuitBehaviour.isIntegratedCircuit(stack))
                circuit[0] = Math.max(circuit[0], IntCircuitBehaviour.getCircuitConfiguration(stack));
        });
        if (circuit[0] == 0) {
            var type = GTORecipeTypes.FISHING_GROUND_RECIPES.get();
            for (var category : type.getCategories())
                for (var recipe : type.getRecipesInCategory(category))
                    if (RecipeHelper.matchContents(this, recipe).isSuccess()) return recipe.copy();
            return null;
        }
        int parallel = (int) Math.min(Integer.MAX_VALUE, Math.min(getHatchParallel(), getMaxVoltage() / 480));
        if (parallel < 1) return null;
        var table = level.getServer().reloadableRegistries().getLootTable(switch (circuit[0]) {
            case 2 -> BuiltInLootTables.FISHING_FISH;
            case 3 -> BuiltInLootTables.FISHING_JUNK;
            case 4 -> BuiltInLootTables.FISHING_TREASURE;
            default -> BuiltInLootTables.FISHING;
        });
        var hook = new FishingHook(EntityType.FISHING_BOBBER, level) {
            @Override public boolean isOpenWaterFishing() { return true; }
        };
        hook.setPos(Vec3.atCenterOf(getBlockPos()));
        var context = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, hook)
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD))
                .withParameter(LootContextParams.ORIGIN, hook.position()).create(LootContextParamSets.FISHING);
        var outputs = new ArrayList<ItemStack>();
        int rolls = Math.min(parallel, 1024);
        for (int i = 0; i < rolls; i++) {
            int copies = parallel / rolls + (i < parallel % rolls ? 1 : 0);
            for (var stack : table.getRandomItems(context)) {
                if (stack.isEmpty()) continue;
                long amount = (long) stack.getCount() * copies;
                var previous = outputs.stream().filter(s -> ItemStack.isSameItemSameComponents(s, stack))
                        .findFirst().orElse(null);
                if (amount + (previous == null ? 0 : previous.getCount()) > Integer.MAX_VALUE) return null;
                if (previous == null) outputs.add(stack.copyWithCount((int) amount));
                else previous.grow((int) amount);
            }
        }
        if (outputs.isEmpty()) return null;
        var builder = GTRecipeBuilder.ofRaw().duration(20).EUt(480L * parallel).circuitMeta(circuit[0]);
        outputs.forEach(builder::outputItems);
        return builder.build();
    }
}
