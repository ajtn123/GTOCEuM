# SPDX-License-Identifier: MIT
import json
import unittest
from collections import defaultdict

from audit import mineral_art
from audit.vein_origins import ore_categories, specimens
from pack.pastoral import SOURCE
from port import mineralogy
from port.common import GREGTECH_JAVA

TEXTURES = SOURCE / 'assets' / mineralogy.MOD_ID / 'textures'


class ArtworkPriorityTests(unittest.TestCase):
    def test_host_priority_stays_within_scope(self):
        scopes = ['materials/red_beryl', 'families/beryl', 'groups/beryl', 'sections/ring_silicates']
        family = 'families/beryl/hosts/netherrack'
        exact = 'materials/red_beryl/hosts/netherrack'
        drawings = {family, exact, *scopes}
        self.assertEqual(mineral_art.resolve(scopes, 'netherrack', drawings), exact)
        drawings.remove(exact)
        self.assertEqual(mineral_art.resolve(scopes, 'netherrack', drawings), scopes[0])
        drawings.remove(scopes[0])
        self.assertEqual(mineral_art.resolve(scopes, 'netherrack', drawings), family)
        self.assertEqual(mineral_art.resolve(scopes, 'stone', drawings), scopes[1])
        self.assertIsNone(mineral_art.resolve(scopes, 'stone', {family}))


@unittest.skipUnless(TEXTURES.is_dir() and mineralogy.RESOURCES.is_dir(), 'Requires Pastoral Compat and Mineralogy')
class MineralArtworkTests(unittest.TestCase):
    def test_ore_variation(self):
        root = TEXTURES / 'block/minerals'
        layouts = {p.parent for p in root.rglob('ore.png')}
        self.assertEqual(len(layouts), 60)
        self.assertEqual(layouts, {p.parent for p in root.rglob('ore_2.png')})
        for layer in ('secondary', 'overlay'):
            self.assertEqual({p.parent for p in root.rglob(f'ore_{layer}.png')},
                             {p.parent for p in root.rglob(f'ore_2_{layer}.png')})
        self.assertEqual(sum('hosts' in p.relative_to(root).parts for p in layouts), 5)

    def test_gem_pockets_and_selected_item_forms(self):
        pockets = set()
        for path in (mineralogy.RESOURCES / 'veins').rglob('*.json'):
            if pocket := json.loads(path.read_text(encoding='utf-8'))['generator'].get('pocket'):
                pockets.add(pocket['block'].split(':')[1])
        self.assertEqual(len(pockets), 3)
        forms = defaultdict(set)
        for path in (TEXTURES / 'item').rglob('*.png'):
            self.assertEqual(path.parent.parent, TEXTURES / 'item/minerals/materials')
            self.assertTrue(path.stem.endswith('_overlay'), path)
            form = path.stem.removesuffix('_overlay')
            forms[form].add(path.parent.name)
            self.assertEqual(path.with_suffix('.png.mcmeta').exists(), form == 'gem_exquisite', path)
        self.assertEqual(set(forms), {'gem', 'gem_flawless', 'gem_exquisite', 'raw_ore'})
        self.assertEqual(len(forms['gem']), 12)
        self.assertEqual(len(forms['raw_ore']), 14)
        self.assertTrue(pockets <= forms['gem'] & forms['raw_ore'])
        self.assertEqual(forms['gem_flawless'], pockets)
        self.assertEqual(forms['gem_exquisite'], pockets)

    @unittest.skipUnless(mineral_art.GENERATED.is_file() and GREGTECH_JAVA.is_dir(), 'Requires the built catalog and GT')
    def test_coverage_including_retained_ores(self):
        pairs = mineral_art.registered_pairs(mineral_art.read_catalog(), ore_categories())
        rows = mineral_art.examples(SOURCE)
        covered = {(r['id'], r['host']) for r in rows}
        self.assertEqual(len(covered), len(rows))
        self.assertEqual(len(covered), 857)
        self.assertEqual(len(pairs) - len(covered), 201)
        self.assertEqual(len({r['id'] for r in rows}), 303)
        self.assertEqual(len({r['host'] for r in rows}), 20)
        self.assertEqual(len({r['scope'] for r in rows}), 60)
        self.assertEqual(sum('/hosts/' in r['scope'] for r in rows), 7)
        specimen_ids = specimens()
        self.assertTrue({(m.split(':')[1], h) for m, h in pairs if m in specimen_ids} <= covered)
        icons = {p.parent.name for p in (TEXTURES / 'item').rglob('*.png')}
        self.assertTrue(icons <= {r['id'] for r in rows})
