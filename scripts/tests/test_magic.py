# SPDX-License-Identifier: MIT
"""Regression checks for the converted magic recipes."""
import unittest

from port import magic
from port.common import CORE_JAVA


class MagicRecipeTests(unittest.TestCase):
    def test_pedestal_slots_keep_first_appearance_order(self):
        # The Alfsteel pylon has four distinct stack objects interleaved with repeated item singletons.
        # Iterating an identity hash table used to move those four slots between reloads.
        source = 'magic/ArsNouveauRecipes.java'
        fixture = """import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
    private static void ImbuementRecipe() {}
    private static void MultiblockImbuementRecipe() {
        Reference2IntOpenHashMap<Ingredient> slots = new Reference2IntOpenHashMap<>();
        var job = (model ? ENCHANTING_APPARATUS_RECIPES : IMBUEMENT_CHAMBER_RECIPES).builder(id);
        if (!model) return;
    }"""
        converted = magic.adapted.apply(source, fixture)
        ordered = 'Reference2IntLinkedOpenHashMap'
        self.assertIn(f'import it.unimi.dsi.fastutil.objects.{ordered};', converted)
        self.assertIn(f'{ordered}<Object> slots = new {ordered}<>();', converted)
        loader = (CORE_JAVA / 'data/recipe' / source).read_text()
        self.assertEqual(loader.count(f'new {ordered}<>()'), 2)
        self.assertNotIn('Reference2IntOpenHashMap', loader)
