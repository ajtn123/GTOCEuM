// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

/** The mana machines, beyond forming. Botania's blocks are in their structures, so all of it runs in the pack only. */
public final class MagicMachinesTest {
    private MagicMachinesTest() {}

    /** The smelter's mana use, rune requests and their penalty. */
    public static void smelter(GameTestHelper helper) {
        var smelter = (ManaAlloyBlastSmelterMachine) form(helper, MagicMultiblocks.MANA_ALLOY_BLAST_SMELTER.get());
        long base = smelter.manaPerTick();
        helper.assertValueEqual(base, 1L << smelter.getTier(), "The smelter uses 2^tier mana each tick");
        var mana = ManaHatches.inputs(smelter).getFirst();
        mana.insert(Long.MAX_VALUE, false);
        long before = ManaHatches.stored(ManaHatches.inputs(smelter));
        smelter.work();
        helper.assertValueEqual(before - ManaHatches.stored(ManaHatches.inputs(smelter)), base, "One tick's mana");
        for (int tick = 1; tick <= ManaAlloyBlastSmelterMachine.RUNE_INTERVAL; tick++) smelter.work();
        int signal = smelter.requestedRune();
        helper.assertTrue(signal >= 1 && signal <= 8, "After a minute the smelter asks for a rune");
        helper.assertValueEqual(smelter.getOutputSignal(null), signal, "Redstone names the rune");
        for (int tick = 0; tick < ManaAlloyBlastSmelterMachine.RUNE_WINDOW; tick++) smelter.work();
        helper.assertValueEqual(smelter.requestedRune(), 0, "The request ends after ten seconds");
        helper.assertValueEqual(smelter.manaPerTick(), 4 * base, "A missed rune makes mana use four times as high");
        for (int tick = 0; tick <= ManaAlloyBlastSmelterMachine.RUNE_INTERVAL && smelter.requestedRune() == 0; tick++) {
            mana.insert(Long.MAX_VALUE, false);
            smelter.work();
        }
        var rune = stack("botania:rune_" + ManaAlloyBlastSmelterMachine.RUNES.get(smelter.requestedRune() - 1), 2);
        var input = input(smelter).storage;
        input.setStackInSlot(0, rune);
        smelter.work();
        helper.assertValueEqual(input.getStackInSlot(0).getCount(), 1, "The smelter takes one rune");
        helper.assertValueEqual(smelter.manaPerTick(), base, "A rune ends the penalty");
        helper.succeed();
    }

    /** Faster recipes still cost what the Cauldron charges. */
    public static void alchemy(GameTestHelper helper) {
        var device = (LargeAlchemicalDeviceMachine) form(helper, MagicMultiblocks.LARGE_ALCHEMICAL_DEVICE.get());
        var recipe = recipe(helper, "alchemy_cauldron/alchemy_herbs_ingot");
        var faster = LargeAlchemicalDeviceMachine.SPEED.applyModifier(device, recipe);
        helper.assertTrue(faster != null && faster.duration == Math.max(1, (int) (recipe.duration * device.durationFactor())),
                "The device shortens the recipe");
        long total = mana(recipe) * recipe.duration, shortened = mana(faster) * faster.duration;
        helper.assertTrue(shortened >= total && shortened < total + faster.duration,
                "The shortened recipe costs " + shortened + " mana instead of " + total);
        helper.succeed();
    }

