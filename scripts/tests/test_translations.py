# SPDX-License-Identifier: MIT
import json
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from port import translations
from workspace import Mod

HEADER = '# SPDX-License-Identifier: MIT\n'


class Translations(unittest.TestCase):
    def test_planet_names_override_each_provider_only_in_the_pack(self):
        key = 'dimension.minecraft.overworld'
        entries = {'planet_names.ae2.' + key: 'Pelara', 'planet_names.gtceu.' + key: 'Pelara',
                   'gtoceum_core.galaxy.lumen': 'Lumen System'}
        self.assertEqual(translations.core_texts(entries), {'gtoceum_core.galaxy.lumen': 'Lumen System'})
        files = translations.planet_files({'en_us': entries})
        self.assertEqual({path.relative_to(translations.LOCALIZATION).as_posix(): json.loads(data)
                          for path, data in files.items()},
                         {f'planet_names/{mod}/lang/en_us.json': {key: 'Pelara'} for mod in ('ae2', 'gtceu')})
        for other in (key, 'planet_names.ftblibrary.' + key):
            with self.assertRaisesRegex(ValueError, 'Conflicting planet names'):
                translations.planet_files({'en_us': entries | {other: 'Overworld'}})
        for bad in ('planet_names.bad/path.key', 'planet_names.missing_key'):
            with self.assertRaisesRegex(ValueError, 'Invalid planet name'):
                translations.planet_files({'en_us': {bad: 'Pelara'}})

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

        check({'a': 'A', 'quests.x.1.quest_desc': ['A', 'B'], 'quests.x.1.story': ['A']},
              {'a': '甲', 'quests.x.1.quest_desc': ['甲', '乙'], 'quests.x.1.story': ['甲']})
        for english, chinese, message in (
                ({'a': 'A', 'b': 'B'}, {'a': '甲'}, 'one language only'),
                ({'q.quest_desc': ['A', 'B']}, {'q.quest_desc': ['甲']}, '2 paragraphs in English and 1 in Chinese'),
                ({'q.quest_desc': ['A', 'B']}, {'q.quest_desc': '甲乙'}, 'list of paragraphs'),
                ({'q.quest_desc': 'A'}, {'q.quest_desc': '甲'}, 'list of paragraphs'),
                ({'a': ['A']}, {'a': ['甲']}, 'list of paragraphs'),
                ({'q.story': ['A']}, {'q.story': ['甲', '乙']}, '1 paragraphs in English and 2 in Chinese'),
                ({'q.story': 'A'}, {'q.story': '甲'}, 'list of paragraphs'),
                ({'q.quest_desc': ['A', '']}, {'q.quest_desc': ['甲', '乙']}, 'empty paragraph'),
                ({'q.quest_desc': [{'Note': 'A'}]}, {'q.quest_desc': ['甲']}, 'needs quotes'),
                ({'a': ''}, {'a': ''}, 'no text'),
                ({'a': '1,024 mB'}, {'a': '1024 mB'}, 'plain digits'),
                ({'q.quest_desc': ['2100000000 EU']}, {'q.quest_desc': ['21 亿 EU']}, '"1 亿" as plain digits'),
                ({'a': 'Takes about an hour'}, {'a': '需要 1 小时'}, 'exact value from the code instead of "about an hour"'),
                ({'a': 'Takes 60 seconds'}, {'a': '大约 60 秒'}, 'exact value from the code instead of "约 6"'),
                ({'a': '2.1×10^16 EU'}, {'a': '2.1×10^16 EU'}, 'exact value from the code'),
                ({'gtoceum_tooltips.mill.1': ''}, {'gtoceum_tooltips.mill.1': '甲'}, 'no text')):
            with self.subTest(message=message, english=english), self.assertRaisesRegex(ValueError, message):
                check(english, chinese)

    def test_keys_go_to_their_own_files(self):
        texts = {'en_us': {'block.a': 'A', 'gtoceum_tooltips.mill.1': 'Mill'},
                 'zh_cn': {'block.a': '甲', 'gtoceum_tooltips.mill.1': '磨'}}
        texts['en_us']['quests.x.title'] = texts['zh_cn']['quests.x.title'] = 'X'
        self.assertEqual(translations.core_texts(texts['en_us']), {'block.a': 'A'})
        self.assertEqual(translations.tooltip_changes(texts), {'gtoceum_tooltips.mill.1': ('Mill', '磨')})


