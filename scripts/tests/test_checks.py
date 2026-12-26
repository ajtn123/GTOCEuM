# SPDX-License-Identifier: MIT
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import checks

PAGE = '''# A page

## What `verify-core` does
## [Linked](https://example.com) names, and more
## Twice
## Twice
```text
## Not a heading
```
'''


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
