# SPDX-License-Identifier: MIT
"""Convert normal-preset planetary deposits from GTOBedrockFluids to Modern registry data."""
from pathlib import Path
import re
import sys

from java_source import Outputs

# Explicit exceptions to the usual GT material-to-fluid naming rule.
FLUIDS = {
    'Helium3': 'gtceu:helium_3',
    'UnknowWater': 'gtoceum_core:unknowwater',
    'PrimordialHeliumPlasma': 'gtoceum_core:primordial_helium_plasma',
    'PrimordialPaleozoicIronPlasma': 'gtoceum_core:primordial_paleozoic_iron_plasma',
}


def main(source, core):
    text = (source / 'src/main/java/com/gtocore/common/data/GTOBedrockFluids.java').read_text(encoding='utf-8')
    root = core / 'src/main/resources'
    out = Outputs(core, 'port_space_fluids')
    count = 0
    for name, body in re.findall(r'create\(GTCEu.id\("(\w+)"\),(.*?);', text, re.S):
        match = re.search(r'\.dimensions\(Collections.singleton\((\w+)\)\)', body)
        if not match or match[1] in {'VOID', 'FLAT', 'ALFHEIM'}:
            continue
        planet = match[1].lower()
        namespace = 'stellaris' if planet in ('moon', 'mars') else 'stellaris_far_orbits'
        profile = 'mars' if planet == 'mars' else namespace
        folder = root / 'space' / profile
        out.json(folder / 'pack.mcmeta', {'pack': {'description': 'GTOCEuM planetary deposits (' + profile + ')',
                                                   'min_format': [101, 1], 'max_format': [101, 1]}})
        # In ternaries the second alternative is the normal preset.
        material = re.findall(r'GTO?Materials\.(\w+)(?:::|\.)getFluid', body)[-1]
        fluid = FLUIDS.get(material, 'gtceu:' + re.sub(r'(?<!^)([A-Z])', r'_\1', material).lower())
        low, high = re.search(r'\.(?:yield|conditionalYield)\((\d+), (\d+)\)', body).groups()
        def number(key):
            return int(re.search(r'\.' + key + r'\((\d+)\)', body)[1])
        data = {'dimension_filter': [namespace + ':' + planet], 'fluid': fluid, 'weight': number('weight'),
                'yield': {'min': int(low), 'max': int(high)}, 'depletion_amount': number('depletionAmount'),
                'depletion_chance': number('depletionChance'), 'depleted_yield': number('depletedYield')}
        out.json(folder / 'data/gtoceum_core/gtceu/bedrock_fluid' / (name + '.json'), data)
        count += 1
    out.close()
    print(f'{count} planetary bedrock fluid definitions')


if __name__ == '__main__':
    main(Path(sys.argv[1]), Path(sys.argv[2]))
