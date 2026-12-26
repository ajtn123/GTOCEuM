# SPDX-License-Identifier: MIT
"""Ports GTOCore's ore veins and fluid deposits outside the Overworld, and the ores each host stone needs.

Planetary data goes to resources/space, one data pack for Stellaris' worlds and one for those of Far Orbits. The magic
veins of Alfheim, the Ancient World and the Overworld go to data packs of their own.
"""
import re
from collections import defaultdict

from port.common import CORE_JAVA, GTO_JAVA, NAMESPACE, RESOURCES, Outputs, header
from port.java import snake
from workspace import write_changed

SPACE = RESOURCES / 'space'
# Fluids that don't follow GT's usual naming rule
FLUIDS = {
    'Helium3': 'gtceu:helium_3',
    'UnknowWater': 'gtoceum_core:unknowwater',
    'PrimordialHeliumPlasma': 'gtoceum_core:primordial_helium_plasma',
    'PrimordialPaleozoicIronPlasma': 'gtoceum_core:primordial_paleozoic_iron_plasma',
}
MATERIALS = {'GarnetRed': 'red_garnet', 'GarnetYellow': 'yellow_garnet', 'Plutonium239': 'plutonium_239',
             'GTOMaterials.SourceGem': 'gtoceum_core:sourcegem'}
# Vein settings that map one to one
VEINED_KEYS = ('rareBlockChance', 'veininessThreshold', 'maxRichnessThreshold', 'minRichness', 'maxRichness',
               'edgeRoundoffBegin', 'maxEdgeRoundoff')

BODY = '''\
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import dev.gtoceum.core.common.data.GTOMaterials;

import java.util.Set;

import static com.gregtechceu.gtceu.common.data.GTMaterials.*;

final class PlanetaryMaterials {
    private PlanetaryMaterials() {}

    static Set<MaterialRegistryEntry> forBody(SpaceBody body) {
        return switch (body) {
%s
            default -> Set.of();
        };
    }

    /** The veins in Alfheim's livingrock. */
    static Set<MaterialRegistryEntry> forAlfheim() {
        return Set.of(
                %s);
    }
}
'''


def mod_of(planet):
    return 'stellaris' if planet in ('moon', 'mars') else 'stellaris_far_orbits'


def material(name):
    if name.startswith('GTOMaterials.'):
        return MATERIALS.get(name, f'{NAMESPACE}:' + snake(name.split('.')[1]))
    return 'gtceu:' + MATERIALS.get(name, snake(name))


def uniform(low, high):
    return {'type': 'minecraft:uniform', 'min_inclusive': low, 'max_inclusive': high}


