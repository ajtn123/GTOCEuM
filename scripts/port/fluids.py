# SPDX-License-Identifier: MIT
"""Ports the data of GTOCore's fluids and its damage types. Core's GTOFluids declares the fluids themselves.

The buckets are NeoForge fluid container models with GTOCore's gas flip.
"""
import json

from port.common import ASSETS, GTO_GENERATED, NAMESPACE, RESOURCES, Outputs, gto_json

# Fluids whose blocks GTOCore models by hand get the particle-only model that registrate makes for a fluid block.
HAND_MADE = {'gelid_cryotheum', 'blazing_pyrotheum'}


def port():
    out = Outputs('fluids')
    assets, data = GTO_GENERATED / 'assets/gtocore', GTO_GENERATED / 'data'
    fluids, tags = [], {}
    for bucket in sorted((assets / 'models/item').glob('*_bucket.json')):
        model = gto_json(bucket)
        if model.get('loader') != 'forge:fluid_container':
            continue
        name = model['fluid'].split(':', 1)[1]
        fluids.append(name)
        out.json(ASSETS / 'items' / bucket.name, {'model': {
            'type': 'neoforge:fluid_container', 'fluid': model['fluid'], 'flip_gas': model.get('flip_gas', False),
            'textures': {'base': 'minecraft:item/bucket', 'fluid': 'neoforge:item/mask/bucket_fluid'},
        }})
        if name in HAND_MADE:
            state = {'variants': {'': {'model': f'{NAMESPACE}:block/{name}'}}}
            block = {'textures': {'particle': f'{NAMESPACE}:block/fluid/{name}'}}
        else:
            state = gto_json(assets / f'blockstates/{name}.json')
            block = gto_json(assets / f'models/block/{name}.json')
        out.json(ASSETS / f'blockstates/{name}.json', state)
        out.json(ASSETS / f'models/block/{name}.json', block)
        # GregTech Modern 8 matches a fluid stack in a recipe by the tag c:<fluid path>, as its own fluids have
        tags[f'c/tags/fluid/{name}'] = [f'{NAMESPACE}:{name}', f'{NAMESPACE}:flowing_{name}']

    for path in sorted(data.glob('*/tags/fluids/**/*.json')):
        values = [value.replace('gtocore:', f'{NAMESPACE}:') for value in json.loads(path.read_text())['values']
                  if isinstance(value, str) and value.startswith('gtocore:')]
        if values:
            namespace = path.relative_to(data).parts[0]
            name = path.relative_to(data / namespace / 'tags/fluids').with_suffix('').as_posix()
            # Forge's tags become common (c) tags.
            namespace = {'forge': 'c', 'gtocore': NAMESPACE}.get(namespace, namespace)
            tags.setdefault(f'{namespace}/tags/fluid/{name}', values)
    for name, values in tags.items():
        out.json(RESOURCES / 'data' / f'{name}.json', {'values': values})

    damage_types = sorted((data / 'gtocore/damage_type').glob('*.json'))
    for path in damage_types:
        out.json(RESOURCES / 'data' / NAMESPACE / 'damage_type' / path.name, gto_json(path))
    out.close()
    print(f'{len(fluids)} fluids, {len(tags)} fluid tags, {len(damage_types)} damage types')
