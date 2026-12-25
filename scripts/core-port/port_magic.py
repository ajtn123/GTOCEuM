"""Adapts GTOCore's broad magic loaders (data/recipe/magic/) for port_recipes.py.

The Botania, Extra Botany, Mythic Botany and Ars Nouveau classes the loaders name are not on a standalone core's
classpath, so their items are looked up by ID once the mods are known to be present. A missing ID fails the reload.
"""
# SPDX-License-Identifier: MIT
import re

from java_source import argument, split_args
from java_structure import Source

# MagicRecipesC only holds the archwood distillation, which the curated Mana Crystal loader emits.
SOURCES = ['magic/MagicRecipesA.java', 'magic/MagicRecipesB.java', 'magic/BotaniaRecipes.java',
           'magic/ArsNouveauRecipes.java', 'classified/ManaSimulator.java']

# Item and block holder classes: namespace, and the fields whose ID is not the field name in snake case.
HOLDERS = {
    'BotaniaItems': ('botania', dict(
        blazeQuartz='quartz_blaze', darkQuartz='quartz_dark', elementium='elementium_ingot', elfQuartz='quartz_elven',
        grassHorn='horn_grass', lavenderQuartz='quartz_lavender', manaQuartz='quartz_mana', manaSteel='manasteel_ingot',
        mycelSeeds='mycelium_seeds', redQuartz='quartz_red', sunnyQuartz='quartz_sunny', terrasteel='terrasteel_ingot')),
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
}
# IDs whose item has another home in the pack. Apotheosis renamed its rarity materials.
IDS = {
    'apotheosis:uncommon_material': 'apotheosis:timeworn_fabric', 'apotheosis:epic_material': 'apotheosis:arcane_sands',
    'apotheosis:mythic_material': 'apotheosis:godforged_pearl', 'apotheosis:infused_breath': 'apothic_enchanting:infused_breath',
    'apotheosis:ender_library': 'apothic_enchanting:ender_library', 'torchmaster:frozen_pearl': 'gtoceum_core:frozen_pearl',
}
# Affixes and enchantments that the mods have renamed or moved
ESSENCES = {
    'apotheosis:sword/special/thunderstruck': 'apotheosis:melee/thunderstruck',
    'apotheosis:berserkers_fury': 'apothic_enchanting:berserkers_fury',
    'apotheosis:exploitation': 'apothic_enchanting:worker_exploitation',
    'apotheosis:life_mending': 'apothic_enchanting:life_mending', 'apotheosis:tempting': 'apothic_enchanting:tempting',
}
NATIVE = 'native Botania and Ars Nouveau recipes stay as the mods ship them'
NATIVE_BUILDERS = re.compile(r'\b(?:ElvenTrade|RuneRitual|Pedestal|Brew|Orechid|OrechidIgnem|Marimorphosis|PureDaisy|'
                             r'ManaInfusion|Imbuement|EnchantingApparatus)RecipeBuilder\.builder\(')
TRADES = "the portal machines run the pack's own elven trades, at their native ratios and mana, instead of bulk copies"
COMPACT = 'the compact controller keeps its starter recipe'
STARTER = None  # Made by StarterMagicRecipes or a curated loader: not an omission.
# Recipe names, or patterns of names, deliberately left out
SKIP = {
    'magic/MagicRecipesA.java': [
        (r'exp_obelisk', STARTER),
        (r'pulse_machine_maintenance_pedestal', STARTER),
        (r'.*_mana_hull', STARTER), (r'\w+_mana_generator', STARTER), (r'\w+_primitive_magic_energy', STARTER),
        (r'alchemy_cauldron', STARTER), (r'village_trading_station', STARTER),
        (r'stopgap_measures', STARTER), (r'wreath', STARTER),
        (r'\w+_mana_assembler', "use the Mana Beam Assembler or GregTech assemblers for these parts"),
    ],
    'magic/MagicRecipesB.java': [(r'add_mana_to_mana_tablet', 'charging a Mana Tablet with light makes mana from nothing')],
    'magic/BotaniaRecipes.java': [],
    'magic/ArsNouveauRecipes.java': [],
    'classified/ManaSimulator.java': [],
}
HELPERS = {  # Private methods that emit GregTech recipes; the others emit the mods' own recipe types.
    'ElfExchangeRecipe', 'InfusionManaPoolRecipe', 'InfusionPureDaisyRecipe', 'IndustrialAltarRecipe1',
    'IndustrialAltarRecipe2', 'IndustrialAltarRecipe3', 'PedestalSmashRecipe', 'MultiblockImbuementRecipe',
    'MultiblockImbuementRecipe2'}
