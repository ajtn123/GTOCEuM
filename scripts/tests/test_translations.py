# SPDX-License-Identifier: MIT
import json
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from port import translations

HEADER = '# SPDX-License-Identifier: MIT\n'


class Translations(unittest.TestCase):
    def test_nested_keys_are_joined(self):
        branch = {'block': {'a': 'A', 'gui': {'_value': 'GUI', '0': 'Zero'}}, 'x.y': 'XY'}
        self.assertEqual(dict(translations.flatten(branch)),
                         {'block.a': 'A', 'block.gui': 'GUI', 'block.gui.0': 'Zero', 'x.y': 'XY'})
        for invalid in ({'a..b': 'text'}, {'_value': 'text'}, {'a': {'_value': {'b': 'text'}}}):
            with self.assertRaisesRegex(ValueError, 'Invalid key'):
                dict(translations.flatten(invalid))

    def test_source_needs_a_license_and_whole_texts(self):
        for source in ('key: text\n', HEADER.replace('MIT', 'MIT-0')):
            with self.assertRaisesRegex(ValueError, 'SPDX-License-Identifier: MIT"'):
                translations.check_source('a.yaml', source, 'MIT')
        for line in ('key: Use circuit #1', '  - Use circuit #1', '    24: Circuit #1'):
            with self.assertRaisesRegex(ValueError, 'a.yaml:2'):
                translations.check_source('a.yaml', HEADER + line, 'MIT')
        for line in ('key: "Use circuit #1"', "- 'Use circuit #1'", '# See issue #1', '  # key: a #1', 'key: C#',
                     'key: # a note'):
            translations.check_source('a.yaml', HEADER + line, 'MIT')

    def test_languages_must_agree(self):
        def check(english, chinese):
            translations.check_texts({'en_us': english, 'zh_cn': chinese})

        check({'a': 'A', 'gtoceum_tooltips.mill.1': '', 'quests.x.1.quest_desc': ['A', 'B']},
              {'a': '甲', 'gtoceum_tooltips.mill.1': '', 'quests.x.1.quest_desc': ['甲', '乙']})
        for english, chinese, message in (
                ({'a': 'A', 'b': 'B'}, {'a': '甲'}, 'one language only'),
                ({'q.quest_desc': ['A', 'B']}, {'q.quest_desc': ['甲']}, '2 paragraphs in English and 1 in Chinese'),
                ({'q.quest_desc': ['A', 'B']}, {'q.quest_desc': '甲乙'}, 'list of paragraphs'),
                ({'q.quest_desc': 'A'}, {'q.quest_desc': '甲'}, 'list of paragraphs'),
                ({'a': ['A']}, {'a': ['甲']}, 'list of paragraphs'),
                ({'q.quest_desc': ['A', '']}, {'q.quest_desc': ['甲', '乙']}, 'empty paragraph'),
                ({'q.quest_desc': [{'Note': 'A'}]}, {'q.quest_desc': ['甲']}, 'needs quotes'),
                ({'a': ''}, {'a': ''}, 'no text'),
                ({'gtoceum_tooltips.mill.1': ''}, {'gtoceum_tooltips.mill.1': '甲'}, 'no text')):
            with self.subTest(message=message, english=english), self.assertRaisesRegex(ValueError, message):
                check(english, chinese)

    def test_keys_go_to_their_own_files(self):
        texts = {'en_us': {'block.a': 'A', 'gtoceum_tooltips.mill.1': 'Mill', 'gtoceum_tooltips.mill.2': ''},
                 'zh_cn': {'block.a': '甲', 'gtoceum_tooltips.mill.1': '磨', 'gtoceum_tooltips.mill.2': ''}}
        texts['en_us']['quests.x.title'] = texts['zh_cn']['quests.x.title'] = 'X'
        self.assertEqual(translations.core_texts(texts['en_us']), {'block.a': 'A'})
        self.assertEqual(translations.tooltip_changes(texts),
                         {'gtoceum_tooltips.mill.1': ('Mill', '磨'), 'gtoceum_tooltips.mill.2': None})


