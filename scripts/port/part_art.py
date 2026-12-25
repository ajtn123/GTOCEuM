# SPDX-License-Identifier: MIT
"""Keep GregTech's machine states, casing slots and rotation. Replace just the stock front of each part."""
import re

PREFIX = 'gtoceum_core:block/parts/'
STOCK = 'gtceu:block/machine/part/'
TIER = re.compile(r'^(ulv|lv|mv|hv|ev|iv|luv|zpm|uv|uhv|uev|uiv|uxv|opv|max)_')
OPTICS = {'adjustable_semi_reflector', 'beam_access_hatch', 'beam_redirector', 'excitation_crystal',
          'lens_housing', 'ray_beam_polarizer'}
VENTS = {'exhaust_fan', 'gwca_cooling_components', 'nich_cooling_components', 'stellar_cooling_components'}
HOLDERS = {'analyze_holder', 'data_generate_holder', 'research_holder'}


def part_art(machine, model):
    """Translate the stock parent once. An absent ME suffix means 2 A, not 1 A."""
    parent = model.get('parent', '')
    if not parent.startswith(STOCK):
        return
    family = TIER.sub('', machine)
    amps = None
    if match := re.fullmatch(r'wireless_(input|output)_hatch(?:_(\d+)a)?', family):
        direction, amps = match.groups()
        family = 'me_' + direction
        amps = int(amps or 2)
    elif match := re.fullmatch(r'(\d+)a_laser_(source|target)_hatch', family):
        amps, direction = match.groups()
        family = 'laser_' + direction
        amps = int(amps)
    elif machine == 'wireless_energy_interface_hatch':
        # This MAX generator part deposits power in the grid, despite its stock energy_input_hatch model.
        amps = 1048576
    elif parent != STOCK + 'hull':
        return
    elif family in {'wireless_energy_interface', 'me_eu_output'}:
        amps = 16

    textures = model['textures']
    tier = textures['side'].split('/')[-2]
    textures['overlay'] = PREFIX + family
    if amps:
        model['parent'] = PREFIX + 'power'
        textures['tier'] = PREFIX + 'tier/' + tier
        textures['rating'] = PREFIX + f'amps/{amps}a'
        textures['signal'] = PREFIX + 'signal/' + family
    elif machine != family:
        model['parent'] = PREFIX + 'tiered'
        textures['tier'] = PREFIX + 'tier/' + tier
    elif family in OPTICS:
        model['parent'] = PREFIX + 'optic'
    elif family.endswith('_sensor') or family == 'lens_indicator_hatch':
        model['parent'] = PREFIX + 'instrument'
    elif family.endswith('_data_holder') or family in HOLDERS:
        model['parent'] = PREFIX + 'drive'
    elif family in VENTS:
        model['parent'] = PREFIX + 'vent'
    else:
        model['parent'] = 'gtceu:block/overlay/front'


def shell(front):
    faces = {}
    for direction in ['down', 'up', 'south', 'east', 'west'] + (['north'] if front else []):
        texture = {'up': 'top', 'down': 'bottom'}.get(direction, 'side')
        faces[direction] = {'texture': '#' + texture, 'cullface': direction, 'tintindex': 1}
    return {'parent': 'minecraft:block/block', 'textures': {'particle': '#side'},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}


def panel(power):
    model = shell(True)
    layers = [('overlay', 'machine_face'), ('tier', 'machine_detail')]
    if power:
        layers += [('rating', 'machine_content'), ('signal', 'emissive')]
    for slot, layer in layers:
        face = {'texture': '#' + slot, 'cullface': 'north', 'gtceu:face_layer': layer}
        element = {'from': [0, 0, 0], 'to': [16, 16, 0], 'faces': {'north': face}}
        if layer == 'emissive':
            element.update(shade=False, neoforge_data={'block_light': 15, 'sky_light': 15})
        model['elements'].append(element)
    return model


def socket(*steps, grille=False):
    """Cut the front into concentric frames, each with four inside walls and one continuous UV map.

    Real depths use base quads. GregTech projects machine_face and higher layers onto the block boundary.
    The outer two units stay replaceable casing. The rest is an opaque 24-pixel instrument.
    """
    model = shell(False)
    model['textures']['lining'] = PREFIX + 'lining'
    elements = model['elements']

    def lining():
        return {'texture': '#lining', 'uv': [0, 0, 16, 16], 'cullface': 'north'}

    def slab(rect, z, end, wall=None):
        x, y, u, v = rect
        face = {'texture': '#overlay', 'cullface': 'north', 'uv': [16 - u, 16 - v, 16 - x, 16 - y]}
        if z == 0:
            face.update(texture='#side', tintindex=1)
        sides = {'north': face}
        if wall:
            sides[wall] = lining()
        elements.append({'from': [x, y, z], 'to': [u, v, end], 'faces': sides})

    outer, z = (0, 0, 16, 16), 0
    for inner, end in (((2, 2, 14, 14), 0.25), *steps):
        x, y, u, v = outer
        a, b, c, d = inner
        slab((x, y, u, b), z, end)
        slab((x, d, u, v), z, end)
        slab((x, b, a, d), z, end, 'east')
        slab((c, b, u, d), z, end, 'west')
        # Only the aperture width needs a ceiling and a sill.
        for low, high, side in ((y, b, 'up'), (d, v, 'down')):
            elements.append({'from': [a, low, z], 'to': [c, high, end], 'faces': {side: lining()}})
        outer, z = inner, end
    slab(outer, z, 16)
    if grille:
        for y in (5, 8, 11):
            elements.append({'from': [3, y - 0.25, 0.5], 'to': [13, y + 0.25, 1.25],
                             'faces': {side: lining() for side in ('north', 'up', 'down')}})
    return model


def templates():
    return {
        'tiered': panel(False),
        'power': panel(True),
        'optic': socket(((3, 3, 13, 13), 1), ((5, 5, 11, 11), 2)),
        'instrument': socket(((4, 5, 12, 13), 1.5)),
        'drive': socket(((3, 5, 13, 12), 2.5)),
        'vent': socket(((3, 3, 13, 13), 2), grille=True),
    }
