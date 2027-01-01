# SPDX-License-Identifier: MIT
"""Check the contracts between the pack converters and the two GT8 addons, without booting Minecraft."""
import json
import re
import unittest
from collections import Counter
from unittest.mock import patch

from port import chemical_equipment, chemical_specials, chemistry, machine_rewrites, materials, mbs, mineralogy, recipe_rewrites
from port.common import CORE_JAVA, GREGTECH, RESOURCES
from port.javac import Classes
from port.translations import merged
from workspace import ROOT

DATA = CORE_JAVA / 'common/data'
RECIPES = CORE_JAVA / 'data/recipe'
ADDON = chemistry.JAVA / 'recipe'
ASSETS = chemistry.JAVA.parents[3] / 'resources'
COMPACT_MACHINES = {
    'retort': ('lv', 'mv'),
    'evaporator': ('lv', 'mv', 'hv'),
    'filter_press': ('lv', 'mv'),
    'compact_gas_compressor': ('lv', 'mv', 'hv'),
}


def read_json(path):
    return json.loads(path.read_text(encoding='utf-8'))


def pack_charges(text):
    """Track the same pack IDs across GT builders and bound special reactions."""
    special = re.findall(r'special\(Process\.\w+, (\w+_RECIPES),\s+CoreRecipes\.id\("([a-z0-9_./-]+)"\)', text)
    return chemistry.PACK_RECIPE.findall(text) + special


class SpecialChemistryConversionTests(unittest.TestCase):
    def test_preserve_installed_gates_rolls_and_unrelated_recipes(self):
        job = """DISTILLERY_RECIPES.recipeBuilder(CoreRecipes.id("cut", item))
                .inputFluids(stock.value().getFluid(1000))
                .inputFluids(Water, 250)
                .notConsumable(new ItemStack(tool, 2))
                .chancedOutput(dust, material, 4, 5000)
                .chancedOutput(dust, material, 4, 5000)
                .addData("note", "literal );")
                .duration(20 * seconds).EUt(VA[EV]).save(CoreRecipes.output());"""
        other = 'MIXER_RECIPES.recipeBuilder(CoreRecipes.id("other")).save(CoreRecipes.output());'
        body = f"""package example;
class Test {{
    void register() {{
        /* {job} */
        if (available(item)) {job}
        {other}
    }}
}}
"""
        converted = chemical_specials.declare('classified/Distillery.java', body)
        self.assertIn(f'/* {job} */', converted)
        self.assertIn(other, converted)
        self.assertIn('if (available(item)) special(Process.FRACTIONATION, DISTILLERY_RECIPES,', converted)
        self.assertIn('CoreRecipes.id("cut", item), 20 * seconds, VA[EV])', converted)
        self.assertIn('.feed(stock.value().getFluid(1000))', converted)
        self.assertIn('.feedFluid(Water, 250)', converted)
        self.assertIn('.using(new ItemStack(tool, 2))', converted)
        self.assertEqual(2, converted.count('.recover(dust, material, 4, 5000)'))
        self.assertIn('.parameter("note", "literal );")', converted)
        self.assertEqual(1, converted.count('.register(CoreRecipes.output());'))
        self.assertEqual(body, chemical_specials.declare('Unrelated.java', body))

    def test_refuse_unreviewed_costs_calls_or_omissions(self):
        base = '.recipeBuilder(CoreRecipes.id("charge")).duration(120).EUt(30).save(CoreRecipes.output())'
        for bad in (base.replace('.EUt(30)', ''), base.replace('.duration(120)', ''),
                    base.replace('.EUt(30)', '.EUt(30).EUt(60)'), base.replace('.save', '.extra(1).save'),
                    base.replace('CoreRecipes.output()', 'anotherWriter')):
            with self.subTest(chain=bad), self.assertRaises(ValueError):
                chemical_specials.declaration('AUTOCLAVE', bad, '')
        with self.assertRaisesRegex(ValueError, 'special chemistry'):
            chemical_specials.declare('classified/Autoclave.java', 'package test;')

    def test_only_known_extractor_programs_can_operate_from_a_template(self):
        def process(machine, name):
            chain = f'.recipeBuilder(CoreRecipes.id("{name}")).duration(100).EUt(30).save(CoreRecipes.output())'
            return chemical_specials.declaration(machine, chain, '').split(',')[0]

        self.assertEqual('special(Process.TEMPLATE_EXTRACTION', process('BIOCHEMICAL_EXTRACTION', 'egg'))
        self.assertEqual('special(Process.EXTRACTION', process('BIOCHEMICAL_EXTRACTION', 'other'))
        self.assertEqual('special(Process.CRYSTAL_GROWTH', process('AUTOCLAVE', 'egg'))

    def test_shared_leaf_input_uses_different_selectors_for_saplings_and_dust(self):
        tree = (RECIPES / 'generated/WoodRecipes.java').read_text()
        self.assertEqual(2, tree.count('if ("rubber".equals(mane)) extraction.circuit(1);'))
        self.assertEqual(2, tree.count('.recover(sapling, 1000)'))
        dust = (CORE_JAVA / 'api/recipe/CoreRecipes.java').read_text()
        self.assertRegex(dust, r'if \(wasAdded\("extractor/rubber_sapling"\)\) \{\s+'
                               r'special\(Process.EXTRACTION, GTORecipeTypes.EXTRACTOR_RECIPES,\s+'
                               r'id\("raw_rubber_from_leaves"\), 300, 2\)\s+\.circuit\(2\)')

    def test_active_chemical_operations_have_an_owner_in_every_pack_loader(self):
        # These five machine types also make unrelated crafts and magic transformations.
        shared = {'CANNER', 'MACERATOR', 'ELECTRIC_IMPLOSION_COMPRESSOR', 'CELESTIAL_CONDENSER', 'MANA_INFUSER'}
        chemistry_types = chemical_specials.PROCESSES.keys() - shared
        pattern = re.compile(r'\b(' + '|'.join(sorted(chemistry_types)) + r')_RECIPES\s*\.recipeBuilder\(')
        for folder in (RECIPES, CORE_JAVA / 'common/recipe', CORE_JAVA / 'api/recipe', CORE_JAVA / 'api/space'):
            for source in folder.rglob('*.java'):
                # This separate loader runs only on the disabled expert-fluid preset.
                if source != RECIPES / 'classified/ExpertFluidProcessing.java':
                    self.assertNotRegex(source.read_text(), pattern, source.name)

    def test_each_reviewed_loader_declares_every_selected_operation(self):
        for source, machines in chemical_specials.SOURCES.items():
            java = (RECIPES / source).read_text()
            declarations = re.findall(r'special\(Process\.\w+, (\w+)_RECIPES,', java)
            self.assertEqual(machines, Counter(declarations), source)
            for machine in machines:
                self.assertNotRegex(java, rf'\b{machine}_RECIPES\.recipeBuilder\(')


