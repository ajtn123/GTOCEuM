# SPDX-License-Identifier: MIT
import json
import unittest

from audit.activities import mines, nether_and_end
from audit.ores import VANILLA, active_path, inventory, native_conversions
from port import mineralogy


def ore(block):
    target = {'predicate_type': 'tag_match', 'tag': 'stone_ore_replaceables'}
    return {'type': 'minecraft:ore', 'config': {'targets': [{'target': target, 'state': {'Name': block}}]}}


def rule(**options):
    return 'data/example/neoforge/biome_modifier/deposits.json', {'type': 'gregtech_mineralogy:ore_placements', **options}


def height(top):
    return {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': 0}, 'max_inclusive': {'absolute': top}}


def states(block):
    host = {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:stone_ore_replaceables'}
    return [{'target': host, 'state': {'Name': block}}]


def grouped_entries(generator, *sources):
    """Multiple native placements feed a single vein. Each source makes two attempts."""
    entries = [rule(remove=[f'other:{name}' for name, _, _ in sources])]
    for name, block, top in sources:
        placed = {'feature': ore(block), 'placement': [{'count': 2}, {'height': height(top)}]}
        entries.append((f'data/other/worldgen/placed_feature/{name}.json', placed))
    vein = dict(generator=generator, weight=2 * len(sources), density=0.4, discard_chance_on_air_exposure=0,
                cluster_size={'type': 'minecraft:uniform', 'min_inclusive': 18, 'max_inclusive': 26},
                layer='gregtech_mineralogy:sculkstone', biomes='#other:all', dimension_filter=['other:world'],
                height_range={'height': height(max(top for _, _, top in sources))})
    entries.append(('data/gregtech_mineralogy/gtceu/ore_vein/otherside/group.json', vein))
    return entries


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
        replacement = 'gregtech_mineralogy:moon/quartz'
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
        entries.append(('data/gregtech_mineralogy/gtceu/ore_vein/moon/quartz.json', target))
        self.assertEqual(inventory(entries)['placements'][source]['replacement'], replacement)
        second = 'data/gregtech_mineralogy/gtceu/ore_vein/moon/quartz_deep.json'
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

    def test_seam_profiles_preserve_separate_placements_of_the_same_block(self):
        def profile(top):
            return dict(weight=2, size=12, density=0.3, height_range={'height': height(top)},
                        layer_patterns=[[{'targets': [states('other:quartz_ore')]}]])

        profiles = [profile(10), profile(30)]
        generator = {'type': 'gregtech_mineralogy:seam', 'profiles': profiles}
        entries = grouped_entries(generator, ('deep', 'other:quartz_ore', 10), ('broad', 'other:quartz_ore', 30))
        placements = inventory(entries)['placements']
        self.assertEqual({key: row['replacement'] for key, row in placements.items()},
                         dict.fromkeys(('other:deep', 'other:broad'), 'gregtech_mineralogy:otherside/group'))
        with self.assertRaisesRegex(ValueError, 'Ambiguous replacement for other:duplicate'):
            inventory([*entries, rule(remove=['other:duplicate']),
                       ('data/other/worldgen/placed_feature/duplicate.json', entries[1][1])])
        profiles[1] = profile(10)
        with self.assertRaisesRegex(ValueError, 'Ambiguous replacement'):
            inventory(entries)
        profiles[1] = profile(30)
        profiles[1]['weight'] = 1
        with self.assertRaisesRegex(ValueError, 'combined weight'):
            inventory(entries)
        profiles[0]['weight'] = 3
        with self.assertRaisesRegex(ValueError, 'original count'):
            inventory(entries)
        profiles[:] = [profile(10), profile(30)]
        profiles[1]['density'] = 0
        with self.assertRaisesRegex(ValueError, 'empty seam profile'):
            inventory(entries)

    def test_deposit_checks_each_native_height_and_skips_specimens(self):
        def target(block, top):
            return dict(block=states(block), min_y=0, max_y=top, weight=30)

        generator = {'type': 'gregtech_mineralogy:deposit',
                     'main': [target('other:diamond_ore', 64)],
                     'band': [target('other:lapis_ore', 60)],
                     'trace': [target('other:quartz_ore', 40), {'block': 'gregtech_mineralogy:onyx', 'weight': 10}]}
        entries = grouped_entries(generator, ('diamond', 'other:diamond_ore', 64),
                                  ('lapis', 'other:lapis_ore', 60), ('quartz', 'other:quartz_ore', 40))
        self.assertEqual([row['replacement'] for row in inventory(entries)['placements'].values()],
                         ['gregtech_mineralogy:otherside/group'] * 3)
        band = generator['band'][0]
        for key, value, message in [('max_y', 64, 'height or air exposure'), ('min_y', 1, 'height or air exposure'),
                                    ('weight', 0, 'empty native height band')]:
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, message):
                generator['band'] = [{**band, key: value}]
                inventory(entries)
        generator['band'] = [band]
        generator['trace'].append(target('other:unused_ore', 32))
        with self.assertRaisesRegex(ValueError, 'Unreferenced Mineralogy'):
            inventory(entries)
        generator['trace'].pop()
        band['block'][0]['target']['tag'] = 'other:wrong'
        with self.assertRaisesRegex(ValueError, 'original hosts'):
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
        name = 'data/gregtech_mineralogy/gtceu/ore_vein/moon/cheese.json'
        for prefix in ('gtoceum/stellaris/', 'gtoceum/overworld/', 'gtoceum/ancient_world/', 'gtoceum/alfheim/'):
            self.assertEqual(active_path(prefix + name), name)
        for prefix in ('default_ore_veins/', 'gtoceum/unknown/', 'gtoceum/moon_cheese/',
                       'gtoceum/stellaris_far_orbits/', 'far_orbits/'):
            self.assertEqual(active_path(prefix + name), prefix + name)

    @unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
    def test_crystal_dikes(self):
        path = mineralogy.RESOURCES / 'veins/overworld'
        for name in ('earth', 'water'):
            vein = json.loads((path / f'{name}.json').read_text())
            self.assertEqual(vein['dimension_filter'], ['minecraft:overworld'])
            self.assertEqual(vein['layer'], 'gtoceum_core:overworld')
            self.assertEqual(vein['weight'], 20)
            generator = vein['generator']
            self.assertEqual(generator['type'], 'gregtech_mineralogy:dike')
            self.assertEqual((generator['min_y'], generator['max_y']), (-60, 20))
            self.assertEqual(len(vein['indicators']), 1)

    @unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
    def test_native_catalog(self):
        root = mineralogy.RESOURCES / 'veins'
        veins = {path.relative_to(root).with_suffix('').as_posix(): json.loads(path.read_text())
                 for path in root.rglob('*.json')}
        conversions = native_conversions(veins)
        targets = [target for group in conversions.values() for target in group]
        self.assertEqual(len(targets), 28)
        self.assertEqual(len({target.vein for target in targets}), 18)
        self.assertCountEqual([target.vein for target in conversions[('minecraft:ancient_debris',)]],
                              ['nether/debris', 'nether/debris', 'otherside/debris'])
        self.assertEqual(sum(target.vein == 'moon/native' for target in targets), 3)
        self.assertEqual(sum(target.vein == 'otherside/boundary' for target in targets), 4)
