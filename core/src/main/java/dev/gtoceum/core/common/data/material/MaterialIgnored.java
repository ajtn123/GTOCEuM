// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/material/MaterialIgnored.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Runs in GregTech Modern's PostMaterialEvent.
// - Other mods' items are looked up by ID when GregTech asks for them, and only when the mod is loaded, so the core
//   has no compile-time dependency on them. Their 26.1 versions in the pack:
//   Ad Astra is replaced by Stellaris, which has Desh's raw ore, raw ore block, ingot and block, but no Ostrum,
//   Calorite, Etrium, steel, iron plate or iron rod items; GregTech makes those.
//   Deeper and Darker is replaced by World of Silence, which has no soul crystal, soul dust or resonarium; GregTech
//   makes those.
//   MythicBotany is replaced by Masterful Botany, which has the Alfsteel items. GTOCore skipped Alfsteel outside
//   production because MythicBotany was not in its development runs.
// - Ore byproducts are replaced with setOreByProducts, which replaces them in GregTech Modern 8.
// - GregTech items are looked up with ChemicalHelper.getItemOrThrow: GregTech resolves these suppliers while tags load,
//   before item components are bound, so no ItemStack may be made.
package dev.gtoceum.core.common.data.material;

import java.util.function.Supplier;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.event.PostMaterialEvent;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.TagPrefixEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

import static com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey.ORE;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTItems.CARBON_FIBERS;
import static com.gregtechceu.gtceu.common.data.GTItems.CARBON_MESH;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.*;
import static dev.gtoceum.core.common.data.GTOItems.*;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

public final class MaterialIgnored {

    private MaterialIgnored() {}

