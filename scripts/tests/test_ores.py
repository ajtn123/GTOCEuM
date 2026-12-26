# SPDX-License-Identifier: MIT
import json
import unittest

from audit.activities import mines, nether_and_end
from audit.ores import VANILLA, active_path, inventory
from port import mineralogy


def ore(block):
    target = {'predicate_type': 'tag_match', 'tag': 'stone_ore_replaceables'}
    return {'type': 'minecraft:ore', 'config': {'targets': [{'target': target, 'state': {'Name': block}}]}}


def rule(**options):
    return 'data/example/neoforge/biome_modifier/deposits.json', {'type': 'gregtech_mineralogy:ore_placements', **options}


class OreTests(unittest.TestCase):
    def test_native_mining_uses_exported_tool_and_dimension(self):
        routes = {}

        def source(name, outputs, *inputs):
            routes[name] = (set(outputs), inputs)

        def vanilla(name, names, *inputs):
            source(name, ['minecraft:' + key for key in names.split()], *inputs)

        pick = 'minecraft:diamond_pickaxe'
        crystal = 'world_of_silence:resonant_quarz'
        debris = 'minecraft:ancient_debris'
        drops = {'world_of_silence:otherside': {pick: [crystal]}, 'minecraft:the_nether': {pick: [debris]}}
        nether_and_end(source, vanilla, drops)
        mines(dict(ores={}, fluids={}, nativeOreDrops=drops), source)
        for level, loot in drops.items():
            expected = loot[pick][0]
            self.assertEqual([inputs for items, inputs in routes.values() if expected in items],
                             [('visit/' + level, pick)])
        self.assertIn('visit/world_of_silence:otherside', routes['otherside'][0])
        routes.clear()
        nether_and_end(source, vanilla, {})
        self.assertIn(debris, routes['ancient_debris'][0])
        self.assertIn(crystal, routes['otherside'][0])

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
        removal = rule(remove=['other:caves/extra'], **{'neoforge:conditions': [VANILLA]})
        self.assertEqual(list(inventory([removal, *entries])['placements']), ['other:caves/extra'])
        with self.assertRaisesRegex(ValueError, 'Two ore rules'):
            inventory([removal, *entries, removal])

    def test_native_drop_is_preserved(self):
        source = 'other:quartz'
        feature = 'other:quartz_config'
        replacement = 'gregtech_mineralogy:moon/minerals/quartz'
        height = {'type': 'minecraft:uniform', 'min_inclusive': {'above_bottom': 8}, 'max_inclusive': {'below_top': 8}}
        placed = {'feature': feature, 'placement': [{'count': 6}, {'height': height}]}
        entries = [
            ('data/other/worldgen/placed_feature/quartz.json', placed),
            ('data/other/worldgen/configured_feature/quartz_config.json', ore('other:quartz_ore')),
            rule(remove=[source]),
        ]
        with self.assertRaisesRegex(ValueError, 'needs a replacement'):
            inventory(entries)
        host = {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:stone_ore_replaceables'}
        state = {'target': host, 'state': {'Name': 'other:quartz_ore'}}
        layer = {'targets': [[state]]}
        target = dict(generator={'type': 'gtceu:layer', 'layer_patterns': [[layer]]}, weight=6,
                      cluster_size=12, density=0.3, discard_chance_on_air_exposure=0,
                      layer='gregtech_mineralogy:moon', biomes='#other:moon', dimension_filter=['other:moon'],
                      height_range={'height': height})
        entries.append(('data/gregtech_mineralogy/gtceu/ore_vein/moon/minerals/quartz.json', target))
        self.assertEqual(inventory(entries)['placements'][source]['replacement'], replacement)
        second = 'data/gregtech_mineralogy/gtceu/ore_vein/moon/minerals/quartz_deep.json'
        with self.assertRaisesRegex(ValueError, 'Ambiguous replacement'):
            inventory([*entries, (second, target)])
        with self.assertRaisesRegex(ValueError, 'Unreferenced Mineralogy veins'):
            inventory([*entries, (second, {**target, 'height_range': {'height': {}}})])
        for key, value, error in [
            ('neoforge:conditions', [{'type': 'neoforge:mod_loaded', 'modid': 'other'}], 'must load together'),
            ('discard_chance_on_air_exposure', 1, 'height or air exposure'),
            ('weight', 1, 'original count'),
            ('height_range', {'height': {}}, 'height or air exposure'),
        ]:
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, error):
                inventory([*entries[:-1], (entries[-1][0], {**target, key: value})])
        host['tag'] = 'other:wrong'
        with self.assertRaisesRegex(ValueError, 'must preserve'):
            inventory(entries)

    def test_stale_rules_and_duplicate_veins(self):
        with self.assertRaisesRegex(ValueError, 'no matching ore placement'):
            inventory([rule(remove=['missing:ore'])])
        entry = 'data/gtceu/gtceu/ore_vein/coal.json', {}
        with self.assertRaisesRegex(ValueError, 'Two definitions for vein gtceu:coal'):
            inventory([entry, entry])
        with self.assertRaisesRegex(ValueError, 'Unexpected Mineralogy placed feature'):
            inventory([('data/gregtech_mineralogy/worldgen/placed_feature/other/quartz.json', {})])

    def test_pack_selection(self):
        name = 'data/gregtech_mineralogy/gtceu/ore_vein/moon/minerals/cheese.json'
        for prefix in ('gtoceum/stellaris/', 'gtoceum/overworld/', 'gtoceum/ancient_world/', 'gtoceum/alfheim/'):
            self.assertEqual(active_path(prefix + name), name)
        for prefix in ('default_ore_veins/', 'gtoceum/unknown/', 'gtoceum/moon_cheese/',
                       'gtoceum/stellaris_far_orbits/', 'far_orbits/'):
            self.assertEqual(active_path(prefix + name), prefix + name)

    @unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
    def test_crystal_dikes(self):
        path = mineralogy.RESOURCES / 'veins/overworld/crystals'
        self.assertEqual({file.stem for file in path.glob('*.json')}, {'earth_wind', 'water_fire'})
        for file in path.glob('*.json'):
            vein = json.loads(file.read_text())
            self.assertEqual(vein['dimension_filter'], ['minecraft:overworld'])
            self.assertEqual(vein['layer'], 'gtoceum_core:overworld')
            self.assertEqual(vein['weight'], 20)
            generator = vein['generator']
            self.assertEqual(generator['type'], 'gregtech_mineralogy:dike')
            self.assertEqual((generator['min_y'], generator['max_y']), (-60, 20))
            self.assertEqual(len(vein['indicators']), 1)
