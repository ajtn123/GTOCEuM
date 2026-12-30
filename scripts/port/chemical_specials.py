# SPDX-License-Identifier: MIT
"""Declare the pack's exceptional chemistry after resolving its optional mods and GTO-specific stacks.

Only these loader and machine pairs belong to Chemistry. Other recipes in the same source, including
the solidification side of the glass loop, still use their own registration path.
"""
import re
from collections import Counter

from port.java import add_import, argument, mask, split_args, tidy_imports

# Counts are declarations in the ported source. The material and installed-wood loops expand at reload.
SOURCES = {
    'MiscRecipe.java': {'DEHYDRATOR': 1, 'WOOD_DISTILLATION': 3},
    'classified/ArcGenerator.java': {'ARC_GENERATOR': 29},
    'classified/Autoclave.java': {'AUTOCLAVE': 11},
    'classified/BiochemicaReaction.java': {'BIOCHEMICAL_REACTION': 29},
    'classified/BiochemicalExtraction.java': {'BIOCHEMICAL_EXTRACTION': 14},
    'classified/Centrifuge.java': {'CENTRIFUGE': 39},
    'classified/ChemicaRreactor.java': {'CHEMICAL': 1, 'LARGE_CHEMICAL': 7},
    'classified/ChemicalBath.java': {'CHEMICAL_BATH': 6},
    'classified/Distillery.java': {'DISTILLERY': 1},
    'classified/ElectroPlating.java': {'ELECTROPLATING': 2},
    'classified/FuelCell.java': {'FUEL_CELL_ENERGY_ABSORPTION': 1, 'CHEMICAL_BATH': 1, 'CANNER': 1,
                                 'ELECTRIC_IMPLOSION_COMPRESSOR': 1},
    'classified/Fermenting.java': {'FERMENTING': 2},
    'classified/LiquefactionFurnace.java': {'LIQUEFACTION_FURNACE': 2},
    'classified/PhysicalVaporDeposition.java': {'PHYSICAL_VAPOR_DEPOSITION': 16},
    'generated/GlassRecipe.java': {'LIQUEFACTION_FURNACE': 1},
    'magic/LeylineCatalystRecipes.java': {'ARC_GENERATOR': 1, 'DIGESTION_TREATMENT': 1, 'REACTION_FURNACE': 2},
    'magic/MagicRecipesB.java': {'ARC_GENERATOR': 2, 'CRYSTALLIZATION': 4, 'DEHYDRATOR': 4,
                                'DIGESTION_TREATMENT': 1, 'REACTION_FURNACE': 6},
    'magic/ManaCrystalRecipes.java': {'CRYSTALLIZATION': 1, 'WOOD_DISTILLATION': 3},
    'magic/SourceCatalystRecipes.java': {'DEHYDRATOR': 1},
    'processing/CompositeMaterialsProcessing.java': {'ARC_GENERATOR': 2, 'ELECTROPLATING': 4,
                                                     'CHEMICAL_VAPOR_DEPOSITION': 2,
                                                     'PHYSICAL_VAPOR_DEPOSITION': 2,
                                                     'POLYMERIZATION_REACTOR': 1, 'REACTION_FURNACE': 9},
    'processing/NaquadahProcess.java': {'NEUTRON_ACTIVATOR': 2},
    'processing/NewResearchSystem.java': {'CHEMICAL_VAPOR_DEPOSITION': 6, 'PHYSICAL_VAPOR_DEPOSITION': 1,
                                          'REACTION_FURNACE': 4},
    'processing/StoneDustProcess.java': {'CELESTIAL_CONDENSER': 1, 'ELECTROLYZER': 1, 'MACERATOR': 1,
                                         'MANA_INFUSER': 1, 'SIFTER': 1},
}

PROCESSES = {
    'ARC_GENERATOR': 'ARC_TREATMENT', 'AUTOCLAVE': 'CRYSTAL_GROWTH',
    'BIOCHEMICAL_EXTRACTION': 'EXTRACTION', 'BIOCHEMICAL_REACTION': 'CULTURE',
    'CELESTIAL_CONDENSER': 'CONDENSATION', 'CENTRIFUGE': 'RECLAMATION',
    'CHEMICAL': 'REACTOR_TREATMENT', 'CHEMICAL_BATH': 'WORKPIECE',
    'CHEMICAL_VAPOR_DEPOSITION': 'DEPOSITION', 'CRYSTALLIZATION': 'CRYSTAL_GROWTH',
    'DEHYDRATOR': 'DEHYDRATION', 'DIGESTION_TREATMENT': 'LEACHING',
    'DISTILLERY': 'FRACTIONATION', 'ELECTROLYZER': 'ELECTROLYSIS', 'FERMENTING': 'FERMENTATION',
    'ELECTROPLATING': 'ELECTRODE', 'FUEL_CELL_ENERGY_ABSORPTION': 'FUEL_OXIDATION',
    'CANNER': 'REAGENT_PREPARATION', 'ELECTRIC_IMPLOSION_COMPRESSOR': 'CRYSTAL_GROWTH',
    'LARGE_CHEMICAL': 'REACTOR_TREATMENT', 'LIQUEFACTION_FURNACE': 'LIQUEFACTION',
    'MACERATOR': 'RECLAMATION', 'MANA_INFUSER': 'INFUSION', 'NEUTRON_ACTIVATOR': 'IRRADIATION',
    'PHYSICAL_VAPOR_DEPOSITION': 'DEPOSITION', 'POLYMERIZATION_REACTOR': 'POLYMERIZATION',
    'REACTION_FURNACE': 'FURNACE_TREATMENT', 'SIFTER': 'RECLAMATION', 'WOOD_DISTILLATION': 'WOOD_DISTILLATION',
}
# These powered extractors use one reusable specimen. A missing consumable elsewhere is an error.
SPECIMENS = {'cow_spawn_egg', 'phantom_membrane', 'cerebrum', 'egg', 'feather', 'tier_0_heart', 'tier_0_heart1',
             'wilden_horn', 'wilden_wing', 'wilden_spike'}
