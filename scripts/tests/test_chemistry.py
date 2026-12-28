# SPDX-License-Identifier: MIT
"""Check the contracts between the pack converters and the two GT8 addons, without booting Minecraft."""
import json
import re
import unittest
from collections import Counter

from port import chemistry, mineralogy
from port.common import CORE_JAVA, GREGTECH, RESOURCES

DATA = CORE_JAVA / 'common/data'
RECIPES = CORE_JAVA / 'data/recipe'
ADDON = chemistry.JAVA / 'recipe'
ASSETS = chemistry.JAVA.parents[3] / 'resources'


def read_json(path):
    return json.loads(path.read_text(encoding='utf-8'))


class ChemicalConversionTests(unittest.TestCase):
    def test_machine_fluids(self):
        text = chemistry.bind_fluids(
            'package example;\n\nimport dev.gtoceum.core.common.data.GTOFluids;\n\n'
            'class Usage {\n'
            '    var x = fluids(GTOFluids.VAPOR_OF_LEVITY.getSource());\n'
            '    var y = fluids(GTOFluids.NUTRIENT_DISTILLATION.getSource());\n'
            '    var z = coolant(GTOFluids.GELID_CRYOTHEUM::get, 1);\n}\n')
        self.assertIn('fluids(GTOFluids.VAPOR_OF_LEVITY.getFluid())', text)
        self.assertIn('fluids(ChemicalMaterials.NUTRIENT_DISTILLATION.getFluid())', text)
        self.assertIn('coolant(ChemicalMaterials.GELID_CRYOTHEUM::getFluid, 1)', text)
        self.assertEqual(text, chemistry.bind_fluids(text))

    def test_core_fluids(self):
        actual = re.findall(r'MaterialRegistryEntry \w+ = liquid\("(\w+)"', (DATA / 'GTOFluids.java').read_text())
        self.assertCountEqual(actual, chemistry.MAGICAL)
        self.assertFalse(list(RESOURCES.rglob('bedrock_fluid/*.json')))


@unittest.skipUnless(chemistry.JAVA.is_dir(), 'Requires GregTech Chemistry')
class ChemistryIntegrationTests(unittest.TestCase):
    def test_materials_have_one_owner_and_both_names(self):
        fields = chemistry.catalog()
        keys = [key for _, key in fields.values()]
        self.assertEqual(len(keys), len(set(keys)))
        source = '\n'.join(path.read_text() for path in (DATA / 'material').glob('*.java'))
        refs = re.findall(r'(?m)^        (\w+) = (\w+)\.(\w+);', source)
        self.assertCountEqual([(field, group, field) for field, (group, _) in fields.items()],
                              [ref for ref in refs if ref[0] in fields])
        self.assertFalse(set(keys).intersection(re.findall(r'\bmaterial\("(\w+)"', source)))
        for locale in ('en_us', 'zh_cn'):
            lang = read_json(ASSETS / f'assets/gregtech_chemistry/lang/{locale}.json')
            for key in keys + list(chemistry.INDUSTRIAL) + ['fluided_mana', 'blue_liquid', 'astrum_liquidus']:
                self.assertTrue(lang.get(f'material.gregtech_chemistry.{key}'), (locale, key))

    def test_equipment_and_process_registrations(self):
        source = (DATA / 'GTOItems.java').read_text() + (DATA / 'GTOBlocks.java').read_text()
        refs = re.findall(r'(\w+) = ChemicalEquipment\.(\w+)\.(\w+)\.register\(', source)
        self.assertCountEqual(refs, [(name, kind, name) for name, kind in chemistry.equipment().items()])
        types = (DATA / 'GTORecipeTypes.java').read_text()
        refs = re.findall(r'GTRecipeTypeEntry (\w+) = register\("(\w+)", ChemicalProcess\.(\w+)\)', types)
        self.assertCountEqual(refs, [(key, details[0], key.removesuffix('_RECIPES'))
                                     for key, details in chemistry.process_types().items()])

    def test_recipe_modules_run_once_and_do_not_repeat_pack_recipes(self):
        loaders = (RECIPES / 'CoreRecipeLoader.java').read_text() + (
            RECIPES / 'classified/$ClassifiedRecipe.java').read_text()
        standalone = (ADDON / 'RecipeBook.java').read_text()
        calls = Counter()
        for source, group in chemistry.PROCESSES.items():
            self.assertEqual(loaders.count(f'.{group}.register(CoreChemistry.book());'), 1, group)
            self.assertEqual(standalone.count(f' {group}.register(book);'), 1, group)
            moved = chemistry.PROCESS_CALL.findall((ADDON / f'{group}.java').read_text())
            calls.update(moved)
            path = RECIPES / source
            if source in chemistry.RETIRED_LOADERS:
                self.assertFalse(path.exists(), source)
            else:
                self.assertFalse(set(moved).intersection(chemistry.PACK_RECIPE.findall(path.read_text())), source)
        self.assertTrue(calls)
        self.assertFalse([recipe for recipe, count in calls.items() if count > 1])

    def test_stellaris_fluids_are_removed_from_water(self):
        tags = read_json(ASSETS / 'stellaris/data/minecraft/tags/fluid/water.json')
        fluids = ['gtceu:' + name for name in ('oil', 'diesel', 'rocket_fuel', 'oxygen', 'hydrogen')]
        fluids += ['gregtech_chemistry:blue_liquid', 'gregtech_chemistry:astrum_liquidus']
        self.assertEqual(tags['values'], [])
        self.assertCountEqual(tags['remove'], fluids + [key.replace(':', ':flowing_') for key in fluids])


@unittest.skipUnless(mineralogy.RESOURCES.is_dir() and (GREGTECH / 'src').is_dir(), 'Requires Mineralogy and GT8')
class ReservoirIntegrationTests(unittest.TestCase):
    def test_gt8_fallback_matches_the_base_reservoirs(self):
        defaults = GREGTECH / 'src/generated/resources/default_ore_veins'
        prefix = 'data/gtceu/gtceu/bedrock_fluid/'
        expected = {prefix + path.name: read_json(path) for path in (defaults / prefix).glob('*.json')}
        self.assertTrue(expected)
        files = mineralogy.server_data()
        self.assertEqual(expected, {key: read_json(path) for key, path in files.items() if key.startswith(prefix)})
        for key, path in files.items():
            if path.is_relative_to(mineralogy.RESOURCES / 'reservoirs') and not key.startswith(prefix):
                self.assertTrue(key.startswith('gtoceum/stellaris/data/gregtech_mineralogy/gtceu/bedrock_fluid/'), key)
