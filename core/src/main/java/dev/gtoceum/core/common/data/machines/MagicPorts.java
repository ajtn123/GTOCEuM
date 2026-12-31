// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/data/machines/ManaMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Source hatches and the converter are the core's own. The stations, extract hatches, tank and condenser use
// GregTech Modern 8's models, screens and tiers.
package dev.gtoceum.core.common.data.machines;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.common.mui.GTSingleblockMachinePanels;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.machine.part.GTOPartAbility;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.mana.CelestialCondenserMachine;
import dev.gtoceum.core.common.machine.mana.MEManaInterface;
import dev.gtoceum.core.common.machine.mana.ElvenPortalMachine;
import dev.gtoceum.core.common.machine.mana.ManaExtractHatchPartMachine;
import dev.gtoceum.core.common.machine.mana.ManaHatchPartMachine;
import dev.gtoceum.core.common.machine.mana.ManaSourceConverter;
import dev.gtoceum.core.common.machine.mana.ManaStationMachine;
import dev.gtoceum.core.common.machine.mana.SuperManaTankMachine;
import dev.gtoceum.core.integration.magic.BotaniaHatches;
import dev.gtoceum.core.integration.magic.SourceHatches;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.machine;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.registerTieredMachines;

public final class MagicPorts {
    public static final MachineEntry<MachineDefinition>[] SOURCE_INPUT_HATCH = sourceHatches(IO.IN);
    public static final MachineEntry<MachineDefinition>[] SOURCE_OUTPUT_HATCH = sourceHatches(IO.OUT);

    public static final MachineEntry<MachineDefinition> MANA_TO_SOURCE_CONVERTER = machine(
            "mana_to_source_converter", "魔力转源质转换器", ManaSourceConverter::new)
            .langValue("Mana-to-Source Converter")
            .tier(LV)
            .tooltips(Component.translatable("gtoceum_core.magic.mana_to_source_converter"))
            .allRotation()
            .overlayTieredHullRenderer("energy_hatch.output_64a")
            .register();

    public static final MachineEntry<MachineDefinition>[] MANA_EXTRACT_HATCH = registerTieredMachines(
            "mana_extract_hatch", null, ManaExtractHatchPartMachine::new,
            (tier, builder) -> builder.langValue(VN[tier] + " Mana Extract Hatch")
                    .allRotation()
                    .abilities(GTOPartAbility.EXTRACT_MANA)
                    .tooltips(Component.translatable("gtoceum_core.magic.mana_extract_hatch",
                            FormattingUtil.formatNumbers(4 * V[tier])))
                    .overlayTieredHullRenderer("energy_hatch.input_64a")
                    .register(), GTMachineUtils.ELECTRIC_TIERS);

    public static final MachineEntry<MachineDefinition> PULSE_CORE = machine(
            "pulse_core", "脉冲核心", com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine::new)
            .langValue("Pulse Core").tier(EV).allRotation().overlayTieredHullRenderer("energy_hatch.input_64a")
            .register();

    public static final MachineEntry<MachineDefinition> EXP_OBELISK = machine(
            "exp_obelisk", "经验方尖碑", dev.gtoceum.core.common.machine.mana.ExperienceObelisk::new)
            .langValue("Experience Obelisk").tier(LV).allRotation()
            .overlayTieredHullRenderer("fluid_hatch.export").register();

    public static final MachineEntry<MachineDefinition> VILLAGE_TRADING_STATION = machine(
            "village_trading_station", "村民交易站",
            dev.gtoceum.core.common.machine.noenergy.VillageTradingStationMachine::new)
            .langValue("Village Trading Station")
            .tooltips(Component.translatable("gtoceum_core.trading.hint"))
            .tier(EV).allRotation().overlayTieredHullRenderer("item_bus.import")
            .register();

    public static final MachineEntry<MachineDefinition> SUPER_MANA_TANK = machine(
            "super_mana_tank", "超级魔力缸", SuperManaTankMachine::new)
            .langValue("Super Mana Tank")
            .tier(LV)
            .allRotation()
            .tooltips(Component.translatable("gtoceum_core.magic.super_mana_tank.0"),
                    Component.translatable("gtoceum_core.magic.super_mana_tank.1"))
            .tooltipBuilder(MagicPorts::storedMana)
            .overlayTieredHullRenderer("energy_hatch.output_64a")
            .register();

