# SPDX-License-Identifier: MIT
"""Adapts GTOCore's broad magic loaders (data/recipe/magic/), before recipe_rewrites.py converts them like the others.

The Botania, Extra Botany, Mythic Botany and Ars Nouveau classes that the loaders name are not on core's classpath, so
their items are looked up by ID once the mods are known to be present. A missing ID fails the reload.
"""
import re

from port import java
from port.common import Rewrites
from port.java import Source, replace, replace_calls, split_args, sub

# MagicRecipesC only holds the archwood distillation, which magic_recipes.py has.
SOURCES = ['magic/MagicRecipesA.java', 'magic/MagicRecipesB.java', 'magic/BotaniaRecipes.java',
           'magic/ArsNouveauRecipes.java', 'classified/ManaSimulator.java']

# Items by ID ---------------------------------------------------------------------------------------------------------

# Item and block holder classes: namespace, and the fields whose ID is not the field name in snake case.
HOLDERS = {
    'BotaniaItems': ('botania', dict(
        blazeQuartz='quartz_blaze', darkQuartz='quartz_dark', elementium='elementium_ingot', elfQuartz='quartz_elven',
        grassHorn='horn_grass', lavenderQuartz='quartz_lavender', manaQuartz='quartz_mana', manaSteel='manasteel_ingot',
        mycelSeeds='mycelium_seeds', redQuartz='quartz_red', sunnyQuartz='quartz_sunny',
        terrasteel='terrasteel_ingot')),
    'BotaniaBlocks': ('botania', dict(
        alfPortal='alfheim_portal', defaultAltar='apothecary_default', dreamwoodGlimmering='glimmering_dreamwood',
        lightRelayDefault='light_relay', motifDaybloom='daybloom_motif', motifHydroangeas='hydroangeas_motif',
        motifNightshade='nightshade_motif', runeAltar='runic_altar',
        whiteBuriedPetals='white_petal')),  # The petal item places the buried petals.
    'BotaniaFlowerBlocks': ('botania', {}),
    'ExtraBotanyItems': ('extrabotany', dict(
        orichalcos='orichalcos_ingot', photonium='photonium_ingot', shadowium='shadowium_ingot')),
    'ExtraBotanyBlocks': ('extrabotany', dict(livingrockPedestal='pedestal_livingrock')),
    'ExtrabotanyFlowerBlocks': ('extrabotany', {}),
    'ItemsRegistry': ('ars_nouveau', dict(
        ALLOW_ITEM_SCROLL='allow_scroll', DOMINION_ROD='dominion_wand', LINGERING_LAUNCHER='lingering_flask_cannon',
        MAGE_BLOOM='magebloom', MAGE_FIBER='magebloom_fiber', SCRY_CASTER='enchanters_eye',
        SPLASH_LAUNCHER='splash_flask_cannon', STARBUNCLE_SHARD='starbuncle_shards', SUMMONING_FOCUS='summon_focus',
        WIXIE_SHARD='wixie_shards')),
    'BlockRegistry': ('ars_nouveau', dict(
        ARCANE_CORE_BLOCK='arcane_core', ARCHWOOD_PLANK='archwood_planks', CRAFTING_LECTERN='storage_lectern',
        ENCHANTED_SPELL_TURRET='spell_turret', ENCHANTING_APP_BLOCK='enchanting_apparatus',
        IMBUEMENT_BLOCK='imbuement_chamber', MAGE_BLOOM_CROP='magebloom_crop', RITUAL_BLOCK='ritual_brazier',
        ARCHWOOD_PPlate='archwood_pressure_plate', ARCHWOOD_SLABS='archwood_slab')),
    'MythicBotanyItems': ('masterfulbotany', {}),
    'MythicBotanyBlocks': ('masterfulbotany', {}),
}
# IDs whose item has another home in the pack. Apotheosis renamed its rarity materials.
IDS = {
    'apotheosis:uncommon_material': 'apotheosis:timeworn_fabric',
    'apotheosis:epic_material': 'apotheosis:arcane_sands',
    'apotheosis:mythic_material': 'apotheosis:godforged_pearl',
    'apotheosis:infused_breath': 'apothic_enchanting:infused_breath',
    'apotheosis:ender_library': 'apothic_enchanting:ender_library',
    'torchmaster:frozen_pearl': 'gtoceum_core:frozen_pearl',
}
# Affixes and enchantments that the mods have renamed or moved
ESSENCES = {
    'apotheosis:sword/special/thunderstruck': 'apotheosis:melee/thunderstruck',
    'apotheosis:berserkers_fury': 'apothic_enchanting:berserkers_fury',
    'apotheosis:exploitation': 'apothic_enchanting:worker_exploitation',
    'apotheosis:life_mending': 'apothic_enchanting:life_mending', 'apotheosis:tempting': 'apothic_enchanting:tempting',
}