class LanguageFiles(unittest.TestCase):
    TEXTS = {'en_us': {'block.a': 'A', 'gtoceum_tooltips.mill.1': 'Mill', 'gtoceum_tooltips.mill.2': ''},
             'zh_cn': {'block.a': '甲', 'gtoceum_tooltips.mill.1': '磨', 'gtoceum_tooltips.mill.2': ''}}

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        patch = mock.patch.multiple(translations, LOCALIZATION=self.folder, load=lambda: ({}, self.TEXTS),
                                    quest_files=lambda texts: {})
        patch.start()
        self.addCleanup(patch.stop)
        for language, other, mill, block in (('en_us', "GTOCore's", 'Mill', 'A'), ('zh_cn', '原文', '磨', '甲')):
            self.write('gtoceum_core', language, {'block.a': block, 'block.b': other})
            self.write('gtoceum_tooltips', language,
                       {'gtoceum_tooltips.mill.1': mill, 'gtoceum_tooltips.mill.3': other})

    def write(self, namespace, language, texts):
        path = self.folder / namespace / f'{language}.json'
        path.parent.mkdir(exist_ok=True)
        path.write_text(json.dumps(texts, ensure_ascii=False, indent=2) + '\n')

    def test_folders_keep_licenses_and_languages_apart(self):
        def add(name):
            path = self.folder / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.touch()
            return path

        good = [('gto', 'zh_cn', add('gto/zh_cn/core.yaml')), ('mit', 'en_us', add('mit/en_us/quests/tech_1.yaml'))]
        self.assertEqual(list(translations.sources()), good)
        for name in ('mit/en_us.yaml', 'mit/quests/en_us/a.yaml', 'mine/en_us/a.yaml', 'mit/en_us/a.yml', 'a.yaml'):
            path = add(name)
            with self.subTest(name), self.assertRaisesRegex(ValueError, '<license>/<language>'):
                list(translations.sources())
            path.unlink()

    def test_matching_files_pass(self):
        translations.check()

    def test_changed_tooltip_lines_are_written(self):
        self.write('gtoceum_tooltips', 'zh_cn', {'gtoceum_tooltips.mill.1': '旧', 'gtoceum_tooltips.mill.3': '原文'})
        with self.assertRaisesRegex(ValueError, r'port-lang[^$]*gtoceum_tooltips.zh_cn\.json'):
            translations.check()
        files = translations.tooltip_files(self.TEXTS)
        self.assertEqual(json.loads(files[self.folder / 'gtoceum_tooltips/zh_cn.json']),
                         {'gtoceum_tooltips.mill.1': '磨', 'gtoceum_tooltips.mill.3': '原文'})

    def test_stale_core_texts_are_named(self):
        self.write('gtoceum_core', 'en_us', {'block.a': 'Old', 'block.b': "GTOCore's"})
        with self.assertRaisesRegex(ValueError, r'port-lang[^$]*block\.a'):
            translations.check()

    def test_added_and_left_out_lines_need_the_machines(self):
        for present in ({}, {'gtoceum_tooltips.mill.1': 'Mill', 'gtoceum_tooltips.mill.2': 'Left out'}):
            self.write('gtoceum_tooltips', 'en_us', present)
            with self.assertRaisesRegex(ValueError, 'port-machines'):
                translations.check()