MANA_TYPES = {'ALCHEMY_CAULDRON', 'MANA_INFUSER', 'MANA_CONDENSER', 'INFUSER_CORE', 'INDUSTRIAL_ALTAR', 'RUNE_ENGRAVING',
              'PURE_DAISY', 'MANA_POOL', 'PETAL_APOTHECARY', 'RUNIC_ALTAR', 'TERRA_PLATE', 'PEDESTAL', 'ELVEN_PORTAL',
              'IMBUEMENT_CHAMBER', 'ENCHANTING_APPARATUS', 'MANA_GARDEN'}


def snake(field):
    if field.isupper() or '_' in field:
        return field.lower()
    return re.sub(r'(?<!^)([A-Z])', r'_\1', field).lower()


def item(value):
    """The Java for the item of an ID expression."""
    if (m := re.fullmatch(r'"([a-z_]+:[a-z_0-9/]+)"', value)):
        key = IDS.get(m[1], m[1]).replace('mythicbotany:', 'masterfulbotany:').replace('gtocore:', 'gtoceum_core:')
        value = f'"{key}"'
    return f'CoreRecipes.modItem({value})'


def celestial(text):
    """The kinds of light a Celestial Condenser holds."""
    return re.sub(r'(?<![\w.])(SOLARIS|LUNARA|VOIDFLUX|STELLARM|ANY)\b(?=[,\s])', r'CelestialLight.\1', text)


