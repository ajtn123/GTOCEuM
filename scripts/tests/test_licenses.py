# SPDX-License-Identifier: MIT
import io
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

import licenses
from workspace import ROOT

TEXTS = licenses.TEXTS


def jar(terms='MIT', notice='', texts=('MIT.txt',), **inner):
    """Builds a mod's JAR. Without a license it is a library, without a notice it has none."""
    stream = io.BytesIO()
    with ZipFile(stream, 'w') as archive:
        if terms:
            archive.writestr(licenses.METADATA, f'license = "{terms}"')
        if notice is not None:
            archive.writestr(licenses.NOTICE, notice)
        for text in texts:
            archive.writestr(TEXTS + text, text)
        for name, content in inner.items():
            archive.writestr(f'META-INF/jarjar/{name}.jar', content)
    return stream.getvalue()


class LicenseTests(unittest.TestCase):
    def assert_missing(self, expected, content):
        with ZipFile(io.BytesIO(content)) as archive:
            self.assertEqual(licenses.missing(archive), expected)

    def test_notice(self):
        self.assert_missing([], jar())
        self.assert_missing([licenses.NOTICE], jar(notice=None))
        self.assert_missing([TEXTS + 'ISC-potpack.txt'], jar(notice='[ISC](LICENSES/ISC-potpack.txt)'))
        self.assert_missing([], jar(notice='[MIT](LICENSES/MIT.txt)'))

    def test_texts(self):
        terms = 'LGPL-3.0-only AND MIT AND (CC-BY-4.0 OR CC-BY-NC-SA-4.0)'
        complete = {'LGPL-3.0.txt', 'GPL-3.0.txt', 'MIT-Stellaris.txt', 'CC-BY-4.0.txt', 'CC-BY-NC-SA-4.0.txt'}
        self.assert_missing([], jar(terms, texts=complete))
        for text in complete:
            with self.subTest(text=text):
                self.assert_missing([TEXTS + text.replace('-Stellaris', '')], jar(terms, texts=complete - {text}))
        self.assert_missing([], jar('GPL-2.0-or-later', texts=['GPL-2.0.txt']))

    def test_inner_jars(self):
        library = jar(terms=None, notice=None, texts=())
        self.assert_missing([], jar(library=library, notice='library.jar by its author'))
        self.assert_missing(['library.jar in ' + licenses.NOTICE], jar(library=library))
        self.assert_missing([], jar(mod=jar()))
        self.assert_missing([f'mod.jar: {TEXTS}MIT.txt'], jar(mod=jar(texts=())))

    def test_archive_notice(self):
        def git(*args, project):
            path = project.relative_to(ROOT).as_posix()
            return {'rev-parse': 'c0ffee' * 7 + '\n', 'remote': f'https://example.com/{path}.git\n',
                    'status': ' M file\n' if path == 'core' else ''}[args[0]]

        with tempfile.TemporaryDirectory() as tmp, patch.object(licenses, 'git', git):
            files = [Path(tmp) / name for name in ('gtoceum-core-1.jar', 'betterp2p-2.jar', 'pastoral-compat.zip')]
            files[0].write_bytes(jar())
            files[1].write_bytes(jar('GPL-3.0-only', **{'modularui-3': jar('LGPL-3.0-only'), 'library': jar(None)}))
            with ZipFile(files[2], 'w') as archive:
                archive.writestr('NOTICE.md', '# Pack\n\nSPDX-License-Identifier: CC-BY-NC-SA-4.0\n')
            rows = [line for line in licenses.notice(files).splitlines() if 'example.com' in line]
            commit = f'/tree/{"c0ffee" * 7})'
            self.assertEqual(rows, [
                '| betterp2p-2.jar | GPL-3.0-only | [c0ffeec0f](https://example.com/mods/betterp2p' + commit + ' |',
                '| modularui-3.jar in betterp2p-2.jar | LGPL-3.0-only | [c0ffeec0f](https://example.com/mods/modularui'
                + commit + ' |',
                '| gtoceum-core-1.jar | MIT | [c0ffeec0f](https://example.com/core' + commit + ' with uncommitted changes |',
                '| pastoral-compat.zip | CC-BY-NC-SA-4.0 | [c0ffeec0f](https://example.com/resources/pastoral-compat'
                + commit + ' |'])
            files[0].rename(Path(tmp) / 'other.jar')
            with self.assertRaisesRegex(ValueError, 'other.jar'):
                licenses.notice([Path(tmp) / 'other.jar'])