    /** A basic distributor fills the stations in range from its own hatch, without making mana. */
    private static void beam(GameTestHelper helper) {
        var machine = (ManaBeamAssembler) MachinePortTest.form(helper,
                MagicMultiblocks.MANA_BEAM_ASSEMBLER.get(), new BlockPos(24, 60, 24));
        // The structure preview can select a Creative Pool or an upgraded pylon.
        for (int x : new int[]{-2, 2}) for (int z : new int[]{-2, 2}) {
            var corner = machine.getBlockPos().offset(x, 2, z);
            helper.getLevel().setBlockAndUpdate(corner, BuiltInRegistries.BLOCK
                    .getValue(Identifier.parse("botania:mana_pool")).defaultBlockState());
            helper.getLevel().setBlockAndUpdate(corner.above(), BuiltInRegistries.BLOCK
                    .getValue(Identifier.parse("botania:mana_pylon")).defaultBlockState());
            // Botania initializes the native pool capacity on its first server tick.
            velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity.serverTick(
                    helper.getLevel(), corner, helper.getLevel().getBlockState(corner),
                    (velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity)
                            helper.getLevel().getBlockEntity(corner));
        }
        machine.checkAndFormStructure();
        helper.assertTrue(machine.isFormed(), "Mana Beam Assembler forms");
        var job = recipe(helper, "manaflow_assemble/terrasteel_casing");
        var pool = (velrondevs.botania.api.mana.ManaPool) helper.getLevel().getCapability(
                velrondevs.botania.api.BotaniaCapabilities.MANA_RECEIVER,
                machine.getBlockPos().offset(2, 2, 2), net.minecraft.core.Direction.UP);
        pool.receiveMana(6399);
        helper.assertValueEqual(pool.getCurrentMana(), 6399, "Initial mana");
        helper.assertFalse(machine.beforeWorking(job), "Cannot run below full cycle cost");
        helper.assertValueEqual(pool.getCurrentMana(), 6399, "No partial mana charge");
        pool.receiveMana(1);
        var strong = job.copy();
        strong.data = job.data.copy();
        strong.data.putInt("flow_cost", 6401);
        helper.assertTrue(!machine.beforeWorking(strong) && pool.getCurrentMana() == 6400, "Four basic pylons cap at 32/t");
        helper.assertTrue(machine.beforeWorking(job) && pool.getCurrentMana() == 0 && job.duration == 200,
                "One ten-second cycle consumes the full flow");
    }

    private static void pulse(GameTestHelper helper) {
        var pedestal = (PulsePedestal) form(helper, MagicMultiblocks.PULSE_PEDESTAL.get());
        var owner = java.util.UUID.randomUUID();
        pedestal.setOwnerUUID(owner);
        var part = pedestal.getParts().stream().filter(p -> p.getDefinition() == MagicPorts.PULSE_CORE.get())
                .findFirst().orElseThrow();
        var receiver = helper.getLevel().getCapability(velrondevs.botania.api.BotaniaCapabilities.MANA_RECEIVER,
                part.getBlockPos(), net.minecraft.core.Direction.UP);
        var hatch = (com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine)
                place(helper, pedestal.getBlockPos().east(4), GTMachines.MAINTENANCE_HATCH.get());
        hatch.setOwnerUUID(java.util.UUID.randomUUID());
        hatch.setMaintenanceProblems((byte) 60);
        receiver.receiveMana(240);
        helper.assertTrue(hatch.getMaintenanceProblems() == 60, "Foreign maintenance target");
        hatch.setOwnerUUID(owner);
        receiver.receiveMana(239);
        helper.assertTrue(hatch.getMaintenanceProblems() == 60, "Undersized maintenance burst");
        receiver.receiveMana(240);
        helper.assertTrue(hatch.getMaintenanceProblems() == 61, "One pulse repairs one problem");
    }

