// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;

/** GTOCEuM Core's registrate. GregTech Modern registers its event listeners when it is created. */
public final class CoreRegistration {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(GtoceumCore.ID);

    private CoreRegistration() {}
}
