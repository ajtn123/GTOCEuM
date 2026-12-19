// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.multiblock.error.BlockMatchingError;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.item.behavior.CoatedTurbineRotorBehaviour;
import com.gregtechceu.gtceu.common.item.behavior.TurbineRotorBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.RotorHolderPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamItemBusPartMachine;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.GeneratorMultiblock;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.machine.multiblock.generator.CombustionEngineMachine;
import dev.gtoceum.core.common.machine.multiblock.generator.TurbineMachine;
import dev.gtoceum.core.common.machine.multiblock.part.LargeSteamHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.BaseSteamMultiblockMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** The generators' extensions, and the large steam machines' overclocks. */
public final class GeneratorSteamTest {
    private static final BlockPos PLAIN = new BlockPos(12, 30, 12);
    private static final BlockPos EXTENDED = new BlockPos(36, 30, 36);

    private GeneratorSteamTest() {}

    /** The auxiliary turbine array doubles a turbine's power and rotor wear, and its fuel lasts 1.2 times as long. */
    public static void turbine(GameTestHelper helper) {
        var definition = GeneratorMultiblock.ROCKET_LARGE_TURBINE.get();
        force(helper, PLAIN);
        force(helper, EXTENDED);
        var plain = turbine(helper, definition, PLAIN, false);
        var extended = turbine(helper, definition, EXTENDED, true);
        helper.assertTrue(plain.extensionMultiplier() == 1 && plain.extensionEfficiency() == 1, "No extension, no bonus");
        helper.assertTrue(extended.extensionMultiplier() == 2, "The extension must count");
        helper.assertValueEqual(extended.getOverclockVoltage(), 2 * plain.getOverclockVoltage(), "Twice the power");
        helper.assertValueEqual(extended.getTotalEfficiency(), (int) (plain.getTotalEfficiency() * 1.2), "Shown efficiency");

        var fuel = helper.getLevel().getServer().getRecipeManager().recipeMap()
                .byType((GTRecipeType) plain.getRecipeType()).stream().map(holder -> (GTRecipe) holder.value())
                .findFirst().orElseThrow();
        helper.startSequence().thenExecuteAfter(2, () -> {
            for (var turbine : java.util.List.of(plain, extended)) {
                for (var part : turbine.getParts()) {
                    if (part instanceof FluidHatchPartMachine hatch && hatch.tank.getHandlerIO() == IO.IN) {
                        hatch.tank.fill(GTMaterials.RocketFuel.getFluid(Integer.MAX_VALUE), FluidAction.EXECUTE);
                        break;
                    }
                }
            }
            var slow = plain.getOwnModifier(fuel).apply(fuel);
            var fast = extended.getOwnModifier(fuel).apply(fuel);
            helper.assertTrue(slow != null && fast != null, "Both turbines burn rocket fuel");
            helper.assertTrue(Math.abs(fast.duration - slow.duration * 1.2) <= 1.2,
                    "Expected 1.2 times " + slow.duration + " ticks, got " + fast.duration);
            plain.getRecipeLogic().findAndHandleRecipe();
            extended.getRecipeLogic().findAndHandleRecipe();
            helper.assertTrue(plain.getRecipeLogic().isWorking() && extended.getRecipeLogic().isWorking(),
                    "Both turbines start: " + plain.getRecipeLogic().getBestFailureReason() + ", " +
                            extended.getRecipeLogic().getBestFailureReason());
        }).thenWaitUntil(() -> helper.assertTrue(wear(plain) >= 2 && wear(extended) >= 4,
                "Both rotors wear: " + wear(plain) + ", " + wear(extended))).thenExecute(() ->
                helper.assertTrue(Math.abs(wear(extended) - 2 * wear(plain)) <= 2,
                        "Twice the wear, got " + wear(extended) + " against " + wear(plain))).thenSucceed();
    }

