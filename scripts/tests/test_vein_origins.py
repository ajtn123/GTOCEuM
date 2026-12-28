# SPDX-License-Identifier: MIT
import json
import re
import unittest
from io import BytesIO
from unittest.mock import patch
from zipfile import ZipFile
from collections import Counter

from audit.vein_origins import equivalents, hosts_by_layer, materials, ore_id, pairs, resolve_tag, targets, verify_gem_tags
from port import mineralogy
from port.common import CORE_JAVA, Outputs
from workspace import ROOT


class VeinOriginsTests(unittest.TestCase):
    def test_pack_material_bindings(self):
        self.assertFalse(any('/ore_vein/' in name for name in Outputs('space').previous))
        keys = []
        for name in ('MagicMaterial', 'MaterialA'):
            text = (CORE_JAVA / f'common/data/material/{name}.java').read_text()
            self.assertNotIn('.ore(', text)
            entries = re.findall(r'oreMaterial\(OreMaterial\.(\w+),', text)
            self.assertEqual(len(entries), 18)
            keys.extend(entries)
        self.assertEqual(len(set(keys)), 36)
        material_b = (CORE_JAVA / 'common/data/material/MaterialB.java').read_text()
        self.assertIn('Fluorite = Minerals.FLUORITE;', material_b)
        self.assertNotIn('material("fluorite"', material_b)
        if mineralogy.JAVA.is_dir():
            text = (mineralogy.JAVA / 'OreMaterial.java').read_text()
            self.assertEqual(re.findall(r'^    ([A-Z0-9_]+)\(', text, re.M), keys)
            self.assertEqual(text.count('.ore('), 36)

    @unittest.skipUnless((ROOT / 'mods/stellaris-far-orbits/src').is_dir(), 'Far Orbits submodule required')
    def test_far_orbits_is_terrain_only(self):
        root = ROOT / 'mods/stellaris-far-orbits/src/main/resources'
        self.assertFalse(list(root.rglob('*_ore.json')))
        # sloped_cheese is a terrain density function.
        self.assertFalse(list(root.rglob('cheese*')))
        for file in root.glob('data/stellaris_far_orbits/worldgen/biome/*.json'):
            self.assertNotIn('_ore"', file.read_text())

    def test_gem_tags_keep_identity_and_grade(self):
        catalog = {'families': {'test:beryl': ['test:aquamarine', 'test:beryl']}, 'groups': {'axinite': []}}

        def check(wrong_grade=False, override=False):
            with ZipFile(BytesIO(), 'w') as jar:
                for grade in ('gems', 'chipped_gems', 'flawed_gems', 'flawless_gems', 'exquisite_gems'):
                    path = f'data/gregtech_mineralogy/tags/item/families/beryl/{grade}.json'
                    source = 'gems' if wrong_grade else grade
                    jar.writestr(path, json.dumps({'values': [
                        {'id': f'#c:{source}/aquamarine', 'required': False},
                        {'id': f'#c:{grade}/beryl', 'required': False}]}))
                if override:
                    jar.writestr('data/c/tags/item/gems/beryl.json', '{"values": ["test:aquamarine"]}')
                return verify_gem_tags(jar, catalog)

        self.assertEqual(check(), 5)
        with self.assertRaisesRegex(ValueError, 'grade'):
            check(wrong_grade=True)
        with self.assertRaisesRegex(ValueError, 'exact gem tags'):
            check(override=True)

    def test_materials_skip_indicators_and_unreachable_rare_targets(self):
        vein = dict(indicators=[{'block': 'other:indicator'}], generator=dict(
            type='gtceu:veined', ore_blocks=[{'block': 'other:normal'}], rare_blocks=[{'block': 'other:rare'}],
            rare_block_chance=0))
        self.assertEqual(materials(vein), {'other:normal'})
        vein['generator']['rare_block_chance'] = 0.1
        self.assertEqual(materials(vein), {'other:normal', 'other:rare'})

    def test_host_aliases_and_alternatives(self):
        tags = {
            'minecraft:stone_ore_replaceables': {'minecraft:stone', 'gtceu:marble', 'other:unregistered'},
            'gregtech_mineralogy:hosts/overworld': {'#minecraft:stone_ore_replaceables'},
            'gregtech_mineralogy:hosts/ancient_world': {'#minecraft:stone_ore_replaceables'},
            'gregtech_mineralogy:hosts/glacio': {'stellaris_far_orbits:glacio_stone', 'minecraft:deepslate'},
            'gregtech_mineralogy:hosts/moon': {'stellaris:moon_stone'},
            'gregtech_mineralogy:hosts/moon_cheese': {'stellaris:moon_stone', 'stellaris:moon_sand'},
        }
        standard = {'minecraft:stone': 'stone', 'gtceu:marble': 'marble', 'minecraft:deepslate': 'deepslate'}
        hosts = hosts_by_layer({'mars': set()}, tags, standard)
        self.assertEqual(hosts['mars'], {'mars_stone'})
        self.assertEqual(hosts['moon'], {'moon_stone'})
        self.assertEqual(hosts['moon_cheese'], {'moon_stone'})
        self.assertEqual(hosts['glacio'], {'glacio_stone', 'deepslate'})
        self.assertEqual(hosts['overworld'], {'stone', 'marble'})
        self.assertEqual(hosts['ancient_world'], hosts['overworld'])
        self.assertEqual(hosts['barnarda_c'], {'stone'})
        self.assertEqual(hosts['alfheim'], {'living_rock'})
        with self.assertRaisesRegex(ValueError, 'host tag'):
            resolve_tag({'a': {'#b'}, 'b': {'#a'}}, 'a')

    def test_host_and_material_identity(self):
        self.assertEqual(ore_id('stone', 'gtceu:coal'), 'gtceu:coal_ore')
        self.assertEqual(ore_id('moon_stone', 'gtceu:gold'), 'gtceu:moon_stone_gold_ore')
        blocks = {'minecraft:gold_ore', 'other:infused_gold_ore', 'far:venus_gold_ore'}
        self.assertEqual(equivalents('gtceu:gold', blocks), ['far:venus_gold_ore', 'minecraft:gold_ore'])


@unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
class MineralogyResourceTests(unittest.TestCase):
    resources = mineralogy.RESOURCES
    space = 'gtoceum/stellaris/data/'

    @classmethod
    def setUpClass(cls):
        cls.data = mineralogy.server_data()
        cls.grid = list((cls.resources / 'veins').rglob('*.json'))

    def test_mineralogy_vein_targets(self):
        self.assertFalse(any('/veins/' in path for path in mineralogy.outputs().previous))
        self.assertEqual(len(self.grid), 157)
        ores, states = set(), set()
        for path in self.grid:
            vein = json.loads(path.read_text())
            ores.update(materials(vein))
            self.assertEqual({mat for host, mat in pairs(vein)}, materials(vein), path)
            for target in targets(vein['generator']):
                if isinstance(target, list):
                    states.update(option['state']['Name'] for option in target)
        self.assertEqual(Counter(mat.split(':')[0] for mat in ores),
                         {'gtceu': 113, 'gtoceum_core': 29, 'gregtech_mineralogy': 210})
        self.assertIn('gregtech_mineralogy:cheese_block', states)
        cheese = json.loads((self.resources / 'veins/moon/cheese.json').read_text())
        self.assertEqual(pairs(cheese), {('moon_stone', 'gregtech_mineralogy:cheese')})
        self.assertEqual([b['weight'] for b in cheese['generator']['blocks']], [4, 1])

    def test_vein_folders_match_dimension_and_draw_pool(self):
        pools = {}
        for path in (self.resources / 'veins').rglob('*.json'):
            vein = json.loads(path.read_text())
            dimension, = vein['dimension_filter']
            self.assertEqual(path.relative_to(self.resources).parts[1],
                             dimension.split(':')[1].removeprefix('the_'), path)
            pool = vein['layer']
            if pool == 'gregtech_mineralogy:moon_cheese':
                pool = 'gtoceum_core:moon'
            self.assertEqual(len(path.relative_to(self.resources / 'veins').parts), 2)
            self.assertEqual(pools.setdefault(pool, path.parent), path.parent, path)
        self.assertEqual(len(pools), 26)
        self.assertEqual(len(set(pools.values())), 18)

    def test_short_vein_ids_and_pack_membership(self):
        names = set()
        counts = Counter()
        for name, source in self.data.items():
            if '/gtceu/ore_vein/' not in name:
                continue
            path = source.relative_to(self.resources / 'veins').as_posix()
            prefix = name.split('/data/')[0] if name.startswith('gtoceum/') else ''
            expected = f'data/gregtech_mineralogy/gtceu/ore_vein/{path}'
            self.assertEqual(name, f'{prefix}/{expected}' if prefix else expected)
            self.assertNotIn(path, names)
            if not prefix:
                vein = json.loads(source.read_text())
                for row in vein['generator'].get('trace', []):
                    if 'without_core' in row:
                        self.assertTrue(row['block'].startswith('gtoceum_core:'), path)
                        self.assertIn(row['without_core'], materials(vein), path)
                        row['block'] = row['without_core']
                self.assertFalse(any(mat.startswith('gtoceum_core:') for mat in materials(vein)),
                                 f'Base deposit requires Core in {path}')
            names.add(path)
            counts[prefix] += 1
        self.assertEqual(len(names), 157)
        self.assertEqual(counts, {'': 67, 'gtoceum/overworld': 2, 'gtoceum/ancient_world': 1,
                                  'gtoceum/alfheim': 7, 'gtoceum/stellaris': 80})
        with self.assertRaisesRegex(ValueError, 'No Mineralogy resource path'):
            mineralogy.packaged_path(self.resources / 'unknown/iron.json')

    def test_rejects_overlapping_resource_paths(self):
        with patch.dict(mineralogy.resource_paths()['paths'], {'reservoirs/.*': 'conflicting_namespace'}):
            with self.assertRaisesRegex(ValueError, 'Conflicting Mineralogy resource paths'):
                mineralogy.packaged_path(self.resources / 'reservoirs/overworld/oil.json')

    def test_vein_labels_use_the_registry_id(self):
        root = self.resources / 'veins'
        ids = {source.relative_to(root).with_suffix('').as_posix() for source in root.rglob('*.json')}
        for locale in ('en_us', 'zh_cn'):
            lang = json.loads((self.resources / f'assets/gregtech_mineralogy/lang/{locale}.json').read_text())
            prefix = 'ore_vein.gregtech_mineralogy.'
            veins = {k[len(prefix):]: v for k, v in lang.items() if k.startswith(prefix)}
            self.assertEqual(veins.keys(), ids)
            self.assertFalse(any(k.startswith('gtceu.jei.ore_vein.') for k in lang))
            self.assertTrue(all(veins.values()))

    def test_stellaris_conversions_and_removals_share_one_pack(self):
        base = self.space + 'gregtech_mineralogy/'
        modifier = self.data[base + 'neoforge/biome_modifier/stellaris.json']
        self.assertEqual(modifier, self.resources / 'replacements/stellaris.json')
        rule = json.loads(modifier.read_text())
        self.assertCountEqual(rule['remove'], ['stellaris:ore_titanium', 'stellaris:moon_desh_ore',
                                               'stellaris:moon_stone_iron_ore', 'stellaris:moon_titanium_ore'])
        ids = ['overworld/titanium', 'moon/native']
        files = [self.data[base + f'gtceu/ore_vein/{name}.json'] for name in ids]
        layers = Counter(json.loads(path.read_text())['layer'] for path in files)
        self.assertEqual(layers, {'gregtech_mineralogy:titanium': 1, 'gregtech_mineralogy:moon': 1})
        lunar = json.loads(files[1].read_text())
        self.assertEqual([p['weight'] for p in lunar['generator']['profiles']], [16, 10, 6])

    def test_combined_planetary_pack(self):
        packs = {key.split('/')[1] for key in self.data if key.startswith('gtoceum/')}
        self.assertEqual(packs, {'overworld', 'alfheim', 'ancient_world', 'stellaris'})
        template = (self.resources / 'pack.mcmeta.template').read_text()
        for pack in packs:
            metadata = json.loads(template.replace('$profile', pack))['pack']
            self.assertEqual(metadata['description'], f'GregTech Mineralogy ({pack})')
        dimensions = Counter(json.loads(path.read_text())['dimension_filter'][0]
                             for key, path in self.data.items()
                             if key.startswith(self.space + 'gregtech_mineralogy/gtceu/ore_vein/'))
        self.assertEqual(dimensions.pop('minecraft:overworld'), 1)
        self.assertEqual(dimensions.pop('stellaris:moon'), 8)
        self.assertEqual(dimensions.pop('stellaris:mars'), 7)
        self.assertEqual(sum(dimensions.values()), 64)
        self.assertTrue(all(key.startswith('stellaris_far_orbits:') for key in dimensions))

    def test_special_deposit_ids(self):
        biome_file = ROOT / ('core/src/main/resources/ae_progression/data/gtoceum_core/'
                             'worldgen/biome/ancient_world_biome.json')
        biome = json.loads(biome_file.read_text())
        for name in ('ancient_certus', 'ancient_sky_stone', 'meteorite', 'solar_surface_tartarite'):
            ancient = name.startswith('ancient_')
            root = ('gtoceum/ancient_world/data/' if ancient else self.space) + 'gregtech_mineralogy/'
            key = 'gregtech_mineralogy:' + name
            if ancient:
                self.assertTrue(any(key in step for step in biome['features']))
            else:
                modifier = self.data[root + f'neoforge/biome_modifier/{name}.json']
                self.assertEqual(json.loads(modifier.read_text())['features'], key)
            placed = self.data[root + f'worldgen/placed_feature/{name}.json']
            self.assertEqual(json.loads(placed.read_text())['feature'], key)
            self.assertIn(root + f'worldgen/configured_feature/{name}.json', self.data)

    def test_lunar_cheese_resources(self):
        for locale in ('en_us', 'zh_cn'):
            lang = json.loads((self.resources / f'assets/gregtech_mineralogy/lang/{locale}.json').read_text())
            self.assertIn('ore_vein.gregtech_mineralogy.moon/cheese', lang)
            self.assertIn('item.gregtech_mineralogy.cheese', lang)
        self.assertFalse(list(self.resources.glob('assets/*/blockstates/*_ore.json')))
        food = self.data[self.space + 'c/tags/item/raw_materials/cheese.json']
        self.assertEqual(json.loads(food.read_text())['values'], ['gregtech_mineralogy:cheese'])
        cheese = self.space + 'gregtech_mineralogy/'
        self.assertIn(cheese + 'loot_table/blocks/cheese_block.json', self.data)
        for name in ('cheese_block', 'cheese_from_block'):
            self.assertIn(cheese + f'recipe/{name}.json', self.data)
