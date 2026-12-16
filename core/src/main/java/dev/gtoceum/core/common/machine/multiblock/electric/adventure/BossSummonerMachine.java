// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/adventure/BossSummonerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select Apotheosis invaders with the owner’s world tier and local biome. Summon only on a completed cycle.
package dev.gtoceum.core.common.machine.multiblock.electric.adventure;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.shadowsoffire.apotheosis.mobs.registries.InvaderRegistry;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.UUID;

public final class BossSummonerMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    public BossSummonerMachine(BlockEntityCreationInfo info) {
        super(info, new SummoningLogic(), machine -> 1);
    }

    @Override public GTRecipe createCustomRecipe() {
        if (!isFormed() || getOverclockVoltage() < 1 || !ModList.get().isLoaded("apotheosis")
                || getLevel().getDifficulty() == Difficulty.PEACEFUL) return null;
        return GTRecipeBuilder.ofRaw().duration(Math.max(5, 400 / (getTier() + 1))).EUt(getOverclockVoltage()).build();
    }

    public BlockPos arrival() { return getBlockPos().relative(getFrontFacing().getOpposite(), 2).above(2); }

    private static final class SummoningLogic extends CustomRecipeLogic {
        @Override public void onRecipeFinish() {
            var machine = (BossSummonerMachine) getMachine();
            if (lastRecipe != null && machine.getLevel() instanceof ServerLevel level && machine.isFormed()) {
                var mob = invader(level, machine.arrival(), machine.getOwnerUUID(), machine.getTier(), true);
                if (mob != null) level.addFreshEntityWithPassengers(mob);
            }
            super.onRecipeFinish();
        }
    }

    static boolean isSummoner(ItemStack stack) {
        return ModList.get().isLoaded("apotheosis") && Apotheosis.isSummoner(stack);
    }

    static Mob invader(ServerLevel level, BlockPos pos, UUID owner, int tier, boolean physical) {
        if (!ModList.get().isLoaded("apotheosis") || level.getDifficulty() == Difficulty.PEACEFUL) return null;
        return Apotheosis.create(level, pos, owner, tier, physical);
    }

    /** Keep optional API types out of class signatures loaded by standalone core. */
    private static final class Apotheosis {
        static boolean isSummoner(ItemStack stack) {
            return stack.getItem() instanceof dev.shadowsoffire.apotheosis.item.BossSummonerItem;
        }

        static Mob create(ServerLevel level, BlockPos pos, UUID owner, int tier, boolean physical) {
            var player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
            var base = player != null && player.level() == level
                    ? GenContext.forPlayerAtPos(level.getRandom(), player, pos)
                    : GenContext.standalone(level.getRandom(), WorldTier.HAVEN, 0, level, pos);
            var context = new GenContext(base.rand(), base.tier(), tier * 4.0f, base.dimension(), base.biome(), base.stages());
            var invader = InvaderRegistry.INSTANCE.getRandomItem(context);
            if (invader == null) return null;
            if (physical && !level.noCollision(invader.size().move(pos))) {
                pos = pos.above();
                if (!level.noCollision(invader.size().move(pos))) return null;
            }
            return invader.createBoss(level, pos, context);
        }
    }
}
