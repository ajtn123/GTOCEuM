// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.feature;

import com.gregtechceu.gtceu.api.machine.feature.IMachineFeature;

/**
 * Stands in for GTOLib's gravity part: a multiblock part that sets the gravity GTOCore's gravity recipe condition
 * reads. 0 is zero gravity and 100 strong gravity.
 */
public interface IGravityPartMachine extends IMachineFeature {

    int getCurrentGravity();
}
