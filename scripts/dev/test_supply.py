# SPDX-License-Identifier: MIT
import unittest

from supply import source_sets
from progression import CORE, resolve


class SupplyTest(unittest.TestCase):
    def test_recycling_and_alternatives(self):
        routes = {
            'plate': [('press', [('ingot',)])],
            'ingot': [('recycle', [('plate',)]), ('blast', [('dust', 'ore'), ('gas',)])],
            'dust': [('grind', [('ingot',)])],
            'wire': [('mill', [('rod',)])],
            'rod': [('recycle', [('wire',)])],
        }
        known = source_sets(routes, {'ore', 'gas'})
        self.assertEqual(known['plate'], {'ore', 'gas'})
        self.assertNotIn('wire', known)
        self.assertNotIn('ingot', source_sets(routes, {'ore'}))

    def test_controller_cannot_make_itself(self):
        host = CORE + 'test_host'
        graph = dict(environment=[], research={}, hosts={'press': {host: 2}},
                     requirements={'create': dict(machine='press', voltage=120, conditions=[])},
                     recipes=[dict(path='create', inputs=[], outputs=[host])])
        self.assertNotIn(host, resolve(graph, 128)[0])
        self.assertNotIn('create', resolve(graph, 32, [host])[1])
        self.assertIn('create', resolve(graph, 128, [host])[1])

    def test_fusion_capacity_and_voltage(self):
        machine = 'gtceu:fusion_reactor'
        graph = dict(environment=[], research={}, hosts={machine: {CORE + 'mk4': 9, CORE + 'mk5': 10}},
                     requirements={'fusion': dict(machine=machine, voltage=1000, startupEU=2_100_000_000, conditions=[])},
                     recipes=[dict(path='fusion', inputs=[], outputs=[CORE + 'infinity'])])
        self.assertNotIn('fusion', resolve(graph, 1000, [CORE + 'mk4'])[1])
        self.assertIn('fusion', resolve(graph, 1000, [CORE + 'mk5'])[1])

    def test_first_template_requires_carrier_and_recording(self):
        edge = dict(path='assembly_line/test', inputs=[], outputs=[CORE + 'test'])
        graph = dict(environment=[], recipes=[edge], hosts={'line': {'gtceu:line': -1}},
                     requirements={edge['path']: dict(machine='line', voltage=1, conditions=['research/demo'])},
                     research={'demo': dict(parents=[], work=1, scannedWork=0, samples=['gtceu:sample'], tier=3)})
        seeds = [CORE + 'data_export_machine', CORE + 'neural_matrix']
        for grant in seeds:
            self.assertNotIn(edge['path'], resolve(graph, 1, [grant])[1])
        self.assertNotIn(edge['path'], resolve(graph, 1, seeds, research=False)[1])
        self.assertIn(edge['path'], resolve(graph, 1, seeds)[1])

    def test_unresolved_empty_tag(self):
        self.assertNotIn('output', source_sets({'output': [('machine', [()])]}, set()))
