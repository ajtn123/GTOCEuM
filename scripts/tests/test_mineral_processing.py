# SPDX-License-Identifier: MIT
"""Check the mined inputs to the pre-Harmony processing chains without starting the game."""
import json
import re
import unittest

from audit.vein_origins import materials
from port import chemistry, mineralogy
from port.common import CORE_JAVA, GREGTECH_JAVA
from workspace import PACK

RECIPES = CORE_JAVA / 'data/recipe'


def recipe(source, name):
    text = (RECIPES / f'{source}.java').read_text(encoding='utf-8')
    return text.split(f'CoreRecipes.id("{name}")', 1)[1].split('.save(CoreRecipes.output())', 1)[0]


@unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
class MineralProcessingTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        folder = mineralogy.RESOURCES / 'veins'
        cls.veins = {path.relative_to(folder).with_suffix('').as_posix(): json.loads(path.read_text(encoding='utf-8'))
                     for path in folder.glob('*/*.json')}

    def test_no_direct_ore_rewards(self):
        raw = {'raw_iron', 'raw_gold', 'raw_copper'}
        for vein in self.veins.values():
            raw.update('raw_' + identifier.split(':')[1] for identifier in materials(vein))
        chapters = list((PACK / 'config/ftbquests/quests/chapters').glob('*.json5'))
        self.assertTrue(chapters)
        for path in chapters:
            for quest in json.loads(path.read_text(encoding='utf-8')).get('quests', []):
                for reward in quest.get('rewards', []):
                    item = reward.get('item', {})
                    name = (item if isinstance(item, str) else item.get('id', '')).split(':')[-1]
                    self.assertFalse(name.endswith('_ore') or name in raw or name.endswith('_vein_essence'),
                                     (path.name, quest['id'], name))

    def test_deposit_traces(self):
        for path, ore, weight in [
                ('overworld/coal', 'jasper', 1), ('end/impact', 'enderium', 2),
                ('alfheim/beryl', 'mithril', 2), ('alfheim/heart', 'orichalcum', 2),
                ('pluto/naquadah', 'trinium_compound', 3), ('glacio/rare_earth', 'force', 2)]:
            target = f'gtoceum_core:{ore}'
            self.assertEqual({key for key, vein in self.veins.items() if target in materials(vein)}, {path})
            trace = self.veins[path]['generator']['trace']
            self.assertEqual([row['weight'] for row in trace if row['block'] == target], [weight])

    def test_standalone_bands_keep_their_positions(self):
        # The new trace immediately follows the band it splits. Both configurations use the same 100 tickets.
        for path, material, tickets in [('overworld/coal', 'gregtech_mineralogy:siderite', 3),
                                        ('end/impact', 'gtceu:iron', 6)]:
            deposit = self.veins[path]['generator']
            band = deposit['band'][-1]
            trace = deposit['trace'][0]
            self.assertEqual((band['block'], trace['without_core']), (material, material))
            self.assertEqual(band['weight'] + trace['weight'], tickets)

    @unittest.skipUnless(GREGTECH_JAVA.is_dir(), 'GregTech submodule required')
    def test_mined_byproducts(self):
        mined = set().union(*(materials(vein) for vein in self.veins.values()))
        self.assertLessEqual({'gtceu:lepidolite', 'gtceu:naquadah', 'gtceu:sphalerite', 'gtceu:galena',
                              'gtceu:monazite', 'gregtech_mineralogy:sylvanite', 'gregtech_mineralogy:calaverite'}, mined)
        properties = (mineralogy.JAVA / 'OreProperties.java').read_text(encoding='utf-8')
        self.assertIn('Lepidolite.getPropertyOrThrow(ORE).setSeparatedInto(Rubidium)', properties)
        self.assertIn('specimen("sylvanite").setOreByProducts(Silver, Gold, Tellurium)', properties)
        self.assertIn('specimen("calaverite").setOreByProducts(Gold, Tellurium)', properties)
        metals = (GREGTECH_JAVA / 'common/data/materials/ElementMaterials.java').read_text(encoding='utf-8')
        self.assertIn('.separatedInto(NaquadahEnriched)', metals.split('Naquadah = ', 1)[1].split(';', 1)[0])
        gt = GREGTECH_JAVA / 'data/recipe'
        mixer = (gt / 'misc/MachineRecipeLoader.java').read_text(encoding='utf-8')
        concentrate = mixer.split('recipeBuilder("indium_concentrate")', 1)[1].split(';', 1)[0]
        for mineral in ('Sphalerite', 'Galena'):
            self.assertIn(f'.inputItems(crushedPurified, {mineral})', concentrate)
        reactor = (gt / 'serialized/chemistry/ReactorRecipes.java').read_text(encoding='utf-8')
        self.assertIn('.outputItems(dust, Indium)', reactor.split('recipeBuilder("indium_concentrate_separation_4x")',
                                                                1)[1].split(';', 1)[0])


