# SPDX-License-Identifier: MIT
"""Check direct ore placements and list the full pack's vein definitions without loading a world."""
import json
import os
import re
import tomllib
from collections import Counter, defaultdict
from pathlib import Path
from zipfile import ZipFile

from build import jar
from pack import staging
from port import mineralogy
from workspace import CORE, MODS, PACK, ROOT

ADDON = mineralogy.MOD_ID
VANILLA = {'type': f'{ADDON}:replace_vanilla_ores'}
CATALOGS = ('mods/gregtech-modern', 'mods/gregtech-mineralogy', 'mods/stellaris-far-orbits')
PROFILES = tuple(f'gtoceum/{name}/' for name in mineralogy.PROFILES)
RESOURCES = CORE / 'src/main/resources'
RESOURCE = re.compile(r'data/([^/]+)/(worldgen/configured_feature|worldgen/placed_feature|'
                      r'neoforge/biome_modifier|gtceu/ore_vein)/(.+)\.json')


def archives(built=False):
    """Read the same server-side mods as staging, with the forks in place of their published pins."""
    version = tomllib.loads((PACK / 'pack.toml').read_text())['versions']['minecraft']
    gradle = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
    yield gradle / f'caches/neoformruntime/artifacts/minecraft_{version}_client.jar'
    replaced = {mod.replaces for mod in MODS if mod.side}
    for pin in staging.read_pins(staging.read_index()):
        if pin.folder == 'mods' and pin.side != 'client' and pin.metafile not in replaced:
            yield staging.CACHE / pin.hash
    for mod in MODS:
        if mod.side in ('both', 'server') and (built or mod.path not in CATALOGS):
            yield jar(mod)


def active_path(name):
    """Strip only the nested packs enabled in GTOCEuM. Standalone profiles stay out of the audit."""
    for prefix in PROFILES:
        if name.startswith(prefix):
            return name.removeprefix(prefix)
    return name


def folders(built=False):
    yield RESOURCES / 'data'
    yield from RESOURCES.glob('*/data')
    yield from RESOURCES.glob('*/*/data')
    if not built:
        for mod in CATALOGS:
            for source in ('main', 'generated'):
                yield ROOT / mod / f'src/{source}/resources/data'


def resources(built=False):
    for path in archives(built):
        if not path.is_file():
            raise ValueError(f'Missing cached input {path}. Build the local mods and stage the pack first.')
        with ZipFile(path) as archive:
            addon = path.name.startswith('gregtech-mineralogy-')
            for name in archive.namelist():
                key = active_path(name) if addon else name
                if RESOURCE.fullmatch(key):
                    yield key, json.loads(archive.read(name))
    if not built:
        for name, source in mineralogy.server_data().items():
            key = active_path(name)
            if RESOURCE.fullmatch(key):
                yield key, json.loads(source.read_text(encoding='utf-8'))
    for folder in folders(built):
        for kind in ('worldgen/configured_feature', 'worldgen/placed_feature', 'neoforge/biome_modifier', 'gtceu/ore_vein'):
            for path in folder.glob(f'*/{kind}/**/*.json'):
                yield path.relative_to(folder.parent).as_posix(), json.loads(path.read_text())


def outputs(configuration):
    if configuration.get('type') not in ('minecraft:ore', 'minecraft:scattered_ore'):
        return []
    states = {target['state']['Name'] for target in configuration['config']['targets']}
    return sorted(state for state in states if state.endswith('_ore') or state == 'minecraft:ancient_debris')


def canonical_targets(targets):
    """Minecraft accepts an omitted minecraft: namespace in rule tests."""
    for target in targets:
        rule = dict(target['target'])
        for field in ('predicate_type', 'tag', 'block'):
            if field in rule and ':' not in rule[field]:
                rule[field] = 'minecraft:' + rule[field]
        yield dict(target=rule, state=target['state'])


def native_conversions(veins):
    """Index direct block replacements by their outputs. Several ores have distinct height bands."""
    result = defaultdict(list)
    for key, vein in veins.items():
        if not vein['layer'].startswith(f'{ADDON}:') or vein['layer'] == f'{ADDON}:moon_cheese':
            continue
        patterns = vein['generator'].get('layer_patterns', [])
        if (vein['generator']['type'] != 'gtceu:layer' or len(patterns) != 1 or len(patterns[0]) != 1
                or len(patterns[0][0]['targets']) != 1):
            raise ValueError(f'{key} must use one GT layer with a single target group')
        states = patterns[0][0]['targets'][0]
        result[tuple(sorted({state['state']['Name'] for state in states}))].append(key)
    return result


def placement_height(placed):
    return next((entry['height'] for entry in placed['placement'] if 'height' in entry), None)


