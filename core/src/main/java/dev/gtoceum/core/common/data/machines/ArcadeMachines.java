// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/data/GTOMachines.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Only the game machines, with our own cabinet model and shorter tooltips.
package dev.gtoceum.core.common.data.machines;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.registry.GTOMachineBuilder;
import dev.gtoceum.core.common.machine.game.Game2048Machine;
import dev.gtoceum.core.common.machine.game.Game24Machine;
import dev.gtoceum.core.common.machine.game.GameMachine;
import dev.gtoceum.core.common.machine.game.JustGet10Machine;
import dev.gtoceum.core.common.machine.game.KlotskiMachine;
import dev.gtoceum.core.common.machine.game.MinesweeperCell;
import dev.gtoceum.core.common.machine.game.MinesweeperMachine;
import dev.gtoceum.core.common.machine.game.NumberPuzzleMachine;
import dev.gtoceum.core.common.machine.game.SlideyMachine;
import dev.gtoceum.core.common.machine.game.SlotMachine;
import dev.gtoceum.core.common.machine.game.SlotMachineRules;
import dev.gtoceum.core.common.machine.game.SokobanMachine;
import dev.gtoceum.core.common.machine.game.SudokuMachine;
import dev.gtoceum.core.common.machine.game.TetrisMachine;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;

import java.util.List;

import static dev.gtoceum.core.api.registry.MachineRegisterUtils.machine;

/** Machines to play on. They need no energy. */
public final class ArcadeMachines {
    private ArcadeMachines() {}

    private static final VoxelShape CABINET = Shapes.or(
            Shapes.box(0, 0, 0, 1, 2 / 16.0, 1),
            Shapes.box(1 / 16.0, 2 / 16.0, 0, 15 / 16.0, 23 / 16.0, 15 / 16.0),
            Shapes.box(0.5 / 16, 23 / 16.0, 0.5 / 16, 15.5 / 16, 24.5 / 16, 15.5 / 16));

    public static final MachineEntry<MachineDefinition> SLOT_MACHINE = cabinet("slot_machine", "老虎机",
            info -> new SlotMachine(info, SlotMachineRules.CLASSIC));
    public static final MachineEntry<MachineDefinition> WIDE_SLOT_MACHINE = cabinet("wide_slot_machine", "宽幅老虎机",
            info -> new SlotMachine(info, SlotMachineRules.WIDE));
    public static final MachineEntry<MachineDefinition> JUST_GET_10 = cabinet("just_get_10_game_machine", "合成UHV游戏机", JustGet10Machine::new);
    public static final MachineEntry<MachineDefinition> GAME_2048 = cabinet("game_2048_machine", "电路2048游戏机", Game2048Machine::new);
    public static final MachineEntry<MachineDefinition> GAME_24 = cabinet("game_24_machine", "24点游戏机", Game24Machine::new);
    public static final MachineEntry<MachineDefinition> NUMBER_PUZZLE = cabinet("number_puzzle_machine", "数字华容道游戏机", NumberPuzzleMachine::new);
    public static final MachineEntry<MachineDefinition> KLOTSKI = cabinet("klotski_machine", "经典华容道游戏机", KlotskiMachine::new);
    public static final MachineEntry<MachineDefinition> TETRIS = cabinet("tetris_machine", "俄罗斯方块游戏机", TetrisMachine::new);
    public static final MachineEntry<MachineDefinition> SLIDEY = cabinet("slidey_machine", "土耳其方块游戏机", SlideyMachine::new);
    public static final MachineEntry<MachineDefinition> SUDOKU = cabinet("sudoku_machine", "数独游戏机", SudokuMachine::new);
    public static final MachineEntry<MachineDefinition> SOKOBAN = cabinet("sokoban_machine", "推箱子游戏机", SokobanMachine::new);
    public static final MachineEntry<MachineDefinition> MINESWEEPER_CORE =
            game("minesweeper_core", "扫雷核心方块", MinesweeperMachine::new).register();

    /** In the order in which the Trading Station sells them. */
    public static final List<MachineEntry<MachineDefinition>> ALL = List.of(SLOT_MACHINE, WIDE_SLOT_MACHINE, JUST_GET_10,
            GAME_2048, GAME_24, NUMBER_PUZZLE, KLOTSKI, TETRIS, SLIDEY, SUDOKU, SOKOBAN, MINESWEEPER_CORE);

    private static <M extends MetaMachine> MachineEntry<MachineDefinition> cabinet(String id, String cn, MachineInstanceFactory<M> factory) {
        return game(id, cn, factory).shape(CABINET).blockProp(BlockBehaviour.Properties::noOcclusion).register();
    }

    private static <M extends MetaMachine> GTOMachineBuilder game(String id, String cn, MachineInstanceFactory<M> factory) {
        return machine(id, cn, factory).tier(GTValues.LV).nonYAxisRotation()
                .tieredHullRenderer(GtoceumCore.id("block/arcade/" + id))
                .tooltips(GameMachine.text("tip." + id), GameMachine.text("tip." + id + ".pay"));
    }

    public static void init(IEventBus bus) { MinesweeperCell.register(bus); }
}
