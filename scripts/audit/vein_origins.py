# SPDX-License-Identifier: MIT
"""Audit the live Mineralogy deposit, host and material inventory without launching Minecraft."""
import json
import re
from collections import Counter, defaultdict
from zipfile import ZipFile

from audit.ores import ADDON, active_path, archives, folders
from port import mineralogy, space
from port.common import CORE_JAVA, GREGTECH_JAVA, NAMESPACE, RESOURCES
from port.java import snake
from workspace import ROOT


def targets(generator):
    """Material IDs and explicit state lists. Indicators and the veined generator's filler are separate."""
    kind = generator['type'].split(':')[1]
    if kind == 'seam':
        return [target for profile in generator['profiles']
                for target in targets(dict(profile, type='gtceu:layer'))]
    if kind == 'deposit':
        palette = [entry['block'] for zone in ('main', 'band', 'trace') for entry in generator.get(zone, [])]
        if pocket := generator.get('pocket'):
            palette.append(pocket['block'])
        return palette
    if kind == 'layer':
        return [target for pattern in generator['layer_patterns'] for layer in pattern for target in layer['targets']]
    if kind == 'classic':
        return [generator[key]['targets'] for key in ('primary', 'secondary', 'between', 'sporadic')]
    if kind == 'cuboid':
        return [generator[key]['targets'] for key in ('bottom', 'middle', 'top', 'spread')]
    if kind == 'dike':
        return [entry['block'] for entry in generator['blocks'] + generator.get('fringe', {}).get('blocks', [])]
    if kind == 'veined':
        rare = generator['rare_blocks'] if generator['rare_block_chance'] > 0 else []
        return [entry['block'] for entry in generator['ore_blocks'] + rare]
    raise ValueError(f'Unknown ore generator {kind}')


def materials(vein):
    return {target for target in targets(vein['generator']) if isinstance(target, str)}


def pairs(vein):
    """Exact ore blocks. A native alternative never expands to a GT material."""
    generator = vein['generator']
    if generator['type'] == 'gtceu:cuboid':
        return {('endstone', material) for material in materials(vein)}
    if generator['type'] == f'{ADDON}:dike':
        result = {(host, entry['block']) for host in generator['hosts']
                  for entry in generator['blocks'] if isinstance(entry['block'], str)}
        if fringe := generator.get('fringe'):
            result.update((fringe['host'], entry['block']) for entry in fringe['blocks'])
        return result
    return {(host, material) for host in generator.get('hosts', []) for material in materials(vein)}


def host_config():
    return json.loads((mineralogy.CATALOG / 'hosts.json').read_text(encoding='utf-8'))


def feature_materials():
    result = {}
    for path in sorted((mineralogy.RESOURCES / 'deposits').glob('*/configured.json')):
        config = json.loads(path.read_text(encoding='utf-8'))['config']
        result[path.parent.name] = [*config.get('core', []), *(item['block'] for item in config['fringe'])]
    return result


def specimens():
    source = (mineralogy.JAVA.parent / 'Specimens.java').read_text(encoding='utf-8')
    return {f'{ADDON}:{name}' for name in re.findall(r'(?:dust|gem)\("(\w+)"', source)}


def ore_properties(definitions):
    """Read current material bindings. The port audit also compares them against the source revision."""
    gt, extended = set(), set()
    folder = CORE_JAVA / 'common/data/material'
    source = (mineralogy.JAVA / 'OreProperties.java').read_text(encoding='utf-8')
    extensions = set(re.findall(r'\bore\((\w+), new OreProperty\(', source))
    base = (mineralogy.JAVA.parent / 'Minerals.java').read_text(encoding='utf-8')
    extensions.update(re.findall(r'\b(\w+)\.setProperty\(ORE, new OreProperty\(', base))
    for path in (GREGTECH_JAVA / 'common/data/materials').glob('*.java'):
        text = path.read_text(encoding='utf-8')
        for key, name, body in re.findall(r'(\w+)\s*=\s*REGISTRATE\.material\("(\w+)",(.*?);', text, re.S):
            if re.search(r'\.(?:ore|washedIn|separatedInto|oreSmeltInto|oreByproducts)\(', body):
                gt.add('gtceu:' + name)
            elif key in extensions:
                extended.add('gtceu:' + name)
    bindings = []
    for name in ('MagicMaterial', 'MaterialA'):
        text = (folder / f'{name}.java').read_text(encoding='utf-8')
        bindings.extend(re.findall(r'(\w+) = oreMaterial\(OreMaterial\.(\w+),', text))
    if definitions is not None and bindings != [(field, key.upper()) for key, (field, _) in definitions.items()]:
        raise ValueError('Core ore bindings disagree with Mineralogy or changed order')
    gt.difference_update('gtceu:' + snake(field) for field in mineralogy.ORE_REPLACEMENTS)
    return gt, extended, {f'{NAMESPACE}:{key.lower()}' for _, key in bindings}


