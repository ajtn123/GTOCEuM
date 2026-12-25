// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/GTOFluids.java
// and the fluid, fluid type and bucket parts of src/main/java/com/gtocore/common/fluid/,
// src/main/java/com/gtocore/common/data/GTOItems.java and GTOBlocks.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Fluids register through GTOCEuM Core's registrate, under gtoceum_core.
// - Gelid Cryotheum and Blazing Pyrotheum register through registrate as well, with the same IDs as GTOCore's deferred
//   registers. Their fluid classes and fluid types only set properties and textures, so they are registrate's
//   defaults with GTOCore's properties.
// - Their buckets, declared in GTOCore's GTOItems, are the fluids' registrate buckets.
// - The buckets are in the core's item tab, until the core has a fluid tab.
// - Names, block and bucket models and the experience tag are data written by scripts/core-port/gen_lang.py and
//   port_fluids.py. The experience tag is NeoForge's c:experience, which replaces forge:experience.
// - 26.1 picks the render layer from the textures, so the translucent render type is left out.
// - Cryo Fuel uses the pack's own still and flowing textures.
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.tterrag.registrate.builders.FluidBuilder;
import com.tterrag.registrate.util.entry.FluidEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.block.BlazingPyrotheumBlock;
import dev.gtoceum.core.common.block.GelidCryotheumBlock;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

public final class GTOFluids {

    private GTOFluids() {}

    static {
        REGISTRATE.creativeModeTab(GTOCreativeModeTabs.ITEM);
    }

    public static final FluidEntry<BaseFlowingFluid.Flowing> GELID_CRYOTHEUM = REGISTRATE
            .fluid("gelid_cryotheum", id("block/fluid/gelid_cryotheum"), id("block/fluid/gelid_cryotheum_flow"))
            .properties(p -> p.fallDistanceModifier(0.0F).canExtinguish(true).supportsBoating(true).canHydrate(true).motionScale(0.014D).temperature(0)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH))
            .fluidProperties(p -> p.explosionResistance(100.0f).tickRate(3))
            .source(BaseFlowingFluid.Source::new)
            .block(GelidCryotheumBlock::new).build()
            .bucket().properties(p -> p.craftRemainder(Items.BUCKET).stacksTo(1)).build()
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> BLAZING_PYROTHEUM = REGISTRATE
            .fluid("blazing_pyrotheum", id("block/fluid/blazing_pyrotheum"), id("block/fluid/blazing_pyrotheum_flow"))
            .properties(p -> p.fallDistanceModifier(0.0F).motionScale(0.014D).temperature(28000).lightLevel(15)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH))
            .fluidProperties(p -> p.explosionResistance(100.0f).tickRate(3))
            .source(BaseFlowingFluid.Source::new)
            .block(BlazingPyrotheumBlock::new).build()
            .bucket().properties(p -> p.craftRemainder(Items.BUCKET).stacksTo(1)).build()
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> NUTRIENT_DISTILLATION = fluid("nutrient_distillation")
            .properties(p -> p.density(1500).viscosity(3000))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> DEW_OF_THE_VOID = fluid("dew_of_the_void")
            .properties(p -> p.density(200).viscosity(1000).temperature(175))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> VAPOR_OF_LEVITY = fluid("vapor_of_levity")
            .properties(p -> p.density(-10).viscosity(100).temperature(5))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> HOOTCH = fluid("hootch")
            .properties(p -> p.density(900).viscosity(1000))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> FIRE_WATER = fluid("fire_water")
            .properties(p -> p.density(900).viscosity(1000).temperature(2000))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> XP_JUICE = fluid("xp_juice")
            .properties(p -> p.lightLevel(10).density(800).viscosity(1500))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> LIQUID_SUNSHINE = fluid("liquid_sunshine")
            .properties(p -> p.density(200).viscosity(400))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> CLOUD_SEED = fluid("cloud_seed")
            .properties(p -> p.density(500).viscosity(800))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> CLOUD_SEED_CONCENTRATED = fluid("cloud_seed_concentrated")
            .properties(p -> p.density(1000).viscosity(1200))
            .register();

    public static final FluidEntry<BaseFlowingFluid.Flowing> CRYO_FUEL = REGISTRATE
            .fluid("cryo_fuel", id("block/fluid/cryo_fuel"), id("block/fluid/cryo_fuel_flow"))
            .properties(p -> p.temperature(90).density(800).viscosity(500))
            .source(BaseFlowingFluid.Source::new).block().build().bucket().build().register();

    public static void init() {}

    /** A fluid with a source, a block and a bucket. Gases are told apart by their bucket model. */
    private static FluidBuilder<BaseFlowingFluid.Flowing, GTRegistrate> fluid(String name) {
        return REGISTRATE.fluid(name, id("block/fluid/fluid_" + name + "_still"), id("block/fluid/fluid_" + name + "_flowing"))
                .source(BaseFlowingFluid.Source::new)
                .block().build()
                .bucket().build();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GtoceumCore.ID, path);
    }
}