def generator(source, low, high):
    name = source.split()[0]
    # Pluto's Certus Quartz has a custom generator. Preserve its layers with Modern's generator.
    if '.buildLayerPattern(' in source:
        layers = [{'weight': int(weight), 'targets': [material(ore)], 'min_size': int(a), 'max_size': int(b)}
                  for weight, ore, a, b in re.findall(
                      r'\.weight\((\d+)\).mat\(([\w.]+)\).size\((\d+), (\d+)\)', source)]
        if not layers or len(layers) != source.count('.layer(l ->'):
            raise ValueError(f'Unrecognized layer in {name}')
        return {'type': 'gtceu:layer', 'layer_patterns': [layers]}
    if '.classicVeinGenerator(' in source:
        result = {'type': 'gtceu:classic', 'y_radius': 6}
        for part in ('primary', 'secondary', 'between', 'sporadic'):
            ore, size = re.search(r'\.' + part + r'\(b -> b.mat\(([\w.]+)\)(?:.size\((\d+)\))?', source).groups()
            result[part] = {'targets': material(ore)} | ({'layers': int(size)} if size else {})
        return result
    data = {'min_y': low, 'max_y': high}
    if '.dikeVeinGenerator(' in source:
        blocks = [{'block': material(ore), 'weight': int(w), 'min_y': int(a), 'max_y': int(b)} for ore, w, a, b in
                  re.findall(r'DikeBlockDefinition\(([\w.]+), (\d+), (-?\d+), (-?\d+)\)', source)]
        if not blocks or len(blocks) != source.count('DikeBlockDefinition('):
            raise ValueError(f'Unrecognized dike in {name}')
        return {'type': 'gtceu:dike', **data, 'blocks': blocks}
    if '.veinedVeinGenerator(' not in source:
        raise ValueError(f'Unknown generator in {name}')
    data.update(type='gtceu:veined', filler_block={'Name': 'minecraft:air'}, ore_blocks=[], rare_blocks=[])
    for part, ore, weight in re.findall(
            r'\.(ore|rare)Block\(new VeinedVeinGenerator.VeinBlockDefinition\(([\w.]+), (\d+)\)', source):
        data[part + '_blocks'].append({'block': material(ore), 'weight': int(weight)})
    if not data['ore_blocks'] or len(data['ore_blocks'] + data['rare_blocks']) != source.count('VeinBlockDefinition('):
        raise ValueError(f'Unrecognized veined block in {name}')
    for key, number in re.findall(rf'\.({"|".join(VEINED_KEYS)})\(([\d.]+)f?\)', source):
        data[snake(key)] = float(number) if '.' in number else int(number)
    data.setdefault('rare_block_chance', 0.0)
    return data


def vein_data(source, layer, dimension):
    """(name, registry entry) of a GTOCore vein."""
    name = re.search(r'create\("(\w+)"', source)[1]
    a, b, density, weight = re.search(
        r'clusterSize\(UniformInt.of\((\d+), (\d+)\)\).density\(([\d.]+)[fF]\).weight\((\d+)\)', source).groups()
    shape, low, high = re.search(r'heightRange(Uniform|Triangle)\((-?\d+), (-?\d+)\)', source).groups()
    height = uniform({'absolute': int(low)}, {'absolute': int(high)})
    if shape == 'Triangle':
        height['type'] = 'minecraft:trapezoid'
    indicators = []
    if '.surfaceIndicatorGenerator(' in source:
        indicator = source.split('.surfaceIndicatorGenerator(')[1]
        placement = re.search(r'IndicatorPlacement\.(\w+)', indicator)
        radius = re.search(r'\.radius\((\d+)\)', indicator)
        chance = re.search(r'\.density\(([\d.]+)f\)', indicator)
        indicators.append({'type': 'gtceu:surface',
                           'block': material(re.search(r'surfaceRock\(([\w.]+)\)', indicator)[1]),
                           'density': float(chance[1]) if chance else 0.2, 'radius': int(radius[1]) if radius else 5,
                           'placement': placement[1].lower() if placement else 'surface'})
    return name, {'cluster_size': uniform(int(a), int(b)), 'density': float(density), 'weight': int(weight),
                  'discard_chance_on_air_exposure': 0.0, 'layer': layer, 'dimension_filter': [dimension],
                  'height_range': {'height': height}, 'generator': generator(source, int(low), int(high)),
                  'indicators': indicators}