def check_conversion(key, placed, config, rule, vein):
    if vein.get('neoforge:conditions') != rule.get('neoforge:conditions'):
        raise ValueError(f'{key} and its biome modifier must load together')
    if not vein['dimension_filter'] or not vein['biomes'] or not vein['layer'].startswith(f'{ADDON}:'):
        raise ValueError(f'{key} needs a dimension, biome filter and Mineralogy layer')
    patterns = vein['generator']['layer_patterns']
    # A list of alternative host tests is one target. Rolling stone and deepslate independently loses ore.
    if patterns[0][0]['targets'] != [list(canonical_targets(config['targets']))]:
        raise ValueError(f'{key} must preserve the original hosts and block states')
    if (vein['height_range']['height'] != placement_height(placed) or
            vein['discard_chance_on_air_exposure'] != config.get('discard_chance_on_air_exposure', 0)):
        raise ValueError(f'{key} changed its height or air exposure')
    count = next((entry['count'] for entry in placed['placement'] if 'count' in entry), 1)
    if vein['weight'] != count or vein['cluster_size'] <= 0 or not 0 < vein['density'] <= 1:
        raise ValueError(f'{key} needs its original count as weight and a nonempty cluster')


def inventory(entries):
    """Join placed and configured IDs across namespaces before checking coverage, e.g. Terralith's extra coal."""
    configured, placed, veins, rules = {}, {}, {}, {}
    for path, data in entries:
        namespace, kind, name = RESOURCE.fullmatch(path).groups()
        key = f'{namespace}:{name}'
        if kind == 'gtceu/ore_vein':
            if key in veins:
                raise ValueError(f'Two definitions for vein {key}')
            veins[key] = data
        elif kind == 'worldgen/configured_feature':
            configured[key] = data
        elif kind == 'worldgen/placed_feature':
            if namespace == ADDON and (name not in {'ancient_certus', 'ancient_sky_stone', 'meteorite',
                                                     'solar_surface_tartarite'} or data.get('feature') != key):
                raise ValueError(f'Unexpected Mineralogy placed feature {key}')
            placed[key] = data
        elif data.get('type') == f'{ADDON}:ore_placements':
            for source in data['remove']:
                if source in rules:
                    raise ValueError(f'Two ore rules for {source}')
                rules[source] = data

    conversions = native_conversions(veins)
    deposits, matched = {}, set()
    for key, data in placed.items():
        feature = data['feature']
        definition = configured.get(feature, {}) if isinstance(feature, str) else feature
        blocks = outputs(definition)
        if not blocks:
            continue
        if key not in rules:
            raise ValueError(f'Unmanaged ore placement {key} produces {blocks}')
        rule = rules[key]
        if (isinstance(feature, str) and feature.startswith('minecraft:') and
                VANILLA not in rule.get('neoforge:conditions', [])):
            raise ValueError(f'{key} must honor the GregTech vanilla ore setting')
        candidates = conversions.get(tuple(blocks), [])
        if len(candidates) > 1:
            height = placement_height(data)
            candidates = [name for name in candidates if veins[name]['height_range']['height'] == height]
        if candidates:
            if len(candidates) != 1 or candidates[0] in matched:
                raise ValueError(f'Ambiguous replacement for {key}: {candidates}')
            replacement = candidates[0]
            check_conversion(key, data, definition['config'], rule, veins[replacement])
            matched.add(replacement)
        elif all(block.startswith('minecraft:') and block.endswith('_ore') for block in blocks):
            replacement = None
        else:
            raise ValueError(f'{key} needs a replacement vein to preserve {blocks}')
        deposits[key] = dict(blocks=blocks, feature=feature, replacement=replacement)
    if stale := rules.keys() - deposits.keys():
        raise ValueError(f'Ore rules with no matching ore placement: {sorted(stale)}')
    if unused := {name for group in conversions.values() for name in group} - matched:
        raise ValueError(f'Unreferenced Mineralogy veins: {sorted(unused)}')
    return dict(veins=veins, placements=deposits)


def audit_ores(as_json=False, built=False, origins=False):
    data = inventory(resources(built))
    veins, placements = data['veins'], data['placements']
    fallback = ROOT / CATALOGS[0] / 'src/generated/resources/default_ore_veins/data/gtceu/gtceu/ore_vein'
    if any(not key.startswith(f'{ADDON}:') for key in veins):
        raise ValueError('Veins outside the Mineralogy catalog')
    defaults = Counter(vein['layer'] for vein in veins.values() if vein['layer'].startswith('gtceu:'))
    standalone = Counter(json.loads(path.read_text())['layer'] for path in fallback.glob('*.json'))
    if not standalone or defaults != standalone:
        raise ValueError('Mineralogy and the GregTech standalone pack differ in default veins per layer')
    if origins:
        from audit import vein_origins
        data['origins'] = vein_origins.origins(veins, built)
    if as_json:
        print(json.dumps(data, indent=2, sort_keys=True))
        return
    layers = Counter(vein['layer'] for vein in veins.values())
    dimensions = {dim for vein in veins.values() for dim in vein['dimension_filter']}
    print(f'{len(veins)} veins in {len(layers)} layers across {len(dimensions)} dimensions')
    replacements = sum(row['replacement'] is not None for row in placements.values())
    print(f'{len(placements)} direct placements removed, {replacements} converted to GT veins')
    for source, count in sorted(Counter(key.split(':')[0] for key in placements).items()):
        print(f'  {source:24} {count:3}')
    if origins:
        vein_origins.print_origins(data['origins'])
