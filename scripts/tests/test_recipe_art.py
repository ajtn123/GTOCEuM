# SPDX-License-Identifier: MIT
"""Check Core recipe art against the registrations shipped in the mod."""
import re
import unittest

from port.common import CORE, CORE_JAVA

RESOURCES = CORE / 'src/artwork/resources'
TYPES = CORE_JAVA / 'common/data/GTORecipeTypes.java'


def registrations():
    return dict(re.findall(r'GTRecipeTypeEntry \w+ = register\("(\w+)",(.*?)\.register\(\);', TYPES.read_text(), re.S))


def drawings(name):
    return {line.split()[0] for line in (RESOURCES / name).read_text().splitlines()
            if line and not line.startswith('//')}


class RecipeArtTest(unittest.TestCase):
    def test_process_bars_match_their_recipe_types(self):
        bound = set()
        for name, body in registrations().items():
            if '.setXEIVisible(false)' not in body:
                self.assertIn('.setProgressBar', body, name)
            self.assertNotIn('GTGuiTextures.PROGRESS_ARROW', body, name)
            for sprite in re.findall(r'ProgressBarTextures\.bar\("(\w+)"\)', body):
                self.assertEqual(sprite, name)
                bound.add(sprite)
        self.assertEqual(bound, drawings('processes.txt'))
