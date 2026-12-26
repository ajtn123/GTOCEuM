# SPDX-License-Identifier: MIT
"""Ports the magic recipes that the first magic machines need, into the loaders of templates/*.java.in.

These recipes depend on each other, so the recipe converter does not let any of them be left out. magic.py has the rest
of GTOCore's magic loaders, without the recipes that are here.
"""
import re
from collections import Counter

from port.common import GTO_JAVA, HERE, NAMESPACE, RESOURCES, Outputs, revision
from port.java import replace, split_args, sub


def loader(name):
    return (GTO_JAVA / f'data/recipe/magic/{name}.java').read_text()


def render(template, **values):
    text = (HERE / f'templates/{template}.java.in').read_text()
    return replace(text, {f'@{name}@': value for name, value in {'REVISION': revision(), **values}.items()})


def recipes(source, *names):
    """GTOCore's named recipes with core's IDs. `TYPE:name` names one that two recipe types have."""
    found = []
    for name in names:
        recipe_type, _, name = name.rpartition(':')
        matches = re.findall(rf'(?ms)^ +({recipe_type or r"\w+"}_RECIPES)\.(?:recipeBuilder|builder)\("{name}"\)'
                             r'(.*?)\.save\(\);', source)
        if len(matches) != 1:
            raise ValueError(f'Expected one magic recipe {name}')
        found.append(recipe(matches[0][0], f'"{name}"', matches[0][1]))
    return '\n\n'.join(found)


def recipe(recipe_type, name, calls):
    lines = [f'                {line.strip()}' for line in calls.splitlines() if line.strip()]
    return '\n'.join([f'        {recipe_type}.recipeBuilder(CoreRecipes.id({name}))', *lines,
                      '                .save(CoreRecipes.output());'])


def indented(text):
    return '\n'.join('    ' + line if line else line for line in text.splitlines())


def check(text, *names):
    """Raises an error if the text still names an item in one of these ways, or by an ID without a lookup."""
    if re.search(rf'\b(?:{"|".join(names)})\b|(?<!item)\("[a-z_]+:', text):
        raise ValueError('Review an ingredient of the magic recipes that has no counterpart')
    return text


# Alchemy Cauldron ----------------------------------------------------------------------------------------------------

ALCHEMY_ITEMS = {
    'BlockRegistry.SOURCEBERRY_BUSH': 'item("ars_nouveau:sourceberry_bush")',
    'ItemsRegistry.WILDEN_HORN': 'item("ars_nouveau:wilden_horn")',
    'ItemsRegistry.WILDEN_SPIKE': 'item("ars_nouveau:wilden_spike")',
    'ItemsRegistry.WILDEN_WING': 'item("ars_nouveau:wilden_wing")',
    'ItemsRegistry.MANIPULATION_ESSENCE': 'item("ars_nouveau:manipulation_essence")',
    '"ars_nouveau:fire_essence"': 'item("ars_nouveau:fire_essence")',
    '"mythicbotany:muspelheim_rune"': 'item("masterfulbotany:muspelheim_rune")',
    '"torchmaster:frozen_pearl"': 'CoreItems.FROZEN_PEARL.asItem()',
    'BotaniaItems.terrasteel': 'item("botania:terrasteel_ingot")',
}


def elemental_gases(source):
    """GTOCore's loop over four pairs of elemental gas recipes, as named recipes."""
    match = re.search(r'(?s)String\[\] names = \{(.*?)\};\s*Material\[\] Elements = \{(.*?)\};\s*'
                      r'Material\[\] Crystals = \{(.*?)\};\s*int\[\]\[\] param = .*?;\s*'
                      r'for \(int i = 0; i < 4; i\+\+\) \{\n(.*?)\n            \}', source)
    if not match:
        raise ValueError('Review the elemental gas recipes')
    names, elements, crystals = (re.findall(r'\w+', match[group]) for group in (1, 2, 3))
    pairs = []
    for i, (name, element, crystal) in enumerate(zip(names, elements, crystals)):
        pair = replace(match[4], {'" + names[i] + 4 + "': name + '4', '" + names[i] + "': name,
                                  'Elements[i]': element, 'Crystals[i]': crystal})
        pair = sub(r'circuitMeta\(i \+ (\d+)\)', lambda m: f'circuitMeta({i + int(m[1])})', pair)
        if re.search(r'\[i\]|\bi\b', re.sub(r'param\[i\]\[\d\]', '', pair)):
            raise ValueError('Review the elemental gas recipes')
        pairs.append(pair)
    return '\n'.join(pairs)


