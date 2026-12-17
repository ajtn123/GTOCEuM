# SPDX-License-Identifier: MIT
import unittest

from supply import source_sets
from progression import CORE, bill, resolve
from survival import unresolved_core


class SupplyTest(unittest.TestCase):
    def test_magic_gaps_group_only_unsatisfied_inputs(self):
        gear = CORE + 'gaiasteel_gear'
        glass = 'fluid/' + CORE + 'elf_glass'
        graph = dict(recipes=[dict(path='blocked', inputs=[[gear], [glass]]),
                              dict(path='alternative', inputs=[[gear, 'minecraft:iron_ingot'], [glass]]),
                              dict(path='complete', inputs=[[gear]])], requirements={})
        groups, gaps = unresolved_core(graph, {'minecraft:iron_ingot': 'source'}, {'complete'})
        self.assertEqual(groups, {'magic': ['alternative', 'blocked']})
        self.assertEqual(gaps, {gear: ['blocked'], glass: ['alternative', 'blocked']})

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

    def test_first_points_are_cumulative_and_repeat_income_is_separate(self):
        graph = dict(environment=['overworld'], recipes=[], requirements={}, sources={
            'survey': dict(inputs=[['overworld']], outputs=[]),
            'early': dict(inputs=[['research/first']], outputs=[]),
            'sample': dict(inputs=[['lab']], outputs=[], voltage=120),
        }, income={'source/survey': {'space': 2}, 'source/early': {'space': 2},
                   'source/sample': {'space': None}}, research={
            'first': dict(parents=[], work=0, points={'space': 2}),
            'second': dict(parents=['first'], work=0, points={'space': 4}),
            'late': dict(parents=['second'], work=0, points={'space': 20}),
        })
        for ceiling, seeds in [(128, []), (32, ['lab'])]:
            known, _ = resolve(graph, ceiling, seeds, external=False)
            self.assertIn('research/second', known)
            self.assertNotIn('research/late', known)
        self.assertIn('research/late', resolve(graph, 128, ['lab'], external=False)[0])

    def test_scans_only_replace_zero_discounted_work(self):
        graph = dict(environment=['discovery/free', 'discovery/paid'], recipes=[], requirements={},
                     income={'source/scan': {}}, research={
                         name: dict(parents=[], work=100, scannedWork=discounted, points={})
                         for name, discounted in [('free', 0), ('paid', 1)]})
        known, _ = resolve(graph, 8, external=False)
        self.assertIn('research/free', known)
        self.assertNotIn('research/paid', known)
        self.assertIn('research/paid', resolve(graph, 8, ['source/computation'], external=False)[0])

    def test_host_and_its_fuel_must_both_be_available(self):
        graph = dict(environment=['steam', 'electric_press'], sources={
            'steam_press': dict(inputs=[['bronze_press'], ['steam']], outputs=['ready_steam']),
            'electric_press': dict(inputs=[['electric_press'], ['power']], outputs=['ready_electric']),
        }, research={}, hosts={}, poweredHosts={'press': {'ready_steam': 1, 'ready_electric': 2}},
            recipes=[dict(path='make', inputs=[], outputs=['plate'])], stations={'make': [['filter']]},
            requirements={'make': dict(machine='press', voltage=30, conditions=[])})
        self.assertNotIn('plate', resolve(graph, 32, ['filter'], external=False)[0])
        self.assertNotIn('plate', resolve(graph, 32, ['power'], external=False)[0])
        for extra in ('bronze_press', 'power'):
            self.assertIn('plate', resolve(graph, 32, ['filter', extra], external=False)[0])
        graph['requirements']['make']['voltage'] = 120
        self.assertNotIn('plate', resolve(graph, 128, ['filter', 'bronze_press'], external=False)[0])

    def test_station_quantities_and_tool_reservations(self):
        graph = dict(recipes=[dict(path='cut', inputs=[['wood'], ['knife']], outputs=['strips', 'bark']),
                             dict(path='assemble', inputs=[['strips'], ['bark']], outputs=['box'])],
                     requirements={}, coproducts={'cut': {'strips': 2, 'bark': 1}},
                     tools={'cut': [1]}, craftingYields={'assemble': 1}, quantities={'assemble': [4, 1]},
                     furnaceTicks={'cut': 150}, assemblerEnergy={'assemble': 40})
        known = dict(wood='source/logs', knife='source/tools', strips='cut', bark='cut', box='assemble')
        costs = bill(graph, known, {'box': 3})
        self.assertEqual(costs['batches'], {'assemble': 3, 'cut': 6})
        self.assertEqual(costs['materials']['knife']['reserved'], 1)
        self.assertEqual(costs['materials']['wood']['quantity'], 6)
        self.assertEqual((costs['furnaceTicks'], costs['crystalAssemblerAE']), (900, 120))

    def test_selector_conflict_after_tag_expansion(self):
        from survival import check_inputs
        bend = dict(inputs=[dict(choices=['gtceu:iron_plate'], quantity=1, chance=10000)], machine='gtceu:bender')
        graph = dict(requirements={'bender/curved': bend, 'gtceu:bender/foil': bend},
                     selectors={'bender/curved': 3, 'gtceu:bender/foil': 1})
        check_inputs(graph)
        graph['selectors']['bender/curved'] = 1
        with self.assertRaisesRegex(ValueError, 'overlapping'):
            check_inputs(graph)
        bend['inputs'][0]['choices'] = []
        with self.assertRaisesRegex(ValueError, 'Empty material'):
            check_inputs(graph)

    def test_unresolved_empty_tag(self):
        self.assertNotIn('output', source_sets({'output': [('machine', [()])]}, set()))
