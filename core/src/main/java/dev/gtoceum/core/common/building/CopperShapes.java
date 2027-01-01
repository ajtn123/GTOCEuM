// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import dev.gtoceum.core.common.building.BuildingFamily.Form;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.WeatheringCopper.WeatherState;
import net.minecraft.world.level.block.WeatheringCopperFullBlock;
import net.minecraft.world.level.block.WeatheringCopperSlabBlock;
import net.minecraft.world.level.block.WeatheringCopperStairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/** Unwaxed copper ages. The generated NeoForge data maps also support honeycomb and axes. */
final class CopperShapes {
    private CopperShapes() {}

    static Block create(Form form, Block source, WeatherState age, Properties properties) {
        if (age != WeatherState.OXIDIZED) properties.randomTicks();
        return switch (form) {
            case BLOCK -> new WeatheringCopperFullBlock(age, properties);
            case STAIRS -> new WeatheringCopperStairBlock(age, source.defaultBlockState(), properties);
            case SLAB -> new WeatheringCopperSlabBlock(age, properties);
            case VERTICAL_SLAB -> new Vertical(age, properties);
            case QUARTER_SLAB -> new Quarter(source.defaultBlockState(), age, properties);
            case WALL -> new Wall(age, properties);
            case BUTTON -> new Button(age, properties);
            case PRESSURE_PLATE -> new Plate(age, properties);
            default -> throw new IllegalArgumentException("Unsupported copper shape " + form);
        };
    }

    private static final class Vertical extends VerticalSlabBlock implements WeatheringCopper {
        private final WeatherState age;

        Vertical(WeatherState age, Properties properties) {
            super(properties);
            this.age = age;
        }

        @Override public WeatherState getAge() { return age; }
        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            changeOverTime(state, level, pos, random);
        }
    }

    private static final class Quarter extends QuarterSlabBlock implements WeatheringCopper {
        private final WeatherState age;

        Quarter(BlockState baseState, WeatherState age, Properties properties) {
            super(baseState, properties);
            this.age = age;
        }

        @Override public WeatherState getAge() { return age; }
        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            changeOverTime(state, level, pos, random);
        }
    }

    private static final class Wall extends BuildingWallBlock implements WeatheringCopper {
        private final WeatherState age;

        Wall(WeatherState age, Properties properties) {
            super(properties);
            this.age = age;
        }

        @Override public WeatherState getAge() { return age; }
        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            changeOverTime(state, level, pos, random);
        }
    }

    // A scheduled release is keyed by block ID. Oxidizing, waxing or scraping a pressed control changes it.
    static class CopperButton extends ButtonBlock {
        CopperButton(Properties properties) {
            super(BlockSetType.COPPER, 20, properties);
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
            super.onPlace(state, level, pos, oldState, movedByPiston);
            if (!oldState.is(this) && state.getValue(POWERED)) level.scheduleTick(pos, this, 20);
        }
    }

    static class CopperPlate extends PressurePlateBlock {
        CopperPlate(Properties properties) {
            super(BlockSetType.COPPER, properties);
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
            super.onPlace(state, level, pos, oldState, movedByPiston);
            if (!oldState.is(this) && state.getValue(POWERED)) level.scheduleTick(pos, this, getPressedTime());
        }
    }

    private static final class Button extends CopperButton implements WeatheringCopper {
        private final WeatherState age;

        Button(WeatherState age, Properties properties) {
            super(properties);
            this.age = age;
        }

        @Override public WeatherState getAge() { return age; }
        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            changeOverTime(state, level, pos, random);
        }
    }

    private static final class Plate extends CopperPlate implements WeatheringCopper {
        private final WeatherState age;

        Plate(WeatherState age, Properties properties) {
            super(properties);
            this.age = age;
        }

        @Override public WeatherState getAge() { return age; }
        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            changeOverTime(state, level, pos, random);
        }
    }
}