    public static final MachineEntry<MachineDefinition> ME_MANA_INTERFACE = machine(
            "me_mana_interface", "ME魔力接口", MEManaInterface::new)
            .langValue("ME Mana Interface")
            .tier(ZPM)
            .allRotation()
            .tooltips(Component.translatable("gtoceum_core.magic.me_mana_interface.0"),
                    Component.translatable("gtoceum_core.magic.me_mana_interface.1"))
            .tooltipBuilder(MagicPorts::storedMana)
            .overlayTieredHullRenderer("energy_hatch.output_64a")
            .register();

    // Single blocks that run one crafting station's recipes on mana alone.
    public static final MachineEntry<MachineDefinition> PURE_DAISY_STATION =
            station("pure_daisy", "Pure Daisy", LV, GTORecipeTypes.PURE_DAISY_RECIPES, "autoclave");
    public static final MachineEntry<MachineDefinition> MANA_POOL_STATION =
            station("mana_pool", "Mana Pool", ZPM, GTORecipeTypes.MANA_POOL_RECIPES, "chemical_bath");
    public static final MachineEntry<MachineDefinition> PETAL_APOTHECARY_STATION =
            station("petal_apothecary", "Petal Apothecary", LV, GTORecipeTypes.PETAL_APOTHECARY_RECIPES, "mixer");
    public static final MachineEntry<MachineDefinition> RUNIC_ALTAR_STATION =
            station("runic_altar", "Runic Altar", HV, GTORecipeTypes.RUNIC_ALTAR_RECIPES, "laser_engraver");
    public static final MachineEntry<MachineDefinition> TERRA_PLATE_STATION =
            station("terra_plate", "Terrestrial Agglomeration Plate", EV, GTORecipeTypes.TERRA_PLATE_RECIPES, "forming_press");
    public static final MachineEntry<MachineDefinition> PEDESTAL_STATION =
            station("pedestal", "Pedestal", MV, GTORecipeTypes.PEDESTAL_RECIPES, "forge_hammer");
    public static final MachineEntry<MachineDefinition> IMBUEMENT_CHAMBER_STATION =
            station("imbuement_chamber", "Imbuement Chamber", LV, GTORecipeTypes.IMBUEMENT_CHAMBER_RECIPES, "brewery");
    public static final MachineEntry<MachineDefinition> ENCHANTING_APPARATUS_STATION =
            station("enchanting_apparatus", "Enchanting Apparatus", HV, GTORecipeTypes.ENCHANTING_APPARATUS_RECIPES, "assembler");

    // Inside Botania's portal frame this station is also the gate to Alfheim.
    public static final MachineEntry<MachineDefinition> ELVEN_PORTAL_STATION = machine(
            "elven_portal", null, info -> new ElvenPortalMachine(info, ZPM))
            .langValue("Elven Portal Station")
            .tier(ZPM)
            .nonYAxisRotation()
            .recipeType(GTORecipeTypes.ELVEN_PORTAL_RECIPES)
            .ui(GTSingleblockMachinePanels.GENERAL_MACHINE)
            .noRecipeModifier()
            .tooltips(Component.translatable("gtoceum_core.magic.mana_station"),
                    Component.translatable("gtoceum_core.magic.elven_portal.0"),
                    Component.translatable("gtoceum_core.magic.elven_portal.1"),
                    Component.translatable("gtoceum_core.magic.elven_portal.2"))
            .workableTieredHullRenderer(GTCEu.id("block/machines/scanner"))
            .register();

    public static final MachineEntry<MachineDefinition> CELESTIAL_CONDENSER = machine(
            "celestial_condenser", "苍穹凝聚器", CelestialCondenserMachine::new)
            .langValue("Celestial Condenser")
            .tier(HV)
            .nonYAxisRotation()
            .recipeType(GTORecipeTypes.CELESTIAL_CONDENSER_RECIPES)
            .ui(GTSingleblockMachinePanels.GENERAL_MACHINE)
            .recipeModifier(CelestialCondenserMachine.LIGHT, true)
            .tooltips(Component.translatable("gtoceum_core.machine.celestial_condenser.tooltip.0"),
                    Component.translatable("gtoceum_core.machine.celestial_condenser.tooltip.1"),
                    Component.translatable("gtoceum_core.machine.celestial_condenser.tooltip.2"))
            .workableTieredHullRenderer(GTCEu.id("block/machines/gas_collector"))
            .register();

