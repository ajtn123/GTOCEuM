# SPDX-License-Identifier: MIT
import unittest

from supply import source_sets
from progression import CORE, bill, resolve


class SupplyTest(unittest.TestCase):
    def test_batch_costs_and_coproducts(self):
        def amount(key, n, chance=10000):
            return dict(choices=[key], quantity=n, chance=chance, maxChance=10000)

        known = dict(ore='environment', tool='external assumption', plate='press', wire='press', box='craft')
        graph = dict(recipes=[dict(path='press'), dict(path='craft', outputs=['box'],
                                                   inputs=[['plate', 'box'], ['plate']])],
                     craftingYields={'craft': 2},
                     requirements={'press': dict(inputs=[amount('ore', 3), amount('tool', 2, 0), amount('tool', 1, 0)],
                                                 outputs=[amount('plate', 2), amount('wire', 1)],
                                                 voltage=8, amperage=2, duration=50, startupEU=17)})
        costs = bill(graph, known, {'box': 5, 'wire': 2})
        self.assertEqual(costs['batches'], {'craft': 3, 'press': 3})
        self.assertEqual(costs['materials']['ore']['quantity'], 9)
        self.assertEqual(costs['materials']['tool']['reserved'], 3)
        self.assertEqual((costs['baseEU'], costs['baseTicks'], costs['peakStartupEU']), (2400, 150, 17))
        self.assertFalse(costs['unverified'])
        graph['requirements']['press']['outputs'][1]['chance'] = 1000
        self.assertEqual(bill(graph, known, {'wire': 1})['unverified']['wire']['quantity'], 1)
        estimate = bill(graph, known, {'wire': 1}, expected=True)
        self.assertEqual(estimate['batches']['press'], 10)
        self.assertEqual(estimate['stochastic'], {'wire': 'press'})
        self.assertEqual(estimate['materials']['tool']['quantity'], 3)
        with self.assertRaises(ValueError):
            bill(graph, known, {'missing': 1})
        with self.assertRaises(ValueError):
            bill(graph, known, {'plate': 0})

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
