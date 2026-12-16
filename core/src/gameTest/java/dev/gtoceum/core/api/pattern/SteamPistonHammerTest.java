// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamItemBusPartMachine;

import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.machine.multiblock.part.LargeSteamHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SteamVentHatchMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;

/** The Steam Piston Hammer: its structure holds a sticky piston that has to face down, and it forges on steam. */
public final class SteamPistonHammerTest {

    public static void check(GameTestHelper helper) {
        var definition = MultiBlockA.STEAM_PISTON_HAMMER.get();
        var level = helper.getLevel();
        var controllerPos = new BlockPos(6, 3, 6);
        helper.setBlock(controllerPos, definition.getBlock());
        var controller = (MultiblockControllerMachine) MetaMachine.getMachine(level, helper.absolutePos(controllerPos));
        controller.setFrontFacing(Direction.NORTH);
        var piece = MultiBlockFileReader.piece("steam_piston_hammer").build();
        var front = controller.getFrontFacing();
        var up = controller.getUpwardsFacing();
        BlockPos anchor = null;
        List<BlockPos> offsets = new ArrayList<>();
        List<Character> symbols = new ArrayList<>();
        for (int z = 0; z < piece.aisles.size(); z++) {
            var rows = piece.aisles.get(z);
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    char symbol = rows[y].charAt(x);
                    if (symbol == ' ') continue;
                    var offset = BlockPos.ZERO.relative(piece.aisleDir.getRelativeFacing(front, up), z)
                            .relative(piece.stringDir.getRelativeFacing(front, up), y)
                            .relative(piece.charDir.getRelativeFacing(front, up), x);
                    if (symbol == 'S') anchor = offset;
                    offsets.add(offset);
                    symbols.add(symbol);
                }
            }
        }
        int parts = 0;
        for (int i = 0; i < offsets.size(); i++) {
            char symbol = symbols.get(i);
            if (symbol == 'S') continue;
            BlockState state = switch (symbol) {
                case 'A' -> switch (parts++) {
                    case 0 -> GTMachines.STEAM_IMPORT_BUS.get().getBlock().defaultBlockState();
                    case 1 -> GTMachines.STEAM_EXPORT_BUS.get().getBlock().defaultBlockState();
                    case 2 -> GTOMachines.STEAM_VENT_HATCH.get().getBlock().defaultBlockState();
                    default -> GTBlocks.CASING_BRONZE_BRICKS.get().defaultBlockState();
                };
                case 'B' -> ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.WroughtIron).defaultBlockState();
                case 'C' -> Blocks.STICKY_PISTON.defaultBlockState()
                        .setValue(BlockStateProperties.FACING, Direction.DOWN);
                case 'D' -> GTOMachines.LARGE_STEAM_HATCH.get().getBlock().defaultBlockState();
                case 'E' -> GTBlocks.CASING_BRONZE_BRICKS.get().defaultBlockState();
                case '#' -> Blocks.AIR.defaultBlockState();
                default -> throw new IllegalStateException("Unexpected symbol " + symbol);
            };
            level.setBlock(helper.absolutePos(controllerPos.offset(offsets.get(i).subtract(anchor))), state, 3);
        }
        controller.checkAndFormStructure();
        helper.assertTrue(controller.isFormed(), "The Steam Piston Hammer must form with its piston facing down: " +
                controller.getDefaultPatternState().getErrors());
        helper.assertTrue(controller.getParts().stream().anyMatch(SteamVentHatchMachine.class::isInstance),
                "The formed Steam Piston Hammer must have its Steam Vent Hatch");

        var input = controller.getParts().stream().filter(SteamItemBusPartMachine.class::isInstance)
                .map(SteamItemBusPartMachine.class::cast).filter(bus -> bus.getIo() == IO.IN).findFirst()
                .orElseThrow(() -> new IllegalStateException("The Steam Piston Hammer must have its input bus"));
        var output = controller.getParts().stream().filter(SteamItemBusPartMachine.class::isInstance)
                .map(SteamItemBusPartMachine.class::cast).filter(bus -> bus.getIo() == IO.OUT).findFirst()
                .orElseThrow(() -> new IllegalStateException("The Steam Piston Hammer must have its output bus"));
        var remainder = input.getInventory().insertItem(0, new ItemStack(Items.IRON_INGOT, 3), false);
        helper.assertTrue(remainder.isEmpty(), "The input bus must accept three iron ingots");
        var hatch = controller.getParts().stream().filter(LargeSteamHatchPartMachine.class::isInstance)
                .map(LargeSteamHatchPartMachine.class::cast).findFirst()
                .orElseThrow(() -> new IllegalStateException("The Steam Piston Hammer must have its steam hatch"));
        hatch.tank.fill(GTMaterials.Steam.getFluid(10000), IFluidHandler.FluidAction.EXECUTE);
        var logic = ((IRecipeLogicMachine) controller).getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking(), "The Steam Piston Hammer must run a forge hammer recipe: " +
                logic.getBestFailureReason());
        var plate = ChemicalHelper.get(TagPrefix.plate, GTMaterials.Iron);
        helper.succeedWhen(() -> {
            var result = output.getInventory().getStackInSlot(0);
            helper.assertTrue(input.getInventory().getStackInSlot(0).isEmpty(), "All three ingots must be consumed");
            helper.assertTrue(result.is(plate.getItem()) && result.getCount() == 2,
                    "The hammer must deliver two iron plates, got " + result);
        });
    }
}