def alchemy():
    """The recipes that a lava bath can heat (1,300 K at most), with fully tuned yields."""
    def adapt(source, *names):
        text = recipes(source, *names)
        text = re.sub(r'\.temperature\((\d+)\)', r'.addCondition(new HeatCondition(false, \1))', text)
        text = re.sub(r' +\.addData\(GTORecipeDataKeys\.PARAM[123], [^\n]+\)\n', '', text)
        text = re.sub(r'Chance\.of\((\d+)\)(?:\.risePerOverclock\(\d+\))?', r'\1', text)
        # The cauldron raises output chances below 11 to its tuning match rate, 10000 at an exact match.
        text = re.sub(r'(?m)\.chancedOutput\((.*\.getFluid\(.*\)), (?:[1-9]|10)\)$', r'.outputFluids(\1)', text)
        for name, item in ALCHEMY_ITEMS.items():
            text = text.replace(name, item)
        return check(text, 'BlockRegistry', 'ItemsRegistry', 'BotaniaItems', 'GTORecipeDataKeys', 'Chance')

    early, late = loader('MagicRecipesA'), loader('MagicRecipesB')
    gases = [f'alchemy_{name}{tier}_gas' for name in ('gnome', 'sylph', 'undine', 'salamander') for tier in ('', '4')]
    return render('alchemy', RECIPES='\n\n'.join([
        adapt(early, 'fractal_petal_solvent_slow', 'cycle_of_blossoms_solvent', 'phantomic_electrolyte_buffer',
              'phantomic_electrolyte_buffer1', 'gaia_solvent_slow', 'alchemy_aether_1_gas', 'alchemy_aether_2_gas',
              *(f'alchemy{i}' for i in range(1, 9))),
        adapt(elemental_gases(early), *gases),
        # The fast Cycle of Blossoms Solvent waits for Star Stone blocks, and Soul Jade infiltration for the refining
        # line that purifies its dust.
        adapt(late, 'final_purifier')]),
        ARS=indented(adapt(early, 'wilden_essence_1', 'blaze_rod')),
        HERBS=indented(adapt(early, 'alchemy_herbs_ingot')),
        EYE=indented(adapt(early, 'alchemy_ender_eye')),
        ANIMIUM=indented(adapt(early, 'spirit_fragment').replace('ExtraBotanyItems.spiritFragment', 'spiritFragment')))


# Mana Crystal, catalysts and ore processing --------------------------------------------------------------------------

def mana_crystal():
    crystals = recipes(loader('MagicRecipesB'), 'vacuum_mana_liquid', 'mana_crystal_seed', 'mana_crystal',
                       'mana_crystal_to_mana_crystal_seed')
    crystals = sub(r'(\.blastFurnaceTemp\(\d+\))', r'\1\n                .addData(REQUIRE_COIL_HEAT, true)', crystals,
                   count=1)
    archwood = loader('MagicRecipesC')
    species = re.findall(r'archwoodDistillationRecipe\("(\w+)", getArchwoodIngredient\("\1"\), (\w+)\);', archwood)
    batches = re.findall(r'(?s)WOOD_DISTILLATION_RECIPES\.builder\(name \+ "([^"]+)"\)(.*?)\.save\(\);', archwood)
    if len(species) != 4 or len(batches) != 3:
        raise ValueError('Review the archwood distillation')
    return render('mana_crystal', CRYSTAL_RECIPES=crystals,
                  ARCHWOODS='\n'.join(f'        archwoodDistillationRecipe("{wood}", {element}.get());'
                                      for wood, element in species),
                  DISTILLATION_RECIPES='\n\n'.join(
                      recipe('WOOD_DISTILLATION_RECIPES', f'name + "{suffix}"', calls.replace('TagPrefix.dust', 'dust'))
                      for suffix, calls in batches))


