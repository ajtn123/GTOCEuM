// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/mana/multiblock/ElfExchangeMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech Modern 8's recipe search, reloadable loot tables and parallel limits.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Trades with the elves or, in the Nether with a circuit set, barters gold with piglins. */
public final class ElfExchangeMachine extends WorkableMultiblockMachine implements CustomRecipeLogic.Holder {
    private static final String BARTER = "piglin_barter";
    private static final int MANA = 10, TICKS = 120, MAX_ROLLS = 1024, MAX_UNIQUE = 100;
    /** Circuit 2 keeps out gear, potions and books, whose gold is still spent. */
    private static final int PLAIN_ITEMS = 2;
    private static final List<SoundEvent> VOICES = List.of(SoundEvents.PIGLIN_CELEBRATE, SoundEvents.PIGLIN_JEALOUS,
            SoundEvents.PIGLIN_ADMIRING_ITEM, SoundEvents.PIGLIN_AMBIENT, SoundEvents.PIGLIN_RETREAT);

    private long nextVoice;

    public ElfExchangeMachine(BlockEntityCreationInfo info) { super(info, new CustomRecipeLogic()); }

    @Override
    public @Nullable GTRecipe createCustomRecipe() {
        if (!(getLevel() instanceof ServerLevel level) || !isFormed()) return null;
        // The Hero Medal trades take a circuit too, so elsewhere a circuit only selects one of those.
        int circuit = circuit();
        if (circuit > 0 && level.dimension() == Level.NETHER) return barter(level, circuit);
        var found = getRecipeType().searchRecipe(this, recipe -> RecipeHelper.matchContents(this, recipe).isSuccess());
        return found.hasNext() ? found.next().copy() : null;
    }

    private int circuit() {
        int[] circuit = {0};
        forEachInputItem(stack -> {
            if (IntCircuitBehaviour.isIntegratedCircuit(stack))
                circuit[0] = Math.max(circuit[0], IntCircuitBehaviour.getCircuitConfiguration(stack));
        });
        return circuit[0];
    }

    private @Nullable GTRecipe barter(ServerLevel level, int circuit) {
        var one = barterBuilder(1).build();
        int limit = getParallelHatch().map(hatch -> hatch.getCurrentParallel()).orElse(1);
        int trades = ParallelLogic.getMaxByInput(this, one, limit, List.of());
        if (trades < 1) {
            idle(Component.translatable("gtoceum_core.machine.elf_exchange.needs_gold"));
            return null;
        }
        var table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.PIGLIN_BARTERING);
        var context = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, new Piglin(EntityType.PIGLIN, level))
                .create(LootContextParamSets.PIGLIN_BARTER);
        var outputs = new ArrayList<ItemStack>();
        int rolls = Math.min(trades, MAX_ROLLS), unique = 0;
        for (int i = 0; i < rolls; i++) {
            int copies = trades / rolls + (i < trades % rolls ? 1 : 0);
            for (var stack : table.getRandomItems(context)) {
                if (stack.isEmpty()) continue;
                if (!stack.getComponentsPatch().isEmpty() && (circuit == PLAIN_ITEMS || unique++ >= MAX_UNIQUE)) continue;
                int amount = Math.multiplyExact(stack.getCount(), copies);
                outputs.stream().filter(other -> ItemStack.isSameItemSameComponents(other, stack)).findFirst()
                        .ifPresentOrElse(other -> other.grow(amount), () -> outputs.add(stack.copyWithCount(amount)));
            }
        }
        var builder = barterBuilder(trades);
        outputs.forEach(builder::outputItems);
        return builder.build();
    }

    private static GTRecipeBuilder barterBuilder(int trades) {
        return GTRecipeBuilder.ofRaw().inputItems(Items.GOLD_INGOT, trades).duration(TICKS).MANAt((long) MANA * trades)
                .addData(BARTER, true);
    }

    /** A barter already holds every trade the parallel hatch allows. */
    @Override
    public @Nullable GTRecipe fullModifyRecipe(GTRecipe recipe) {
        return isBarter(recipe) ? getRecipeLogic().applyUpgrades(recipe) : CustomRecipeLogic.Holder.super.fullModifyRecipe(recipe);
    }

    private static boolean isBarter(@Nullable GTRecipe recipe) {
        return recipe != null && recipe.data.getBooleanOr(BARTER, false);
    }

    @Override
    public boolean onWorking() {
        if (getLevel() instanceof ServerLevel level && level.getGameTime() >= nextVoice && !isMuffled() &&
                isBarter(getRecipeLogic().getLastRecipe())) {
            var random = level.getRandom();
            level.playSound(null, getBlockPos(), VOICES.get(random.nextInt(VOICES.size())), SoundSource.BLOCKS);
            nextVoice = level.getGameTime() + 10 + random.nextInt(100);
        }
        return super.onWorking();
    }
}