def item(value):
    """The Java for the item of an ID, given as a Java expression."""
    if match := re.fullmatch(r'"([a-z_]+:[a-z_0-9/]+)"', value):
        name = IDS.get(match[1], match[1])
        value = '"' + name.replace('mythicbotany:', 'masterfulbotany:').replace('gtocore:', 'gtoceum_core:') + '"'
    return f'CoreRecipes.modItem({value})'


def holder_item(holder, field):
    namespace, exceptions = HOLDERS[holder]
    name = field.lower() if field.isupper() or '_' in field else java.snake(field)
    return item(f'"{namespace}:{exceptions.get(field, name)}"')


def items(text):
    """Looks the mods' items up by ID, whether GTOCore names a field of a holder class or an ID."""
    holders = '|'.join(HOLDERS)
    text = re.sub(rf'(?m)^import (?:static )?[\w.]+\.(?:{holders})(?:\.\w+)?;\n', '', text)
    text = re.sub(rf'\b(?:vazkii\.botania\.common\.(?:item|block)\.)?({holders})\.(\w+)\b(?!\()',
                  lambda m: holder_item(m[1], m[2]), text)
    text = re.sub(r'(?<![\w.":])motifDaybloom\b', holder_item('BotaniaBlocks', 'motifDaybloom'), text)
    text = re.sub(r'(modItem\("[^"]+"\))\.get\(\)', r'\1', text)
    text = text.replace('Adventure.Items.MYTHIC_MATERIAL.get()', item('"apotheosis:mythic_material"'))
    text = re.sub(r'RegistriesUtils\.getItem\("(\w+)", "(\w+)"\)', r'RegistriesUtils.getItem("\1:\2")', text)
    # Lookups by ID, some of them built from a colour or wood name

    def stack(arguments, _, end):
        name, *count = split_args(arguments)
        return f'new ItemStack({", ".join([item(name), *count])})', end

    text = replace_calls(text, 'RegistriesUtils.getItemStack(', stack)
    text = replace_calls(text, 'RegistriesUtils.getItem(', lambda arguments, _, end: (item(arguments), end))
    return re.sub(r'(\.(?:inputItems|outputItems|notConsumable)\()("[a-z_]+:[a-z_0-9/]+")', lambda m: m[1] + item(m[2]),
                  text)


# Renames and calls ---------------------------------------------------------------------------------------------------

