# SPDX-License-Identifier: MIT
"""Invariants of the generated chapter. The pack checks also run in a checkout without submodules."""
import json
import unittest
from collections import Counter
from itertools import combinations

from audit.vein_origins import feature_materials, materials, specimens
from port import mineralogy
from port import mineralogy_quests as guide
from port.translations import QUESTS, LANGUAGES


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


class MineralogyQuestTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.chapter = read(guide.CHAPTER)
        cls.entries = cls.chapter['quests']
        cls.specimens = {next(s.removeprefix('specimen_') for s in q['tags'] if s.startswith('specimen_')): q
                         for q in cls.entries if 'specimen' in q['tags']}
        cls.tags = {p.stem: read(p)['values'] for p in guide.TAGS.glob('*.json')}

    def test_all_chapters_have_ordered_groups(self):
        groups = read(QUESTS / 'chapter_groups.json5')['chapter_groups']
        expected = {
            'A00000': [f'tech_{i}' for i in range(1, 16)],
            'B00000': ['magic_1', 'magic_2'],
            'E00000': ['mineralogy'],
            'F00000': ['gregtech'],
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
        self.assertEqual([q['id'][-6:] for q in gt['quests']], [f'F11{i:03X}' for i in range(1, 7)])
        self.assertEqual([q['tasks'][0]['type'] for q in gt['quests']],
                         ['advancement'] * 5 + ['gtoceum_core:research'])
        ids = {q['id'] for p in (QUESTS / 'chapters').glob('*.json5') for q in read(p)['quests']}
        for path in (QUESTS / 'chapters').glob('*.json5'):
            for q in read(path)['quests']:
                self.assertLessEqual(set(q.get('dependencies', [])), ids, q['id'])

    def test_independent_specimens_and_optional_pockets(self):
        self.assertEqual(len(self.specimens), 213)
        self.assertEqual(len(self.entries), 239)
        self.assertEqual(sum('field_method' in q['tags'] for q in self.entries), 10)
        self.assertEqual(self.tags.keys(), self.specimens.keys())
        self.assertEqual({n for n, q in self.specimens.items() if q.get('optional')}, set(guide.POCKETS))
        for q in self.entries:
            self.assertFalse(q.get('rewards'))
            self.assertEqual(len(q['tasks']), 1)
            self.assertFalse(q['tasks'][0].get('consume_items'))
        for name, quest in self.specimens.items():
            self.assertFalse(quest.get('dependencies'), name)
            self.assertEqual(quest.get('shape') == 'diamond', name in guide.POCKETS)
            task, = quest['tasks']
            self.assertEqual(task['type'], 'item')
            self.assertEqual(task['item']['id'], 'ftbfiltersystem:smart_filter')
            self.assertEqual(task['item']['components']['ftbfiltersystem:filter'],
                             f'item_tag(gtoceum_core:specimens/{name})')
        seals = [q for q in self.entries if 'collection' in q['tags']]
        regular = [q['id'] for n, q in self.specimens.items() if n not in guide.POCKETS]
        self.assertEqual(len(seals), 14)
        self.assertEqual(len({s['icon']['id'] for s in seals}), 14)
        self.assertCountEqual([dep for seal in seals for dep in seal['dependencies']], regular)
        curator, = [q for q in self.entries if 'curator' in q['tags']]
        self.assertCountEqual(curator['dependencies'], [s['id'] for s in seals])

    def test_identifiable_items_belong_to_one_specimen(self):
        seen = Counter()
        for name, entries in self.tags.items():
            values = [v['id'] for v in entries]
            self.assertTrue(all(v['required'] is False for v in entries))
            self.assertIn(f'gregtech_mineralogy:raw_{name}', values)
            self.assertIn(f'gregtech_mineralogy:crushed_{name}_ore', values)
            self.assertIn(self.specimens[name]['icon']['id'], values)
            seen.update(values)
        self.assertTrue(all(n == 1 for n in seen.values()))
        for name in ['aquamarine', 'morganite', 'red_beryl', 'moss_agate', 'tigers_eye']:
            self.assertNotIn(f'gregtech_mineralogy:{name}_dust', seen)
        self.assertIn('gregtech_mineralogy:beryl_dust', seen)
        self.assertIn('gregtech_mineralogy:exquisite_aquamarine_gem', seen)
        self.assertIn('gregtech_mineralogy:schreibersite_ore', seen)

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

    @unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
    def test_field_notes_match_current_deposits(self):
        # A translation can outlive the deposit or height range that suggested it.
        root = mineralogy.RESOURCES / 'veins'
        veins = {p.relative_to(root).with_suffix('').as_posix(): read(p) for p in root.glob('*/*.json')}
        special = {m for deposit in feature_materials().values() for m in deposit}
        for language in LANGUAGES:
            labels = read(QUESTS / 'lang' / language / 'mineralogy.json5')
            assets = read(mineralogy.RESOURCES / f'assets/{guide.MOD}/lang/{language}.json')
            leads = set()
            for key, vein in veins.items():
                title = assets[f'ore_vein.{guide.MOD}.{key}']
                height = vein['height_range']['height']
                if fringe := vein['generator'].get('fringe'):
                    low, high = fringe['min_y'], fringe['max_y']
                    contents = [part['block'] for part in fringe['blocks']]
                else:
                    low, high = height['min_inclusive'].get('absolute'), height['max_inclusive'].get('absolute')
                    contents = materials(vein)
                leads.update((m, title, f'Y {low}–{high}') for m in contents)
            for name, quest in self.specimens.items():
                material = f'{guide.MOD}:{name}'
                notes = labels[f"quest.{quest['id']}.quest_desc"]
                locations = [line.split(' · ') for line in notes if line.count(' · ') >= 2]
                self.assertTrue(locations, name)
                for location in locations:
                    if len(location) == 3:  # Special features have no vein centre height.
                        self.assertIn(material, special)
                    else:
                        _, title, height, _ = location
                        self.assertIn((material, title, height), leads, f'{name} in {language} at {title} {height}')

    @unittest.skipUnless(mineralogy.RESOURCES.is_dir(), 'Mineralogy submodule required')
    def test_reproducible_from_current_catalog(self):
        book, tags = guide.generate()
        self.assertEqual(self.chapter, book)
        self.assertEqual(self.tags, {n: tag['values'] for n, tag in tags.items()})
        self.assertEqual({f'{guide.MOD}:{n}' for n in self.specimens}, specimens())
        for language in LANGUAGES:
            labels = read(QUESTS / 'lang' / language / 'mineralogy.json5')
            assets = read(mineralogy.RESOURCES / f'assets/{guide.MOD}/lang/{language}.json')
            for name, quest in self.specimens.items():
                self.assertEqual(labels[f"quest.{quest['id']}.title"], assets[f'material.{guide.MOD}.{name}'])
