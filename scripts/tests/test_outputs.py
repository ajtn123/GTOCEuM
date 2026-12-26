# SPDX-License-Identifier: MIT
import tempfile
import unittest
from pathlib import Path

from port.common import Outputs


class OutputsTest(unittest.TestCase):
    def make_outputs(self, root):
        return Outputs('record', root=root, records=root)

    def test_unchanged_file_is_not_replaced_and_stale_is_removed(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            target = root / 'same.json'
            target.write_text('{\n  "a": 1\n}\n')
            stale = root / 'stale.json'
            stale.write_text('old')
            record = root / 'record.txt'
            record.write_text('same.json\nstale.json\n')
            stamp = target.stat().st_mtime_ns
            out = self.make_outputs(root)
            out.json(target, {'a': 1})
            out.close()
            self.assertEqual(target.stat().st_mtime_ns, stamp)
            self.assertFalse(stale.exists())

    def test_rejects_path_outside_root(self):
        with tempfile.TemporaryDirectory() as tmp, tempfile.TemporaryDirectory() as other:
            out = self.make_outputs(tmp)
            with self.assertRaises(ValueError):
                out.json(Path(other) / 'outside.json', {})

    def test_invalid_manifest_stops_before_publishing(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / 'core'
            root.mkdir()
            (root / 'record.txt').write_text('../outside.json\n')
            out = self.make_outputs(root)
            out.json(root / 'new.json', {})
            with self.assertRaises(ValueError):
                out.close()
            self.assertFalse((root / 'new.json').exists())
