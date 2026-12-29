# SPDX-License-Identifier: MIT
import json
import re
import unittest

from audit.vein_origins import feature_materials, host_config, materials, meteorite_ores, ore_id, pairs, specimens
from port import mineralogy
from port.common import CORE_JAVA, GREGTECH, RESOURCES
from port.recipe_rewrites import mineral_ores


class OreConversionTests(unittest.TestCase):
    def test_ore_identities_are_shared(self):
        for original, target in [('Tungstate', 'wolframite'), ('TricalciumPhosphate', 'phosphorite')]:
            self.assertEqual(mineralogy.ORE_REPLACEMENTS[original], target)
            material = f'gregtech_mineralogy:{mineralogy.ORE_REPLACEMENTS[original]}'
            self.assertEqual(ore_id('mars_stone', material), f'gregtech_mineralogy:mars_stone_{target}_ore')
            self.assertEqual(ore_id('stone', material), f'gregtech_mineralogy:{target}_ore')

    def test_processing_keeps_the_chemicals(self):
        source = '''package test;
        ore(80, Tungstate)
        .inputItems(TagPrefix.dust, GTMaterials.Tungstate, 7)
        .outputItems(TagPrefix.ore, GTMaterials.TricalciumPhosphate, 80)
        .outputItems(TagPrefix.dustImpure, GTMaterials.TricalciumPhosphate)
        .outputItems(TagPrefix.dust, GTMaterials.TricalciumPhosphate)
        .inputItems(TagUtils.createCItemTag("ores/tungstate"))
        new Material[] { GTMaterials.Tungstate, GTMaterials.TricalciumPhosphate }'''
        result = mineral_ores(source)
        self.assertEqual(result.count('Minerals.WOLFRAMITE'), 2)
        self.assertEqual(result.count('Minerals.PHOSPHORITE'), 3)
        self.assertIn('"ores/wolframite"', result)
        self.assertIn('TagPrefix.dust, GTMaterials.Tungstate, 7', result)
        self.assertIn('TagPrefix.dust, GTMaterials.TricalciumPhosphate)', result)
        self.assertEqual(mineral_ores(result), result)

    def test_space_essence_uses_the_seed_directly(self):
        recipes = CORE_JAVA / 'data/recipe/classified'
        incubator = (recipes / 'Incubator.java').read_text()
        space = incubator.split('CoreRecipes.id("space_essence")', 1)[1].split('.save(', 1)[0]
        adapter = (CORE_JAVA / 'common/recipe/CoreChemistry.java').read_text()
        self.assertIn('case ESSENCE_SEED -> GTOItems.ESSENCE_SEED.getId()', adapter)
        self.assertFalse((recipes / 'Mixer.java').exists())
        self.assertIn('.inputItems(GTOItems.ESSENCE_SEED)', space)
        self.assertIn('.outputItems(GTOItems.SPACE_ESSENCE)', space)
        self.assertNotRegex(incubator + (CORE_JAVA / 'common/data/GTOItems.java').read_text(),
                            r'(?i)vein(?:_end)?_essence|certus_quartz_essence')
        self.assertFalse((RESOURCES / 'data/gtoceum_core/tags/item/vein_essence.json').exists())

    def test_mine_controllers_have_no_ore_recipe_maps(self):
        data = CORE_JAVA / 'common/data'
        machines = (data / 'machines/MultiBlockA.java').read_text()
        for field, factory in [('VOID_MINER', 'outpost'), ('LARGE_VOID_MINER', 'regional')]:
            definition = machines.split(f' {field} = ', 1)[1].split('.register()', 1)[0]
            self.assertIn(f'MineController::{factory}', definition)
            self.assertEqual(re.findall(r'\.recipeTypes\((.*?)\)', definition), ['GTORecipeTypes.DUMMY_RECIPES'])
            self.assertIn('.noRecipeModifier()', definition)
            for part in ('INPUT_ENERGY', 'IMPORT_ITEMS', 'EXPORT_ITEMS', 'IMPORT_FLUIDS', 'MAINTENANCE'):
                self.assertIn(f'abilities({part})', definition)
        self.assertNotRegex((data / 'GTORecipeTypes.java').read_text(), r'(RANDOM_ORE|LARGE_VOID_MINER)_RECIPES')
        self.assertFalse((CORE_JAVA / 'data/recipe/classified/LargeVoidMiner.java').exists())


@unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
class MineralCatalogTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        root = mineralogy.RESOURCES / 'veins'
        cls.veins = {path.relative_to(root).with_suffix('').as_posix(): json.loads(path.read_text())
                     for path in root.rglob('*.json')}
        folder = mineralogy.RESOURCES / 'assets/gregtech_mineralogy/lang'
        cls.labels = [json.loads((folder / f'{locale}.json').read_text(encoding='utf-8'))
                      for locale in ('en_us', 'zh_cn')]

    def test_specimens_and_translations(self):
        source = (mineralogy.JAVA.parent / 'Specimens.java').read_text(encoding='utf-8')
        entries = re.findall(r'^\s+(?:gem|dust)\("(\w+)", 0x[0-9a-f]{6}, [A-Z_]+(?:, 0x[0-9a-f]{6})?\);',
                             source, re.M)
        self.assertEqual(len(set(entries)), 213)
        self.assertEqual(len(set(entries)), len(entries))
        names = set(entries) | {'fluorite', 'phosphorite', 'wolframite', 'manganese_ii_chloride', 'cheese'}
        self.assertNotIn('iolite', names)
        for lang in self.labels:
            prefix = 'material.gregtech_mineralogy.'
            self.assertEqual({key[len(prefix):] for key in lang if key.startswith(prefix)}, names)
            self.assertTrue(all(lang[prefix + name].strip() for name in names))
        self.assertEqual(self.labels[0]['item.gregtech_mineralogy.cordierite_gem'], 'Iolite')
        for key, en, zh in [('salt', 'Halite', '石盐'), ('rock_salt', 'Sylvite', '钾石盐'),
                            ('saltpeter', 'Niter', '钾硝石'), ('yellow_limonite', 'Limonite', '褐铁矿')]:
            self.assertEqual([lang[f'material.gtceu.{key}.ore'] for lang in self.labels], [en, zh])
            self.assertFalse(any(f'material.gtceu.{key}' in lang for lang in self.labels))

    def test_field_hints_and_pocket_translations(self):
        hints = {name: v['generator']['hint'] for name, v in self.veins.items() if 'hint' in v['generator']}
        self.assertEqual(hints['alfheim/agate'], 'mineralogy.hint.dreamwood')
        self.assertEqual(hints['overworld/galena'], 'mineralogy.hint.lead')
        self.assertEqual(hints['overworld/zinc'], hints['overworld/franklinite'])
        for lang in self.labels:
            self.assertEqual(set(hints.values()), {k for k in lang if k.startswith('mineralogy.hint.')})
            for key in [*hints.values(), 'mineralogy.uv.hint']:
                self.assertTrue(lang[key].strip(), key)
            for reaction in ('green', 'orange_red', 'violet', 'none'):
                self.assertEqual(lang['mineralogy.uv.' + reaction].count('%s'), 1)
            for key, args in [('mineralogy.pocket', 4), ('mineralogy.collectible', 2)]:
                self.assertCountEqual(re.findall(r'%(\d+)\$s', lang[key]), map(str, range(1, args + 1)))

    def test_only_assigned_minerals_generate(self):
        targets = {key: materials(vein) for key, vein in self.veins.items()}
        ores = set().union(*targets.values())
        self.assertTrue(ores.isdisjoint({'gtceu:tungstate', 'gtceu:tricalcium_phosphate'}))
        features = {mat for ids in feature_materials().values() for mat in ids}
        self.assertEqual(len(ores & specimens()), 206)
        self.assertEqual((ores | features) & specimens(), specimens())
        self.assertEqual({key for key in ores - specimens() if key.startswith('gregtech_mineralogy:')},
                         {'gregtech_mineralogy:cheese', 'gregtech_mineralogy:wolframite',
                          'gregtech_mineralogy:fluorite', 'gregtech_mineralogy:phosphorite'})
        self.assertEqual({key for key, ids in targets.items() if 'gregtech_mineralogy:phosphorite' in ids},
                         {d + '/phosphate' for d in ('barnarda_c', 'mars', 'overworld', 'pluto', 'titan')})
        scheelite = {key for key, ids in targets.items() if 'gregtech_mineralogy:wolframite' in ids}
        self.assertEqual(scheelite, {d + '/tungsten' for d in ('ceres', 'end', 'glacio', 'mars')})
        for key in scheelite:
            self.assertTrue({'gtceu:scheelite', 'gtceu:lithium'} <= targets[key])
        for key, minerals in targets.items():
            if 'gregtech_mineralogy:phosphorite' in minerals:
                self.assertIn('gtceu:apatite', minerals, key)

    def test_meteorite_ore_hosts(self):
        self.assertNotIn('meteorites', host_config())
        blocks = meteorite_ores(self.veins)
        self.assertFalse(any(k.endswith(('tungstate_ore', 'tricalcium_phosphate_ore')) for k in blocks))
        grid = set().union(*(pairs(vein) for vein in self.veins.values()))
        features = {('stone', mat) for ids in feature_materials().values() for mat in ids}
        deposits = {ore_id(*pair) for pair in grid | features}
        self.assertEqual((len(grid), len(deposits), len(blocks)), (839, 858, 332))
        self.assertLessEqual(blocks.keys(), {ore_id(*pair) for pair in grid})
        registered = specimens()
        self.assertEqual(sum(mat in registered for _, mat in grid | features), 378)
        self.assertEqual({key.split(':')[1]: count for key, count in blocks.items()
                          if key.endswith(('wolframite_ore', 'phosphorite_ore'))}, {
            'ceres_stone_wolframite_ore': 1, 'mars_stone_wolframite_ore': 1, 'phosphorite_ore': 1,
            'titan_stone_phosphorite_ore': 1, 'mars_stone_phosphorite_ore': 1, 'pluto_stone_phosphorite_ore': 1})

    @unittest.skipUnless(GREGTECH.is_dir(), 'GregTech submodule required')
    def test_standalone_gt8_retains_its_own_catalog(self):
        folder = GREGTECH / 'src/generated/resources/default_ore_veins/data/gtceu/gtceu/ore_vein'
        defaults = list(folder.glob('*.json'))
        self.assertEqual(len(defaults), 40)
        for path in defaults:
            self.assertNotIn('gregtech_mineralogy:', path.read_text())
        self.assertEqual(self.veins['overworld/iron']['generator']['type'], 'gregtech_mineralogy:deposit')
