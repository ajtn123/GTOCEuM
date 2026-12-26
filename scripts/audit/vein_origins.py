# SPDX-License-Identifier: MIT
"""Explain the ore blocks targeted by the GTOCore conversion, without running datagen or Minecraft."""
import json
import re
from collections import Counter, defaultdict
from zipfile import ZipFile

from audit.ores import ADDON, active_path, archives, folders
from port import mineralogy, space
from port.common import CORE_JAVA, GREGTECH_JAVA, NAMESPACE
from port.java import snake
from workspace import ROOT


def targets(generator):
    """Material IDs and explicit state lists. Indicators and the veined generator's filler are separate."""
    kind = generator['type'].split(':')[1]
    if kind == 'layer':
        return [target for pattern in generator['layer_patterns'] for layer in pattern for target in layer['targets']]
    if kind == 'classic':
        return [generator[key]['targets'] for key in ('primary', 'secondary', 'between', 'sporadic')]
    if kind == 'cuboid':
        return [generator[key]['targets'] for key in ('bottom', 'middle', 'top', 'spread')]
    if kind == 'dike':
        return [entry['block'] for entry in generator['blocks']]
    if kind == 'veined':
        rare = generator['rare_blocks'] if generator['rare_block_chance'] > 0 else []
        return [entry['block'] for entry in generator['ore_blocks'] + rare]
    raise ValueError(f'Unknown ore generator {kind}')


def materials(vein):
    return {target for target in targets(vein['generator']) if isinstance(target, str)}


def ported_veins(veins):
    """Rebuild the optional profiles in memory and check both the source and selected runtime data."""
    out, allowed, definitions, used = mineralogy.catalog()
    mineralogy.check_catalog(out)
    paths = {}
    for path, raw in out.pending.items():
        if '/veins/' not in path:
            continue
        source = mineralogy.ADDON / path
        key = ADDON + ':' + source.relative_to(mineralogy.RESOURCES / 'veins').with_suffix('').as_posix()
        if veins.get(key) != json.loads(raw):
            raise ValueError(f'{key} differs from port-mineralogy')
        paths[key] = source.relative_to(ROOT).as_posix()
    return paths, allowed, definitions, used


def ore_properties(definitions):
    """Verify the caller binds each of Mineralogy's 36 declarations to the intended material field."""
    gt, extended = set(), set()
    folder = CORE_JAVA / 'common/data/material'
    source = (mineralogy.JAVA / 'OreProperties.java').read_text(encoding='utf-8')
    extensions = set(re.findall(r'\bore\((\w+), new OreProperty\(', source))
    for path in (GREGTECH_JAVA / 'common/data/materials').glob('*.java'):
        text = path.read_text(encoding='utf-8')
        for key, name, body in re.findall(r'(\w+)\s*=\s*REGISTRATE\.material\("(\w+)",(.*?);', text, re.S):
            if '.ore(' in body:
                gt.add('gtceu:' + name)
            elif key in extensions:
                extended.add('gtceu:' + name)
    bindings = []
    for name in ('MagicMaterial', 'MaterialA'):
        text = (folder / f'{name}.java').read_text(encoding='utf-8')
        bindings.extend(re.findall(r'(\w+) = oreMaterial\(OreMaterial\.(\w+),', text))
    if bindings != [(field, key.upper()) for key, (field, _) in definitions.items()]:
        raise ValueError('Core ore bindings disagree with Mineralogy or changed order')
    gt.difference_update('gtceu:' + snake(field) for field in mineralogy.ORE_REPLACEMENTS)
    return gt, extended, {f'{NAMESPACE}:{key}' for key in definitions}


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


def equivalents(material, blocks):
    """Same mineral name only. Neither registry identity nor drop equivalence follows from this."""
    prefixes = ('', 'deepslate_', 'nether_', 'moon_', 'moon_stone_', 'mars_stone_', 'glacio_', 'venus_',
                'mercury_', 'echo_slade_', 'sculk_')
    names = {p + material.split(':')[1] + '_ore' for p in prefixes}
    return sorted(block for block in blocks if block.split(':')[1] in names)


