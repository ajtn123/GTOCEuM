# SPDX-License-Identifier: MIT
import unittest
from contextlib import redirect_stdout
from io import StringIO

from cycles import cycles, material_gains
from discoveries import audit
from harmony import line


def graph(*pairs):
    return dict(recipes=[dict(path=a + b, inputs=[[a]], outputs=[b]) for a, b in pairs],
                requirements={}, craftingYields={a + b: 1 for a, b in pairs}, quantities={}, tools={})


class CyclesTest(unittest.TestCase):
    def test_mixed_balance_includes_container_returns_and_scales_batches(self):
        data = graph('ab', 'ba')
        data['recipes'][0]['inputs'].append(['c'])
        data['recipes'][1]['outputs'].extend(['c', 'extra'])
        data['coproducts'] = {'ba': {'a': 2, 'c': 2, 'extra': 1}}
        data['quantities']['ba'] = [2]
        self.assertEqual(material_gains(data, {'ab', 'ba'}),
                         [dict(jobs={'ab': 2, 'ba': 1}, surplus={'extra': 1})])
        self.assertEqual(material_gains(data, {'ab'}), [])
        data['coproducts']['ba']['c'] = 1
        self.assertEqual(material_gains(data, {'ab', 'ba'}), [])

    def test_mixed_balance_rejects_ambiguous_and_chance_outputs(self):
        data = graph('aa')
        data['craftingYields']['aa'] = 2
        data['recipes'][0]['inputs'][0].append('b')
        self.assertEqual(material_gains(data, {'aa'}), [])
        data['requirements']['aa'] = dict(inputs=[dict(choices=['a'], quantity=1, chance=100)],
                                        outputs=[dict(choices=['a'], quantity=2, chance=90, maxChance=100)])
        self.assertEqual(material_gains(data, {'aa'}), [])

    def test_long_loop_counted_once(self):
        data = graph('ab', 'bc', 'ca')
        data['craftingYields'].update(ab=2, bc=2)
        self.assertEqual([gain for _, gain in cycles(data)], [4])
        self.assertEqual(cycles(data, limit=2), [])
        self.assertEqual(cycles(data, completed={'ab', 'bc'}), [])

    def test_costs_and_reusable_tools(self):
        data = graph('ab', 'ba')
        data['recipes'][0]['inputs'].append(['tool'])
        data['craftingYields']['ab'] = 2
        self.assertEqual(cycles(data), [])
        data['tools']['ab'] = [1]
        self.assertEqual(len(cycles(data)), 1)
        data['quantities']['ab'] = [2, 1]
        self.assertEqual(cycles(data), [])

    def test_discovery_locked_behind_itself(self):
        data = graph()
        data.update(environment=['ore'], research={'x': dict(parents=[], work=0, points={})},
                    sources={'sample': dict(inputs=[['research/x']], outputs=['discovery/x'])})
        data['research']['x']['samples'] = ['ore']
        with redirect_stdout(StringIO()):
            self.assertEqual(audit(data), ['x'])
            data['sources']['other'] = dict(inputs=[['ore']], outputs=['discovery/x'])
            self.assertEqual(audit(data), [])

    def test_discrete_feed_and_carry(self):
        # Demand 5 per period from jobs of size 3. Two periods need four jobs,
        # leaving two units. The two deadlines need one and two extra ticks.
        self.assertEqual(line(5, 11, 3, 6, 2), (1, 4, 7, 2, 2))
        self.assertEqual(line(5, 11, 3, 6, 1), (1, 2, 6, 1, 1))
