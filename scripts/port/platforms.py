# SPDX-License-Identifier: MIT
"""Ports the layouts and costs of GTOCore's industrial platforms, with palettes of installed blocks."""
import json
import re

from port import mbs
from port.common import GTO_JAVA, GTO_RESOURCES, RESOURCES
from workspace import write_changed

REPLACEMENTS = {
    'ad_astra:glowing_calorite_pillar': 'minecraft:ochre_froglight',
    'botania:lavender_quartz_pillar': 'minecraft:quartz_pillar',
    'factory_blocks:hazard': 'minecraft:yellow_concrete',
    'gtceu:gray_lamp': 'minecraft:pearlescent_froglight',
    'xtonesreworked:korp_block_7': 'minecraft:polished_deepslate',
    'xtonesreworked:zion_block_15': 'minecraft:polished_diorite',
}


def block_id(name):
    if name.startswith('chisel:'):
        return 'minecraft:' + name.rsplit('/', 1)[1]
    return REPLACEMENTS.get(name, name.replace('gtocore:', 'gtoceum_core:'))


def port():
    assets = GTO_RESOURCES / 'platforms/gtocore'
    data = (GTO_JAVA / 'common/machine/noenergy/PlatformDeployment/PlatformTemplateStorage.java').read_text()
    target = RESOURCES / 'gtoceum_core'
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
        raw = json.loads((assets / palette).read_text())
        for entry in raw.values():
            block = block_id(entry['id'])
            if block != entry['id']:
                entry['properties'] = {}
            entry['id'] = block
        entries.append(dict(name=name, author=author, shape=shape, cost=cost, palette=raw))
        layout = assets / (shape + '.mbs')
        piece = mbs.read(layout)
        if (piece.char_dir, piece.string_dir, piece.aisle_dir) != ('LEFT', 'UP', 'FRONT'):
            raise ValueError(f'Unexpected platform orientation for {name}')
        if len({len(a) for a in piece.aisles}) != 1 or len({len(row) for a in piece.aisles for row in a}) != 1:
            raise ValueError(f'Non-rectangular platform {name}')
        if unmapped := set(piece.symbols()) - raw.keys():
            raise ValueError(f'Missing symbols for {name}: {unmapped}')
        mbs.copy(layout, target / 'pattern/platforms' / (shape + '.mbs'))
    if len(entries) != data.count('.addStructure(') or not entries:
        raise ValueError('Unhandled industrial platform preset')
    write_changed(target / 'platforms.json', json.dumps(entries, ensure_ascii=False, indent=2) + '\n')