class QuestFiles(unittest.TestCase):
    TEXTS = {'quests.tech.title': 'Steam', 'quests.tech.A1100B.quest_desc': ['Second'],
             'quests.tech.A1100A.quest_desc': ['First', 'More'], 'quests.tech.A1100A.title': 'Tools', 'block.a': 'A'}

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        patch = mock.patch.object(translations, 'QUESTS', self.folder)
        patch.start()
        self.addCleanup(patch.stop)
        (self.folder / 'chapters').mkdir()
        self.chapter('tech', 'A10000', 'A1100A', 'A1100B', 'A1100C')

    def chapter(self, name, *ids):
        first, *quests = ['0' * 10 + id for id in ids]
        (self.folder / f'chapters/{name}.json5').write_text(
            json.dumps({'id': first, 'quests': [{'id': id} for id in quests]}))

    def files(self, **changed):
        texts = self.TEXTS | {key.replace('__', '.'): text for key, text in changed.items()}
        return translations.quest_files({'en_us': texts})

    def test_texts_follow_the_chapter(self):
        (path, content), = self.files().items()
        self.assertEqual(path, self.folder / 'lang/en_us/tech.json5')
        self.assertEqual(list(json.loads(content).items()), [
            ('chapter.0000000000A10000.title', 'Steam'), ('quest.0000000000A1100A.title', 'Tools'),
            ('quest.0000000000A1100A.quest_desc', ['First', 'More']),
            ('quest.0000000000A1100B.quest_desc', ['Second'])])

    def test_unknown_texts_and_files_are_errors(self):
        for key in ('A1100D', '100A', '0000000000A1100A'):
            with self.assertRaisesRegex(ValueError, f"'{key}.title'.*last six digits"):
                self.files(**{f'quests__tech__{key}__title': 'Gone'})
        with self.assertRaisesRegex(ValueError, 'No chapter file'):
            self.files(quests__magic__title='Magic')
        stale = self.folder / 'lang/en_us/old.json5'
        stale.parent.mkdir(parents=True)
        stale.write_text('{}')
        with self.assertRaisesRegex(ValueError, 'old.json5'):
            self.files()

    def test_every_chapter_needs_a_title(self):
        self.chapter('magic', 'B10000')
        with self.assertRaisesRegex(ValueError, 'magic has no title'):
            self.files()

    def test_chapter_groups_are_localized_and_own_their_chapters(self):
        group = '0000000000A00000'
        (self.folder / 'chapter_groups.json5').write_text(json.dumps({'chapter_groups': [{'id': group}]}))
        with self.assertRaisesRegex(ValueError, 'Missing chapter group title'):
            self.files()
        files = self.files(quests__chapter_groups__A00000__title='Technology')
        self.assertEqual(json.loads(files[self.folder / 'lang/en_us/chapter_group.json5']),
                         {'chapter_group.0000000000A00000.title': 'Technology'})
        chapter = {'id': '0000000000A10000', 'group': group, 'quests': []}
        translations.check_ids({'tech': chapter}, [group])
        for groups in ([group, group], [], ['0000000000B00000'], ['0000000000A10000']):
            with self.subTest(groups=groups), self.assertRaises(ValueError):
                translations.check_ids({'tech': chapter}, groups)

    def test_ids_follow_the_chapter(self):
        def check(*ids, tasks=(), rewards=()):
            first, *quests = ['0' * 10 + id for id in ids]
            parts = {'tasks': [{'id': '0' * 10 + id} for id in tasks],
                     'rewards': [{'id': '0' * 10 + id} for id in rewards]}
            translations.check_ids({
                'tech_1': {'id': '0000000000A10000', 'quests': [{'id': '0000000000A11001'}]},
                'tech_2': {'id': first, 'quests': [{'id': id} | parts for id in quests]}})

        check('A20000', 'A21001', tasks=['A22001', 'A22002'], rewards=['A23001'])
        for ids, parts, message in (
                (['120000'], {}, 'A10000'), (['A20001'], {}, 'A10000'), (['A2000'], {}, 'A10000'),
                (['A10000'], {}, 'in use twice'), (['A20000', 'A21001', 'A21001'], {}, 'in use twice'),
                (['A20000', 'A11002'], {}, 'A21001'), (['A20000', 'A2101'], {}, 'A21001'),
                (['A20000', 'A2100a'], {}, 'A21001'), (['A20000', 'A21001'], {'tasks': ['A21002']}, 'A22001'),
                (['A20000', 'A21001'], {'rewards': ['A22001']}, 'A23001')):
            with self.subTest(ids=ids, **parts), self.assertRaisesRegex(ValueError, message):
                check(*ids, **parts)
