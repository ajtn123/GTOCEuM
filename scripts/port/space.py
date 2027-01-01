# SPDX-License-Identifier: MIT
"""Keep the Stellaris planet record in Core. Seed the editable reservoir catalog from LGPL sources on request."""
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


def port():
    out = Outputs('space')
    # The shared pack carries 26.1.2 client resources (84.0) and server data (101.1).
    out.json(SPACE / 'stellaris/pack.mcmeta', {'pack': {
        'description': 'GTOCEuM planet records and names', 'min_format': [84, 0], 'max_format': [101, 1]}})
    out.close()
    print('Stellaris planet records')
