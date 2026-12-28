# SPDX-License-Identifier: MIT
"""Check Core recipe art against the registrations shipped in the mod."""
import itertools
import json
import re
import unittest

from port.chemistry import JAVA as CHEMISTRY_JAVA
from port.common import CORE, CORE_JAVA, ROOT
from port.recipe_types import INPUT_MARKS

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

    def test_marks_match_installed_slots_and_assets(self):
        marks = (CORE_JAVA / 'common/recipe/RecipeMark.java').read_text().split('public enum RecipeMark {')[1]
        declared = {name.strip().lower() for name in marks.split(';', 1)[0].split(',')}
        self.assertEqual(declared, drawings('recipe_marks.txt'))
        uses = [TYPES, CORE_JAVA / 'common/recipe/RecipeLayouts.java', CORE_JAVA / 'common/recipe/RecipeDetails.java',
                CORE_JAVA / 'integration/jei/ResearchJeiPlugin.java']
        used = {name.lower() for path in uses for name in re.findall(r'RecipeMark\.([A-Z_]+)', path.read_text())}
        dynamic = marks.split('static void install', 1)[1]
        used.update(name for name in declared if re.search(rf'\b{name.upper()}\b', dynamic))
        self.assertEqual(declared, used)
        installed = {}
        for name, body in registrations().items():
            slots = re.findall(r'\.setItemSlotOverlay\(IO.IN, (\d+), RecipeMark\.(\w+)\.overlay\)', body)
            if not slots:
                continue
            limit = int(re.search(r'setMaxIOSize\((\d+),', body)[1])
            self.assertEqual([int(i) for i, _ in slots], list(range(len(slots))), name)
            self.assertLessEqual(len(slots), limit, name)
            installed[name] = tuple(role for _, role in slots)
        self.assertEqual(installed, INPUT_MARKS)

    def test_special_layout_bindings(self):
        grids, details = {}, {}
        for name, body in registrations().items():
            for grid in re.findall(r'\.customRecipeTypeUI\(RecipeLayouts\.(\w+)\)', body):
                self.assertNotIn(name, grids)
                grids[name] = grid
            for panel in re.findall(r'\.addRecipeUIModifier\(RecipeDetails::(\w+)\)', body):
                self.assertNotIn(name, details)
                details[name] = panel
        self.assertEqual(grids, {
            'satellite_launch': 'LAUNCH', 'heat_exchanger': 'HEAT_EXCHANGER', 'component_assembly': 'COMPONENTS',
            'cosmos_simulation': 'WIDE', 'precision_assembler': 'PRECISION',
            'circuit_assembly_line': 'ASSEMBLY', 'suprachronal_assembly_line': 'ASSEMBLY',
            'assembler_module': 'ASSEMBLY', 'dimensional_focus_engraving_array': 'ENGRAVING',
            'electrochemical_deposition': 'HALF_REACTION', 'fuel_cell_energy_absorption': 'HALF_REACTION',
        })
        coils = {'nanites_integrated_processing_center', 'fuel_refining', 'atomic_energy_excitation',
                 'vacuum_drying', 'digestion_treatment', 'liquefaction_furnace', 'reaction_furnace',
                 'sintering_furnace', 'fiber_extrusion', 'space_smelting', 'crystallization'}
        self.assertEqual(details, {
            **dict.fromkeys(coils, 'coil'), 'dimensionally_transcendent_plasma_forge': 'plasmaForge',
            'cosmos_simulation': 'simulation', 'water_purification_plant': 'purification', 'drawing': 'drawing',
            'elemental_resonance': 'resonance',
        })

    def test_panel_text_arguments(self):
        # Chinese places the frequency before the amount. Both must occur exactly once.
        captions = [
            ('base_coils', 'coil_heat', 'spool_hatch', 'pulse_cost', 'pairing', 'ion_in', 'ion_out', 'no_ions'),
            ('simulation_tier', 'water_tier', 'spool', 'charge', 'fuel_energy', 'charge_density'),
            ('pulse_item', 'pulse_fluid', 'ion_amount'),
        ]
        for lang in ('en_us', 'zh_cn'):
            texts = json.loads((ROOT / f'localization/gtoceum_core/{lang}.json').read_text())
            for count, keys in enumerate(captions):
                for key in keys:
                    value = texts['gtoceum_core.jei.' + key]
                    self.assertTrue(value.strip(), (lang, key))
                    implicit = itertools.count(1)
                    indices = [int(n) if n else next(implicit) for n in re.findall(r'%(?:(\d+)\$)?s', value)]
                    self.assertCountEqual(indices, range(1, count + 1), (lang, key))

    @unittest.skipUnless(CHEMISTRY_JAVA.is_dir(), 'Chemistry submodule required')
    def test_half_reaction_names(self):
        ions = set()
        for enum in ['Ions', 'ElectrolyteType']:
            java = (CHEMISTRY_JAVA / f'electrochemistry/{enum}.java').read_text()
            ions.update(re.findall(r'\b[A-Z][A-Z_0-9]+\b', java.split(f'enum {enum} {{')[1].split(';')[0]))
        self.assertIn('TITANIUM3', ions)
        for lang in ['en_us', 'zh_cn']:
            texts = json.loads((ROOT / f'localization/gtoceum_core/{lang}.json').read_text())
            labels = ROOT / f'mods/gregtech-chemistry/src/main/resources/assets/gregtech_chemistry/lang/{lang}.json'
            names = json.loads(labels.read_text())
            for ion in ions:
                self.assertTrue(names['gregtech_chemistry.ions.' + ion])
                self.assertNotIn('gtoceum_core.ions.' + ion, texts)

    def test_half_reaction_units(self):
        for lang in ['en_us', 'zh_cn']:
            texts = json.loads((ROOT / f'localization/gtoceum_core/{lang}.json').read_text())
            self.assertIn('EU/mB', texts['gtoceum_core.jei.charge_density'])
            self.assertNotIn('/mB', texts['gtoceum_core.jei.fuel_energy'])