IDENTIFIER = 'net.minecraft.resources.Identifier.parse('
RENAMED = {
    r'\bItems\.GRASS,': 'Items.SHORT_GRASS,',
    r'\bCommonTags\.Items\.SEEDS\b': 'net.neoforged.neoforge.common.Tags.Items.SEEDS',
    r'\bnet\.minecraftforge\.common\.Tags\.Items\.GLASS\)': 'net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS)',
    r'\bnet\.minecraftforge\.common\.Tags\.Items\.': 'net.neoforged.neoforge.common.Tags.Items.',
    r'\bTagUtils\.createItemTag\(("\w+:\w+")\)': rf'net.minecraft.tags.ItemTags.create({IDENTIFIER}\1))',
    r'\bExtraBotanyTags\.Items\.HAMMERS\b': f'net.minecraft.tags.ItemTags.create({IDENTIFIER}"extrabotany:hammers"))',
    r'new ItemStack\((GTOItems\.\w+|COLORFUL_MYSTICAL_FLOWER)(?=[,)])': r'new ItemStack(\1.asItem()',
    r'\bManaMultiBlock\.': 'MagicMultiblocks.',
    r'\bManaMachine\.(?=MANA_EXTRACT_HATCH|SUPER_MANA_TANK|CELESTIAL_CONDENSER|\w+_STATION\b)': 'MagicPorts.',
    # The kinds of light a Celestial Condenser holds
    r'(?<![\w.])(SOLARIS|LUNARA|VOIDFLUX|STELLARM|ANY)\b(?=[,\s])': r'CelestialLight.\1',
    r'GTOItems\.AFFIX_CANVAS,': 'EssenceItem.CANVAS.asItem(),',
    # The highest of GTOCore's gem rarities is a perfect gem.
    r'\bgetGem\(5, ("[a-z:/_]+")\)': r'Reconstruction.gem(\1)',
    r'\btoResonanceTag\(': 'ResonanceFlowerMachine.resonance(',
    r'GTODimensions\.ALFHEIM': 'ManaCondenserMachine.ALFHEIM',
    r'QuestStacks\.damaged\(CoreRecipes\.modItem\("masterfulbotany:faded_nether_star"\), (\d+)\), (\d+)\)':
        r'MagicStacks.fadedNetherStar(\1).copyWithCount(\2))',
    r'(?m)^ +ItemStack manaTablet = .*\n +ItemNBTHelper\.setInt\(manaTablet, .*\n': '',
    r'\.temperature\((\d+)\)': r'.heat(\1)',
    # GTOCore tunes the cauldron at run time with these. The port gives a tuned recipe's full yield.
    r' +\.addData\(GTORecipeDataKeys\.PARAM[123], [^\n]+\)\n': '',
    r'(?m)\.chancedOutput\((.*\.getFluid\(.*\)), Chance\.of\((?:[1-9]|10)\)\)$': r'.outputFluids(\1)',
    r'(\.blastFurnaceTemp\(\d+\))': r'\1.addData(CoilMultiblockMachine.REQUIRE_COIL_HEAT, true)',
    r'rune\.toString\(\)': 'CoreRecipes.modPath(rune)',
    r' SLOT_ENHANCER,': ' SLOT_ENHANCER.asItem(),',
    r"'A', PHILOSOPHERS_STONE\)": "'A', PHILOSOPHERS_STONE.asItem())",
}
# Recipe types that take mana. The others keep an EU recipe.
MANA_TYPES = {'ALCHEMY_CAULDRON', 'MANA_INFUSER', 'MANA_CONDENSER', 'INFUSER_CORE', 'INDUSTRIAL_ALTAR',
              'RUNE_ENGRAVING', 'PURE_DAISY', 'MANA_POOL', 'PETAL_APOTHECARY', 'RUNIC_ALTAR', 'TERRA_PLATE', 'PEDESTAL',
              'ELVEN_PORTAL', 'IMBUEMENT_CHAMBER', 'ENCHANTING_APPARATUS', 'MANA_GARDEN'}
IMPORTS = ('dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine',
           'dev.gtoceum.core.common.data.machines.MagicMultiblocks', 'dev.gtoceum.core.common.data.machines.MagicPorts',
           'dev.gtoceum.core.common.item.EssenceItem', 'dev.gtoceum.core.common.machine.mana.CelestialLight',
           'dev.gtoceum.core.common.machine.mana.ManaCondenserMachine',
           'dev.gtoceum.core.common.machine.mana.ResonanceFlowerMachine',
           'dev.gtoceum.core.integration.apotheosis.Reconstruction', 'dev.gtoceum.core.integration.magic.MagicStacks',
           'com.gtolib.utils.TagUtils')


