// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/block/CoilType.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Textures are under gtoceum_core.
// - The Chinese names are in the language files, written by scripts/core-port/gen_lang.py.
// - getMaterial returns the material's holder and getTexture an Identifier, as GregTech Modern 8's ICoilType asks.
package dev.gtoceum.core.common.block;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOMaterials;

public enum CoilType implements StringRepresentable, ICoilType {

    ABYSSALALLOY("abyssalalloy", 12600, 16, 8, GTOMaterials.AbyssalAlloy),
    TITANSTEEL("titansteel", 14400, 32, 8, GTOMaterials.TitanSteel),
    ADAMANTINE("adamantine", 16200, 32, 8, GTOMaterials.Adamantine),
    NAQUADRIATICTARANIUM("naquadriatictaranium", 18900, 64, 8, GTOMaterials.NaquadriaticTaranium),
    STARMETAL("starmetal", 21600, 64, 8, GTOMaterials.Starmetal),
    INFINITY("infinity", 36000, 128, 9, GTOMaterials.Infinity),
    HYPOGEN("hypogen", 62000, 256, 9, GTOMaterials.Hypogen),
    ETERNITY("eternity", 96000, 512, 9, GTOMaterials.Eternity);

    private final String name;
    private final int coilTemperature;
    private final int level;
    private final int energyDiscount;
    private final Holder<Material> material;
    private final Identifier texture;

    CoilType(String name, int coilTemperature, int level, int energyDiscount, Holder<Material> material) {
        this.name = name;
        this.coilTemperature = coilTemperature;
        this.level = level;
        this.energyDiscount = energyDiscount;
        this.material = material;
        this.texture = Identifier.fromNamespaceAndPath(GtoceumCore.ID, "block/coil/" + name + "_coil_block");
    }

    /** GTOCore's coils come after GregTech's. */
    @Override
    public int getTier() {
        return ordinal() + CoilBlock.CoilType.values().length;
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    @NotNull
    public String getSerializedName() {
        return name;
    }

    @Override
    @NotNull
    public String getName() {
        return name;
    }

    @Override
    public int getCoilTemperature() {
        return coilTemperature;
    }

    @Override
    public int getLevel() {
        return level;
    }

    @Override
    public int getEnergyDiscount() {
        return energyDiscount;
    }

    @Override
    public Holder<Material> getMaterial() {
        return material;
    }

    @Override
    public Identifier getTexture() {
        return texture;
    }
}