class ChemicalConversionTests(unittest.TestCase):
    def test_electrochemical_imports_follow_the_addon_classpath(self):
        # FlowCells replaces IonCombinations.init(). An unused import is not a missing production step.
        package = 'cc.aoii.chemistry.electrochemistry.'
        with patch('port.javac.library_classes', return_value={package + 'IonAmount', package + 'HalfReaction'}):
            classes = Classes([])
        original = 'com.gtocore.api.electrochemistry.'
        imports = '\n'.join(f'import {original}{name};' for name in ('IonAmount', 'IonCombinations', 'HalfReaction'))
        self.assertEqual(classes.port_imports(imports).splitlines(),
                         [f'import {package}IonAmount;', '', f'import {package}HalfReaction;'])
        report = (ROOT / 'docs/generated/left-out-recipes.md').read_text()
        self.assertNotIn('## IonCombinations (class)', report)
        self.assertNotIn('recipe cryo_fuel`', report)

    def test_ulv_reactor_crafts_are_delegated_exactly_once(self):
        source = ('VanillaRecipeHelper.addShapedRecipe(true, GTOCore.id("ulv_chemical_reactor"), '
                  'GTOMachines.ULV_CHEMICAL_REACTOR[0].asItem(), "GRG", "WEW", "CMC", '
                  "'E', GTOItems.ULV_ELECTRIC_MOTOR.asItem());")
        neighbor = source.replace('ulv_chemical_reactor', 'ulv_other_machine')
        result = recipe_rewrites.ulv_reactor(source + '\n' + neighbor)
        handoff, untouched = result.splitlines()
        self.assertEqual(untouched, neighbor)
        self.assertIn('ReactorCrafts.ulv(CoreRecipes.output()', handoff)
        self.assertIn('GTOItems.ULV_ELECTRIC_MOTOR.asStack()', handoff)
        loader = (RECIPES / 'MachineRecipe.java').read_text()
        self.assertEqual(loader.count('"ulv_chemical_reactor"'), 1)
        self.assertIn(handoff.replace('GTOCore.id(', 'GtoceumCore.id('), loader)
        for changed in (neighbor, source + '\n' + source):
            with self.assertRaises(ValueError):
                recipe_rewrites.ulv_reactor(changed)

    def test_material_builder_skips_only_deprecated_overloads(self):
        source = """class MaterialBuilder {
            @Deprecated public MaterialBuilder legacy(int value) {}
            @Deprecated(forRemoval = true)
            public MaterialBuilder flags(String flag) {}
            @SafeVarargs
            public final MaterialBuilder flags(Holder<Flag>... flags) {}
        }"""
        delegates = materials.builder_delegates(source)
        self.assertEqual(len(delegates), 1)
        self.assertIn('@SafeVarargs', delegates[0])
        self.assertIn('flags(Holder<Flag>... flags)', delegates[0])
        self.assertIn('gt.flags(flags)', delegates[0])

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
        self.assertEqual(len(chemistry.slurries()), 4)
        self.assertFalse(chemistry.slurries().intersection(keys))
        keys.extend(chemistry.slurries())
        source = '\n'.join(path.read_text() for path in (DATA / 'material').glob('*.java'))
        refs = re.findall(r'(?m)^        (\w+) = (\w+)\.(\w+);', source)
        self.assertCountEqual([(field, group, field) for field, (group, _) in fields.items()],
                              [ref for ref in refs if ref[0] in fields])
        self.assertFalse(set(keys).intersection(re.findall(r'\bmaterial\("(\w+)"', source)))
        for locale in ('en_us', 'zh_cn'):
            lang = merged('gregtech_chemistry', locale)
            for key in keys + list(chemistry.INDUSTRIAL) + ['fluided_mana', 'blue_liquid', 'astrum_liquidus']:
                self.assertTrue(lang.get(f'material.gregtech_chemistry.{key}'), (locale, key))

    def test_equipment_and_process_registrations(self):
        source = (DATA / 'GTOItems.java').read_text() + (DATA / 'GTOBlocks.java').read_text()
        refs = re.findall(r'(\w+) = ChemicalEquipment\.(\w+)\.(\w+)\.(?:entry|bind\(GLASSMAP\))', source)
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
            suffix = ', CoreReagents.INSTANCE' if chemistry.needs_inputs(group) else ''
            self.assertEqual(loaders.count(f'.{group}.register(CoreChemistry.book(){suffix});'), 1, group)
            module = (ADDON / f'{group}.java').read_text()
            self.assertEqual(standalone.count(f' {group}.register(book);'),
                             int('public static void register(RecipeBook book)' in module), group)
            moved = chemistry.PROCESS_CALL.findall(module)
            calls.update(moved)
            path = RECIPES / source
            if source in chemistry.RETIRED_LOADERS:
                self.assertFalse(path.exists(), source)
            else:
                self.assertFalse(set(moved).intersection(pack_charges(path.read_text())), source)
        self.assertTrue(calls)
        self.assertFalse([recipe for recipe, count in calls.items() if count > 1])

    def test_arc_and_catalyst_jobs_are_shared_without_replacing_neighboring_charges(self):
        for name, machine, migrated, neighbors in (
                ('ArcFurnace', 'ARC_FURNACE_RECIPES', ['anthracene', 'titaniumdioxide_nanotube'],
                 ['warped_ender_pearl', 'germanium_ash_dust']),
                ('Assembler', 'ASSEMBLER_RECIPES', ['catalyst_base'], ['manganese_phosphide'])):
            source = f'classified/{name}.java'
            self.assertEqual({(machine, key) for key in migrated}, chemistry.CATALOG_REPLACEMENTS[source])
            generated = (RECIPES / source).read_text()
            for path in neighbors:
                self.assertIn((machine, path), pack_charges(generated))
            charges = ''.join(f'        {machine}.recipeBuilder(CoreRecipes.id("{key}"))\n'
                              '                .duration(400).EUt(120).save(CoreRecipes.output());\n' for key in migrated)
            self.assertEqual(chemistry.pack_recipes(source, charges + generated), generated)

    def test_catalog_replacements_are_unique_and_leave_other_machines_alone(self):
        for source, ids in chemistry.CATALOG_REPLACEMENTS.items():
            generated = (RECIPES / source).read_text()
            self.assertFalse(ids.intersection(pack_charges(generated)), source)
            if source in chemistry.PROCESSES:
                module = ADDON / f'{chemistry.PROCESSES[source]}.java'
                self.assertTrue(ids.isdisjoint(chemistry.PROCESS_CALL.findall(module.read_text())), source)

        source = 'MiscRecipe.java'
        ids = sorted(chemistry.CATALOG_REPLACEMENTS[source])

        def builder(machine, path):
            return (f'        {machine}.recipeBuilder(CoreRecipes.id("{path}"))\n'
                    '                .duration(20).EUt(7).save(CoreRecipes.output());\n\n')

        original = ''.join(builder(*recipe) for recipe in ids)
        unrelated = builder('MIXER_RECIPES', ids[0][1]) + builder('CHEMICAL_RECIPES', 'another_route')
        self.assertEqual(chemistry.pack_recipes(source, original + unrelated), unrelated)
        with self.assertRaisesRegex(ValueError, 'Check Chemistry ownership'):
            chemistry.pack_recipes(source, unrelated)
        with self.assertRaisesRegex(ValueError, 'Duplicate catalog replacement'):
            chemistry.pack_recipes(source, original + builder(*ids[0]))

    def test_catalog_groups_replace_their_old_fixed_builders_on_regeneration(self):
        groups = {
            'IndustrialCentrifuges': {'CENTRIFUGE': ('Centrifuge', 'CENTRIFUGE_RECIPES')},
            'CeramicFeedstocks': {}, 'CeramicReactions': {}, 'BoardReactions': {}, 'HalogenIntermediates': {},
            'FlowElectrolytes': {}, 'SoapReactions': {}, 'HydrideReactions': {},
            'DieneReactions': {}, 'CyanideReactions': {}, 'HydroxylamineSalts': {}, 'AromaticFeedstocks': {},
            'MetalFeedstocks': {}, 'OxidationReactions': {}, 'OrganicCondensations': {}, 'TetraceneReactions': {},
        }
        ceramic = {
            'REACTOR': ('ChemicaRreactor', 'CHEMICAL_RECIPES'),
            'LARGE_REACTOR': ('ChemicaRreactor', 'LARGE_CHEMICAL_RECIPES'),
        }
        retired = {'DEHYDRATOR': 'Dehydrator', 'REACTION_FURNACE': 'ReactionFurnace', 'MIXER': 'Mixer'}
        for name, machines in groups.items():
            source = (ADDON.parent / 'reaction' / f'{name}.java').read_text()
            routes = re.findall(r'\.(?:run|heated)\((\w+), "(\w+)"', source)
            self.assertTrue(routes, name)
            for machine, path in routes:
                if machine in retired:
                    self.assertIn(f'classified/{retired[machine]}.java', chemistry.RETIRED_LOADERS)
                    continue
                loader, kind = (machines or ceramic)[machine]
                self.assertIn((kind, path), chemistry.CATALOG_REPLACEMENTS[f'classified/{loader}.java'], name)

        reactor = chemistry.CATALOG_REPLACEMENTS['classified/ChemicaRreactor.java']
        for name in ('advanced', 'extreme', 'elite', 'wetware'):
            for etchant in ('persulfate', 'iron3'):
                self.assertIn(('LARGE_CHEMICAL_RECIPES', f'{name}_circuit_board_{etchant}'), reactor)
        for suffix in ('', '1'):
            self.assertIn(('LARGE_CHEMICAL_RECIPES', 'bioware_printed_circuit_board' + suffix), reactor)
        for metal in ('sodium', 'potassium'):
            self.assertIn(('CHEMICAL_RECIPES', f'{metal}_ethylxanthate_dust'), reactor)

    def test_mixed_reactor_loader_keeps_pack_neighbors_after_catalog_migration(self):
        source = 'classified/ChemicaRreactor.java'
        catalog = chemistry.CATALOG_REPLACEMENTS[source]
        module = (ADDON / 'ChemicalReactions.java').read_text()
        builders = set(chemistry.PROCESS_CALL.findall(module))
        self.assertIn(('CHEMICAL_RECIPES', 'benzyl_chloride'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'ethyl_trifluoroacetate'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'optical_wafer'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'organic_molecule_energy_storage_anode'), catalog)
        for path in ('organic_molecule_energy_storage_cathode', 'superconducting_ion_energy_release_cathode',
                     'superconducting_ion_energy_release_anode'):
            self.assertIn(('LARGE_CHEMICAL_RECIPES', path), catalog)
        self.assertFalse(builders)
        self.assertIn('ReactionRecipes.industrial(book, Group.CHEMICAL_REACTIONS)', module)
        self.assertIn(('CHEMICAL_RECIPES', 'acetylene'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'hydroxylamine_hydrochloride'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'dichlorocyclooctadieneplatinium_dust'), catalog)
        self.assertIn(('CHEMICAL_RECIPES', 'ethylene_sulfide'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'vinyl_2_bipyridine'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'lithium_niobate_nanoparticles_dust'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'dichlorodicyanobenzoquinone'), catalog)
        self.assertIn(('CHEMICAL_RECIPES', 'dichlorodicyanobenzoquinone_1'), catalog)
        self.assertIn(('LARGE_CHEMICAL_RECIPES', 'well_mixed_ybcoxides'), catalog)
        arc = (RECIPES / 'classified/ArcFurnace.java').read_text()
        self.assertIn('.feed(TagPrefix.dust, GTOMaterials.WellMixedYbcOxides, 12)', arc)
        original = ''.join(f'        {kind}.recipeBuilder(CoreRecipes.id("{key}"))\n'
                           '                .duration(20).EUt(7).save(CoreRecipes.output());\n'
                           for kind, key in sorted(catalog))
        neighbors = (RECIPES / source).read_text()
        self.assertIn(('CHEMICAL_RECIPES', 'titanium_50_tetrachloride'), pack_charges(neighbors))
        self.assertEqual(chemistry.pack_recipes(source, original + neighbors), neighbors)

    def test_organic_families_do_not_keep_legacy_feed_ratios(self):
        source = 'classified/ChemicaRreactor.java'
        migrated = chemistry.CATALOG_REPLACEMENTS[source]
        remaining = set(chemistry.PROCESS_CALL.findall((ADDON / 'ChemicalReactions.java').read_text()))
        for machine, paths in (
                ('CHEMICAL_RECIPES', ('ethyleneglycol', 'dimethylterephthalate', 'ethyl_acrylate',
                                      'n_hydroxysuccinimide_dust', 'trimethylamine')),
                ('LARGE_CHEMICAL_RECIPES', ('benzoic_acid', 'dimethylacetamide', 'glyoxal'))):
            for path in paths:
                self.assertIn((machine, path), migrated)
                self.assertNotIn((machine, path), remaining)
        for new in ('recover_acrylic_acid', 'recover_terephthalic_acid', 'trimethylamine_from_methanol'):
            self.assertNotIn(('CHEMICAL_RECIPES', new), migrated)

    def test_pack_polymer_overrides_have_one_owner_and_gt8_keeps_its_fallback(self):
        source = 'MiscRecipe.java'
        keys = {('CHEMICAL_RECIPES', name) for name in (
            'polyethylene_from_air', 'polyethylene_from_oxygen', 'polyvinyl_chloride_from_oxygen',
            'ethylene_from_ethanol', 'vinyl_chloride_from_ethane', 'styrene_from_ethylbenzene')}
        self.assertTrue(keys <= chemistry.CATALOG_REPLACEMENTS[source])
        self.assertFalse(keys.intersection(pack_charges((RECIPES / source).read_text())))
        native = GREGTECH / 'src/main/java/com/gregtechceu/gtceu/data/recipe/serialized/chemistry/PolymerRecipes.java'
        for _, name in keys:
            for file in (ADDON / 'base/PolymerRecipes.java', ADDON / 'Polymerization.java'):
                if file.is_file():
                    self.assertNotIn(f'"{name}"', file.read_text())
            if native.is_file():
                self.assertIn(f'recipeBuilder("{name}")', native.read_text())

    def test_silicone_circuit_moves_without_removing_the_research_loader(self):
        source = 'processing/NewResearchSystem.java'
        key = ('CHEMICAL_RECIPES', 'polydimethylsiloxane_from_silicon')
        self.assertEqual({key}, chemistry.CATALOG_REPLACEMENTS[source])
        unrelated = '        initResearch();\n'
        original = (f'        {key[0]}.recipeBuilder(CoreRecipes.id("{key[1]}"))\n'
                    '                .circuitMeta(2).save(CoreRecipes.output());\n\n' + unrelated)
        self.assertEqual(chemistry.pack_recipes(source, original), unrelated)
        self.assertTrue(pack_charges((RECIPES / source).read_text()))
        self.assertNotIn(f'"{key[1]}"', (ADDON / 'base/ReactorRecipes.java').read_text())

    def test_native_catalog_routes_do_not_keep_duplicate_builders(self):
        native = GREGTECH / 'src/main/java/com/gregtechceu/gtceu/data/recipe/serialized/chemistry'
        machines = {'REACTOR': 'CHEMICAL', 'LARGE_REACTOR': 'LARGE_CHEMICAL'}
        for family, loader, count, retained in (
                ('GasolineReactions', 'FuelRecipeChains', 5, 'nitrobenzene'),
                ('AntidoteIntermediates', 'AntidoteRecipes', 10, 'prussian_blue'),
                ('GrowthMediumReactions', 'GrowthMediumRecipes', 10, 'bio_chaff')):
            source = (ADDON.parent / 'reaction' / f'{family}.java').read_text()
            routes = re.findall(r'\brun\((\w+), "(\w+)"', source)
            self.assertEqual(count, len(routes), family)
            self.assertEqual(count, len(set(routes)), family)
            base = (ADDON / 'base' / f'{loader}.java').read_text()
            self.assertRegex(base, rf'special\(\w+, \w+_RECIPES, "{retained}",')
            self.assertNotIn('.recipeBuilder(', base)
            original = native / f'{loader}.java'
            fallback = original.read_text() if original.is_file() else None
            for machine, key in routes:
                self.assertNotIn(f'"{key}"', base)
                if fallback is not None:
                    self.assertIn(f'{machines.get(machine, machine)}_RECIPES.recipeBuilder("{key}")', fallback)

    def test_native_brewing_keeps_the_tag_and_material_loops(self):
        base = ADDON / 'base'
        brews = (base / 'BrewingRecipes.java').read_text()
        growth = (base / 'GrowthMediumRecipes.java').read_text()
        self.assertIn('feed(ItemTags.SAPLINGS)', brews)
        self.assertIn('special(BREWING, BREWING_RECIPES, "biomass_from_sapling", 800, 3)', brews)
        self.assertNotIn('.recipeBuilder(', brews)
        self.assertIn('"lubricant_from_" + stock + "_and_" + additive',
                      (ADDON.parent / 'reaction' / 'BreweryReactions.java').read_text())
        self.assertNotIn('BREWING_RECIPES.recipeBuilder(', growth)
        self.assertIn('case BREWER -> BREWING_RECIPES;', (ADDON / 'ReactionRecipes.java').read_text())

        native = GREGTECH / 'src/main/java/com/gregtechceu/gtceu/data/recipe/serialized/chemistry'
        if native.is_dir():
            names = set()
            for loader in ('BrewingRecipes.java', 'GrowthMediumRecipes.java'):
                names.update(re.findall(r'BREWING_RECIPES.recipeBuilder\("(\w+)"\)', (native / loader).read_text()))
            names.remove('biomass_from_sapling')
            self.assertEqual(20, len(names))
            source = (ADDON.parent / 'reaction' / 'BreweryReactions.java').read_text()
            recipes = set(re.findall(r'run\(BREWER, "(\w+)",', source))
            plants = re.search(r'for \(String name : List\.of\((.*?)\)\)', source, re.S).group(1)
            recipes.update('biomass_from_' + name for name in re.findall(r'"(\w+)"', plants))
            self.assertEqual(names, recipes)

    def test_formic_acid_uses_the_catalog_in_both_installations(self):
        key = ('CHEMICAL_RECIPES', 'formic_acid')
        self.assertIn(key, chemistry.CATALOG_REPLACEMENTS['MiscRecipe.java'])
        self.assertNotIn(key, pack_charges((RECIPES / 'MiscRecipe.java').read_text()))
        base = ADDON / 'base/AntidoteRecipes.java'
        self.assertNotIn('recipeBuilder("formic_acid")', base.read_text())
        self.assertNotIn(('CHEMICAL_RECIPES', 'sodium_formate'),
                         chemistry.PROCESS_CALL.findall((ADDON / 'PlatinumGroup.java').read_text()))
        native = GREGTECH / 'src/main/java/com/gregtechceu/gtceu/data/recipe/serialized/chemistry/AntidoteRecipes.java'
        if native.is_file():
            self.assertIn('recipeBuilder("formic_acid")', native.read_text())

    def test_cooling_uses_only_the_catalog_and_preserves_neighboring_loaders(self):
        source = 'classified/Vacuum.java'
        self.assertIn(source, chemistry.RETIRED_LOADERS)
        self.assertNotIn(source, chemistry.CATALOG_REPLACEMENTS)
        self.assertFalse((RECIPES / source).exists())
        loader = '        ArcGenerator.init();\n        Vacuum.init();'
        bound = chemistry.bind_process(loader, source)
        self.assertEqual(bound, '        ArcGenerator.init();\n'
                                '        cc.aoii.chemistry.recipe.Cooling.register(CoreChemistry.book());')
        with self.assertRaisesRegex(ValueError, 'one unbound Vacuum'):
            chemistry.bind_process(bound, source)
        generated = (RECIPES / 'classified/$ClassifiedRecipe.java').read_text()
        self.assertIn(bound, generated)
        self.assertNotIn('        Vacuum.init();', generated)
        cooling = (ADDON / 'Cooling.java').read_text()
        self.assertEqual(cooling.count('ReactionRecipes.industrial(book, Group.COOLING)'), 1)
        self.assertIn('case LIQUID -> FluidStorageKeys.LIQUID', (ADDON / 'ReactionRecipes.java').read_text())

    def test_fuel_and_biomass_use_one_route_without_retiring_other_pack_recipes(self):
        for loader, key, retained in (
                ('Fermenting', 'fermented_biomass', 'taranium_dust'),
                ('Distillery', 'cyclopentadiene', 'enriched_dragon_breath')):
            source = f'classified/{loader}.java'
            machine = loader.upper() + '_RECIPES'
            self.assertIn((machine, key), chemistry.CATALOG_REPLACEMENTS[source])
            self.assertIn((machine, retained), pack_charges((RECIPES / source).read_text()))
            fixed = (ADDON / f'{chemistry.PROCESSES[source]}.java').read_text()
            self.assertNotIn((machine, key), chemistry.PROCESS_CALL.findall(fixed))
        self.assertNotIn('fermented_biomass', (ADDON / 'base/BaseChemistry.java').read_text())
        old_fuel = 'rocket_fuel_from_dinitrogen_tetroxide'
        self.assertNotIn(old_fuel, (ADDON / 'base/MixerRecipes.java').read_text())
        self.assertNotIn(old_fuel, (CORE_JAVA / 'api/recipe/CoreRecipes.java').read_text())

    def test_pack_separation_and_fermentation_keep_their_core_neighbors(self):
        for loader, moved, retained in (
                ('Centrifuge', ('blood', 'blood_plasma'), 'dragon_element'),
                ('Fermenting', ('cloud_seed_concentrated', 'hootch'), 'vapor_of_levity')):
            source = f'classified/{loader}.java'
            machine = loader.upper() + '_RECIPES'
            group = chemistry.PROCESSES[source]
            self.assertNotIn(source, chemistry.RETIRED_LOADERS)
            self.assertFalse(chemistry.needs_inputs(group))
            self.assertNotIn('book.recipe(', (ADDON / f'{group}.java').read_text())
            replacements = chemistry.CATALOG_REPLACEMENTS[source]
            self.assertTrue({(machine, key) for key in moved} <= replacements)
            original = ''.join(f'        {kind}.recipeBuilder(CoreRecipes.id("{key}"))\n'
                               '                .duration(20).EUt(7).save(CoreRecipes.output());\n'
                               for kind, key in sorted(replacements))
            neighbors = (RECIPES / source).read_text()
            self.assertIn((machine, retained), pack_charges(neighbors))
            self.assertEqual(chemistry.pack_recipes(source, original + neighbors), neighbors)

    def test_omission_at_the_end_of_a_mixed_loader_keeps_its_layout(self):
        body = '    public static void init() {\n        keep();\n\n    }\n'
        self.assertEqual(chemistry.tidy_process('classified/Fermenting.java', body),
                         '    public static void init() {\n        keep();\n    }\n')
        self.assertEqual(chemistry.tidy_process('Other.java', body), body)

    def test_biochemical_batches_preserve_pack_only_neighbors_and_optional_items(self):
        source = 'classified/BiochemicaReaction.java'
        self.assertNotIn(source, chemistry.RETIRED_LOADERS)
        self.assertFalse(chemistry.needs_inputs('BiochemicalReactions'))
        module = (ADDON / 'BiochemicalReactions.java').read_text()
        self.assertEqual(module.count('ReactionRecipes.industrial(book, Group.BIOCHEMICAL_REACTIONS)'), 1)
        self.assertNotIn('book.recipe(', module)
        paths = {
            'rawgrowthmedium', 'succinic_acid_dust', 'succinic_anhydride', 'linoleic_acid', 'chitosan',
            'biotin', 'clear_ammonia_solution', 'raw_growth_medium', 'unknownnutrientagar', 'alpha_lipoic_acid',
        }
        self.assertEqual(chemistry.CATALOG_REPLACEMENTS[source],
                         {('BIOCHEMICAL_REACTION_RECIPES', path) for path in paths})
        original = ''.join(f'        BIOCHEMICAL_REACTION_RECIPES.recipeBuilder(CoreRecipes.id("{path}"))\n'
                           '                .duration(20).EUt(7).save(CoreRecipes.output());\n'
                           for path in sorted(paths))
        neighbors = (RECIPES / source).read_text()
        self.assertIn(('BIOCHEMICAL_REACTION_RECIPES', 'pygro_sample'), pack_charges(neighbors))
        self.assertIn('CoreRecipes.optionalItem("farmersdelight:rich_soil")', neighbors)
        self.assertEqual(chemistry.pack_recipes(source, original + neighbors), neighbors)

    def test_autoclave_retains_pack_neighbors_and_both_vacuum_conditions(self):
        source = 'classified/Autoclave.java'
        self.assertNotIn(source, chemistry.RETIRED_LOADERS)
        self.assertFalse(chemistry.needs_inputs('Autoclaving'))
        self.assertNotIn('book.recipe(', (ADDON / 'Autoclaving.java').read_text())
        vacuum = {'impregnated_alkane_filled_mfpc_dust', 'impregnated_alkane_filled_recycled_mfpc_dust'}
        paths = vacuum | {'dry_graphene_gel_dust', 'sterilized_petri_dish',
                          'hassium_seed_crystal', 'etched_carbon_nanotube_dust'}
        self.assertEqual(chemistry.CATALOG_REPLACEMENTS[source], {('AUTOCLAVE_RECIPES', path) for path in paths})
        original = ''.join(f'        AUTOCLAVE_RECIPES.recipeBuilder(CoreRecipes.id("{path}"))\n'
                           '                .duration(20).EUt(7).save(CoreRecipes.output());\n'
                           for path in sorted(paths))
        neighbors = (RECIPES / source).read_text()
        self.assertIn(('AUTOCLAVE_RECIPES', 'ender_crystal'), pack_charges(neighbors))
        self.assertEqual(chemistry.pack_recipes(source, original + neighbors), neighbors)
        bridge = (CORE_JAVA / 'common/recipe/CoreChemistry.java').read_text()
        gated = bridge.split('if (type == AUTOCLAVE_RECIPES', 1)[1].split('}', 1)[0]
        self.assertEqual(set(re.findall(r'id\.equals\("(\w+)"\)', gated)), vacuum)
        self.assertIn('recipe.addCondition(new VacuumCondition(4))', gated)

    def test_industrial_baths_keep_all_six_pack_exceptions(self):
        source = 'classified/ChemicalBath.java'
        self.assertNotIn(source, chemistry.RETIRED_LOADERS)
        self.assertFalse(chemistry.needs_inputs('ChemicalBaths'))
        self.assertNotIn('book.recipe(', (ADDON / 'ChemicalBaths.java').read_text())
        baths = (ADDON.parent / 'reaction/IndustrialBaths.java').read_text()
        paths = set(re.findall(r'CHEMICAL_BATHS\.run\(CHEMICAL_BATH, "(\w+)"', baths))
        paths.update(f'{color}_dye_masterbatch' for color in ('yellow', 'blue', 'red', 'black', 'white'))
        self.assertEqual(len(paths), 23)
        paths.update(('metal_residue_dust', 'naquadria_sulfate_dust'))
        self.assertEqual(chemistry.CATALOG_REPLACEMENTS[source], {('CHEMICAL_BATH_RECIPES', path) for path in paths})
        original = ''.join(f'        CHEMICAL_BATH_RECIPES.recipeBuilder(CoreRecipes.id("{key}"))\n'
                           '                .duration(20).EUt(7).save(CoreRecipes.output());\n'
                           for key in sorted(paths))
        neighbors = (RECIPES / source).read_text()
        self.assertCountEqual([path for _, path in pack_charges(neighbors)],
                              ('damascus_steel_dust', 'ender_obsidian', 'flawless_budding_quartz', 'eternity_catalyst',
                               'scorching_cosmic_dust_dust', 'scorching_cosmic_duwst_dust'))
        self.assertEqual(chemistry.pack_recipes(source, original + neighbors), neighbors)

    def test_membrane_assembly_keeps_every_durability_grade_and_specialist_input(self):
        source = 'processing/MembraneMaterialRecipes.java'
        self.assertIn(source, chemistry.RETIRED_LOADERS)
        self.assertFalse((RECIPES / source).exists())
        self.assertEqual((ADDON / 'RecipeBook.java').read_text().count('MembraneProcessing.register(book);'), 1)
        loader = (RECIPES / 'CoreRecipeLoader.java').read_text()
        self.assertEqual(loader.count('MembraneProcessing.register(CoreChemistry.book(), CoreReagents.INSTANCE);'), 1)
        module = (ADDON / 'MembraneProcessing.java').read_text()
        self.assertEqual(Counter(machine for machine, _ in chemistry.PROCESS_CALL.findall(module)), {
            'CHEMICAL_BATH_RECIPES': 2,
            'BIOCHEMICAL_REACTION_RECIPES': 1, 'PHYSICAL_VAPOR_DEPOSITION_RECIPES': 1,
        })
        # The dry succinic acid charge accepts the same two dust types. Preserve the wet tool and selector.
        wet = module.split('special(FERMENTATION, BIOCHEMICAL_REACTION_RECIPES, "malic_acid", 400, VA[EV])',
                           1)[1].split('.register(', 1)[0]
        self.assertIn('.using(dust, inputs.eschericiaColi())', wet)
        self.assertIn('.feed(dust, Sugar)', wet)
        self.assertIn('.feedFluid(Water, 1000)', wet)
        self.assertNotIn('.circuit(', wet)
        registry = (chemistry.JAVA / 'electrochemistry/IonMembrane.java').read_text()
        grades = re.findall(r'add\((?:GTMaterials|Polymers)\.(\w+),', registry)
        assembly = (chemistry.JAVA / 'reaction/MembraneAssembly.java').read_text()
        workpieces = re.findall(r'\.coat\("(?:gtceu:)?(\w+)"', assembly)
        self.assertEqual(len(set(grades)), 20)
        self.assertCountEqual([path.replace('_', '') for path in workpieces], [name.lower() for name in grades])
        self.assertIn('ReactionRecipes.industrial(book, Group.MEMBRANE_ASSEMBLY)', module)
        self.assertIn('IonMembrane.of(material)', (ADDON / 'ReactionRecipes.java').read_text())
        self.assertIn('.consumeChance(Dimethylformamide.getFluid(1000), 1000)', module)
        self.assertIn('.consumeChance(new ItemStack(ChemicalHelper.getItem(TagPrefix.wireFine, CarbonNanotubes)), 8976)',
                      module)

    def test_deposition_and_water_treatment_keep_their_different_machine_requirements(self):
        self.assertIn('classified/ChemicalVaporDepositio.java', chemistry.RETIRED_LOADERS)
        self.assertFalse(chemistry.needs_inputs('VaporDeposition'))
        deposition = (ADDON / 'VaporDeposition.java').read_text()
        self.assertNotIn('book.recipe(', deposition)
        self.assertEqual(deposition.count('ReactionRecipes.industrial(book, Group.VAPOR_DEPOSITION)'), 1)
        self.assertIn('case CHEMICAL_VAPOR_DEPOSITION -> book.machine(ChemicalProcess.CHEMICAL_VAPOR_DEPOSITION)',
                      (ADDON / 'ReactionRecipes.java').read_text())
        water = (ADDON / 'WaterPurification.java').read_text()
        grades = ('Water', 'FilteredSater', 'OzoneWater', 'FlocculentWater', 'PHNeutralWater',
                  'ExtremeTemperatureWater', 'ElectricEquilibriumWater', 'DegassedWater', 'BaryonicPerfectionWater')
        items = re.search(r'grades = List\.of\((.*?)\);', water, re.S)[1]
        self.assertEqual(tuple(re.findall(r'\w+', items)), grades)
        self.assertIn("Character.toString('a' + tier - 1)", water)
        self.assertIn('special(WATER_TREATMENT, plant, path, 2400, 0)', water)
        self.assertIn('.feedFluid(grades.get(tier - 1), 1000)', water)
        self.assertIn('.yieldFluid(grades.get(tier).getFluid(900))', water)
        self.assertIn('.parameter("tier", tier)', water)

    def test_reaction_furnace_and_its_wet_intermediates_have_one_owner(self):
        self.assertIn('classified/ReactionFurnace.java', chemistry.RETIRED_LOADERS)
        self.assertFalse(chemistry.needs_inputs('ReactionFurnace'))
        furnace = (ADDON / 'ReactionFurnace.java').read_text()
        self.assertNotIn('book.recipe(', furnace)
        self.assertEqual(furnace.count('ReactionRecipes.industrial(book, Group.ROASTING)'), 1)
        for name in ('nitrated_triniite_compound_solution', 'actinium_oxalate_dust'):
            self.assertIn(('CHEMICAL_RECIPES', name),
                          chemistry.CATALOG_REPLACEMENTS['classified/ChemicaRreactor.java'])

    def test_pack_workpieces_extend_the_common_catalog_after_registration(self):
        bridge = (CORE_JAVA / 'common/recipe/CoreChemistry.java').read_text()
        self.assertEqual(bridge.count('Reactions.withPackMaterials('), 1)
        self.assertIn('GTOMaterials.TriniumCompound.getId()', bridge)
        self.assertIn('GTOItems.RAW_ALUMINUM.getId()', bridge)
        self.assertIn('book.catalog().group(group)', (ADDON / 'ReactionRecipes.java').read_text())
        self.assertFalse(chemistry.needs_inputs('Electrolysis'))
        self.assertNotIn('gtoceum_core:', (chemistry.JAVA / 'reaction/ElectrolysisReactions.java').read_text())

    def test_refinery_finishing_uses_the_catalog_without_a_second_fuel_pass(self):
        source = 'classified/DigestionTeatment.java'
        self.assertIn(source, chemistry.RETIRED_LOADERS)
        self.assertFalse((RECIPES / source).exists())
        loader = (RECIPES / 'classified/$ClassifiedRecipe.java').read_text()
        self.assertNotIn('DigestionTeatment.init()', loader)
        for name in ('Digestion', 'Cracking'):
            self.assertEqual(loader.count(f'cc.aoii.chemistry.recipe.{name}.register('), 1)
            self.assertNotIn('book.recipe(', (ADDON / f'{name}.java').read_text())
        bindings = (ADDON / 'ReactionRecipes.java').read_text()
        self.assertIn('case PLASMA -> FluidStorageKeys.PLASMA', bindings)
        for unit, paths in (('RefineryFinishing', ('naquadah_solution', 'xenoxene_mixture', 'enriched_xenoxene')),
                            ('ResinFeedstocks', ('silica_gel_base',)), ('Blending', ('rocket_fuel_h8n4c2o4',))):
            source = (chemistry.JAVA / 'reaction' / f'{unit}.java').read_text()
            for path in paths:
                self.assertIn(f'"{path}"', source)

    def test_mixer_keeps_pack_constraints_and_uses_only_the_catalog(self):
        self.assertIn('classified/Mixer.java', chemistry.RETIRED_LOADERS)
        self.assertFalse(chemistry.needs_inputs('Mixing'))
        self.assertNotIn('book.recipe(', (ADDON / 'Mixing.java').read_text())
        loader = (RECIPES / 'classified/$ClassifiedRecipe.java').read_text()
        self.assertNotIn('        Mixer.init();', loader)
        self.assertIn('        DimensionallyTranscendentMixer.init();', loader)
        self.assertEqual(loader.count('cc.aoii.chemistry.recipe.Mixing.register('), 1)
        self.assertIn('case DISCHARGED -> ChemicalPhases.ENERGY_RELEASE', (ADDON / 'ReactionRecipes.java').read_text())
        core = (CORE_JAVA / 'common/recipe/CoreChemistry.java').read_text()
        self.assertIn('if (conditions.zeroGravity()) recipe.addCondition(new GravityCondition(true))', core)
        self.assertIn('case FLUIX -> GTOMaterials.Fluix.getId()', core)

    def test_each_industrial_catalog_group_has_one_recipe_pass(self):
        catalog = (chemistry.JAVA / 'reaction/ReactionCatalog.java').read_text()
        groups = catalog.split('public enum Group {', 1)[1].split(';', 1)[0]
        expected = Counter(group.strip() for group in groups.split(',') if group.strip() != 'BASE')
        calls = Counter()
        for module in chemistry.PROCESSES.values():
            text = (ADDON / f'{module}.java').read_text()
            calls.update(re.findall(r'ReactionRecipes\.industrial\(book, Group\.([A-Z_]+)\);', text))
        self.assertEqual(calls, expected)

    def test_hatches_are_shared_and_core_registers_no_second_set(self):
        core = (DATA / 'GTOMachines.java').read_text()
        shared = (chemistry.JAVA / 'machine/ChemicalHatches.java').read_text()
        for path in chemistry.HATCHES:
            self.assertIn(f'{path.upper()} = ChemicalHatches.{path.upper()};', core)
            self.assertNotIn(f'machine("{path}",', core)
            self.assertIn(f'"{path}"', shared)
            self.assertFalse((RESOURCES / f'assets/gtoceum_core/blockstates/{path}.json').exists())
        self.assertIn('CATALYST_HATCH = ChemicalHatches.CATALYST;',
                      (CORE_JAVA / 'api/machine/part/GTOPartAbility.java').read_text())
        self.assertTrue((chemistry.JAVA / 'machine/water/TreatmentUnit.java').is_file())
        water = CORE_JAVA / 'common/machine/multiblock/water'
        stages = ''.join(p.read_text() for p in water.glob('*PurificationUnitMachine.java'))
        self.assertEqual(len(set(re.findall(r'super\(info, Purification.Stage\.(\w+)\)', stages))), 8)
        self.assertNotIn('prepareRecipe()', stages)

    def test_plants_are_bound_once_and_all_patterns_resolve(self):
        controllers = ''.join(p.read_text() for p in (DATA / 'machines').glob('*.java'))
        bindings = re.findall(r'CorePlants\.create\(IndustrialPlant\.(\w+),', controllers)
        self.assertCountEqual(bindings, list(chemistry.plants()))
        layout = chemistry.JAVA / 'machine/structure'
        structures = ''.join(p.read_text() for p in layout.glob('*Structures.java'))
        declarations = (layout / 'IndustrialPlant.java').read_text()
        self.assertEqual(len(chemistry.plants()), len(re.findall(r'(?m)^    \w+\("\w+",', declarations)))
        patterns = set(re.findall(r'\btemplate\("([^"]+)"', structures))
        self.assertIn('flotation_extension', patterns)
        self.assertIn('FlotationModule.piece(', (CORE_JAVA / 'common/chemistry/CorePlants.java').read_text())
        for path in patterns - {'flotation_extension'}:
            self.assertTrue((RESOURCES / f'gtoceum_core/pattern/{path}.mbs').is_file(), path)
        self.assertFalse(list(ASSETS.rglob('*.mbs')))
        self.assertFalse(list(ASSETS.rglob('worldgen')))
        self.assertFalse(list(ASSETS.rglob('bedrock_fluid')))

    def test_fittings_replace_only_the_designated_machine_shells(self):
        definitions = ''.join(p.read_text() for p in (DATA / 'machines').glob('MultiBlock*.java'))
        self.assertEqual(chemistry.plants()['DISSOLVING_TANK'][1],
                         ['DISSOLUTION_TREATMENT_RECIPES', 'DIGESTION_TREATMENT_RECIPES'])
        for field, (method, old_modes) in chemistry.PROCESS_FITTINGS.items():
            self.assertNotIn(field, chemistry.plants())
            machine = f'MachineEntry<MachineDefinition> {field} = ProcessFitting.{method}()'
            self.assertEqual(definitions.count(machine), 1)
            self.assertNotIn(f'MachineEntry<MultiblockMachineDefinition> {field} =', definitions)
            body = (f'    public static final MachineEntry<MultiblockMachineDefinition> {field} = '
                    f'multiblock("{chemistry.FITTING_PATHS.get(field, field.lower())}", "tank", factory)\n'
                    f'            .recipeTypes({", ".join(old_modes)})\n'
                    '            .tips(GTOMachineStories.Test)\n'
                    '            .workableCasingRenderer(shell, front).recipeFluid()\n'
                    '            .register();')
            changed = chemistry.process_fitting(field, body, old_modes)
            self.assertIn(machine, changed)
            self.assertNotIn('recipeFluid', changed)
            self.assertNotIn('recipeTypes', changed)
            with self.assertRaises(ValueError):
                chemistry.process_fitting(field, body, [])
        lid = RESOURCES / 'assets/gtoceum_core/models/block/machine/digestion_tank.json'
        self.assertNotIn('gtceu:fluid_area', lid.read_text())
        self.assertFalse((RECIPES / 'classified/DissolutionTreatment.java').exists())
        self.assertFalse(chemistry.needs_inputs('Dissolution'))
        self.assertNotIn('ProcessTanks.dissolve', (ADDON / 'StandaloneProcessing.java').read_text())

    def test_fuel_refinery_uses_complete_banks_without_duplicate_launch_fuel_recipes(self):
        layout = mbs.read(RESOURCES / 'gtoceum_core/pattern/fuel_refining_complex.mbs')
        self.assertEqual(sum(row.count('X') for layer in layout.aisles for row in layer), 168)
        self.assertIn('classified/FuelRefining.java', chemistry.RETIRED_LOADERS)
        self.assertFalse(chemistry.needs_inputs('Heating'))
        self.assertNotIn('FuelRefining.init();', (RECIPES / 'classified/$ClassifiedRecipe.java').read_text())
        self.assertNotIn('id("cryo_fuel")', (CORE_JAVA / 'api/space/SpaceRecipes.java').read_text())
        controller = (DATA / 'machines/MultiBlockB.java').read_text()
        self.assertIn('IndustrialPlant.FUEL_REFINING_COMPLEX, FuelRefineryMachine::new', controller)
        self.assertIn('gtoceum_core.refinery.install', controller)
        self.assertIn('case DIMENSIONALLY_TRANSCENDENT_PROSAIC_CATALYST -> '
                      'GTOMaterials.DimensionallyTranscendentProsaicCatalyst.getId()',
                      (CORE_JAVA / 'common/recipe/CoreChemistry.java').read_text())

    def test_cooling_section_stays_a_part_of_the_seeded_chamber(self):
        self.assertEqual(chemistry.plants()['CRYSTALLIZATION_CHAMBER'][1], ['CRYSTALLIZATION_RECIPES'])
        self.assertFalse(chemistry.needs_inputs('CrystalGrowth'))
        self.assertIn('classified/Crystallization.java', chemistry.RETIRED_LOADERS)
        self.assertNotIn('Crystallization.init();', (RECIPES / 'classified/$ClassifiedRecipe.java').read_text())
        bridge = (CORE_JAVA / 'common/recipe/CoreChemistry.java').read_text()
        self.assertIn('optional(CoreRecipes.soulShelf())', bridge)
        self.assertIn('optional(CoreRecipes.echoGrass())', bridge)
        self.assertFalse((RESOURCES / 'gtoceum_core/pattern/large_crystallization_chamber.mbs').exists())
        controller = (DATA / 'machines/MultiBlockG.java').read_text()
        self.assertIn('IndustrialPlant.CRYSTALLIZATION_CHAMBER, CrystallizationMachine::new', controller)
        self.assertIn('gtoceum_core.crystal.install', controller)
        casing = (chemistry.JAVA / 'machine/structure/SeparationStructures.java').read_text()
        self.assertEqual(casing.count('" aPa "'), 1)
        self.assertEqual(casing.count('parts.hatch(Hatch.PRECISION_COOLING)'), 1)
        self.assertIn('.inputItems(MultiBlockG.LARGE_CRYSTALLIZATION_CHAMBER.asItem(), 4)',
                      (RECIPES / 'classified/AssemblyLine.java').read_text())
        craft = (RECIPES / 'classified/Vanilla.java').read_text().split('id("large_crystallization_chamber")')[1]
        self.assertNotIn('MultiBlockG.CRYSTALLIZATION_CHAMBER.', craft.split(';')[0])

    def test_separator_has_three_rotor_banks_and_enough_room_for_the_cascade(self):
        patterns = RESOURCES / 'gtoceum_core/pattern'
        centrifuge = mbs.read(patterns / 'rare_earth_centrifugal.mbs')
        counts = Counter(''.join(row for layer in centrifuge.aisles for row in layer))
        self.assertEqual(counts['c'], 3 * 8)
        self.assertEqual(counts['b'] - 72 - 8 - 1, 8)  # free ports after glass and cascade
        self.assertEqual(chemistry.plants()['RARE_EARTH_CENTRIFUGAL'][1], ['RARE_EARTH_CENTRIFUGAL_RECIPES'])
        controller = (DATA / 'machines/MultiBlockA.java').read_text()
        self.assertIn('IndustrialPlant.RARE_EARTH_CENTRIFUGAL, RareEarthCentrifugeMachine::new', controller)
        path = 'comprehensive_tombarthite_processing_facility'
        self.assertFalse((patterns / f'{path}.mbs').exists())
        self.assertIn(f'fitting("{path}"', (CORE_JAVA / 'common/chemistry/ProcessFitting.java').read_text())
        line = (RECIPES / 'classified/AssemblyLine.java').read_text()
        craft = line.split(f'.recipeBuilder(CoreRecipes.id("{path}"))')[1].split('.save(')[0]
        self.assertIn('.outputItems(MultiBlockA.ADVANCED_RARE_EARTH_CENTRIFUGAL.asItem())', craft)
        self.assertIn('ResearchNode.require("rare_earth_processing")', craft)
        self.assertIn('GTOTagPrefix.NANITES, GTOMaterials.Enderium, 4', craft)

    def test_flotation_roof_and_aerator_replace_the_giant_tank(self):
        self.assertEqual(chemistry.plants()['INDUSTRIAL_FLOTATION_CELL'][1],
                         ['FLOTATING_BENEFICIATION_RECIPES'])
        patterns = RESOURCES / 'gtoceum_core/pattern'
        tower = mbs.read(patterns / 'industrial_flotation_cell.mbs')
        self.assertEqual((tower.char_dir, tower.string_dir, tower.aisle_dir), ('RIGHT', 'BACK', 'UP'))
        sockets = [(x, y, z) for y, layer in enumerate(tower.aisles)
                   for z, row in enumerate(layer) for x, name in enumerate(row) if name == 'E']
        self.assertEqual(tower.aisles[1][0].index('~'), 3)
        self.assertCountEqual(sockets, [(3, 8, 2), (2, 8, 3), (3, 8, 3), (4, 8, 3), (3, 8, 4)])
        self.assertFalse((patterns / 'giant_flotation_tank.mbs').exists())
        self.assertFalse((RECIPES / 'classified/FlotatingBeneficiation.java').exists())
        self.assertIn('gtoceum_core.flotation.install', (DATA / 'machines/MultiBlockA.java').read_text())
        assembly = (RECIPES / 'classified/AssemblyLineA.java').read_text()
        job = assembly.split('.recipeBuilder(CoreRecipes.id("flotation_cell_regulator_mega"))')[1].split('.save(')[0]
        self.assertIn('ResearchNode.require("laser_reaction_adjuster")', job)
        self.assertIn('.notConsumable(MultiBlockA.INDUSTRIAL_FLOTATION_CELL.asItem())', job)
        self.assertIn('.outputItems(MultiBlockH.GIANT_FLOTATION_TANK.asItem())', job)

    def test_one_dryer_keeps_both_modes_and_researched_fittings(self):
        self.assertEqual(chemistry.plants()['VACUUM_DRYING_FURNACE'][1],
                         ['VACUUM_DRYING_RECIPES', 'DEHYDRATOR_RECIPES'])
        factory = ('CoilCustomParallelMultiblockMachine.createParallelCoil(m -> {'
                   ' if (m.getRecipeType() == DEHYDRATOR_RECIPES) return ceil(900.0D); return 1; }, false, false)')
        field = f' VACUUM_DRYING_FURNACE = create({factory}).specialParallelizableTooltips().register();'
        neighbor = field.replace('VACUUM_DRYING_FURNACE', 'NEIGHBOR')
        result = machine_rewrites.vacuum_dryer('package example;\n' + field + '\n' + neighbor)
        self.assertIn(neighbor, result)
        self.assertEqual(result.count('VacuumDryerMachine::new'), 1)
        self.assertEqual(result.count('gtoceum_core.dryer.install'), 1)
        with self.assertRaises(ValueError):
            machine_rewrites.vacuum_dryer('package example;\n' + field.replace('900.0D', '500.0D'))
        actual = (DATA / 'machines/MultiBlockA.java').read_text()
        self.assertIn('CorePlants.create(IndustrialPlant.VACUUM_DRYING_FURNACE, VacuumDryerMachine::new)', actual)
        self.assertFalse((RECIPES / 'classified/VacuumDrying.java').exists())
        self.assertFalse(chemistry.needs_inputs('Dehydration'))
        patterns = RESOURCES / 'gtoceum_core/pattern'
        dryer = mbs.read(patterns / 'vacuum_drying_furnace.mbs')
        self.assertEqual(Counter(''.join(row for aisle in dryer.aisles for row in aisle)),
                         Counter({'A': 16, 'B': 24, 'C': 1, '~': 1, ' ': 3}))
        for file, part, research in (
                ('AssemblyLine', 'mega_vacuum_drying_furnace', 'laser_high_temp_thermal_processing'),
                ('AssemblyLineA', 'molecular_oscillation_dehydrator', 'laser_crushing_rotating')):
            self.assertFalse((patterns / f'{part}.mbs').exists())
            source = (RECIPES / f'classified/{file}.java').read_text()
            body = source.split(f'.recipeBuilder(CoreRecipes.id("{part}"))')[1].split('.save(')[0]
            self.assertIn(f'ResearchNode.require("{research}")', body)
            self.assertIn(f'.outputItems(MultiBlockB.{part.upper()}.asItem())', body)
            self.assertNotIn('.inputItems(MultiBlock', body)

    def test_leaching_assembly_preserves_research_without_consuming_controllers(self):
        for file, paths in [('classified/Assembler.java', ('digestion_tank', 'dissolving_tank')),
                            ('classified/AssemblyLineA.java', ('dissolution_core',))]:
            source = (RECIPES / file).read_text()
            for path in paths:
                head = f'.recipeBuilder(CoreRecipes.id("{path}"))'
                body = source.split(head)[1].split('.save(')[0]
                self.assertNotIn('.inputItems(MultiBlock', body)
                if path == 'dissolution_core':
                    self.assertIn('ResearchNode.require("laser_reaction_adjuster")', body)
                    self.assertIn('CustomTags.UIV_CIRCUITS, 4', body)
                    self.assertEqual(body.count('FluidStorageKeys.PLASMA'), 2)
                    self.assertEqual(body.count('.inputFluids('), 4)
                    self.assertNotIn('GTMachines.', body)
                elif path == 'digestion_tank':
                    self.assertIn('CustomTags.IV_CIRCUITS, 2', body)
                else:
                    self.assertIn('CustomTags.EV_CIRCUITS, 2', body)
                with self.assertRaises(ValueError):
                    chemical_equipment.apply(file, source.replace(head, ''))

    def test_plant_controllers_have_payable_component_lists(self):
        seen = set()
        for loader, crafts in chemical_equipment.COMPONENTS.items():
            source = (RECIPES / loader).read_text()
            self.assertEqual(chemical_equipment.apply(loader, source), source)
            line = 'AssemblyLine' in loader
            for name, parts in crafts.items():
                with self.subTest(name=name):
                    self.assertNotIn(name, seen)
                    seen.add(name)
                    body = source.split(f'.recipeBuilder(CoreRecipes.id("{name}"))')[1].split('.save(')[0]
                    self.assertEqual(tuple(re.findall(r'\.inputItems\((.*)\)', body)), parts)
                    self.assertLessEqual(len(parts) + body.count('.notConsumable('), 16 if line else 9)
                    self.assertLessEqual(body.count('.inputFluids('), 4 if line else 1)
                    self.assertEqual(body.count('ResearchNode.require('), int(line))
                    self.assertNotRegex(body, r'\.inputItems\((?:MultiBlock\w|GTMultiMachines|GCYMMachines)\.')
                    for part in parts:
                        if 'GTMachines.' in part:
                            self.assertRegex(part, r'^GTMachines\.(HULL|ROTOR_HOLDER|(?:HI_AMP_)?TRANSFORMER)')
                        count = re.search(r', (\d+)$', part)
                        self.assertTrue(count is None or 0 < int(count[1]) <= 64)
                    tool = chemical_equipment.TOOLS.get(name)
                    self.assertEqual(re.findall(r'\.notConsumable\((.*)\)', body), [tool] if tool else [])
        self.assertEqual(len(seen), 23)
        self.assertEqual(chemical_equipment.TOOLS, {
            'petrochemical_plant': 'MultiBlockA.CHEMICAL_PLANT.asItem()',
            'flotation_cell_regulator_mega': 'MultiBlockA.INDUSTRIAL_FLOTATION_CELL.asItem()'})

    def test_controller_rewrite_keeps_the_whole_process_and_rejects_bad_inputs(self):
        head = 'ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("petrochemical_plant"))'
        tail = '.inputFluids(a, 5).outputItems(b).EUt(8).duration(10).addCondition(gate).save(output);'
        parts = chemical_equipment.COMPONENTS['classified/Assembler.java']['petrochemical_plant']
        original = head + '.inputItems(old, 4)' + tail
        change = chemical_equipment.controller_components
        result = change(original, 'petrochemical_plant', parts)
        self.assertTrue(result.endswith(tail))
        self.assertEqual(result.count('.notConsumable('), 1)
        with self.assertRaises(ValueError):
            change(original, 'petrochemical_plant', parts + ('oneTooMany',))
        for unexpected in ('.inputItems(old).addCondition(gate)', '.inputFluids(a).inputItems(old)', ''):
            with self.assertRaises(ValueError):
                change(head + unexpected + tail, 'petrochemical_plant', parts)

    def test_hatch_upgrades_inherit_the_actual_hv_craft(self):
        source = (RECIPES / 'classified/Vanilla.java').read_text()
        rows = source.splitlines(keepends=True)
        base, upgrade = [next(row for row in rows if f'GtoceumCore.id("{name}")' in row)
                         for name in ('cleaning_maintenance_hatch', 'cleaning_configuration_maintenance_hatch')]
        self.assertIn('GTItems.FIELD_GENERATOR_HV', base)
        self.assertLess(source.index(base), source.index(upgrade))
        order = chemical_equipment.cleaning_hatch_order
        self.assertEqual(order(upgrade + '        neighbor();\n' + base), base + upgrade + '        neighbor();\n')
        self.assertEqual(order(base + upgrade), base + upgrade)
        for bad in (base, upgrade, upgrade + base + base, base + upgrade.replace('gtceu:cleaning_', 'other:')):
            with self.assertRaisesRegex(ValueError, 'cleaning hatch craft'):
                order(bad)

    def test_shaped_controller_hardware_and_outputs(self):
        file = 'classified/Vanilla.java'
        source = (RECIPES / file).read_text()
        self.assertEqual(chemical_equipment.apply(file, source), source)
        tiers = {'liquefaction_furnace': 'LV', 'reaction_furnace': 'MV', 'gas_compressor': 'LV',
                 'crystallization_chamber': 'MV', 'large_crystallization_chamber': 'UV',
                 'chemical_vapor_deposition': 'HV', 'large_cracker': 'UV'}
        self.assertEqual(set(tiers), set(chemical_equipment.HAND))
        for name, (*grid, parts) in chemical_equipment.HAND.items():
            self.assertEqual(len(grid), 3)
            self.assertEqual(set(''.join(grid)) - {' '}, set(parts))
            if name == 'large_cracker':
                self.assertEqual(grid, ['ABA', 'C C', 'ABA'])
                self.assertEqual(parts, {'A': 'GTItems.FIELD_GENERATOR_LuV.asItem()',
                                         'B': 'CustomTags.UV_CIRCUITS',
                                         'C': 'new MaterialEntry(TagPrefix.spring, GTMaterials.Naquadah)'})
            else:
                self.assertEqual(Counter(''.join(grid))['F'], 1)
                self.assertEqual(parts['F'], f'CustomTags.{tiers[name]}_CIRCUITS')
                self.assertIn('GTMachines.HULL', parts['D'])
            self.assertNotRegex(' '.join(parts.values()),
                                r'GTMachines\.(?:CHEMICAL_REACTOR|ELECTRIC_FURNACE|COMPRESSOR|AUTOCLAVE|EXTRACTOR)\[')
            with self.assertRaises(ValueError):
                chemical_equipment.apply(file, source.replace(f'GtoceumCore.id("{name}")', 'other'))

    def test_chemical_plant_and_complex_have_distinct_chamber_layouts(self):
        factory = 'CoilMultiblockMachine.createCoilMachine(false, false)'
        field = f' CHEMICAL_PLANT = multiblock("chemical_plant", "plant", {factory}).parallelizableTooltips().register();'
        neighbor = field.replace('CHEMICAL_PLANT', 'OTHER_PLANT')
        result = machine_rewrites.chamber_plant('package example;\n' + field + '\n' + neighbor)
        self.assertIn(neighbor, result)
        self.assertEqual(result.count('ChemicalPlantMachine::new'), 1)
        self.assertEqual(result.count('gtoceum_core.chamber.install'), 1)
        controllers = (DATA / 'machines/MultiBlockA.java').read_text()
        self.assertIn('CorePlants.create(IndustrialPlant.CHEMICAL_PLANT, ChemicalPlantMachine::new)', controllers)
        self.assertIn('gtoceum_core.chamber.install', controllers)
        factory = 'CoilCrossRecipeMultiblockMachine::createCoilParallel'
        field = f' CHEMICAL_COMPLEX = create({factory}).coilParallelTooltips().multipleRecipesTooltips().register();'
        neighbor = field.replace('CHEMICAL_COMPLEX', 'OTHER_COMPLEX')
        result = machine_rewrites.chamber_complex(field + '\n' + neighbor)
        self.assertIn(neighbor, result)
        self.assertEqual(result.count('ChemicalPlantMachine::complex'), 1)
        self.assertEqual(result.count('gtoceum_core.chamber.expand'), 1)
        self.assertEqual(result.count('.coilParallelTooltips()'), 2)
        self.assertIn('CorePlants.create(IndustrialPlant.CHEMICAL_COMPLEX, ChemicalPlantMachine::complex)', controllers)
        self.assertEqual(controllers.count('ChemicalPlantMachine::'), 2)

    def test_complex_has_two_independently_addressable_banks(self):
        pattern = mbs.read(RESOURCES / 'gtoceum_core/pattern/chemical_complex.mbs')
        self.assertEqual(pattern.aisle_dir, 'FRONT')
        self.assertEqual(len(pattern.aisles), 13)

        def positions(symbol):
            return [z for z, rows in enumerate(pattern.aisles) for row in rows for c in row if c == symbol]

        self.assertEqual(positions('L'), [12])
        sockets = positions('B')
        # The full machine fixture installs blue ports in these two groups of sockets.
        self.assertEqual(sockets[:5], [0] * 5)
        self.assertEqual(sockets[38:42], [12] * 4)
        self.assertGreaterEqual(sum(12 - z >= 6 for z in sockets), 16)
        self.assertGreaterEqual(sum(12 - z < 6 for z in sockets), 16)

    def test_complex_components_keep_process_gates(self):
        source = (RECIPES / 'classified/AssemblyLine.java').read_text()
        parts = chemical_equipment.COMPONENTS['classified/AssemblyLine.java']['large_chemical_plant']

        def rewrite(text):
            return chemical_equipment.controller_components(text, 'large_chemical_plant', parts)

        self.assertEqual(rewrite(source), source)
        head = '.recipeBuilder(CoreRecipes.id("large_chemical_plant"))'
        body = source.split(head)[1].split('.save(')[0]
        self.assertNotIn('GTMultiMachines.', body)
        self.assertIn('CustomTags.UEV_CIRCUITS, 4', body)
        self.assertIn('GTItems.FLUID_REGULATOR_UHV, 8', body)
        self.assertEqual(body.count('.inputFluids('), 3)
        self.assertIn('.outputItems(MultiBlockA.CHEMICAL_COMPLEX.asItem())', body)
        self.assertIn('ResearchNode.require("laser_reaction_adjuster")', body)
        self.assertIn('.EUt(1966080)', body)
        self.assertIn('.duration(800)', body)
        for invalid in ('', source + head, head + '.inputFluids(a).inputItems(b).outputItems(c).save(output);'):
            with self.assertRaises(ValueError):
                rewrite(invalid)

    def test_chamber_controls_and_wait_reasons_are_translated(self):
        schedule = (chemistry.JAVA / 'machine/ChamberSchedule.java').read_text()
        states = re.search(r'public enum State \{([^}]+)}', schedule)[1].split(',')
        expected = {'state.' + state.strip().lower() for state in states}
        panel = (CORE_JAVA / 'common/chemistry/ChamberPanel.java').read_text()
        panel += (CORE_JAVA / 'common/chemistry/ChamberInformation.java').read_text()
        panel += (CORE_JAVA / 'common/chemistry/ChamberStock.java').read_text()
        charge = (CORE_JAVA / 'common/chemistry/ChamberCharge.java').read_text()
        panel += charge
        expected.update(re.findall(r'line\(result, "(\w+)",', charge))
        expected.update(key for key in re.findall(r'KEY \+ "([\w.]+)"', panel) if not key.endswith('.'))
        expected.update({'install', 'forward', 'reverse'})
        for kind, name in re.findall(r'\b(action|number|toggle)\((?:sync, )?"(\w+)"', panel):
            expected.update({name + '_on', name + '_off'} if kind == 'toggle' else {name})
            expected.add(name + '_hint')
        prefix = 'gtoceum_core.chamber.'
        parameters = []
        for locale in ('en_us', 'zh_cn'):
            lang = read_json(ROOT / 'localization/gtoceum_core' / f'{locale}.json')
            actual = {key[len(prefix):] for key, value in lang.items() if key.startswith(prefix) and value}
            self.assertEqual(expected, actual, locale)
            parameters.append({key: lang[prefix + key].count('%s') for key in actual})
        self.assertEqual(parameters[0], parameters[1])

    def test_equipment_models_names_and_drops(self):
        root = ASSETS / 'assets/gregtech_chemistry'
        extra = ASSETS / 'standalone/assets/gregtech_chemistry'
        langs = [merged('gregtech_chemistry', lang) for lang in ('en_us', 'zh_cn')]
        standalone = (ADDON / 'StandaloneProcessing.java').read_text()
        controllers = set(re.findall(r'\.multiblock\("(\w+)"', standalone))
        self.assertEqual(controllers, {'process_plant', 'heated_reactor', 'electrochemical_cell'})
        metadata = read_json(ASSETS / 'standalone/pack.mcmeta')['pack']
        for lang in langs:
            self.assertTrue(lang[metadata['description']['translate']])
        pickaxe = read_json(ASSETS / 'data/minecraft/tags/block/mineable/pickaxe.json')['values']
        for name in controllers:
            self.assertIn({'id': f'gregtech_chemistry:{name}', 'required': False}, pickaxe)
            for folder in ('models/block/machine', 'models/item', 'items', 'blockstates'):
                self.assertFalse((root / folder / f'{name}.json').exists(), name)
                self.assertTrue((extra / folder / f'{name}.json').is_file(), name)
            model = read_json(extra / 'models/block/machine' / f'{name}.json')
            self.assertEqual(model['machine'], f'gregtech_chemistry:{name}')
        for name in chemistry.HATCHES:
            self.assertIn(f'gregtech_chemistry:{name}', pickaxe)
        blocks = set(chemistry.HATCHES) | controllers
        blocks.update(f'{tier}_{machine}' for machine, tiers in COMPACT_MACHINES.items() for tier in tiers)
        items = set()
        for field, kind in chemistry.equipment().items():
            name = field.lower()
            if kind == 'Component':
                items.add(name)
            else:
                blocks.add(name)
                loot = read_json(ASSETS / f'data/gregtech_chemistry/loot_table/blocks/{name}.json')
                self.assertEqual(loot['pools'][0]['entries'][0]['name'], f'gregtech_chemistry:{name}')
        for name in items | blocks:
            form = 'block' if name in blocks else 'item'
            for lang in langs:
                self.assertTrue(lang.get(f'{form}.gregtech_chemistry.{name}'), name)
            source = extra if name in controllers else root
            self.assertTrue((source / f'items/{name}.json').is_file(), name)
            if name in blocks:
                self.assertTrue((source / f'blockstates/{name}.json').is_file(), name)
        for source in (root, extra):
            for path in source.rglob('*.json'):
                if path.relative_to(source).parts[0] not in ('blockstates', 'items', 'models'):
                    continue
                data = read_json(path)
                self.assertNotIn('gtoceum_core:', str(data), path.name)
                for ref in re.findall(r'"(?:model|parent)":\s*"gregtech_chemistry:([^"]+)"', path.read_text()):
                    self.assertTrue((source / f'models/{ref}.json').is_file() or (root / f'models/{ref}.json').is_file(),
                                    (path.name, ref))
                for ref in data.get('textures', {}).values():
                    if ref.startswith('gregtech_chemistry:'):
                        self.assertTrue((root / 'textures' / (ref.split(':')[1] + '.png')).is_file(), ref)
        for path, *_ in chemistry.process_types().values():
            for lang in langs:
                self.assertTrue(lang.get(f'recipe_type.gregtech_chemistry.{path}'), path)
        for fluid in chemistry.INDUSTRIAL:
            for suffix in ('still', 'flow'):
                sprite = root / f'textures/block/fluid/{fluid}_{suffix}.png'
                self.assertTrue(sprite.is_file(), sprite)
                self.assertIn('animation', read_json(sprite.with_suffix('.png.mcmeta')))

    def test_compact_equipment_models_and_controls(self):
        root = ASSETS / 'assets/gregtech_chemistry'
        states = ('idle', 'working', 'waiting', 'suspend')
        pickaxe = read_json(ASSETS / 'data/minecraft/tags/block/mineable/pickaxe.json')['values']
        machines = [(tier, machine) for machine, tiers in COMPACT_MACHINES.items() for tier in tiers]
        for tier, machine in machines:
            name = f'{tier}_{machine}'
            self.assertIn(f'gregtech_chemistry:{name}', pickaxe)
            model = read_json(root / f'models/block/machine/{name}.json')
            self.assertEqual(model['machine'], f'gregtech_chemistry:{name}')
            for state in states:
                ref = model['variants'][f'recipe_logic_status={state}']['model']
                self.assertTrue(ref.startswith(f'gtceu:block/machine/{tier}_'))
                if (GREGTECH / 'src').is_dir():
                    part = GREGTECH / f'src/generated/resources/assets/gtceu/models/{ref.split(":")[1]}.json'
                    self.assertTrue(part.is_file(), part)
        keys = ('hint', 'liquid_hint', 'preview', 'temperature', 'pressure', 'vacuum', 'rating', 'window',
                'cold', 'hot', 'low_pressure', 'high_pressure', 'incompatible', 'fastest')
        for locale in ('en_us', 'zh_cn'):
            lang = merged('gregtech_chemistry', locale)
            for machine in COMPACT_MACHINES:
                self.assertTrue(lang[f'recipe_type.gregtech_chemistry.{machine}'])
                self.assertTrue(lang[f'gregtech_chemistry.machine.{machine}'])
            for key in keys:
                self.assertTrue(lang[f'gregtech_chemistry.vessel.{key}'], (key, locale))
            self.assertEqual(lang['gregtech_chemistry.vessel.rating'].count('%s'), 3)
            self.assertEqual(lang['gregtech_chemistry.vessel.fastest'].count('%s'), 3)

    def test_chemical_block_material_maps(self):
        root = ASSETS / 'assets/gregtech_chemistry/textures/block'
        files = {p.relative_to(root).with_suffix('') for p in root.rglob('*.png')}
        colors = {p for p in files if p.parts[0] != 'fluid' and not p.name.endswith(('_n', '_s'))}
        self.assertTrue(colors)
        for suffix in ('_n', '_s'):
            expected = {p.with_name(p.name + suffix) for p in colors}
            maps = {p for p in files if p.name.endswith(suffix)}
            self.assertEqual(maps, expected)
            for path in maps:
                with (root / path.with_suffix('.png')).open('rb') as image:
                    header = image.read(24)
                self.assertEqual(header[:8], b'\x89PNG\r\n\x1a\n', path)
                self.assertEqual(header[16:24], (32).to_bytes(4, 'big') * 2, path)

    def test_moved_renderer_textures_include_overrides(self):
        casing = next(name.lower() for name, kind in chemistry.equipment().items() if kind == 'Casing')
        for field in ('textures', 'texture_overrides'):
            model = {field: {'all': f'gtoceum_core:block/casings/{casing}', 'side': 'gtceu:block/stone'}}
            self.assertEqual(chemistry.bind_model(model)[field],
                             {'all': f'gregtech_chemistry:block/{casing}', 'side': 'gtceu:block/stone'})
        for path in (RESOURCES / 'assets/gtoceum_core/models/block/machine').glob('*.json'):
            text = path.read_text()
            if 'gtoceum_core:block/' in text:
                self.assertEqual(json.loads(text), chemistry.bind_model(json.loads(text)), path.name)

    def test_reactor_hardware_is_conserved_across_batch_and_hand_crafts(self):
        source = (ADDON / 'ReactorCrafts.java').read_text()
        shape = re.search(r'addShapedRecipe\([^;]*?id, machine, ([^;]+)\);', source)[1]
        bindings = dict(re.findall(r"'(\w)', (\w+)", shape))
        hand = Counter(bindings[key] for row in re.findall(r'"(\w+)"', shape) for key in row)
        self.assertEqual(hand, Counter('hull motor rotor pipe cable circuit'.split()))
        count = int(re.search(r'outputItems\(machine.copyWithCount\((\d+)\)', source)[1])
        self.assertEqual(count, 4)
        batch = Counter()
        for name, amount in re.findall(r'\.inputItems\((\w+), (\d+)\)', source):
            batch[name] += int(amount)
        self.assertEqual(batch.pop('circuit'), 2)
        del hand['circuit']
        self.assertEqual(batch, {name: count * amount for name, amount in hand.items()})

    def test_ordinary_reactors_get_optional_logic_before_gt_modifiers(self):
        gt = GREGTECH / 'src/main/java/com/gregtechceu/gtceu'
        if not gt.is_dir():
            self.skipTest('Requires the GT8 fork')
        provider = (gt / 'api/addon/ChemistryProvider.java').read_text()
        self.assertIn('owner == null ? new RecipeLogic() : owner.createReactorLogic()', provider)
        single = (gt / 'common/data/GTMachines.java').read_text()
        self.assertEqual(single.count('ChemistryProvider::reactorLogic'), 1)
        self.assertRegex(single, r'GTRecipeTypes.CHEMICAL_RECIPES\)\s*\.recipeLogic\(ChemistryProvider::reactorLogic\)')
        multi = (gt / 'common/data/machines/GTMultiMachines.java').read_text()
        vessel = multi.split('.multiblock("large_chemical_reactor",', 1)[1].split('.register();', 1)[0]
        self.assertRegex(vessel, r'chemistry == null \? new WorkableElectricMultiblockMachine\(info\) :\s*'
                                 r'chemistry.createLargeReactor\(info\)')
        self.assertIn('chemistry.largeReactorPattern(definition)', vessel)
        self.assertIn('blocks(CASING_PTFE_INERT.get()).setMinGlobalLimited(10)', vessel)
        self.assertIn('OC_PERFECT_SUBTICK).getModifier(machine, recipe), BATCH_MODE', vessel)
        self.assertIn('new WorkableElectricMultiblockMachine(info, createReactorLogic())', provider)
        ulv = (CORE_JAVA / 'api/registry/MachineRegisterUtils.java').read_text()
        self.assertRegex(ulv, r'recipeType == GTRecipeTypes.CHEMICAL_RECIPES\s*\? '
                              r'new SimpleTieredMachine\(info, tier, ChemistryProvider.reactorLogic\(\)')
        host = (gt / 'api/machine/feature/IRecipeLogicMachine.java').read_text()
        self.assertLess(host.index('setup.prepareRecipe(recipe)'), host.index('recipe = doModifyRecipe('))

    def test_ordinary_reactor_settings_are_bilingual(self):
        keys = ('current defaults either empty fastest fixed forward hint lined needs_lining pipe pressure '
                'ptfe reverse steel temperature title walls').split()
        for lang in ('en_us', 'zh_cn'):
            messages = merged('gregtech_chemistry', lang)
            for key in keys:
                text = messages[f'gregtech_chemistry.reactor.{key}']
                self.assertTrue(text.strip())
                placeholders = 2 if key in ('current', 'fastest', 'forward', 'reverse', 'lined', 'steel') else int(key == 'walls')
                self.assertEqual(text.count('%s'), placeholders, (lang, key))
            pack = read_json(ROOT / f'localization/gtoceum_core/{lang}.json')
            self.assertIn('K', pack['gtoceum_core.chamber.plant_hint'])

    def test_native_fallback_and_pack_conditions(self):
        gt = GREGTECH / 'src/main/java/com/gregtechceu/gtceu'
        if not gt.is_dir():
            self.skipTest('Requires the GT8 fork')
        crafts = (gt / 'data/recipe/misc/MetaTileEntityLoader.java').read_text()
        self.assertRegex(crafts, r'if \(chemistry == null\) chemicalReactors\(provider\);\s*'
                                 r'else chemistry.addReactorCrafts\(provider, MetaTileEntityLoader::chemicalReactors\);')
        self.assertEqual(crafts.count('registerMachineRecipe(provider, GTMachines.CHEMICAL_REACTOR,'), 1)
        self.assertIn('GTMachines.CHEMICAL_REACTOR, "GRG", "WEW", "CMC"', crafts)
        self.assertEqual((chemistry.JAVA / 'ChemistryAddon.java').read_text().count('ReactorCrafts.tiered(output);'), 1)
        self.assertEqual((chemistry.JAVA / 'ChemistryAddon.java').read_text().count('ReactorCrafts.large(output);'), 1)
        fallback = crafts.split('private static void chemicalReactors(RecipeOutput provider) {', 1)[1].split('}', 1)[0]
        self.assertEqual(crafts.count('"large_chemical_reactor"'), 1)
        self.assertIn('GTMultiMachines.LARGE_CHEMICAL_REACTOR.asStack(), "CRC", "PMP", "CHC"', fallback)
        self.assertIn('CustomTags.HV_CIRCUITS', fallback)
        self.assertIn('GTMaterials.Polytetrafluoroethylene', fallback)
        early = (ADDON / 'ReactorCrafts.java').read_text().split('public static void large(', 1)[1].split('}', 1)[0]
        self.assertIn('GTMultiMachines.LARGE_CHEMICAL_REACTOR.asStack(), "CRC", "PMP", " H "', early)
        self.assertIn('CIRCUIT.get(MV)', early)
        self.assertIn('TagPrefix.pipeNormalFluid, GTMaterials.Steel', early)
        source = (gt / 'common/data/GTRecipes.java').read_text()
        self.assertRegex(source, r'if \(chemistry == null\) ChemistryRecipes.init\(consumer\);\s*'
                                 r'else chemistry.addChemicalRecipes\(consumer\);')
        self.assertRegex(source, r'if \(chemistry == null\) FuelRecipes.init\(consumer\);\s*'
                                 r'else chemistry.addGeneratorFuels\(consumer, FuelRecipes::init\);')
        fallback = (gt / 'data/recipe/serialized/chemistry/ChemistryRecipes.java').read_text()
        base = ADDON / 'base'
        new = (base / 'BaseChemistry.java').read_text()
        self.assertNotIn('GAS_COLLECTOR_RECIPES', new + fallback)
        self.assertEqual(source.count('DefaultAtmospheres.init(consumer);'), 1)
        air = (gt / 'data/recipe/misc/DefaultAtmospheres.java').read_text()
        self.assertIn('if (OreGenerationProvider.get().suppliesDefaultVeins()) return;', air)
        self.assertEqual(air.count('GAS_COLLECTOR_RECIPES.recipeBuilder('), 3)
        groups = re.findall(r'(\w+)\.init\(provider\);', fallback)
        self.assertTrue(groups)
        # The addon replaces these complete GT8 loaders through ReactionRecipes.base.
        for moved in ('RareEarthRecipes', 'PlatGroupMetalsRecipes', 'PetrochemRecipes', 'PolymerRecipes',
                      'AcidRecipes', 'DistillationRecipes', 'LCRCombined', 'NaquadahRecipes', 'GemSlurryRecipes',
                      'SeparationRecipes', 'TitaniumRecipes'):
            self.assertIn(moved, groups)
            groups.remove(moved)
        self.assertEqual(re.findall(r'(\w+)\.init\(provider\);', new), groups)
        self.assertEqual(new.count('commonProcesses(provider);'), 1)
        self.assertEqual(new.count('ReactionRecipes.base(provider);'), 1)
        self.assertEqual(set(groups), {p.stem for p in base.glob('*.java')} - {'BaseChemistry'})
        for path in chemistry.JAVA.rglob('*.java'):
            text = path.read_text()
            self.assertNotIn('com.gregtechceu.gtceu.data.recipe.serialized.chemistry.', text, path.name)
            self.assertNotIn('dev.gtoceum.core.', text, path.name)
        self.assertFalse((RECIPES / 'classified/FuelCellFuel.java').exists())
        bridge = (CORE_JAVA / 'common/recipe/CoreChemistry.java').read_text()
        for condition in ('HeatCondition', 'VacuumCondition', 'CoreRecipes.fuels()'):
            self.assertIn(condition, bridge)
        groups = {group for group in chemistry.PROCESSES.values() if chemistry.needs_inputs(group)}
        reagents = (CORE_JAVA / 'common/recipe/CoreReagents.java').read_text()
        self.assertEqual(set(re.findall(r'\b(\w+)\.Inputs\b', reagents)), groups)
        for name in groups:
            text = (ADDON / f'{name}.java').read_text()
            if name == 'RareEarthProcessing':
                self.assertEqual(text.count('register(book, null);'), 1)
                self.assertEqual(text.count('engraving(book, inputs);'), 1)
                self.assertIn('for (var column : book.catalog().resins())', text)
                self.assertIn('engraving(LARGE_CHEMICAL_RECIPES, dust, column)', text)
                self.assertIn('engraving(LASER_ENGRAVER_RECIPES, inputs.nanites(), column)', text)
                self.assertIn('engraving(inputs.engravingArray(), inputs.nanites(), column)', text)
                self.assertIn('.feed(carrier, Carbon).using(lens, NetherStar)', text)
                self.assertIn('special(RESIN_ENGRAVING, type, column.engravingPath()', text)
                self.assertNotIn('extraction_nano_resin_a_', text)
                self.assertNotIn('break_down_extracted_nano_resin_', text)
            elif name == 'Electroplating':
                # Both installations use one catalog loop. Only pack workpieces need the extra bindings.
                self.assertEqual(text.count('register(book, null);'), 1)
                self.assertEqual(text.count('for (var program : book.catalog().electrodes())'), 1)
                self.assertIn('if (program.requiresPack() && inputs == null) continue;', text)
                self.assertEqual(text.count('.half(program.transfer())'), 1)
            elif 'void register(RecipeBook book)' in text:
                self.assertEqual(len(re.findall(r'(?m)^ +register\(book\);', text)), 1, name)

    def test_stellaris_industrial_fluids_never_contribute_to_water(self):
        integration = ADDON.parent / 'integration/stellaris'
        materials = (integration / 'StellarisMaterials.java').read_text()
        for source, target in (('oil', 'oil'), ('diesel', 'diesel'), ('fuel', 'rocket_fuel'),
                               ('oxygen', 'oxygen'), ('hydrogen', 'hydrogen')):
            self.assertIn(f'"{source}", gt("{target}")', materials)
        for name in ('blue_liquid', 'astrum_liquidus'):
            self.assertIn(f'"{name}", Chemistry.id("{name}")', materials)
        self.assertIn('fluids.put("flowing_" + name, target.withPrefix("flowing_"))', materials)
        # Drop only Stellaris's file. Water contributions from every other pack still apply.
        source = (integration / 'StellarisIntegration.java').read_text()
        self.assertIn('excluded.add(Identifier.withDefaultNamespace("tags/fluid/water.json"))', source)
        self.assertIn('MaterialData.register("stellaris", targets, excluded, structures)', source)
        self.assertFalse((ASSETS / 'stellaris/data/minecraft/tags/fluid/water.json').exists())

    def test_native_reactor_items_keep_gt8_fallback_and_apple_material_data(self):
        base = (ADDON / 'base/ReactorRecipes.java').read_text()
        source = (ADDON.parent / 'reaction/ReactorItems.java').read_text()
        recipes = ['glistening_melon_slice', 'golden_carrot', 'magma_cream', 'ghast_tear_separation',
                   'gelled_toluene', 'tnt_from_toluene', 'itnt_from_toluene', 'dynamite']
        self.assertCountEqual(recipes, re.findall(r'run\(REACTOR, "(\w+)"', source))
        for key in recipes:
            self.assertNotIn(f'recipeBuilder("{key}")', base)
        for key in ('golden_apple', 'notch_apple'):
            body = base.split(f'special(WORKPIECE, CHEMICAL_RECIPES, "{key}",', 1)[1].split('.register(', 1)[0]
            self.assertIn('.materialInfo()', body)
        self.assertIn('.feed(color.getTag())', base)
        native = GREGTECH / 'src/main/java/com/gregtechceu/gtceu/data/recipe'
        if native.is_dir():
            fallback = (native / 'serialized/chemistry/ReactorRecipes.java').read_text()
            for key in recipes:
                self.assertIn(f'CHEMICAL_RECIPES.recipeBuilder("{key}")', fallback)
            canner = (native / 'misc/MachineRecipeLoader.java').read_text()
            dose = canner.split('recipeBuilder("pack_paracetamol")', 1)[1].split('.save(', 1)[0]
            self.assertIn('.inputItems(dust, Paracetamol, 16)', dose)
            self.assertIn('.outputItems(GTItems.PARACETAMOL_PILL.asStack(16))', dose)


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
