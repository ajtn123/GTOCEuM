# SPDX-License-Identifier: MIT
import unittest

from supply import source_sets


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

    def test_unresolved_empty_tag(self):
        self.assertNotIn('output', source_sets({'output': [('machine', [()])]}, set()))