    private static void storedMana(ItemStack stack, List<Component> lines) {
        long stored = SuperManaTankMachine.stored(stack);
        if (stored > 0) lines.add(Component.translatable("gtoceum_core.magic.stored_mana", FormattingUtil.formatNumbers(stored)));
    }

    private static MachineEntry<MachineDefinition> station(String name, String label, int tier,
            GTRecipeTypeEntry type, String overlay) {
        return machine(name, null, info -> new ManaStationMachine(info, tier))
                .langValue(label + " Station")
                .tier(tier)
                .nonYAxisRotation()
                .recipeType(type)
                .ui(GTSingleblockMachinePanels.GENERAL_MACHINE)
                .noRecipeModifier()
                .tooltips(Component.translatable("gtoceum_core.magic.mana_station"))
                .workableTieredHullRenderer(GTCEu.id("block/machines/" + overlay))
                .register();
    }

    public static void init(IEventBus bus) {
        bus.addListener(MagicPorts::registerCapabilities);
        if (ModList.get().isLoaded("ars_nouveau"))
            bus.addListener((net.neoforged.neoforge.event.AddPackFindersEvent event) ->
                    event.addPackFinders(dev.gtoceum.core.GtoceumCore.id("magic/source"),
                            net.minecraft.server.packs.PackType.SERVER_DATA, Component.translatable("pack.gtoceum_core.source_gems"),
                            net.minecraft.server.packs.repository.PackSource.BUILT_IN, true,
                            net.minecraft.server.packs.repository.Pack.Position.TOP));
    }

    private static MachineEntry<MachineDefinition>[] sourceHatches(IO io) {
        boolean input = io == IO.IN;
        return registerTieredMachines(input ? "source_input_hatch" : "source_output_hatch", null,
                (info, tier) -> new ManaHatchPartMachine(info, tier, io, true),
                (tier, builder) -> builder.langValue(VN[tier] + (input ? " Source Input Hatch" : " Source Output Hatch"))
                        .allRotation()
                        .abilities(input ? GTOPartAbility.INPUT_MANA : GTOPartAbility.OUTPUT_MANA)
                        .overlayTieredHullRenderer(input ? "energy_hatch.input_64a" : "energy_hatch.output_64a")
                        .register(), GTMachineUtils.ELECTRIC_TIERS);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        if (ModList.get().isLoaded("botania")) {
            dev.gtoceum.core.integration.magic.PulseReceiver.register(event);
            BotaniaHatches.register(event, blocks(ManaMachine.MANA_INPUT_HATCH, ManaMachine.MANA_OUTPUT_HATCH,
                    ManaMachine.MANA_GENERATOR, ManaMachine.PRIMITIVE_MAGIC_ENERGY));
            BotaniaHatches.register(event, MANA_TO_SOURCE_CONVERTER.getBlock(), SUPER_MANA_TANK.getBlock(),
                    ME_MANA_INTERFACE.getBlock(),
                    PURE_DAISY_STATION.getBlock(), MANA_POOL_STATION.getBlock(), PETAL_APOTHECARY_STATION.getBlock(),
                    RUNIC_ALTAR_STATION.getBlock(), TERRA_PLATE_STATION.getBlock(), PEDESTAL_STATION.getBlock(),
                    IMBUEMENT_CHAMBER_STATION.getBlock(), ENCHANTING_APPARATUS_STATION.getBlock(),
                    ELVEN_PORTAL_STATION.getBlock());
        }
        if (ModList.get().isLoaded("ars_nouveau")) {
            SourceHatches.register(event, blocks(SOURCE_INPUT_HATCH, SOURCE_OUTPUT_HATCH));
            SourceHatches.register(event, MANA_TO_SOURCE_CONVERTER.getBlock(), SUPER_MANA_TANK.getBlock(),
                    ME_MANA_INTERFACE.getBlock());
        }
    }

    @SafeVarargs
    private static Block[] blocks(MachineEntry<MachineDefinition>[]... groups) {
        return Arrays.stream(groups).flatMap(Arrays::stream).filter(Objects::nonNull)
                .map(MachineEntry::getBlock).toArray(Block[]::new);
    }
}