def standard_hosts():
    text = (GREGTECH_JAVA / 'api/data/tag/TagPrefix.java').read_text(encoding='utf-8')
    prefix = r'\.oreTagPrefix\("(\w+)",.*?\.registerOre\([^;]*?\b(GTBlocks|Blocks)\.(\w+)'
    return {('gtceu:' if owner == 'GTBlocks' else 'minecraft:') + name.lower(): host
            for host, owner, name in re.findall(prefix, text, re.S)}


def block_data(built=False):
    """Read server pack host tags and collect named vanilla and third-party ore blockstates."""
    tags = defaultdict(set)
    blocks = set()

    def add(path, record):
        namespace, name = path[5:-5].split('/tags/block/')
        tag = f'{namespace}:{name}'
        if record.get('replace'):
            tags[tag].clear()
        tags[tag].update(value if isinstance(value, str) else value['id'] for value in record['values'])

    for path in archives(built):
        with ZipFile(path) as archive:
            addon = path.name.startswith('gregtech-mineralogy-')
            for name in archive.namelist():
                if (name.endswith('_ore_replaceables.json') and '/tags/block/' in name or
                        addon and '/tags/block/hosts/' in name and name.endswith('.json')):
                    key = active_path(name) if addon else name
                    if key.startswith('data/'):
                        add(key, json.loads(archive.read(name)))
                if name.endswith('_ore.json') and (match := re.fullmatch(r'assets/([^/]+)/blockstates/([^/]+)\.json', name)):
                    blocks.add(match[1] + ':' + match[2])
    if not built:
        for name, source in mineralogy.server_data().items():
            key = active_path(name)
            if key.startswith(f'data/{ADDON}/tags/block/hosts/'):
                add(key, json.loads(source.read_text(encoding='utf-8')))
    for folder in folders(built):
        for path in folder.glob('*/tags/block/*_ore_replaceables.json'):
            add(path.relative_to(folder.parent).as_posix(), json.loads(path.read_text(encoding='utf-8')))
        for path in folder.parent.glob('assets/*/blockstates/*_ore.json'):
            blocks.add(f'{path.parents[1].name}:{path.stem}')
    return tags, blocks


def resolve_tag(tags, name, trail=()):
    if name in trail or name not in tags:
        raise ValueError(f'Circular or missing host tag {name}')
    blocks = set()
    for value in tags[name]:
        if value.startswith('#'):
            blocks.update(resolve_tag(tags, value[1:], (*trail, name)))
        else:
            blocks.add(value)
    return blocks


def hosts_by_layer(allowed, tags, standard):
    """Follow Mineralogy's layer filters and resolve ground blocks to registered host prefixes."""
    hosts = {key: {key + '_stone'} for key in allowed}
    hosts.update(alfheim={'living_rock'}, barnarda_c={'stone'})
    known = dict(standard)
    for body in ('glacio', 'moon'):
        known[f'{space.mod_of(body)}:{body}_stone'] = body + '_stone'
    known['stellaris:moon_sand'] = 'moon_stone'
    lunar = resolve_tag(tags, f'{ADDON}:hosts/moon_cheese')
    if lunar != {'stellaris:moon_sand', 'stellaris:moon_stone'}:
        raise ValueError('Cheese must accept lunar stone and sand')
    hosts['moon_cheese'] = {known[block] for block in lunar}
    for layer in ('overworld', 'ancient_world', 'glacio', 'moon'):
        blocks = resolve_tag(tags, f'{ADDON}:hosts/{layer}')
        hosts[layer] = {known[block] for block in blocks if block in known}
        if not hosts[layer]:
            raise ValueError(f'No ore hosts for {layer}')
    return hosts


def ore_id(host, material):
    namespace, name = material.split(':')
    return f"{namespace}:{'' if host == 'stone' else host + '_'}{name}_ore"


def meteorite_ores(veins):
    """Rituals reuse ordinary vein blocks. They cannot grant new host permissions."""
    excluded = specimens()
    eligible = set()
    for vein in veins.values():
        generator = vein['generator']
        if (generator['type'] != f'{ADDON}:deposit' or generator.get('region', {}).get('only')
                or isinstance(vein.get('biomes'), list)):
            continue
        bulk = dict(vein, generator=dict(generator, trace=[], pocket=None))
        eligible.update(ore_id(host, mat) for host, mat in pairs(bulk) if mat not in excluded)
    recipes = RESOURCES / 'data/gtoceum_core/meteorite_recipes'
    counts = Counter(block for path in recipes.glob('*.json')
                     for block in json.loads(path.read_text(encoding='utf-8'))['meteorites']
                     if block.endswith('_ore'))
    if not counts:
        raise ValueError('Missing meteorite ore palettes')
    if extra := counts.keys() - eligible:
        raise ValueError(f'Meteorites contain ores outside regular vein bands: {sorted(extra)}')
    return counts