def origins(veins, built=False):
    paths, allowed, ore_materials, used = ported_veins(veins)
    independent = [f'{ADDON}:{mineralogy.CHEESE}']
    if set(paths) != {name for name, vein in veins.items()
                      if vein['layer'].startswith(NAMESPACE + ':') or name in independent}:
        raise ValueError('The optional catalog and port-mineralogy output differ')
    source = mineralogy.original('common/data/GTOOres.java')
    definitions = set(re.findall(r'create\("(\w+)"', source))
    if used - definitions:
        raise ValueError(f'Unrecognized GTOCore definitions: {sorted(used - definitions)}')
    tags, external = block_data(built)
    gt, extensions, pack = ore_properties(ore_materials)
    standard = standard_hosts()
    hosts = hosts_by_layer(allowed, tags, standard)
    defaults = {name: entry for name, entry in veins.items() if entry['layer'].startswith('gtceu:')}
    default_minerals = {key: materials(vein) for key, vein in defaults.items()}
    stock_targets = gt.intersection(set().union(*default_minerals.values()))
    entries, blocks, minerals = {}, {}, {}
    deposits = {mineralogy.material(name) for name in mineralogy.ORE_REPLACEMENTS}
    categories = {mat: origin for names, origin in [(gt, 'GT8'), (extensions, 'Mineralogy extension'),
                  (deposits, 'Mineralogy deposit'),
                  (pack, 'Mineralogy material'), (['gregtech_mineralogy:cheese'], 'Mineralogy cheese')] for mat in names}
    allowed['moon_cheese'] = {'gregtech_mineralogy:cheese'}
    for key, path in sorted(paths.items()):
        vein = veins[key]
        layer = vein['layer'].split(':')[1]
        ores = materials(vein)
        ids, other = set(), set()
        for mat in sorted(ores):
            if mat not in categories:
                raise ValueError(f'Unknown ore property for {mat}')
            if layer in allowed and mat not in allowed[layer]:
                raise ValueError(f'{key} targets an excluded material {mat}')
            origin = categories[mat]
            if mat not in minerals:
                minerals[mat] = dict(origin=origin, in_gt8_veins=mat in stock_targets, other_ores=equivalents(mat, external))
            for host in hosts[layer]:
                target = ore_id(host, mat)
                owner = origin if host in standard.values() or layer == 'moon_cheese' else 'Mineralogy host'
                blocks[target] = dict(host=host, material=mat, origin=owner)
                ids.add(target)
        for target in targets(vein['generator']):
            if isinstance(target, str):
                continue
            for alternative in target:
                name = alternative['state']['Name']
                if name in external:
                    blocks[name] = dict(host=None, material=None, origin='Other mod')
                    ids.add(name)
                else:
                    if name.endswith('_ore'):
                        raise ValueError(f'Unrecognized ore target {name}')
                    other.add(name)
        entries[key] = dict(path=path, blocks=sorted(ids), other_blocks=sorted(other), materials=sorted(ores),
                            same_materials=sorted(k for k, m in default_minerals.items() if m == ores),
                            same_generator=sorted(k for k, v in defaults.items() if v['generator'] == vein['generator']))
    return dict(source_definitions=len(definitions), used_definitions=len(used), omitted=sorted(definitions - used),
                independent=independent, revision=mineralogy.REVISION,
                veins=entries, blocks=blocks, materials=minerals)


def print_origins(report):
    print(f"{len(report['veins'])} port-mineralogy outputs from {report['used_definitions']} of "
          f"{report['source_definitions']} LGPL GTOCore definitions plus {len(report['independent'])} original dike")
    for category in ('materials', 'blocks'):
        records = report[category]
        counts = Counter(row['origin'] for row in records.values())
        print(f"{len(records)} {category}, " + ', '.join(f'{key} {count}' for key, count in sorted(counts.items())))
    new = sum(row['origin'].startswith('Mineralogy') for row in report['blocks'].values())
    other = sum(row['origin'] != 'GT8' and bool(row['other_ores']) for row in report['materials'].values())
    print(f'{new} block variants require Mineralogy. {other} minerals without a GT8 ore have other named ores.')
    print('Omitted source IDs: ' + ', '.join(report['omitted']))
