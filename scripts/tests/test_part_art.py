# SPDX-License-Identifier: MIT
"""Exercise the face converter without running Minecraft's data generator."""
import json
import unittest
from pathlib import Path

from port.part_art import PREFIX, STOCK, part_art, templates

MODELS = Path(__file__).resolve().parents[2] / 'core/src/main/resources/assets/gtoceum_core/models/block'
TIERS = 'ulv lv mv hv ev iv luv zpm uv uhv uev uiv uxv opv max'.split()


class PartArtTest(unittest.TestCase):
    def check_hatch(self, machine, stock, tier, face, amps):
        base = {side: f'gtceu:block/casings/voltage/{tier}/{side}' for side in ['side', 'bottom', 'top']}
        part = {'parent': STOCK + stock, 'textures': dict(base)}
        part_art(machine, part)
        self.assertEqual(part, {'parent': PREFIX + 'power', 'textures': {
            **base, 'overlay': PREFIX + face, 'tier': PREFIX + 'tier/' + tier,
            'rating': PREFIX + f'amps/{amps}a', 'signal': PREFIX + 'signal/' + face,
        }}, machine)
        self.assertEqual(part, json.loads((MODELS / 'machine' / machine / 'part_0.json').read_text()), machine)

    def test_me_hatches(self):
        for amps in [2] + [4 ** i for i in range(1, 13)]:
            first = 5 if amps > 64 else 4 if amps == 64 else 1
            suffix = '' if amps == 2 else f'_{amps}a'
            for tier in TIERS[first:]:
                for direction in ['input', 'output']:
                    self.check_hatch(f'{tier}_wireless_{direction}_hatch{suffix}', f'energy_{direction}_hatch',
                                     tier, 'me_' + direction, amps)

    def test_laser_hatches(self):
        for power in range(7, 13):
            amps = 4 ** power
            for tier in TIERS[5:]:
                for direction in ['source', 'target']:
                    self.check_hatch(f'{tier}_{amps}a_laser_{direction}_hatch', f'laser_{direction}_hatch',
                                     tier, 'laser_' + direction, amps)

    def test_grid_interfaces(self):
        self.check_hatch('wireless_energy_interface', 'hull', 'max', 'wireless_energy_interface', 16)
        self.check_hatch('wireless_energy_interface_hatch', 'energy_input_hatch', 'max',
                         'wireless_energy_interface_hatch', 1048576)
        for tier in TIERS[1:]:
            self.check_hatch(tier + '_me_eu_output', 'hull', tier, 'me_eu_output', 16)

    def test_preserves_other_parts(self):
        for parent in [STOCK + 'dual_input_hatch', STOCK + 'energy_input_hatch_16a', PREFIX + 'power']:
            part = {'parent': parent}
            part_art('hv_energy_input_hatch_16a', part)
            self.assertEqual(part, {'parent': parent})

    def test_socket_front_is_continuous(self):
        for name, model in templates().items():
            self.assertEqual(model, json.loads((MODELS / f'parts/{name}.json').read_text()))
            if name in {'power', 'tiered'}:
                continue
            # One continuous projected front, except for the additional bars of the grille.
            coverage = [0] * 256
            depths = set()
            for element in model['elements']:
                a, b, z = element['from']
                c, d, back = element['to']
                self.assertTrue(0 <= a < c <= 16 and 0 <= b < d <= 16 and 0 <= z < back <= 16)
                face = element['faces'].get('north')
                if not face or face['texture'] == '#lining':
                    continue
                self.assertNotIn('gtceu:face_layer', face)
                self.assertEqual(face['cullface'], 'north')
                self.assertEqual(face['uv'], [16 - c, 16 - d, 16 - a, 16 - b])
                depths.add(z)
                for y in range(b, d):
                    for x in range(a, c):
                        coverage[16 * y + x] += 1
            self.assertEqual(set(coverage), {1}, name)
            self.assertGreaterEqual(len(depths), 3, name)
