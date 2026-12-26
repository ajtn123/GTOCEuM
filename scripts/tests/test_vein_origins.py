# SPDX-License-Identifier: MIT
import json
import unittest

from audit.vein_origins import equivalents, hosts_by_layer, materials, ore_id, resolve_tag, targets
from port.common import CORE, Outputs


class VeinOriginsTests(unittest.TestCase):
    def test_core_vein_targets(self):
        # No reference checkout or submodules needed for the committed definitions.
        paths = sorted(path for path in Outputs('space').previous if '/ore_vein/' in path)
        self.assertEqual(len(paths), 114)
        self.assertEqual(len({path.split('/')[-1] for path in paths}), 51)
        ores, states = set(), set()
        for path in paths:
            vein = json.loads((CORE / path).read_text())
            ores.update(materials(vein))
            for target in targets(vein['generator']):
                if isinstance(target, list):
                    states.update(option['state']['Name'] for option in target)
        self.assertEqual(len(ores), 134)
        self.assertEqual(sum(key.startswith('gtceu:') for key in ores), 111)
        self.assertEqual(states, {'stellaris_far_orbits:moon_cheese_ore', 'stellaris_far_orbits:cheese_block'})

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
            'gtoceum_core:moon_ore_replaceables': {'stellaris:moon_stone', 'stellaris:moon_sand'},
        }
        standard = {'minecraft:stone': 'stone', 'gtceu:marble': 'marble', 'minecraft:deepslate': 'deepslate'}
        hosts = hosts_by_layer({'mars': set()}, tags, standard)
        self.assertEqual(hosts['mars'], {'mars_stone'})
        self.assertEqual(hosts['moon'], {'moon_stone'})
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
