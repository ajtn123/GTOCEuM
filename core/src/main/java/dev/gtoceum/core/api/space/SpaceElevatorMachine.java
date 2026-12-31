// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import java.util.Set;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

public final class SpaceElevatorMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    private final TierCasings power = new TierCasings(GTORecipeDataKeys.POWER_MODULE_TIER);

    private final boolean mega;

    public SpaceElevatorMachine(BlockEntityCreationInfo info, boolean mega) {
        super(info, new CustomRecipeLogic(), m -> 1);
        this.mega = mega;
    }

    public boolean supportsMegaModules() { return mega; }
    public int requiredSpools() { return mega ? 1024 : 256; }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (isFormed()) power.read(getPatternState(name));
    }

    public int moduleTier() {
        return isFormed() ? power.getTier(GTORecipeDataKeys.POWER_MODULE_TIER) : 0;
    }

    public boolean equipped() {
        if (!isFormed() || moduleTier() < 1 || getTier() < GTValues.UV ||
                !(getLevel() instanceof ServerLevel level)) return false;
        var body = SpaceBody.of(level.dimension());
        if (body == null || body.surface() != level.dimension() || body.orbit() == null ||
                !net.neoforged.fml.ModList.get().isLoaded("stellaris")) return false;
        // The installed cable supply stays in the input bus and is recoverable on teardown.
        long[] spools = {0};
        forEachInputItem(stack -> {
            if (stack.is(GTOItems.NANOTUBE_SPOOL.asItem())) spools[0] += stack.getCount();
        });
        return spools[0] >= requiredSpools();
    }

    public boolean running() {
        return equipped() && isWorkingEnabled() && getRecipeLogic().isWorking();
    }

    @Override
    public GTRecipe createCustomRecipe() {
        if (!equipped()) {
            idle(Component.translatable("gtoceum_core.space.cable", formatNumbers(requiredSpools())));
            return null;
        }
        return GTRecipeBuilder.ofRaw().duration(400).EUt(GTValues.VA[GTValues.UV]).build();
    }

    @Override
    public boolean onWorking() { return equipped() && super.onWorking(); }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        if (isFormed() && context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            if (context.getPlayer() instanceof ServerPlayer player) travel(player, this);
            return InteractionResult.SUCCESS;
        }
        return super.onUse(context);
    }

    static void travel(ServerPlayer player, MetaMachine from) {
        if (!transfer(player, from)) player.sendSystemMessage(Component.translatable("gtoceum_core.space.no_link"));
    }

    static boolean transfer(ServerPlayer player, MetaMachine from) {
        if (!(from.getLevel() instanceof ServerLevel source) || player.level() != source || player.isPassenger()) return false;
        var team = TeamResearch.team(player.getUUID());
        if (!StationNode.owned(from, team)) return false;
        var body = SpaceBody.of(source.dimension());
        if (body == null || body.orbit() == null) return false;
        boolean up = from instanceof SpaceElevatorMachine;
        if (source.dimension() != (up ? body.surface() : body.orbit())) return false;
        var target = source.getServer().getLevel(up ? body.orbit() : body.surface());
        if (target == null) return false;
        var start = from.getBlockPos();
        var chunk = target.getChunk(start.getX() >> 4, start.getZ() >> 4);
        MetaMachine end = null;
        for (var pos : chunk.getBlockEntities().keySet()) {
            if (pos.getX() != start.getX() || pos.getZ() != start.getZ()) continue;
            var machine = MetaMachine.getMachine(target, pos);
            if (up ? !(machine instanceof StationNode node && node.part == SpaceInfrastructure.Part.CONNECTOR)
                    : !(machine instanceof SpaceElevatorMachine)) continue;
            if (!StationNode.owned(machine, team)) continue;
            if (end != null) return false;
            end = machine;
        }
        if (end == null) return false;
        var elevator = (SpaceElevatorMachine) (up ? from : end);
        var connector = (StationNode) (up ? end : from);
        if (connector.part != SpaceInfrastructure.Part.CONNECTOR || !elevator.running() || !connector.network().ready())
            return false;
        var landing = up ? end.getBlockPos().above() : end.getBlockPos().relative(end.getFrontFacing());
        if (!target.getWorldBorder().isWithinBounds(landing) ||
                !target.getBlockState(landing.below()).isFaceSturdy(target, landing.below(), Direction.UP) ||
                !target.isEmptyBlock(landing) || !target.isEmptyBlock(landing.above())) return false;
        return player.teleportTo(target, landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5,
                Set.of(), player.getYRot(), player.getXRot(), true);
    }
}
