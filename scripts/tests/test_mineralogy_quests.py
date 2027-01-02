# SPDX-License-Identifier: MIT
"""Invariants of the generated chapter. The pack checks also run in a checkout without submodules."""
import json
import re
import unittest
from collections import Counter
from itertools import combinations

from audit.vein_origins import feature_materials, materials, specimens
from port import mineralogy
from port import mineralogy_quests as guide
from port.translations import QUESTS, LANGUAGES, merged


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


class MineralogyQuestTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.chapter = read(guide.CHAPTER)
        cls.entries = cls.chapter['quests']
        cls.specimens = {next(s.removeprefix('specimen_') for s in q['tags'] if s.startswith('specimen_')): q
                         for q in cls.entries if 'specimen' in q['tags']}
        cls.references = {name for case in guide.REFERENCE_CASES for name in case.split()}

    def test_all_chapters_have_ordered_groups(self):
        groups = read(QUESTS / 'chapter_groups.json5')['chapter_groups']
        expected = {
            'A00000': [f'tech_{i}' for i in range(1, 16)],
            'B00000': [f'magic_{i}' for i in range(1, 16)],
            'E00000': ['mineralogy'],
            'F00000': ['gregtech', 'machines', 'circuits'],
        }
        self.assertEqual([g['id'][-6:] for g in groups], list(expected))
        chapters = {p.stem: read(p) for p in (QUESTS / 'chapters').glob('*.json5')}
        self.assertCountEqual(chapters.keys(), [name for names in expected.values() for name in names])
        for group in groups:
            for index, name in enumerate(expected[group['id'][-6:]]):
                self.assertEqual(chapters[name]['group'], group['id'], name)
                self.assertEqual(chapters[name]['order_index'], index, name)
        for language in LANGUAGES:
            labels = read(QUESTS / 'lang' / language / 'chapter_group.json5')
            for group in groups:
                self.assertTrue(labels[f"chapter_group.{group['id']}.title"])

    def test_gregtech_and_quest_references(self):
        self.assertEqual(self.chapter['id'], guide.code(0, 0))
        gt = read(QUESTS / 'chapters/gregtech.json5')
        self.assertEqual(gt['id'][-6:], 'F10000')
        self.assertEqual([q['id'][-6:] for q in gt['quests']], [f'F11{i:03X}' for i in (1, 2, 3, 4, 5, 7, 6)])
        self.assertEqual([q['tasks'][0]['type'] for q in gt['quests']],
                         ['advancement'] * 6 + ['gtoceum_core:research'])
        ids = {q['id'] for p in (QUESTS / 'chapters').glob('*.json5') for q in read(p)['quests']}
        for path in (QUESTS / 'chapters').glob('*.json5'):
            for q in read(path)['quests']:
                self.assertLessEqual(set(q.get('dependencies', [])), ids, q['id'])

    def test_independent_specimens_and_optional_pockets(self):
        self.assertEqual(len(self.specimens), 407)
        self.assertEqual(len(self.entries), 455)
        self.assertEqual(sum('field_method' in q['tags'] for q in self.entries), 10)
        self.assertEqual(len(self.references), 47)
        self.assertEqual({n for n, q in self.specimens.items() if q.get('optional')},
                         set(guide.POCKETS) | self.references)
        for q in self.entries:
            self.assertFalse(q.get('rewards'))
            self.assertEqual(len(q['tasks']), 1)
            self.assertFalse(q['tasks'][0].get('consume_items'))
        for name, quest in self.specimens.items():
            self.assertFalse(quest.get('dependencies'), name)
            self.assertEqual(quest.get('shape') == 'diamond', name in guide.POCKETS)
            self.assertEqual(quest.get('shape') == 'rsquare', name in self.references)
            task, = quest['tasks']
            self.assertEqual(task['type'], 'item')
            self.assertEqual(task['item']['id'], 'ftbfiltersystem:smart_filter')
            self.assertEqual(task['item']['components']['ftbfiltersystem:filter'],
                             f'item_tag(gregtech_mineralogy:specimens/{name})')
        seals = [q for q in self.entries if 'collection' in q['tags']]
        extras = [q for q in self.entries if 'reference_collection' in q['tags']]
        regular = [q['id'] for q in self.specimens.values() if not q.get('optional')]
        self.assertEqual((len(regular), len(seals), len(extras)), (357, 24, 4))
        self.assertEqual(len({s['icon']['id'] for s in seals + extras}), 28)
        self.assertCountEqual([dep for seal in seals for dep in seal['dependencies']], regular)
        self.assertCountEqual([dep for seal in extras for dep in seal['dependencies']],
                              [self.specimens[n]['id'] for n in self.references])
        curator, = [q for q in self.entries if 'curator' in q['tags']]
        self.assertCountEqual(curator['dependencies'], [s['id'] for s in seals])

    def test_optional_native_finds(self):
        finds = [q for q in self.entries if 'native_find' in q['tags']]
        case, = [q for q in self.entries if 'native_collection' in q['tags']]
        self.assertEqual(len(finds), 7)
        sky, = [q for q in finds if 'native_find_sky_stone' in q['tags']]
        self.assertEqual(sky['icon']['id'], 'ae2:sky_stone_block')
        self.assertTrue(case['optional'])
        self.assertCountEqual(case['dependencies'], [q['id'] for q in finds])
        self.assertFalse(set(guide.NATIVE) & self.specimens.keys())
        for name, quest in zip(guide.NATIVE, finds, strict=True):
            self.assertTrue(quest['optional'])
            self.assertFalse(quest.get('dependencies'))
            self.assertIn('native_find_' + name, quest['tags'])
            item = quest['tasks'][0]['item']
            self.assertEqual(item['components']['ftbfiltersystem:filter'],
                             f'item_tag(gregtech_mineralogy:native_finds/{name})')

    def test_new_materials_and_substitutions(self):
        for name, icon in {
            'diamond': 'minecraft:diamond', 'nether_quartz': 'minecraft:quartz',
            'quartz': 'gregtech_mineralogy:quartz_gem', 'mercury': 'gtceu:mercury_bucket',
            'andesite': 'minecraft:andesite', 'certus_quartz': 'ae2:certus_quartz_crystal',
            'dragonstone': 'botania:dragonstone', 'sourcegem': 'ars_nouveau:source_gem',
            'desh': 'stellaris:raw_desh', 'cheese': 'gregtech_mineralogy:cheese',
            'fluorite': 'gregtech_mineralogy:raw_fluorite', 'bloodstone': 'gtoceum_core:bloodstone_dust',
        }.items():
            self.assertEqual(self.specimens[name]['icon']['id'], icon)
        icons = Counter(q['icon']['id'] for q in self.specimens.values())
        self.assertTrue(all(n == 1 for n in icons.values()))

    def test_book_layout_and_texts(self):
        self.assertEqual(self.chapter['autofocus_id'], guide.code(1))
        for a, b in combinations(self.entries, 2):
            distance = max(abs(a[k] - b[k]) for k in ('x', 'y'))
            if distance < (a.get('size', 1) + b.get('size', 1)) / 2 + 0.25:
                self.fail(f"{a['id']} and {b['id']} overlap")
        for language in LANGUAGES:
            labels = read(QUESTS / 'lang' / language / 'mineralogy.json5')
            for quest in self.entries:
                for field in ['title', 'quest_subtitle', 'quest_desc']:
                    self.assertTrue(labels[f"quest.{quest['id']}.{field}"])
            for name, chance in zip(guide.POCKETS, [64, 128, 256], strict=True):
                desc = labels[f"quest.{self.specimens[name]['id']}.quest_desc"]
                self.assertIn(str(chance), ' '.join(desc))
            beryl = labels[f"quest.{self.specimens['red_beryl']['id']}.quest_desc"]
            self.assertIn('Beryl dust' if language == 'en_us' else '绿柱石粉', ' '.join(beryl))

    @unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
    def test_field_notes_match_current_deposits(self):
        # A translation can outlive the deposit or height range that suggested it.
        root = mineralogy.RESOURCES / 'veins'
        veins = {p.relative_to(root).with_suffix('').as_posix(): read(p) for p in root.glob('*/*.json')}
        special = {m for deposit in feature_materials().values() for m in deposit}
        ids = guide.catalog()
        for language in LANGUAGES:
            labels = read(QUESTS / 'lang' / language / 'mineralogy.json5')
            assets = merged(guide.MOD, language)
            leads = set()
            for key, vein in veins.items():
                title = assets[f'ore_vein.{guide.MOD}.{key}']
                height = vein['height_range']['height']
                gen = vein['generator']
                if gen['type'].endswith(':dike'):
                    for block in gen['blocks']:
                        if isinstance(block['block'], str):
                            leads.add((block['block'], title, f"Y {block['min_y']}–{block['max_y']}"))
                    if fringe := gen.get('fringe'):
                        for block in fringe['blocks']:
                            leads.add((block['block'], title, f"Y {fringe['min_y']}–{fringe['max_y']}"))
                else:
                    low, high = height['min_inclusive'].get('absolute'), height['max_inclusive'].get('absolute')
                    leads.update((m, title, f'Y {low}–{high}') for m in materials(vein))
            for name, quest in self.specimens.items():
                material = ids[name]
                notes = labels[f"quest.{quest['id']}.quest_desc"]
                locations = [line.split(' · ') for line in notes if line.count(' · ') >= 2]
                self.assertEqual(bool(locations), name not in self.references, name)
                for location in locations:
                    if len(location) == 3:  # Special features have no vein centre height.
                        self.assertIn(material, special)
                    else:
                        _, title, height, _ = location
                        self.assertIn((material, title, re.sub(' (?:to|至) ', '–', height)), leads,
                                      f'{name} in {language} at {title} {height}')

    @unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
    def test_reproducible_from_current_catalog(self):
        self.assertEqual(self.chapter, guide.generate())
        ids = guide.catalog()
        self.assertEqual(self.specimens.keys(), ids.keys())
        self.assertEqual(Counter(m.split(':')[0] for m in ids.values()),
                         {'gtceu': 148, 'gtoceum_core': 40, 'gregtech_chemistry': 2, guide.MOD: 217})
        original = [name for case in guide.CASES for name in case.split()] + list(guide.POCKETS)
        self.assertEqual({ids[name] for name in original}, specimens())
        for language in LANGUAGES:
            labels = read(QUESTS / 'lang' / language / 'mineralogy.json5')
            assets = merged(guide.MOD, language)
            for name in original:
                quest = self.specimens[name]
                self.assertEqual(labels[f"quest.{quest['id']}.title"], assets[f'material.{guide.MOD}.{name}'])
