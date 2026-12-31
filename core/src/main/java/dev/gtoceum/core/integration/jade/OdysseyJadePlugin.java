// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.jade;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class OdysseyJadePlugin implements IWailaPlugin {
    private static final Identifier ID = GtoceumCore.id("machine_readings");

    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new Readings(), MetaMachine.class);
        if (GtoceumCore.hasAE2Fork()) TargetDetails.register(registration);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new Overlay(), MetaMachineBlock.class);
        if (GtoceumCore.hasAE2Fork()) TargetDetails.client(registration);
        if (net.neoforged.fml.ModList.get().isLoaded("bilingualtooltips"))
            SecondaryTitle.register(registration);
    }

    private static final class Readings implements IServerDataProvider<BlockAccessor> {
        @Override public Identifier getUid() { return ID; }

        @Override public void appendServerData(CompoundTag data, BlockAccessor block) {
            if (block.getBlockEntity() instanceof MetaMachine machine && block.getPlayer() instanceof ServerPlayer player) {
                var readings = MachineReadings.read(machine, player);
                if (!readings.isEmpty()) data.put(ID.toString(), readings);
            }
        }
    }

    private static final class Overlay implements IBlockComponentProvider {
        @Override public Identifier getUid() { return ID; }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor block, IPluginConfig config) {
            if (!(block.getServerData().get(ID.toString()) instanceof CompoundTag d)) return;
            if (d.contains("required")) {
                var supplied = d.getBooleanOr("ambient", false) ? line("ambient") : d.getIntOr("vacuum", 0);
                tooltip.add(line("vacuum_required", supplied, d.getIntOr("required", 0)));
            } else if (d.contains("vacuum")) tooltip.add(line("vacuum", d.getIntOr("vacuum", 0)));
            if (d.contains("temperature")) {
                int temp = d.getIntOr("temperature", 0);
                tooltip.add(d.contains("limit") ? line("temperature_limit", FormattingUtil.formatNumbers(temp),
                        FormattingUtil.formatNumbers(d.getIntOr("limit", 0)))
                        : line("temperature", FormattingUtil.formatNumbers(temp)));
            }
            long mana = d.getLongOr("mana", 0);
            if (mana != 0) tooltip.add(line(mana > 0 ? "mana_use" : "mana_output",
                    FormattingUtil.formatNumbers(Math.abs(mana))));
            if (d.contains("coil")) tooltip.add(line("coil", FormattingUtil.formatNumbers(d.getIntOr("coil", 0))));
            if (d.contains("duration")) tooltip.add(Component.translatable("gtoceum_core.upgrade.result",
                    FormattingUtil.formatNumbers(d.getDoubleOr("duration", 100)),
                    FormattingUtil.formatNumbers(d.getDoubleOr("energy", 100))));
            if (d.contains("amplifier")) tooltip.add(line("amplifier",
                    FormattingUtil.formatNumbers(d.getDoubleOr("amplifier", 1))));
            if (d.contains("accelerator")) tooltip.add(line("accelerator", d.getIntOr("accelerator", 100)));
            if (d.contains("nodes")) {
                int arrays = d.getIntOr("arrays", 0);
                tooltip.add(line("grid", FormattingUtil.formatNumbers(d.getIntOr("nodes", 0)),
                        FormattingUtil.formatNumbers(arrays)));
                if (arrays > 0) tooltip.add(line("stored", d.getStringOr("stored", "0"), d.getStringOr("capacity", "0")));
                if (block.showDetails()) {
                    tooltip.add(line("flow", d.getStringOr("input", "0"), d.getStringOr("output", "0")));
                    tooltip.add(line("requested", d.getStringOr("requested", "0")));
                }
            }
        }

        private static Component line(String key, Object... args) {
            return Component.translatable("gtoceum_core.jade." + key, args);
        }
    }
}
