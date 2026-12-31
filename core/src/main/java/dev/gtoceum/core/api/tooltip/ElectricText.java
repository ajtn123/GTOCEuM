// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Voltages, amperages and powers as tooltips write them. */
public final class ElectricText {
    private ElectricText() {}

    public static MutableComponent voltage(long voltage, int tier) {
        return power(voltage)
                .append(Component.translatable("gtceu.universal.padded_parentheses", GTValues.VNF[tier] + "§r"));
    }

    public static MutableComponent power(long eut) {
        return Component.literal(FormattingUtil.formatNumbers(eut) + " EU/t");
    }

    public static MutableComponent energy(long eu) {
        return Component.literal(FormattingUtil.formatNumbers(eu) + " EU");
    }

    public static MutableComponent amps(long amperage) {
        return Component.literal(FormattingUtil.formatNumbers(amperage) + " A");
    }
}
