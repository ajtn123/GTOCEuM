// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTMachines;
import dev.gtoceum.core.common.data.GTOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/** Fixed sightline to real GT models and an overflowing survival HUD on a disposable server. */
record HudFixture(double maxHealth, float health, double armor, double toughness, double capacity, float absorption) {
    static HudFixture setup(ServerLevel level, Player player, int base) {
        var original = new HudFixture(player.getAttributeBaseValue(Attributes.MAX_HEALTH), player.getHealth(),
                player.getAttributeBaseValue(Attributes.ARMOR), player.getAttributeBaseValue(Attributes.ARMOR_TOUGHNESS),
                player.getAttributeBaseValue(Attributes.MAX_ABSORPTION), player.getAbsorptionAmount());
        var machines = List.of(GTMachines.WIREMILL, GTMachines.BENDER, GTMachines.MACERATOR,
                GTMachines.ALLOY_SMELTER, GTMachines.ELECTRIC_FURNACE);
        for (int i = 0; i < machines.size(); i++) {
            var pos = new BlockPos(base + i - 2, 201, 52);
            level.setBlockAndUpdate(pos.below(), GTOBlocks.MOLECULAR_COIL.get().defaultBlockState());
            level.setBlockAndUpdate(pos, machines.get(i)[GTValues.LV + i].get().getBlock().defaultBlockState());
            MetaMachine.getMachine(level, pos).setFrontFacing(Direction.NORTH);
        }
        level.setBlockAndUpdate(new BlockPos(base - 1, 201, 52),
                dev.gtoceum.core.common.data.machines.MagicPorts.VILLAGE_TRADING_STATION.getBlock().defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(base + 1, 201, 52),
                dev.gtoceum.core.common.data.machines.MagicPorts.EXP_OBELISK.getBlock().defaultBlockState());
        new HudFixture(54, 48, 28, 16, 30, 26).apply(player);
        return original;
    }

    void apply(Player player) {
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
        player.getAttribute(Attributes.ARMOR).setBaseValue(armor);
        player.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(toughness);
        player.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(capacity);
        player.setHealth(health);
        player.setAbsorptionAmount(absorption);
    }
}
