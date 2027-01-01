// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main):
// src/main/java/com/gtocore/common/data/material/MaterialA.java at 89da3af6
// src/main/java/com/gtocore/common/data/material/MaterialIgnored.java at c63ceb70
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Collect the Fluix builder and lazy AE2 substitutions in one place, using GT8 holders.
// Resolve ExtendedAE's silicon storage directly to GregTech's block and block item.
package dev.gtoceum.core.ae;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import cc.aoii.chemistry.integration.MaterialData;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import dev.gtoceum.core.common.data.material.MaterialIgnored;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;

import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags.*;
import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet.QUARTZ;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static dev.gtoceum.core.api.data.material.CoreMaterialBuilder.material;
import static dev.gtoceum.core.common.data.GTOMaterials.Fluix;

/** Loaded during material registration, including when AE2 is absent. Use registry IDs for its items. */
public final class AEMaterials {
    private AEMaterials() {}

    // Only quartz blend still registers an item. Its old silicon recipes remain disabled.
    static final Set<Identifier> RETIRED_ITEMS = Set.of(Identifier.parse("extendedae:quartz_blend"));

    static final Set<Identifier> RETIRED_RECIPES = Set.of(
            Identifier.parse("extendedae:smelting/quartz_blend"),
            Identifier.parse("extendedae:blasting/quartz_blend"),
            Identifier.parse("extendedae:quartz_blend_normal"),
            Identifier.parse("extendedae:quartz_blend_alt"),
            Identifier.parse("extendedae:silicon_compress"),
            Identifier.parse("extendedae:silicon_decompress"),
            // Retain AE2's ten-slot drive. ExtendedAE can craft a larger drive or upgrade one in place.
            Identifier.parse("extendedae:assembler/ex_drive"),
            Identifier.parse("extendedae:drive_upgrade"),
            Identifier.parse("extendedae:infinity_water_cell"),
            Identifier.parse("extendedae:infinity_cobblestone_cell"));

    private static final String STORAGE = "silicon_block";
    private static final Identifier SILICON_BLOCK = Identifier.parse("gtceu:silicon_block");

    public static DeferredBlock<Block> siliconBlock(String path) {
        if (!STORAGE.equals(path)) throw new IllegalStateException("Unexpected ExtendedAE block " + path);
        return DeferredBlock.createBlock(SILICON_BLOCK);
    }

    public static void extendedData() {
        var excluded = new HashSet<Identifier>();
        excluded.add(Identifier.fromNamespaceAndPath("extendedae", "loot_table/blocks/" + STORAGE + ".json"));
        for (var recipe : RETIRED_RECIPES) {
            excluded.add(recipe.withPrefix("recipe/").withSuffix(".json"));
            excluded.add(recipe.withPrefix("advancement/recipes/misc/").withSuffix(".json"));
        }
        MaterialData.register("extendedae", Map.of(STORAGE, SILICON_BLOCK), excluded, Set.of());
    }

    public static MaterialRegistryEntry fluix() {
        return material("fluix", "福鲁伊克斯", b -> b
                .gem()
                .components(NetherQuartz, 1, CertusQuartz, 1, Redstone, 1)
                .color(0x8f5ccb)
                .iconSet(QUARTZ)
                .flags(NO_SMASHING, NO_SMELTING, DISABLE_DECOMPOSITION, GENERATE_PLATE, CRYSTALLIZABLE));
    }

    public static void unify() {
        MaterialIgnored.item(gem, Fluix, "ae2:fluix_crystal");
        MaterialIgnored.block(block, Fluix, "ae2:fluix_block");
        MaterialIgnored.item(dust, Fluix, "ae2:fluix_dust");
        MaterialIgnored.item(gem, CertusQuartz, "ae2:certus_quartz_crystal");
        MaterialIgnored.block(block, CertusQuartz, "ae2:quartz_block");
        MaterialIgnored.item(dust, CertusQuartz, "ae2:certus_quartz_dust");
        MaterialIgnored.item(dust, EnderPearl, "ae2:ender_dust");
    }
}