class LanguageFiles(unittest.TestCase):
    TEMPLATES = {'en_us': {'wireless_replacements': {'Wireless': 'ME'}}, 'zh_cn': {'wireless_replacements': {'无线': 'ME'}}}
    TEXTS = {'en_us': {'block.a': 'A', 'gtoceum_tooltips.mill.1': 'Mill'},
             'zh_cn': {'block.a': '甲', 'gtoceum_tooltips.mill.1': '磨'}}
    DRILL = {'en_us': {'item.ours.lv_drill': 'LV Drill'}, 'zh_cn': {'item.ours.lv_drill': 'LV 钻头'}}

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        for name in ('ours', 'absent'):
            (self.folder / 'mods' / name).mkdir(parents=True)
        (self.folder / 'mods/ours/.git').touch()
        patch = mock.patch.multiple(
            translations, LOCALIZATION=self.folder, ROOT=self.folder, quest_files=lambda texts: {},
            MODS=[Mod(f'mods/{id}', id, f'{id}-*.jar') for id in ('ours', 'absent')],
            load=lambda: (self.TEMPLATES, {translations.CORE: self.TEXTS, 'ours': self.DRILL, 'absent': self.DRILL}))
        patch.start()
        self.addCleanup(patch.stop)
        for language, other, mill, block in (('en_us', "GTOCore's", 'Mill', 'A'), ('zh_cn', '原文', '磨', '甲')):
            self.write('gto', language, {'block.b': other}, name='names')
            self.write('gtoceum_core', language, {'block.a': block, 'block.b': other})
            self.write('gtoceum_tooltips', language,
                       {'gtoceum_tooltips.mill.1': mill, 'gtoceum_tooltips.mill.3': other})
        for path, content in translations.mod_files({'ours': self.DRILL}).items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content)

    def write(self, namespace, language, texts, name=''):
        path = self.folder / namespace / language / f'{name}.json' if name else self.folder / namespace / f'{language}.json'
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(texts, ensure_ascii=False, indent=2) + '\n')

    def test_folders_keep_licenses_and_languages_apart(self):
        def add(name):
            path = self.folder / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.touch()
            return path

        good = [('gto', 'zh_cn', translations.CORE, add('gto/zh_cn/core.yaml')),
                ('mit', 'en_us', 'ours', add('mit/en_us/mods/ours.yaml')),
                ('mit', 'en_us', translations.CORE, add('mit/en_us/quests/tech_1.yaml'))]
        self.assertEqual(list(translations.sources()), good)
        places = '<license>/<language>'
        for name, message in (
                ('mit/en_us.yaml', places), ('mit/quests/en_us/a.yaml', places), ('mine/en_us/a.yaml', places),
                ('mit/en_us/a.yml', places), ('a.yaml', places), ('gto/en_us/mods/ours.yaml', "GTOCore's texts"),
                ('mit/en_us/mods/theirs.yaml', 'after the ID'), ('mit/en_us/mods/ours/a.yaml', 'after the ID')):
            path = add(name)
            with self.subTest(name), self.assertRaisesRegex(ValueError, message):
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

    def test_stale_core_texts_are_errors(self):
        for texts in ({'block.a': 'Old', 'block.b': "GTOCore's"}, {'block.a': 'A', 'block.b': 'Old'}, {'block.a': 'A'}):
            self.write('gtoceum_core', 'en_us', texts)
            with self.assertRaisesRegex(ValueError, r'port-lang[^$]*gtoceum_core.en_us\.json'):
                translations.check()

    def test_names_from_gtocore(self):
        key = 'gtoceum_core.technology.wireless_power'
        self.write('gto', 'en_us', {key: 'Wireless Power', 'block.a': None}, name='names')
        files = translations.core_files(self.TEMPLATES, self.TEXTS)
        self.assertEqual(json.loads(files[self.folder / 'gtoceum_core/en_us.json']),
                         {'block.a': 'A', key: 'ME Power'})
        self.write('gto', 'en_us', {'block.c': None}, name='names')
        with self.assertRaisesRegex(ValueError, r"no name for \['block.c'\]"):
            translations.core_files(self.TEMPLATES, self.TEXTS)

    def test_mods_get_their_texts_and_the_script(self):
        folder = self.folder / 'mods/ours'
        files = translations.mod_files({'ours': self.DRILL, 'absent': self.DRILL})
        self.assertEqual({path.relative_to(folder).as_posix() for path in files}, {
            'gradle/localization.gradle', 'gradle/localization.json', 'src/localization/ours/en_us.json',
            'src/localization/ours/zh_cn.json'})
        self.assertEqual(json.loads(files[folder / 'src/localization/ours/zh_cn.json']),
                         {'item.ours.lv_drill': '§7LV§r钻头'})
        # A mod without texts of ours gets the format for its own.
        self.assertEqual({path.name for path in translations.mod_files({})}, {'localization.gradle', 'localization.json'})
        (folder / 'gradle/localization.gradle').unlink()
        with self.assertRaisesRegex(ValueError, r'port-lang[^$]*localization\.gradle'):
            translations.check()

    def test_all_texts_of_a_mod_have_one_format(self):
        for path, texts in (('src/main/resources/assets/ours/lang/zh_cn.json', {'a': '已有3个', 'b': '旧'}),
                            ('src/generated/resources/assets/ours/lang/zh_cn.json', {'b': 'ME 接口'})):
            path = self.folder / 'mods/ours' / path
            path.parent.mkdir(parents=True)
            path.write_text(json.dumps(texts))
        self.assertEqual(translations.merged('ours', 'zh_cn'),
                         {'a': '已有 3 个', 'b': '旧', 'item.ours.lv_drill': '§7LV§r钻头'})

    def test_lines_no_tooltip_shows_need_the_machines(self):
        self.write('gtoceum_tooltips', 'en_us', {'gtoceum_tooltips.mill.3': "GTOCore's"})
        with self.assertRaisesRegex(ValueError, 'port-machines'):
            translations.check()


