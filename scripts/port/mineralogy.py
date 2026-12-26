# SPDX-License-Identifier: MIT
"""Build Mineralogy's optional pack catalog from the LGPL version of GTOCore-Main."""
import json
import re
from collections import Counter, defaultdict
from functools import cache
from subprocess import CalledProcessError

from port.common import GTOCORE, NAMESPACE, Outputs
from port.java import snake
from port.materials import DECLARATION, port_common, port_materials
from port.space import mod_of
from workspace import ROOT, git

# Never read the working tree or the pack's current reference here. That revision has different license terms.
REVISION = '4c4e354d2287be04f1f9ebe92234f104ac60ba3c'
ADDON = ROOT / 'mods/gregtech-mineralogy'
MOD_ID = 'gregtech_mineralogy'
JAVA = ADDON / 'src/main/java/cc/aoii/mineralogy/gto'
RESOURCES = ADDON / 'src/main/resources'
PROFILES = {'overworld': 2, 'stellaris': 105, 'alfheim': 6, 'ancient_world': 1}
CHEESE = 'moon/minerals/cheese'
STONE = ['#minecraft:stone_ore_replaceables', '#minecraft:deepslate_ore_replaceables']
HOST_TAGS = {
    'overworld': STONE,
    'ancient_world': STONE,
    'moon': ['stellaris:moon_stone'],
    'moon_cheese': ['stellaris:moon_stone', 'stellaris:moon_sand'],
    'glacio': ['stellaris_far_orbits:glacio_stone', 'minecraft:deepslate'],
}


@cache
def resource_paths():
    return json.loads((ADDON / 'gradle/resource-paths.json').read_text(encoding='utf-8'))


def packaged_path(path):
    """Resolve a server JSON file just as Mineralogy's processResources does."""
    key = path.relative_to(RESOURCES).with_suffix('').as_posix()
    routes = resource_paths()
    packs = [name for name, roots in routes['packs'].items()
             if any(key == root or key.startswith(root + '/') for root in roots)]
    if len(packs) > 1:
        raise ValueError(f'Conflicting packs for {key}: {packs}')
    prefix = f'gtoceum/{packs[0]}/' if packs else ''
    for pattern, target in routes['paths'].items():
        if match := re.fullmatch(pattern, key):
            # The build uses Java's $1, $2 syntax for captured path components.
            return prefix + 'data/' + match.expand(target.replace('$', '\\')) + '.json'
    raise ValueError(f'No Mineralogy resource path for {key}')


def server_data():
    """Index Mineralogy's authored server files by the paths Gradle gives them in the JAR."""
    files = {}
    for source in RESOURCES.rglob('*.json'):
        if source.is_relative_to(RESOURCES / 'assets'):
            continue
        target = packaged_path(source)
        if target in files:
            raise ValueError(f'{source} and {files[target]} both provide {target}')
        files[target] = source
    return files


@cache
def original(file):
    try:
        return git('show', f'{REVISION}:src/main/java/com/gtocore/{file}', project=GTOCORE)
    except (CalledProcessError, FileNotFoundError) as error:
        raise ValueError(f'Mineralogy needs GTOCore-Main history through {REVISION} in {GTOCORE}') from error


def outputs():
    return Outputs('gtoceum', root=ADDON, records=ADDON / 'scripts')


MATERIALS = {'GarnetRed': 'red_garnet', 'GarnetYellow': 'yellow_garnet', 'Plutonium239': 'plutonium_239',
             'GTOMaterials.SourceGem': 'gtoceum_core:sourcegem'}
# Ore identities only. Mining machines and meteorites use the same substitutions as natural deposits.
ORE_REPLACEMENTS = {'Tungstate': 'wolframite', 'TricalciumPhosphate': 'phosphorite'}
VEIN_NAMES = {'sheldonite': 'cooperite', 'saltpeter': 'niter'}
# Vein settings that map one to one
VEINED_KEYS = ('rareBlockChance', 'veininessThreshold', 'maxRichnessThreshold', 'minRichness', 'maxRichness',
               'edgeRoundoffBegin', 'maxEdgeRoundoff')


def rename_vein_essences(text):
    """Keep the item ID, Java field, recipes and tags in sync with the deposit name."""
    for source, target in VEIN_NAMES.items():
        text = text.replace(source + '_vein', target + '_vein')
        text = text.replace(source.upper() + '_VEIN', target.upper() + '_VEIN')
    return text


def material(name):
    if name in ORE_REPLACEMENTS:
        return f'{MOD_ID}:{ORE_REPLACEMENTS[name]}'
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


