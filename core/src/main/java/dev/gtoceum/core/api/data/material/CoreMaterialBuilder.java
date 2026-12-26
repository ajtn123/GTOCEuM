// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.data.material;

import cc.aoii.mineralogy.gto.OreMaterial;

import java.util.Collection;
import java.util.function.UnaryOperator;

import com.gregtechceu.gtceu.api.data.chemical.Element;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.MaterialBuilder;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlag;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.*;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.DeferredMaterialStack;
import com.gregtechceu.gtceu.api.data.medicalcondition.MedicalCondition;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.FluidBuilder;
import com.gregtechceu.gtceu.api.fluids.FluidState;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKey;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.Enchantment;

import dev.gtoceum.core.CoreRegistration;

/**
 * GTOCore's material builder, on GregTech Modern's {@link MaterialBuilder}. GTOCore's
 * {@code material(name, cn)...buildAndRegister()} chains are ported as {@code material(name, cn, b -> b...)}: GregTech
 * Modern builds registrate materials when their registry event fires, and the chain runs then, as GregTech's own
 * materials do. Tool types and other registry content in the chain cannot be loaded earlier.
 * <p>
 * The delegates between the generated markers come from GregTech Modern's {@link MaterialBuilder}.
 * {@code dev.ps1 port-materials} regenerates them.
 * The other methods carry GTOCore's material options that GregTech Modern's builder does not have. Their values are
 * kept in {@link MaterialExtras} for the port steps that use them.
 */
public final class CoreMaterialBuilder {
    private MaterialBuilder builder;
    private final MaterialExtras.Builder extras;

    private CoreMaterialBuilder(MaterialBuilder builder, MaterialExtras.Builder extras) {
        this.builder = builder;
        this.extras = extras;
    }

    /** Keep Core's names and item metadata while Mineralogy declares the actual GT8 material. */
    public static MaterialRegistryEntry oreMaterial(OreMaterial ore, String chineseName) {
        var extras = MaterialExtras.declare(ore.path(), chineseName);
        if (ore.rarity() != null) extras.rarity(ore.rarity());
        if (ore.temperature() > 0) extras.temperature(ore.temperature());
        return ore.register(CoreRegistration.REGISTRATE, () -> OreInputs.INSTANCE);
    }

    private static final class OreInputs {
        private static final OreMaterial.Inputs INSTANCE = new OreMaterial.Inputs(CoreRegistration.REGISTRATE,
                GTOMaterialIconSet.ENDERITE, GTOMaterialFlags.GENERATE_NANITES, GTOMaterialFlags.GENERATE_CURVED_PLATE,
                GTOMaterialFlags.GENERATE_COMPONENT, GTOMaterialFlags.DISABLE_GEM_RECIPES);
    }

    /**
     * Declares a material.
     *
     * @param name        the material's registry path in the {@code gtoceum_core} namespace
     * @param chineseName the material's Simplified Chinese name, from GTOCore
     * @param definition  GTOCore's builder calls, run when the material is built
     */
    public static MaterialRegistryEntry material(String name, String chineseName,
                                                 UnaryOperator<CoreMaterialBuilder> definition) {
        var extras = MaterialExtras.declare(name, chineseName);
        return CoreRegistration.REGISTRATE.material(name,
                builder -> definition.apply(new CoreMaterialBuilder(builder, extras)).builder);
    }

    /**
     * Declares a material with an English name that differs from the one derived from its registry path.
     *
     * @param name        the material's registry path in the {@code gtoceum_core} namespace
     * @param englishName the material's US English name
     * @param chineseName the material's Simplified Chinese name, from GTOCore
     * @param definition  GTOCore's builder calls, run when the material is built
     */
    public static MaterialRegistryEntry material(String name, String englishName, String chineseName,
                                                 UnaryOperator<CoreMaterialBuilder> definition) {
        return material(name, chineseName, builder -> definition.apply(builder.lang(englishName)));
    }

    private CoreMaterialBuilder step(UnaryOperator<MaterialBuilder> step) {
        builder = step.apply(builder);
        return this;
    }

    /** GTOCore's material temperature, used where a material has no blast temperature. */
    public CoreMaterialBuilder temp(int temperature) {
        extras.temperature(temperature);
        return this;
    }

    /** The rarity of the material's items. */
    public CoreMaterialBuilder rarity(Rarity rarity) {
        extras.rarity(rarity);
        return this;
    }

