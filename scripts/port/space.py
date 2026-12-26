# SPDX-License-Identifier: MIT
"""Port the bedrock fluid deposits. Mineralogy owns the separate ore catalog."""
import re

from port.common import GTO_JAVA, NAMESPACE, RESOURCES, Outputs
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


def deposits(out):
    """Writes the bedrock fluids of the planets, with the normal preset's values."""
    count = 0
    source = (GTO_JAVA / 'common/data/GTOBedrockFluids.java').read_text()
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
        out.json(SPACE / mod / 'pack.mcmeta', {'pack': {'description': f'GTOCEuM planetary deposits ({mod})',
                                                        'min_format': [101, 1], 'max_format': [101, 1]}})
        out.json(SPACE / mod / f'data/{NAMESPACE}/gtceu/bedrock_fluid/{name}.json', {
            'dimension_filter': [f'{mod}:{planet}'], 'fluid': FLUIDS.get(fluid, 'gtceu:' + snake(fluid)),
            'weight': weight, 'yield': {'min': int(low), 'max': int(high)}, 'depletion_amount': amount,
            'depletion_chance': chance, 'depleted_yield': depleted})
        count += 1
    return count


def port():
    out = Outputs('space')
    fluids = deposits(out)
    out.close()
    print(f'{fluids} fluid deposits')