def moon_cheese():
    """Far Orbits integration. Use the pack's lunar mining and crafting tests as the gameplay specification."""
    state = {'Name': 'gregtech_mineralogy:cheese_block'}
    host = {'predicate_type': 'minecraft:tag_match', 'tag': 'gregtech_mineralogy:hosts/moon_cheese'}
    return {
        'dimension_filter': ['stellaris:moon'], 'layer': 'gregtech_mineralogy:moon_cheese',
        'height_range': {'height': uniform({'absolute': 84}, {'absolute': 94})},
        'weight': 20, 'density': 0.8, 'cluster_size': 40,
        'discard_chance_on_air_exposure': 0.0, 'indicators': [],
        'generator': {'type': 'gtceu:dike', 'min_y': 84, 'max_y': 94,
                      'blocks': [{'weight': 4, 'min_y': 84, 'max_y': 94, 'block': 'gregtech_mineralogy:cheese'},
                                 {'weight': 1, 'min_y': 84, 'max_y': 94, 'block': [{'state': state, 'target': host}]}]},
    }


def vein_name(dimension, stem):
    pool = {'overworld': 'overworld/crystals', 'alfheim': 'alfheim/minerals',
            'moon': 'moon/minerals'}.get(dimension, dimension)
    short = stem.removesuffix('_vein').removeprefix('crystal_vein_')
    return f'{pool}/{VEIN_NAMES.get(short, short)}'


def read_veins(out):
    """Expand the LGPL source across its supported dimensions, plus the pack's lunar dike."""
    prefixes = original('api/data/tag/GTOTagPrefix.java')
    hosts = set(re.findall(r'TagPrefix (\w+)_STONE = ore\(', prefixes)) - {'SCULK', 'LIVING'}
    ores, alfheim = defaultdict(set), set()
    counts = Counter()
    used = set()

    def emit(profile, name, data):
        path = RESOURCES / 'veins' / f'{name}.json'
        if packaged_path(path) != f'gtoceum/{profile}/data/{MOD_ID}/gtceu/ore_vein/{name}.json':
            raise ValueError(f'{path} would change the pack or registry ID of {name}')
        if path.relative_to(ADDON).as_posix() in out.written:
            raise ValueError(f'Duplicate vein {name}')
        out.json(path, data)
        counts[profile] += 1

    def convert(source, profile, layer, dimension):
        name, data = vein_data(source, f'{NAMESPACE}:{layer}', dimension)
        if layer == 'overworld':
            if data['generator']['type'] != 'gtceu:dike':
                raise ValueError(f'Review the changed Overworld generator for {name}')
            data['generator']['type'] = 'gregtech_mineralogy:dike'
        used.add(name)
        emit(profile, vein_name(layer, name), data)

    def magic(source, layer, dimension):
        source = re.sub(r'(?<=BlockDefinition\()\w+|(?<=surfaceRock\()\w+', lambda m: 'GTOMaterials.' + m[0], source)
        convert(source, layer, layer, dimension)
        return source

    source = original('common/data/GTOOres.java')
    for vein in source.split('private static final GTOreDefinition ')[1:]:
        name, spec = vein.split()[0], vein.split(';')[0]
        dimensions = set(re.search(r'dimensionFilter\(dimensions\((.*?)\)\)', vein)[1].split(', '))
        if 'ALFHEIM' in dimensions:
            pattern = magic(spec, 'alfheim', 'masterfulbotany:alfheim')
            alfheim.update(re.findall(r'(?:Dike|Vein)BlockDefinition\(GTOMaterials\.(\w+)', pattern))
        if name == 'ANIMA_TREE_LEYLINE' and 'ANCIENT_WORLD' in dimensions:
            magic(spec, 'ancient_world', f'{NAMESPACE}:ancient_world')
        if name in ('CRYSTAL_VEIN_WATER_FIRE', 'CRYSTAL_VEIN_EARTH_WIND') and 'OVERWORLD' in dimensions:
            magic(spec, 'overworld', 'minecraft:overworld')
            continue
        for planet in sorted(body.lower() for body in dimensions & (hosts | {'BARNARDA_C'})):
            convert(spec, 'stellaris', planet, f'{mod_of(planet)}:{planet}')
        materials = re.findall(r'(?:\.mat|DikeBlockDefinition|VeinBlockDefinition)\(((?:GTOMaterials\.)?\w+)[,)]', vein)
        for body in dimensions & hosts:
            if not materials:
                raise ValueError(f'Unrecognized vein {name}')
            ores[body].update(materials)
    if hosts != ores.keys():
        raise ValueError(f'Missing planetary ore sets: {hosts - ores.keys()}')
    emit('stellaris', CHEESE, moon_cheese())
    if counts != PROFILES:
        raise ValueError(f'Review the Mineralogy profiles: {counts}')
    for name, ids in HOST_TAGS.items():
        out.json(RESOURCES / f'hosts/{name}.json', {'values': ids})
    allowed = {body.lower(): {material(key) for key in keys} for body, keys in ores.items()}
    allowed['alfheim'] = {material('GTOMaterials.' + name) for name in alfheim}
    return allowed, used


