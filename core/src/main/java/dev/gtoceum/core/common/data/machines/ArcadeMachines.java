// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/data/GTOMachines.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Only the game machines, the Trading Station and the Virtual Coin Miner, with our own cabinet model and shorter tooltips.
package dev.gtoceum.core.common.data.machines;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.ae.CoreAE;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.pattern.MultiBlockFileReader;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.api.registry.GTOMachineBuilder;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;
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
import dev.gtoceum.core.common.machine.multiblock.electric.VirtualCoinMiner;
import dev.gtoceum.core.common.trade.TradingStationMachine;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;

import java.util.List;

import static com.gregtechceu.gtceu.api.multiblock.Predicates.abilities;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.blocks;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.controller;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.machine;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.registerTieredMachines;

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

    /** From LV to UV. The membership shop turns each one into the next. */
    public static final MachineEntry<MachineDefinition>[] TRADING_STATION = registerTieredMachines("trading_station",
            tier -> "泛银河系格雷科技贸易站 Tier " + tier, TradingStationMachine::new,
            (tier, builder) -> builder.nonYAxisRotation().tieredHullRenderer(GtoceumCore.id("block/arcade/trading_station"))
                    .tooltips(Component.translatable("gtoceum_core.trade.tip"), Component.translatable("gtoceum_core.trade.tip.card"),
                            Component.translatable("gtoceum_core.trade.tip.slots", TradingStationMachine.slots(tier)))
                    .register(),
            GTValues.tiersBetween(GTValues.LV, GTValues.UV));

    // Source: src/main/java/com/gtocore/common/data/machines/MultiBlockI.java
    public static final MachineEntry<MultiblockMachineDefinition> VIRTUAL_COIN_MINER = multiblock("virtual_coin_miner", "虚拟挖币机", VirtualCoinMiner::new)
            .nonYAxisRotation()
            .recipeTypes(GTORecipeTypes.DUMMY_RECIPES)
            .noRecipeModifier()
            .tooltips(tip("mines"), tip("dearer"), tip("coolant"), tip("energy"))
            .block(GTBlocks.ADVANCED_COMPUTER_CASING)
            .structure(definition -> Structure
                    .root(MultiBlockFileReader.piece("virtual_coin_miner").build())
                    .symbols(Symbols.create()
                            .where('A', blocks(GTBlocks.COMPUTER_CASING.get()))
                            .where('B', blocks(GTOBlocks.INSULATION_TILE_MECHANICAL_BLOCK.get()))
                            .where('C', blocks(GTBlocks.ADVANCED_COMPUTER_CASING.get()))
                            .where('D', blocks(GTOBlocks.COOLANT_PIPE_CASING.get()))
                            .wherePart('E', blocks(GTBlocks.ADVANCED_COMPUTER_CASING.get())
                                    .or(abilities(PartAbility.IMPORT_FLUIDS).setMinGlobalLimited(1))
                                    .or(abilities(PartAbility.EXPORT_ITEMS).setMinGlobalLimited(1))
                                    .or(abilities(PartAbility.COMPUTATION_DATA_RECEPTION).setExactLimit(1))
                                    .or(abilities(PartAbility.INPUT_ENERGY).setExactLimit(1))
                                    .or(abilities(PartAbility.MAINTENANCE).setExactLimit(1)))
                            .where('F', GTOPredicates.light())
                            .where('G', blocks(GTBlocks.FILTER_CASING.get()))
                            .where('H', blocks(GTBlocks.COMPUTER_HEAT_VENT.get()))
                            .where('I', blocks(GTOBlocks.IRIDIUM_CASING.get()))
                            .where('J', blocks(GTOBlocks.OPTICAL_DYNAMIC_COATING_INSTRUMENT_PROTECTIVE_SHIELD_GLASS.get()))
                            .where('K', blocks(GTOBlocks.COMPONENT_ASSEMBLY_LINE_CASING_LUV.get()))
                            .where('L', blocks(CoreAE.STORAGE.get(2).get()))
                            .where('M', blocks(GTOBlocks.COMPONENT_ASSEMBLY_LINE_CASING_ZPM.get()))
                            .where('N', blocks(GTBlocks.CLEANROOM_GLASS.get()))
                            .where('O', blocks(GTBlocks.HIGH_POWER_CASING.get()))
                            .where('P', controller(definition)))
                    .build())
            .sidedWorkableCasingRenderer(GTCEu.id("block/casings/hpca/advanced_computer_casing"),
                    GTCEu.id("block/multiblock/research_station"))
            .register();

    private static Component tip(String key) { return Component.translatable("gtoceum_core.machine.virtual_coin_miner.tip." + key); }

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
