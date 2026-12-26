# SPDX-License-Identifier: MIT
"""Check direct ore placements and list the full pack's vein definitions without loading a world."""
import json
import os
import re
import tomllib
from collections import Counter, defaultdict
from dataclasses import dataclass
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
FEATURES = {f'{ADDON}:{name}' for name in (
    'ancient_certus', 'ancient_sky_stone', 'meteorite', 'solar_surface_tartarite'
)}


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


@dataclass(eq=False)
class NativeTarget:
    """Match each occurrence once. A single registry ID can cover several original placements."""
    vein: str
    states: list
    height: dict
    count: int | None


def layer_states(key, generator):
    # Alternative host tests form one target. Rolling stone and deepslate independently loses ore.
    patterns = generator.get('layer_patterns', [])
    if len(patterns) != 1 or len(patterns[0]) != 1 or len(patterns[0][0]['targets']) != 1:
        raise ValueError(f'{key} must use one GT layer with a single target group')
    return patterns[0][0]['targets'][0]


def native_targets(key, vein):
    if not vein.get('dimension_filter') or not vein.get('biomes'):
        raise ValueError(f'{key} needs a dimension and biome filter')
    size = vein['cluster_size']
    if isinstance(size, dict):
        if size['type'] != 'minecraft:uniform' or size['min_inclusive'] > size['max_inclusive']:
            raise ValueError(f'{key} has an invalid cluster size')
        size = size['min_inclusive']
    if size <= 0 or not 0 < vein['density'] <= 1 or vein['weight'] <= 0:
        raise ValueError(f'{key} needs a positive weight and a nonempty cluster')
    generator = vein['generator']
    height = vein['height_range']['height']
    if generator['type'] == 'gtceu:layer':
        yield NativeTarget(key, layer_states(key, generator), height, vein['weight'])
    elif generator['type'] == f'{ADDON}:seam':
        profiles = generator['profiles']
        if sum(profile['weight'] for profile in profiles) != vein['weight']:
            raise ValueError(f'{key} must use the combined weight of its profiles')
        for profile in profiles:
            if profile['weight'] <= 0 or profile['size'] <= 0 or not 0 < profile['density'] <= 1:
                raise ValueError(f'{key} has an empty seam profile')
            yield NativeTarget(key, layer_states(key, profile), profile['height_range']['height'], profile['weight'])
    elif generator['type'] == f'{ADDON}:deposit':
        # The deposit can include mineral specimens. Only explicit states replace native features.
        blocks = [entry for role in ('main', 'band', 'trace') for entry in generator.get(role, [])
                  if isinstance(entry['block'], list)]
        if (not blocks or height['min_inclusive'] != {'absolute': min(block['min_y'] for block in blocks)}
                or height['max_inclusive'] != {'absolute': max(block['max_y'] for block in blocks)}):
            raise ValueError(f'{key} must span its native height bands')
        for block in blocks:
            if block['weight'] <= 0 or block['min_y'] > block['max_y']:
                raise ValueError(f'{key} has an empty native height band')
            band = dict(height, min_inclusive={'absolute': block['min_y']}, max_inclusive={'absolute': block['max_y']})
            yield NativeTarget(key, block['block'], band, None)
    else:
        raise ValueError(f'Unexpected native generator for {key}')


def native_conversions(veins):
    """Index native targets by output blocks. Repeated outputs have distinct height bands."""
    result = defaultdict(list)
    for key, vein in veins.items():
        if not vein['layer'].startswith(f'{ADDON}:') or vein['layer'] == f'{ADDON}:moon_cheese':
            continue
        for target in native_targets(key, vein):
            if not isinstance(target.states, list) or not target.states:
                raise ValueError(f'{key} needs explicit block states')
            result[tuple(sorted({state['state']['Name'] for state in target.states}))].append(target)
    return result


def placement_height(placed):
    return next((entry['height'] for entry in placed['placement'] if 'height' in entry), None)