def source_catalyst():
    return render('source_catalyst', RECIPES=recipes(
        loader('MagicRecipesB'), 'source_energy_extract', 'origin_core_energy_body', 'source_energy_catalyst_embryo',
        'source_energy_catalyst_crystal'))


def leyline_catalyst():
    """The forward routes to the star vein, soul thought and remnant erosion catalysts that Runerock Nanites use.

    Their shard, waste and inactive-dust recycling waits for the refining line that produces those inputs."""
    return render('leyline_catalyst', RECIPES=recipes(
        loader('MagicRecipesB'), 'REACTION_FURNACE:star_vein_fusion', 'ARC_GENERATOR:star_vein_fusion',
        'remnant_erosion_activate', 'star_vein_base', 'star_vein_active', 'star_vein_catalyst_precursor',
        'star_vein_catalyst', 'soul_thought_condensate', 'anchored_soul_core', 'soul_thought_catalyst_embryo',
        'soul_thought_catalyst_core', 'remnant_energy_adsorber', 'remnant_erosion_catalyst_embryo'))


def leyline_processing():
    text = recipes(loader('MagicRecipesB'), *(
        f'{recipe_type}:{material}_{step}'
        for material in ('origin_core_crystal', 'star_blood_crystal', 'soul_jade_crystal', 'remnant_spirit_stone')
        for recipe_type, step in (('CHEMICAL_BATH', 'crushed_ore_to_purified_ore'),
                                  ('ELECTROMAGNETIC_SEPARATOR', 'pure_dust_to_dust'))))
    text = sub(r'Chance\.of\((\d+)\)(?:\.risePerOverclock\(\d+\))?', r'\1', text)
    text = sub(r'(\.chancedOutput\()(\w+\.asItem\(\))', r'\1new ItemStack(\2)', text)
    return render('leyline_processing', RECIPES=text)


# Mana Condenser ------------------------------------------------------------------------------------------------------

CONDENSER_ITEMS = {
    'BotaniaItems.elfQuartz': 'botania:quartz_elven', 'BotaniaItems.elementium': 'botania:elementium_ingot',
    'BotaniaItems.pixieDust': 'botania:pixie_dust', 'BotaniaItems.dragonstone': 'botania:dragonstone',
    'BotaniaItems.lifeEssence': 'botania:life_essence', 'BotaniaItems.enderAirBottle': 'botania:ender_air_bottle',
    'ItemsRegistry.SOURCE_GEM': 'ars_nouveau:source_gem',
    'ItemsRegistry.MANIPULATION_ESSENCE': 'ars_nouveau:manipulation_essence',
}


