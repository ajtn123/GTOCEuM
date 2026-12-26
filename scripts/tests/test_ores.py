# SPDX-License-Identifier: MIT
import json
import unittest

from audit.ores import RESOURCES, inventory


def ore(block):
    return {'type': 'minecraft:ore', 'config': {'targets': [{'state': {'Name': block}}]}}


def rule(**options):
    return 'data/example/neoforge/biome_modifier/deposits.json', {'type': 'gregtech_mineralogy:ore_placements', **options}


class OreTests(unittest.TestCase):
    def test_cross_namespace_and_ordinary_rocks(self):
        entries = [
            ('data/other/worldgen/placed_feature/caves/extra.json', {'feature': 'minecraft:ore_coal'}),
            ('data/minecraft/worldgen/configured_feature/ore_coal.json', ore('minecraft:coal_ore')),
            ('data/minecraft/worldgen/placed_feature/ore_granite.json', {'feature': ore('minecraft:granite')}),
        ]
        with self.assertRaisesRegex(ValueError, 'Unmanaged ore placement other:caves/extra'):
            inventory(entries)
        with self.assertRaisesRegex(ValueError, 'vanilla ore setting'):
            inventory([*entries, rule(remove=['other:caves/extra'])])
        removal = rule(remove=['other:caves/extra'], follow_vanilla_config=True)
        self.assertEqual(list(inventory([removal, *entries])['placements']), ['other:caves/extra'])
        with self.assertRaisesRegex(ValueError, 'Two ore rules'):
            inventory([removal, *entries, removal])

    def test_native_drop_is_preserved(self):
        source = 'other:quartz'
        feature = 'other:quartz_config'
        replacement = 'gregtech_mineralogy:other/quartz'
        entries = [
            ('data/other/worldgen/placed_feature/quartz.json', {'feature': feature}),
            ('data/other/worldgen/configured_feature/quartz_config.json', ore('other:quartz_ore')),
        ]
        with self.assertRaisesRegex(ValueError, 'needs a replacement'):
            inventory([*entries, rule(remove=[source])])
        entries.append(rule(replacements={source: replacement}))
        with self.assertRaisesRegex(ValueError, 'must preserve'):
            inventory(entries)
        target = {'feature': feature, 'placement': [{'type': 'gregtech_mineralogy:ore_distribution', 'source': source}]}
        entries.append(('data/gregtech_mineralogy/worldgen/placed_feature/other/quartz.json', target))
        self.assertEqual(inventory(entries)['placements'][source]['replacement'], replacement)
        target['neoforge:conditions'] = [{'type': 'neoforge:mod_loaded', 'modid': 'other'}]
        with self.assertRaisesRegex(ValueError, 'must load together'):
            inventory(entries)

    def test_stale_rules_and_duplicate_veins(self):
        with self.assertRaisesRegex(ValueError, 'no matching ore placement'):
            inventory([rule(remove=['missing:ore'])])
        entry = 'data/gtceu/gtceu/ore_vein/coal.json', {}
        with self.assertRaisesRegex(ValueError, 'Two definitions for vein gtceu:coal'):
            inventory([entry, entry])

    def test_crystal_dikes(self):
        path = RESOURCES / 'data/gtoceum_core/gtceu/ore_vein/overworld'
        self.assertEqual({file.stem for file in path.glob('*.json')},
                         {'crystal_vein_earth_wind', 'crystal_vein_water_fire'})
        for file in path.glob('*.json'):
            vein = json.loads(file.read_text())
            self.assertEqual(vein['dimension_filter'], ['minecraft:overworld'])
            self.assertEqual(vein['layer'], 'gtoceum_core:overworld')
            self.assertEqual(vein['weight'], 20)
            generator = vein['generator']
            self.assertEqual(generator['type'], 'gregtech_mineralogy:dike')
            self.assertEqual((generator['min_y'], generator['max_y']), (-60, 20))
            self.assertEqual(len(vein['indicators']), 1)
