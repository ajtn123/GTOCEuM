# SPDX-License-Identifier: MIT
"""Port the pack-specific fluid particles, experience tag and GTOCore damage types.

GT8 generates ordinary material tags and fluid bucket models. Chemistry owns industrial blocks.
"""
from port.chemistry import MAGICAL
from port.common import ASSETS, GTO_GENERATED, NAMESPACE, RESOURCES, Outputs, gto_json


def port():
    out = Outputs('fluids')
    for name in MAGICAL:
        out.json(ASSETS / f'blockstates/{name}.json', {
            'variants': {'': {'model': f'{NAMESPACE}:block/{name}'}},
        })
        out.json(ASSETS / f'models/block/{name}.json', {
            'textures': {'particle': f'{NAMESPACE}:block/fluid/fluid_{name}_still'},
        })
    out.json(RESOURCES / 'data/c/tags/fluid/experience.json', {
        'values': [f'{NAMESPACE}:xp_juice', f'{NAMESPACE}:flowing_xp_juice'],
    })
    damage_types = sorted((GTO_GENERATED / 'data/gtocore/damage_type').glob('*.json'))
    for path in damage_types:
        out.json(RESOURCES / 'data' / NAMESPACE / 'damage_type' / path.name, gto_json(path))
    out.close()
    print(f'{len(MAGICAL)} magical liquid blocks, experience tag, {len(damage_types)} damage types')