    public static void init(PostMaterialEvent event) {
        dustSmall.setIgnored(Mana);
        dustTiny.setIgnored(Mana);
        plateDouble.setIgnored(Livingwood);
        plateDouble.setIgnored(Dreamwood);
        plateDouble.setIgnored(Shimmerwood);
        plateDouble.setIgnored(Livingclay);
        plateDouble.setIgnored(Livingrock);
        plateDouble.setIgnored(Runerock);
        plateDouble.setIgnored(Shimmerrock);
        plateDouble.setIgnored(ManaGlass);
        plateDouble.setIgnored(ElfGlass);
        plateDouble.setIgnored(BifrostPerm);

        Bastnasite.getPropertyOrThrow(ORE).setOreByProducts(Neodymium, Monazite);
        Redstone.getPropertyOrThrow(ORE).setOreByProducts(Cinnabar, Ruby, Glowstone);
        Neodymium.getPropertyOrThrow(ORE).setOreByProducts(SamariumRefinedPowder);
        Monazite.getPropertyOrThrow(ORE).setOreByProducts(Thorium, Neodymium, Bastnasite);

        var oreProp = GaiaCore.getPropertyOrThrow(ORE);
        oreProp.setOreByProducts(PerditioCrystal, NetherEmber, NetherEmber, Gaia);
        oreProp.setWashedIn(FlowingCiphers, 500);

        oreProp = NetherEmber.getPropertyOrThrow(ORE);
        oreProp.setOreByProducts(PerditioCrystal, GaiaCore, GaiaCore, NetherStar);
        oreProp.setWashedIn(Undine, 500);

        item(gem, Fluix, "ae2:fluix_crystal");
        block(block, Fluix, "ae2:fluix_block");
        item(dust, Fluix, "ae2:fluix_dust");

        item(gem, CertusQuartz, "ae2:certus_quartz_crystal");
        block(block, CertusQuartz, "ae2:quartz_block");
        item(dust, CertusQuartz, "ae2:certus_quartz_dust");

        item(dust, EnderPearl, "ae2:ender_dust");

        item(rawOre, Desh, "stellaris:raw_desh");
        block(rawOreBlock, Desh, "stellaris:raw_desh_block");
        item(ingot, Desh, "stellaris:desh_ingot");
        block(block, Desh, "stellaris:desh_block");

        item(dust, Mana, "botania:mana_powder");
        item(ingot, Manasteel, "botania:manasteel_ingot");
        item(nugget, Manasteel, "botania:manasteel_nugget");
        block(block, Manasteel, "botania:manasteel_block");
        item(ingot, Terrasteel, "botania:terrasteel_ingot");
        item(nugget, Terrasteel, "botania:terrasteel_nugget");
        block(block, Terrasteel, "botania:terrasteel_block");
        item(ingot, Elementium, "botania:elementium_ingot");
        item(nugget, Elementium, "botania:elementium_nugget");
        block(block, Elementium, "botania:elementium_block");
        item(ingot, Gaia, "botania:gaia_ingot");
        item(gem, ManaDiamond, "botania:mana_diamond");
        block(block, ManaDiamond, "botania:mana_diamond_block");
        item(gem, Dragonstone, "botania:dragonstone");
        block(block, Dragonstone, "botania:dragonstone_block");
        item(gem, SourceGem, "ars_nouveau:source_gem");
        block(block, SourceGem, "ars_nouveau:source_gem_block");

        metal(Orichalcos, "extrabotany:orichalcos");
        metal(Photonium, "extrabotany:photonium");
        metal(Shadowium, "extrabotany:shadowium");
        metal(Aerialite, "extrabotany:aerialite");

        block(block, Livingwood, "botania:livingwood_planks");
        block(block, Dreamwood, "botania:dreamwood_planks");
        block(block, Shimmerwood, "botania:shimmerwood_planks");
        block(block, Livingrock, "botania:livingrock");
        block(block, Shimmerrock, "botania:shimmerrock");
        block(block, ManaGlass, "botania:mana_glass");
        block(block, ElfGlass, "botania:elf_glass");
        block(block, BifrostPerm, "botania:bifrost_perm");

        COIN.setIgnored(Neutron, () -> NEUTRON_COIN.get());

        FIBER.setIgnored(Kevlar, () -> KEVLAR_FIBER.get());
        FIBER_MESH.setIgnored(Kevlar, () -> WOVEN_KEVLAR.get());
        FIBER_TOW.setIgnored(Carbon, () -> CARBON_FIBERS.get());
        FIBER_MESH.setIgnored(Carbon, () -> CARBON_MESH.get());
        FIBER.setIgnored(BorosilicateGlass, () -> ChemicalHelper.getItemOrThrow(wireFine, BorosilicateGlass));

        nano(SiliconCarbide, NanoScaleSiliconCarbide);
        nano(Tungsten, NanoScaleTungsten);
        nano(Alumina, NanoScaleAlumina);
        nano(YttriumOxide, NanoScaleYttria);
        nano(Niobium, NanoScaleNiobium);
        nano(Zirconium, NanoScaleZirconium);
        nano(Rhenium, NanoScaleRhenium);
        nano(Molybdenum, NanoScaleMolybdenum);
        nano(Aluminium, NanoAluminum);

        block.modifyMaterialAmount(Fluix, 4);

        metal(Alfsteel, "masterfulbotany:alfsteel");
    }

    /** Uses another mod's nugget, ingot and block, named {@code <id>_nugget} and so on. */
    private static void metal(MaterialRegistryEntry material, String id) {
        item(nugget, material, id + "_nugget");
        item(ingot, material, id + "_ingot");
        block(block, material, id + "_block");
    }

    private static void nano(MaterialRegistryEntry material, MaterialRegistryEntry nanoscale) {
        NANO.setIgnored(material, () -> ChemicalHelper.getItemOrThrow(dust, nanoscale));
    }

    /** Uses another mod's item for a prefix and material, if that mod is loaded. */
    private static void item(TagPrefixEntry prefix, MaterialRegistryEntry material, String id) {
        var key = Identifier.parse(id);
        ignore(prefix, material, key, () -> BuiltInRegistries.ITEM.getValue(key));
    }

    /** Uses another mod's block for a block prefix and material, if that mod is loaded. */
    private static void block(TagPrefixEntry prefix, MaterialRegistryEntry material, String id) {
        var key = Identifier.parse(id);
        ignore(prefix, material, key, () -> BuiltInRegistries.BLOCK.getValue(key));
    }

    private static void ignore(TagPrefixEntry prefix, MaterialRegistryEntry material, Identifier key,
                               Supplier<? extends ItemLike> supplier) {
        if (ModList.get().isLoaded(key.getNamespace())) {
            prefix.setIgnored(material, supplier);
        }
    }
}
