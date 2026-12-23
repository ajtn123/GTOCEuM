# SPDX-License-Identifier: MIT
import json
import pathlib
import tempfile
import unittest

import port_tooltips


class TooltipWording(unittest.TestCase):
    def wording(self, changes=None):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        path = pathlib.Path(folder.name)
        (path / 'changes.json').write_text(json.dumps(changes or {}), encoding='utf-8')
        return port_tooltips.Wording(path)

    def convert(self, code, changes=None):
        wording = self.wording(changes)
        return wording.convert(code, lambda position: 'mill'), wording

    def test_texts_become_keys(self):
        code, wording = self.convert('{ t.feature(t.tr("用EMI查看%s", "See %s in EMI", tier)); }')
        self.assertEqual(code, '{ t.feature(t.tr("gtoceum_tooltips.mill.1", tier)); }')
        self.assertEqual(wording.texts['gtoceum_tooltips.mill.1'], ('See %s in JEI', '用JEI查看%s'))

    def test_joined_values_become_arguments(self):
        self.assertEqual(port_tooltips.template('"Saves " + share + "% of time"'), ('Saves %s%% of time', ['share']))

    def test_changed_and_removed_lines(self):
        changes = {'gtoceum_tooltips.mill.1': {'en': 'Ours', 'zh': '我们'}, 'gtoceum_tooltips.mill.2': None}
        code, wording = self.convert('{ t.feature(t.tr("甲", "A")); t.feature(t.tr("乙", "B")); }', changes)
        self.assertEqual(code, '{ t.feature(t.tr("gtoceum_tooltips.mill.1"));  }')
        self.assertEqual(wording.texts['gtoceum_tooltips.mill.1'], ('Ours', '我们'))

    def test_stale_change_is_an_error(self):
        wording = self.wording({'gtoceum_tooltips.mill.9': None})
        with self.assertRaisesRegex(ValueError, 'mill.9'):
            wording.write(set())

    def test_unused_tooltips_are_left_out(self):
        texts = {'Tips': 'final class Tips {\n    static final int USED = OTHER;\n\n    static final int OTHER = 1;\n\n'
                         '    static final int SPARE = 2;\n}\n'}
        pruned = port_tooltips.prune(texts, 'Tips.USED')['Tips']
        self.assertIn('OTHER = 1', pruned)
        self.assertNotIn('SPARE', pruned)


if __name__ == '__main__':
    unittest.main()