def essences(text):
    """The essences are two items that keep their affix or enchantment as a component. "original" is a blank one."""
    for field in ('ENCHANTMENT', 'AFFIX'):
        text = text.replace(f'Tags.{field}_ESSENCE', f'EssenceItem.{field}.asItem()')
        text = text.replace(f'{field}_ESSENCE.get("original")', f'EssenceItem.{field}.asStack()')
        text = re.sub(rf'\b{field}_ESSENCE\.get\("([a-z_:/]+)"\)(?:, (\d+))?\)', lambda m:
                      f'EssenceItem.{field.lower()}("{ESSENCES.get(m[1], m[1])}", {m[2] or 1}))', text)
    return text


def electric(match):
    """Gives a mana recipe of an electric machine its EU alternative, next to a mana-only flow recipe."""
    text = match[0]
    if match[1] in MANA_TYPES:
        return text
    result = text.replace('.MANAt(', '.EUt(')
    if match[1] == 'ASSEMBLER' and '.MANAt(' in text and '.EUt(' not in text:
        # Only jobs that GTOCore powers with mana itself. Four Gaia pylons supply at most 2048 mana/t for the fixed 200
        # ticks.
        rate = re.search(r'\.MANAt\((\d+)\)', text)
        duration = re.search(r'\.duration\((\d+)\)', text)
        if rate and duration and 0 < (total := int(rate[1]) * int(duration[1])) <= 2048 * 200:
            beam = text.replace('ASSEMBLER_RECIPES.', 'MANA_FLOW_ASSEMBLER_RECIPES.', 1)
            beam = beam.replace(rate[0], f'.addData("flow_cost", {total})').replace(duration[0], '.duration(200)')
            return f'{result}\n            {beam}'
    return result


adapted = Rewrites()


@adapted('magic/BotaniaRecipes.java')
def botania(text):
    # magic_recipes.py makes the End Remastered eyes.
    text = sub(r'(?ms)^ +String\[\] EndremEyes = \{.*?\.save\(\);\n +\}\n', '', text, count=1)
    # GregTech's lookup rejects a recipe whose inputs another recipe also has. One without a catalyst takes a circuit.
    bare = 'if (customCatalyst != null) r.notConsumable(customCatalystItem);\n'
    return replace(text, {
        bare: bare + '        else r.circuitMeta(1);\n',
        # Discounted fuel can pay for its own duplication in an Endoflame.
        '.MANAt(manat)':
            '.MANAt(id.equals("coal_dupe") || id.equals("blaze_rod_dupe") ? Math.ceilDiv(mana, 20) : manat)'})


@adapted('magic/ArsNouveauRecipes.java')
def ars_nouveau(text):
    # Keep identity counts and first appearance order. New ItemStack identities otherwise reorder slots on reload.
    text = text[:text.index('    private static void ImbuementRecipe(')] + \
        text[text.index('    private static void MultiblockImbuementRecipe('):]
    return replace(text, {
        'Reference2IntOpenHashMap': 'Reference2IntLinkedOpenHashMap',
        'IMBUEMENT_CHAMBER_RECIPES).builder(id);\n        if (!model)':
            'IMBUEMENT_CHAMBER_RECIPES).recipeBuilder(CoreRecipes.id(id));\n        if (!model)'})


