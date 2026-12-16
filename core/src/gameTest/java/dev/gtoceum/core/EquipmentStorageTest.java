// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.cover.WirelessChargerCover;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.electric.AreaChargerMachine;
import dev.gtoceum.core.common.machine.multiblock.part.MEStorageHatch;
import dev.gtoceum.core.common.machine.multiblock.storage.DrawerStorageMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessEnergyInterfaceMachine;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class EquipmentStorageTest {
    static void check(GameTestHelper h) {
        var drawer = (DrawerStorageMachine) MachinePortTest.form(h, MultiBlockG.DRAWER_STORAGE.get(), new BlockPos(10, 6, 10));
        var charger = (AreaChargerMachine) MachinePortTest.form(h, MultiBlockG.WIRELESS_CHARGER.get(), new BlockPos(28, 5, 19));
        h.assertTrue(drawer.isFormed() && charger.isFormed(), "Utility controllers " +
                drawer.getDefaultPatternState().getErrors() + " / " + charger.getDefaultPatternState().getErrors());
        h.runAfterDelay(10, () -> {
            drawers(h, drawer);
            charge(h, charger);
            h.succeed();
        });
    }

    private static void drawers(GameTestHelper h, DrawerStorageMachine drawer) {
        var access = drawer.getParts().stream().filter(MEStorageHatch.class::isInstance)
                .map(MEStorageHatch.class::cast).findFirst().orElseThrow();
        var slots = drawer.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).findFirst().orElseThrow().getInventory().storage;
        var network = MEGridFixture.power(h.getLevel(), access).getGrid().getStorageService().getInventory();
        var key = AEItemKey.of(Items.CLAY_BALL);
        var water = AEFluidKey.of(Fluids.WATER);
        var source = IActionSource.empty();
        var write = Actionable.MODULATE;
        h.assertTrue(network.insert(key, 1, write, source) == 0, "No empty storage block, no capacity");
        slots.setStackInSlot(0, GTMachines.SUPER_CHEST[GTValues.ULV].asStack(2));
        slots.setStackInSlot(1, GTMachines.SUPER_TANK[GTValues.LV].asStack());
        long max = network.insert(key, Long.MAX_VALUE, Actionable.SIMULATE, source);
        h.assertTrue(max >= GTMachineUtils.quantumChestCapacity(0)
                && network.extract(key, 1, write, source) == 0, "The dry run quotes one drawer");
        drawer.limit(false, 1);
        h.assertTrue(network.insert(key, Long.MAX_VALUE, write, source) == 2 * max
                && network.insert(AEItemKey.of(Items.BRICK), 1, write, source) == 0, "Both chests share one item type");
        h.assertTrue(network.insert(water, 1234, write, source) == 1234, "Tank capacity is independent");
        slots.setStackInSlot(0, ItemStack.EMPTY);
        h.assertTrue(network.insert(key, 1, write, source) == 0 && network.extract(key, Long.MAX_VALUE, write, source) == max * 2,
                "Removing modules stops deposits and retains stored items");
        h.assertTrue(network.extract(water, Long.MAX_VALUE, write, source) == 1234, "Fluid extraction remains exact");
    }

    private static void charge(GameTestHelper h, AreaChargerMachine charger) {
        var level = h.getLevel();
        var owner = UUID.randomUUID();
        charger.setOwnerUUID(owner);
        charger.getEnergyContainer().changeEnergy(50000);
        var a = MEGridFixture.power(level, charger);
        var busPos = new BlockPos(3, 2, 3);
        h.setBlock(busPos, GTMachines.ITEM_IMPORT_BUS[GTValues.HV].get().getBlock());
        h.setBlock(busPos.above(), WirelessReceivers.INTERFACE.get().getBlock());
        var bus = (ItemBusPartMachine) MetaMachine.getMachine(level, h.absolutePos(busPos));
        var port = (WirelessEnergyInterfaceMachine) MetaMachine.getMachine(level, h.absolutePos(busPos.above()));
        bus.setOwnerUUID(owner);
        port.setOwnerUUID(owner);
        MEGridFixture.power(level, port);
        var slots = bus.getInventory().storage;
        slots.setStackInSlot(0, GTItems.BATTERY_LV_LITHIUM.asStack());
        var covers = bus.getCoverContainer();
        var definition = GTRegistries.COVERS.getValue(GtoceumCore.id("wireless_charger_cover"));
        h.assertTrue(covers.placeCoverOnSide(Direction.UP, GTOItems.WIRELESS_CHARGER_COVER.asStack(), definition, null),
                "Charging cover fits a physical item bus");
        var cover = (WirelessChargerCover) covers.getCoverAtSide(Direction.UP);
        var player = FakePlayerFactory.get(level, new GameProfile(owner, "Charge-Tester"));
        player.setItemInHand(InteractionHand.MAIN_HAND, GTItems.FIELD_GENERATOR_HV.asStack());
        var pos = charger.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var extension = new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit);
        long before = charger.getEnergyContainer().getEnergyStored();
        var bridge = MEGridFixture.join(a, port);
        cover.transfer();
        h.assertTrue(GTCapabilityHelper.getElectricItem(slots.getStackInSlot(0)).getCharge() == 0, "Field generator required");
        charger.onUseWithItem(extension);
        h.assertTrue(player.getMainHandItem().isEmpty(), "Consume the field generator once");
        cover.transfer();
        long charged = GTCapabilityHelper.getElectricItem(slots.getStackInSlot(0)).getCharge();
        h.assertTrue(charged > 0 && before - charger.getEnergyContainer().getEnergyStored() == charged,
                "Cover spends exact hatch EU on a connected grid. Tier " + charger.getTier() + ", charge " + charged);
        bridge.destroy();
        MEGridFixture.boot(a);
        cover.transfer();
        h.assertTrue(GTCapabilityHelper.getElectricItem(slots.getStackInSlot(0)).getCharge() == charged,
                "Two grids with the same owner cannot share charging");
    }
}