def prepare(source, text):
    """The upstream loader's text with its mod items looked up by ID, before the general conversion."""
    text = text.replace('import static vazkii.botania.common.block.BotaniaBlocks.motifDaybloom;\n', '')
    for holder, (namespace, exceptions) in HOLDERS.items():
        text = re.sub(rf'^import [\w.]+\.{holder};\n', '', text, flags=re.M)
        text = re.sub(rf'\b(?:vazkii\.botania\.common\.item\.)?{holder}\.(\w+)\b(?!\()', lambda m: item(
            f'"{namespace}:{exceptions.get(m[1], snake(m[1]))}"'), text)
    text = re.sub(r'(?<![\w.":])motifDaybloom\b', item('"botania:daybloom_motif"'), text)
    text = re.sub(r'\bvazkii\.botania\.common\.block\.MythicBotanyBlocks\.(\w+)', lambda m: item(
        f'"masterfulbotany:{snake(m[1])}"'), text)
    text = re.sub(r'(modItem\("[^"]+"\))\.get\(\)', r'\1', text.replace('Items.GRASS,', 'Items.SHORT_GRASS,')
                  .replace('Blocks.GRASS,', 'Blocks.SHORT_GRASS,').replace('Blocks.GRASS)', 'Blocks.SHORT_GRASS)'))
    text = re.sub(r'\bCommonTags\.Items\.SEEDS\b|\bnet\.minecraftforge\.common\.Tags\.Items\.',
                  lambda m: 'net.neoforged.neoforge.common.Tags.Items.' + ('SEEDS' if 'SEEDS' in m[0] else ''), text)
    text = text.replace('neoforge.common.Tags.Items.GLASS)', 'neoforge.common.Tags.Items.GLASS_BLOCKS)')
    # A core without the mods still loads this class, so it must not look runes up while it does.
    text = re.sub(r'private static final List<Item> runeItems = (List\.of\(.*?\));', r'private static List<Item> runeItems() {\n'
                  r'        return \1;\n    }', text, count=1, flags=re.S)
    text = text.replace('runeItems.contains(', 'runeItems().contains(')
    text = text.replace('new FluidContainerIngredient(Lava.getFluid(1000))', 'new FluidContainerIngredient('
                        'net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient.of(Lava.getFluid(), 1000))')
    text = re.sub(r'\bTagUtils\.createItemTag\(("\w+:\w+")\)', r'net.minecraft.tags.ItemTags.create('
                  r'net.minecraft.resources.Identifier.parse(\1))', text)
    text = text.replace('ExtraBotanyTags.Items.HAMMERS', 'net.minecraft.tags.ItemTags.create('
                        'net.minecraft.resources.Identifier.parse("extrabotany:hammers"))')
    text = re.sub(r'new ItemStack\((GTOItems\.\w+|COLORFUL_MYSTICAL_FLOWER)(?=[,)])', r'new ItemStack(\1.asItem()', text)
    text = re.sub(r'\bManaMultiBlock\.', 'MagicMultiblocks.', text)
    text = re.sub(r'\bManaMachine\.(?=MANA_EXTRACT_HATCH|SUPER_MANA_TANK|CELESTIAL_CONDENSER|\w+_STATION\b)',
                  'MagicPorts.', text)
    text = celestial(text)
    # The essences are two items that keep their affix or enchantment as a component. "original" is a blank one.
    for tag, field in (('ENCHANTMENT_ESSENCE', 'ENCHANTMENT'), ('AFFIX_ESSENCE', 'AFFIX')):
        text = re.sub(rf'\bTags\.{tag}\b', f'EssenceItem.{field}.asItem()', text)
        text = text.replace(f'{tag}.get("original")', f'EssenceItem.{field}.asStack()')
        text = re.sub(rf'\b{tag}\.get\("([a-z_:/]+)"\)(?:, (\d+))?\)',
                      lambda m: f'EssenceItem.{field.lower()}("{ESSENCES.get(m[1], m[1])}", {m[2] or 1}))', text)
    text = text.replace('GTOItems.AFFIX_CANVAS,', 'EssenceItem.CANVAS.asItem(),')
    # The highest of GTOCore's gem rarities is a perfect gem.
    text = re.sub(r'\bgetGem\(5, ("[a-z:/_]+")\)', r'Reconstruction.gem(\1)', text)
    text = re.sub(r'\btoResonanceTag\(', 'ResonanceFlowerMachine.resonance(', text)
    text = text.replace('GTODimensions.ALFHEIM', 'ManaCondenserMachine.ALFHEIM')
    text = re.sub(r'QuestStacks\.damaged\(CoreRecipes\.modItem\("masterfulbotany:faded_nether_star"\), (\d+)\), (\d+)\)',
                  r'MagicStacks.fadedNetherStar(\1).copyWithCount(\2))', text)
    text = re.sub(r'^ +ItemStack manaTablet = .*\n +ItemNBTHelper\.setInt\(manaTablet, .*\n', '', text, flags=re.M)
    text = text.replace('Adventure.Items.MYTHIC_MATERIAL.get()', item('"apotheosis:mythic_material"'))
    text = re.sub(r'RegistriesUtils\.getItem\("(\w+)", "(\w+)"\)', r'RegistriesUtils.getItem("\1:\2")', text)
    # Lookups by ID, some of them built from a colour or wood name
    for opening, stack in (('RegistriesUtils.getItemStack(', True), ('RegistriesUtils.getItem(', False)):
        out, pos = [], 0
        while (i := text.find(opening, pos)) >= 0:
            inner = argument(text[i:], opening)
            args = split_args(inner)
            found = item(args[0])
            if stack:
                found = f'new ItemStack({", ".join([found] + args[1:])})'
            out.append(text[pos:i] + found)
            pos = i + len(opening) + len(inner) + 1
        text = ''.join(out) + text[pos:]
    text = re.sub(r'(\.(?:inputItems|outputItems|notConsumable)\()("[a-z_]+:[a-z_0-9/]+")', lambda m: m[1] + item(m[2]), text)
    if source == 'magic/BotaniaRecipes.java':
        # The curated Mana Condenser loader makes the End Remastered eyes.
        text, eyes = re.subn(r'^ +String\[\] EndremEyes = \{.*?\.save\(\);\n +\}\n', '', text, flags=re.M | re.S)
        # GregTech's lookup rejects a recipe whose inputs another recipe also has, so one without a catalyst takes a circuit.
        bare = 'if (customCatalyst != null) r.notConsumable(customCatalystItem);\n'
        if eyes != 1 or text.count(bare) != 1:
            raise ValueError('Review the End Remastered eyes and the Mana Pool helper')
        text = text.replace(bare, bare + '        else r.circuitMeta(1);\n')
        # Discounted fuel can pay for its own duplication in an Endoflame.
        if text.count('.MANAt(manat)') != 1:
            raise ValueError('Review the Mana Infuser fuel cost')
        text = text.replace('.MANAt(manat)',
                            '.MANAt(id.equals("coal_dupe") || id.equals("blaze_rod_dupe") ? Math.ceilDiv(mana, 20) : manat)')
    # The shared helpers count equal pedestal ingredients by identity. Items and tags are already unique.
    if source == 'magic/ArsNouveauRecipes.java':
        head, helpers = text[:text.index('    private static void ImbuementRecipe(')], \
            text[text.index('    private static void MultiblockImbuementRecipe('):]
        text = head + helpers
    if source in ('magic/ArsNouveauRecipes.java', 'magic/BotaniaRecipes.java'):
        text = re.sub(r'new Ingredient\[\]', 'new Object[]', text)
        text = re.sub(r'(?<!\w)Ingredient(\[\] \w+| \w+|>)', r'Object\1', text)
        text = re.sub(r'\bIngredient\.of\(', '(', text)
        # A key may be an item, a tag or an item stack.
        text = re.sub(r'\.notConsumable\(entry\.getKey\(\)\)', '.notConsumable(CoreRecipes.ingredient(entry.getKey()))', text)
        text = text.replace('.notConsumable(hammer)', '.notConsumable(CoreRecipes.ingredient(hammer))')
        text = re.sub(r'\.notConsumable\(entry\.getKey\(\), entry\.getIntValue\(\)\)',
                      '.notConsumable(new ItemStack(entry.getKey(), entry.getIntValue()))', text)
        text = text.replace('.builder(id);\n        if (!model)', '.recipeBuilder(CoreRecipes.id(id));\n        if (!model)', 1) \
            if 'IMBUEMENT_CHAMBER_RECIPES).builder(id)' in text else text
        text = text.replace('GTOMaterials.Aerialite, 144)', 'GTOMaterials.Aerialite.getFluid(144))')
        # A pool recipe for under 20 mana still costs 1 mana a tick.
        text = text.replace('.MANAt(mana / 20)', '.MANAt(Math.ceilDiv(mana, 20))')
    # A curated starter loader already made some multiblock batches. Keep those, and add the rest.
    for recipe_type in ('MANA_INFUSER', 'INDUSTRIAL_ALTAR', 'INFUSER_CORE'):
        path = recipe_type.lower()
        text = re.sub(rf'^( +)({recipe_type}_RECIPES\.builder\(id\))', rf'\1if (!CoreRecipes.wasAdded("{path}/" + id)) \2',
                      text, flags=re.M)
        text = re.sub(rf'var (build\d?) = {recipe_type}_RECIPES\.builder\((id(?: \+ "\w+")?)\);(.*?)^( +)\1\.save\(\);',
                      rf'var \1 = {recipe_type}_RECIPES.builder(\2);\3\4if (!CoreRecipes.wasAdded("{path}/" + \2)) \1.save();',
                      text, flags=re.M | re.S)
    # Preserve the EU alternatives alongside the mana-only flow recipes.
    def energy(match):
        original = match[0]
        if match[1] in MANA_TYPES:
            return original
        electric = original.replace('.MANAt(', '.EUt(')
        if match[1] == 'ASSEMBLER' and '.MANAt(' in original and '.EUt(' not in original:
            # Copy only jobs explicitly powered by mana in the reference. Four Gaia pylons
            # supply at most 2048 mana/t for the fixed 200 tick operation.
            rate = re.search(r'\.MANAt\((\d+)\)', original)
            duration = re.search(r'\.duration\((\d+)\)', original)
            if rate and duration and 0 < (total := int(rate[1]) * int(duration[1])) <= 2048 * 200:
                beam = original.replace('ASSEMBLER_RECIPES.', 'MANA_FLOW_ASSEMBLER_RECIPES.', 1)
                beam = beam.replace(rate[0], f'.addData("flow_cost", {total})').replace(duration[0], '.duration(200)')
                return electric + '\n            ' + beam
        return electric

    text = re.sub(r'\b([A-Z_]+)_RECIPES\.(?:recipeBuilder|builder)\((?:(?!\.save\(\)).)*?\.save\(\);', energy, text, flags=re.S)
    text = re.sub(r'\.temperature\((\d+)\)', r'.heat(\1)', text)
    # GTOCore tunes the cauldron at run time with these. The port gives a tuned recipe's full yield.
    text = re.sub(r' +\.addData\(GTORecipeDataKeys\.PARAM[123], [^\n]+\)\n', '', text)
    text = re.sub(r'\.chancedOutput\((.*\.getFluid\(.*\)), Chance\.of\((?:[1-9]|10)\)\)$', r'.outputFluids(\1)', text, flags=re.M)
    text = re.sub(r'(\.blastFurnaceTemp\(\d+\))', r'\1.addData(CoilMultiblockMachine.REQUIRE_COIL_HEAT, true)', text)
    text = text.replace('rune.toString()', 'CoreRecipes.modPath(rune)')
    text = text.replace(' SLOT_ENHANCER,', ' SLOT_ENHANCER.asItem(),').replace("'A', PHILOSOPHERS_STONE)", "'A', PHILOSOPHERS_STONE.asItem())")
    imports = ''.join(f'import {name};\n' for name in (
        'dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine',
        'dev.gtoceum.core.common.data.machines.MagicMultiblocks', 'dev.gtoceum.core.common.data.machines.MagicPorts',
        'dev.gtoceum.core.common.item.EssenceItem', 'dev.gtoceum.core.common.machine.mana.CelestialLight',
        'dev.gtoceum.core.common.machine.mana.ManaCondenserMachine',
        'dev.gtoceum.core.common.machine.mana.ResonanceFlowerMachine',
        'dev.gtoceum.core.integration.apotheosis.Reconstruction', 'dev.gtoceum.core.integration.magic.MagicStacks',
        'com.gtolib.utils.TagUtils')
        if re.search(r'\b' + name.rsplit('.', 1)[1] + r'\b', text) and f'.{name.rsplit(".", 1)[1]};' not in text)
    return re.sub(r'^(package [^;]+;\n)', lambda m: m[1] + '\n' + imports,
                  text, count=1, flags=re.M)