@adapted('magic/BotaniaRecipes.java', 'magic/ArsNouveauRecipes.java')
def ingredients(text):
    """The helpers take items, tags and stacks where GTOCore passed ingredients."""
    text = text.replace('new Ingredient[]', 'new Object[]')
    text = re.sub(r'(?<!\w)Ingredient(\[\] \w+| \w+|>)', r'Object\1', text)
    text = re.sub(r'\bIngredient\.of\(', '(', text)
    text = re.sub(r'\.notConsumable\((entry\.getKey\(\)|hammer)\)', r'.notConsumable(CoreRecipes.ingredient(\1))', text)
    text = text.replace('.notConsumable(entry.getKey(), entry.getIntValue())',
                        '.notConsumable(new ItemStack(entry.getKey(), entry.getIntValue()))')
    text = text.replace('GTOMaterials.Aerialite, 144)', 'GTOMaterials.Aerialite.getFluid(144))')
    # A pool recipe for under 20 mana still costs 1 mana a tick.
    text = text.replace('.MANAt(mana / 20)', '.MANAt(Math.ceilDiv(mana, 20))')
    # A core without the mods still loads this class, so it must not look runes up while it does.
    text = re.sub(r'(?s)private static final List<Item> runeItems = (List\.of\(.*?\));',
                  r'private static List<Item> runeItems() {\n        return \1;\n    }', text)
    return text.replace('runeItems.contains(', 'runeItems().contains(')


def prepare(source, text):
    """GTOCore's loader for the general conversion."""
    text = items(text)
    for pattern, new in RENAMED.items():
        text = re.sub(pattern, new, text)
    text = adapted.apply(source, essences(text))
    # magic_recipes.py has some of the multiblock batches. Keep those, and add the rest.
    for name in ('MANA_INFUSER', 'INDUSTRIAL_ALTAR', 'INFUSER_CORE'):
        check = f'if (!CoreRecipes.wasAdded("{name.lower()}/" + '
        text = re.sub(rf'(?m)^( +)({name}_RECIPES\.builder\(id\))', rf'\1{check}id)) \2', text)
        text = re.sub(rf'(?ms)var (build\d?) = {name}_RECIPES\.builder\((id(?: \+ "\w+")?)\);(.*?)^( +)\1\.save\(\);',
                      rf'var \1 = {name}_RECIPES.builder(\2);\3\4{check}\2)) \1.save();', text)
    text = re.sub(r'(?s)\b([A-Z_]+)_RECIPES\.(?:recipeBuilder|builder)\((?:(?!\.save\(\)).)*?\.save\(\);', electric,
                  text)
    for name in IMPORTS:
        simple = name.rpartition('.')[2]
        if re.search(rf'\b{simple}\b', text) and f'.{simple};' not in text:
            text = java.add_import(text, name)
    return text


# Leaving out ---------------------------------------------------------------------------------------------------------

NATIVE = 'native Botania and Ars Nouveau recipes stay as the mods ship them'
NATIVE_BUILDERS = re.compile(r'\b(?:ElvenTrade|RuneRitual|Pedestal|Brew|Orechid|OrechidIgnem|Marimorphosis|PureDaisy|'
                             r'ManaInfusion|Imbuement|EnchantingApparatus)RecipeBuilder\.builder\(')
TRADES = "the portal machines run the pack's own elven trades, at their native ratios and mana, instead of bulk copies"
STARTER = None  # Made by StarterMagicRecipes or by magic_recipes.py: not an omission.
# Patterns of recipe names that are deliberately left out
SKIP = {
    'magic/MagicRecipesA.java': [
        (r'exp_obelisk|pulse_machine_maintenance_pedestal|.*_mana_hull|\w+_mana_generator|\w+_primitive_magic_energy|'
         r'alchemy_cauldron|village_trading_station|stopgap_measures|wreath', STARTER),
        (r'\w+_mana_assembler', 'use the Mana Beam Assembler or GregTech assemblers for these parts')],
    'magic/MagicRecipesB.java': [
        (r'add_mana_to_mana_tablet', 'charging a Mana Tablet with light makes mana from nothing')],
}
# Private methods that emit GregTech recipes. The others emit the mods' own recipe types.
HELPERS = {'ElfExchangeRecipe', 'InfusionManaPoolRecipe', 'InfusionPureDaisyRecipe', 'IndustrialAltarRecipe1',
           'IndustrialAltarRecipe2', 'IndustrialAltarRecipe3', 'PedestalSmashRecipe', 'MultiblockImbuementRecipe',
           'MultiblockImbuementRecipe2'}