def mana_condenser():
    """The Mana Condenser's recipes and its controller. Gaia ingots still need Life Essence from the Guardian."""
    def adapt(text):
        text = re.sub(r'\.inputItems\("(mythicbotany|botania)(:[a-z_]+)"', lambda m: '.inputItems(item("'
                      + m[1].replace('mythicbotany', 'masterfulbotany') + m[2] + '")', text)
        text = re.sub(r'\bMythicBotanyItems\.(\w+)Rune\b', r'item("masterfulbotany:\1_rune")', text)
        text = re.sub(r'ExtraBotanyItems\.the([A-Z]\w*)', lambda m: f'item("extrabotany:the_{m[1].lower()}")', text)
        for name, item in CONDENSER_ITEMS.items():
            text = text.replace(name, f'item("{item}")')
        # Mana recipes do not overclock here, so the Helheim rune's per-overclock saving has nothing to act on.
        text = re.sub(r'\.chancedInput\((item\("[a-z_:]+"\)), Chance\.of\((\d+)\)\.dropPerOverclock\(\d+\)\)',
                      r'.chancedInput(new ItemStack(\1), \2)', text)
        text = re.sub(r'\.notConsumableFluid\((\w+(?:\.\w+)?), (\d+)\)', r'.notConsumableFluid(\1.getFluid(\2))', text)
        return check(text, 'BotaniaItems', 'MythicBotanyItems', 'ExtraBotanyItems', 'ItemsRegistry', 'Chance')

    botania = loader('BotaniaRecipes')
    # The controller and the Elementium Casing its structure needs, made with as much EU as GTOCore spends mana.
    controller = replace(recipes(loader('MagicRecipesA'), 'ASSEMBLER:mana_condenser', 'ASSEMBLER:elementium_casing'), {
        'ManaMultiBlock.MANA_CONDENSER': 'MagicMultiblocks.MANA_CONDENSER',
        'ManaMachine.MANA_HULL[GTValues.IV]': 'ManaMachine.MANA_HULL[IV]',
        '.MANAt(128)': '.EUt(VA[HV])', '.MANAt(16)': '.EUt(16)'})
    condensed = recipes(botania, *(f'MANA_CONDENSER:{name}' for name in (
        'enriched_naquadah_trinium_europium_duranide', 'ruthenium_trinium_americium_neutronate', 'nether_star',
        'terrasteel_ingot', 'alfsteel_ingot', 'gaiasteel_ingot', 'gaia_ingot', 'aerialite_ingot', 'the_universe')))
    eyes = re.search(r'String\[\] EndremEyes = \{(.*?)\};\s*String\[\] EndremEyes_input = \{(.*?)\};\s*'
                     r'for \(int i = 0; i < EndremEyes\.length; i\+\+\) \{\s*'
                     r'MANA_CONDENSER_RECIPES\.builder\(EndremEyes\[i\]\)\s*'
                     r'\.inputItems\(GTItems\.QUANTUM_EYE\)\s*\.inputItems\(EndremEyes_input\[i\]\)\s*'
                     r'\.outputItems\("endrem:" \+ EndremEyes\[i\]\)\s*\.duration\((\d+)\)\s*\.MANAt\((\d+)\)',
                     botania, re.S)
    names, inputs = (re.findall(r'"([a-z_:]+)"', eyes[group]) for group in (1, 2))
    eye_inputs = dict(zip(names, inputs, strict=True))
    if eye_inputs.pop('cold_eye') != 'ad_astra:ice_shard' or any(item.startswith('ad_astra:')
                                                                 for item in eye_inputs.values()):
        raise ValueError('Review the End Remastered eyes')
    return render('mana_condenser', RECIPES=adapt(controller) + '\n\n' + adapt(condensed),
                  ARS=indented(adapt(recipes(botania, 'MANA_CONDENSER:thaumium_ingot'))), EYES='\n'.join(
        f'            MANA_CONDENSER_RECIPES.recipeBuilder(CoreRecipes.id("{name}"))\n'
        f'                    .inputItems(GTItems.QUANTUM_EYE).inputItems(item("{item}"))\n'
        f'                    .outputItems(item("endrem:{name}")).duration({eyes[3]}).MANAt({eyes[4]})'
        '.save(CoreRecipes.output());' for name, item in eye_inputs.items()))


# Industrial Altar and Laureril ---------------------------------------------------------------------------------------

ALTAR_ITEMS = {
    'BotaniaItems.elementium': 'item("botania:elementium_ingot")',
    'ExtraBotanyItems.gildedPotatoMashed': 'item("extrabotany:gilded_potato_mashed")',
    'ExtraBotanyItems.spiritFragment': 'item("extrabotany:spirit_fragment")',
    'ExtraBotanyItems.nightmareFuel': 'item("extrabotany:nightmare_fuel")',
    'Items.POTATO': 'Items.POTATO', 'Items.GOLD_NUGGET': 'Items.GOLD_NUGGET',
}