def host_lists(allowed):
    cases = []
    for layer, names in sorted(allowed.items()):
        values = [f'"{key}"' for key in sorted(names)]
        lines = [', '.join(values[i:i + 3]) for i in range(0, len(values), 3)]
        members = ',\n                    '.join(lines)
        cases.append(f'            case "{layer}" -> List.of(\n                    {members});')
    return '\n'.join(cases)


def definition(name, magic, body):
    """Convert the ore builder to GT8 without linking the addon to Core or its translated names."""
    rarity = re.search(r'\.rarity\((Rarity\.\w+)\)', body)
    temp = re.search(r'\.temp\((\d+)\)', body)
    options = ''
    if rarity or temp:
        options = f'{rarity[1] if rarity else "null"}, {temp[1] if temp else "0"}, '
        body = re.sub(r'\n +\.(?:rarity|temp)\([^)]+\)', '', body)
    if magic:
        body = '\n                .flags(MAGICAL)' + body
    body = body.replace('.addOreByproducts(', '.oreByproducts(')
    body = body.replace('.fluidPipeProperties(100000, 100000, true, true, true)',
                        '.fluidPipeProperties(100000, 100000, true, true, true, true)')
    body = re.sub(r'\bGTOElements\.(\w+)', lambda m: f'inputs.element("{m[1].lower()}")', body)
    body = re.sub(r'\b(Adamantine|Etrium|PerditioCrystal|InfusedGold)\b',
                  lambda m: f'inputs.material("{snake(m[0])}")', body)
    body = body.replace('.iconSet(ENDERITE)', '.iconSet(inputs.enderite())')
    for flag, key in [('GENERATE_NANITES', 'nanites'), ('GENERATE_CURVED_PLATE', 'curvedPlate'),
                      ('GENERATE_COMPONENT', 'component'), ('DISABLE_GEM_RECIPES', 'disableGemRecipes')]:
        body = re.sub(rf'\b(?:GTOMaterialFlags\.)?{flag}\b', f'inputs.{key}()', body)
    if 'GTOElements' in body or 'GTOMaterial' in body:
        raise ValueError(f'Review unbound pack reference in {name}')
    return f'    {name.upper()}({options}(b, inputs) -> b{body})'


def ore_definitions():
    definitions = {}
    for file in ('MagicMaterial', 'MaterialA'):
        text = port_materials(port_common(original(f'common/data/material/{file}.java')))
        for match in DECLARATION.finditer(text):
            _, field, method, name, _, body = match.groups()
            if '.ore(' in body:
                if name in definitions:
                    raise ValueError(f'Duplicate ore material {name}')
                definitions[name] = field, definition(name, method == 'magicMaterial', body)
    if len(definitions) != 36:
        raise ValueError(f'Expected 36 ore materials, found {len(definitions)}')
    return definitions


def generated_section(path, content, indent):
    prefix, rest = path.read_text().split('// BEGIN port-mineralogy\n')
    _, suffix = rest.split('// END port-mineralogy')
    return prefix + '// BEGIN port-mineralogy\n' + content + '\n' + ' ' * indent + '// END port-mineralogy' + suffix


def catalog():
    """Keep the generated Java sections, veins and host tags in the same dry-run buffer."""
    out = outputs()
    allowed, used = read_veins(out)
    definitions = ore_definitions()
    constants = ',\n\n'.join(value for _, value in definitions.values()) + ';'
    for name, content, indent in [('OreMaterial', constants, 4), ('HostMaterials', host_lists(allowed), 12)]:
        path = JAVA / f'{name}.java'
        out.pending[path.relative_to(ADDON).as_posix()] = generated_section(path, content, indent)
    return out, allowed, definitions, used


def check_catalog(out):
    if out.previous != out.written:
        changed = sorted(out.previous ^ out.written)
        raise ValueError(f'Mineralogy manifest differs by {len(changed)} files, starting with {changed[0]}')
    for name, content in out.pending.items():
        if (ADDON / name).read_text() != content:
            raise ValueError(f'{name} differs from port-mineralogy')


def port(check=False):
    out, allowed, definitions, _ = catalog()
    if check:
        check_catalog(out)
    else:
        out.close()
    print(f'{len(definitions)} ore materials, {sum(PROFILES.values())} veins in {len(PROFILES)} packs, '
          f'{sum(map(len, allowed.values()))} material and host pairs')