def moon_cheese(source):
    """The Moon layer belongs to Stellaris, but both explicit targets require Far Orbits."""
    low, high = map(int, re.search(r'int minY = (-?\d+);\s+int maxY = (-?\d+);', source).groups())
    size, density, weight = re.search(r'clusterSize\((\d+)\).density\(([\d.]+)f\).weight\((\d+)\)', source).groups()
    targets = dict(re.findall(r'var (\w+) = OreConfiguration.target\(moonStone, '
                              r'ModBlocks\.(\w+).get\(\).defaultBlockState\(\)\)', source))
    entries = re.findall(r'DikeBlockDefinition\(List.of\((\w+)\), (\d+), minY, maxY\)', source)
    if (set(targets.values()) != {'MOON_CHEESE_ORE', 'CHEESE_BLOCK'} or len(entries) != 2 or
            'heightRangeUniform(minY, maxY)' not in source or 'dimensions(MOON)' not in source):
        raise ValueError('Review changed Moon Cheese Vein')
    # Stellaris fills the lunar highlands at Y 84-94 with sand instead of Ad Astra's stone.
    blocks = [{'block': [{'target': {'predicate_type': 'minecraft:tag_match',
                                     'tag': f'{NAMESPACE}:moon_ore_replaceables'},
                          'state': {'Name': 'stellaris_far_orbits:' + targets[key].lower()}}],
               'weight': int(chance), 'min_y': low, 'max_y': high} for key, chance in entries]
    return {'cluster_size': int(size), 'density': float(density), 'weight': int(weight),
            'discard_chance_on_air_exposure': 0.0, 'layer': f'{NAMESPACE}:moon', 'dimension_filter': ['stellaris:moon'],
            'height_range': {'height': uniform({'absolute': low}, {'absolute': high})},
            'generator': {'type': 'gtceu:dike', 'min_y': low, 'max_y': high, 'blocks': blocks}, 'indicators': []}


def read_veins(out):
    """Writes the veins. Returns the ores of each host stone and those of Alfheim's livingrock."""
    prefixes = (GTO_JAVA / 'api/data/tag/GTOTagPrefix.java').read_text()
    hosts = set(re.findall(r'TagPrefix (\w+)_STONE = ore\(', prefixes)) - {'SCULK', 'LIVING'}
    ores, alfheim, special = defaultdict(set), set(), []

    def emit(source, folder, layer, dimension):
        name, data = vein_data(source, f'{NAMESPACE}:{layer}', dimension)
        if layer == 'overworld':
            # Anchor the two crystal dikes at the positions shown by GregTech's prospectors.
            if data['generator']['type'] != 'gtceu:dike':
                raise ValueError(f'Review the changed Overworld generator for {name}')
            data['generator']['type'] = 'gregtech_mineralogy:dike'
        out.json(RESOURCES / folder / f'{NAMESPACE}/gtceu/ore_vein/{layer}/{name}.json', data)

    def emit_magic(source, *target):
        """Every material in these veins is GTOCore's own."""
        source = re.sub(r'(?<=BlockDefinition\()\w+|(?<=surfaceRock\()\w+', lambda m: 'GTOMaterials.' + m[0], source)
        emit(source, *target)
        special.append(target[1])
        return source

    for vein in (GTO_JAVA / 'common/data/GTOOres.java').read_text().split('private static final GTOreDefinition ')[1:]:
        name, source = vein.split()[0], vein.split(';')[0]
        dimensions = set(re.search(r'dimensionFilter\(dimensions\((.*?)\)\)', vein)[1].split(', '))
        if 'ALFHEIM' in dimensions:
            # Masterful Botany's Alfheim is livingrock, like MythicBotany's.
            magic = emit_magic(source, 'magic/alfheim/data', 'alfheim', 'masterfulbotany:alfheim')
            alfheim.update(re.findall(r'(?:Dike|Vein)BlockDefinition\(GTOMaterials\.(\w+)', magic))
        if name == 'ANIMA_TREE_LEYLINE' and 'ANCIENT_WORLD' in dimensions:
            emit_magic(source, 'ae_progression/data', 'ancient_world', f'{NAMESPACE}:ancient_world')
        if name in ('CRYSTAL_VEIN_WATER_FIRE', 'CRYSTAL_VEIN_EARTH_WIND') and \
                dimensions >= {'OVERWORLD', 'ALFHEIM', 'OTHERSIDE'}:
            # The elemental crystal dikes feed the Alchemy Cauldron. GregTech Modern's own veins stay in the
            # Overworld, so only these magic dikes join them.
            emit_magic(source, 'data', 'overworld', 'minecraft:overworld')
            continue
        if name == 'MOON_CHEESE_VEIN':
            out.json(SPACE / f'stellaris_far_orbits/data/{NAMESPACE}/gtceu/ore_vein/moon/moon_cheese_vein.json',
                     moon_cheese(vein))
            continue
        for planet in sorted(body.lower() for body in dimensions & (hosts | {'BARNARDA_C'})):
            emit(source, f'space/{mod_of(planet)}/data', planet, f'{mod_of(planet)}:{planet}')
        materials = re.findall(r'(?:\.mat|DikeBlockDefinition|VeinBlockDefinition)\(((?:GTOMaterials\.)?\w+)[,)]', vein)
        for body in dimensions & hosts:
            if not materials:
                raise ValueError(f'Unrecognized vein {name}')
            ores[body].update(materials)
    if hosts != ores.keys():
        raise ValueError(f'Missing planetary ore sets: {hosts - ores.keys()}')
    if sorted(special) != ['alfheim'] * 6 + ['ancient_world'] + ['overworld'] * 2:
        raise ValueError(f'Review the changed magic veins: {sorted(special)}')
    return ores, alfheim


