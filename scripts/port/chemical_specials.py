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
    'MiscRecipe.java': {'ARC_FURNACE': 1, 'AUTOCLAVE': 2, 'BLAST': 1, 'CHEMICAL': 2, 'CHEMICAL_BATH': 2,
                        'DEHYDRATOR': 1, 'MIXER': 1, 'WOOD_DISTILLATION': 3},
    'Temporary.java': {'CRACKING': 1},
    'classified/ArcFurnace.java': {'ARC_FURNACE': 5},
    'classified/ArcGenerator.java': {'ARC_GENERATOR': 29},
    'classified/Autoclave.java': {'AUTOCLAVE': 11},
    'classified/BiochemicaReaction.java': {'BIOCHEMICAL_REACTION': 29},
    'classified/BiochemicalExtraction.java': {'BIOCHEMICAL_EXTRACTION': 14},
    'classified/Blast.java': {'BLAST': 14},
    'classified/Brewing.java': {'BREWING': 1},
    'classified/Centrifuge.java': {'CENTRIFUGE': 39},
    'classified/ChemicaRreactor.java': {'CHEMICAL': 1, 'LARGE_CHEMICAL': 7},
    'classified/ChemicalBath.java': {'CHEMICAL_BATH': 6},
    'classified/Distillery.java': {'DISTILLERY': 1},
    'classified/ElectroPlating.java': {'ELECTROPLATING': 2},
    'classified/ElectromagneticSeparator.java': {'ELECTROMAGNETIC_SEPARATOR': 4},
    'classified/Extractor.java': {'EXTRACTOR': 16},
    'classified/FastNeutronBreeder.java': {'CENTRIFUGE': 2},
    'classified/Fermenting.java': {'FERMENTING': 2},
    'classified/FuelCell.java': {'CANNER': 1, 'CHEMICAL_BATH': 1, 'ELECTRIC_IMPLOSION_COMPRESSOR': 1,
                                 'FUEL_CELL_ENERGY_ABSORPTION': 1},
    'classified/LiquefactionFurnace.java': {'LIQUEFACTION_FURNACE': 2},
    'classified/NeutronActivator.java': {'NEUTRON_ACTIVATOR': 10},
    'classified/OreWasher.java': {'ORE_WASHER': 2},
    'classified/PhysicalVaporDeposition.java': {'PHYSICAL_VAPOR_DEPOSITION': 16},
    'classified/Pyrolyse.java': {'PYROLYSE': 2},
    'classified/Sifter.java': {'SIFTER': 6},
    'generated/DyeRecipes.java': {'CHEMICAL_BATH': 1, 'EXTRACTOR': 1},
    'generated/GlassRecipe.java': {'LIQUEFACTION_FURNACE': 1},
    'generated/WoodRecipes.java': {'EXTRACTOR': 2},
    'magic/LaurerilRecipes.java': {'MIXER': 2},
    'magic/LeylineCatalystRecipes.java': {'ARC_FURNACE': 1, 'ARC_GENERATOR': 1, 'AUTOCLAVE': 1, 'CHEMICAL': 2,
                                          'DIGESTION_TREATMENT': 1, 'MIXER': 2, 'REACTION_FURNACE': 2},
    'magic/LeylineProcessingRecipes.java': {'CHEMICAL_BATH': 4, 'ELECTROMAGNETIC_SEPARATOR': 4},
    'magic/MagicRecipesB.java': {'ARC_GENERATOR': 2, 'AUTOCLAVE': 7, 'CENTRIFUGE': 4, 'CHEMICAL': 9,
                                 'CHEMICAL_BATH': 10, 'CRYSTALLIZATION': 4, 'DEHYDRATOR': 4,
                                 'DIGESTION_TREATMENT': 1, 'DISTILLERY': 1, 'LARGE_CHEMICAL': 4, 'MIXER': 10,
                                 'REACTION_FURNACE': 6, 'SIFTER': 12},
    'magic/ManaCrystalRecipes.java': {'AUTOCLAVE': 1, 'CRYSTALLIZATION': 1, 'VACUUM': 1, 'WOOD_DISTILLATION': 3},
    'magic/SourceCatalystRecipes.java': {'AUTOCLAVE': 1, 'DEHYDRATOR': 1, 'MIXER': 2},
    'processing/CompositeMaterialsProcessing.java': {'ARC_GENERATOR': 2, 'BLAST': 1, 'CHEMICAL': 1,
                                                     'CHEMICAL_BATH': 10, 'CHEMICAL_VAPOR_DEPOSITION': 2,
                                                     'ELECTROPLATING': 4, 'LARGE_CHEMICAL': 1, 'MIXER': 4,
                                                     'PHYSICAL_VAPOR_DEPOSITION': 2, 'POLYMERIZATION_REACTOR': 1,
                                                     'REACTION_FURNACE': 9},
    'processing/NaquadahProcess.java': {'NEUTRON_ACTIVATOR': 2},
    'processing/NewResearchSystem.java': {'ARC_FURNACE': 1, 'AUTOCLAVE': 2, 'BLAST': 3, 'CENTRIFUGE': 1,
                                          'CHEMICAL': 19, 'CHEMICAL_BATH': 5, 'CHEMICAL_VAPOR_DEPOSITION': 6,
                                          'DISTILLATION': 1, 'LARGE_CHEMICAL': 4, 'MIXER': 1,
                                          'PHYSICAL_VAPOR_DEPOSITION': 1, 'REACTION_FURNACE': 4},
    'processing/StoneDustProcess.java': {'CELESTIAL_CONDENSER': 1, 'ELECTROLYZER': 1, 'MACERATOR': 1,
                                         'MANA_INFUSER': 1, 'SIFTER': 1},
}

