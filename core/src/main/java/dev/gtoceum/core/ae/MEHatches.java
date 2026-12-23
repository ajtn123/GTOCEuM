// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/data/machines/GTAEMachines.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Register through GregTech Modern 8's registrate, without the deprecated IDs. The parts share GregTech's
// ME hatch models.
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.CoreRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;

final class MEHatches {
    /** The storage access hatches besides the plain one. */
    static final List<MachineEntry<?>> STORAGE = new ArrayList<>();
    static MachineEntry<?> ENERGY;
    private static final Map<MachineEntry<?>, Integer> PATTERN_BUFFERS = new LinkedHashMap<>();

    private MEHatches() {}

    static int patternSlots(Block block) {
        for (var entry : PATTERN_BUFFERS.entrySet()) if (entry.getKey().getBlock() == block) return entry.getValue();
        return 0;
    }

    static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(CoreAE.id(id));
    }

    static void register() {
        String copy = "gtceu.machine.me.copy_paste.tooltip";
        part("me_tag_filter_input_bus_v2", "ME Tag Filter Input Bus", GTValues.EV, "me_input_bus",
                TagFilterHatches.InputBus::new, "gtceu.machine.item_bus.import.tooltip", "gtoceum_core.ae.tag_filter.input", copy)
                .abilities(PartAbility.IMPORT_ITEMS).register();
        part("me_tag_filter_input_hatch_v2", "ME Tag Filter Input Hatch", GTValues.EV, "me_input_hatch",
                TagFilterHatches.InputHatch::new, "gtceu.machine.fluid_hatch.import.tooltip", "gtoceum_core.ae.tag_filter.input", copy)
                .abilities(PartAbility.IMPORT_FLUIDS).register();
        part("me_tag_filter_stock_bus_v2", "ME Tag Filter Stock Bus", GTValues.EV, "me_input_bus",
                TagFilterHatches.StockBus::new, "gtceu.machine.item_bus.import.tooltip", "gtoceum_core.ae.tag_filter.stock", copy)
                .abilities(PartAbility.IMPORT_ITEMS).register();
        part("me_tag_filter_stock_hatch_v2", "ME Tag Filter Stock Hatch", GTValues.EV, "me_input_hatch",
                TagFilterHatches.StockHatch::new, "gtceu.machine.fluid_hatch.import.tooltip", "gtoceum_core.ae.tag_filter.stock", copy)
                .abilities(PartAbility.IMPORT_FLUIDS).register();
        part("me_requestable_input_bus_machine_v2", "ME Requestable Input Bus", GTValues.LuV, "me_input_bus",
                RequestHatches.Bus::new, "gtceu.machine.item_bus.import.tooltip", "gtoceum_core.ae.requestable", copy)
                .abilities(PartAbility.IMPORT_ITEMS).register();
        part("me_requestable_input_hatch_machine_v2", "ME Requestable Input Hatch", GTValues.LuV, "me_input_hatch",
                RequestHatches.Hatch::new, "gtceu.machine.fluid_hatch.import.tooltip", "gtoceum_core.ae.requestable", copy)
                .abilities(PartAbility.IMPORT_FLUIDS).register();
        part("me_input_buffer_part_machine_v2", "ME Pattern-Configurable Input Buffer", GTValues.LuV, "me_buffer_hatch",
                InputBuffer::new, "gtceu.machine.dual_hatch.import.tooltip", "gtoceum_core.ae.input_buffer.0",
                "gtoceum_core.ae.input_buffer.1")
                .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS).register();
        part("me_export_buffer_v2", "ME Export Buffer", GTValues.LuV, "me_output_bus",
                ExportBuffer::new, "gtceu.machine.dual_hatch.export.tooltip", "gtceu.machine.me.export.tooltip")
                .abilities(PartAbility.EXPORT_ITEMS, PartAbility.EXPORT_FLUIDS).register();
        part("me_muffler_hatch_v2", "ME Muffler Hatch", GTValues.LuV, "me_output_bus",
                MufflerHatch::new, "gtceu.machine.muffler_hatch.tooltip.0", "gtoceum_core.ae.muffler")
                .abilities(PartAbility.MUFFLER).register();
        storage("me_big_storage_access_hatch", "ME Big Storage Access Hatch", GTValues.IV, "big", StorageHatch.Big::new);
        storage("me_io_storage_access_hatch", "ME IO Port Hatch", GTValues.EV, "io", StorageHatch.Port::new);
        storage("me_configurable_storage_access_hatch", "Configurable Storage Access Hatch", GTValues.EV, "configurable",
                StorageHatch.Configurable::new);
        ENERGY = part("me_energy_access_hatch", "ME Energy Access Hatch", GTValues.EV, "me_output_hatch",
                EnergyAccessHatch::new, "gtoceum_core.ae.energy_access").register();
        EnergyAccessHatch.registerSubstation();
        part("me_void_box", "ME Void Box", GTValues.MV, "me_output_bus",
                VoidBox::new, "gtoceum_core.ae.void_box.0", "gtoceum_core.ae.void_box.1").register();
        if (ModList.get().isLoaded("extendedae")) {
            part("infinite_resource_provider", "Infinite Resource Provider", GTValues.MV, "me_input_bus",
                    info -> new InfiniteProvider(info), "gtoceum_core.ae.infinite_provider").register();
        }
        extended("me_extend_pattern_buffer_v2", "ME Extend Pattern Buffer", GTValues.UV, 108);
        extended("me_extend_pattern_buffer_ultra_v2", "ME Extend Pattern Buffer Ultra", GTValues.UHV, 324);
    }

    private static void storage(String id, String name, int tier, String kind,
            Function<BlockEntityCreationInfo, MetaMachine> factory) {
        STORAGE.add(part(id, name, tier, "me_buffer_hatch", factory, "gtoceum_core.ae.storage." + kind + ".tooltip",
                "gtoceum_core.ae.storage.tooltip").register());
    }

    private static void extended(String id, String name, int tier, int patterns) {
        PATTERN_BUFFERS.put(part(id, name, tier, "me_buffer_hatch", info -> new ExtendedPatternBuffer(info, patterns))
                .tooltips(Component.translatable("gtoceum_core.ae.pattern_slots", patterns))
                .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS).register(), patterns);
    }

    static MachineBuilder<?, ?, ?> part(String id, String name, int tier, String overlay,
            Function<BlockEntityCreationInfo, MetaMachine> factory, String... tooltips) {
        var lines = new Component[tooltips.length];
        for (int i = 0; i < lines.length; i++) lines[i] = Component.translatable(tooltips[i]);
        return CoreRegistration.REGISTRATE.machine(id, factory::apply).tier(tier).rotationState(RotationState.ALL)
                .colorOverlayTieredHullModel(GTCEu.id("block/overlay/appeng/" + overlay))
                .langValue(name).tooltips(lines);
    }
}
