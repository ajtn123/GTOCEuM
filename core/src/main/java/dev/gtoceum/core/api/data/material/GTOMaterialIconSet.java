// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/data/material/GTOMaterialIconSet.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - Icon sets are registered through GTOCEuM Core's registrate. GTOCore's names, including their spelling, are kept.
// - Declares spacetime and bedrockium, which GTOCore's MaterialA creates inline.
// - The custom item renderers (halo, cosmic, stereoscopic, translucent, spin) and the shader item models of cruptix
//   and enderite are left out until the renderers are ported.
package dev.gtoceum.core.api.data.material;

import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import net.minecraft.core.Holder;

import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet.*;
import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

public final class GTOMaterialIconSet {
    public static final Holder<MaterialIconSet> AMPROSIUM = REGISTRATE.materialIconSet("amprosium", METALLIC);
    public static final Holder<MaterialIconSet> TRANSCENDENT = REGISTRATE.materialIconSet("transcendent", METALLIC);
    public static final Holder<MaterialIconSet> QUANTUM_CHROMO_DYNAMICALLY = REGISTRATE.materialIconSet("quantum_chromo_dynamically", METALLIC);
    public static final Holder<MaterialIconSet> COSMIC = REGISTRATE.materialIconSet("cosmic", METALLIC);
    public static final Holder<MaterialIconSet> CHAOS = REGISTRATE.materialIconSet("chaos", METALLIC);
    public static final Holder<MaterialIconSet> CHAOS_INFINITY = REGISTRATE.materialIconSet("chaos_infinity_old", METALLIC);
    public static final Holder<MaterialIconSet> NEUTRONIUM = REGISTRATE.materialIconSet("neutronium", METALLIC);
    public static final Holder<MaterialIconSet> COSMIC_NEUTRONIUM = REGISTRATE.materialIconSet("cosmic_neutronium", METALLIC);
    public static final Holder<MaterialIconSet> MAGNETOHYDRODYNAMICALLY_CONSTRAINED_STAR_MATTER = REGISTRATE.materialIconSet("magnetohydrodynamically_constrained_star_matter", null);
    public static final Holder<MaterialIconSet> INFINITY = REGISTRATE.materialIconSet("infinity", null);
    public static final Holder<MaterialIconSet> ETERNITY = REGISTRATE.materialIconSet("eternity", null);
    public static final Holder<MaterialIconSet> MAGMATTER = REGISTRATE.materialIconSet("magmatter", null);
    public static final Holder<MaterialIconSet> WHITE_DWARF_MATTER = REGISTRATE.materialIconSet("white_dwarf_mtter", null);
    public static final Holder<MaterialIconSet> BLACK_DWARF_MATTER = REGISTRATE.materialIconSet("black_dwarf_mtter", null);
    public static final Holder<MaterialIconSet> WROUGHT_IRON = REGISTRATE.materialIconSet("wrought_iron", METALLIC);
    public static final Holder<MaterialIconSet> PARTICLE_EMITTER = REGISTRATE.materialIconSet("particle_emitter", null);
    public static final Holder<MaterialIconSet> LIMPID = REGISTRATE.materialIconSet("limpid", DULL);
    public static final Holder<MaterialIconSet> INFINITY_CHAOS = REGISTRATE.materialIconSet("chaos_infinity", METALLIC);
    public static final Holder<MaterialIconSet> TRANSLUCENT = REGISTRATE.materialIconSet("translucent", SHINY);
    public static final Holder<MaterialIconSet> ASTRAL = REGISTRATE.materialIconSet("cosmic_translucent", BRIGHT);
    public static final Holder<MaterialIconSet> ASTEROID = REGISTRATE.materialIconSet("astroid", DULL);
    public static final Holder<MaterialIconSet> CRUPTIX = REGISTRATE.materialIconSet("cruptix", DULL);
    public static final Holder<MaterialIconSet> ENDERITE = REGISTRATE.materialIconSet("enderite", DULL);
    // Created inline in GTOCore's MaterialA.
    public static final Holder<MaterialIconSet> SPACETIME = REGISTRATE.materialIconSet("spacetime");
    public static final Holder<MaterialIconSet> BEDROCKIUM = REGISTRATE.materialIconSet("bedrockium");

    private GTOMaterialIconSet() {}

    public static void init() {}
}
