# SPDX-License-Identifier: MIT
"""Generate the normal-preset AE recipes. Run with the same two paths as port_recipes.py."""
import re
import sys
from pathlib import Path
from textwrap import indent, dedent

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).parent))
import port_research
from port_recipes import GTO, CORE_JAVA, REVISION, port_crafting, port_recipe_ids, port_research_gates, \
    port_tag_prefixes

source = GTO / 'data/recipe'
out = CORE_JAVA / 'dev/gtoceum/core/ae/GeneratedAERecipes.java'
extra = {
    '../../integration/ae/SpeedCards': {'speed_card'},
    'MachineRecipe': {'me_disk_storage', 'me_disk_box', 'me_void_box'},
    'GTMTRecipe': {'infinite_resource_provider'},
    'MEHatchRecipes': {'me_muffler_hatch', 'me_export_buffer', 'me_tag_filter_stock_bus_part_machine',
                       'me_tag_filter_stock_hatch_part_machine', 'me_tag_filter_input_bus_part_machine',
                       'me_tag_filter_input_hatch_part_machine', 'me_requestable_input_bus_machine',
                       'me_requestable_input_hatch_machine', 'me_input_buffer_part_machine', 'me_extend_pattern_buffer',
                       'me_extend_pattern_buffer_ultra'},
    # The general Vanilla loader already handles the wired facility_terminal.
    'classified/Vanilla': {'ancient_reactor_core', 'me_2in1_terminal',
                           'wireless_facility_management_terminal', 'tesseract_target_marker'},
    'classified/Assembler': {'me_storage_access_hatch', 'me_configurable_storage_access_hatch', 'me_energy_substation',
                             'me_energy_access_hatch', *(f'cell_component_{n}m' for n in [1, 4, 16, 64, 256]),
                             *(f't{n}_me_storage_core' for n in range(1, 6))},
    'classified/AssemblerA': {'me_big_storage_access_hatch', 'me_io_storage_access_hatch',
                              'crafting_cpu_interface', 'me_cpu', 'advanced_tesseract_generator',
                              *(f't{n}_crafting_storage_core' for n in range(1, 6))}
}
aliases = {
    'CIRCUITS[0]': 'CustomTags.MV_CIRCUITS',
    'ConventionTags.ALL_FLUIX': 'AEItems.FLUIX_CRYSTAL.asItem()',
    'new MaterialEntry(plateDouble,': 'new MaterialEntry(TagPrefix.plateDouble,',
    'MultiBlockG.ANCIENT_REACTOR_CORE': 'CoreAE.REACTOR.get()',
    'MultiBlockG.ME_DISK_STORAGE': 'CoreAE.ARRAY.get()',
    'GTAEMachines.ME_DISK_BOX': 'CoreAE.DISK.get()',
    'GTAEMachines.ME_STORAGE_ACCESS_HATCH': 'CoreAE.ACCESS.get()',
    'GTAEMachines.CRAFTING_CPU_INTERFACE': 'CoreAE.CPU.get()',
    'MultiBlockG.ME_CPU': 'CoreAE.SUPER.get()',
    'GTOMachines.ADVANCED_TESSERACT_GENERATOR': 'CoreAE.ROUTER.get()',
    'GTOMachines.TESSERACT_GENERATOR.asItem()': 'AEBlocks.QUANTUM_RING.asItem()',
    'TieredInterfaces.block(1)': 'AEBlocks.INTERFACE',
    'GTOItems.WIRELESS_WFT': 'CoreAE.WIRELESS.get()',
    'GTOItems.TESSERACT_TARGET_MARKER': 'CoreAE.MARKER.get()',
    'GTOItems.COORDINATE_CARD.asItem()': 'AEItems.MEMORY_CARD.asItem()',
    'GTOAEParts.ME_2IN1_TERMINAL.get().stack(1)': 'new ItemStack(CoreAE.DUAL.get())',
    'EPPItemAndBlock.EX_PATTERN_TERMINAL': 'ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:ex_pattern_access_part") : AEParts.PATTERN_ACCESS_TERMINAL.asItem()',
    'EPPItemAndBlock.PATTERN_PROVIDER_UPGRADE.getDefaultInstance()': 'RegistriesUtils.getItemStack("extendedae:pattern_provider_upgrade")',
    'EPPItemAndBlock.SILICON_BLOCK': 'RegistriesUtils.getItemStack("extendedae:silicon_block")',
    'ConventionTags.IRON_INGOT': 'Items.IRON_INGOT',
    'ConventionTags.GLASS': 'Items.GLASS',
    'expatternprovider:': 'extendedae:',
    'GTMachines.HULL[HV])': 'GTMachines.HULL[HV].asItem())',
    '(Item) FIELD_GENERATOR.get(GTValues.HV)': 'GTItems.FIELD_GENERATOR_HV.asItem()',
    'TagUtils.createForgeItemTag("silicon")': 'AEItems.SILICON.asItem()',
    'GTORules.RECIPE_TIER.isExpert() ? 4 : 8': '8',
    'GTORules.RECIPE_TIER.isExpert() ? CustomTags.LV_CIRCUITS : CustomTags.ULV_CIRCUITS': 'CustomTags.ULV_CIRCUITS',
    '.inputItems(t1, t2)': '.inputItems(TagPrefix.dust, GTMaterials.Redstone)',
    'GTOTagPrefix.dust, GTOMaterials.ElectronicGradeSilicon, buffer': 'TagPrefix.dust, GTOMaterials.ElectronicGradeSilicon, 32',
    'GTORules.RECIPE_TIER.isExpert() ? GTOMaterials.ManaDiamond : GTMaterials.Diamond, buffer': 'GTMaterials.Diamond, 32',
    'GTORules.RECIPE_TIER.isExpert() ? GTOMaterials.InfusedGold : GTMaterials.Gold, buffer': 'GTMaterials.Gold, 32',
    ', buffer)': ', 32)',
}
# GTOCore's machine constants, and core's block for each
machines = {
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
    'GTAEMachines.ME_EXTEND_PATTERN_BUFFER_ULTRA': 'me_extend_pattern_buffer_ultra_v2',
    'GTAEMachines.ME_EXTEND_PATTERN_BUFFER': 'me_extend_pattern_buffer_v2',
    'GTAEMachines.ME_CONFIGURABLE_STORAGE_ACCESS_HATCH': 'me_configurable_storage_access_hatch',
    'GTAEMachines.ME_BIG_STORAGE_ACCESS_HATCH': 'me_big_storage_access_hatch',
    'GTAEMachines.ME_IO_STORAGE_ACCESS_HATCH': 'me_io_storage_access_hatch',
    'GTAEMachines.ME_ENERGY_ACCESS_HATCH': 'me_energy_access_hatch',
    'MultiBlockG.ME_ENERGY_SUBSTATION': 'me_energy_substation',
    '(MUFFLER_HATCH_ME': 'me_muffler_hatch_v2',
}
# MEHatchRecipes' tiers for the normal preset
aliases |= {'basicMEHullTier': 'MV', 'advancedMEHullTier': 'HV',
            'EPPItemAndBlock.EX_PATTERN_PROVIDER.asItem()': 'ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:ex_pattern_provider") : AEBlocks.PATTERN_PROVIDER.asItem()',
            'EPPItemAndBlock.EX_IO_PORT': 'ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:ex_io_port") : AEBlocks.IO_PORT.asItem()'}
