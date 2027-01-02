# SPDX-License-Identifier: MIT
"""Invariants of the two generated catalogs. The pack has their chapters and texts, and core their item tags."""
import json
import re
import unittest
from collections import Counter
from itertools import combinations

from port import catalogs, translations
from port.common import CORE_JAVA, NAMESPACE
from port.translations import LANGUAGES, QUESTS


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


class Catalogs(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.books = catalogs.generate()
        cls.tags = catalogs.tags()
        cls.texts = {(language, name): read(QUESTS / 'lang' / language / f'{name}.json5')
                     for language in LANGUAGES for name in cls.books}

    def items(self, name):
        """The items with a page in a catalog, those of the families included."""
        return [item for entry in self.tags[name] for item in
                (self.tags[entry.partition('catalog/')[2]] if entry.startswith('#') else [entry])]

    def test_files_are_up_to_date(self):
        for name, book in self.books.items():
            self.assertEqual(read(catalogs.CHAPTERS / f'{name}.json5'), book, 'Run port-lang')
        self.assertEqual({path.stem: read(path)['values'] for path in catalogs.TAGS.glob('*.json')}, self.tags,
                         'Run port-lang')

    def test_patterns(self):
        self.assertEqual(catalogs.expand('{|big_}mill'), ['mill', 'big_mill'])
        self.assertEqual(catalogs.expand('{hv-iv}_{a|b}'), ['hv_a', 'hv_b', 'ev_a', 'ev_b', 'iv_a', 'iv_b'])

    def test_every_page_has_its_texts(self):
        for (language, name), texts in self.texts.items():
            with self.subTest(language=language, catalog=name):
                for quest in self.books[name]['quests']:
                    page = texts.get(f"quest.{quest['id']}.quest_desc", [])
                    # A story alone does not help anybody to run the machine.
                    self.assertTrue([line for line in page if line and not line.startswith(translations.STORY)], quest)
                    task = quest['tasks'][0]
                    item = task.get('item')
                    # A heading has no item to take its title from, and the filter of a family is only a filter.
                    if not item:
                        self.assertTrue(texts.get(f"quest.{quest['id']}.title"), quest)
                    elif 'components' in item:
                        self.assertTrue(texts.get(f"task.{task['id']}.title"), quest)

    def test_every_item_has_a_name_and_one_page(self):
        for name in self.books:
            items = self.items(name)
            self.assertEqual([item for item, count in Counter(items).items() if count > 1], [])
            for language in LANGUAGES:
                names = {NAMESPACE: read(translations.LOCALIZATION / NAMESPACE / f'{language}.json'),
                         'gtceu': translations.merged('gtceu', language)}
                for space, path in (item.split(':') for item in items):
                    if names[space]:  # A checkout without the submodules has no names of GregTech's circuits.
                        self.assertTrue(any(f'{kind}.{space}.{path}' in names[space] for kind in ('block', 'item')), path)

    def test_every_multiblock_has_a_page(self):
        pages = {item.partition(':')[2] for item in self.items('machines')}
        definitions = {name for path in CORE_JAVA.rglob('*.java')
                       for name in re.findall(r'\bmultiblock\(\s*"(\w+)"', path.read_text(encoding='utf-8'))}
        self.assertGreater(len(definitions), 200)
        self.assertEqual(definitions - pages, set())

    def test_families_are_used_once(self):
        listed = ' '.join([names for _, names in catalogs.MACHINES.values()] +
                          [row for _, _, *rows in catalogs.CIRCUITS.values() for row in rows]).split()
        self.assertEqual([name for name in catalogs.FAMILIES if listed.count(name) != 1], [])
        self.assertLessEqual(catalogs.UNFINISHED, set(listed))

    def test_pages_do_not_overlap(self):
        for name, book in self.books.items():
            for a, b in combinations(book['quests'], 2):
                apart = (a.get('size', 1) + b.get('size', 1)) / 2
                self.assertTrue(abs(a['x'] - b['x']) >= apart or abs(a['y'] - b['y']) >= apart, (name, a['id'], b['id']))

    def test_reading_is_free(self):
        """A page needs no other page, gives nothing and keeps the item. Only headings and unfinished machines are
        optional."""
        for book in self.books.values():
            for quest in book['quests']:
                self.assertFalse({'dependencies', 'rewards'} & quest.keys())
                self.assertEqual(len(quest['tasks']), 1)
                self.assertNotIn('consume_items', quest['tasks'][0])
                unfinished = quest['tasks'][0].get('item', {}).get('id', '').partition(':')[2] in catalogs.UNFINISHED
                self.assertEqual(quest.get('optional', False), unfinished or quest['tasks'][0]['type'] == 'checkmark')
