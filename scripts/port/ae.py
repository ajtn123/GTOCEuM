# SPDX-License-Identifier: MIT
"""Ports GTOCore's AE2 recipes, at its normal difficulty, into core's ae/GeneratedAERecipes.java."""
import re
from textwrap import dedent, indent

from port import research
from port.common import CORE_JAVA, GTO_JAVA, header
from port.java import replace, tidy_imports
from port.recipe_rewrites import crafting, recipe_ids, research_gates, tag_prefixes
from workspace import write_changed

# GTOCore's loaders and the names of the recipes to take from them: all from AE2.java, and those from the others that
# recipes.py leaves out because their results are AE2 blocks and items.
LOADERS = {
    'data/recipe/ae2/AE2.java': None,
    'integration/ae/SpeedCards.java': {'speed_card'},
    'data/recipe/MachineRecipe.java': {'me_disk_storage', 'me_disk_box', 'me_void_box'},
    'data/recipe/GTMTRecipe.java': {'infinite_resource_provider'},
    'data/recipe/MEHatchRecipes.java': {
        'me_muffler_hatch', 'me_export_buffer', 'me_tag_filter_stock_bus_part_machine',
        'me_tag_filter_stock_hatch_part_machine', 'me_tag_filter_input_bus_part_machine',
        'me_tag_filter_input_hatch_part_machine', 'me_requestable_input_bus_machine',
        'me_requestable_input_hatch_machine', 'me_input_buffer_part_machine', 'me_extend_pattern_buffer',
        'me_extend_pattern_buffer_ultra'},
    'data/recipe/classified/Vanilla.java': {'ancient_reactor_core', 'me_2in1_terminal', 'tesseract_target_marker',
                                            'wireless_facility_management_terminal'},
    'data/recipe/classified/Assembler.java': {
        'me_storage_access_hatch', 'me_configurable_storage_access_hatch', 'me_energy_substation',
        'me_energy_access_hatch', *(f'cell_component_{size}m' for size in (1, 4, 16, 64, 256)),
        *(f't{tier}_me_storage_core' for tier in range(1, 6))},
    'data/recipe/classified/AssemblerA.java': {
        'me_big_storage_access_hatch', 'me_io_storage_access_hatch', 'crafting_cpu_interface', 'me_cpu',
        'advanced_tesseract_generator', *(f't{tier}_crafting_storage_core' for tier in range(1, 6))},
}
# Recipes with a stand-in for the block of an optional mod, so they also load without it
UNGUARDED = {'me_2in1_terminal', 'me_extend_pattern_buffer', 'me_extend_pattern_buffer_ultra',
             'me_io_storage_access_hatch'}
# Vanilla.addUpg: a machine and an ingot make the item that converts a placed machine.
CONVERTERS = {
    'me_storage_access_hatch': 'me_storage_access_hatch_replacer',
    'me_big_storage_access_hatch': 'me_bigint_storage_access_hatch_replacer',
    'me_io_storage_access_hatch': 'me_io_port_storage_access_hatch_replacer',
    'me_extend_pattern_buffer_v2': 'ex_pattern_buffer_upgrader',
    'me_extend_pattern_buffer_ultra_v2': 'ex_pattern_buffer_ultra_upgrader',
}


def extended(name, fallback):
    """An ExtendedAE item, or AE2's own without the mod."""
    return (f'ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:{name}") '
            f': {fallback}.asItem()')


