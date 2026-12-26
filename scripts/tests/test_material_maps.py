# SPDX-License-Identifier: MIT
import json
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from pack import pastoral


@unittest.skipUnless((pastoral.SOURCE / 'pack.mcmeta').is_file(), 'Requires Pastoral Compat')
class MaterialPackTests(unittest.TestCase):
    def test_labpbr_in_distributed_pack(self):
        # Check the player-facing archive. A source-only check misses packaging filters.
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / 'pastoral-compat.zip'
            pastoral.build(path)
            with ZipFile(path) as pack:
                self.assertEqual(pack.read('assets/minecraft/optifine/texture.properties').strip(),
                                 b'format=lab-pbr/1.3')
                names = set(pack.namelist())
                self.assertEqual(len(names), len(pack.infolist()))
                normal = {s[:-6] for s in names if s.endswith('_n.png')}
                specular = {s[:-6] for s in names if s.endswith('_s.png')}
                self.assertEqual(normal, specular)
                colors = {s[:-4] for s in names if '/textures/block/' in s and s.endswith('.png')
                          and not s.endswith(('_n.png', '_s.png'))}
                self.assertFalse(any(name.startswith('assets/minecraft/') for name in colors))
                swatches = json.loads((pastoral.SOURCE / 'src/pastoral-relief.json').read_text())
                vanilla = {'assets/minecraft/textures/block/' + tile for tile in swatches}
                self.assertEqual(normal, colors | vanilla)
                self.assertIn('assets/gtceu/textures/block/stones/dark_concrete/stone', normal)
                self.assertIn('assets/minecraft/textures/block/diamond_ore', normal)
                for name in names:
                    if not name.endswith('.png.mcmeta') or name[:-11] not in colors:
                        continue
                    animation = json.loads(pack.read(name)).get('animation')
                    if animation:
                        for suffix in ('_n', '_s'):
                            self.assertEqual(json.loads(pack.read(name[:-11] + suffix + '.png.mcmeta')),
                                             {'animation': animation}, name)
