# SPDX-License-Identifier: MIT
import json
import struct
import tempfile
import unittest
import zlib
from pathlib import Path
from zipfile import ZipFile

from pack import pastoral


@unittest.skipUnless((pastoral.SOURCE / 'pack.mcmeta').is_file(), 'Requires Pastoral Compat')
class MaterialPackTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        # Check the player-facing archive. A source-only check misses packaging filters.
        folder = cls.enterClassContext(tempfile.TemporaryDirectory())
        path = Path(folder) / 'pastoral-compat.zip'
        pastoral.build(path)
        cls.pack = cls.enterClassContext(ZipFile(path))
        cls.names = set(cls.pack.namelist())
        cls.colors = {s[:-4] for s in cls.names if '/textures/block/' in s and s.endswith('.png')
                      and not s.endswith(('_n.png', '_s.png'))}
        cls.masks = {Path(s).stem for s in cls.names if s.startswith('assets/gtoceum_core/masonry/')}
        # Both the GT layout and the optional Fusion layout use the same art.
        cls.casings = {f'assets/gtceu/textures/block/casings/transparent/{kind}_glass'
                       for kind in ('cleanroom', 'tempered', 'laminated', 'fusion')}

    def size(self, name):
        return struct.unpack_from('>II', self.pack.read(name), 16)

    def test_labpbr_in_distributed_pack(self):
        self.assertEqual(self.pack.read('assets/minecraft/optifine/texture.properties').strip(),
                         b'format=lab-pbr/1.3')
        self.assertEqual(len(self.names), len(self.pack.infolist()))
        normal = {s[:-6] for s in self.names if s.endswith('_n.png')}
        specular = {s[:-6] for s in self.names if s.endswith('_s.png')}
        self.assertEqual(normal, specular)
        self.assertFalse(any(name.startswith('assets/minecraft/') for name in self.colors))
        swatches = json.loads((pastoral.SOURCE / 'src/pastoral-relief.json').read_text())
        vanilla = {'assets/minecraft/textures/block/' + tile for tile in swatches}
        layered = {'assets/gtoceum_core/textures/block/building/' + name for name in self.masks}
        self.assertEqual(normal, self.colors | vanilla | layered)
        self.assertIn('assets/gtceu/textures/block/stones/dark_concrete/stone', normal)
        self.assertIn('assets/minecraft/textures/block/diamond_ore', normal)
        for name in normal:
            size = self.size(name + '_n.png')
            self.assertEqual((size[0] % 16, size[1] % 16), (0, 0), f'{name} would reduce atlas mip levels')
            self.assertEqual(size, self.size(name + '_s.png'), name)
            if name in self.colors:
                self.assertEqual(size, self.size(name + '.png'), name)
            if name + '.png.mcmeta' in self.names:
                animation = json.loads(self.pack.read(name + '.png.mcmeta')).get('animation')
                if animation:
                    for suffix in ('_n', '_s'):
                        self.assertEqual(json.loads(self.pack.read(name + suffix + '.png.mcmeta')),
                                         {'animation': animation}, name)

    def test_weathering_uses_live_parent(self):
        catalog = json.loads((pastoral.SOURCE / 'src/buildings.json').read_text())
        self.assertEqual(self.masks, {name for name, _, _ in catalog['layers']})
        self.assertIn('cracked_polished_shimmerrock_bricks', self.masks)
        for name, _, parent in catalog['layers']:
            self.assertEqual(self.size(f'assets/gtoceum_core/masonry/{name}.png'), (16, 16))
            base = 'assets/gtoceum_core/textures/block/building/' + name
            self.assertNotIn(base, self.colors, 'A static drawing would suppress the live layer')
            source = 'assets/' + parent.replace(':', '/textures/')
            for suffix in ('_n.png', '_s.png'):
                self.assertEqual(self.size(base + suffix), self.size(source + suffix), name)
                clock = source + suffix + '.mcmeta'
                if clock in self.names:
                    self.assertEqual(self.pack.read(base + suffix + '.mcmeta'), self.pack.read(clock), name)

    def test_connections_are_optional(self):
        folder = json.loads(self.pack.read('pack.mcmeta'))['fusion']['overrides_folder']
        overlay = folder + '/assets/'
        sheets = {s for s in self.colors if s.startswith(overlay)}
        self.assertIn(overlay + 'minecraft/textures/block/glass', sheets)
        self.assertIn(overlay + 'gtoceum_core/textures/block/chromatic_glass', sheets)
        self.assertIn(overlay + 'botania/textures/block/bifrost', sheets)
        for path in sheets:
            meta = json.loads(self.pack.read(path + '.png.mcmeta'))
            self.assertEqual(meta['fusion']['type'], 'fusion:connecting')
            width, height = self.size(path + '.png')
            if meta['fusion']['layout'] == 'overlay':
                self.assertEqual((width, height), (96, 48))
            else:
                self.assertEqual(meta['fusion']['layout'], 'pieced')
                self.assertEqual(width, 80)
                if height > 16:
                    self.assertEqual((meta['animation']['width'], meta['animation']['height']), (80, 16))
                base = path.removeprefix(folder + '/')
                if not base.startswith('assets/minecraft/'):
                    self.assertEqual(self.size(base + '.png'), (16, height))
        modifiers = overlay + 'pastoral_compat/fusion/model_modifiers/blocks/'
        groups = json.loads((pastoral.SOURCE / 'src/targets.json').read_text())
        self.assertIn('gtoceum_core:mossy_granite_bricks', groups['landscape'])
        self.assertIn('gtceu:marble', groups['landscape'])
        self.assertNotIn('gtoceum_core:polished_granite_bricks', groups['landscape'])
        for model in ('grass', 'grass_lowered', 'dirt', 'dirt_lowered'):
            rule = json.loads(self.pack.read(modifiers + model + '.json'))
            self.assertTrue(rule['targets'])
            modded = {s for s in rule['targets'] if isinstance(s, str) and not s.startswith('minecraft:')}
            self.assertEqual(modded, set() if model.endswith('_lowered') else set(groups['landscape']))
            reference = rule['append_models'][0]['model'].replace(':', '/models/')
            self.assertIn(overlay + reference + '.json', self.names)
        panes = json.loads(self.pack.read(modifiers + 'panes.json'))
        self.assertTrue(panes['pane_culling_fix'])
        self.assertEqual(len(set(panes['targets'])), 61)
        self.assertEqual({p for p in panes['targets'] if p.startswith('gtoceum_core:')}, set(groups['panes']))

    def rows(self, name):
        # The companion writer emits lossless RGBA, one IDAT and filter zero.
        # Keep alpha as data, including the zero-emission sentinel on specular maps.
        png = self.pack.read(name)
        width, height = self.size(name)
        self.assertEqual(png[37:41], b'IDAT')
        data = zlib.decompress(png[41:-16])
        stride = width * 4 + 1
        self.assertEqual((len(data), set(data[::stride])), (height * stride, {0}))
        return [data[i + 1:i + stride] for i in range(0, len(data), stride)]

    def test_untouched_brick_faces_keep_their_material(self):
        # A stroke changes height at the brush tip. Normals and ambient
        # occlusion also sample its four neighbours, wrapping at the edge.
        catalog = json.loads((pastoral.SOURCE / 'src/buildings.json').read_text())
        for name, kind, parent in catalog['layers']:
            mask = self.rows(f'assets/gtoceum_core/masonry/{name}.png')
            painted = {(x, y) for y, row in enumerate(mask) for x, a in enumerate(row[3::4]) if a}
            self.assertTrue(painted, name)
            relief = {((x + u) % 16, (y + v) % 16) for x, y in painted
                      for u, v in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1))}
            for suffix, changed in (('_n', relief), ('_s', painted)):
                # Polishing also changes the gloss of the whole brick.
                if suffix == '_s' and kind == 'polished':
                    continue
                original = self.rows('assets/' + parent.replace(':', '/textures/') + suffix + '.png')
                output = self.rows(f'assets/gtoceum_core/textures/block/building/{name}{suffix}.png')
                for y, (before, after) in enumerate(zip(original, output, strict=True)):
                    for x in range(16):
                        if (x, y % 16) not in changed:
                            i = x * 4
                            self.assertEqual(before[i:i + 4], after[i:i + 4], (name, suffix, x, y))

    def tiles(self, name):
        width, height = self.size(name)
        alpha = [row[3::4] for row in self.rows(name)]
        return [any(any(row[x:x + 16]) for row in alpha[y:y + 16])
                for y in range(0, height, 16) for x in range(0, width, 16)]

    def test_fusion_keeps_the_same_nonempty_tiles_in_both_maps(self):
        # Fusion removes fully transparent tiles before assigning sprite indices.
        # Losing an interior or corner on either map shifts every subsequent tile.
        expected = {s: self.tiles(s + '.png') for s in self.colors if s.startswith('fusion/')}
        for base in self.casings:
            reference = json.loads(self.pack.read(base + '.png.mcmeta'))['gtceu']['connection_texture']
            connected = 'assets/' + reference.replace(':', '/textures/')
            self.assertEqual(self.size(connected + '.png'), (32, 32))
            self.assertEqual(expected['fusion/' + base], self.tiles(base + '.png') + self.tiles(connected + '.png'))
        for path, tiles in expected.items():
            size = self.size(path + '.png')
            for channel in ('_n', '_s'):
                name = path + channel + '.png'
                self.assertEqual(self.size(name), size, name)
                self.assertEqual(self.tiles(name), tiles, name)