# GTOCore's names and core's
RENAMED = {
    'GTOCore.id(': 'GtoceumCore.id(',
    'CIRCUITS[0]': 'CustomTags.MV_CIRCUITS',
    'ConventionTags.ALL_FLUIX': 'AEItems.FLUIX_CRYSTAL.asItem()',
    'ConventionTags.IRON_INGOT': 'Items.IRON_INGOT',
    'ConventionTags.GLASS': 'Items.GLASS',
    'new MaterialEntry(plateDouble,': 'new MaterialEntry(TagPrefix.plateDouble,',
    'GTMachines.HULL[HV])': 'GTMachines.HULL[HV].asItem())',
    '(Item) FIELD_GENERATOR.get(GTValues.HV)': 'GTItems.FIELD_GENERATOR_HV.asItem()',
    'TagUtils.createForgeItemTag("silicon")': 'AEItems.SILICON.asItem()',
    'MultiBlockG.ANCIENT_REACTOR_CORE': 'CoreAE.REACTOR.get()',
    'MultiBlockG.ME_DISK_STORAGE': 'CoreAE.ARRAY.get()',
    'MultiBlockG.ME_CPU': 'CoreAE.SUPER.get()',
    'GTAEMachines.ME_DISK_BOX': 'CoreAE.DISK.get()',
    'GTAEMachines.ME_STORAGE_ACCESS_HATCH': 'CoreAE.ACCESS.get()',
    'GTAEMachines.CRAFTING_CPU_INTERFACE': 'CoreAE.CPU.get()',
    'GTOMachines.ADVANCED_TESSERACT_GENERATOR': 'CoreAE.ROUTER.get()',
    'GTOMachines.TESSERACT_GENERATOR.asItem()': 'AEBlocks.QUANTUM_RING.asItem()',
    'TieredInterfaces.block(1)': 'AEBlocks.INTERFACE',
    'GTOItems.WIRELESS_WFT': 'CoreAE.WIRELESS.get()',
    'GTOItems.TESSERACT_TARGET_MARKER': 'CoreAE.MARKER.get()',
    'GTOItems.COORDINATE_CARD.asItem()': 'AEItems.MEMORY_CARD.asItem()',
    'GTOAEParts.ME_2IN1_TERMINAL.get().stack(1)': 'new ItemStack(CoreAE.DUAL.get())',
    **{f'GTOBlocks.T{tier}_ME_STORAGE_CORE': f'CoreAE.STORAGE.get({tier - 1}).get()' for tier in range(1, 6)},
    **{f'GTOBlocks.T{tier}_CRAFTING_STORAGE_CORE': f'CoreAE.CORES.get({tier - 1}).get()' for tier in range(1, 6)},
    # ExtendedAE
    'EPPItemAndBlock.EX_PATTERN_TERMINAL': extended('ex_pattern_access_part', 'AEParts.PATTERN_ACCESS_TERMINAL'),
    'EPPItemAndBlock.EX_PATTERN_PROVIDER.asItem()': extended('ex_pattern_provider', 'AEBlocks.PATTERN_PROVIDER'),
    'EPPItemAndBlock.EX_IO_PORT': extended('ex_io_port', 'AEBlocks.IO_PORT'),
    'EPPItemAndBlock.PATTERN_PROVIDER_UPGRADE.getDefaultInstance()':
        'RegistriesUtils.getItemStack("extendedae:pattern_provider_upgrade")',
    'EPPItemAndBlock.SILICON_BLOCK': 'RegistriesUtils.getItemStack("extendedae:silicon_block")',
    'expatternprovider:': 'extendedae:',
    # The normal difficulty
    'basicMEHullTier': 'MV', 'advancedMEHullTier': 'HV',
    '.inputItems(t1, t2)': '.inputItems(TagPrefix.dust, GTMaterials.Redstone)',
    'GTORules.RECIPE_TIER.isExpert() ? 4 : 8': '8',
    'GTORules.RECIPE_TIER.isExpert() ? CustomTags.LV_CIRCUITS : CustomTags.ULV_CIRCUITS': 'CustomTags.ULV_CIRCUITS',
    'GTORules.RECIPE_TIER.isExpert() ? GTOMaterials.ManaDiamond : GTMaterials.Diamond': 'GTMaterials.Diamond',
    'GTORules.RECIPE_TIER.isExpert() ? GTOMaterials.InfusedGold : GTMaterials.Gold': 'GTMaterials.Gold',
    'GTOTagPrefix.dust, GTOMaterials.ElectronicGradeSilicon,':
        'TagPrefix.dust, GTOMaterials.ElectronicGradeSilicon,',
    ', buffer)': ', 32)',
}
# GTOCore's fields for machines and items that core registers under these IDs
ITEMS = {
    'OptionalMachine.ME_EXPORT_BUFFER': 'me_export_buffer_v2',
    'CustomMachines.ME_EXPORT_BUFFER': 'me_export_buffer_v2',
    'GTAEMachines.ME_VOID_BOX': 'me_void_box',
    'GTAEMachines.INFINITE_RESOURCE_PROVIDER': 'infinite_resource_provider',
    'GTAEMachines.ME_TAG_FILTER_STOCK_BUS': 'me_tag_filter_stock_bus_v2',
    'GTAEMachines.ME_TAG_FILTER_STOCK_HATCH': 'me_tag_filter_stock_hatch_v2',
    'GTAEMachines.ME_TAG_FILTER_INPUT_BUS': 'me_tag_filter_input_bus_v2',
    'GTAEMachines.ME_TAG_FILTER_INPUT_HATCH': 'me_tag_filter_input_hatch_v2',
    'GTAEMachines.ME_REQUESTABLE_INPUT_BUS_MACHINE': 'me_requestable_input_bus_machine_v2',
    'GTAEMachines.ME_REQUESTABLE_INPUT_HATCH_MACHINE': 'me_requestable_input_hatch_machine_v2',
    'GTAEMachines.ME_INPUT_BUFFER_PART_MACHINE': 'me_input_buffer_part_machine_v2',
    'GTAEMachines.ME_EXTEND_PATTERN_BUFFER': 'me_extend_pattern_buffer_v2',
    'GTAEMachines.ME_EXTEND_PATTERN_BUFFER_ULTRA': 'me_extend_pattern_buffer_ultra_v2',
    'GTAEMachines.ME_CONFIGURABLE_STORAGE_ACCESS_HATCH': 'me_configurable_storage_access_hatch',
    'GTAEMachines.ME_BIG_STORAGE_ACCESS_HATCH': 'me_big_storage_access_hatch',
    'GTAEMachines.ME_IO_STORAGE_ACCESS_HATCH': 'me_io_storage_access_hatch',
    'GTAEMachines.ME_ENERGY_ACCESS_HATCH': 'me_energy_access_hatch',
    'MultiBlockG.ME_ENERGY_SUBSTATION': 'me_energy_substation',
    'MUFFLER_HATCH_ME': 'me_muffler_hatch_v2',
    **{f'GTOItems.CELL_COMPONENT_{size}M': f'cell_component_{size}m' for size in (1, 4, 16, 64, 256)},
}
CLASS = '''\
package dev.gtoceum.core.ae;

import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTAEMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.GTCraftingComponents;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.utils.RLUtils;
import dev.gtoceum.core.utils.RegistriesUtils;
import dev.gtoceum.core.utils.TagUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

final class GeneratedAERecipes {
    static void init() {
@RECIPES@
    }
}
'''


