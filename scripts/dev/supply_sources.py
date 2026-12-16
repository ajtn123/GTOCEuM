# SPDX-License-Identifier: MIT
"""Classify the staged supply graph without granting any of the missing inputs."""
import argparse
from collections import Counter, defaultdict
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HOSTS = 'andesite basalt blackstone deepslate diorite endstone granite gravel marble netherrack red_granite red_sand sand tuff'.split()
MATERIALS = """
adamantine_compounds alien_algae bloodstone calorite celestine desh dragonstone elementium
enderium force gaia_core gnome_crystal infused_gold jasper mana_diamond manasteel mithril
nether_ember orichalcum origin_core_crystal ostrum perditio_crystal rare_earth_metal
remnant_spirit_stone salamander_crystal soul_jade_crystal sourcegem star_blood_crystal
starmetal sylph_crystal tartarite thaumium trinium_compound undine_crystal uruium vibranium zircon
""".split()
CATEGORIES = {
    'stone variants': [f'{host}_{material}_ore' for host in HOSTS for material in MATERIALS],
    'magic recipes': """
        fluid/flowing_ciphers fluid/phantomic_electrolyte_buffer fluid/star_vein_catalyst
        colorful_mystical_flower fibrillation_magebloom_carbon_fiber remnant_erosion_catalyst_embryo
        soul_thought_catalyst_core source_energy_catalyst_crystal unstable_gaia_soul""".split(),
    'magic recycling': 'bifrost_perm_lens dreamwood_rod elf_glass_lens livingwood_rod mana_glass_lens shimmerwood_rod'.split(),
    'expert fluid processing': ['fluid/hydrogen_deuterium'],
    'component recipes absent upstream': ['data_crystal_component_mk4', 'data_crystal_component_mk5'],
    'unverified salvage': ['zero_point_module_fragments'],
    'omitted equipment integration': ['bio_cardiomyocyte_cluster'],
    'unported parts processing': ['fluid/chromic_acid_waste'],
    'dynamic controller outputs': ['fluid/flocculation_waste_solution', 'fluid/hot_sodium_potassium',
                                   'fluid/supercritical_sodium_potassium'],
    'converted recipes': ['fluid/isobutylene', 'dicarboxy_biphenyl_dust'] + [
        f'{tier}_energy_{direction}_hatch_16a' for tier in ('lv', 'mv', 'hv') for direction in ('input', 'output')],
    'replaced terrain': ['saturn_ring_stone'],
}


def classify(graph):
    categories = {key: group for group, keys in CATEGORIES.items() for key in keys}
    if len(categories) != sum(map(len, CATEGORIES.values())):
        raise ValueError('An input has more than one classification')
    uses = defaultdict(list)
    roots = set(graph['roots'])
    for edge in graph['recipes']:
        for key in {key for group in edge['inputs'] for key in group} & roots:
            uses[key].append(edge['path'])
    rows = []
    for key in sorted(roots):
        short = key.replace('gtoceum_core:', '')
        if short not in categories or not uses[key]:
            raise ValueError(f'Unclassified or unused external input {key}')
        rows.append(dict(input=key, category=categories[short], consumers=sorted(uses[key])))
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    parser.add_argument('--json', action='store_true')
    args = parser.parse_args()
    profile = hashlib.sha256((ROOT / 'pack/index.toml').read_bytes()).hexdigest()
    directory = ROOT / 'local/pack-runs' / (profile + ('-stellaris-dev' if args.stellaris_dev else ''))
    path = directory / 'gameTestServer/supply-graph.json'
    if not path.exists():
        parser.error('Run dev.ps1 verify-pack for the selected profile first')
    rows = classify(json.loads(path.read_text(encoding='utf-8')))
    if args.json:
        print(json.dumps(rows, indent=2))
    else:
        for group, count in Counter(row['category'] for row in rows).most_common():
            print(f'{count:4}  {group}')
        print(f'{len(rows):4}  total')


if __name__ == '__main__':
    main()