    /** A running turbine restores a Mending rotor with a magical coating for 100 mB of experience fluid a point. */
    public static void mending(GameTestHelper helper) {
        force(helper, PLAIN);
        var turbine = turbine(helper, GeneratorMultiblock.ROCKET_LARGE_TURBINE.get(), PLAIN, false);
        var magical = com.gregtechceu.gtceu.api.registry.GTRegistries.MATERIALS.stream()
                .filter(material -> material.hasFlag(com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags.MAGICAL) &&
                        material.hasProperty(com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey.ROTOR))
                .findFirst().orElseThrow();
        var rotor = GTItems.COATED_TURBINE_ROTOR.asStack();
        var behaviour = CoatedTurbineRotorBehaviour.getCoatedBehaviour(rotor);
        behaviour.setPartMaterial(rotor, GTMaterials.Titanium.get());
        CoatedTurbineRotorBehaviour.setCoatMaterial(rotor, magical);
        rotor.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 5);
        behaviour.applyRotorDamage(rotor, 200);
        holder(turbine).setRotorStack(rotor);
        int[] start = new int[1];
        FluidHatchPartMachine[] hatch = new FluidHatchPartMachine[1];
        helper.startSequence().thenExecuteAfter(2, () -> {
            hatch[0] = turbine.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(FluidHatchPartMachine.class::cast).filter(part -> part.tank.getHandlerIO() == IO.IN)
                    .findFirst().orElseThrow();
            hatch[0].tank.fill(GTMaterials.RocketFuel.getFluid(Integer.MAX_VALUE), FluidAction.EXECUTE);
            turbine.getRecipeLogic().findAndHandleRecipe();
            helper.assertTrue(turbine.getRecipeLogic().isWorking(), "The turbine starts: " +
                    turbine.getRecipeLogic().getBestFailureReason() + " with " + magical + ", rotor " +
                    holder(turbine).getRotorStack() + " " + holder(turbine).getRotorEfficiency() + "% " +
                    holder(turbine).getTotalPower() + "% " + turbine.getOverclockVoltage() + " EU/t");
            // The fuel is paid for, so the only hatch can hold experience for the rest of this recipe
            hatch[0].tank.setFluidInTank(0, new FluidStack(GTOFluids.XP_JUICE.get().getSource(), 5000));
            start[0] = wear(turbine);
            helper.assertTrue(start[0] > 50, "The rotor is worn");
            helper.assertTrue(turbine.getRecipeLogic().getMaxProgress() > 20, "The turbine runs past the next repair");
        }).thenWaitUntil(() -> helper.assertTrue(hatch[0].tank.getFluidInTank(0).isEmpty(),
                "The turbine uses up the experience, " + hatch[0].tank.getFluidInTank(0))).thenExecute(() ->
                // 5,000 mB restores 50, less the wear meanwhile
                helper.assertTrue(wear(turbine) < start[0] - 25, "Worn " + wear(turbine) + " from " + start[0]))
                .thenSucceed();
    }

    /** The auxiliary combustion chamber takes in three times the air and makes four times the power. */
    public static void engine(GameTestHelper helper) {
        var definition = GeneratorMultiblock.LARGE_SEMI_FLUID_GENERATOR.get();
        force(helper, PLAIN);
        force(helper, EXTENDED);
        var plain = (CombustionEngineMachine) MachinePortTest.form(helper, definition, PLAIN);
        var extended = (CombustionEngineMachine) MachinePortTest.formExtended(helper, definition, EXTENDED);
        helper.assertTrue(plain.isFormed() && !plain.isExtended(), "The plain generator forms");
        helper.assertTrue(extended.isFormed() && extended.isExtended(), "The extended generator forms: " +
                errors(extended));
        helper.assertFalse(extended.isIntakeObstructed(), "The chamber leaves the intakes clear");
        helper.assertValueEqual(extended.getOverclockVoltage(), 4 * plain.getOverclockVoltage(), "Four times the power");
        helper.succeedWhen(() -> {
            helper.assertValueEqual(air(plain) % CombustionEngineMachine.AIR_PER_SECOND, 0, "Plain intake");
            helper.assertTrue(air(plain) > 0 && air(extended) > 0 &&
                    air(extended) % (3 * CombustionEngineMachine.AIR_PER_SECOND) == 0,
                    "Three times the air: " + air(extended) + " against " + air(plain));
        });
    }

    private static int air(CombustionEngineMachine engine) {
        return engine.getAirTank().getFluidInTank(0).getAmount();
    }

    /** A large steam hatch sets the steam, its rate, the recipe voltage and how often a large machine may overclock. */
    public static void steam(GameTestHelper helper) {
        var machine = (BaseSteamMultiblockMachine) MachinePortTest.form(helper, MultiBlockA.LARGE_STEAM_MACERATOR.get(), PLAIN);
        helper.assertTrue(machine.isFormed(), "The Large Steam Macerator forms: " + errors(machine));
        var at = machine.getParts().stream().map(part -> part.self().getBlockPos())
                .filter(pos -> PartAbility.STEAM.isApplicable(helper.getLevel().getBlockState(pos).getBlock()))
                .findFirst().orElseThrow();
        place(helper, at, GTMachines.STEAM_HATCH.get());
        machine.checkAndFormStructure();
        machine.setOverclocks(3);
        helper.assertTrue(machine.isFormed() && machine.getMaxOverclocks() == 0 && machine.getOverclocks() == 0,
                "GregTech's steam hatch allows no overclock");
        long voltage = machine.getMaxRecipeVoltage();

        MachineDefinition[] hatches = { GTOMachines.LARGE_STEAM_HATCH.get(),
                GTOMachines.HIGH_PRESSURE_STEAM_INPUT_HATCH.get(), GTOMachines.SUPERCRITICAL_STEAM_INPUT_HATCH.get() };
        helper.startSequence().thenExecuteAfter(2, () -> {
            for (var definition : hatches) {
                var hatch = (LargeSteamHatchPartMachine) place(helper, at, definition);
                machine.checkAndFormStructure();
                helper.assertTrue(machine.isFormed(), definition.getId() + " forms: " + errors(machine));
                helper.assertTrue(machine.getMaxOverclocks() == hatch.o && machine.getConversionRate() == hatch.c &&
                        machine.getMaxRecipeVoltage() == voltage << hatch.o, definition.getId() + " sets the limits");
                machine.setOverclocks(99);
                helper.assertValueEqual(machine.getOverclocks(), hatch.o, "The hatch limits the overclocks");
            }
            // The hatch in place runs on supercritical steam
            var input = bus(machine, IO.IN);
            input.getInventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            var hatch = (LargeSteamHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), at);
            hatch.tank.fill(hatch.f.copyWithAmount(Integer.MAX_VALUE), FluidAction.EXECUTE);
            var recipe = helper.getLevel().getServer().getRecipeManager().recipeMap()
                    .byType((GTRecipeType) machine.getRecipeType()).stream().map(holder -> (GTRecipe) holder.value())
                    .filter(candidate -> com.gregtechceu.gtceu.api.recipe.RecipeHelper.matchRecipe(machine, candidate).isSuccess())
                    .findFirst().orElseThrow();
            machine.setOverclocks(0);
            var slow = machine.getOwnModifier(recipe).apply(recipe);
            machine.setOverclocks(2);
            var fast = machine.getOwnModifier(recipe).apply(recipe);
            helper.assertTrue(slow != null && fast != null && slow.parallels == fast.parallels && fast.parallels > 1,
                    "Overclocks come on top of the parallels");
            helper.assertValueEqual(fast.getInputEUt().getTotalEU(), 16 * slow.getInputEUt().getTotalEU(), "Two overclocks' power");
            helper.assertTrue(Math.abs(fast.duration - slow.duration / 4.0) <= 1, "Two overclocks' time: " + fast.duration +
                    " against " + slow.duration);
            int before = hatch.tank.getFluidInTank(0).getAmount();
            var logic = machine.getRecipeLogic();
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking(), "The macerator runs on supercritical steam: " + logic.getBestFailureReason());
            logic.serverTick();
            int used = before - hatch.tank.getFluidInTank(0).getAmount();
            long perTick = (long) Math.ceil(fast.getInputEUt().getTotalEU() * hatch.c);
            helper.assertTrue(used > 0 && used % perTick == 0, "Expected " + perTick + " mB a tick, used " + used);
        }).thenWaitUntil(() -> helper.assertFalse(bus(machine, IO.OUT).getInventory().getStackInSlot(0).isEmpty(),
                "The macerator delivers")).thenSucceed();
    }

    private static SteamItemBusPartMachine bus(MultiblockControllerMachine machine, IO io) {
        return machine.getParts().stream().filter(SteamItemBusPartMachine.class::isInstance)
                .map(SteamItemBusPartMachine.class::cast).filter(bus -> bus.getIo() == io).findFirst()
                .orElseThrow(() -> new IllegalStateException("No " + io + " bus"));
    }

    private static int wear(TurbineMachine turbine) {
        return TurbineRotorBehaviour.getBehaviour(holder(turbine).getRotorStack())
                .getPartDamage(holder(turbine).getRotorStack());
    }

    private static RotorHolderPartMachine holder(MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(RotorHolderPartMachine.class::isInstance)
                .map(RotorHolderPartMachine.class::cast).findFirst().orElseThrow();
    }

    private static TurbineMachine turbine(GameTestHelper helper, MultiblockMachineDefinition definition, BlockPos pos,
                                          boolean extended) {
        var turbine = extended ? MachinePortTest.formExtended(helper, definition, pos) :
                MachinePortTest.form(helper, definition, pos);
        if (!turbine.isFormed()) MachinePortTest.faceRotorHoldersOutward(helper, turbine);
        if (!turbine.isFormed()) {
            // The extension covers one side of the turbine, so the rotor goes on the other, in the dynamo's place
            swapRotorAndDynamo(helper, turbine);
            MachinePortTest.faceRotorHoldersOutward(helper, turbine);
        }
        helper.assertTrue(turbine.isFormed(), (extended ? "The extended turbine forms: " : "The turbine forms: ") + errors(turbine));
        turbine.getParts().stream().map(part -> part.self().getBlockPos())
                .filter(at -> PartAbility.MAINTENANCE.isApplicable(helper.getLevel().getBlockState(at).getBlock())).toList()
                .forEach(at -> place(helper, at, GTMachines.AUTO_MAINTENANCE_HATCH.get()));
        // The preview places the muffler in any hatch position, facing any way
        for (var part : java.util.List.copyOf(turbine.getParts())) {
            if (!PartAbility.MUFFLER.isApplicable(part.getDefinition().getBlock())) continue;
            for (var direction : Direction.values()) {
                if (!part.isFacingValid(direction) ||
                        !helper.getLevel().getBlockState(part.getBlockPos().relative(direction)).isAir()) continue;
                part.setFrontFacing(direction);
                break;
            }
        }
        turbine.checkAndFormStructure();
        helper.assertTrue(turbine.isFormed(), "The turbine forms again");
        var rotor = GTItems.TURBINE_ROTOR.asStack();
        TurbineRotorBehaviour.getBehaviour(rotor).setPartMaterial(rotor, GTMaterials.Titanium.get());
        holder(turbine).setRotorStack(rotor);
        holder(turbine).setRotorSpeed(holder(turbine).getMaxRotorHolderSpeed());
        return (TurbineMachine) turbine;
    }

    private static void swapRotorAndDynamo(GameTestHelper helper, MultiblockControllerMachine turbine) {
        var level = helper.getLevel();
        var center = turbine.getBlockPos();
        for (var pos : BlockPos.betweenClosed(center.offset(-4, -4, -4), center.offset(4, 4, 4))) {
            if (!(MetaMachine.getMachine(level, pos) instanceof RotorHolderPartMachine)) continue;
            for (var side : Direction.Plane.HORIZONTAL) {
                var other = pos.relative(side, 3);
                if (!PartAbility.OUTPUT_ENERGY.isApplicable(level.getBlockState(other).getBlock())) continue;
                var rotor = level.getBlockState(pos);
                var dynamo = level.getBlockState(other);
                level.setBlockAndUpdate(pos.immutable(), dynamo);
                level.setBlockAndUpdate(other, rotor);
                return;
            }
        }
        throw new IllegalStateException("The turbine has no dynamo across from its rotor holder");
    }

    /** Where the structure differs from its pattern, relative to the controller. */
    private static String errors(MultiblockControllerMachine machine) {
        if (machine.isFormed()) return "";
        var level = machine.getLevel();
        if (machine.getDefaultStructurePattern() instanceof dev.gtoceum.core.api.pattern.OptionalPattern optional) {
            // Of the layouts tried, the full one unmirrored says the most
            optional.expanded().checkPatternAt(level, machine.getDefaultPatternState(), machine.getBlockPos(),
                    machine.getFrontFacing(), machine.getUpwardsFacing(), false);
        }
        return machine.getDefaultPatternState().getErrors().stream().map(error -> error.pos()
                .subtract(machine.getBlockPos()).toShortString() + " holds " + level.getBlockState(error.pos()) +
                (error instanceof BlockMatchingError match ? ", needs " + match.getBlocks() : "")).toList() +
                " facing " + machine.getFrontFacing();
    }

    /** Structures a chunk away from the test need their chunks to tick. */
    private static void force(GameTestHelper helper, BlockPos pos) {
        var center = helper.absolutePos(pos);
        for (int x = (center.getX() - 8) >> 4; x <= (center.getX() + 8) >> 4; x++)
            for (int z = (center.getZ() - 8) >> 4; z <= (center.getZ() + 8) >> 4; z++)
                helper.getLevel().setChunkForced(x, z, true);
    }

    private static MetaMachine place(GameTestHelper helper, BlockPos pos, MachineDefinition definition) {
        helper.getLevel().setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        return MetaMachine.getMachine(helper.getLevel(), pos);
    }
}