class Parts(unittest.TestCase):
    """A page of the quest book can have a part in each license folder."""

    def load(self, *files):
        """The English and the Chinese texts of files with the same text in both languages."""
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.multiple(translations, LOCALIZATION=Path(folder), MODS=[Mod('mods/ours', 'ours', 'ours-*.jar')]):
            for name, *lines in files:
                license, *rest = name.split('/')
                for language in rest[:1] if rest[0] in translations.LANGUAGES else translations.LANGUAGES:
                    path = Path(folder, license, language, *rest[rest[0] in translations.LANGUAGES:]).with_suffix('.yaml')
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text(f'# SPDX-License-Identifier: {translations.LICENSES[license]}\n' + '\n'.join(lines))
            return translations.load()[1][translations.CORE]

    def test_parts_are_joined(self):
        texts = self.load(('mit/quests/mills', 'quests.mills.A1:', '  title: Mill', '  quest_desc: [Ours]',
                           'quests.mills.A2.quest_desc: [Alone]'),
                          ('gto/quests/mills', 'quests.mills.A1:', '  story: [Once, Twice]', '  quest_desc: [Theirs, More]'))
        for language in translations.LANGUAGES:
            self.assertEqual(texts[language], {
                'quests.mills.A1.title': 'Mill', 'quests.mills.A1.story': ['Once', 'Twice'],
                'quests.mills.A1.quest_desc': ['Theirs', 'More', 'Ours'], 'quests.mills.A2.quest_desc': ['Alone']})

    def test_each_part_is_complete(self):
        ours, theirs = 'quests.mills.A1.quest_desc: [A, B]', 'quests.mills.A1.quest_desc: [A]'
        for files, message in (
                # The sums agree here, but a part of each language is missing.
                ([('mit/en_us/a', ours), ('mit/zh_cn/a', theirs), ('gto/en_us/a', theirs), ('gto/zh_cn/a', ours)],
                 '2 paragraphs in English and 1 in Chinese|1 paragraphs in English and 2 in Chinese'),
                ([('mit/a', ours), ('gto/en_us/a', theirs)], 'one language only'),
                ([('mit/a', ours), ('mit/b', theirs)], 'is in both .*a.yaml and .*b.yaml'),
                ([('mit/a', 'quests.mills.A1.title: A'), ('gto/a', 'quests.mills.A1.title: B')], 'is in both')):
            with self.subTest(files), self.assertRaisesRegex(ValueError, message):
                self.load(*files)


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

    def test_a_story_stands_above_the_tips(self):
        (_, content), = self.files(quests__tech__A1100A__story=['Once', 'Twice'], quests__tech__A1100C__story=['Alone']).items()
        self.assertEqual(list(json.loads(content).items())[2:], [
            ('quest.0000000000A1100A.quest_desc', ['§7§oOnce', '§7§oTwice', '', 'First', 'More']),
            ('quest.0000000000A1100B.quest_desc', ['Second']),
            ('quest.0000000000A1100C.quest_desc', ['§7§oAlone'])])

    def test_a_task_can_have_a_title(self):
        (self.folder / 'chapters/tech.json5').write_text(json.dumps({'id': '0000000000A10000', 'quests': [
            {'id': '0000000000A1100A', 'tasks': [{'id': '0000000000A12001'}, {'id': '0000000000A12002'}]},
            {'id': '0000000000A1100B'}]}))
        (_, content), = self.files(quests__tech__A12002__title='Any petal').items()
        self.assertEqual(list(json.loads(content).items())[3:], [
            ('task.0000000000A12002.title', 'Any petal'), ('quest.0000000000A1100B.quest_desc', ['Second'])])

    def test_unknown_texts_and_files_are_errors(self):
        for key in ('A1100D', 'A12001', '100A', '0000000000A1100A'):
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
