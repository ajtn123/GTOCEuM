// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/data/machines/GeneratorMultiblock.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Compact structures with GregTech optical computation and energy hatches.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.common.data.translation.GTOMachineTooltipsA;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

public final class DysonMachines {
    private DysonMachines() {}
    public static void init() {}

    public static net.minecraft.network.chat.Component status(net.minecraft.server.level.ServerLevel level) {
        var state = DysonSphere.get(level).state(level);
        var line = net.minecraft.network.chat.Component.translatable("gtoceum_core.space.dyson_status",
                SpaceBody.galaxyOf(level.dimension()).name(), state.launches(), DysonSphere.LIMIT,
                state.damage(), state.power());
        var body = SpaceBody.of(level.dimension());
        if (body != null) line.append(net.minecraft.network.chat.Component.translatable(
                "gtoceum_core.space.dyson_distance", body.dysonDistance(), body.launchTicks(200),
                state.launches() == 0 ? 0 : body.receiverCWU(state.launches())));
        return line;
    }

    public static final MachineEntry<MultiblockMachineDefinition> SILO = register(false);
    public static final MachineEntry<MultiblockMachineDefinition> RECEIVER = register(true);

    private static MachineEntry<MultiblockMachineDefinition> register(boolean receiver) {
        var builder = receiver ? multiblock("dyson_sphere_receiving_station", null, DysonReceiver::new).generator()
                .tips(GTOMachineTooltipsA.dysonSphereReceivingStationTooltips)
                : multiblock("dyson_sphere_launch_silo", null, DysonSilo::new);
        var casing = receiver ? GTOBlocks.DYSON_RECEIVER_CASING : GTOBlocks.DYSON_DEPLOYMENT_CASING;
        var core = receiver ? GTOBlocks.DYSON_CONTROL_TOROID : GTOBlocks.DYSON_DEPLOYMENT_CORE;
        return builder.nonYAxisRotation().noRecipeModifier().block(casing)
                .recipeTypes(receiver ? GTORecipeTypes.DUMMY_RECIPES : GTORecipeTypes.DYSON_SPHERE_RECIPES)
                .structure(def -> Structure.root(Piece.start(RelativeDirection.RIGHT, RelativeDirection.UP, RelativeDirection.BACK)
                        .aisle("CCC", "C~C", "CTC").aisle("CCC", "CPC", "CCC").aisle("CCC", "CCC", "CCC").build())
                        .symbols(Symbols.create().where('~', controller(def)).where('P', blocks(core.get()))
                                .where('T', abilities(COMPUTATION_DATA_RECEPTION))
                                .where('C', blocks(casing.get())
                                        .or(abilities(receiver ? IMPORT_FLUIDS : IMPORT_ITEMS).setExactLimit(1))
                                        .or((receiver ? abilities(OUTPUT_ENERGY, OUTPUT_LASER, SUBSTATION_OUTPUT_ENERGY)
                                                : abilities(INPUT_ENERGY, INPUT_LASER)).setMinGlobalLimited(1)
                                                .setMaxGlobalLimited(receiver ? 8 : 1))))
                        .build())
                .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_robust_tungstensteel"),
                        GTCEu.id("block/multiblock/" + (receiver ? "fusion_reactor" : "implosion_compressor")))
                .register();
    }
}