def industrial_altar():
    source, batches = loader('BotaniaRecipes'), []
    for name in ('gilded_potato', 'photonium_ingot', 'shadowium_ingot'):
        match = re.search(rf'IndustrialAltarRecipe2\("{name}", (\d+), new ItemStack\(\w+\.\w+(?:, (\d+))?\), '
                          r'new Item\[\] \{ ([^}]+) \}\);', source)
        if not match or int(match[1]) % 50:
            raise ValueError(f'Review the Industrial Altar batch {name}')
        batches += [
            f'        INDUSTRIAL_ALTAR_RECIPES.recipeBuilder(CoreRecipes.id("{name}"))',
            '                .inputItems(item("botania:livingrock"), 4)',
            *(f'                .inputItems({ALTAR_ITEMS[item]}, {count * 4})'
              for item, count in Counter(match[3].split(', ')).items()),
            f'                .outputItems(item("extrabotany:{name}"), {int(match[2] or 1) * 4})',
            f'                .circuitMeta(1).duration(300).MANAt({int(match[1]) // 50}).save(CoreRecipes.output());']
    return render('industrial_altar', BATCHES='\n'.join(batches))


def laureril():
    """Reuses the Terra Plate conversion of Thaumium in the Mana Infuser, next to the perfusion of Laureril."""
    match = re.search(r'(?ms)^            TERRA_PLATE_RECIPES\.builder\("thaumium_ingot"\).*?\.save\(\);',
                      loader('BotaniaRecipes'))
    thaumium = replace('\n'.join(line[4:] for line in match[0].splitlines()), {
        'TERRA_PLATE_RECIPES.builder("thaumium_ingot")':
            'MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("thaumium_ingot"))',
        'ingot, Livingsteel': 'ingot, GTOMaterials.Livingsteel',
        'ingot, OriginalBronze': 'ingot, GTOMaterials.OriginalBronze',
        'ItemsRegistry.SOURCE_GEM': 'sourceGem', 'ItemsRegistry.MANIPULATION_ESSENCE': 'manipulation',
        '.save();': '.save(CoreRecipes.output());'})
    match = re.search(r'(?s)MultiblockImbuementRecipe\((\d+, true, "enchanting_laureril_ingot",.*?)\);',
                      loader('ArsNouveauRecipes'))
    circuit, _, name, reagent, result, cost, pedestals, fluids = split_args(match[1])
    pattern = r'ChemicalHelper\.getItem\((plate|ingot), (?:GTOMaterials\.)?(\w+)\)'
    materials = re.findall(pattern, reagent + pedestals)
    if len(materials) != 5 or fluids != 'new FluidStack[0]' or int(cost) % 25:
        raise ValueError('Review the perfusion of Laureril')
    output_prefix, output_material = re.search(pattern, result).groups()
    return render('laureril', THAUMIUM=thaumium, PERFUSION='\n'.join([
        f'        INFUSER_CORE_RECIPES.recipeBuilder(CoreRecipes.id({name}))',
        *(f'                .inputItems({prefix}, GTOMaterials.{material})' for prefix, material in materials),
        f'                .circuitMeta({circuit}).outputItems({output_prefix}, GTOMaterials.{output_material})',
        f'                .duration(25).MANAt({int(cost) // 25}).save(CoreRecipes.output());']))


LOADERS = {
    'magic/LaurerilRecipes.java': laureril,
    'magic/IndustrialAltarRecipes.java': industrial_altar,
    'magic/LeylineProcessingRecipes.java': leyline_processing,
    'magic/ManaCrystalRecipes.java': mana_crystal,
    'magic/SourceCatalystRecipes.java': source_catalyst,
    'magic/LeylineCatalystRecipes.java': leyline_catalyst,
    'magic/ManaCondenserRecipes.java': mana_condenser,
    'magic/AlchemyRecipes.java': alchemy,
}


# Data packs ----------------------------------------------------------------------------------------------------------

def loaded(*mods):
    return [{'type': 'neoforge:mod_loaded', 'modid': mod} for mod in mods]