for gto, block in machines.items():
    item = f'RegistriesUtils.getItem("gtoceum_core:{block}")'
    aliases[gto + '.asItem()'] = item
    aliases[gto] = item if gto[0] != '(' else '(' + item
# Recipes with a stand-in for an optional add-on's block, so they load without it
UNGUARDED = {'me_2in1_terminal', 'me_extend_pattern_buffer', 'me_extend_pattern_buffer_ultra', 'me_io_storage_access_hatch'}
# Vanilla.addUpg: a machine and an ingot make the item that converts a placed machine.
replacers = {
    'me_storage_access_hatch': 'me_storage_access_hatch_replacer',
    'me_big_storage_access_hatch': 'me_bigint_storage_access_hatch_replacer',
    'me_io_storage_access_hatch': 'me_io_port_storage_access_hatch_replacer',
    'me_extend_pattern_buffer_v2': 'ex_pattern_buffer_upgrader',
    'me_extend_pattern_buffer_ultra_v2': 'ex_pattern_buffer_ultra_upgrader',
}
for n in (1, 4, 16, 64, 256):
    aliases[f'GTOItems.CELL_COMPONENT_{n}M'] = f'RegistriesUtils.getItem("gtoceum_core:cell_component_{n}m")'
for n in range(1, 6):
    aliases[f'GTOBlocks.T{n}_ME_STORAGE_CORE'] = f'CoreAE.STORAGE.get({n - 1}).get()'
    aliases[f'GTOBlocks.T{n}_CRAFTING_STORAGE_CORE'] = f'CoreAE.CORES.get({n - 1}).get()'