PROCESSES = {
    'ARC_FURNACE': 'ARC_TREATMENT', 'BLAST': 'FURNACE_TREATMENT', 'EXTRACTOR': 'EXTRACTION',
    'ELECTROMAGNETIC_SEPARATOR': 'MAGNETIC_SEPARATION', 'MIXER': 'MIXING', 'ORE_WASHER': 'WASHING',
    'VACUUM': 'COOLING',
    'BREWING': 'BREWING', 'CRACKING': 'CRACKING', 'DISTILLATION': 'FRACTIONATION', 'PYROLYSE': 'PYROLYSIS',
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
    'REACTION_FURNACE': 'FURNACE_TREATMENT', 'SIFTER': 'SIFTING', 'WOOD_DISTILLATION': 'WOOD_DISTILLATION',
}
# These powered extractors use one reusable specimen. A missing consumable elsewhere is an error.
SPECIMENS = {'cow_spawn_egg', 'phantom_membrane', 'cerebrum', 'egg', 'feather', 'tier_0_heart', 'tier_0_heart1',
             'wilden_horn', 'wilden_wing', 'wilden_spike'}
SPECIMEN_IDS = {f'CoreRecipes.id("{item}")' for item in SPECIMENS}
PORTS = {
    'inputItems': 'feed', 'outputItems': 'yieldItem', 'outputFluids': 'yieldFluid',
    'category': 'category', 'daytime': 'daytime', 'chancedInput': 'consumeChance', 'notConsumableFluid': 'using',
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
    if machine == 'CENTRIFUGE' and key in {'CoreRecipes.id("iron58")', 'CoreRecipes.id("nickel64")'}:
        process = 'ISOTOPE_SEPARATION'
    if machine == 'CHEMICAL_BATH' and ('category', 'GTRecipeCategories.CHEM_DYES') in calls:
        process = 'DYEING'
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
    # The native leaf extraction already takes the same input. Circuit 1 selects the sapling,
    # circuit 2 selects Core's rubber dust. Other tree species have no alternative.
    if machine == 'EXTRACTOR' and key == 'CoreRecipes.id(mane + "_sapling")':
        start = f'var extraction = {head}\n{indent}        {key}, {cost});'
        selector = 'if ("rubber".equals(mane)) extraction.circuit(1);'
        steps.append('.register(CoreRecipes.output());')
        return f'{start}\n{indent}{selector}\n{indent}extraction' + ''.join(f'\n{indent}        {step}' for step in steps)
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
