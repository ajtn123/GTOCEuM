# SPDX-License-Identifier: MIT
"""Port GTOCore-Main's MeteoriteRecipe.java against the staged registries."""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'scripts/dev'))
from progression import report_dir

SOURCE = ROOT / 'local/original/GTOCore-Main/src/main/java/com/gtocore/data/recipe/mod/MeteoriteRecipe.java'
OUT = ROOT / 'core/src/main/resources/data/gtoceum_core/meteorite_recipes'
GT, CORE, FAR = 'gtceu:', 'gtoceum_core:', 'stellaris_far_orbits:'
PREFIXES = ['', 'deepslate_', 'netherrack_', 'moon_stone_', 'mars_stone_', 'venus_stone_',
            'mercury_stone_', 'ceres_stone_', 'io_stone_', 'ganymede_stone_', 'enceladus_stone_',
            'titan_stone_', 'pluto_stone_']
ALIASES = dict(tool_matches='matches', tool_matchbox='matchbox', tool_lighter_invar='invar_lighter',
               tool_lighter_platinum='platinum_lighter', robot_arm_ev='ev_robot_arm',
               fluid_regulator_ev='ev_fluid_regulator', field_generator_ev='ev_field_generator',
               nano_processor_assembly_ev='nano_processor_assembly', garnet_red='red_garnet',
               garnet_yellow='yellow_garnet', plutonium239='plutonium_239', plutonium241='plutonium_241', r_t_m_alloy='rtm_alloy')


def name(s):
    s = re.sub(r'(?<!^)(?=[A-Z])', '_', s).lower() if not s.isupper() else s.lower()
    return ALIASES.get(s, s)


def values(body):
    return [v.strip() for v in body.split(',') if v.strip()]


def ore(prefix, material):
    return prefix + name(material.split('.')[-1]) + '_ore'


def convert(source, items):
    def resolve(key):
        if ':' in key:
            return key
        for mod in (GT, CORE, 'stellaris:', FAR, 'botania:'):
            if mod + key in items:
                return mod + key
        raise KeyError(key)

    def entry(raw):
        if raw.startswith('"'):
            return raw.strip('"')
        if '.' not in raw:
            return resolve(raw)
        owner, key = raw.split('.')[:2]
        # The pack has neither the upstream nuke nor Ad Astra's ice shard ore.
        if key == 'NUKE_BOMB':
            return GT + 'industrial_tnt'
        if key == 'MARS_ICE_SHARD_ORE':
            return 'minecraft:packed_ice'
        if owner in ('Items', 'Blocks'):
            return 'minecraft:' + key.lower()
        if owner == 'ItemsRegistry':
            return 'ars_nouveau:' + key.lower()
        if owner == 'AEItems':
            return 'ae2:' + key.lower()
        if owner in ('GTOBlocks', 'ModBlocks') and FAR + key.lower() in items:
            return FAR + key.lower()
        return resolve(name(key))

    def chemical(m):
        tag, mat = m.groups()
        if tag.startswith('ore'):
            return ore({'ore': '', 'oreDeepslate': 'deepslate_', 'oreNetherrack': 'netherrack_'}[tag], mat)
        return {'plateDense': 'dense_{}_plate', 'FLAKES': '{}_flake', 'dust': '{}_dust',
                'ingot': '{}_ingot'}[tag].format(name(mat))

    src = re.sub(r'//[^\n]*', '', source)
    src = re.sub(r'ChemicalHelper.get(?:Block|Item)\(\w+\.(\w+),\s*\w+\.(\w+)\)', chemical, src)
    src = src.replace('RegistriesUtils.getBlock("ad_astra:sky_stone")', 'stellaris_far_orbits:sky_stone')
    result = {}

    def add(key, cost, model, catalyst, blocks, weights, layer=None):
        assert len(blocks) == len(weights) and all(w > 0 for w in weights), key
        assert key not in result, key
        result[key] = dict(input=key, source=int(cost), model=int(model), catalysts=catalyst,
                           meteorites=blocks, weights=weights)
        if layer:
            result[key]['layer'] = layer

    direct, other = src.split('Material[][] materials')
    for raw in direct.split('MeteoriteRegistryHelper.registerMeteoriteType(')[1:]:
        raw = raw.split(');')[0]
        key, cost, model, catalyst = values(raw.split('new ')[0])
        arrays = re.findall(r'\{([^{}]*)\}', raw)
        add(entry(key), cost, model, entry(catalyst), list(map(entry, values(arrays[0]))),
            *[list(map(int, values(a))) for a in arrays[1:]])

    def array(label):
        return other.split(label + ' = new ')[1].split('{', 1)[1].split('};')[0]

    def rows(body):
        return [values(row) for row in re.findall(r'\{([^{}]*)\}', body)]

    inputs, costs, catalysts = (values(array(k)) for k in ('inputItem', 'source', 'consumeitem'))
    stones, base = rows(array('stones')), rows(array('stonesWeights'))
    minerals, weights = rows(other.split('};')[0]), rows(array('material_weights'))
    assert len(inputs) == len(costs) == len(catalysts) * 2 == len(PREFIXES) * 2
    for i, key in enumerate(inputs):
        j = i // 2
        shell = list(map(entry, stones[j]))
        rock = list(map(int, base[j]))
        ores = [resolve(ore(PREFIXES[j], m)) for m in minerals[i]]
        add(entry(key), costs[i], 3, entry(catalysts[j]), shell + ores + shell,
            rock + list(map(int, weights[i])) + rock, [len(shell) + len(ores), len(shell), 60, 10])
    return result


if __name__ == '__main__':
    items = set.union(*(set(json.loads((report_dir(dev) / 'supply-survival.json').read_text(
        encoding='utf8'))['items']) for dev in (False, True)))
    palettes = convert(SOURCE.read_text(encoding='utf8'), items)
    if len(palettes) != 48:
        raise ValueError('Review the upstream palette count and pack reload expectations')
    for key, data in palettes.items():
        filename = 'stone' if key == 'minecraft:air' else key.split(':')[1]
        output = OUT
        if any(block.startswith('gtceu:mars_stone_') for block in data['meteorites']):
            output = ROOT / 'core/src/main/resources/space/mars/data/gtoceum_core/meteorite_recipes'
            output.mkdir(exist_ok=True, parents=True)
        encoded = json.dumps(data, indent=2)
        for array in ('weights', 'layer'):
            if array in data:
                encoded = re.sub(rf'"{array}": \[[^]]*\]', f'"{array}": {data[array]}', encoded)
        (output / (filename + '.json')).write_text(encoded + '\n', encoding='utf8', newline='\n')
    print(len(palettes), 'meteorites')