def spans(text, skip, curated):
    """(span, reason) of each recipe statement to leave out of a converted loader."""
    source, found = Source(text), []
    for m in re.finditer(r'\b([A-Z_]+)_RECIPES\.recipeBuilder\(CoreRecipes\.id\("([^"]*)"|'
                         r'\baddShape\w+\([^"\n]*?(?:\bid|GtoceumCore\.id|addShaped\w*)\("([^"]*)"', text):
        name = m[2] if m[1] else m[3]
        if m[1] and (m[1], name) in curated:
            found.append((source.innermost(m.start()), None))
            continue
        for pattern, why in skip:
            if re.fullmatch(pattern, name) or name.startswith('_') and re.fullmatch(pattern, 'x' + name):
                found.append((source.innermost(m.start()), why))
                break
    return found


def leave_out(ported, curated):
    """Remove curated duplicates, the mods' own recipe types and the deliberate omissions."""
    text = ported.text
    native = {name for name in re.findall(r'private static void (\w+)\(', text)} - HELPERS | {
        'ImbuementRecipe', 'EnchantingApparatusRecipe'}
    source = Source(text)
    hits = spans(text, SKIP[ported.source], curated)
    if ported.source == 'magic/MagicRecipesB.java':
        # The three non-wireless stopgap recipes are registered by StarterMagicRecipes.
        for match in re.finditer(r'VN\[value\].*?"_mana_(?:input|output|extract)_hatch"', text):
            hits.append((source.innermost(match.start()), STARTER))
    for name in native:
        hits += [(source.innermost(m.start()), NATIVE) for m in re.finditer(rf'(?<![\w.]){name}\(', text)]
    # The Hero Medal trades start with a circuit, and the bulk copies of native trades with their name.
    hits += [(source.innermost(m.start()), TRADES) for m in re.finditer(r'(?<![\w.])ElfExchangeRecipe\("', text)]
    hits += [(source.innermost(m.start()), STARTER if 'builder("pulsecore")' in text[m.start():m.start()+100]
              else NATIVE) for m in NATIVE_BUILDERS.finditer(text)]
    for built in re.finditer(r'\b\w+RecipeBuilder (\w+) = \w+RecipeBuilder\.builder\(', text):
        hits += [(source.innermost(m.start()), None) for m in re.finditer(rf'\b{built[1]}\.', text)]
    hits += [(source.innermost(m.start()), STARTER) for m in re.finditer(r'GTOValues\.MANAN\[i\]', text)]
    unique = {}
    for span, why in hits:
        if span and not any(a <= span[0] and span[1] <= b and (a, b) != span for (a, b), _ in hits if (a, b) != span):
            unique[span] = why
    kept = len(ported.removed)
    ported.remove(list(unique), list(unique.values()))
    ported.removed = ported.removed[:kept] + [(why, what) for why, what in ported.removed[kept:]
                                              if why and not what.startswith('private static')]
    return ported