def equivalents(material, blocks):
    """Same mineral name only. Neither registry identity nor drop equivalence follows from this."""
    prefixes = ('', 'deepslate_', 'nether_', 'moon_', 'moon_stone_', 'mars_stone_', 'glacio_', 'venus_',
                'mercury_', 'echo_slade_', 'sculk_')
    names = {p + material.split(':')[1] + '_ore' for p in prefixes}
    return sorted(block for block in blocks if block.split(':')[1] in names)


def verify_gem_tags(jar, catalog):
    """An opt-in recipe must never pick up other gem grades or expand the original c: tag."""
    grades = ('gems', 'chipped_gems', 'flawed_gems', 'flawless_gems', 'exquisite_gems')
    expected, exact = {}, set()
    for kind in ('families', 'groups'):
        for key, members in catalog[kind].items():
            if not members:
                continue
            name = key.split(':')[-1]
            for grade in grades:
                path = f'data/{ADDON}/tags/item/{kind}/{name}/{grade}.json'
                exact.update(f"data/c/tags/item/{grade}/{entry.split(':')[1]}.json" for entry in members)
                expected[path] = [{'id': f"#c:{grade}/{entry.split(':')[1]}", 'required': False}
                                  for entry in members]
    generated = {path for path in jar.namelist() if path.endswith('.json') and
                 path.startswith((f'data/{ADDON}/tags/item/families/', f'data/{ADDON}/tags/item/groups/'))}
    if generated != expected.keys():
        raise ValueError(f'Missing or stale mineral tags: {sorted(generated ^ expected.keys())}')
    for path, values in expected.items():
        if json.loads(jar.read(path)) != {'values': values}:
            raise ValueError(f'Wrong family, group or grade in {path}')
    if overridden := exact.intersection(jar.namelist()):
        raise ValueError(f'Mineralogy overrides exact gem tags: {sorted(overridden)}')
    return len(generated)


def verify_host_profiles(catalog, config, veins):
    """Compare packs separately, since matching the union can conceal a disabled dependency."""
    expected = defaultdict(set)
    pockets = defaultdict(list)
    for path, source in mineralogy.server_data().items():
        profile = path.split('/')[1] if path.startswith('gtoceum/') else 'base'
        if '/gtceu/ore_vein/' in path:
            name = path.split('/gtceu/ore_vein/')[1].removesuffix('.json')
            vein = veins[f'{ADDON}:{name}']
            expected[profile].update(pairs(vein))
            if pocket := vein['generator'].get('pocket'):
                pockets[pocket['block']].append(dict(profile=profile, vein=name, oneIn=pocket['one_in'],
                                                     minBlocks=pocket['min_blocks'], maxBlocks=pocket['max_blocks']))
        elif '/worldgen/configured_feature/' in path:
            data = json.loads(source.read_text(encoding='utf-8'))['config']
            expected[profile].update(('stone', mat) for mat in data.get('core', []))
            expected[profile].update(('stone', item['block']) for item in data['fringe'])
    actual = {profile: {(host, mat) for host, ids in entries.items() for mat in ids}
              for profile, entries in catalog['hosts'].items()}
    if catalog.get('pockets') != pockets:
        raise ValueError('Collectible pocket locations or rates differ from the packaged catalog')
    if set(catalog['managed']) != set(config['managed']) or actual.keys() != expected.keys():
        raise ValueError('Managed hosts or pack profiles differ from the catalog')
    for profile, wanted in expected.items():
        if actual[profile] != wanted:
            raise ValueError(f'Wrong ore permissions for {profile}: {sorted(actual[profile] ^ wanted)}')
    return {ore_id(*pair) for entries in actual.values() for pair in entries}


def ore_categories(definitions=None):
    """All ore materials, including retained stone forms absent from world generation."""
    gt, extensions, pack = ore_properties(definitions)
    base = (mineralogy.JAVA.parent / 'Minerals.java').read_text(encoding='utf-8')
    extra = {f'{ADDON}:{name}' for name, body in re.findall(r'OWNER\.material\("(\w+)",([^;]+);', base)
             if '.ore(' in body}
    return {mat: kind for materials_in_kind, kind in [
        (gt, 'GT8'), (extensions, 'Mineralogy extension'), (pack, 'Mineralogy material'),
        (extra, 'Mineralogy deposit'), (specimens(), 'Mineralogy specimen'),
        ({'gtoceum_core:starmetal'}, 'Core byproduct ore'),
        ({f'{ADDON}:cheese'}, 'Mineralogy cheese')] for mat in materials_in_kind}


