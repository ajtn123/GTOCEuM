# SPDX-License-Identifier: MIT
"""Translate GTOOres' material-based veins into Modern registry entries."""
import re


def snake(name):
    return re.sub(r'(?<!^)([A-Z])', r'_\1', name).lower()


def material(name):
    if name == 'GTOMaterials.SourceGem':
        return 'gtoceum_core:sourcegem'
    aliases = {'GarnetRed': 'red_garnet', 'GarnetYellow': 'yellow_garnet', 'Plutonium239': 'plutonium_239'}
    if name.startswith('GTOMaterials.'):
        return 'gtoceum_core:' + snake(name.split('.')[1])
    return 'gtceu:' + aliases.get(name, snake(name))


def generator(source, low, high):
    # Pluto's Certus Quartz has a custom generator. Preserve its layers with Modern's generator.
    if '.buildLayerPattern(' in source:
        layers = [{'weight': int(weight), 'targets': [material(ore)], 'min_size': int(a), 'max_size': int(b)}
                  for weight, ore, a, b in re.findall(
                      r'\.weight\((\d+)\).mat\(([\w.]+)\).size\((\d+), (\d+)\)', source)]
        if not layers or len(layers) != source.count('.layer(l ->'):
            raise ValueError('Unrecognized layer in ' + source.split()[0])
        return {'type': 'gtceu:layer', 'layer_patterns': [layers]}
    if '.classicVeinGenerator(' in source:
        result = {'type': 'gtceu:classic', 'y_radius': 6}
        for part in ('primary', 'secondary', 'between', 'sporadic'):
            ore, size = re.search(r'\.' + part + r'\(b -> b.mat\(([\w.]+)\)(?:.size\((\d+)\))?', source).groups()
            result[part] = {'targets': material(ore)}
            if size:
                result[part]['layers'] = int(size)
        return result
    data = {'min_y': low, 'max_y': high}
    if '.dikeVeinGenerator(' in source:
        blocks = [{'block': material(ore), 'weight': int(w), 'min_y': int(a), 'max_y': int(b)}
                  for ore, w, a, b in re.findall(r'DikeBlockDefinition\(([\w.]+), (\d+), (-?\d+), (-?\d+)\)', source)]
        if not blocks or len(blocks) != source.count('DikeBlockDefinition('):
            raise ValueError('Unrecognized dike in ' + source.split()[0])
        return {'type': 'gtceu:dike', **data, 'blocks': blocks}
    if '.veinedVeinGenerator(' not in source:
        raise ValueError('Unknown generator in ' + source.split()[0])
    data.update(type='gtceu:veined', filler_block={'Name': 'minecraft:air'}, ore_blocks=[], rare_blocks=[])
    for part, ore, w in re.findall(r'\.(ore|rare)Block\(new VeinedVeinGenerator.VeinBlockDefinition\(([\w.]+), (\d+)\)', source):
        data[part + '_blocks'].append({'block': material(ore), 'weight': int(w)})
    if not data['ore_blocks'] or len(data['ore_blocks'] + data['rare_blocks']) != source.count('VeinBlockDefinition('):
        raise ValueError('Unrecognized veined block in ' + source.split()[0])
    for key, number in re.findall(r'\.(rareBlockChance|veininessThreshold|maxRichnessThreshold|minRichness|maxRichness|edgeRoundoffBegin|maxEdgeRoundoff)\(([\d.]+)f?\)', source):
        data[snake(key)] = float(number) if '.' in number else int(number)
    data.setdefault('rare_block_chance', 0.0)
    return data


def data_for_vein(source, layer, dimension):
    name = re.search(r'create\("(\w+)"', source)[1]
    a, b, density, weight = re.search(
        r'clusterSize\(UniformInt.of\((\d+), (\d+)\)\).density\(([\d.]+)[fF]\).weight\((\d+)\)', source).groups()
    shape, low, high = re.search(r'heightRange(Uniform|Triangle)\((-?\d+), (-?\d+)\)', source).groups()
    height = {'type': 'minecraft:uniform' if shape == 'Uniform' else 'minecraft:trapezoid',
              'min_inclusive': {'absolute': int(low)}, 'max_inclusive': {'absolute': int(high)}}
    indicators = []
    if '.surfaceIndicatorGenerator(' in source:
        indicator = source.split('.surfaceIndicatorGenerator(')[1]
        placement = re.search(r'IndicatorPlacement\.(\w+)', indicator)
        radius = re.search(r'\.radius\((\d+)\)', indicator)
        chance = re.search(r'\.density\(([\d.]+)f\)', indicator)
        indicators.append({'type': 'gtceu:surface', 'block': material(re.search(r'surfaceRock\(([\w.]+)\)', indicator)[1]),
                           'density': float(chance[1]) if chance else 0.2, 'radius': int(radius[1]) if radius else 5,
                           'placement': placement[1].lower() if placement else 'surface'})
    vein = generator(source, int(low), int(high))
    return name, {'cluster_size': {'type': 'minecraft:uniform', 'min_inclusive': int(a), 'max_inclusive': int(b)},
                  'density': float(density), 'weight': int(weight), 'discard_chance_on_air_exposure': 0.0,
                  'layer': layer, 'dimension_filter': [dimension], 'height_range': {'height': height},
                  'generator': vein, 'indicators': indicators}


def moon_cheese(source):
    """The Moon layer belongs to Stellaris, but both explicit targets require Far Orbits."""
    low, high = map(int, re.search(r'int minY = (-?\d+);\s+int maxY = (-?\d+);', source).groups())
    size, density, weight = re.search(r'clusterSize\((\d+)\).density\(([\d.]+)f\).weight\((\d+)\)', source).groups()
    targets = dict(re.findall(r'var (\w+) = OreConfiguration.target\(moonStone, ModBlocks\.(\w+).get\(\).defaultBlockState\(\)\)', source))
    entries = re.findall(r'DikeBlockDefinition\(List.of\((\w+)\), (\d+), minY, maxY\)', source)
    if (set(targets.values()) != {'MOON_CHEESE_ORE', 'CHEESE_BLOCK'} or len(entries) != 2 or
            'heightRangeUniform(minY, maxY)' not in source or 'dimensions(MOON)' not in source):
        raise ValueError('Review changed Moon Cheese Vein')
    blocks = []
    for key, chance in entries:
        # Stellaris fills the lunar highlands at Y 84–94 with sand instead of Ad Astra's stone.
        target = {'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'gtoceum_core:moon_ore_replaceables'},
                  'state': {'Name': 'stellaris_far_orbits:' + targets[key].lower()}}
        blocks.append({'block': [target], 'weight': int(chance), 'min_y': low, 'max_y': high})
    return {'cluster_size': int(size), 'density': float(density), 'weight': int(weight),
            'discard_chance_on_air_exposure': 0.0, 'layer': 'gtoceum_core:moon',
            'dimension_filter': ['stellaris:moon'],
            'height_range': {'height': {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': low},
                                        'max_inclusive': {'absolute': high}}},
            'generator': {'type': 'gtceu:dike', 'min_y': low, 'max_y': high, 'blocks': blocks}, 'indicators': []}


def emit(out, root, source, bodies):
    for body in sorted(bodies):
        planet = body.lower()
        namespace = 'stellaris' if planet in ('moon', 'mars') else 'stellaris_far_orbits'
        profile = 'mars' if planet == 'mars' else namespace
        name, data = data_for_vein(source, 'gtoceum_core:' + planet, namespace + ':' + planet)
        out.json(root / profile / 'data/gtoceum_core/gtceu/ore_vein' / planet / (name + '.json'), data)
