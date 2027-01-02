# SPDX-License-Identifier: MIT
"""Build the Stellaris pack, Pelara's coastline and Viridia's water pump tags. Seed reservoirs on request."""
import re

from port.common import RESOURCES, Outputs, own_name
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
        planet = own_name(match[1].lower())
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


def port():
    out = Outputs('space')
    # The shared pack carries 26.1.2 client resources (84.0) and server data (101.1).
    out.json(SPACE / 'stellaris/pack.mcmeta', {'pack': {
        'description': 'GTOCEuM planet records and names', 'min_format': [84, 0], 'max_format': [101, 1]}})
    out.json(SPACE / 'pelara/continents.json', pelara_continents(0.20, -0.28))
    # Optional entries let the Stellaris pack load without Far Orbits. Do not give these
    # biomes Overworld tags that would also enable structures or ores.
    water = {
        'aquatic': ['warm_river', 'beach', 'lukewarm_ocean', 'deep_lukewarm_ocean'],
        'wet': ['orchid_swamp'],
        'temperate': ['yosemite_lowlands', 'blooming_valley', 'cloud_forest'],
    }
    for kind, biomes in water.items():
        out.json(SPACE / f'stellaris/data/gtceu/tags/worldgen/biome/water_pump/{kind}.json', {
            'values': [{'id': f'stellaris_far_orbits:viridia/{name}', 'required': False} for name in biomes]})
    out.close()