def deposits(out):
    """Writes the bedrock fluids of the planets, with the normal preset's values."""
    count = 0
    source = (GTO_JAVA / 'common/data/GTOBedrockFluids.java').read_text()
    for name, body in re.findall(r'create\(GTCEu.id\("(\w+)"\),(.*?);', source, re.S):
        match = re.search(r'\.dimensions\(Collections.singleton\((\w+)\)\)', body)
        if not match or match[1] in ('VOID', 'FLAT', 'ALFHEIM'):
            continue
        planet = match[1].lower()
        mod = mod_of(planet)
        # In ternaries the second alternative is the normal preset.
        fluid = re.findall(r'GTO?Materials\.(\w+)(?:::|\.)getFluid', body)[-1]
        low, high = re.search(r'\.(?:yield|conditionalYield)\((\d+), (\d+)\)', body).groups()
        weight, amount, chance, depleted = (
            int(re.search(rf'\.{key}\((\d+)\)', body)[1])
            for key in ('weight', 'depletionAmount', 'depletionChance', 'depletedYield'))
        out.json(SPACE / mod / 'pack.mcmeta', {'pack': {'description': f'GTOCEuM planetary deposits ({mod})',
                                                        'min_format': [101, 1], 'max_format': [101, 1]}})
        out.json(SPACE / mod / f'data/{NAMESPACE}/gtceu/bedrock_fluid/{name}.json', {
            'dimension_filter': [f'{mod}:{planet}'], 'fluid': FLUIDS.get(fluid, 'gtceu:' + snake(fluid)),
            'weight': weight, 'yield': {'min': int(low), 'max': int(high)}, 'depletion_amount': amount,
            'depletion_chance': chance, 'depleted_yield': depleted})
        count += 1
    return count


def rows(names, size, separator):
    names = sorted(names)
    return separator.join(', '.join(names[i:i + size]) for i in range(0, len(names), size))


def planetary_materials(ores, alfheim):
    separator = ',\n                    '
    cases = [f'            case {body} -> Set.of(\n                    {rows(materials, 5, separator)});'
             for body, materials in sorted(ores.items())]
    livingrock = rows([f'GTOMaterials.{name}' for name in alfheim], 4, ',\n                ')
    changes = ['The ores of each host stone, from the dimension filters and the materials of the veins.']
    return header('common/data/GTOOres.java', 'port-space', changes) + BODY % ('\n'.join(cases), livingrock)


def port():
    out = Outputs('space')
    ores, alfheim = read_veins(out)
    fluids = deposits(out)
    out.close()
    write_changed(CORE_JAVA / 'api/space/PlanetaryMaterials.java', planetary_materials(ores, alfheim))
    veins = sum('/ore_vein/' in name for name in out.written)
    print(f'{veins} ore veins, {fluids} fluid deposits, {len(ores)} host stones with '
          f'{sum(map(len, ores.values()))} ores')
