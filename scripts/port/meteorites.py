# SPDX-License-Identifier: MIT
"""Keep GTO's selectors and utility palettes. Build the ore mixes from Mineralogy's actual deposits."""
import json
import re
from collections import Counter
from dataclasses import dataclass
from math import ceil

from audit.vein_origins import ore_id, specimens
from port import mineralogy
from port.common import GTO_JAVA, NAMESPACE, RESOURCES
from workspace import ROOT, write_changed

PALETTES = RESOURCES / 'data' / NAMESPACE / 'meteorite_recipes'
ATTUNEMENTS = PALETTES.parent / 'recipe/meteorite_attunement'
OBSIDIAN = ROOT / 'mods/ars-meteorites/src/main/resources/data/arsmeteorites/meteorite_recipes/example.json'
ORIGINAL = GTO_JAVA / 'data/recipe/mod/MeteoriteRecipe.java'
VEINS = mineralogy.RESOURCES / 'veins'
FAR = 'stellaris_far_orbits:'
ALIASES = dict(tool_matches='matches', tool_matchbox='matchbox', tool_lighter_invar='invar_lighter',
               tool_lighter_platinum='platinum_lighter', robot_arm_ev='ev_robot_arm',
               fluid_regulator_ev='ev_fluid_regulator', field_generator_ev='ev_field_generator',
               nano_processor_assembly_ev='nano_processor_assembly', plutonium241='plutonium_241',
               r_t_m_alloy='rtm_alloy')


@dataclass(frozen=True)
class Deposit:
    world: str
    veins: str
    source_per_ore: int
    richness: float = 1.0


# Common and concentrated selectors target different beds. The cost is per expected ore in a
# radius-five sphere. Richness scales the vein's natural density inside the rocky rind.
DEPOSITS = {
    'air': Deposit('overworld', 'iron iron_gold', 100, .05),
    'coal': Deposit('overworld', 'coal', 100, .6),
    'iron_ingot': Deposit('overworld', 'iron', 140, .6),
    'copper_ingot': Deposit('overworld', 'copper', 140, .6),
    'gold_ingot': Deposit('overworld', 'iron_gold', 260, .6),
    'diamond': Deposit('overworld', 'carbon', 600, .4),
    'nether_brick': Deposit('nether', 'quartz', 180, .6),
    'nether_star': Deposit('nether', 'debris', 5000, .05),
    'steel_ingot': Deposit('overworld', 'iron iron_gold coal tin copper zinc galena', 170),
    'manasteel_ingot': Deposit('overworld', 'phosphate brine garnet talc sands', 240, 1.25),
    'ulv_robot_arm': Deposit('overworld', 'black_tin nickel manganese olivine sulfide', 220),
    'ulv_fluid_regulator': Deposit('overworld', 'sapphire mica silver redstone lapis', 320, 1.25),
    'netherite_upgrade_smithing_template': Deposit('nether', 'iron copper fumarole niter quartz red', 300),
    'netherite_ingot': Deposit('nether', 'beryl certus moly rare_earth topaz', 500, 1.25),
    'ev_robot_arm': Deposit('moon', 'mare feldspar tin', 400),
    'ev_fluid_regulator': Deposit('moon', 'monazite uranium', 650, 1.25),
    'tungsten_steel_ingot': Deposit('mars', 'iron copper nitrate pan phosphate', 500),
    'rtm_alloy_ingot': Deposit('mars', 'tungsten platinum', 950, 1.25),
    'desh_ingot': Deposit('venus', 'iron silver sulfur', 650),
    'dense_desh_plate': Deposit('venus', 'desh diamonds moly', 1200, 1.25),
    'calorite_ingot': Deposit('mercury', 'manganese nickel oxides', 650),
    'dense_calorite_plate': Deposit('mercury', 'calorite platinum', 1200, 1.25),
    'ostrum_ingot': Deposit('ceres', 'brine clay soapstone', 800),
    'dense_ostrum_plate': Deposit('ceres', 'ostrum tungsten', 1600, 1.25),
    'naquadah_alloy_ingot': Deposit('io', 'iron olivine sulfur celestine', 1200),
    'naquadria_ingot': Deposit('io', 'naquadah', 2800, 1.25),
    'naquadah_ingot': Deposit('ganymede', 'aluminium nickel tin', 1200),
    'trinium_ingot': Deposit('ganymede', 'beryl lithium rare_earth', 2300, 1.25),
    'tellurium_dust': Deposit('enceladus', 'brine copper moly topaz', 1600),
    'rubidium_dust': Deposit('enceladus', 'titanium platinum', 3000, 1.25),
    'hydroxyapatite_ceramic_flake': Deposit('titan', 'hydrocarbons iron phosphate sapphire', 1600),
    'sunnarium_ingot': Deposit('titan', 'chromite desh uranium', 3000, 1.25),
    'darmstadtium_ingot': Deposit('pluto', 'carbon garnet zircon violet', 1900),
    'tritanium_ingot': Deposit('pluto', 'naquadah phosphate', 3600, 1.25),
}


