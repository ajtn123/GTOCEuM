# SPDX-License-Identifier: MIT
"""Check direct ore placements and list the full pack's vein definitions without loading a world."""
import json
import os
import re
import tomllib
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

from build import jar
from pack import staging
from workspace import CORE, MODS, PACK

ADDON = 'gregtech_mineralogy'
RESOURCES = CORE / 'src/main/resources'
RESOURCE = re.compile(r'data/([^/]+)/(worldgen/configured_feature|worldgen/placed_feature|'
                      r'neoforge/biome_modifier|gtceu/ore_vein)/(.+)\.json')


def archives():
    """Read the same server-side mods as staging, with the forks in place of their published pins."""
    version = tomllib.loads((PACK / 'pack.toml').read_text())['versions']['minecraft']
    gradle = Path(os.environ.get('GRADLE_USER_HOME', Path.home() / '.gradle'))
    yield gradle / f'caches/neoformruntime/artifacts/minecraft_{version}_client.jar'
    replaced = {mod.replaces for mod in MODS if mod.side}
    for pin in staging.read_pins(staging.read_index()):
        if pin.folder == 'mods' and pin.side != 'client' and pin.metafile not in replaced:
            yield staging.CACHE / pin.hash
    for mod in MODS:
        if mod.side in ('both', 'server'):
            yield jar(mod)


def resources():
    for path in archives():
        if not path.is_file():
            raise ValueError(f'Missing cached input {path}. Build the local mods and stage the pack first.')
        with ZipFile(path) as archive:
            for name in archive.namelist():
                if RESOURCE.fullmatch(name):
                    yield name, json.loads(archive.read(name))
    # Include core's optional data packs even when the last dev run used the smaller profile.
    for folder in [RESOURCES / 'data', *RESOURCES.glob('*/data'), *RESOURCES.glob('*/*/data')]:
        for kind in ('worldgen/configured_feature', 'worldgen/placed_feature', 'neoforge/biome_modifier', 'gtceu/ore_vein'):
            for path in folder.glob(f'*/{kind}/**/*.json'):
                yield path.relative_to(folder.parent).as_posix(), json.loads(path.read_text())


def outputs(configuration):
    if configuration.get('type') not in ('minecraft:ore', 'minecraft:scattered_ore'):
        return []
    states = {target['state']['Name'] for target in configuration['config']['targets']}
    return sorted(state for state in states if state.endswith('_ore') or state == 'minecraft:ancient_debris')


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
            placed[key] = data
        elif data.get('type') == f'{ADDON}:ore_placements':
            for source in [*data.get('remove', []), *data.get('replacements', {})]:
                if source in rules:
                    raise ValueError(f'Two ore rules for {source}')
                rules[source] = data

    deposits = {}
    for key, data in placed.items():
        if key.startswith(f'{ADDON}:'):
            continue
        feature = data['feature']
        blocks = outputs(configured.get(feature, {}) if isinstance(feature, str) else feature)
        if not blocks:
            continue
        if key not in rules:
            raise ValueError(f'Unmanaged ore placement {key} produces {blocks}')
        rule = rules[key]
        replacement = rule.get('replacements', {}).get(key)
        if isinstance(feature, str) and feature.startswith('minecraft:') and not rule.get('follow_vanilla_config'):
            raise ValueError(f'{key} must honor the GregTech vanilla ore setting')
        if replacement is not None:
            target = placed.get(replacement, {})
            expected = [{'type': f'{ADDON}:ore_distribution', 'source': key}]
            if (not replacement.startswith(f'{ADDON}:') or target.get('feature') != feature or
                    target.get('placement') != expected):
                raise ValueError(f'{replacement} must preserve the configured feature and distribution of {key}')
            if target.get('neoforge:conditions') != rule.get('neoforge:conditions'):
                raise ValueError(f'{replacement} and its biome modifier must load together')
        elif (not key.startswith('stellaris_far_orbits:') and
              not all(block.startswith('minecraft:') and block.endswith('_ore') for block in blocks)):
            raise ValueError(f'{key} needs a replacement to preserve {blocks}')
        deposits[key] = dict(blocks=blocks, feature=feature, replacement=replacement)
    if stale := rules.keys() - deposits.keys():
        raise ValueError(f'Ore rules with no matching ore placement: {sorted(stale)}')
    targets = {entry['replacement'] for entry in deposits.values() if entry['replacement']}
    if unused := {name for name in placed if name.startswith(f'{ADDON}:')} - targets:
        raise ValueError(f'Unreferenced Mineralogy placements: {sorted(unused)}')
    return dict(veins=veins, placements=deposits)


def audit_ores(as_json=False):
    data = inventory(resources())
    veins, placements = data['veins'], data['placements']
    if as_json:
        print(json.dumps(data, indent=2, sort_keys=True))
        return
    layers = Counter(vein['layer'] for vein in veins.values())
    dimensions = {dim for vein in veins.values() for dim in vein['dimension_filter']}
    print(f'{len(veins)} veins in {len(layers)} layers across {len(dimensions)} dimensions')
    replacements = sum(row['replacement'] is not None for row in placements.values())
    print(f'{len(placements)} direct ore placements, {replacements} replaced and {len(placements) - replacements} removed')
    for source, count in sorted(Counter(key.split(':')[0] for key in placements).items()):
        print(f'  {source:24} {count:3}')
