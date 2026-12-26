# SPDX-License-Identifier: MIT
"""Exercise GT's controller variants and the build-time drawings without starting Minecraft."""
import json
import unittest

from port.common import ASSETS, CORE
from port.machine_models import CONTROLLERS, controller_art, controller_states

MODELS = ASSETS / 'models/block/machine'
ART = CORE / 'src/artwork/resources'


def rows(filename):
    for line in (ART / filename).read_text().splitlines():
        if line and not line.startswith('//'):
            yield line.split()


def designs():
    for machine, frame, _, *pixels in rows('controllers.txt'):
        yield machine, frame.partition('/')[2], ''.join(pixels)


def fittings():
    for key, *pixels in rows('controller_fittings.txt'):
        yield key, ''.join(pixels)


class ControllerArtTest(unittest.TestCase):
    def test_variant_order_and_stock_aliases(self):
        # Some stock fronts use the idle sprite when paused and the active sprite when waiting.
        states = controller_states({'variants': {
            'recipe_logic_status=waiting': {'model': 'gtoceum_core:block/machine/example/part_0'},
            'recipe_logic_status=suspend': {'model': 'gtoceum_core:block/machine/example/part_1'},
        }})
        for model, old, suffix in [('part_0', '_active', '_waiting'), ('part_1', '', '_paused')]:
            texture = 'gtceu:block/multiblock/fusion_reactor/overlay_front' + old
            base = {'all': 'gtceu:block/casings/solid/machine_casing_solid_steel'}
            panel = {'parent': 'gtceu:block/machine/template/cube_all/sided', 'textures': dict(base, overlay_front=texture)}
            controller_art('example', panel, states[model])
            front = f'{CONTROLLERS}example/overlay_front{suffix}'
            self.assertEqual(panel['textures'], dict(base, overlay_front=front, overlay_front_emissive=front + '_emissive'))
            self.assertEqual(panel['parent'], 'gtceu:block/machine/template/cube_all/sided')

    def test_unsupported_state(self):
        with self.assertRaises(ValueError):
            controller_art('example', {'textures': {'overlay_front': 'gtceu:block/machines/miner/overlay_front'}})

    def test_family_panels_have_four_states_on_every_face(self):
        for path in MODELS.glob('*/part_0.json'):
            front = json.loads(path.read_text()).get('textures', {}).get('overlay_front', '')
            if not front or front.startswith(CONTROLLERS):
                continue
            family = front.rsplit('/', 1)[0]
            machine = path.parent.name
            states = controller_states(json.loads((MODELS / f'{machine}.json').read_text()))
            suffixes = {'idle': '', 'working': '_active', 'waiting': '_waiting', 'suspend': '_paused'}
            self.assertCountEqual(states.values(), suffixes, machine)
            for part, state in states.items():
                model = json.loads((path.parent / f'{part}.json').read_text())
                for side in ('front', 'side', 'back', 'bottom', 'top'):
                    slot = 'overlay_' + side
                    sprite = f'{family}/{slot}{suffixes[state]}'
                    self.assertEqual(model['textures'][slot], sprite, machine)
                    self.assertEqual(model['textures'][slot + '_emissive'], sprite + '_emissive', machine)

    def test_multipart_waiting_uses_the_hourglass_even_if_bound_to_active(self):
        machine = 'hp_steam_vacuum_pump'
        states = controller_states(json.loads((MODELS / f'{machine}.json').read_text()))
        part, = (name for name, state in states.items() if state == 'waiting')
        panel = {'textures': {'overlay_front': 'gtoceum_core:block/machines/pump/overlay_front_active'}}
        controller_art(machine, panel, states[part])
        self.assertEqual(panel['textures']['overlay_front'],
                         'gtoceum_core:block/machines/steam_vacuum_pump/overlay_front_waiting')

    def test_distinct_symbols_without_color_or_frame(self):
        shapes = {}
        panels = [(machine, drawing) for machine, _, drawing in designs()]
        for machine, drawing in panels + list(fittings()):
            self.assertIn('+', drawing, machine)
            silhouette = tuple(pixel != '.' for pixel in drawing)
            self.assertNotIn(silhouette, shapes, f'{machine} duplicates {shapes.get(silhouette)}')
            shapes[silhouette] = machine

    def test_all_fitted_panels_match_their_machine_and_state(self):
        tiers = {machine: tier for machine, tier, _ in designs()}
        self.assertTrue(tiers)
        found = set()
        additional = set()
        for path in MODELS.glob('*/part_0.json'):
            model = json.loads(path.read_text())
            front = model.get('textures', {}).get('overlay_front', '')
            self.assertFalse(front.startswith('gtceu:block/'), f'Unconverted GT front on {path.parent.name}')
            if not front.startswith(CONTROLLERS):
                continue
            machine = path.parent.name
            found.add(machine)
            self.assertIn(machine, tiers)
            if model['parent'].startswith('gtceu:block/casings/voltage/'):
                self.assertEqual(tiers[machine], model['parent'].split('/')[-1], machine)
            slots = [key for key in model['textures'] if key.startswith('overlay_') and not key.endswith('_emissive')]
            additional.update(machine + '/' + key[8:] for key in slots if key != 'overlay_front')
            variants = json.loads((MODELS / f'{machine}.json').read_text())['variants']
            for state, suffix in [('idle', ''), ('working', '_active'), ('waiting', '_waiting'), ('suspend', '_paused')]:
                binding = variants['recipe_logic_status=' + state]['model']
                self.assertTrue(binding.startswith(f'gtoceum_core:block/machine/{machine}/'), binding)
                part = json.loads((ASSETS / 'models' / (binding.split(':')[1] + '.json')).read_text())
                expected = {}
                for slot in slots:
                    sprite = f'{CONTROLLERS}{machine}/{slot}{suffix}'
                    expected[slot] = sprite
                    expected[slot + '_emissive'] = sprite + '_emissive'
                actual = {k: v for k, v in part['textures'].items() if k.startswith('overlay_')}
                self.assertEqual(actual, expected, binding)
        self.assertEqual(found, tiers.keys())
        self.assertEqual(additional, dict(fittings()).keys())