    public static void distributor(GameTestHelper helper) {
        pulse(helper);
        beam(helper);
        var distributor = (ManaDistributorMachine) MachinePortTest.form(helper,
                MagicMultiblocks.BASE_MANA_DISTRIBUTOR.get(), new BlockPos(24, 90, 24));
        // It works for many ticks, so it stands above the structures that neighbouring tests build.
        // The structure reaches past the test's own chunk, so tick the controller's. The runner releases it after the
        // batch; releasing it here would stop neighbouring tests in the same chunk.
        int chunkX = distributor.getBlockPos().getX() >> 4, chunkZ = distributor.getBlockPos().getZ() >> 4;
        helper.getLevel().setChunkForced(chunkX, chunkZ, true);
        var source = ManaHatches.inputs(distributor).getFirst();
        var station = place(helper, distributor.getBlockPos().relative(distributor.getFrontFacing(), 3),
                MagicPorts.TERRA_PLATE_STATION.get());
        var target = station.getTraitOrThrow(NotifiableManaContainer.class);
        long amount = source.insert(1000, false);
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(distributor.isFormed(), "The station leaves the distributor formed");
            helper.assertTrue(distributor.targets().contains(station.getBlockPos()), "The distributor finds the station");
            helper.assertValueEqual(target.getStored(), amount, "The station receives the hatch's mana");
            helper.assertValueEqual(source.getStored(), 0L, "The hatch gives up what the station receives");
        }).thenSucceed();
    }

    /** The greenhouse spends a recipe's energy as mana. */
    public static void greenhouse(GameTestHelper helper) {
        var greenhouse = (ManaGreenhouseMachine) form(helper, MagicMultiblocks.MANA_GREENHOUSE.get());
        var recipe = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.id().identifier().getPath().startsWith("greenhouse/"))
                .map(holder -> (GTRecipe) holder.value())
                .filter(found -> found.getInputEUt().getTotalEU() <= GTValues.V[GTValues.LV]).findFirst().orElseThrow();
        var onMana = ManaGreenhouseMachine.ON_MANA.applyModifier(greenhouse, recipe);
        helper.assertTrue(onMana != null && onMana.getInputEUt().getTotalEU() == 0, "The greenhouse takes no energy");
        long total = recipe.getInputEUt().getTotalEU() * recipe.duration, spent = mana(onMana) * onMana.duration;
        helper.assertTrue(spent >= total && spent < total + onMana.duration,
                "The greenhouse spends " + spent + " mana for " + total + " EU");
        helper.succeed();
    }

    /** The garden makes GTOCore's amounts, and its voltage does not change them. */
    public static void garden(GameTestHelper helper) {
        var garden = (dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine)
                form(helper, MagicMultiblocks.MANA_GARDEN.get());
        var recipe = recipe(helper, "mana_garden/thermalily");
        helper.assertTrue(recipe.getTickOutputContents(ManaRecipeCapability.CAP).stream()
                .mapToLong(content -> (long) content.content()).sum() == 160 &&
                recipe.getInputEUt().getTotalEU() == 120 && recipe.duration == 900, "Thermalily at 8 times its native mana");
        // A new maintenance hatch has every problem, and so refuses every recipe.
        replace(helper, garden, PartAbility.MAINTENANCE, GTMachines.AUTO_MAINTENANCE_HATCH.get());
        replace(helper, garden, PartAbility.INPUT_ENERGY, GTMachines.ENERGY_INPUT_HATCH[GTValues.LV].get());
        helper.assertTrue(garden.fullModifyRecipe(recipe) == null, "An LV hatch cannot run an MV recipe");
        replace(helper, garden, PartAbility.INPUT_ENERGY, GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get());
        var modified = garden.fullModifyRecipe(recipe);
        helper.assertTrue(modified != null && modified.duration == recipe.duration &&
                modified.getInputEUt().getTotalEU() == 120, "The garden does not overclock");
        helper.succeed();
    }

    /** The tank keeps its mana as an item, and an extract hatch draws from the tank. */
    public static void tank(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var tank = place(helper, pos, MagicPorts.SUPER_MANA_TANK.get());
        long amount = Integer.MAX_VALUE + 1000L;
        tank.getTraitOrThrow(NotifiableManaContainer.class).insert(amount, false);
        var item = new ItemStack(MagicPorts.SUPER_MANA_TANK.get().asItem());
        item.applyComponents(tank.collectComponents());
        helper.assertValueEqual(SuperManaTankMachine.stored(item), amount, "The item keeps the mana");
        var hatch = place(helper, pos.north(), MagicPorts.MANA_EXTRACT_HATCH[GTValues.LV].get());
        hatch.setFrontFacing(net.minecraft.core.Direction.SOUTH);
        var drawn = hatch.getTraitOrThrow(NotifiableManaContainer.class);
        helper.startSequence().thenWaitUntil(() ->
                helper.assertValueEqual(drawn.getStored(), drawn.getCapacity(), "The hatch fills from the tank"))
        .thenExecute(() -> {
            helper.assertValueEqual(tank.getTraitOrThrow(NotifiableManaContainer.class).getStored(),
                    amount - drawn.getStored(), "Drawing conserves mana");
            level.removeBlock(pos.north(), false);
            level.removeBlock(pos, false);
        }).thenSucceed();
    }

    /** A station spends exactly the recipe's mana, and the condenser spends its light once. */
    public static void stations(GameTestHelper helper) {
        for (String machine : new String[]{"mana_pool/", "mana_infuser/"}) {
            var coal = recipe(helper, machine + "coal_dupe");
            var blaze = recipe(helper, machine + "blaze_rod_dupe");
            helper.assertValueEqual(mana(coal) * coal.duration, 2_100L, machine + "coal duplication cost");
            helper.assertValueEqual(mana(blaze) * blaze.duration, 2_000L, machine + "blaze rod duplication cost");
        }
        var condenser = (CelestialCondenserMachine) place(helper, helper.absolutePos(new BlockPos(1, 2, 1)),
                MagicPorts.CELESTIAL_CONDENSER.get());
        var silver = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.id().identifier().getPath().startsWith("celestial_condenser/"))
                .map(holder -> (GTRecipe) holder.value())
                .filter(recipe -> recipe.data.getIntOr(CelestialLight.LUNARA, 0) > 0).findFirst().orElseThrow();
        int light = silver.data.getIntOr(CelestialLight.LUNARA, 0);
        for (var kind : new String[] { CelestialLight.SOLARIS, CelestialLight.LUNARA }) {
            condenser.light().add(kind, -condenser.light().held(kind));
        }
        helper.assertTrue(CelestialCondenserMachine.LIGHT.applyModifier(condenser, silver) == null,
                "The condenser refuses a recipe it has no light for");
        condenser.light().add(CelestialLight.LUNARA, light);
        helper.assertTrue(CelestialCondenserMachine.LIGHT.applyModifier(condenser, silver) != null, "Enough light");
        helper.assertTrue(condenser.beforeWorking(silver), "The recipe starts");
        helper.assertValueEqual(condenser.light().held(CelestialLight.LUNARA), 0L, "Starting spends the light");

        var station = place(helper, helper.absolutePos(new BlockPos(3, 2, 1)), MagicPorts.PURE_DAISY_STATION.get());
        var recipe = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.id().identifier().equals(GtoceumCore.id("pure_daisy/livingrock")))
                .map(holder -> (GTRecipe) holder.value()).findFirst().orElse(null);
        helper.assertTrue(recipe != null, "Pure Daisy Station has its Livingrock recipe");
        helper.assertTrue(station.getTraitOrThrow(NotifiableManaContainer.class).getCapacity() >= mana(recipe),
                "The station holds at least a tick of mana");
        helper.succeed();
    }

    /** The machines whose blocks all come with the pack. */
    /** The only electric machine for the leyline crystals, whose recipes run from MV to EV. */
    public static void crusher(GameTestHelper helper) {
        var crusher = (dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine)
                form(helper, MagicMultiblocks.LARGE_CRUSHER.get());
        replace(helper, crusher, PartAbility.MAINTENANCE, GTMachines.AUTO_MAINTENANCE_HATCH.get());
        replace(helper, crusher, PartAbility.INPUT_ENERGY, GTMachines.ENERGY_INPUT_HATCH[GTValues.MV].get());
        var crystals = java.util.List.of("star_blood_crystal", "origin_core_crystal", "remnant_spirit_stone", "soul_jade_crystal");
        for (var crystal : crystals) {
            boolean runs = crusher.fullModifyRecipe(recipe(helper, "crusher/" + crystal + "_coarse_grinding")) != null;
            helper.assertValueEqual(runs, crystal.equals("star_blood_crystal"), "An MV crusher grinds " + crystal);
        }
        replace(helper, crusher, PartAbility.INPUT_ENERGY, GTMachines.ENERGY_INPUT_HATCH[GTValues.EV].get());
        for (var crystal : crystals) {
            helper.assertTrue(crusher.fullModifyRecipe(recipe(helper, "crusher/" + crystal + "_coarse_grinding")) != null,
                    "An EV crusher grinds " + crystal);
        }
        helper.succeed();
    }

    public static void chamber(GameTestHelper helper) {
        form(helper, MagicMultiblocks.RUNE_ENGRAVING_CHAMBER.get());
        helper.succeed();
    }

    private static MultiblockControllerMachine form(GameTestHelper helper,
            com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition definition) {
        var machine = MachinePortTest.form(helper, definition, new BlockPos(24, 26, 24));
        helper.assertTrue(machine.isFormed(), definition.getId() + " forms");
        return machine;
    }

    /** Swaps the structure's hatches of one kind for another and forms it again. */
    private static void replace(GameTestHelper helper, MultiblockControllerMachine machine, PartAbility ability,
                                MachineDefinition hatch) {
        machine.getParts().stream().map(part -> part.self().getBlockPos())
                .filter(pos -> ability.isApplicable(helper.getLevel().getBlockState(pos).getBlock())).toList()
                .forEach(pos -> place(helper, pos, hatch));
        machine.checkAndFormStructure();
        helper.assertTrue(machine.isFormed(), "The structure forms with " + hatch.getId());
    }

    private static MetaMachine place(GameTestHelper helper, BlockPos pos, MachineDefinition definition) {
        helper.getLevel().setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        return MetaMachine.getMachine(helper.getLevel(), pos);
    }

    private static NotifiableItemStackHandler input(MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .map(ItemBusPartMachine::getInventory).filter(items -> items.getHandlerIO() == IO.IN).findFirst().orElseThrow();
    }

    private static long mana(GTRecipe recipe) {
        return recipe.getTickInputContents(ManaRecipeCapability.CAP).stream()
                .mapToLong(content -> (long) content.content()).sum();
    }

    private static GTRecipe recipe(GameTestHelper helper, String path) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).orElseThrow().value();
    }

    private static ItemStack stack(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(), count);
    }
}