# Recipes in the ordinary loaders that use Botania or Ars Nouveau items: each runs only where their mods are.
SCATTERED = {
    'classified/Assembler.java': ('lens_housing',),
    'classified/BiochemicalExtraction.java': ('wilden_horn', 'wilden_spike', 'wilden_wing'),
    'classified/Canner.java': ('cacophonium_block', 'ender_air', 'vanilla_ink_sac3'),
    'classified/Extractor.java': ('xp_juice1e', 'xp_jueice'),
    'classified/Incubator.java': ('spider_eye',),
    'classified/Loom.java': ('magebloom_fiber',),
    'classified/StellarForge.java': ('mana1', 'mana2', 'mana3', 'mana4'),
}


def scattered(source, text):
    """Map the magic items in the ordinary loaders. Call it once recipes carry core IDs."""
    for name in SCATTERED.get(source, ()):
        starts = list(re.finditer(rf'\b[A-Z_]+_RECIPES\.recipeBuilder\(CoreRecipes\.id\("{name}"\)\)', text))
        if len(starts) != 1:
            raise ValueError(f'Review the magic recipe {name} in {source}')
        start, end = starts[0].start(), text.index('.save(', starts[0].start())
        body = text[start:end].replace('ItemsRegistry.WILDEN_WING.asItem()', '"ars_nouveau:wilden_wing"')
        body = body.replace('\n                .category(GTORecipeCategories.STELLER_MANA_PRODUCING)', '')
        body = re.sub(r'\bRegistriesUtils\.getItem(?:Stack)?\(("(?:botania|ars_nouveau):\w+"(?:, \d+)?)\)', r'\1', body)
        mods = sorted(set(re.findall(r'"(botania|ars_nouveau):', body)))
        body = re.sub(r'\.notConsumable\(("(?:botania|ars_nouveau):\w+"), (\d+)\)',
                      r'.notConsumable(new net.minecraft.world.item.ItemStack(CoreRecipes.modItem(\1), \2))', body)
        body = re.sub(r'(?<!modItem\()"(?:botania|ars_nouveau):\w+"', r'CoreRecipes.modItem(\g<0>)', body)
        condition = ' && '.join(f'CoreRecipes.hasMods("{mod}")' for mod in mods)
        text = text[:start] + f'if ({condition}) ' + body + text[end:]
    if source == 'classified/NanitesIntegratedProcessingCenter.java':
        start = text.index('NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.recipeBuilder(CoreRecipes.id("contaminable_runerock_nanites"))')
        end = text.index('.save(', start)
        body = re.sub(r'\bRegistriesUtils\.getItem\(("(?:botania|ars_nouveau):\w+")\)', r'CoreRecipes.modItem(\1)',
                      text[start:end])
        text = text[:start] + 'if (CoreRecipes.hasMods("ars_nouveau", "botania")) ' + body + text[end:]
    if source == 'classified/Macerator.java':
        text = text.replace('Tags.STAR_STONE', 'net.minecraft.tags.ItemTags.create(CoreRecipes.id("star_stone"))')
    if source == 'processing/StoneDustProcess.java':
        text = text.replace('.addData(STELLARM,', '.addData(dev.gtoceum.core.common.machine.mana.CelestialLight.STELLARM,')
    if source == 'classified/Greenhouse.java':
        # No Botania crop calls this helper, which was to grow them on mana.
        text, count = re.subn(r'if \(mod\.equals\("botania"\)\) \{.*?\} else \{\s*(builder\.EUt\(\d+\);)\s*\}', r'\1',
                              text, flags=re.S)
        if count != 2:
            raise ValueError('Review the Greenhouse crop helper')
    if source == 'generated/DyeRecipes.java':
        body = re.search(r'EXTRACTOR_RECIPES\.recipeBuilder\(CoreRecipes\.id\(dye \+ "_petals"\)\)', text)
        text = text[:body.start()] + 'if (CoreRecipes.hasMods("botania")) ' + text[body.start():]
        text = text.replace('.inputItemTags(RLUtils.bot("petals/" + dye))', '.inputItems(net.minecraft.tags.ItemTags.create('
                            'net.minecraft.resources.Identifier.fromNamespaceAndPath(CoreRecipes.BOTANIA, "petals/" + dye)))')
        text = text.replace('.outputItems("minecraft:" + dye + "_dye")', '.outputItems(CoreRecipes.modItem("minecraft:" + dye + "_dye"))')
    if source in ('classified/Greenhouse.java', 'generated/WoodRecipes.java'):
        text, count = re.subn(r'\badd\("ars_nouveau", ', 'if (CoreRecipes.hasMods("ars_nouveau")) add(CoreRecipes.ARS_NOUVEAU, ', text)
        if not count:
            raise ValueError(f'Review the Ars Nouveau plants in {source}')
    if source == 'generated/WoodRecipes.java':
        entry = re.search(r'entries\.add\(new WoodTypeEntry\.Builder\("ars_nouveau", "archwood"\).*?\.build\(\)\);', text, re.S)
        if not entry:
            raise ValueError('Review the archwood entry')
        namespace, exceptions = HOLDERS['BlockRegistry']
        body = re.sub(r'\bBlockRegistry\.(\w+)\.asItem\(\)', lambda m: item(
            f'"{namespace}:{exceptions.get(m[1], snake(m[1]))}"'), entry[0])
        body = body.replace('Builder("ars_nouveau", ', 'Builder(CoreRecipes.ARS_NOUVEAU, ')
        body, count = re.subn(r'\.logTag\(.*\)\n', '.logTag(TagUtil.createItemTag("logs/archwood"))\n', body)
        if count != 1:
            raise ValueError('Review the archwood log tag')
        text = text[:entry.start()] + 'if (CoreRecipes.hasMods("ars_nouveau")) ' + body + text[entry.end():]
        text = re.sub(r'^import [\w.]+\.BlockRegistry;\n', '', text, flags=re.M)
    return text


def guard(text):
    """Run the loader only where every mod whose items it names is installed."""
    mods = sorted({m for m in re.findall(r'modItem\("([a-z_]+):', text)} - {'gtoceum_core', 'minecraft'})
    condition = ', '.join(f'"{mod}"' for mod in mods)
    text, count = re.subn(r'(public static void init\(\) \{\n)', rf'\1        if (!CoreRecipes.hasMods({condition})) return;\n',
                          text, count=1)
    if count != 1:
        raise ValueError('Review the magic loader entry point')
    return text
