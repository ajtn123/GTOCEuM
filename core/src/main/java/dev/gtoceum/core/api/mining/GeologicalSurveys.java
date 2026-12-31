// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import cc.aoii.mineralogy.OreDistricts;
import cc.aoii.mineralogy.OreStrata;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.api.space.SatelliteCenter;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceTravel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.WeakHashMap;

final class GeologicalSurveys {
    private static final Map<ServerPlayer, Integer> LAST_SCAN = new WeakHashMap<>();

    private GeologicalSurveys() {}

    static boolean satellite(MetaMachine machine) {
        return machine != null && machine.getDefinition() == SatelliteCenter.CONTROLLER.get();
    }

    /** A launch chip or earlier dimension survey fixes the destination. It never grants extraction rights. */
    static void prospects(ServerPlayer player, MetaMachine machine, GlobalPos mark) {
        if (!(machine instanceof WorkableElectricMultiblockMachine centre) || !centre.isFormed() ||
                centre.getTier() < GTValues.ZPM || !centre.getRecipeLogic().isWorkingEnabled()) {
            player.sendOverlayMessage(label("satellite_tier"));
            return;
        }
        var owner = machine.getOwnerUUID();
        if ((owner != null && !owner.equals(MachineOwner.EMPTY) && !MineAccess.sameTeam(player.getUUID(), owner)) ||
                !new MineAccess(player.level(), player.getUUID()).permitted(machine.getBlockPos())) {
            player.sendOverlayMessage(label("wait.owner"));
            return;
        }
        int now = player.level().getServer().getTickCount();
        if (LAST_SCAN.getOrDefault(player, -100) + 40 > now) return;
        var proof = player.getOffhandItem();
        ServerLevel target = proof.isEmpty() ? player.level() : DimensionRecords.resolve(player.level(), proof);
        if (target == null) {
            for (var body : SpaceBody.values()) {
                if (body != SpaceBody.EARTH && body.installed() && proof.is(SpaceTravel.chip(body))) {
                    target = player.level().getServer().getLevel(body.surface());
                    break;
                }
            }
        }
        if (target == null) {
            player.sendOverlayMessage(label("satellite_proof"));
            return;
        }
        var power = centre.getEnergyContainer();
        long cost = GTValues.VA[GTValues.ZPM];
        if (power.getEnergyStored() < cost) {
            player.sendOverlayMessage(label("wait.energy"));
            return;
        }
        power.changeEnergy(-cost);
        LAST_SCAN.put(player, now);
        var origin = mark != null && mark.dimension() == target.dimension() ? mark.pos() : machine.getBlockPos();
        var leads = OreDistricts.nearby(target, origin);
        player.sendSystemMessage(label("leads", DimensionCondition.getDimensionName(target.dimension())).withStyle(ChatFormatting.GOLD));
        if (leads.isEmpty()) player.sendSystemMessage(label("no_leads"));
        for (var prospect : leads) {
            player.sendSystemMessage(label("lead", label(prospect.size()), prospect.primary().getLocalizedOreName(),
                    prospect.centre().toShortString()));
        }
    }

    private static net.minecraft.network.chat.MutableComponent label(String key, Object... args) {
        return Component.translatable("gtoceum_core.mining." + key, args);
    }

    /** Estimate a partial edge by its share of a 16x16 horizon. Never load a chunk for this preview. */
    static int original(MinePlan plan, ServerLevel level) {
        int r = plan.radius();
        long total = 0;
        for (int x = (plan.x() - r) >> 4; x <= (plan.x() + r) >> 4; x++) {
            for (int z = (plan.z() - r) >> 4; z <= (plan.z() + r) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) return -1;
                int loX = x << 4, loZ = z << 4;
                long[] share = { 0 };
                OreStrata.original(chunk, (y, amount) -> {
                    int layer = plan.method() == MinePlan.Method.RAISE ? y - plan.y() : plan.y() - y;
                    if (layer < 0 || layer >= plan.depth()) return;
                    int reach = r - plan.inset(layer);
                    int width = Math.max(0, Math.min(loX + 15, plan.x() + reach) - Math.max(loX, plan.x() - reach) + 1);
                    int length = Math.max(0, Math.min(loZ + 15, plan.z() + reach) - Math.max(loZ, plan.z() - reach) + 1);
                    share[0] += (long) width * length * amount;
                });
                total += share[0];
            }
        }
        return (int) Math.round(total / 256.0);
    }
}
