# SPDX-License-Identifier: MIT
import json
import re
import unittest
from collections import Counter

from audit.vein_origins import equivalents, hosts_by_layer, materials, ore_id, resolve_tag, targets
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
        if mineralogy.JAVA.is_dir():
            text = (mineralogy.JAVA / 'OreMaterial.java').read_text()
            self.assertEqual(re.findall(r'^    ([A-Z0-9_]+)\(', text, re.M), keys)
            self.assertEqual(text.count('.ore('), 36)

    @unittest.skipUnless(mineralogy.PACKS.is_dir(), 'Mineralogy submodule required')
    def test_mineralogy_vein_targets(self):
        paths = sorted(path for path in mineralogy.outputs().previous if '/ore_vein/' in path)
        self.assertEqual(len(paths), 114)
        self.assertEqual(len({path.split('/')[-1] for path in paths}), 51)
        self.assertEqual(Counter(path.split('/gtoceum/')[1].split('/')[0] for path in paths), mineralogy.PROFILES)
        ores, states = set(), set()
        for path in paths:
            vein = json.loads((mineralogy.ADDON / path).read_text())
            ores.update(materials(vein))
            for target in targets(vein['generator']):
                if isinstance(target, list):
                    states.update(option['state']['Name'] for option in target)
        self.assertEqual(len(ores), 135)
        self.assertEqual(sum(key.startswith('gtceu:') for key in ores), 111)
        self.assertIn('gregtech_mineralogy:cheese', ores)
        self.assertEqual(states, {'gregtech_mineralogy:cheese_block'})
        cheese = mineralogy.vein_path('moon_cheese', mineralogy.CHEESE)
        self.assertEqual(json.loads(cheese.read_text()), mineralogy.moon_cheese())

    @unittest.skipUnless(mineralogy.PACKS.is_dir(), 'Mineralogy submodule required')
    def test_far_orbits_uses_gt_materials(self):
        resources = mineralogy.PACKS.parent
        standalone = resources / 'far_orbits_standalone/data/gregtech_mineralogy/gtceu/ore_vein/far_orbits'
        expected = {'glacio': {'coal', 'copper', 'iron', 'lapis'}, 'mercury': {'iron'},
                    'venus': {'coal', 'diamond', 'gold'}}
        expected['glacio_deepslate'] = expected['glacio']
        paths = {path.stem: path for path in standalone.glob('*.json')}
        self.assertEqual(set(paths), {f'{layer}_{ore}_ore' for layer, ores in expected.items() for ore in ores})
        for locale in ('en_us', 'zh_cn'):
            lang = json.loads((resources / f'assets/gregtech_mineralogy/lang/{locale}.json').read_text())
            self.assertTrue(all(f'gtceu.jei.ore_vein.far_orbits/{name}' in lang for name in paths))
        for name, path in paths.items():
            layer, mineral, _ = name.rsplit('_', 2)
            vein = json.loads(path.read_text())
            self.assertEqual(vein['layer'], f'gregtech_mineralogy:{layer}')
            self.assertEqual(vein['dimension_filter'], ['stellaris_far_orbits:' + layer.split('_')[0]])
            self.assertEqual(targets(vein['generator']), [f'gtceu:{mineral}'])
            self.assertTrue(vein['biomes'] and vein['weight'] > 0)
        self.assertFalse(list(resources.glob('assets/*/blockstates/*_ore.json')))
        food = resources / 'far_orbits/data/c/tags/item/raw_materials/cheese.json'
        self.assertEqual(json.loads(food.read_text())['values'], ['gregtech_mineralogy:cheese'])

    @unittest.skipUnless((ROOT / 'mods/stellaris-far-orbits/src').is_dir(), 'Far Orbits submodule required')
    def test_far_orbits_is_terrain_only(self):
        root = ROOT / 'mods/stellaris-far-orbits/src/main/resources'
        self.assertFalse(list(root.rglob('*_ore.json')))
        # sloped_cheese is a terrain density function.
        self.assertFalse(list(root.rglob('cheese*')))
        for file in root.glob('data/stellaris_far_orbits/worldgen/biome/*.json'):
            self.assertNotIn('_ore"', file.read_text())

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
            'gtoceum_core:overworld_ore_replaceables': {'#minecraft:stone_ore_replaceables'},
            'gtoceum_core:ancient_ore_replaceables': {'#minecraft:stone_ore_replaceables'},
            'gtoceum_core:glacio_ore_replaceables': {'stellaris_far_orbits:glacio_stone', 'minecraft:deepslate'},
            'gtoceum_core:moon_ore_replaceables': {'stellaris:moon_stone'},
            'gregtech_mineralogy:moon_cheese_ore_replaceables': {'stellaris:moon_stone', 'stellaris:moon_sand'},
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