SPECIMEN_IDS = {f'CoreRecipes.id("{item}")' for item in SPECIMENS}
PORTS = {
    'inputItems': 'feed', 'outputItems': 'yieldItem', 'outputFluids': 'yieldFluid',
    'chancedOutput': 'recover', 'notConsumable': 'using', 'blastFurnaceTemp': 'kelvin',
    'addData': 'parameter', 'addCondition': 'condition', 'circuitMeta': 'circuit',
    'cleanroom': 'room', 'dimension': 'dimension', 'MANAt': 'mana',
}


def declaration(machine, chain, indent):
    """Keep each top-level argument as a Java expression, including NBT, mod gates and optional item lookups."""
    def arguments(call, opening):
        value = argument(mask(call), opening)
        if value is None:
            raise ValueError(f'Expected {opening} in {call[:60]}')
        return call[len(opening):len(opening) + len(value)]

    key = arguments(chain, '.recipeBuilder(')
    if not key.startswith('CoreRecipes.id('):
        raise ValueError(f'Check the chemistry ID {key}')
    chain = chain[len('.recipeBuilder(') + len(key) + 1:].strip()
    calls = []
    while chain:
        method = re.match(r'\.(\w+)\(', chain)
        if not method:
            raise ValueError(f'Check {key} before {chain[:60]}')
        value = arguments(chain, method[0])
        calls.append((method[1], value))
        chain = chain[method.end() + len(value) + 1:].strip()
    if not calls or calls.pop() != ('save', 'CoreRecipes.output()'):
        raise ValueError(f'Check the chemistry output of {key}')
    process = PROCESSES[machine]
    if machine == 'BIOCHEMICAL_EXTRACTION' and key in SPECIMEN_IDS:
        process = 'TEMPLATE_EXTRACTION'
    settings = {}
    steps = []
    for name, value in calls:
        if name in {'duration', 'EUt'}:
            if name in settings:
                raise ValueError(f'Repeated {name} on {key}')
            settings[name] = value
            continue
        if name == 'addData' and value.startswith('HalfReaction.KEY,'):
            encoded = split_args(value)[1]
            args = split_args(arguments(encoded, 'HalfReaction.encode('))
            if len(args) == 1 and args[0].startswith('HalfReaction.builder('):
                half = args[0]
            elif len(args) == 3 and args[1] == 'false' and args[2].startswith('new IonAmount('):
                half = f'HalfReaction.builder({args[0]}).ions({args[2]}).build()'
            else:
                raise ValueError(f'Check electrode program for {key}')
            steps.append(f'.half({half}.transfer())')
            continue
        if name == 'addData' and value.startswith('GTORecipeDataKeys.CONVERTED_ENERGY,'):
            steps.append(f'.energy({value})')
            continue
        if name == 'inputFluids':
            method = 'feed' if len(split_args(value)) == 1 else 'feedFluid'
        elif name in PORTS:
            method = PORTS[name]
        else:
            raise ValueError(f'Unreviewed special chemistry call {name} on {key}')
        steps.append(f'.{method}({value})')
    if 'duration' not in settings or ('EUt' not in settings and machine not in {
            'MANA_INFUSER', 'NEUTRON_ACTIVATOR', 'CELESTIAL_CONDENSER'}):
        raise ValueError(f'Check power or duration on {key}')
    cost = f'{settings["duration"]}, {settings.get("EUt", "0")}'
    head = f'special(Process.{process}, {machine}_RECIPES,'
    parts = [head, f'{key}, {cost})', *steps, '.register(CoreRecipes.output());']
    return ('\n' + indent + '        ').join(parts)


def declare(source, text):
    if source not in SOURCES:
        return text
    found = Counter()

    result = text
    for match in reversed(list(re.finditer(r'\b([A-Z0-9_]+)_RECIPES(\.recipeBuilder\([^;]+);', mask(text)))):
        machine = match[1]
        if machine not in SOURCES[source]:
            continue
        found[machine] += 1
        line = text[text.rfind('\n', 0, match.start()) + 1:match.start()]
        indent = re.match(' *', line)[0]
        chain = text[match.start(2):match.end(2)]
        result = result[:match.start()] + declaration(machine, chain, indent) + result[match.end():]
    if found != SOURCES[source]:
        raise ValueError(f'Check special chemistry in {source}: {found} / {SOURCES[source]}')
    result = add_import(result, 'cc.aoii.chemistry.recipe.SpecialRecipe.special', static=True)
    return tidy_imports(add_import(result, 'cc.aoii.chemistry.reaction.SpecialReaction.Process'))
