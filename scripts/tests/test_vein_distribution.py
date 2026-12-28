# SPDX-License-Identifier: MIT
"""Regression checks for the authored catalog. No mod loading or external checkout required."""
import itertools
import json
import unittest
from collections import Counter, defaultdict

from audit.vein_origins import feature_materials, host_config, materials, pairs, specimens, targets
from port import mineralogy


@unittest.skipUnless(mineralogy.CATALOG.is_dir(), 'Mineralogy submodule required')
class VeinDistributionTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        folder = mineralogy.RESOURCES / 'veins'
        cls.veins = {'gregtech_mineralogy:' + path.relative_to(folder).with_suffix('').as_posix():
                     json.loads(path.read_text()) for path in folder.rglob('*.json')}
        cls.catalog = json.loads((mineralogy.CATALOG / 'minerals.json').read_text())
        cls.specimens = specimens()

    def test_taxonomy(self):
        kinds, parents, groups = {}, {}, {}
        for section in self.catalog.values():
            for kind, entries in section.items():
                if kind == 'groups':
                    self.assertFalse(groups.keys() & entries.keys())
                    groups.update(entries)
                    continue
                for key in entries:
                    self.assertNotIn(key, kinds)
                    kinds[key] = kind
                if kind == 'varieties':
                    parents.update(entries)
        self.assertEqual(len(groups), 32)
        self.assertFalse(groups['axinite'])
        self.assertEqual(Counter(kinds[key] for key in self.specimens),
                         {'species': 173, 'varieties': 38, 'rocks': 1, 'organic': 1})
        self.assertEqual(len(parents), 50)
        self.assertEqual(parents['gtceu:emerald'], 'gregtech_mineralogy:beryl')
        self.assertEqual(parents['gtceu:ruby'], 'gregtech_mineralogy:corundum')
        self.assertEqual(parents['gregtech_mineralogy:aquamarine'], parents['gregtech_mineralogy:morganite'])
        self.assertNotIn('gregtech_mineralogy:iolite', kinds)
        self.assertEqual(kinds['gregtech_mineralogy:chert'], 'rocks')
        for key in parents:
            path = set()
            while key in parents:
                self.assertNotIn(key, path)
                path.add(key)
                key = parents[key]
            self.assertIn(key, kinds)

        def members(name, visited):
            self.assertNotIn(name, visited)
            for member in groups[name]:
                if member.startswith('#'):
                    yield from members(member[1:], visited | {name})
                else:
                    yield member

        for key in groups:
            self.assertLessEqual(set(members(key, set())), kinds.keys())
        for vein in self.veins.values():
            self.assertLessEqual(materials(vein), kinds.keys())

    def test_collectible_pockets_are_outside_the_weighted_palette(self):
        expected = {
            'nether/beryl': ('red_beryl', 'netherrack', 64),
            'overworld/sapphire': ('taaffeite', 'deepslate', 128),
            'alfheim/mana': ('grandidierite', 'living_rock', 256),
        }
        tagged = {k.split(':')[1] for k, v in self.veins.items() if 'pocket' in v['generator']}
        self.assertEqual(tagged, expected.keys())
        ordinary = {item for v in self.veins.values()
                    for item in targets(dict(v['generator'], pocket=None)) if isinstance(item, str)}
        ordinary.update(item for ids in feature_materials().values() for item in ids)
        for path, (name, host, odds) in expected.items():
            identifier = 'gregtech_mineralogy:' + name
            vein = self.veins['gregtech_mineralogy:' + path]
            self.assertIn(identifier, self.specimens)
            self.assertNotIn(identifier, ordinary)
            self.assertIn((host, identifier), pairs(vein))
            self.assertEqual(vein['generator']['pocket'],
                             dict(block=identifier, one_in=odds, min_blocks=2, max_blocks=4))
        beryl = self.catalog['ring_silicates']['varieties']
        self.assertEqual(beryl['gregtech_mineralogy:red_beryl'], 'gregtech_mineralogy:beryl')
        self.assertEqual(beryl['gregtech_mineralogy:watermelon_tourmaline'], 'gregtech_mineralogy:elbaite')

    def test_regional_zinc_and_new_mineral_routes(self):
        def routes(material):
            return {path.split(':')[1] for path, v in self.veins.items() if material in materials(v)}

        self.assertEqual(routes('gregtech_mineralogy:fluorite'), {'overworld/galena'})
        self.assertEqual(routes('gtceu:rutile'), {'barnarda_c/sands'})
        self.assertEqual(routes('gregtech_mineralogy:rose_quartz'), {'overworld/tin', 'alfheim/agate'})
        self.assertEqual(routes('gregtech_mineralogy:magnesio_hornblende'), {'overworld/garnet'})
        self.assertEqual(routes('gregtech_mineralogy:pigeonite'), {'moon/mare'})
        self.assertEqual(routes('gregtech_mineralogy:watermelon_tourmaline'), {'alfheim/mana'})
        self.assertIn('gregtech_mineralogy:schreibersite', feature_materials()['meteorite'])
        self.assertEqual(routes('gtoceum_core:jasper'), {'overworld/coal'})
        self.assertFalse(routes('gtoceum_core:bloodstone'))
        zinc = self.veins['gregtech_mineralogy:overworld/zinc']
        lens = self.veins['gregtech_mineralogy:overworld/franklinite']
        self.assertEqual(materials(lens), {'gtceu:calcite', 'gtceu:zincite', 'gregtech_mineralogy:franklinite',
                                           'gregtech_mineralogy:willemite'})
        self.assertEqual(lens['generator']['shape'], 'lens')
        region = lens['generator']['region']
        self.assertEqual((region['only'], region['from'], region['amount']),
                         (True, 'gregtech_mineralogy:overworld/zinc', 6))
        for key in ('biomes', 'y'):
            self.assertEqual(region[key], zinc['generator']['region'][key])

    def test_geometries_and_host_limits(self):
        shapes = Counter()
        managed = set(host_config()['managed'])
        inventory = set()
        for key, vein in self.veins.items():
            gen = vein['generator']
            inventory.update(pairs(vein))
            self.assertGreater(vein['density'], 0)
            self.assertLessEqual(vein['density'], 1)
            if gen['type'] != 'gregtech_mineralogy:deposit':
                continue
            shapes[gen['shape']] += 1
            self.assertTrue(gen['hosts'] and gen['main'], key)
            self.assertLessEqual(set(gen['hosts']), managed)
            self.assertTrue(16 <= vein['cluster_size']['min_inclusive'] <= vein['cluster_size']['max_inclusive'] <= 64)
            mix = [part for zone in ('main', 'band', 'trace') for part in gen.get(zone, [])]
            self.assertTrue(all(part['weight'] > 0 for part in mix))
            self.assertEqual(sum(part['weight'] for part in mix), 6 if key.endswith('/iron_gold') else 100, key)
            self.assertEqual(len(mix), len({str(part['block']) for part in mix}), key)
        self.assertEqual(shapes, dict(bed=27, pods=14, fork=24, lens=30, bar=4, pan=5, vug=9, fold=13, pipe=12, arc=2))
        self.assertEqual(sum(host in ('sculkstone', 'echo_slade') for host, mat in inventory), 9)
        self.assertEqual({host for host, mat in pairs(self.veins['gregtech_mineralogy:nether/basalt'])},
                         {'basalt', 'blackstone'})
        ley = pairs(self.veins['gregtech_mineralogy:ancient_world/ley'])
        self.assertEqual({host for host, mat in ley if mat in self.specimens}, {'deepslate'})

    def test_all_regional_transfers(self):
        pools = defaultdict(dict)
        rules = {}
        for key, vein in self.veins.items():
            pool = vein['layer']
            if pool == 'gregtech_mineralogy:moon_cheese':
                pool = 'gtoceum_core:moon'
            pools[pool][key] = vein['weight']
            if region := vein['generator'].get('region'):
                self.assertTrue(region['biomes'] and region['y'] in {-28, 24, 32, 48, 80, 96})
                if region['only']:
                    self.assertEqual(region['amount'], vein['weight'])
                rules[key] = region
            elif isinstance(vein.get('biomes'), list):
                self.assertEqual(key, 'gregtech_mineralogy:alfheim/harvest')
                rules[key] = dict(y=80, biomes=vein['biomes'], only=True, amount=5)
        self.assertEqual((len(pools), len(rules), sum(v['only'] for v in rules.values())), (26, 26, 15))
        totals = {'gtceu:stone': 1000, 'gtceu:deepslate': 450, 'gtceu:endstone': 160, 'gtceu:netherrack': 600,
                  'gtoceum_core:moon': 400, 'gtoceum_core:alfheim': 120, 'gtoceum_core:ancient_world': 5,
                  'gtoceum_core:overworld': 40, 'gregtech_mineralogy:titanium': 6, 'gregtech_mineralogy:moon': 32,
                  'gregtech_mineralogy:alfheim': 8, 'gregtech_mineralogy:nether_debris': 2,
                  'gregtech_mineralogy:echo_slade': 93, 'gregtech_mineralogy:sculkstone': 115,
                  'gregtech_mineralogy:upper_sculkstone': 70}
        checked = 0
        for pool, entries in pools.items():
            local = {key: rules[key] for key in entries.keys() & rules.keys()}
            gates = {key: (region['y'], tuple(sorted(region['biomes']))) for key, region in local.items()}
            conditions = sorted(set(gates.values()))
            base = {key: 0 if local.get(key, {}).get('only') else weight for key, weight in entries.items()}
            self.assertEqual(sum(base.values()), totals.get(pool, 100), pool)
            for flags in itertools.product([False, True], repeat=len(conditions)):
                active = {gate for gate, on in zip(conditions, flags) if on}
                weights = base.copy()
                for key, region in local.items():
                    if gates[key] in active:
                        weights[key] += region['amount']
                        if donor := region.get('from'):
                            self.assertGreater(base[donor], 0, (pool, donor))
                            weights[donor] -= region['amount']
                bonus = 5 if pool == 'gregtech_mineralogy:alfheim' and active else 0
                self.assertEqual(sum(weights.values()), sum(base.values()) + bonus)
                for key, weight in weights.items():
                    self.assertGreaterEqual(weight, 0)
                    self.assertEqual(weight > 0, base[key] > 0 or gates[key] in active, key)
                checked += 1
        self.assertEqual(checked, 175)

    def test_budding_quartz_is_limited_to_certus_sites(self):
        sites = {key: vein['generator'] for key, vein in self.veins.items() if 'growth' in vein['generator']}
        self.assertEqual(set(sites), {'gregtech_mineralogy:pluto/violet'})
        pluto = sites['gregtech_mineralogy:pluto/violet']
        self.assertEqual(pluto['shape'], 'vug')
        self.assertIn('gtceu:certus_quartz', [part['block'] for part in pluto['main']])
        deposits = {path.parent.name: json.loads(path.read_text()) for path in
                    (mineralogy.RESOURCES / 'deposits').glob('*/configured.json')}
        self.assertEqual({name for name, data in deposits.items() if 'growth' in data['config']}, {'ancient_certus'})
        for name in ('ancient_certus', 'ancient_sky_stone'):
            self.assertEqual(deposits[name]['type'], 'gregtech_mineralogy:' + name)
        ancient = deposits['ancient_certus']['config']
        self.assertEqual(ancient['core'][1], 'gtceu:certus_quartz')
        samples = json.loads((mineralogy.CATALOG / 'sample_items.json').read_text())['gtceu:certus_quartz']
        for site, frequency, weights in ((ancient, 4, [70, 25, 5]), (pluto, 3, [20, 59, 20, 1])):
            growth = site['growth']
            self.assertEqual(growth['one_in'], frequency)
            grades = ('damaged', 'chipped', 'flawed', 'flawless')
            expected = {f'ae2:{grade}_budding_quartz': weight for grade, weight in zip(grades, weights)}
            self.assertEqual(len(growth['variants']), len(expected))
            self.assertEqual({v['block']: v['weight'] for v in growth['variants']}, expected)
            self.assertTrue(expected.keys() <= set(samples))

    def test_feature_mixtures(self):
        expected = {
            'ancient_certus': (['gtceu:quartzite', 'gtceu:certus_quartz', 'gtceu:barite'], 10, 18),
            'ancient_sky_stone': ([], 10, 18), 'meteorite': ([], 4, 8),
            'solar_surface_tartarite': (['gtoceum_core:tartarite'], 3, 6),
        }
        self.assertEqual(feature_materials().keys(), expected.keys())
        for name, (bands, low, high) in expected.items():
            path = mineralogy.RESOURCES / 'deposits' / name / 'configured.json'
            config = json.loads(path.read_text())['config']
            self.assertEqual(config.get('core', []), bands)
            self.assertEqual(config['size'], dict(type='minecraft:uniform', min_inclusive=low, max_inclusive=high))
            weights = {part['block']: part['weight'] for part in config['fringe']}
            self.assertEqual(len(weights), len(config['fringe']))
            self.assertEqual(sum(weights.values()), 100)
            self.assertGreater(min(weights.values()), 0)
            self.assertLessEqual(weights.keys(), self.specimens)

    def test_industrial_districts(self):
        eligible = {key: vein for key, vein in self.veins.items() if vein['generator'].get('district')}
        self.assertEqual(len(eligible), 55)
        self.assertEqual(len({key.split('/')[0] for key in eligible}), 16)
        pocket_only = {vein['generator']['pocket']['block'] for vein in self.veins.values()
                       if 'pocket' in vein['generator']}
        bulk = set()
        for key, vein in eligible.items():
            gen = vein['generator']
            self.assertEqual(gen['type'], 'gregtech_mineralogy:deposit')
            self.assertFalse(gen.get('region', {}).get('only'), key)
            self.assertNotIsInstance(vein.get('biomes'), list, key)
            self.assertTrue(any(isinstance(ore['block'], str) and ore['block'] not in self.specimens | pocket_only
                                for ore in gen['main']), key)
            bulk.update(ore['block'] for part in ('main', 'band') for ore in gen.get(part, [])
                        if isinstance(ore['block'], str) and ore['block'] not in self.specimens | pocket_only)
        self.assertEqual(len(bulk), 93)
        self.assertFalse(bulk & {'gtoceum_core:trinium_compound', 'gtoceum_core:enderium'})

    def test_unrestricted_routes(self):
        required = {
            'overworld': 'tin iron copper chalcopyrite coal gold vanadium_magnetite ruby sapphire green_sapphire redstone',
            'nether': 'quartzite bastnasite monazite', 'end': 'ilmenite naquadah plutonium_239',
            'alfheim': 'gaia_core elementium dragonstone manasteel origin_core_crystal',
            'ancient_world': 'certus_quartz quartzite barite origin_core_crystal',
            'otherside': 'echo_slade_resonant_quarz_ore resonant_quarz_ore',
            'moon': 'moon_desh_ore moon_titanium_ore moon_stone_iron_ore neodymium bauxite uraninite pitchblende cheese',
            'mars': 'scheelite lithium platinum palladium', 'venus': 'desh molybdenum',
            'mercury': 'calorite cobalt platinum', 'ceres': 'ostrum borax scheelite wolframite',
            'io': 'naquadah plutonium_239 celestine', 'ganymede': 'beryllium pollucite',
            'enceladus': 'titanium platinum', 'titan': 'desh chromite', 'pluto': 'naquadah plutonium_239',
            'glacio': 'ostrum celestine zircon lithium tungsten platinum', 'barnarda_c': 'naquadah plutonium_239',
        }
        sources = defaultdict(set)
        established = set()
        for key, vein in self.veins.items():
            gen = vein['generator']
            if gen.get('region', {}).get('only') or isinstance(vein.get('biomes'), list):
                continue
            world = key.split(':')[1].split('/')[0]
            established.update(materials(vein) - self.specimens)
            for block in targets(dict(gen, trace=[], pocket=None)):
                if isinstance(block, str):
                    sources[world].add(block.split(':')[1])
                else:
                    sources[world].update(item['state']['Name'].split(':')[1] for item in block)
        features = feature_materials()
        for key in ('ancient_certus', 'ancient_sky_stone'):
            sources['ancient_world'].update(mat.split(':')[1] for mat in features[key])
        self.assertEqual(len(established), 144)
        self.assertNotIn('gtoceum_core:enderium', established)
        for world, ids in required.items():
            self.assertFalse(set(ids.split()) - sources[world], world)
