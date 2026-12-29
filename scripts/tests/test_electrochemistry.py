# SPDX-License-Identifier: MIT
import unittest

from audit.electrochemistry import CHARGE, CHEM, DISCHARGE, HATCHES, PLATING, ROTOR, check_cells, electrochemistry
from audit.factory import Factory, route
from audit.graph import GT, bill, resolve, without_recipes

GRADE = CHEM + 'graphene_ion_membrane'
DYNAMO = GT + 'hv_energy_output_hatch'


def amount(key, count=1, consumed=True):
    return dict(choices=[key], quantity=count, chance=int(consumed), maxChance=1)


def job(machine, inputs, outputs, voltage=8):
    return dict(machine=machine, inputs=inputs, outputs=outputs, voltage=voltage, amperage=1, duration=20,
                startupEU=0, conditions=[])


def fixture(machine=PLATING):
    left = job(machine, [amount('plate')], [amount('workpiece')])
    right = job(machine, [amount('counter')], [amount('waste')])
    side = dict(left, inputs=[amount('plate', 3), amount('foil', 2, False)])
    opposite = dict(right, inputs=[amount('counter', 4)])
    batch = job(machine, [], [amount('workpiece'), amount('waste', 2), amount('salt')], voltage=100)
    live = dict(uses={GRADE: 2}, jobs=[side, opposite, batch], rotors={}, discharge={}, pairs=[
        dict(left='a', right='b', batches=[dict(membrane=GRADE, left=0, right=1, combined=2)])])
    supplies = ['plate', 'counter', 'foil', 'selector', 'cell', GRADE, HATCHES[0]]
    graph = dict(items={*supplies, 'workpiece', 'waste', 'salt'}, environment=['world'], research={},
                 hosts={machine: {'cell': -1}}, stations={'b': [['selector']]}, requirements={'a': left, 'b': right},
                 recipes=[dict(path='a', inputs=[['plate']], outputs=['workpiece']),
                          dict(path='b', inputs=[['counter']], outputs=['waste'])],
                 craftingYields={}, handTools=set(), sources={'gather': dict(inputs=[['world']], outputs=supplies)})
    return graph, live


class ElectrodeTest(unittest.TestCase):
    def test_only_a_paid_pair_releases_outputs_and_completes_both_registrations(self):
        graph, data = fixture()
        electrochemistry(graph, data)
        supplies = graph['sources']['gather']['outputs']
        for absent in tuple(supplies):
            with self.subTest(absent=absent):
                supplies.remove(absent)
                known, done = resolve(graph, 128, external=False)
                self.assertTrue({'a', 'b'}.isdisjoint(done))
                self.assertTrue({'workpiece', 'salt', 'waste'}.isdisjoint(known))
                supplies.append(absent)
        self.assertNotIn('workpiece', resolve(graph, 99, external=False)[0])
        self.assertNotIn('workpiece', resolve(without_recipes(graph, {'b'}), 128, external=False)[0])
        supplies.remove(HATCHES[0])
        supplies.append(HATCHES[1])
        witnesses = {}
        known, done = resolve(graph, 100, external=False, witnesses=witnesses)
        self.assertTrue({'a', 'b'} <= done)
        self.assertEqual(witnesses['b'], witnesses[known['workpiece']])
        self.assertIn('selector', witnesses['a'])
        self.assertEqual(known['workpiece'], known['salt'])
        self.assertEqual(known['salt'], known['waste'])

    def test_unmatched_electrode_cannot_fall_out_of_the_audit_with_its_half_recipe(self):
        graph, data = fixture()
        graph['requirements']['orphan'] = graph['requirements']['b']
        graph['recipes'].append(dict(path='orphan', inputs=[['counter']], outputs=['waste']))
        electrochemistry(graph, data)
        known, done = resolve(graph, 128, external=False)
        self.assertIn('waste', known)
        with self.assertRaisesRegex(ValueError, 'orphan'):
            check_cells(graph, done)

    def test_scaled_bank_costs_and_serial_wear_are_paid_once_per_joint_run(self):
        graph, data = fixture()
        electrochemistry(graph, data)
        plan = route(graph, 'MV')
        costs = bill(graph, plan[0], dict(workpiece=5, waste=10, salt=4))
        self.assertEqual(costs['baseEU'], 5 * 100 * 20)
        self.assertEqual({key: row['quantity'] for key, row in costs['materials'].items()},
                         {'plate': 15, 'counter': 20, 'foil': 2, GRADE: 3})
        self.assertEqual(costs['materials']['foil']['reserved'], 2)
        factory = Factory(graph)
        for target, installs in [(1, 1), (2, 0), (3, 1)]:
            actions = factory.stage('cell', plan, dict(workpiece=target))
            self.assertEqual(sum(used[GRADE] for _, _, used, *_ in actions), installs)
            self.assertEqual(factory.reserved[HATCHES[0]], 1)
            self.assertEqual(factory.stock['waste'], target * 2)

    def test_a_generic_rotor_cannot_pay_for_a_component_matched_base(self):
        graph, data = fixture()
        machine = GT + 'assembler'
        maker = GT + 'assembler/steel'
        graph['items'].update([ROTOR, 'blade'])
        graph['hosts'][machine] = {'cell': -1}
        graph['requirements'][maker] = job(machine, [amount('blade', 8)], [amount(ROTOR)])
        graph['recipes'].append(dict(path=maker, inputs=[['blade']], outputs=[ROTOR]))
        graph['sources']['gather']['outputs'].append(ROTOR)
        data['rotors']['a'] = [maker]
        data['jobs'][0]['inputs'][0] = amount(ROTOR, 2)
        electrochemistry(graph, data)
        self.assertNotIn('workpiece', resolve(graph, 128, external=False)[0])
        graph['sources']['gather']['outputs'].append('blade')
        known, _ = resolve(graph, 128, external=False)
        costs = bill(graph, known, dict(workpiece=1))
        self.assertEqual(costs['materials']['blade']['quantity'], 16)
        self.assertNotIn(ROTOR, costs['materials'])

    def test_flow_discharge_has_its_own_membrane_and_output_rating(self):
        graph, data = fixture(CHARGE)
        boosted = GT + 'mv_energy_output_hatch_4a'
        graph['items'].update([DYNAMO, boosted, 'released'])
        graph['hosts'][DISCHARGE] = {'cell': -1}
        graph['requirements']['release'] = job(DISCHARGE, [amount('workpiece')], [amount('released')], 0)
        graph['recipes'].append(dict(path='release', inputs=[['workpiece']], outputs=['released']))
        data['discharge']['release'] = 256
        electrochemistry(graph, data)
        self.assertNotIn('release', resolve(graph, 512, external=False)[1])
        graph['sources']['gather']['outputs'].append(DYNAMO)
        self.assertNotIn('release', resolve(graph, 255, external=False)[1])
        known, done = resolve(graph, 512, external=False)
        self.assertTrue({'a', 'b', 'release'} <= done)
        self.assertEqual(check_cells(graph, done), dict(registrations=3, pairs=1, membraneVariants=1))
        costs = bill(graph, known, dict(released=2))
        self.assertEqual(costs['baseEU'], 2 * 100 * 20)
        self.assertEqual(costs['materials'][GRADE]['quantity'], 2)
        graph['sources']['gather']['outputs'].append(boosted)
        self.assertIn('release', resolve(graph, 128, external=False)[1])

    def test_pre_export_graph_cannot_silently_use_half_jobs(self):
        with self.assertRaisesRegex(ValueError, 'verify-pack'):
            electrochemistry(fixture()[0], None)
