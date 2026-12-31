# SPDX-License-Identifier: MIT
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import checks
from port import names, translations

PAGE = '''# A page

## What `verify-core` does
## [Linked](https://example.com) names, and more
## Twice
## Twice
```text
## Not a heading
```
'''


class TextTests(unittest.TestCase):
    def test_texts(self):
        def problems(english, chinese):
            return [problem.partition(': ')[2] for problem in checks.texts((), lambda: [('key', english, chinese)])]

        for english, chinese in (('%s of %s', '%2$s 的 %1$s'), ('50%% of %s', '%s 的 50%%'), ('Up to 50%', '最多 50%'),
                                 ('§75 mB in 2.1 billion EU', '21 亿 EU，§a5 mB'), ('21 quadrillion', '2.1 亿亿'),
                                 ('One of 1,024 plates', '1024 块板中的 1 块'), ('', '')):
            with self.subTest(english):
                self.assertEqual(problems(english, chinese), [])
        for english, chinese, problem in (
                ('A works协同', '甲', 'the English text has Chinese in it'),
                ('%s of %s', '%s', 'the languages show different values'),
                ('%s', '%2$s', 'the languages show different values'),
                ('Uses 80 mB of 1,000', '用 1000 中的 320 mB', 'English has 80, Chinese 320'),
                ('3 billion', '3 亿', 'English has 3000000000, Chinese 300000000'),
                ('50% of %s', '%s 的 50%%', 'the game shows this template as it is.'),
                ('0% to 100%%', '0%% 至 100%%', 'the game shows this template as it is.')):
            with self.subTest(problem):
                self.assertEqual([found[:len(problem)] for found in problems(english, chinese)], [problem])

    def test_wordings(self):
        page = '''### Terms

| English | Chinese | Not |
| --- | --- | --- |
| inventory, chance | 物品栏 | 背包, probability |
| jetpack, Shift + click | 喷气背包 | Shift+ |
| | 你 | |

## Licensing
'''

        def problems(english, chinese):
            return [problem.split('"')[1] for problem in checks.wordings((), lambda: [('key', english, chinese)], page)]

        for english, chinese, found in (('A jetpack in your inventory', '物品栏中的§a喷气§r背包', []), ('Shift + click', '你', []),
                                        ('Improbability', '', []), ('Probability: %s', '背包', ['Probability', '背包']),
                                        ('Shift+click', '', ['Shift+']), ('Two probabilitys', '', ['probability'])):
            with self.subTest(english):
                self.assertEqual(problems(english, chinese), found)

    def test_keys(self):
        code = '''
            Component a = Component.translatable("gtoceum_core.grid.title", 1).append(Text.lang("gtoceum_core.grid." + id));
            Component b = Component.translatableWithFallback("gtoceum_core.format", "%s");
            var button = toggle(this::isOn, "gtoceum_core.gui.mode");
            var density = Map.of("gtoceum_core.draconium", 1.4f);
            var module = ParamKey.of("gtocore.multiblock.extension", "gtocore.multiblock.extension.desc");
            private static Component label(String id, Object... args) {
                return Component.translatable("gtoceum_core.tree." + id, args);
            }
            var c = label("done", 1).append(label(id)).append(other.label("foreign"));
        '''
        texts = ['gtoceum_core.grid.title', 'gtoceum_core.gui.mode.on', 'material.gtoceum_core.draconium',
                 'gtoceum_core.tree.done', 'item.gtoceum_core.drill']
        name = 'core/src/main/java/A.java'

        def problems(code, registered=('item.gtoceum_core.drill',)):
            with (tempfile.TemporaryDirectory() as folder, patch.object(checks, 'ROOT', Path(folder)),
                  patch.object(translations, 'LOCALIZATION', Path(folder)),
                  patch.object(names, 'registered', lambda: set(registered))):
                for path, content in {name: code, 'gtoceum_core/en_us.json': json.dumps(dict.fromkeys(texts, 'Text')),
                                      'gtoceum_tooltips/en_us.json': '{}'}.items():
                    (Path(folder) / path).parent.mkdir(parents=True, exist_ok=True)
                    (Path(folder) / path).write_text(content)
                return list(checks.keys([name]))

        self.assertEqual(problems(code), [])
        for call, key in (('Component.translatable("gtocore.machine.tier")', 'gtocore.machine.tier'),
                          ('String KEY = "gtoceum_core.gui.title";', 'gtoceum_core.gui.title'),
                          ('label("gone")', 'gtoceum_core.tree.gone')):
            with self.subTest(key):
                self.assertEqual(problems(code + call), [f'{name}: no text for {key}'])
        self.assertEqual(len(problems(code, ['item.gtoceum_core.drill', 'item.gtoceum_core.saw'])), 1)


class PageTests(unittest.TestCase):
    def test_anchors(self):
        self.assertEqual(list(checks.anchors(PAGE)),
                         ['a-page', 'what-verify-core-does', 'linked-names-and-more', 'twice', 'twice-1'])

    def problems(self, check, text):
        with tempfile.TemporaryDirectory() as folder, patch.object(checks, 'ROOT', Path(folder).resolve()):
            for name, content in {'docs/a.md': PAGE, 'README.md': text, '.gitmodules': 'path = mods/fork\n'}.items():
                path = Path(folder) / name
                path.parent.mkdir(exist_ok=True)
                path.write_text(content)
            return list(check(['docs/a.md', 'README.md']))

    def test_links(self):
        good = ('[a](docs/a.md#twice-1) [b](docs) [c](#here) [d](https://example.com/x) `[e](gone.md)` '
                '[f](mods/fork/README.md) [g](mods/fork)\n# Here')
        self.assertEqual(self.problems(checks.links, good), [])
        for link in ('docs/A.md', 'docs/a.md#not-a-heading', '#gone', '../outside.md', 'gone/'):
            with self.subTest(link):
                self.assertEqual(len(self.problems(checks.links, f'[x]({link})')), 1)

    def test_mentions(self):
        self.assertEqual(self.problems(checks.mentions, 'See docs/a.md and run dev.ps1 verify-core or dev.ps1 build. '
                                                        'https://example.com/docs/b.md'), [])
        self.assertEqual(self.problems(checks.mentions, 'See docs/b.md. Run dev.ps1 build-everything.'),
                         ['README.md: docs/b.md does not exist', 'README.md: dev.ps1 has no command build-everything'])