class OreRecipeTests(unittest.TestCase):
    def test_enrichment_starts_with_mined_naquadah(self):
        for suffix in ('ral', 'rgs', 'bal', 'bgs'):
            mill = recipe('classified/IsaMill', 'milled_enriched_naquadah_' + suffix)
            feed = ('TagPrefix.rawOre, GTMaterials.Naquadah' if suffix.startswith('r')
                    else 'TagUtils.createCItemTag("ores/naquadah")')
            self.assertIn(f'.inputItems({feed}, 16)', mill)
            self.assertIn('.outputItems(GTOTagPrefix.MILLED, GTMaterials.NaquadahEnriched,', mill)

    @unittest.skipUnless(chemistry.JAVA.is_dir(), 'Chemistry submodule required')
    def test_rare_earth_processing_outputs_dust(self):
        reagents = (CORE_JAVA / 'common/recipe/CoreReagents.java').read_text()

        def process(group, name):
            text = (chemistry.JAVA / 'recipe' / f'{group}.java').read_text()
            calls = re.findall(rf'book\.recipe\(\w+, "{name}"\)(.*?)\.save\(book\.output\(\)\)', text, re.S)
            self.assertEqual(len(calls), 1, name)
            return calls[0]

        self.assertIn('rareEarthMetal() { return GTOMaterials.RareEarthMetal; }', reagents)
        self.assertIn('adamantineCompounds() { return GTOMaterials.AdamantineCompounds; }', reagents)
        for name, feed, product in [
                ('rare_earth_oxide_dust', 'RareEarthChlorides', 'RareEarthOxide'),
                ('rare_earth_metal_dust', 'RareEarthOxide', 'inputs.rareEarthMetal()'),
                ('naquadah_contain_rare_earth_dust', 'NaquadahContainRareEarthFluoride', 'NaquadahContainRareEarth')]:
            step = process('Digestion', name)
            self.assertRegex(step, rf'\.input\w+\([^\n]*\b{feed}\b')
            self.assertIn(f'.outputItems(TagPrefix.dust, {product})', step)
        residue = process('RareEarthProcessing', 'adamantine_compounds_dust')
        self.assertIn('.inputItems(TagPrefix.dust, NaquadahContainRareEarth)', residue)
        self.assertIn('.chancedOutput(TagPrefix.dust, inputs.adamantineCompounds(), 5000)', residue)

    def test_orechid_outputs_cannot_feed_either_flower(self):
        fixes = (CORE_JAVA / 'RecipeFixes.java').read_text(encoding='utf-8')
        routes = [re.findall(r'"(\w+)"', args) for args in re.findall(r'orechid\(recipes, (.+?)\);', fixes)]
        feeds = {source for _, source, *_ in routes}
        products = {product for _, _, *outputs in routes for product in outputs}
        self.assertEqual(feeds, {'stone', 'deepslate', 'netherrack'})
        self.assertTrue(feeds.isdisjoint(products))
        self.assertEqual(products, {'andesite', 'diorite', 'granite', 'tuff', 'calcite', 'basalt', 'blackstone'})
        self.assertIn('output.addProperty("id", "minecraft:quartz")', fixes)

    def test_no_ore_shop_or_synthetic_ore_rewards(self):
        shops = (CORE_JAVA / 'common/trade/Shops.java').read_text(encoding='utf-8')
        self.assertNotRegex(shops, r'TagPrefix\.(?:ore|rawOre)\b')
        gaia = recipe('processing/StoneDustProcess', 'gaia_core_dust_from_asteroid')
        self.assertIn('.outputItems(TagPrefix.dust, GTOMaterials.GaiaCore)', gaia)
        pool = (RECIPES / 'magic/BotaniaRecipes.java').read_text(encoding='utf-8')
        self.assertIn('"iron_ingot_to_quartz", Items.IRON_INGOT, new ItemStack(Items.QUARTZ), 2000', pool)
        self.assertNotIn('new ItemStack(Items.NETHER_QUARTZ_ORE)', pool)
