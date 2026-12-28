// Adapted from GTOCore c63ceb70, src/main/java/com/gtocore/common/data/GTOFluids.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Ported the four magical fluids to GT material registrations. Industrial fluids live in Chemistry.
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.fluids.FluidBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import net.minecraft.resources.Identifier;

import dev.gtoceum.core.GtoceumCore;

import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags.DISABLE_DECOMPOSITION;
import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/** Magical and experience fluids. Industrial materials are registered by GregTech Chemistry. */
public final class GTOFluids {
    public static final MaterialRegistryEntry DEW_OF_THE_VOID = liquid("dew_of_the_void", 0x30203f,
            new FluidBuilder().density(200).viscosity(1000).temperature(175));
    public static final MaterialRegistryEntry VAPOR_OF_LEVITY = liquid("vapor_of_levity", 0xddf2ff,
            new FluidBuilder().density(-10).viscosity(100).temperature(5));
    public static final MaterialRegistryEntry XP_JUICE = liquid("xp_juice", 0x9ae429,
            new FluidBuilder().luminosity(10).density(800).viscosity(1500));
    public static final MaterialRegistryEntry LIQUID_SUNSHINE = liquid("liquid_sunshine", 0xffde37,
            new FluidBuilder().density(200).viscosity(400));

    private GTOFluids() {}

    public static void init() {}

    private static MaterialRegistryEntry liquid(String name, int color, FluidBuilder fluid) {
        String base = "block/fluid/fluid_" + name;
        return REGISTRATE.material(name, builder -> builder.color(color).flags(DISABLE_DECOMPOSITION)
                .liquid(fluid.block().flow(5, 100).disableColor().sprites(
                        Identifier.fromNamespaceAndPath(GtoceumCore.ID, base + "_still"),
                        Identifier.fromNamespaceAndPath(GtoceumCore.ID, base + "_flowing"))));
    }
}
