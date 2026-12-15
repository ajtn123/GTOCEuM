"""Read supported GTO research declarations, following prerequisites before generating recipe conditions."""
# Tier formulas ported from GTOCore c63ceb70, src/main/java/com/gtocore/data/techtree/ComponentNodes.java.
# Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Changes: generate normal-preset nodes from the source declarations and tier formulas.
import re
from java_source import split_args, write_changed
from java_structure import mask

TIERS = 'LuV ZPM UV UHV UEV UIV UXV OpV MAX'.split()
ROOTS = """DataCenter ScanStation DataStorageIteration ChemicalPlantEnvironmentControl Thermodynamics
           ExcitationCrystalLaser SpaceElevator5 SupercriticalPhaseBasicResearch DataCenterOverclocking
           LaserConditionControlling SuprachronalCircuits""".split()


def discovery(target):
    # Some items have not been ported yet. Keep the exact discovery key so that a missing item never
    # discounts work via a placeholder. The full computation path is still valid.
    if target == 'GTOMachines.ELECTRIC_HEATER' or target.endswith('_MAX_BATTERY'):
        return f'"item/gtoceum_core:{target.split(".")[-1].lower()}"'
    if target.startswith(('GTMaterials.', 'GTOMaterials.')):
        return f'materialKey({target}.get())'
    if target == 'GTMaterialItems.MATERIAL_ITEMS.get(GTOTagPrefix.STAINLESS_STEEL_TARGET, GTMaterials.Uranium238)':
        return 'itemKey(ChemicalHelper.get(GTOTagPrefix.STAINLESS_STEEL_TARGET, GTMaterials.Uranium238).getItem())'
    if target.startswith('FUSION_REACTOR[') or target == 'LARGE_CHEMICAL_REACTOR':
        target = 'GTMultiMachines.' + target
    if target.startswith('GTItems.FIELD_GENERATOR_'):
        return '"item/gtceu:' + target.split('_')[-1].lower() + '_field_generator"'
    target = target.removesuffix('.asItem()')
    if not re.fullmatch(r'\w+\.\w+(?:\[\w+])?', target):
        raise ValueError(f'Unknown discovery {target}')
    return f'itemKey({target}.asItem())'


def generate(gto, output, revision):
    sources = {}
    roots = ROOTS.copy()
    for path in sorted((gto / 'data/techtree').glob('*.java')):
        text = path.read_text(encoding='utf-8')
        for match in re.finditer(r'public static final TechNode (\w+) = ([^;]+);', mask(text)):
            name, body = match[1], text[match.start(2):match.end(2)]
            sources[name] = (path.stem, body)
            if path.stem in ('EnergyNodes', 'ComponentNodes'):
                roots.append(name)

    ids = {}
    lines = []
    visiting = set()

    def emit(name, key, work, discount, target, points, parents, carrier):
        args = ''.join(', ' + parent for parent in parents)
        lines.append(f'        var {name} = ResearchNode.register("{key}", {carrier}, {work}, {discount},')
        lines.append(f'                () -> {target}, {points}{args});')
        ids[name] = key

    def visit(name):
        if name in ids:
            return
        if name in visiting:
            raise ValueError(f'Cyclic prerequisite at {name}')
        visiting.add(name)
        source, body = sources[name]
        key = re.search(r'\.builder\("(\w+)"', body)[1]
        parents = []
        for group in re.findall(r'\.prerequisites\((.*?)\)', body):
            for raw in split_args(group):
                parent = raw.split('.')[-1]
                if parent.startswith('"'):
                    parent = next(n for n, (_, b) in sources.items() if f'.builder({parent},' in b)
                visit(parent)
                parents.append(parent)
        work = re.search(r'\.setCWUNeeded\(([\d *L]+)\)', body)
        if not work:
            raise ValueError(f'Unsupported computation in {source}.{name}')
        work = work[1]
        target, rate = split_args(re.search(r'\.setEureka\((.+?)\)\s*(?:\.|$)', body, re.M)[1])
        rate = {'eurekaRate1': '0.92f', 'eurekaRate2': '0.8f'}.get(rate, rate)
        entries = re.findall(r'\.addMaterialNeeded\((\w+), (\d+)L?\)', body)
        if len(entries) != body.count('.addMaterialNeeded(') or not re.fullmatch(r'[\d.]+[fF]', rate):
            raise ValueError(f'Unsupported research requirement in {source}.{name}')
        points = 'ResearchPoints.EMPTY'
        if entries:
            points = 'ResearchPoints.of(' + ', '.join(f'ResearchTag.{tag}, {count}L' for tag, count in entries) + ')'
        tier = re.search(r'\.tier\((\d+)\)', body)
        if '.tier(' in body and not tier:
            raise ValueError(f'Unsupported carrier tier in {source}.{name}')
        emit(name, key, work, rate, discovery(target), points, parents, int(tier[1]) if tier else 0)
        visiting.remove(name)

    for root in roots:
        visit(root)

    # ComponentNodes builds these two chains in loops. Preserve its normal-preset costs and discounts.
    components = (gto / 'data/techtree/ComponentNodes.java').read_text(encoding='utf-8')
    carriers = [int(n) for n in re.search(r'EnergyIOsTiers = \{([^}]+)}', components)[1].split(',')]
    for tier, label in enumerate(TIERS, 6):
        previous = 'iv' if tier == 6 else TIERS[tier - 7].lower()
        factor = tier << tier
        rate = ['1f', '1f', '0.95f', '0.92f', '0.92f', '0.92f', '0.92f', '0.8f', '0.8f'][tier - 6]
        component = 'ComponentInAssemblyLine' + label.lower()
        assembly = 'ResearchPoints.EMPTY' if tier < 7 else f'ResearchPoints.of(ResearchTag.ASSEMBLY, {64 << (tier - 7)}L)'
        energy = 'ResearchPoints.EMPTY' if tier < 8 else f'ResearchPoints.of(ResearchTag.ENERGY, {32 * (tier << (tier - 8))}L)'
        emit(f'casing{tier}', f'component_casing{tier}', f'{1800 * factor}L', rate + ' - 0.1f',
             f'"item/gtoceum_core:component_assembly_line_casing_{previous}"', assembly,
             [component] + ([f'casing{tier - 1}'] if tier > 6 else []), carriers[tier])
        emit(f'energy{tier}', f'energy_io{tier}', f'{320 * factor}L', rate,
             f'"item/gtceu:{previous}_energy_input_hatch"', energy, [f'energy{tier - 1}'] if tier > 6 else [], carriers[tier])
        ids[f'ComponentCasingsNodes[{label}]'] = ids.pop(f'casing{tier}')
        ids[f'EnergyIOs[{label}]'] = ids.pop(f'energy{tier}')
        ids[f'ComponentInAssemblyLines[{label}]'] = ids[component]

    header = f"""// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at {revision}:
// src/main/java/com/gtocore/data/techtree/{{BaseNodes,ComponentNodes,EnergyNodes,MachinesNode,SpaceNodes}}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Generated by scripts/core-port/port_research.py. Normal rules, stable scan keys and dependency order.
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.common.data.*;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.*;
import dev.gtoceum.core.common.data.machines.GeneratorMultiblock;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockD;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static dev.gtoceum.core.api.research.scanning.DataScanningManager.*;

final class ResearchBranches {{
    static void register() {{
"""
    write_changed(output, header + '\n'.join(lines) + '\n    }\n}\n')
    return ids