RECIPE = re.compile(r'\b([A-Z_]+)_RECIPES\.recipeBuilder\(CoreRecipes\.id\("([^"]*)"|'
                    r'\baddShape\w+\([^"\n]*?(?:\bid|GtoceumCore\.id|addShaped\w*)\("([^"]*)"')


def recipe_statements(text, source, pattern):
    """The spans of the statements that add recipes with these names."""
    return [source.innermost(match.start()) for match in RECIPE.finditer(text)
            if re.fullmatch(pattern, name := match[2] if match[1] else match[3])
            or name.startswith('_') and re.fullmatch(pattern, 'x' + name)]


def omissions(file, curated):
    """{span: reason} of what a converted loader leaves out: recipes that magic_recipes.py has, given as (type, name),
    the mods' own recipe types and the deliberate omissions. The reason is None if the recipe is made elsewhere."""
    text = file.text
    source, found = Source(text), {}

    def leave_out(pattern, reason):
        found.update((source.innermost(match.start()), reason) for match in re.finditer(pattern, text))

    for pattern, reason in SKIP.get(file.source, ()):
        found |= dict.fromkeys(recipe_statements(text, source, pattern), reason)
    for match in RECIPE.finditer(text):
        if (match[1], match[2]) in curated:
            found[source.innermost(match.start())] = None
    if file.source == 'magic/MagicRecipesB.java':
        # The three non-wireless stopgap recipes are registered by StarterMagicRecipes.
        leave_out(r'(?s)VN\[value\].*?"_mana_(?:input|output|extract)_hatch"', STARTER)
    native = {name for name in re.findall(r'private static void (\w+)\(', text)} - HELPERS
    for name in sorted(native | {'ImbuementRecipe', 'EnchantingApparatusRecipe'}):
        leave_out(rf'(?<![\w.]){name}\(', NATIVE)
    # The Hero Medal trades start with a circuit, and the bulk copies of native trades with their name.
    leave_out(r'(?<![\w.])ElfExchangeRecipe\("', TRADES)
    leave_out(NATIVE_BUILDERS, NATIVE)
    leave_out(NATIVE_BUILDERS.pattern + r'"pulsecore"', STARTER)
    for variable in re.findall(r'\b\w+RecipeBuilder (\w+) = \w+RecipeBuilder\.builder\(', text):
        leave_out(rf'\b{variable}\.', None)
    leave_out(r'GTOValues\.MANAN\[i\]', STARTER)
    # A helper method goes away with its calls.
    return {span: None if text.startswith('private static', span[0]) else reason
            for span, reason in found.items() if span}


def check_mods(text):
    """Runs the loader only where every mod whose items it names is installed."""
    mods = sorted(set(re.findall(r'modItem\("([a-z_]+):', text)) - {'gtoceum_core', 'minecraft'})
    names = ', '.join(f'"{mod}"' for mod in mods)
    return sub(r'(public static void init\(\) \{\n)', rf'\1        if (!CoreRecipes.hasMods({names})) return;\n', text,
               count=1)


# Magic items in the ordinary loaders ---------------------------------------------------------------------------------

scattered = Rewrites()
# These recipes use Botania or Ars Nouveau items: each runs only where their mods are.
GUARDED = {
    'classified/Assembler.java': ['lens_housing'],
    'classified/BiochemicalExtraction.java': ['wilden_horn', 'wilden_spike', 'wilden_wing'],
    'classified/Canner.java': ['cacophonium_block', 'ender_air', 'vanilla_ink_sac3'],
    'classified/Extractor.java': ['xp_juice1e', 'xp_jueice'],
    'classified/Incubator.java': ['spider_eye'],
    'classified/Loom.java': ['magebloom_fiber'],
    'classified/NanitesIntegratedProcessingCenter.java': ['contaminable_runerock_nanites'],
    'classified/StellarForge.java': ['mana1', 'mana2', 'mana3', 'mana4'],
}


