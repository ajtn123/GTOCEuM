# SPDX-License-Identifier: MIT
"""Build the Stellaris pack, Pelara's coastline and Viridia's climate. Seed reservoirs on request."""
import re

from port.common import RESOURCES, Outputs
from port import mineralogy
from port.java import snake

SPACE = RESOURCES / 'space'
# Fluids that don't follow GT's usual naming rule
FLUIDS = {
    'Helium3': 'gtceu:helium_3',
    'UnknowWater': 'gtoceum_core:unknowwater',
    'PrimordialHeliumPlasma': 'gtoceum_core:primordial_helium_plasma',
    'PrimordialPaleozoicIronPlasma': 'gtoceum_core:primordial_paleozoic_iron_plasma',
}


def mod_of(planet):
    return 'stellaris' if planet in ('moon', 'mars') else 'stellaris_far_orbits'


def reservoirs():
    """Writes the bedrock fluids of the planets, with the normal preset's values."""
    source = mineralogy.original('common/data/GTOBedrockFluids.java')
    for name, body in re.findall(r'create\(GTCEu.id\("(\w+)"\),(.*?);', source, re.S):
        match = re.search(r'\.dimensions\(Collections.singleton\((\w+)\)\)', body)
        if not match or match[1] in ('VOID', 'FLAT', 'ALFHEIM'):
            continue
        planet = match[1].lower()
        mod = mod_of(planet)
        # In ternaries the second alternative is the normal preset.
        fluid = re.findall(r'GTO?Materials\.(\w+)(?:::|\.)getFluid', body)[-1]
        low, high = re.search(r'\.(?:yield|conditionalYield)\((\d+), (\d+)\)', body).groups()
        weight, amount, chance, depleted = (
            int(re.search(rf'\.{key}\((\d+)\)', body)[1])
            for key in ('weight', 'depletionAmount', 'depletionChance', 'depletedYield'))
        fluid_id = FLUIDS.get(fluid, 'gtceu:' + snake(fluid))
        yield planet, fluid_id.split(':')[1], {
            'dimension_filter': [f'{mod}:{planet}'], 'fluid': fluid_id,
            'weight': weight, 'yield': {'min': int(low), 'max': int(high)}, 'depletion_amount': amount,
            'depletion_chance': chance, 'depleted_yield': depleted}


def seed_reservoirs():
    """Import the original definitions once. The addon owns subsequent edits."""
    from port.common import write_changed
    import json
    for planet, name, definition in reservoirs():
        target = mineralogy.RESOURCES / f'reservoirs/{planet}/{name}.json'
        if not target.exists():
            write_changed(target, json.dumps(definition, indent=2) + '\n')


def pelara_continents(coast, shelf):
    """Move the coastline and all dependent terrain without raising sea level.

    The input is the unchanged vanilla continentalness signal. Terralith still sees its
    own deep ocean (-0.455), coast (-0.2) and inland (-0.11) thresholds. Preserve the
    offshore island band and extreme inland heights with unit slopes at both ends.
    """
    points = [(-0.9, -0.9, 1), (shelf, -0.455, 0.55), (coast, -0.2, 0.95),
              (round(coast + 0.08, 2), -0.11, 1.3), (0.8, 0.8, 1)]
    return {'type': 'minecraft:flat_cache', 'argument': {
        'type': 'minecraft:spline', 'spline': {
            'coordinate': 'minecraft:overworld/continents',
            'points': [{'location': x, 'value': y, 'derivative': d} for x, y, d in points]}}}


def viridia_climate():
    """Use the planet's existing noise fields. No vertical biome changes or cave biomes."""
    zones = []
    full = [-2, 2]

    def zone(biome, coast, ridges=full, erosion=full, humidity=full):
        zones.append({'biome': 'gtoceum_core:viridia/' + biome, 'parameters': {
            'continentalness': coast, 'weirdness': ridges, 'erosion': erosion, 'humidity': humidity,
            'temperature': full, 'depth': full, 'offset': 0}})

    zone('deep_lukewarm_ocean', [-2, -0.455])
    zone('lukewarm_ocean', [-0.455, -0.19])
    zone('beach', [-0.19, -0.11])
    land = [-0.11, 2]
    zone('warm_river', land, [-0.05, 0.05])
    for ridges in ([-2, -0.05], [0.05, 2]):
        zone('cloud_forest', land, ridges, [-2, -0.28])
        zone('orchid_swamp', land, ridges, [0.35, 2], [0.04, 2])
        zone('blooming_valley', land, ridges, [-0.28, 0.35], [0.18, 2])
        zone('yosemite_lowlands', land, ridges, [-0.28, 0.35], [-2, 0.18])
        zone('yosemite_lowlands', land, ridges, [0.35, 2], [-2, 0.04])
    return {'type': 'minecraft:multi_noise', 'biomes': zones}


def viridia_surface():
    """Cap floors above the preliminary surface, leaving the original bedrock and cave floors alone."""
    def at(condition, rule):
        return {'type': 'minecraft:condition', 'if_true': condition, 'then_run': rule}

    def sequence(*rules):
        return {'type': 'minecraft:sequence', 'sequence': list(rules)}

    def block(name):
        return {'type': 'minecraft:block', 'result_state': {'Name': 'minecraft:' + name}}

    def region(*biomes):
        return {'type': 'minecraft:biome', 'biome_is': ['gtoceum_core:viridia/' + b for b in biomes]}

    def floor(under):
        return {'type': 'minecraft:stone_depth', 'surface_type': 'floor', 'offset': 0,
                'add_surface_depth': under, 'secondary_depth_range': 0}

    dry = {'type': 'minecraft:water', 'offset': 0, 'surface_depth_multiplier': 0, 'add_stone_depth': False}
    # Keep the sand on the lower slopes. Islands and cliffs rising above the beach can support trees.
    shore = {'type': 'minecraft:not', 'invert': {'type': 'minecraft:y_above', 'anchor': {'absolute': 68},
                                                'surface_depth_multiplier': 0, 'add_stone_depth': False}}
    return at({'type': 'minecraft:above_preliminary_surface'}, at(floor(True), sequence(
        at(shore, at(region('beach'), block('sand'))),
        at(floor(False), sequence(
            at(dry, block('grass_block')),
            at(region('deep_lukewarm_ocean'), block('gravel')),
            at(region('orchid_swamp'), block('mud')),
            block('sand'))),
        at(region('lukewarm_ocean', 'deep_lukewarm_ocean'), block('sandstone')),
        block('dirt'))))


def port():
    out = Outputs('space')
    # The shared pack carries 26.1.2 client resources (84.0) and server data (101.1).
    out.json(SPACE / 'stellaris/pack.mcmeta', {'pack': {
        'description': 'GTOCEuM planet records and names', 'min_format': [84, 0], 'max_format': [101, 1]}})
    out.json(SPACE / 'pelara/continents.json', pelara_continents(0.20, -0.28))
    out.json(SPACE / 'viridia/climate.json', viridia_climate())
    out.json(SPACE / 'viridia/surface.json', viridia_surface())
    out.close()
    print('Stellaris planet records')
