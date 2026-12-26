# SPDX-License-Identifier: MIT
"""Explain the ore blocks targeted by the GTOCore conversion, without running datagen or Minecraft."""
import json
import re
from collections import Counter, defaultdict
from zipfile import ZipFile

from audit.ores import archives
from port import space
from port.common import CORE, CORE_JAVA, GREGTECH, GREGTECH_JAVA, GTO_JAVA, NAMESPACE, Outputs, RESOURCES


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


def ported_veins():
    """Run just the vein converter into its pending buffer. Do not call Outputs.close or write files."""
    if not (GTO_JAVA / 'common/data/GTOOres.java').is_file():
        raise ValueError('The origins check needs the GTOCore reference checkout described in docs/PORTING.md')
    out = Outputs('space')
    ores, livingrock = space.read_veins(out)
    rules = CORE_JAVA / 'api/space/PlanetaryMaterials.java'
    if rules.read_text(encoding='utf-8') != space.planetary_materials(ores, livingrock):
        raise ValueError('PlanetaryMaterials.java differs from port-space')
    expected = {name for name in out.previous if '/ore_vein/' in name}
    if out.written != expected:
        raise ValueError(f'Port manifest disagrees with the converter: {sorted(out.written ^ expected)}')
    paths = {}
    for path, raw in out.pending.items():
        if (CORE / path).read_text(encoding='utf-8') != raw:
            raise ValueError(f'{path} differs from port-space')
        paths[NAMESPACE + ':' + path.split('/ore_vein/')[1][:-5]] = path
    allowed = {body.lower(): {space.material(key) for key in names} for body, names in ores.items()}
    allowed['alfheim'] = {space.material('GTOMaterials.' + name) for name in livingrock}
    return paths, allowed


def ore_properties():
    """Separate GT8's original ore properties from those added during Core's post-material event."""
    gt, extended, core = set(), set(), set()
    folder = CORE_JAVA / 'common/data/material'
    source = (folder / 'GTMaterialExtend.java').read_text(encoding='utf-8')
    extensions = set(re.findall(r'\bore\((\w+), new OreProperty\(', source))
    for path in (GREGTECH_JAVA / 'common/data/materials').glob('*.java'):
        text = path.read_text(encoding='utf-8')
        for key, name, body in re.findall(r'(\w+)\s*=\s*REGISTRATE\.material\("(\w+)",(.*?);', text, re.S):
            if '.ore(' in body:
                gt.add('gtceu:' + name)
            elif key in extensions:
                extended.add('gtceu:' + name)
    for path in folder.glob('*.java'):
        text = path.read_text(encoding='utf-8')
        for name, body in re.findall(r'\b(?:material|magicMaterial)\("(\w+)",(.*?);', text, re.S):
            if '.ore(' in body:
                core.add(f'{NAMESPACE}:{name}')
    return gt, extended, core


def standard_hosts():
    text = (GREGTECH_JAVA / 'api/data/tag/TagPrefix.java').read_text(encoding='utf-8')
    prefix = r'\.oreTagPrefix\("(\w+)",.*?\.registerOre\([^;]*?\b(GTBlocks|Blocks)\.(\w+)'
    return {('gtceu:' if owner == 'GTBlocks' else 'minecraft:') + name.lower(): host
            for host, owner, name in re.findall(prefix, text, re.S)}