def guard(source, text):
    """Looks up the items of the GUARDED recipes by ID, once the recipes have core's IDs."""
    for name in GUARDED.get(source, ()):
        def convert(match):
            body = match[0].replace('ItemsRegistry.WILDEN_WING.asItem()', '"ars_nouveau:wilden_wing"')
            body = body.replace('\n                .category(GTORecipeCategories.STELLER_MANA_PRODUCING)', '')
            body = re.sub(r'\bRegistriesUtils\.getItem(?:Stack)?\(("(?:botania|ars_nouveau):\w+"(?:, \d+)?)\)', r'\1',
                          body)
            mods = sorted(set(re.findall(r'"(botania|ars_nouveau):', body)))
            body = re.sub(r'\.notConsumable\(("(?:botania|ars_nouveau):\w+"), (\d+)\)', r'.notConsumable('
                          r'new net.minecraft.world.item.ItemStack(CoreRecipes.modItem(\1), \2))', body)
            body = re.sub(r'(?<!modItem\()"(?:botania|ars_nouveau):\w+"', r'CoreRecipes.modItem(\g<0>)', body)
            return f'if (CoreRecipes.hasMods({", ".join(f'"{mod}"' for mod in mods)})) {body}'

        recipe = rf'(?s)\b[A-Z_]+_RECIPES\.recipeBuilder\(CoreRecipes\.id\("{name}"\)\).*?(?=\.save\()'
        text = sub(recipe, convert, text, count=1)
    return scattered.apply(source, text)


@scattered('classified/Macerator.java')
def macerator(text):
    return replace(text, {'Tags.STAR_STONE': 'net.minecraft.tags.ItemTags.create(CoreRecipes.id("star_stone"))'})


@scattered('processing/StoneDustProcess.java')
def stone_dust_process(text):
    return replace(text, {'.addData(STELLARM,':
                          '.addData(dev.gtoceum.core.common.machine.mana.CelestialLight.STELLARM,'})


@scattered('classified/Greenhouse.java')
def greenhouse(text):
    # No Botania crop calls this helper, which was to grow them on mana.
    mana = r'(?s)if \(mod\.equals\("botania"\)\) \{.*?\} else \{\s*(builder\.EUt\(\d+\);)\s*\}'
    return sub(mana, r'\1', text, count=2)


@scattered('generated/DyeRecipes.java')
def dye_recipes(text):
    petals = 'EXTRACTOR_RECIPES.recipeBuilder(CoreRecipes.id(dye + "_petals"))'
    return replace(text, {
        petals: f'if (CoreRecipes.hasMods("botania")) {petals}',
        '.inputItemTags(RLUtils.bot("petals/" + dye))': '.inputItems(net.minecraft.tags.ItemTags.create('
            'net.minecraft.resources.Identifier.fromNamespaceAndPath(CoreRecipes.BOTANIA, "petals/" + dye)))',
        '.outputItems("minecraft:" + dye + "_dye")':
            '.outputItems(CoreRecipes.modItem("minecraft:" + dye + "_dye"))'})


@scattered('classified/Greenhouse.java', 'generated/WoodRecipes.java')
def plants(text):
    return replace(text, {'add("ars_nouveau", ':
                          'if (CoreRecipes.hasMods("ars_nouveau")) add(CoreRecipes.ARS_NOUVEAU, '})


@scattered('generated/WoodRecipes.java')
def archwood(text):
    def convert(match):
        body = re.sub(r'\bBlockRegistry\.(\w+)\.asItem\(\)', lambda m: holder_item('BlockRegistry', m[1]), match[0])
        body = body.replace('Builder("ars_nouveau", ', 'Builder(CoreRecipes.ARS_NOUVEAU, ')
        body = sub(r'\.logTag\(.*\)\n', '.logTag(TagUtil.createItemTag("logs/archwood"))\n', body, count=1)
        return 'if (CoreRecipes.hasMods("ars_nouveau")) ' + body

    entry = r'(?s)entries\.add\(new WoodTypeEntry\.Builder\("ars_nouveau", "archwood"\).*?\.build\(\)\);'
    return sub(entry, convert, text, count=1)
