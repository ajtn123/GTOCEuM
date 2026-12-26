# SPDX-License-Identifier: MIT
"""Recipe sounds are looping positional sound events in the Blocks category."""
import json
import unittest

from port.common import ASSETS, CORE_JAVA, ROOT
from port.recipe_types import ARC_REPLACEMENTS, MACHINE_LOOPS


class RecipeSoundsTest(unittest.TestCase):
    def test_registered_loops_are_localized_mono_vorbis(self):
        java = (CORE_JAVA / 'common/data/GTORecipeTypes.java').read_text()
        sounds = json.loads((ASSETS / 'sounds.json').read_text())
        translations = [json.loads((ROOT / f'localization/gtoceum_core/{lang}.json').read_text())
                        for lang in ('en_us', 'zh_cn')]
        self.assertEqual(sounds.keys(), MACHINE_LOOPS)
        for name, event in sounds.items():
            self.assertEqual(java.count(f'.setSound(REGISTRATE.sound("{name}").register())'), 1)
            self.assertEqual(event['sounds'], [{'name': f'gtoceum_core:{name}', 'type': 'file'}])
            self.assertEqual(event['subtitle'], 'gtoceum_core.subtitle.' + name)
            for language in translations:
                self.assertTrue(language[event['subtitle']])
            # Ogg's segment table determines where the identification packet starts.
            data = (ASSETS / f'sounds/{name}.ogg').read_bytes()
            self.assertEqual(data[:4], b'OggS')
            offset = 27 + data[26]
            self.assertEqual(data[offset:offset+7], b'\x01vorbis')
            self.assertEqual(data[offset+11], 1, name)  # stereo streams cannot be positioned
            self.assertTrue(data[data.rindex(b'OggS') + 5] & 4, name)  # last page closes the stream

    def test_process_sounds_reach_the_intended_types(self):
        java = (CORE_JAVA / 'common/data/GTORecipeTypes.java').read_text()
        for sound, ids in ARC_REPLACEMENTS.items():
            for name in ids:
                registration = java.split(f'= register("{name}",', 1)[1].split('.register();', 1)[0]
                self.assertIn(f'.setSound(GTSoundEntries.{sound})', registration, name)
