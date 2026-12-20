# SPDX-License-Identifier: MIT
import unittest

from balance import add_gates, alternatives, exchanges, locked_graph, proposed_removals, without
from survival import solve


def graph():
    return dict(environment=['ore', 'machine'], sources={}, hosts={'press': {'machine': 1}},
                research={'tech': dict(parents=[], work=0, points={})},
                requirements={'press': dict(conditions=['research/tech'], machine='press', voltage=8)},
                recipes=[dict(path='press', inputs=[['ore']], outputs=['plate']),
                         dict(path='bulk', inputs=[['plate']], outputs=['plate'])])


class BalanceTest(unittest.TestCase):
    def test_alternative_cannot_bootstrap_itself(self):
        data = graph()
        _, done = solve(data)
        self.assertEqual(alternatives(data, done), {'tech': {'plate'}})
        self.assertNotIn('plate', solve(locked_graph(data, 'tech'))[0])
        data['recipes'][1]['inputs'] = [['ore']]
        self.assertEqual(solve(locked_graph(data, 'tech'))[0]['plate'], 'bulk')

    def test_trial_does_not_modify_live_graph(self):
        data = graph()
        data['requirements']['press']['conditions'] = []
        data = locked_graph(data, 'tech')
        changed = add_gates(without(data, {'bulk'}), {'press': 'tech'})
        self.assertNotIn('plate', solve(changed)[0])
        self.assertEqual(solve(data)[0]['plate'], 'press')
        self.assertEqual(len(data['recipes']), 2)

    def test_wire_scope_keeps_splitting_and_unrelated_metals(self):
        data = dict(items={'gtceu:x_superconductor_base'}, recipes=[
            dict(path='gtceu:extruder/x', outputs=['gtceu:x_single_wire']),
            dict(path='gtceu:wiremill/copper', outputs=['gtceu:copper_single_wire']),
            dict(path='gtceu:wiremill/bulk', outputs=['gtceu:x_hex_wire']),
            dict(path='gtceu:wiremill/fine', outputs=['gtceu:fine_x_wire']),
            dict(path='gtceu:shapeless/split', outputs=['gtceu:x_single_wire'])])
        self.assertEqual(proposed_removals(data)['wires'], {'gtceu:extruder/x', 'gtceu:wiremill/bulk'})

    def test_round_trip_uses_exact_quantities(self):
        data = dict(requirements={}, craftingYields={'compress': 1, 'split': 9},
                    quantities={'compress': [9]}, recipes=[
                        dict(path='compress', inputs=[['a']], outputs=['b']),
                        dict(path='split', inputs=[['b']], outputs=['a'])])
        self.assertEqual(exchanges(data, {'compress', 'split'}), [])
        data['craftingYields']['split'] = 10
        self.assertEqual(exchanges(data, {'compress', 'split'})[0]['ratio'], '10/9')
        self.assertEqual(exchanges(data, {'compress'}), [])


if __name__ == '__main__':
    unittest.main()