    /** Whether the material's items glow like enchanted items. */
    public CoreMaterialBuilder glow(boolean glow) {
        extras.glow(glow);
        return this;
    }

    /** Sets the material color from red, green and blue components. */
    public CoreMaterialBuilder color(int red, int green, int blue) {
        return color((red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF);
    }

    /** GTOCore's name for {@link #oreByproducts}. */
    @SafeVarargs
    public final CoreMaterialBuilder addOreByproducts(Holder<Material>... byproducts) {
        return oreByproducts(byproducts);
    }

    /**
     * GTOCore's fluid pipe overload. GTO's GregTech fork has no acid proofing; GTOCore gives these pipes every other
     * proofing, so they are acid proof here.
     */
    public CoreMaterialBuilder fluidPipeProperties(int maxTemp, int throughput, boolean gasProof, boolean cryoProof,
                                                   boolean plasmaProof) {
        return fluidPipeProperties(maxTemp, throughput, gasProof, true, cryoProof, plasmaProof);
    }

    // BEGIN GENERATED DELEGATES
    public CoreMaterialBuilder lang(String name) {
        return step(gt -> gt.lang(name));
    }

    public CoreMaterialBuilder fluid() {
        return step(gt -> gt.fluid());
    }

    public CoreMaterialBuilder fluid(FluidStorageKey key, FluidState state) {
        return step(gt -> gt.fluid(key, state));
    }

    public CoreMaterialBuilder fluid(FluidStorageKey key, FluidBuilder builder) {
        return step(gt -> gt.fluid(key, builder));
    }

    public CoreMaterialBuilder primaryFluidKey(FluidStorageKey key) {
        return step(gt -> gt.primaryFluidKey(key));
    }

    public CoreMaterialBuilder liquid() {
        return step(gt -> gt.liquid());
    }

    public CoreMaterialBuilder liquid(FluidBuilder builder) {
        return step(gt -> gt.liquid(builder));
    }

    public CoreMaterialBuilder liquid(int temp) {
        return step(gt -> gt.liquid(temp));
    }

    public CoreMaterialBuilder plasma() {
        return step(gt -> gt.plasma());
    }

    public CoreMaterialBuilder plasma(FluidBuilder builder) {
        return step(gt -> gt.plasma(builder));
    }

    public CoreMaterialBuilder plasma(int temp) {
        return step(gt -> gt.plasma(temp));
    }

    public CoreMaterialBuilder gas() {
        return step(gt -> gt.gas());
    }

    public CoreMaterialBuilder gas(FluidBuilder builder) {
        return step(gt -> gt.gas(builder));
    }

    public CoreMaterialBuilder gas(int temp) {
        return step(gt -> gt.gas(temp));
    }

    public CoreMaterialBuilder dust() {
        return step(gt -> gt.dust());
    }

    public CoreMaterialBuilder dust(int harvestLevel) {
        return step(gt -> gt.dust(harvestLevel));
    }

    public CoreMaterialBuilder dust(int harvestLevel, int burnTime) {
        return step(gt -> gt.dust(harvestLevel, burnTime));
    }

    public CoreMaterialBuilder wood() {
        return step(gt -> gt.wood());
    }

    public CoreMaterialBuilder wood(int harvestLevel) {
        return step(gt -> gt.wood(harvestLevel));
    }

    public CoreMaterialBuilder wood(int harvestLevel, int burnTime) {
        return step(gt -> gt.wood(harvestLevel, burnTime));
    }

    public CoreMaterialBuilder ingot() {
        return step(gt -> gt.ingot());
    }

    public CoreMaterialBuilder ingot(int harvestLevel) {
        return step(gt -> gt.ingot(harvestLevel));
    }

    public CoreMaterialBuilder ingot(int harvestLevel, int burnTime) {
        return step(gt -> gt.ingot(harvestLevel, burnTime));
    }

    public CoreMaterialBuilder gem() {
        return step(gt -> gt.gem());
    }

    public CoreMaterialBuilder gem(int harvestLevel) {
        return step(gt -> gt.gem(harvestLevel));
    }

    public CoreMaterialBuilder gem(int harvestLevel, int burnTime) {
        return step(gt -> gt.gem(harvestLevel, burnTime));
    }

    public CoreMaterialBuilder polymer() {
        return step(gt -> gt.polymer());
    }

    public CoreMaterialBuilder polymer(int harvestLevel) {
        return step(gt -> gt.polymer(harvestLevel));
    }

    public CoreMaterialBuilder polymer(int harvestLevel, int burnTime) {
        return step(gt -> gt.polymer(harvestLevel, burnTime));
    }

    public CoreMaterialBuilder burnTime(int burnTime) {
        return step(gt -> gt.burnTime(burnTime));
    }

    public CoreMaterialBuilder color(int color) {
        return step(gt -> gt.color(color));
    }

    public CoreMaterialBuilder color(int color, boolean hasFluidColor) {
        return step(gt -> gt.color(color, hasFluidColor));
    }

    public CoreMaterialBuilder secondaryColor(int color) {
        return step(gt -> gt.secondaryColor(color));
    }

    public CoreMaterialBuilder colorAverage() {
        return step(gt -> gt.colorAverage());
    }

    public CoreMaterialBuilder iconSet(Holder<MaterialIconSet> iconSet) {
        return step(gt -> gt.iconSet(iconSet));
    }

    public CoreMaterialBuilder components(Object... components) {
        return step(gt -> gt.components(components));
    }

    public CoreMaterialBuilder componentStacks(DeferredMaterialStack... components) {
        return step(gt -> gt.componentStacks(components));
    }

    public CoreMaterialBuilder componentStacks(ImmutableList<DeferredMaterialStack> components) {
        return step(gt -> gt.componentStacks(components));
    }

    public CoreMaterialBuilder flags(MaterialFlag... flags) {
        return step(gt -> gt.flags(flags));
    }

    @SafeVarargs
    public final CoreMaterialBuilder appendFlags(Collection<MaterialFlag> f1, MaterialFlag... f2) {
        return step(gt -> gt.appendFlags(f1, f2));
    }

    @SafeVarargs
    public final CoreMaterialBuilder ignoredTagPrefixes(Holder<TagPrefix>... prefixes) {
        return step(gt -> gt.ignoredTagPrefixes(prefixes));
    }

    public CoreMaterialBuilder customTags(TagKey<Item> key) {
        return step(gt -> gt.customTags(key));
    }

    public CoreMaterialBuilder element(Holder<Element> element) {
        return step(gt -> gt.element(element));
    }

    public CoreMaterialBuilder formula(String formula) {
        return step(gt -> gt.formula(formula));
    }

    public CoreMaterialBuilder formula(String formula, boolean withFormatting) {
        return step(gt -> gt.formula(formula, withFormatting));
    }

    public CoreMaterialBuilder toolStats(ToolProperty toolProperty) {
        return step(gt -> gt.toolStats(toolProperty));
    }

    public CoreMaterialBuilder armorStats(ArmorProperty armorProperty) {
        return step(gt -> gt.armorStats(armorProperty));
    }

    public CoreMaterialBuilder rotorStats(int power, int efficiency, float damage, int durability) {
        return step(gt -> gt.rotorStats(power, efficiency, damage, durability));
    }

    public CoreMaterialBuilder blastTemp(int temp) {
        return step(gt -> gt.blastTemp(temp));
    }

    public CoreMaterialBuilder blastTemp(int temp, BlastProperty.GasTier gasTier) {
        return step(gt -> gt.blastTemp(temp, gasTier));
    }

    public CoreMaterialBuilder blastTemp(int temp, BlastProperty.GasTier gasTier, int eutOverride) {
        return step(gt -> gt.blastTemp(temp, gasTier, eutOverride));
    }

    public CoreMaterialBuilder blastTemp(int temp, BlastProperty.GasTier gasTier, int eutOverride, int durationOverride) {
        return step(gt -> gt.blastTemp(temp, gasTier, eutOverride, durationOverride));
    }

    public CoreMaterialBuilder blast(int temp) {
        return step(gt -> gt.blast(temp));
    }

    public CoreMaterialBuilder blast(int temp, BlastProperty.GasTier gasTier) {
        return step(gt -> gt.blast(temp, gasTier));
    }

    public CoreMaterialBuilder blast(UnaryOperator<BlastProperty.Builder> b) {
        return step(gt -> gt.blast(b));
    }

    public CoreMaterialBuilder removeHazard() {
        return step(gt -> gt.removeHazard());
    }

    public CoreMaterialBuilder radioactiveHazard(float multiplier) {
        return step(gt -> gt.radioactiveHazard(multiplier));
    }

    public CoreMaterialBuilder hazard(HazardProperty.HazardTrigger trigger, Holder<MedicalCondition> condition) {
        return step(gt -> gt.hazard(trigger, condition));
    }

    public CoreMaterialBuilder hazard(HazardProperty.HazardTrigger trigger, Holder<MedicalCondition> condition, float progressionMultiplier) {
        return step(gt -> gt.hazard(trigger, condition, progressionMultiplier));
    }

    public CoreMaterialBuilder hazard(HazardProperty.HazardTrigger trigger, Holder<MedicalCondition> condition, float progressionMultiplier, boolean applyToDerivatives) {
        return step(gt -> gt.hazard(trigger, condition, progressionMultiplier, applyToDerivatives));
    }

    public CoreMaterialBuilder hazard(HazardProperty.HazardTrigger trigger, Holder<MedicalCondition> condition, boolean applyToDerivatives) {
        return step(gt -> gt.hazard(trigger, condition, applyToDerivatives));
    }

    public CoreMaterialBuilder ore() {
        return step(gt -> gt.ore());
    }

    public CoreMaterialBuilder ore(boolean emissive) {
        return step(gt -> gt.ore(emissive));
    }

    public CoreMaterialBuilder ore(int oreMultiplier, int byproductMultiplier) {
        return step(gt -> gt.ore(oreMultiplier, byproductMultiplier));
    }

    public CoreMaterialBuilder ore(int oreMultiplier, int byproductMultiplier, boolean emissive) {
        return step(gt -> gt.ore(oreMultiplier, byproductMultiplier, emissive));
    }

    public CoreMaterialBuilder washedIn(Holder<Material> m) {
        return step(gt -> gt.washedIn(m));
    }

    public CoreMaterialBuilder washedIn(Holder<Material> m, int washedAmount) {
        return step(gt -> gt.washedIn(m, washedAmount));
    }

    @SafeVarargs
    public final CoreMaterialBuilder separatedInto(Holder<Material>... m) {
        return step(gt -> gt.separatedInto(m));
    }

    public CoreMaterialBuilder oreSmeltInto(Holder<Material> m) {
        return step(gt -> gt.oreSmeltInto(m));
    }

    public CoreMaterialBuilder polarizesInto(Holder<Material> m) {
        return step(gt -> gt.polarizesInto(m));
    }

    public CoreMaterialBuilder arcSmeltInto(Holder<Material> m) {
        return step(gt -> gt.arcSmeltInto(m));
    }

    public CoreMaterialBuilder macerateInto(Holder<Material> m) {
        return step(gt -> gt.macerateInto(m));
    }

    public CoreMaterialBuilder ingotSmeltInto(Holder<Material> m) {
        return step(gt -> gt.ingotSmeltInto(m));
    }

    public CoreMaterialBuilder magneticMaterial(Holder<Material> m) {
        return step(gt -> gt.magneticMaterial(m));
    }

    @SafeVarargs
    public final CoreMaterialBuilder oreByproducts(Holder<Material>... byproducts) {
        return step(gt -> gt.oreByproducts(byproducts));
    }

    public CoreMaterialBuilder cableProperties(long voltage, int amperage, int loss) {
        return step(gt -> gt.cableProperties(voltage, amperage, loss));
    }

    public CoreMaterialBuilder cableProperties(long voltage, int amperage, int loss, boolean isSuperCon) {
        return step(gt -> gt.cableProperties(voltage, amperage, loss, isSuperCon));
    }

    public CoreMaterialBuilder cableProperties(long voltage, int amperage, int loss, boolean isSuperCon, int criticalTemperature) {
        return step(gt -> gt.cableProperties(voltage, amperage, loss, isSuperCon, criticalTemperature));
    }

    public CoreMaterialBuilder fluidPipeProperties(int maxTemp, int throughput, boolean gasProof) {
        return step(gt -> gt.fluidPipeProperties(maxTemp, throughput, gasProof));
    }

    public CoreMaterialBuilder fluidPipeProperties(int maxTemp, int throughput, boolean gasProof, boolean acidProof, boolean cryoProof, boolean plasmaProof) {
        return step(gt -> gt.fluidPipeProperties(maxTemp, throughput, gasProof, acidProof, cryoProof, plasmaProof));
    }

    public CoreMaterialBuilder itemPipeProperties(int priority, float stacksPerSec) {
        return step(gt -> gt.itemPipeProperties(priority, stacksPerSec));
    }

    public CoreMaterialBuilder addDefaultEnchant(ResourceKey<Enchantment> enchant, int level) {
        return step(gt -> gt.addDefaultEnchant(enchant, level));
    }
    // END GENERATED DELEGATES
}