def check_conversion(key, placed, config, rule, vein, target):
    if vein.get('neoforge:conditions') != rule.get('neoforge:conditions'):
        raise ValueError(f'{key} and its biome modifier must load together')
    if target.states != list(canonical_targets(config['targets'])):
        raise ValueError(f'{key} must preserve the original hosts and block states')
    if (target.height != placement_height(placed) or
            vein['discard_chance_on_air_exposure'] != config.get('discard_chance_on_air_exposure', 0)):
        raise ValueError(f'{key} changed its height or air exposure')
    count = next((entry['count'] for entry in placed['placement'] if 'count' in entry), 1)
    if target.count is not None and target.count != count:
        raise ValueError(f'{key} needs its original count as weight')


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
            if namespace == ADDON and (key not in FEATURES or data.get('feature') != key):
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
            candidates = [target for target in candidates if target.height == height]
        if candidates:
            if len(candidates) != 1 or candidates[0] in matched:
                raise ValueError(f'Ambiguous replacement for {key}: {[target.vein for target in candidates]}')
            target = candidates[0]
            replacement = target.vein
            check_conversion(key, data, definition['config'], rule, veins[replacement], target)
            matched.add(target)
        elif all(block.startswith('minecraft:') and block.endswith('_ore') for block in blocks):
            replacement = None
        else:
            raise ValueError(f'{key} needs a replacement vein to preserve {blocks}')
        deposits[key] = dict(blocks=blocks, feature=feature, replacement=replacement)
    if stale := rules.keys() - deposits.keys():
        raise ValueError(f'Ore rules with no matching ore placement: {sorted(stale)}')
    if unused := {target.vein for group in conversions.values() for target in group if target not in matched}:
        raise ValueError(f'Unreferenced Mineralogy veins or targets: {sorted(unused)}')
    features = {key: configured[key] for key in sorted(FEATURES & placed.keys() & configured.keys())}
    return dict(veins=veins, placements=deposits, features=features)


def standalone_layers(built):
    """Read GT's independent fallback without activating it alongside Mineralogy."""
    folder = 'default_ore_veins/data/gtceu/gtceu/ore_vein/'
    if built:
        gt = next(mod for mod in MODS if mod.path == CATALOGS[0])
        with ZipFile(jar(gt)) as archive:
            return Counter(json.loads(archive.read(path))['layer'] for path in archive.namelist()
                           if path.startswith(folder) and path.endswith('.json'))
    root = ROOT / CATALOGS[0] / 'src/generated/resources' / folder
    return Counter(json.loads(path.read_text())['layer'] for path in root.rglob('*.json'))


def audit_ores(as_json=False, built=False, origins=False):
    data = inventory(resources(built))
    veins, placements = data['veins'], data['placements']
    if any(not key.startswith(f'{ADDON}:') for key in veins):
        raise ValueError('Veins outside the Mineralogy catalog')
    if len(veins) != 157 or set(data['features']) != FEATURES:
        raise ValueError(f"Expected 157 Mineralogy veins and four features, got {len(veins)} and {data['features']}")
    for key, feature in data['features'].items():
        path = mineralogy.RESOURCES / 'deposits' / key.split(':')[1] / 'configured.json'
        if feature != json.loads(path.read_text(encoding='utf-8')):
            raise ValueError(f'Packaged feature differs from source: {key}')
    standalone = standalone_layers(built)
    if standalone != {'gtceu:stone': 14, 'gtceu:deepslate': 8, 'gtceu:netherrack': 12, 'gtceu:endstone': 6}:
        raise ValueError(f'Expected 40 standalone GregTech veins in the original layers, got {standalone}')
    replacements = Counter(row['replacement'] for row in placements.values() if row['replacement'] is not None)
    if replacements.total() != 28 or len(replacements) != 18:
        raise ValueError(f'Expected 28 native placements in 18 veins, got {replacements.total()} in {len(replacements)}')
    if origins:
        from audit import vein_origins
        data['origins'] = vein_origins.origins(veins, built)
    if as_json:
        print(json.dumps(data, indent=2, sort_keys=True))
        return
    layers = Counter(vein['layer'] for vein in veins.values())
    dimensions = {dim for vein in veins.values() for dim in vein['dimension_filter']}
    print(f"{len(veins)} veins in {len(layers)} layers across {len(dimensions)} dimensions, "
          f"{len(data['features'])} special features")
    print(f'{len(placements)} direct placements removed, {replacements.total()} converted into {len(replacements)} veins')
    for source, count in sorted(Counter(key.split(':')[0] for key in placements).items()):
        print(f'  {source:24} {count:3}')
    if origins:
        vein_origins.print_origins(data['origins'])
