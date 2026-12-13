// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.feature;

import com.gregtechceu.gtceu.api.machine.feature.IMachineFeature;

/**
 * Stands in for GTOLib's vacuum machine: a machine that gives the machines beside it a vacuum of some tier, which
 * GTOCore's vacuum recipe condition reads.
 */
public interface IVacuumMachine extends IMachineFeature {

    /** The tier of vacuum the machine gives now, or 0 for none. */
    int getVacuumTier();
}
