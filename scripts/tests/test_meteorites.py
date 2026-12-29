# SPDX-License-Identifier: MIT
"""Check the same palette files that feed the brazier and Saturn Ring."""
import json
import unittest
from contextlib import redirect_stdout
from io import StringIO
from math import ceil

from audit.activities import flights
from audit.meteorites import grounded_changes, requirements
from audit.vein_origins import ore_id, pairs, specimens
from port import meteorites
from workspace import ROOT


def recipes():
    return {p.stem: json.loads(p.read_text(encoding='utf-8')) for p in meteorites.PALETTES.glob('*.json')}


class MeteoriteTests(unittest.TestCase):
    def test_ring_selector_is_a_distant_surface_drop(self):
        recipe = recipes()['saturn_ring_grunt']
        ring = recipe['survey']
        selector = ring + '_grunt'
        self.assertIn(selector, (recipe['input'], recipe['catalysts']))
        graph = dict(items={'gtoceum_core:saturn_ring_grunt'},
                     drives={'1': dict(fuel='fuel1'), '6': dict(fuel='fuel6')})
        found = {}

        def collect(name, outputs, *inputs):
            if selector in outputs:
                found[name] = inputs

        flights(graph, dict(bodies={ring: 6}), collect)
        self.assertFalse(found)
        graph['items'].add(selector)
        flights(graph, dict(bodies={}), collect)
        self.assertFalse(found)
        flights(graph, dict(bodies={ring: 6}), collect)
        self.assertEqual(found, {'ring_surface': ('visit/' + ring,)})

    def test_default_needs_neither_selector_nor_survey(self):
        default = recipes()['stone']
        self.assertEqual(default['input'], 'minecraft:air')
        self.assertEqual(default['catalysts'], 'ars_nouveau:source_gem')
        self.assertEqual(default['source'], 1)
        self.assertEqual(requirements(default), [['arsmeteorites:ritual_conjure_meteorites'],
                                                  ['ars_nouveau:ritual_brazier'], ['ars_nouveau:source_jar']])

    def test_planetary_mixes_require_a_record_of_the_exact_destination(self):
        count = 0
        for name, recipe in recipes().items():
            worlds = {block.split(':')[0] + ':' + block.split(':')[1].removesuffix('_stone')
                      for block in recipe['meteorites']
                      if block.startswith(('stellaris:', 'stellaris_far_orbits:')) and block.endswith('_stone')}
            if name == 'saturn_ring_grunt':
                worlds = {'stellaris_far_orbits:saturn_ring'}
            if not worlds:
                self.assertNotIn('survey', recipe, name)
                continue
            self.assertEqual({recipe['survey']}, worlds, name)
            needs = requirements(recipe)
            self.assertIn(['visit/' + recipe['survey']], needs)
            self.assertIn(['gtoceum_core:dimension_data'], needs)
            self.assertIn(['ars_nouveau:arcane_pedestal'], needs)
            self.assertIn([recipe['input']], needs)
            self.assertIn([recipe['catalysts']], needs)
            self.assertIn(['arsmeteorites:meteorite_attunement'], needs)
            count += 1
        self.assertEqual(count, 21)

    def test_no_flight_audit_blocks_an_early_robot_arm_and_a_generic_record(self):
        moon = recipes()['ev_robot_arm']
        destination = 'visit/' + moon['survey']
        graph = {'recipes': [], 'research': {},
                 'environment': [key for key, in requirements(moon) if key != destination],
                 'sources': {'fly/' + moon['survey']: {'inputs': [], 'outputs': [destination]}}}
        with redirect_stdout(StringIO()):
            changes = grounded_changes(graph, recipes())
        self.assertIn('minecraft:stone', changes)
        self.assertTrue(set(moon['meteorites']).isdisjoint(changes))
        graph['environment'].append(destination)
        with self.assertRaisesRegex(ValueError, 'Surveyed meteorites available without a flight'):
            grounded_changes(graph, recipes())

    def test_pack_radius_stays_inside_work_budget(self):
        import tomllib
        config = ROOT / 'pack/config/arsmeteorites-ritual.toml'
        settings = tomllib.loads(config.read_text(encoding='utf-8'))['Meteorite Ritual Settings']
        self.assertFalse(settings['enableRecipe'])
        self.assertEqual((settings['baseRadius'], settings['maxRadius']), (4, 32))

    def test_reusable_attunements_cover_each_non_default_selector_once(self):
        # The tools suite also runs in a checkout without submodules.
        obsidian = {'input': 'minecraft:obsidian', 'catalysts': 'ars_nouveau:source_gem'}
        if meteorites.OBSIDIAN.is_file():
            palette = json.loads(meteorites.OBSIDIAN.read_text(encoding='utf-8'))
            self.assertEqual(obsidian, {key: palette[key] for key in obsidian})
        expected = meteorites.attunements([*recipes().values(), obsidian])
        actual = {p.stem: json.loads(p.read_text(encoding='utf-8')) for p in meteorites.ATTUNEMENTS.glob('*.json')}
        self.assertEqual(set(expected), set(actual))
        self.assertEqual(len(actual), 48)
        self.assertNotIn('stone', actual)
        self.assertIn('obsidian', actual)
        signatures = set()
        for name, recipe in actual.items():
            self.assertEqual(recipe, expected[name], name)
            self.assertEqual(recipe['result']['id'], 'arsmeteorites:meteorite_attunement')
            identity = recipe['result']['components']['minecraft:custom_data']['meteorite']
            self.assertEqual(identity, recipe['key']['S'])
            self.assertNotIn(identity, signatures)
            signatures.add(identity)
            needs = requirements({'input': identity, 'catalysts': recipe['key']['C']})
            for material in recipe['key'].values():
                self.assertIn([material], needs, name)
        self.assertEqual(len(signatures), 48)

    @unittest.skipUnless(meteorites.VEINS.is_dir(), 'Mineralogy submodule required')
    def test_only_local_ordinary_industrial_pairs(self):
        blocked = specimens()
        seen = set()
        for name, recipe in recipes().items():
            selector = recipe['input'].split(':')[1]
            geology = meteorites.DEPOSITS.get(selector)
            blocks = {block for block in recipe['meteorites'] if block.endswith('_ore')}
            if not geology:
                self.assertFalse(blocks, name)
                continue
            seen.add(selector)
            allowed = set()
            for bed in geology.veins.split():
                vein = json.loads((meteorites.VEINS / geology.world / f'{bed}.json').read_text(encoding='utf-8'))
                generator = vein['generator']
                self.assertFalse(generator.get('region', {}).get('only'), name)
                bulk = {row['block'] for zone in ('main', 'band') for row in generator.get(zone, [])}
                for host, material in pairs(vein):
                    if material in bulk and material not in blocked:
                        allowed.add(ore_id(host, material))
            self.assertEqual(blocks, allowed, name)
            self.assertEqual(recipe['model'], 3, name)
            self.assertEqual(recipe['layer'], [len(recipe['meteorites']) - 1, 1, 4, 1])
            self.assertEqual(recipe['meteorites'][0], recipe['meteorites'][-1], name)
            self.assertEqual(sum(recipe['weights'][:-1]), 10000, name)
            ore_sites = 256 * sum(recipe['weights'][1:-1]) / 10000
            self.assertEqual(recipe['source'], ceil(ore_sites * geology.source_per_ore / 515), name)
            self.assertGreater(ore_sites, 0)
        self.assertEqual(seen, set(meteorites.DEPOSITS))

    @unittest.skipUnless(meteorites.VEINS.is_dir(), 'Mineralogy submodule required')
    def test_vein_changes_reach_generated_mixes(self):
        excluded = specimens()
        for name, recipe in recipes().items():
            selector = recipe['input'].split(':')[1]
            if selector in meteorites.DEPOSITS:
                expected = meteorites.geology(meteorites.DEPOSITS[selector], excluded)
                self.assertEqual({k: v for k, v in recipe.items() if k not in ('catalysts', 'input')}, expected, name)

    @unittest.skipUnless(meteorites.VEINS.is_dir() and meteorites.ORIGINAL.is_file(), 'GTOCore and Mineralogy required')
    def test_utility_recipes_and_selectors_are_reproducible(self):
        current = recipes()
        self.assertEqual(len(current), 48)
        self.assertEqual({data['input']: data for data in current.values()},
                         meteorites.convert(meteorites.ORIGINAL.read_text(encoding='utf-8')))