header = f"""// Ported from GTOCore-Main at {REVISION}. See scripts/core-port/port_ae.py for source files.
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: normal preset, modern IDs and APIs, optional add-on guards, equivalent network parts.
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
import dev.gtoceum.core.GtoceumCore;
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

final class GeneratedAERecipes {{
    static void init() {{
"""
groups = {'': [], 'extendedae': [], 'merequester': []}
for name in ['ae2/AE2', *extra]:
    text = (source / (name + '.java')).read_text(encoding='utf-8')
    if name == 'ae2/AE2':
        text = text[:text.index('public static void initJsonFilter')]
        before, expert = text.split('if (GTORules.RECIPE_TIER.isExpert()) {')
        text = before + expert.split('} else {', 1)[1]
    remaining = extra.get(name, set()).copy()
    for match in re.finditer(r'(?m)^ +(?:VanillaRecipeHelper\.addShape(?:d|less)Recipe|[A-Z_]+_RECIPES\.(?:recipeBuilder|builder))\([^;]+;', text):
        statement = dedent(match.group())
        recipe = re.search(r'"([^"]+)"', statement)[1]
        if name in extra:
            if recipe not in remaining:
                continue
            remaining.remove(recipe)
        elif 'ManaMachine.' in statement or 'botania:' in statement or recipe == 'quest_ae_detector':
            continue
        if recipe == 'matter_condenser':
            # Stellaris' tier-one tank uses the original iron corners. Keep all eight inputs.
            statement = statement.replace('"ABA"', '"BAB"').replace('"B B"', '"A A"')
        for old, new in aliases.items():
            statement = statement.replace(old, new)
        statement = re.sub(r'\.(inputItems|outputItems)\(("[\w:]+")', r'.\1(RegistriesUtils.getItem(\2)', statement)
        statement = statement.replace('GTOCore.id(', 'GtoceumCore.id(')
        statement = re.sub(r'(GtoceumCore.id\("[\w]+"\), )(CoreAE\.\w+\.get\(\).asItem\(\)|RegistriesUtils.getItem\("[\w:]+"\))',
                           r'\1new ItemStack(\2)', statement)
        group = next((mod for mod in groups if mod and f'"{mod}:' in statement), '')
        if recipe in UNGUARDED:
            group = ''
        elif recipe == 'infinite_resource_provider':
            group = 'extendedae'
        groups[group].append(statement)
    if remaining:
        raise ValueError(f'Unmatched recipes in {name}: {remaining}')
for machine, item in replacers.items():
    groups[''].append(f'''VanillaRecipeHelper.addShapelessRecipe(GtoceumCore.id("{item}"),
        RegistriesUtils.getItemStack("gtoceum_core:{item}"), TagUtils.createCItemTag("ingots"),
        RegistriesUtils.getItem("gtoceum_core:{machine}"));''')
for mod, statements in groups.items():
    if mod:
        header += f'        if (ModList.get().isLoaded("{mod}")) {{\n'
    header += indent('\n\n'.join(statements), ' ' * (12 if mod else 8)) + '\n'
    if mod:
        header += '        }\n'
    print(mod or 'ae2', len(statements))
research = port_research.generate(GTO, CORE_JAVA / 'dev/gtoceum/core/api/research/ResearchBranches.java', REVISION)
result = port_research_gates(port_tag_prefixes(port_crafting(port_recipe_ids(header + '    }\n}\n'))), research)
result = result.replace('.save();', '.save(CoreRecipes.output());')
# Keep the original grouping of the grid and ingredient keys after the shared converter flattens arguments.
result = re.sub(r""", (?='[A-Z]', |"[A-Z ]{1,3}", )""", r',\n                ', result)
out.write_text(result, encoding='utf-8', newline='\n')
