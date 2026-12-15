// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/block/{WirelessEnergyTowerUnit,WirelessEnergyUnitBlock,WirelessEnergyTransferUnitBlock}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: combined the four unit types, using normal difficulty. The tower holds the charge and computes the
// effective totals on formation. No unit block entities, tooltips, grid scaling or passive loss yet.
package dev.gtoceum.core.common.block;

import com.gregtechceu.gtceu.api.GTValues;
import net.minecraft.world.level.block.Block;

import java.math.BigInteger;

public final class WirelessTowerUnit extends Block {
    private final int tier;
    private final boolean transfer;
    private final boolean boost;

    public WirelessTowerUnit(Properties properties, int tier, boolean transfer, boolean boost) {
        super(properties);
        this.tier = tier;
        this.transfer = transfer;
        this.boost = boost;
    }

    private long amperage() {
        return tier <= GTValues.IV ? 64 : tier <= GTValues.UEV ? 512 : 2048L << ((tier - GTValues.UIV) * 2);
    }

    private int multiplierHalves() {
        return switch (tier) {
            case GTValues.UHV -> 5;
            case GTValues.UEV -> 20;
            case GTValues.UIV -> 80;
            case GTValues.UXV -> 320;
            case GTValues.OpV -> 1280;
            case GTValues.MAX -> 15000;
            default -> throw new IllegalStateException("No super unit at tier " + tier);
        };
    }

    /** The two types of super unit multiply their respective totals after all ordinary units are counted. */
    public static final class Totals {
        private BigInteger capacity = BigInteger.ZERO;
        private long rate;
        private int storageBoost, transferBoost;
        private int tier = -1;

        public void add(WirelessTowerUnit unit, int glassTier) {
            if (unit.tier > glassTier) return;
            if (unit.boost) {
                if (unit.transfer) transferBoost += unit.multiplierHalves();
                else storageBoost += unit.multiplierHalves();
                return;
            }
            tier = Math.max(tier, Math.min(GTValues.MAX, unit.tier + 1));
            long voltage = GTValues.V[unit.tier];
            rate += voltage * (unit.transfer ? unit.amperage() : 4);
            if (!unit.transfer) {
                long ampHours = unit.tier <= GTValues.HV ? 4 : unit.amperage() / 2;
                capacity = capacity.add(BigInteger.valueOf(voltage).multiply(BigInteger.valueOf(ampHours * 72000)));
            }
        }

        private static BigInteger boost(BigInteger base, int halves) {
            return halves == 0 ? base : base.multiply(BigInteger.valueOf(halves)).shiftRight(1);
        }

        public BigInteger capacity() {
            return boost(capacity, storageBoost);
        }

        public long throughput() {
            return boost(BigInteger.valueOf(rate), transferBoost).min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
        }

        public int tier() {
            return tier;
        }
    }
}
