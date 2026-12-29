// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.features.P2PTunnelAttunement;
import appeng.api.ids.AEComponents;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.me.service.P2PService;
import appeng.util.SettingsFrom;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.hollingsworth.arsnouveau.common.compat.ae2.SourceKey;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import dev.gtoceum.core.common.machine.mana.MEManaInterface;
import dev.gtoceum.core.integration.magic.ManaPools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaPool;
import velrondevs.botania.api.mana.ManaReceiver;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ManaNetworkTest {
    private static final IActionSource ACTION = IActionSource.empty();

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            tests.register(GtoceumCore.id("ae_mana_network"), helper -> {
                boolean ars = ModList.get().isLoaded("ars_nouveau");
                if (ars) SourceCells.check(helper);
                if (ars && ModList.get().isLoaded("botania")) Magic.check(helper);
                else helper.succeed();
            });
        });
    }

    private static final class SourceCells {
        private static void check(GameTestHelper helper) {
            var creative = BuiltInRegistries.ITEM.getOptional(Identifier.parse("ars_nouveau:creative_source_cell"))
                    .orElseThrow().getDefaultInstance();
            var ordinary = AEItems.FLUID_CELL_1K.stack();
            var handler = StorageCells.getHandler(creative);
            // Query the handler directly so this catches a broken handler in any registration order.
            helper.assertTrue(handler != null && handler.getCellInventory(ordinary, null) == null
                    && handler.getCellInventory(Items.STONE.getDefaultInstance(), null) == null,
                    "The creative Source handler must decline foreign items");
            var source = SourceKey.INSTANCE;
            var water = AEFluidKey.of(Fluids.WATER);
            var cell = StorageCells.getCellInventory(creative, null);
            helper.assertTrue(cell != null && cell.isInfinite() && cell.isInfinite(source)
                    && !cell.isInfinite(water) && !cell.isInfinite(ManaKey.INSTANCE)
                    && cell.getAvailableStacks().get(source) == Integer.MAX_VALUE,
                    "Only Source is infinite in a creative Source cell");
            helper.assertTrue(cell.insert(source, 123, Actionable.MODULATE, ACTION) == 123
                    && cell.extract(source, Long.MAX_VALUE, Actionable.SIMULATE, ACTION) == Long.MAX_VALUE
                    && cell.insert(water, 1, Actionable.MODULATE, ACTION) == 0
                    && cell.extract(water, 1, Actionable.SIMULATE, ACTION) == 0,
                    "Creative Source transfers are restricted to Source");
            var fluids = StorageCells.getCellInventory(ordinary, null);
            helper.assertTrue(fluids != null && !fluids.isInfinite()
                    && fluids.insert(water, 1000, Actionable.MODULATE, ACTION) == 1000
                    && fluids.extract(water, 2000, Actionable.MODULATE, ACTION) == 1000
                    && fluids.extract(source, 1, Actionable.SIMULATE, ACTION) == 0,
                    "Regular fluid cells supply only their stored fluid");
        }
    }

    private static final class Magic {
        private static CableBusBlockEntity cable(GameTestHelper helper, BlockPos pos) {
            var level = helper.getLevel();
            level.setBlockAndUpdate(pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
            var cable = (CableBusBlockEntity) level.getBlockEntity(pos);
            cable.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
            return cable;
        }

        private static ManaReceiver receiver(GameTestHelper helper, BlockPos pos, Direction side) {
            return helper.getLevel().getCapability(BotaniaCapabilities.MANA_RECEIVER, pos, side);
        }

        @SuppressWarnings("unchecked")
        private static void check(GameTestHelper helper) {
            var level = helper.getLevel();
            var base = helper.absolutePos(new BlockPos(1, 2, 2));
            level.setBlockAndUpdate(base.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            var cables = new CableBusBlockEntity[4];
            for (int i = 0; i < 4; i++) cables[i] = cable(helper, base.east(i));
            var item = (appeng.items.parts.PartItem<ManaTunnelPart>) ManaAE.Tunnel.item();
            var powder = BuiltInRegistries.ITEM.getOptional(Identifier.parse("botania:mana_powder")).orElseThrow();
            helper.assertTrue(P2PTunnelAttunement.getTunnelPartByTriggerItem(powder.getDefaultInstance()).is(item),
                    "Mana powder turns a P2P tunnel into a mana tunnel");
            var input = cables[0].addPart(item, Direction.SOUTH, null);
            var toHatch = cables[1].addPart(item, Direction.SOUTH, null);
            var toPool = cables[2].addPart(item, Direction.SOUTH, null);

            var poolBlock = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("botania:mana_pool")).orElseThrow();
            var source = base.south();
            var hatchPos = base.east().south();
            var fluix = base.east(2).south();
            level.setBlockAndUpdate(hatchPos, ManaMachine.MANA_INPUT_HATCH[GTValues.LV].getBlock().defaultBlockState());
            level.setBlockAndUpdate(fluix, ManaPools.FLUIX.get().defaultBlockState());
            var hatch = MetaMachine.getMachine(level, hatchPos).getTraitOrThrow(NotifiableManaContainer.class);
            var interfacePos = base.east(4);
            level.setBlockAndUpdate(interfacePos, MagicPorts.ME_MANA_INTERFACE.getBlock().defaultBlockState());
            var store = (MEManaInterface) MetaMachine.getMachine(level, interfacePos);
            var held = store.getTraitOrThrow(NotifiableManaContainer.class);

            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(input.isActive() && toHatch.isActive() &&
                    toPool.isActive() && store.isOnline(), "The tunnels and the interface are online")).thenExecute(() -> {
                var service = P2PService.get(input.getMainNode().getGrid());
                short frequency = service.newFrequency();
                service.updateFreq(input, frequency);
                var card = DataComponentMap.builder().set(AEComponents.EXPORTED_P2P_FREQUENCY, frequency).build();
                toHatch.importSettings(SettingsFrom.MEMORY_CARD, card, null);
                toPool.importSettings(SettingsFrom.MEMORY_CARD, card, null);
            }).thenIdle(5).thenExecute(() -> {
                var entry = receiver(helper, base, Direction.SOUTH);
                helper.assertTrue(entry.canReceiveManaFromBursts() && !entry.isFull() && entry.getCurrentMana() == 0,
                        "The input takes mana and has none of its own");
                var pool = receiver(helper, fluix, Direction.UP);
                helper.assertTrue(((ManaPool) pool).getMaxMana() > 1_000_000, "The Fluix pool keeps the Fabulous Pool's capacity");
                entry.receiveMana(101);
                helper.assertTrue(hatch.getStored() + pool.getCurrentMana() == 101 && hatch.getStored() >= 50 &&
                        pool.getCurrentMana() >= 50, "Two outputs share the mana evenly: " + hatch.getStored() + "/" +
                        pool.getCurrentMana());
                long space = hatch.getCapacity() - hatch.getStored();
                int before = pool.getCurrentMana();
                hatch.insert(space - 10, false);
                entry.receiveMana(1000);
                helper.assertTrue(hatch.getStored() == hatch.getCapacity() && pool.getCurrentMana() == before + 990,
                        "The rest of a full output's share goes to the other one");
                level.setBlockAndUpdate(source, poolBlock.defaultBlockState());
            }).thenIdle(2).thenExecute(() -> {
                var pool = receiver(helper, source, Direction.UP);
                pool.receiveMana(500);
                var exit = receiver(helper, base.east(2), Direction.SOUTH);
                helper.assertTrue(exit instanceof ManaPool && exit.getCurrentMana() == 500 && exit.isFull(),
                        "An output shows the pool at the input");
                exit.receiveMana(-120);
                helper.assertValueEqual(pool.getCurrentMana(), 380, "An output takes mana from the pool at the input");
                exit.receiveMana(50);
                helper.assertValueEqual(pool.getCurrentMana(), 380, "An output does not take mana in");

                var network = store.getMainNode().getGrid().getStorageService().getInventory();
                for (AEKey key : new AEKey[] {ManaKey.INSTANCE, SourceKey.INSTANCE})
                    helper.assertValueEqual(network.insert(key, 300, Actionable.MODULATE, ACTION), 300L, "The network stores " + key);
                helper.assertValueEqual(held.getStored(), 600L, "Mana and Source go into one store");
                helper.assertValueEqual(network.getAvailableStacks().get(SourceKey.INSTANCE), 600L, "The network sees it as Source");
                helper.assertValueEqual(network.extract(SourceKey.INSTANCE, 1000, Actionable.MODULATE, ACTION), 600L,
                        "Mana leaves as Source");
                helper.assertValueEqual(network.getAvailableStacks().get(ManaKey.INSTANCE), 0L, "Nothing is counted twice");
                receiver(helper, interfacePos, Direction.UP).receiveMana(40);
                level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, interfacePos, Direction.UP).receiveSource(2, false);
                helper.assertValueEqual(network.extract(ManaKey.INSTANCE, 100, Actionable.SIMULATE, ACTION), 42L,
                        "Mana and Source from its sides reach the network");
            }).thenSucceed();
        }
    }
}
