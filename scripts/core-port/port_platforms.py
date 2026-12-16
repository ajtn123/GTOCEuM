# SPDX-License-Identifier: MIT
"""Retain the built-in deployment layouts and costs, adapting their palettes to installed blocks."""
import json
import re

import mbs
from java_source import write_changed


def block_id(name):
    if name.startswith('chisel:'):
        return 'minecraft:' + name.rsplit('/', 1)[1]
    replacements = {
        'ad_astra:glowing_calorite_pillar': 'minecraft:ochre_froglight',
        'botania:lavender_quartz_pillar': 'minecraft:quartz_pillar',
        'factory_blocks:hazard': 'minecraft:yellow_concrete',
        'gtceu:gray_lamp': 'minecraft:pearlescent_froglight',
        'xtonesreworked:korp_block_7': 'minecraft:polished_deepslate',
        'xtonesreworked:zion_block_15': 'minecraft:polished_diorite',
    }
    return replacements.get(name, name.replace('gtocore:', 'gtoceum_core:'))


def generate(upstream, core):
    assets = upstream / 'src/main/resources/platforms/gtocore'
    source = upstream / 'src/main/java/com/gtocore/common/machine/noenergy/PlatformDeployment/PlatformTemplateStorage.java'
    data = source.read_text(encoding='utf-8')
    target = core / 'src/main/resources/gtoceum_core'
    entries = []
    for name, body in re.findall(r'\.addStructure\(structure\("([^"]+)"\)(.*?)\.build\(\)\)', data, re.S):
        author = re.search(r'\.source\("([^"]+)"\)', body)[1]
        shape = re.search(r'\.resource\(GTOCore.id\(in\("([^"]+)"\)\)', body)[1]
        palette = re.search(r'\.symbolMap\(GTOCore.id\(in\("([^"]+)"\)\)', body)[1]
        cost = [0, 0, 0]
        for index, count in re.findall(r'\.materials\((\d+), (\d+)\)', body):
            cost[int(index)] = int(count)
        if not any(cost) or '.extraMaterials' in body or '..' in shape:
            raise ValueError(f'Review deployment costs and shape for {name}')
        raw = json.loads((assets / palette).read_text(encoding='utf-8'))
        for entry in raw.values():
            block = block_id(entry['id'])
            if block != entry['id']:
                entry['properties'] = {}
            entry['id'] = block
        entries.append(dict(name=name, author=author, shape=shape, cost=cost, palette=raw))
        path = target / 'pattern/platforms' / (shape + '.mbs')
        source_layout = assets / (shape + '.mbs')
        piece = mbs.read(source_layout)
        if (piece.char_dir, piece.string_dir, piece.aisle_dir) != ('LEFT', 'UP', 'FRONT'):
            raise ValueError(f'Unexpected platform orientation for {name}')
        if len({len(a) for a in piece.aisles}) != 1 or len({len(row) for a in piece.aisles for row in a}) != 1:
            raise ValueError(f'Non-rectangular platform {name}')
        if unmapped := set(piece.symbols()) - raw.keys():
            raise ValueError(f'Missing symbols for {name}: {unmapped}')
        layout = source_layout.read_bytes()
        if not path.exists() or path.read_bytes() != layout:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(layout)
    if len(entries) != data.count('.addStructure(') or not entries:
        raise ValueError('Unhandled industrial platform preset')
    write_changed(target / 'platforms.json', json.dumps(entries, ensure_ascii=False, indent=2) + '\n')