def data_recipes():
    """Writes the recipes that run in native Botania blocks, and one with enchanted books, which only JSON can name."""
    out, folder = Outputs('magic'), RESOURCES / 'data' / NAMESPACE / 'recipe'
    source = loader('BotaniaRecipes')
    match = re.search(r'ElfExchangeRecipe\("colorful_mystical_flower", new ItemStack\(BotaniaItems\.fertilizer, '
                      r'(\d+)\), new ItemStack\(COLORFUL_MYSTICAL_FLOWER, (\d+)\)\);', source)
    out.json(folder / 'elven_trade/colorful_mystical_flower.json', {
        'neoforge:conditions': loaded('botania'),
        'type': 'botania:elven_trade',
        'ingredients': ['botania:fertilizer'] * int(match[1]),
        'output': [{'id': 'gtoceum_core:colorful_mystical_flower', 'count': int(match[2])}],
    })
    # The first Gaiasteel comes from the native plate, so that the Mana Condenser has its catalyst fluid.
    match = re.search(r'TAgglomerationRecipe\("gaiasteel_ingot", (\d+), new ItemStack\(ChemicalHelper\.getItem\(ingot, '
                      r'Gaiasteel\), (\d+)\),\s*new Ingredient\[\] \{(.*?)\}\);', source, re.S)
    metals = {'Alfsteel': 'masterfulbotany:alfsteel_ingot', 'Runerock': 'gtoceum_core:runerock_ingot'}
    ingredients = [f'masterfulbotany:{rune}_rune' if rune else metals[metal]  # Mythic Botany's realm runes
                   for rune, metal in re.findall(r'Ingredient\.of\((?:MythicBotanyItems\.(\w+)Rune|'
                                                 r'ChemicalHelper\.getItem\(ingot, (\w+)\))\)', match[3])]
    if len(ingredients) != 15 or len(ingredients) != match[3].count('Ingredient.of('):
        raise ValueError(f'Review the ingredients of Gaiasteel: {ingredients}')
    # The station's GregTech recipe is terra_plate/gaiasteel_ingot, and would replace a native one of that name.
    out.json(folder / 'terrestrial_agglomeration/gaiasteel_ingot.json', {
        'neoforge:conditions': loaded('botania', 'masterfulbotany'),
        'type': 'botania:terra_plate',
        'mana': int(match[1]),
        'ingredients': ingredients,
        'result': {'id': 'gtoceum_core:gaiasteel_ingot', 'count': int(match[2])},
    })
    match = re.search(r'(?s)ASSEMBLER_RECIPES\.builder\("heretical_mechanical_casing"\)(.*?)\.save\(\)',
                      loader('MagicRecipesA'))
    books = [re.sub('^apotheosis:', 'apothic_enchanting:', name).replace(':exploitation', ':worker_exploitation')
             for name in re.findall(r'getEnchantedBookByEnchantmentId\("([a-z_:]+)", 1\)', match[1])]
    casing = re.search(r'ORIGINAL_BRONZE_CASING, (\d+)\).*HERETICAL_MECHANICAL_CASING, (\d+)\).*'
                       r'Aether\.getFluid\(LIQUID, (\d+)\)\)\s*\.duration\((\d+)\)\s*\.MANAt\((\d+)\)', match[1], re.S)
    if len(books) != 8:
        raise ValueError('Review the Heretical Mechanical Casing')
    bronze, made, aether, duration, power = map(int, casing.groups())
    out.json(folder / 'assembler/heretical_mechanical_casing.json', {
        'neoforge:conditions': loaded('apothic_enchanting', 'farmersdelight'),
        'type': 'gtceu:assembler',
        'duration': duration,
        'inputs': {
            'gtceu:item': [{'content': {'ingredient': {
                'neoforge:ingredient_type': 'neoforge:components', 'items': 'minecraft:enchanted_book',
                'components': {'minecraft:stored_enchantments': {book: 1}}}}} for book in books] + [
                {'content': {'ingredient': 'gtoceum_core:original_bronze_casing', 'count': bronze}}],
            'gtceu:fluid': [{'content': {'ingredient': 'gtoceum_core:liquid_aether', 'amount': aether}}],
        },
        'outputs': {'gtceu:item': [{'content': {'ingredient': 'gtoceum_core:heretical_mechanical_casing',
                                                'count': made}}]},
        'tickInputs': {'gtceu:eu': [{'content': power}]},
    })
    out.close()