def statements(loader, names):
    """(name, statement) of the recipes to take from a loader."""
    text = (GTO_JAVA / loader).read_text()
    if names is None:
        text = text[:text.index('public static void initJsonFilter')]
        before, expert = text.split('if (GTORules.RECIPE_TIER.isExpert()) {')
        text = before + expert.split('} else {', 1)[1]
    found = [(re.search(r'"([^"]+)"', match[0])[1], dedent(match[0])) for match in re.finditer(
        r'(?m)^ +(?:VanillaRecipeHelper\.addShape(?:d|less)Recipe|[A-Z_]+_RECIPES\.(?:recipeBuilder|builder))\([^;]+;',
        text)]
    if names is None:
        return [(name, statement) for name, statement in found
                if not re.search(r'ManaMachine\.|botania:', statement) and name != 'quest_ae_detector']
    # Some loaders use a name again for an unrelated recipe. The first is the one meant.
    first = dict(reversed(found))
    if missing := names - first.keys():
        raise ValueError(f'GTOCore no longer has these recipes in {loader}: {missing}')
    return [(name, first[name]) for name in dict(found) if name in names]


def convert(name, statement):
    if name == 'matter_condenser':
        # Stellaris' tier-one tank uses the original iron corners. Keep all eight inputs.
        statement = replace(statement, {'"ABA"': '"BAB"', '"B B"': '"A A"'})
    for old, new in RENAMED.items():
        statement = statement.replace(old, new)
    for field, item in ITEMS.items():
        statement = re.sub(rf'(?<![\w.]){re.escape(field)}\b(?:\.asItem\(\))?',
                           f'RegistriesUtils.getItem("gtoceum_core:{item}")', statement)
    statement = re.sub(r'\.(inputItems|outputItems)\(("[\w:]+")', r'.\1(RegistriesUtils.getItem(\2)', statement)
    item = r'CoreAE\.\w+\.get\(\)\.asItem\(\)|RegistriesUtils\.getItem\("[\w:]+"\)'
    return re.sub(rf'(GtoceumCore\.id\("\w+"\), )({item})', r'\1new ItemStack(\2)', statement)


def port():
    groups = {'': [], 'extendedae': [], 'merequester': []}
    for loader, names in LOADERS.items():
        for name, statement in statements(loader, names):
            statement = convert(name, statement)
            mod = next((mod for mod in groups if mod and f'"{mod}:' in statement), '')
            if name == 'infinite_resource_provider':
                mod = 'extendedae'
            groups['' if name in UNGUARDED else mod].append(statement)
    for machine, item in CONVERTERS.items():
        groups[''].append(f'''VanillaRecipeHelper.addShapelessRecipe(GtoceumCore.id("{item}"),
        RegistriesUtils.getItemStack("gtoceum_core:{item}"), TagUtils.createCItemTag("ingots"),
        RegistriesUtils.getItem("gtoceum_core:{machine}"));''')
    recipes = [indent('\n\n'.join(groups['']), ' ' * 8)]
    for mod in ('extendedae', 'merequester'):
        recipes += [f'        if (ModList.get().isLoaded("{mod}")) {{',
                    indent('\n\n'.join(groups[mod]), ' ' * 12), '        }']
    text = CLASS.replace('@RECIPES@', '\n'.join(recipes))
    text = research_gates(tag_prefixes(crafting(recipe_ids(text))), research.port())
    text = text.replace('.save();', '.save(CoreRecipes.output());')
    # Put the grid and the ingredient keys back on lines of their own, which `crafting` has joined.
    text = re.sub(r""", (?='[A-Z]', |"[A-Z ]{1,3}", )""", ',\n                ', text)
    write_changed(CORE_JAVA / 'ae/GeneratedAERecipes.java', header(list(LOADERS), 'port-ae', [
        "The recipes of GTOCore's normal difficulty. They use the IDs and APIs of the versions in the pack and core's "
        'equivalents of its network parts. Those with items of an optional add-on only load with it.'])
        + tidy_imports(text))
    print(f'{sum(map(len, groups.values()))} AE2 recipes')
