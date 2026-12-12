"""Writes the data for GTOCEuM Core's port of GTOCore's fluids and damage types.

Usage: python port_fluids.py <GTOCore-Main checkout> <GTOCEuM core/ directory>

Writes, from GTOCore's generated resources:
- the fluid blocks' blockstates and models. Gelid Cryotheum's and Blazing Pyrotheum's are hand-made in GTOCore, so
  they get the particle-only model that registrate makes for a fluid block;
- the buckets' 26.1 client item definitions, as NeoForge fluid container models, with GTOCore's gas flip;
- the fluid tags, with Forge tags as common (c) tags;
- the damage types.

The fluids themselves are declared in core's GTOFluids. The output keeps GTOCore's license.
"""
# SPDX-License-Identifier: MIT
import json
import pathlib
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from java_source import Outputs  # noqa: E402

GTO_GENERATED = pathlib.Path(sys.argv[1]) / 'src/generated/resources'
CORE = pathlib.Path(sys.argv[2])
RESOURCES = CORE / 'src/main/resources'
ASSETS = RESOURCES / 'assets/gtoceum_core'
NS = 'gtoceum_core'
# Fluids whose blocks GTOCore models by hand, with the still texture their particle uses
HAND_MADE = {'gelid_cryotheum': 'block/fluid/gelid_cryotheum', 'blazing_pyrotheum': 'block/fluid/blazing_pyrotheum'}


def gto_json(path):
    return json.loads(path.read_text(encoding='utf-8').replace('"gtocore:', f'"{NS}:'))


def main():
    out = Outputs(CORE, 'port_fluids')
    fluids = []
    for bucket in sorted((GTO_GENERATED / 'assets/gtocore/models/item').glob('*_bucket.json')):
        model = gto_json(bucket)
        if model.get('loader') != 'forge:fluid_container':
            continue
        name = model['fluid'].split(':', 1)[1]
        fluids.append(name)
        out.json(ASSETS / 'items' / bucket.name, {'model': {
            'type': 'neoforge:fluid_container',
            'fluid': model['fluid'],
            'flip_gas': model.get('flip_gas', False),
            'textures': {'base': 'minecraft:item/bucket', 'fluid': 'neoforge:item/mask/bucket_fluid'},
        }})
        state = GTO_GENERATED / 'assets/gtocore/blockstates' / f'{name}.json'
        if state.exists():
            blockstate = gto_json(state)
            block_model = gto_json(GTO_GENERATED / 'assets/gtocore/models/block' / f'{name}.json')
        else:
            blockstate = {'variants': {'': {'model': f'{NS}:block/{name}'}}}
            block_model = {'textures': {'particle': f'{NS}:{HAND_MADE[name]}'}}
        out.json(ASSETS / 'blockstates' / f'{name}.json', blockstate)
        out.json(ASSETS / 'models/block' / f'{name}.json', block_model)

    tags = 0
    for path in sorted((GTO_GENERATED / 'data').glob('*/tags/fluids/**/*.json')):
        ns = path.relative_to(GTO_GENERATED / 'data').parts[0]
        name = path.relative_to(GTO_GENERATED / 'data' / ns / 'tags/fluids').with_suffix('').as_posix()
        values = [v for v in json.loads(path.read_text(encoding='utf-8'))['values']
                  if isinstance(v, str) and v.startswith('gtocore:')]
        if values:
            tags += 1
            out.json(RESOURCES / 'data' / {'forge': 'c', 'gtocore': NS}.get(ns, ns) / 'tags/fluid' / f'{name}.json',
                     {'values': [v.replace('gtocore:', f'{NS}:') for v in values]})

    # GregTech Modern 8 matches a fluid stack in a recipe by the tag c:<fluid path>, as its own fluids have
    for name in fluids:
        out.json(RESOURCES / 'data/c/tags/fluid' / f'{name}.json',
                 {'values': [f'{NS}:{name}', f'{NS}:flowing_{name}']})
    tags += len(fluids)

    damage_types = sorted((GTO_GENERATED / 'data/gtocore/damage_type').glob('*.json'))
    for path in damage_types:
        out.json(RESOURCES / 'data' / NS / 'damage_type' / path.name, gto_json(path))
    out.close()
    print(f'{len(fluids)} fluids, {tags} fluid tags, {len(damage_types)} damage types')


main()
