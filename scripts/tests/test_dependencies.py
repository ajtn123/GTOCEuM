# SPDX-License-Identifier: MIT
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from audit import dependencies

LOG = """\
[01:53:37] [main/INFO] [FMLLoader/]:  - mods/renderer.jar
[01:53:37] [main/INFO] [FMLLoader/]:  - mods/translations.jar
[01:53:37] [main/INFO] [FMLLoader/]:  - mods/magic.jar > library.jar
 - renderer (jar(mods/renderer.jar))
 - magic (jar(mods/magic.jar))
 - spells (jar(mods/magic.jar > spells.jar))
 - gtoceum_core (composite(classes, resources))
"""


class LoadedMods(unittest.TestCase):
    def loaded(self, *jars):
        with TemporaryDirectory() as folder, patch.object(dependencies, 'LOGS', Path(folder)):
            (dependencies.LOGS / 'login.log').write_text(LOG)
            mods = dependencies.LOGS / 'mods'
            mods.mkdir()
            for jar in jars:
                (mods / jar).touch()
            return dependencies.loaded_mods('client', 'login', mods)

    def test_jars_without_a_mod_id_are_accepted(self):
        self.assertEqual(self.loaded('renderer.jar', 'translations.jar', 'magic.jar'), {
            'renderer': 'renderer.jar', 'magic': 'magic.jar', 'spells': 'magic.jar > spells.jar',
            'gtoceum_core': 'core'})

    def test_other_differences_between_log_and_pack_are_rejected(self):
        for jars in ('renderer.jar', 'magic.jar'), ('renderer.jar', 'translations.jar', 'magic.jar', 'new.jar'):
            with self.subTest(jars=jars), self.assertRaisesRegex(ValueError, 'does not match the staged pack'):
                self.loaded(*jars)
