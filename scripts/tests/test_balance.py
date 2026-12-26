# SPDX-License-Identifier: MIT
import unittest

from audit.balance import alternatives, check_snow, exchanges
from audit.graph import without_recipes, without_research
from audit.survival import direct_wire_jobs, solve


def graph():
    return dict(environment=['ore', 'machine'], sources={}, hosts={'press': {'machine': 1}},
                research={'tech': dict(parents=[], work=0, points={})},
                requirements={'press': dict(conditions=['research/tech'], machine='press', voltage=8)},
                recipes=[dict(path='press', inputs=[['ore']], outputs=['plate']),
                         dict(path='bulk', inputs=[['plate']], outputs=['plate'])])


class BalanceTest(unittest.TestCase):
    def test_snow_layers_cannot_replace_blocks(self):
        data = dict(requirements={path: dict(inputs=[dict(choices=['minecraft:snow_block'], quantity=1, chance=1)])
                                 for path in ('gtceu:extractor/snow_block_extraction', 'gtceu:compressor/ice_from_snow')})
        check_snow(data)
        for recipe in data['requirements'].values():
            choices = recipe['inputs'][0]['choices']
            choices.append('minecraft:snow')
            with self.assertRaises(ValueError):
                check_snow(data)
            choices.pop()

    def test_alternative_cannot_bootstrap_itself(self):
        data = graph()
        _, done = solve(data)
        self.assertEqual(alternatives(data, done), {'tech': {'plate'}})
        self.assertNotIn('plate', solve(without_research(data, 'tech'))[0])
        data['recipes'][1]['inputs'] = [['ore']]
        self.assertEqual(solve(without_research(data, 'tech'))[0]['plate'], 'bulk')

    def test_trial_does_not_modify_live_graph(self):
        data = graph()
        changed = without_research(without_recipes(data, {'bulk'}), 'tech')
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
        self.assertEqual(direct_wire_jobs(data), {'gtceu:extruder/x', 'gtceu:wiremill/bulk'})

    def test_round_trip_uses_exact_quantities(self):
        data = dict(requirements={}, craftingYields={'compress': 1, 'split': 9},
                    quantities={'compress': [9]}, recipes=[
                        dict(path='compress', inputs=[['a']], outputs=['b']),
                        dict(path='split', inputs=[['b']], outputs=['a'])])
        self.assertEqual(exchanges(data, {'compress', 'split'}), [])
        data['craftingYields']['split'] = 10
        self.assertEqual(exchanges(data, {'compress', 'split'})[0]['ratio'], '10/9')
        self.assertEqual(exchanges(data, {'compress'}), [])