def retained_stone_ores(categories):
    """GT also registers the stone form of processing materials without a stone vein."""
    return {mat for mat, kind in categories.items() if kind not in ('Mineralogy specimen', 'Mineralogy cheese')}


def origins(veins, built=False):
    out, definitions = mineralogy.catalog()
    mineralogy.check_catalog(out)
    categories = ore_categories(definitions)
    tags, external = block_data(built)
    config = host_config()
    standard = standard_hosts()
    planets = {host.removesuffix('_stone') for host in config['managed'] if host.endswith('_stone')}
    hosts = hosts_by_layer(planets, tags, standard)
    hosts.update(stone={'stone'}, deepslate={'deepslate'}, netherrack={'netherrack', 'basalt', 'blackstone'},
                 endstone={'endstone'}, sculkstone={'sculkstone'}, echo_slade={'echo_slade'})
    sources = {f'{ADDON}:' + p.relative_to(mineralogy.RESOURCES / 'veins').with_suffix('').as_posix(): p
               for p in (mineralogy.RESOURCES / 'veins').rglob('*.json')}
    if sources.keys() != veins.keys():
        raise ValueError(f'Vein inventory differs from source: {sorted(sources.keys() ^ veins.keys())}')
    blocks, entries, minerals = {}, {}, {}

    def register(host, mat):
        if mat not in categories or host not in config['managed']:
            raise ValueError(f'Unknown ore or host: {host} / {mat}')
        if mat not in minerals:
            minerals[mat] = dict(origin=categories[mat], other_ores=equivalents(mat, external))
        target = ore_id(host, mat)
        owner = categories[mat] if host in standard.values() else 'Mineralogy host'
        blocks[target] = dict(host=host, material=mat, origin=owner)
        return target

    for key, path in sorted(sources.items()):
        vein = veins[key]
        if vein != json.loads(path.read_text(encoding='utf-8')):
            raise ValueError(f'Vein differs from source: {key}')
        layer = vein['layer'].split(':')[1]
        ids, other = set(), set()
        for host, mat in sorted(pairs(vein)):
            if host not in hosts.get(layer, set()):
                raise ValueError(f'{key} cannot place {mat} on {host} in {layer}')
            ids.add(register(host, mat))
        for target in targets(vein['generator']):
            if isinstance(target, str):
                continue
            for alternative in target:
                name = alternative['state']['Name']
                if name in external:
                    blocks[name] = dict(host=None, material=None, origin='Other mod')
                    ids.add(name)
                elif name.endswith('_ore'):
                    raise ValueError(f'Unrecognized ore target {name}')
                else:
                    other.add(name)
        entries[key] = dict(path=path.relative_to(ROOT).as_posix(), blocks=sorted(ids), other_blocks=sorted(other),
                            materials=sorted(materials(vein)))
    features = {name: sorted(register('stone', mat) for mat in ids) for name, ids in feature_materials().items()}
    deposits = sum(block['material'] is not None for block in blocks.values())
    meteorites = meteorite_ores(veins)
    stone = retained_stone_ores(categories)
    for mat in sorted(stone):
        register('stone', mat)
    registered = {name for name, data in blocks.items() if data['material']}
    if built:
        path = next(p for p in archives(True) if p.name.startswith('gregtech-mineralogy-'))
        with ZipFile(path) as jar:
            catalog = json.loads(jar.read('META-INF/mineralogy/catalog.json'))
            verify_gem_tags(jar, catalog)
        if missing := categories.keys() - catalog['minerals'].keys():
            raise ValueError(f'Ore materials missing from hierarchy: {sorted(missing)}')
        generated = verify_host_profiles(catalog, config, veins)
        generated.update(ore_id('stone', mat) for mat in stone)
        if generated != registered:
            raise ValueError(f'Generated host inventory differs: {sorted(generated ^ registered)}')
    return dict(veins=entries, features=features, blocks=blocks, materials=minerals, registered=len(registered),
                deposit_pairs=deposits, meteorite_pairs=len(meteorites),
                processing_only=len(registered) - deposits, revision=mineralogy.REVISION)


def print_origins(report):
    print(f"{len(report['veins'])} GT veins and {len(report['features'])} additional features")
    print(f"{report['registered']} GT ore blocks including {report['deposit_pairs']} deposit pairs "
          f"and {report['processing_only']} processing forms. Meteorites reuse {report['meteorite_pairs']} deposit pairs.")
    for category in ('materials', 'blocks'):
        records = report[category]
        counts = Counter(row['origin'] for row in records.values())
        print(f"{len(records)} {category}, " + ', '.join(f'{key} {count}' for key, count in sorted(counts.items())))