def block_data():
    """Read server pack host tags and collect named vanilla and third-party ore blockstates."""
    tags = defaultdict(set)
    blocks = set()

    def add(path, record):
        namespace, name = path[5:-5].split('/tags/block/')
        tag = f'{namespace}:{name}'
        if record.get('replace'):
            tags[tag].clear()
        tags[tag].update(value if isinstance(value, str) else value['id'] for value in record['values'])

    for path in archives():
        with ZipFile(path) as archive:
            for name in archive.namelist():
                if name.endswith('_ore_replaceables.json') and '/tags/block/' in name and name.startswith('data/'):
                    add(name, json.loads(archive.read(name)))
                if name.endswith('_ore.json') and (match := re.fullmatch(r'assets/([^/]+)/blockstates/([^/]+)\.json', name)):
                    blocks.add(match[1] + ':' + match[2])
    for root in (GREGTECH / 'src/generated/resources', GREGTECH / 'src/main/resources',
                 RESOURCES, *RESOURCES.glob('*'), *RESOURCES.glob('*/*')):
        for path in root.glob('data/*/tags/block/*_ore_replaceables.json'):
            add(path.relative_to(root).as_posix(), json.loads(path.read_text(encoding='utf-8')))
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
    """Match PlanetaryOres, GTOTagPrefix and AncientWorld. Only registered hosts accept a material."""
    hosts = {key: {key + '_stone'} for key in allowed}
    hosts.update(alfheim={'living_rock'}, barnarda_c={'stone'})
    known = dict(standard)
    for body in ('glacio', 'moon'):
        known[f'{space.mod_of(body)}:{body}_stone'] = body + '_stone'
    for layer in ('overworld', 'ancient_world', 'glacio', 'moon'):
        tag = 'ancient' if layer == 'ancient_world' else layer
        blocks = resolve_tag(tags, f'{NAMESPACE}:{tag}_ore_replaceables')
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


def origins(veins):
    paths, allowed = ported_veins()
    if set(paths) != {name for name in veins if name.startswith(NAMESPACE + ':')}:
        raise ValueError('The core vein catalog and port-space output differ')
    source = (GTO_JAVA / 'common/data/GTOOres.java').read_text(encoding='utf-8')
    definitions = set(re.findall(r'create\("(\w+)"', source))
    used = {name.split('/')[-1] for name in paths}
    if used - definitions:
        raise ValueError(f'Unrecognized GTOCore definitions: {sorted(used - definitions)}')
    tags, external = block_data()
    gt, extensions, core = ore_properties()
    standard = standard_hosts()
    hosts = hosts_by_layer(allowed, tags, standard)
    defaults = {name: entry for name, entry in veins.items() if name.startswith('gtceu:')}
    stock_minerals = {key: materials(vein) for key, vein in defaults.items()}
    stock_targets = set().union(*stock_minerals.values())
    entries, blocks, minerals = {}, {}, {}
    declared = gt | extensions | core
    for key, path in sorted(paths.items()):
        vein = veins[key]
        layer = vein['layer'].split(':')[1]
        ores = materials(vein)
        ids, other = set(), set()
        for mat in sorted(ores):
            if mat not in declared:
                raise ValueError(f'Unknown ore property for {mat}')
            if layer in allowed and mat not in allowed[layer]:
                raise ValueError(f'{key} targets an excluded material {mat}')
            origin = 'GT8' if mat in gt else 'Core extension' if mat in extensions else 'Core material'
            if mat not in minerals:
                minerals[mat] = dict(origin=origin, in_gt8_veins=mat in stock_targets, other_ores=equivalents(mat, external))
            for host in hosts[layer]:
                target = ore_id(host, mat)
                owner = origin if host in standard.values() else 'Core host'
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
                            same_materials=sorted(k for k, m in stock_minerals.items() if m == ores),
                            same_generator=sorted(k for k, v in defaults.items() if v['generator'] == vein['generator']))
    return dict(source_definitions=len(definitions), used_definitions=len(used), omitted=sorted(definitions - used),
                veins=entries, blocks=blocks, materials=minerals)


def print_origins(report):
    print(f"{len(report['veins'])} exact port-space outputs from {report['used_definitions']} of "
          f"{report['source_definitions']} GTOCore definitions")
    for category in ('materials', 'blocks'):
        records = report[category]
        counts = Counter(row['origin'] for row in records.values())
        print(f"{len(records)} {category}, " + ', '.join(f'{key} {count}' for key, count in sorted(counts.items())))
    new = sum(row['origin'].startswith('Core') for row in report['blocks'].values())
    other = sum(row['origin'] != 'GT8' and bool(row['other_ores']) for row in report['materials'].values())
    print(f'{new} block variants require Core. {other} minerals without a GT8 ore have other named ores.')
    print('Omitted source IDs: ' + ', '.join(report['omitted']))