def geology(deposit, excluded):
    """One native host per mix. Trace, pocket and biome-only finds stay out of the industrial system."""
    weights = Counter()
    hosts = set()
    dimensions = set()
    tickets = 0
    for name in deposit.veins.split():
        path = VEINS / deposit.world / f'{name}.json'
        vein = json.loads(path.read_text(encoding='utf-8'))
        generator = vein['generator']
        if vein.get('biomes') not in (None, '#minecraft:is_overworld', '#minecraft:is_nether') or \
                generator.get('region', {}).get('only'):
            raise ValueError(f'Local-only vein cannot be summoned: {path}')
        dimensions.update(vein['dimension_filter'])
        tickets += vein['weight']
        probability = vein['weight'] * vein['density'] * deposit.richness
        if generator['type'] == 'gregtech_mineralogy:seam' and name == 'debris':
            targets = {state['state']['Name'] for profile in generator['profiles']
                       for pattern in profile['layer_patterns'] for layer in pattern
                       for targets in layer['targets'] for state in targets}
            if targets != {'minecraft:ancient_debris'}:
                raise ValueError(f'Review the native debris seam in {path}')
            weights['minecraft:ancient_debris'] += probability
            hosts.add('netherrack')
            continue
        if generator['type'] != 'gregtech_mineralogy:deposit':
            raise ValueError(f'Unexpected industrial vein in {path}')
        host, = generator['hosts']
        hosts.add(host)
        main = generator['main'] + generator.get('band', [])
        total = sum(row['weight'] for row in main + generator.get('trace', []))
        for row in main:
            if row['block'] not in excluded:
                weights[ore_id(host, row['block'])] += probability * row['weight'] / total

    dimension, = dimensions
    host, = hosts
    prefix = dimension.split(':')[0]
    rock = f'{prefix}:{host}'
    ore = {key: round(weight * 10000 / tickets) for key, weight in sorted(weights.items())}
    if not ore or min(ore.values()) <= 0 or sum(ore.values()) >= 10000:
        raise ValueError(f'Review the mineral weights for {deposit}')
    # A radius of 5 encloses 515 points, with 256 weighted choices inside the radius-4 core.
    source = ceil(256 * sum(ore.values()) * deposit.source_per_ore / (515 * 10000))
    result = dict(source=source, model=3, meteorites=[rock, *ore, rock],
                  weights=[10000 - sum(ore.values()), *ore.values(), 1], layer=[1 + len(ore), 1, 4, 1])
    if prefix != 'minecraft':
        result['survey'] = dimension
    return result


def name(s):
    s = re.sub(r'(?<!^)(?=[A-Z])', '_', s).lower() if not s.isupper() else s.lower()
    return ALIASES.get(s, s)


def values(body):
    return [v.strip() for v in body.split(',') if v.strip()]


def entry(raw):
    if raw.startswith('"'):
        return raw.strip('"')
    if ':' in raw:
        return raw
    owner, key = raw.split('.')[:2]
    if owner == 'GTOBlocks':
        return 'gtceu:industrial_tnt' if key == 'NUKE_BOMB' else FAR + key.lower()
    namespace = {'Items': 'minecraft', 'Blocks': 'minecraft', 'GTItems': 'gtceu', 'GTBlocks': 'gtceu',
                 'ItemsRegistry': 'ars_nouveau', 'AEItems': 'ae2', 'GTOItems': NAMESPACE}[owner]
    return namespace + ':' + name(key)


def chemical(match):
    tag, owner, material = match.groups()
    if tag.startswith('ore'):
        return 'discard:legacy_ore'
    item = {'plateDense': 'dense_{}_plate', 'FLAKES': '{}_flake', 'dust': '{}_dust',
            'ingot': '{}_ingot'}[tag].format(name(material))
    namespace = {'manasteel_ingot': 'botania', 'desh_ingot': 'stellaris'}.get(
        item, 'gtceu' if owner == 'GTMaterials' else NAMESPACE)
    return namespace + ':' + item


