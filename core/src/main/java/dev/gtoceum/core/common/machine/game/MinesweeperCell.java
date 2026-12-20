// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/minesweeper/MinesweeperDisplayBlock.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Includes the block entity and the frame block's registration. Breaking a cell drops nothing.
package dev.gtoceum.core.common.machine.game;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** One cell of a Minesweeper board in the world. Use it to open the cell, or sneak and use it to set a flag. */
public final class MinesweeperCell extends Block implements EntityBlock {
    /** 0 is closed, 1 to 8 are numbers, 9 is empty, 10 a flag, 11 a mine and 12 the mine that went off. */
    public static final IntegerProperty STATE = IntegerProperty.create("state", 0, 12);

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GtoceumCore.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GtoceumCore.ID);
    public static final DeferredBlock<MinesweeperCell> CELL = BLOCKS.registerBlock("minesweeper_display",
            MinesweeperCell::new, () -> properties(0.8F));
    public static final DeferredBlock<Block> FRAME = BLOCKS.registerBlock("minesweeper_frame", Block::new, () -> properties(1));
    private static final Supplier<BlockEntityType<Entity>> ENTITY = ENTITIES.register("minesweeper_display",
            () -> new BlockEntityType<>(Entity::new, CELL.get()));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ENTITIES.register(bus);
    }

    private static BlockBehaviour.Properties properties(float strength) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(strength)
                .noLootTable().pushReaction(PushReaction.BLOCK);
    }

    public MinesweeperCell(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STATE, 0));
    }

    static int shown(int cell) {
        return switch (cell) {
            case MinesweeperRules.OPEN_EMPTY -> 9;
            case MinesweeperRules.FLAGGED -> 10;
            case MinesweeperRules.BOMB -> 11;
            case MinesweeperRules.DEATH_BOMB -> 12;
            default -> cell;
        };
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(STATE); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof Entity cell && cell.core != null
                && level.isLoaded(cell.core) && MetaMachine.getMachine(level, cell.core) instanceof MinesweeperMachine machine) {
            machine.click(pos, server, player.isSecondaryUseActive());
        }
        return InteractionResult.SUCCESS;
    }

    /** Remembers the machine that the cell belongs to. */
    static final class Entity extends BlockEntity {
        @Nullable BlockPos core;

        Entity(BlockPos pos, BlockState state) { super(ENTITY.get(), pos, state); }

        void setCore(BlockPos pos) {
            core = pos;
            setChanged();
        }

        @Override protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.storeNullable("core", BlockPos.CODEC, core);
        }

        @Override protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            core = input.read("core", BlockPos.CODEC).orElse(null);
        }
    }
}
