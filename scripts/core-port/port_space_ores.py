# SPDX-License-Identifier: MIT
"""Extract the planetary and Alfheim host stones and material sets from GTOCore's dimension-filtered veins."""
from collections import defaultdict
from pathlib import Path
import re
import sys

from upstream import revision
from java_source import Outputs
from space_veins import data_for_vein, emit, moon_cheese


def main(source, core):
    path = 'src/main/java/com/gtocore/common/data/GTOOres.java'
    text = (source / path).read_text(encoding='utf-8')
    prefix = (source / 'src/main/java/com/gtocore/api/data/tag/GTOTagPrefix.java').read_text(encoding='utf-8')
    hosts = set(re.findall(r'TagPrefix (\w+)_STONE = ore\(', prefix)) - {'SCULK', 'LIVING'}
    alfheim = set()
    alfheim_veins = 0
    ores = defaultdict(set)
    out = Outputs(core, 'port_space_ores')
    found_leyline = False
    crystal_veins = set()
    resources = core / 'src/main/resources'
    for vein in text.split('private static final GTOreDefinition ')[1:]:
        dimensions = re.search(r'dimensionFilter\(dimensions\((.*?)\)\)', vein)
        if 'ALFHEIM' in dimensions[1].split(', '):
            # Masterful Botany's Alfheim is livingrock, like MythicBotany's. Every material here is GTOCore's own.
            source_vein = re.sub(r'(?<=BlockDefinition\()\w+|(?<=surfaceRock\()\w+',
                                 lambda m: 'GTOMaterials.' + m[0], vein.split(';')[0])
            name, data = data_for_vein(source_vein, 'gtoceum_core:alfheim', 'masterfulbotany:alfheim')
            out.json(resources / 'magic/alfheim/data/gtoceum_core/gtceu/ore_vein/alfheim' / (name + '.json'), data)
            alfheim.update(re.findall(r'(?:Dike|Vein)BlockDefinition\(GTOMaterials\.(\w+)', source_vein))
            alfheim_veins += 1
        if vein.startswith('ANIMA_TREE_LEYLINE '):
            found_leyline = True
            if 'ANCIENT_WORLD' not in dimensions[1].split(', '):
                raise ValueError('Review changed Ancient World leyline dimensions')
            leyline = re.sub(r'(?<=DikeBlockDefinition\()\w+|(?<=surfaceRock\()\w+',
                             lambda m: 'GTOMaterials.' + m[0], vein.split(';')[0])
            dimension = 'gtoceum_core:ancient_world'
            name, data = data_for_vein(leyline, dimension, dimension)
            out.json(resources / 'ae_progression/data/gtoceum_core/gtceu/ore_vein/ancient_world' / (name + '.json'), data)
        if vein.startswith(('CRYSTAL_VEIN_WATER_FIRE ', 'CRYSTAL_VEIN_EARTH_WIND ')):
            # The elemental crystal dikes feed the Alchemy Cauldron. GregTech Modern's own veins stay in the Overworld,
            # so only these magic dikes join them.
            if not {'OVERWORLD', 'ALFHEIM', 'OTHERSIDE'} <= set(dimensions[1].split(', ')):
                raise ValueError('Review changed elemental crystal vein dimensions')
            crystal = re.sub(r'(?<=DikeBlockDefinition\()\w+|(?<=surfaceRock\()\w+',
                             lambda m: 'GTOMaterials.' + m[0], vein.split(';')[0])
            name, data = data_for_vein(crystal, 'gtoceum_core:overworld', 'minecraft:overworld')
            out.json(resources / 'data/gtoceum_core/gtceu/ore_vein/overworld' / (name + '.json'), data)
            crystal_veins.add(name)
            continue
        bodies = set(dimensions[1].split(', ')) & hosts
        if vein.startswith('MOON_CHEESE_VEIN '):
            out.json(resources / 'space/stellaris_far_orbits/data/gtoceum_core/gtceu/ore_vein/moon/moon_cheese_vein.json',
                     moon_cheese(vein))
            continue
        targets = bodies | (set(dimensions[1].split(', ')) & {'BARNARDA_C'})
        if not targets:
            continue
        emit(out, core / 'src/main/resources/space', vein.split(';')[0], targets)
        materials = re.findall(r'(?:\.mat|DikeBlockDefinition|VeinBlockDefinition)\(((?:GTOMaterials\.)?\w+)[,)]', vein)
        if not materials:
            raise ValueError(f'Unrecognized vein {vein.split()[0]}')
        for body in bodies:
            ores[body].update(materials)
    if hosts != set(ores):
        raise ValueError(f'Missing planetary ore sets: {hosts - set(ores)}')

    if not found_leyline:
        raise ValueError('Missing upstream Anima Tree Leyline')
    if alfheim_veins != 6:
        raise ValueError(f'Review changed Alfheim veins: {alfheim_veins}')
    if len(crystal_veins) != 2:
        raise ValueError(f'Missing upstream elemental crystal veins: {crystal_veins}')
    out.close()
    print(f'{len(out.written) - 3 - alfheim_veins} planetary vein entries, one Ancient World leyline, '
          f'two Overworld crystal dikes and {alfheim_veins} Alfheim veins')
    cases = []
    for body, values in sorted(ores.items()):
        names = sorted(values)
        lines = [', '.join(names[i:i+5]) for i in range(0, len(names), 5)]
        cases.append('            case ' + body + ' -> Set.of(\n                    ' +
                     ',\n                    '.join(lines) + ');')
    names = [f'GTOMaterials.{name}' for name in sorted(alfheim)]
    lines = [', '.join(names[i:i+4]) for i in range(0, len(names), 4)]
    livingrock = ',\n                '.join(lines)
    output = f"""// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at {revision(source)}:
// {path}
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Generated by scripts/core-port/port_space_ores.py from the dimension filters and material entries.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import dev.gtoceum.core.common.data.GTOMaterials;

import java.util.Set;

import static com.gregtechceu.gtceu.common.data.GTMaterials.*;

final class PlanetaryMaterials {{
    private PlanetaryMaterials() {{}}

    static Set<MaterialRegistryEntry> forBody(SpaceBody body) {{
        return switch (body) {{
{chr(10).join(cases)}
            default -> Set.of();
        }};
    }}

    /** The veins in Alfheim's livingrock. */
    static Set<MaterialRegistryEntry> forAlfheim() {{
        return Set.of(
                {livingrock});
    }}
}}
"""
    target = core / 'src/main/java/dev/gtoceum/core/api/space/PlanetaryMaterials.java'
    target.write_text(output, encoding='utf-8', newline='\n')
    print(f'{len(ores)} host stones, {sum(map(len, ores.values()))} material pairs')


if __name__ == '__main__':
    main(Path(sys.argv[1]), Path(sys.argv[2]))