def convert(source):
    src = re.sub(r'//[^\n]*', '', source)
    src = re.sub(r'ChemicalHelper.get(?:Block|Item)\(\w+\.(\w+),\s*(\w+)\.(\w+)\)', chemical, src)
    src = src.replace('RegistriesUtils.getBlock("ad_astra:sky_stone")', FAR + 'sky_stone')
    result = {}
    excluded = specimens()

    def add(key, catalyst, utility=None):
        short = key.split(':')[1]
        if short in DEPOSITS:
            mix = geology(DEPOSITS[short], excluded)
        elif utility is not None:
            mix = utility
        else:
            raise ValueError(f'No geology for {key}')
        if key in result or len(mix['meteorites']) != len(mix['weights']) or min(mix['weights']) <= 0:
            raise ValueError(f'Review the palette of {key}')
        result[key] = dict(input=key, source=mix.pop('source'), model=mix.pop('model'), catalysts=catalyst, **mix)

    direct, other = src.split('Material[][] materials')
    for raw in direct.split('MeteoriteRegistryHelper.registerMeteoriteType(')[1:]:
        raw = raw.split(');')[0]
        key, cost, model, catalyst = values(raw.split('new ')[0])
        arrays = re.findall(r'\{([^{}]*)\}', raw)
        blocks = values(arrays[0])
        weights = list(map(int, values(arrays[1])))
        kept = [(entry(block), weight) for block, weight in zip(blocks, weights, strict=True)
                if block != 'discard:legacy_ore']
        mix = dict(source=int(cost), model=int(model), meteorites=[b for b, _ in kept], weights=[w for _, w in kept])
        if len(arrays) > 2:
            mix['layer'] = list(map(int, values(arrays[2])))
        if entry(key) == FAR + 'saturn_ring_grunt':
            mix['survey'] = FAR + 'saturn_ring'
        add(entry(key), entry(catalyst), mix)

    def array(label):
        return values(other.split(label + ' = new ')[1].split('{', 1)[1].split('};')[0])

    inputs, catalysts = array('inputItem'), array('consumeitem')
    if len(inputs) != len(catalysts) * 2:
        raise ValueError('Review the planetary selectors')
    for i, key in enumerate(inputs):
        add(entry(key), entry(catalysts[i // 2]))
    if len(result) != 48 or not DEPOSITS.keys() <= {key.split(':')[1] for key in result}:
        raise ValueError('Review the upstream palette count and selector IDs')
    return result


def attunement(palette):
    """The old selector and radius ingredient are paid once when making a reusable focus."""
    if palette['input'] == 'minecraft:air':
        raise ValueError('The default mix needs no attunement')
    return {
        'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'arsmeteorites'}],
        'type': 'minecraft:crafting_shaped',
        'category': 'misc',
        'pattern': ['GCG', 'ASA', 'GQG'],
        'key': {'G': 'ars_nouveau:source_gem', 'C': palette['catalysts'], 'A': 'minecraft:gold_ingot',
                'S': palette['input'], 'Q': 'minecraft:amethyst_shard'},
        'result': {'id': 'arsmeteorites:meteorite_attunement', 'count': 1,
                   'components': {'minecraft:custom_data': {'meteorite': palette['input']}}},
    }


def attunements(palettes):
    result = {}
    for palette in palettes:
        item = palette['input']
        if item == 'minecraft:air':
            continue
        name = item.split(':')[1]
        if name in result:
            raise ValueError(f'Duplicate attunement name {name}')
        result[name] = attunement(palette)
    return result


def port():
    palettes = convert(ORIGINAL.read_text(encoding='utf-8'))
    obsidian = json.loads(OBSIDIAN.read_text(encoding='utf-8'))
    recipes = attunements([*palettes.values(), obsidian])
    for key, data in palettes.items():
        filename = 'stone' if key == 'minecraft:air' else key.split(':')[1]
        encoded = json.dumps(data, indent=2)
        for array in ('weights', 'layer'):
            if array in data:
                encoded = re.sub(rf'"{array}": \[[^]]*\]', f'"{array}": {data[array]}', encoded)
        write_changed(PALETTES / f'{filename}.json', encoded + '\n')
    for name, recipe in recipes.items():
        write_changed(ATTUNEMENTS / f'{name}.json', json.dumps(recipe, indent=2) + '\n')
    print(len(palettes), 'meteorites,', len(recipes), 'reusable attunements')
