# SPDX-License-Identifier: MIT
"""Ports GTOCore's recipe loaders into core/src/main/java/dev/gtoceum/core/data/recipe/.

recipe_rewrites.py adapts the loaders, magic.py those of the magic mods first, and magic_recipes.py writes the recipes
that the first magic machines need. javac.py then compiles all of them and leaves out the statements that fail. They
wait for content that core has not ported yet: docs/generated/left-out-recipes.md lists them, and the next run brings
back what compiles by then.
"""
import re
from functools import cache

from port import chemical_equipment, chemical_specials, magic, magic_recipes, research
from port.chemistry import RETIRED_LOADERS, bind_fluids, bind_processes, tidy_process
from port.common import CORE_JAVA, GREGTECH_JAVA, GTO_JAVA, header
from port.java import Source, mask, tidy_imports
from port.javac import Classes, Omission, Ported, by_reason, compile_and_leave_out, compile_errors
from port.recipe_rewrites import MOD_NAME, PACK_MODS, convert, missing_mod
from workspace import ROOT, write_changed

LOADERS = GTO_JAVA / 'data/recipe'
OUT = CORE_JAVA / 'data/recipe'
REPORT = ROOT / 'docs/generated/left-out-recipes.md'

# GTOCore's own recipe loaders. Not ported: its copies of GregTech's loaders (gtm/, the other generated/ handlers, the
# ComponentRecipes of the low tiers and RecipeFilter), whose changes need a comparison with GregTech Modern 8 one by
# one, and the loaders in mod/, ae2/ and builder/.
EXTERNAL_LOADERS = RETIRED_LOADERS.union(magic.SOURCES, {'classified/FuelCellFuel.java'})
SOURCES = sorted([
    *(path.relative_to(LOADERS).as_posix() for folder in ('classified', 'processing', 'research')
      for path in (LOADERS / folder).glob('*.java')
      if f'{folder}/{path.name}' not in EXTERNAL_LOADERS and path.name not in {
          'LargeVoidMiner.java', 'GasCollector.java', 'LargeGasCollector.java', 'PlanetaryGasCollector.java'}),
    'generated/DyeRecipes.java', 'generated/ElementCopying.java', 'generated/GlassRecipe.java',
    'generated/RadiationHatchRecipes.java', 'generated/WoodRecipes.java',
    'misc/SpaceStationRecipes.java', 'misc/ComponentRecipes.java', 'FuelRecipe.java', 'GCYRecipes.java',
    'GTMTRecipe.java', 'HatchRecipe.java', 'MEHatchRecipes.java', 'MachineRecipe.java', 'MiscRecipe.java',
    'OpticalRecipe.java', 'OrganRecipes.java', 'Temporary.java'])
# The loaders that GTOCore's Data.commonInit runs, in its order, and the magic recipes. The later ones skip what the
# recipes before them have added.
ENTRY_POINTS = [
    'OpticalRecipe', 'research.ResearchRecipes', 'misc.ComponentRecipes', 'GTMTRecipe', 'GCYRecipes', 'MachineRecipe',
    'MiscRecipe', 'misc.SpaceStationRecipes', 'OrganRecipes', 'FuelRecipe', 'processing.BrineRecipes',
    'processing.MembraneMaterialRecipes', 'processing.NaquadahProcess', 'processing.PlatGroupMetals',
    'processing.CompositeMaterialsProcessing', 'generated.ElementCopying', 'processing.StoneDustProcess',
    'processing.Lanthanidetreatment', 'processing.NewResearchSystem', 'generated.RadiationHatchRecipes',
    'generated.PetrochemRecipes', 'generated.GlassRecipe', 'generated.DyeRecipes', 'generated.WoodRecipes',
    'classified.$ClassifiedRecipe', 'Temporary',
    *(source.removesuffix('.java').replace('/', '.') for source in magic_recipes.LOADERS),
    'magic.BotaniaRecipes', 'magic.ArsNouveauRecipes', 'magic.MagicRecipesA', 'magic.MagicRecipesB']
# Recipes replaced by hand or retired from the pack.
EXCLUDED_RECIPES = {
    # The drinks in TradeRecipes use plain golden apples, regular apple cider and Mineralogy's lunar cheese.
    'processing/ColaRecipes.java': ['malic_acid_dust', 'malic_acid_d4ust', 'gto_exclusive_cola_lactic_acid',
                                    'gto_overseer_coke_'],
    'classified/AssemblyLineA.java': ['virtual_coin_miner'],
    # StarterMagicRecipes only adds these with Botania.
    'classified/Polarizer.java': ['magnetized_mana_cookie'],
    'classified/Scanner.java': ['nether_reactor_core'],
    'classified/Vanilla.java': ['mana_beam_assembler', 'infinite_water_hatch', 'void_transporter',
                                'ancient_reactor_core'],
    # These clean the air of GTOCore's void and flat worlds, which the pack leaves out.
    'MiscRecipe.java': ['void_scrubber', 'flat_scrubber'],
    'GTMTRecipe.java': ['infinite_resource_provider'],
}
CHANGES = [
    "Moved from com.gtocore to dev.gtoceum.core. Imports point to NeoForge 26.1, GregTech Modern 8 and GTOCEuM Core. "
    "Core's RegistriesUtils, TagUtils and RLUtils stand in for GTOLib's.",
    "Recipes start from GregTech Modern 8's recipe types under gtoceum_core IDs and are saved to GregTech's recipe "
    'output. Chances keep their base chance: GregTech Modern 8 has no per-tier chance boost.']


def class_name(source):
    return 'dev.gtoceum.core.data.recipe.' + source.removesuffix('.java').replace('/', '.')


# Leaving out ---------------------------------------------------------------------------------------------------------

BUILDER_USE = re.compile(r'(?:if\s*\([^;{]*?\)\s*)?\{?\s*([a-z]\w*)\.(\w+)\(')


@cache
def builder_methods():
    """GregTech's recipe builder methods, and those of GTOLib's."""
    text = (GREGTECH_JAVA / 'data/recipe/builder/GTRecipeBuilder.java').read_text()
    return {*re.findall(r'(?m)^    public [^=;(]*?\b(\w+)\(', text), 'save', 'MANAt', 'catalyst', 'temperature',
            'researchStation', 'researchNode', 'halfReaction', 'chancedFluidOutput'}


def omission(statement, reason):
    names = re.findall(r'CoreRecipes\.id\(("[^"]*"[^()]*)\)', statement) or \
        re.findall(r'\baddShape\w+\([^\n]*?\bid\(("[^"]*"|[^()]*"[^"]*")\)', statement)
    if names:
        # The copy for the Mana Beam Assembler belongs to the assembler recipe before it.
        kind = 'copy' if statement.startswith('MANA_FLOW_ASSEMBLER_RECIPES.') else 'recipe'
        return Omission(reason, 'recipe ' + ', '.join(name.replace('"', '') for name in names), kind)
    text = re.sub(r'\s+', ' ', statement).strip()
    brace = re.sub(r'\s+', ' ', mask(statement)).strip().find('{')
    return Omission(reason, (text[:brace] + '{...}' if brace >= 0 else text)[:100], 'other')


def whole_recipe(source, position):
    """The spans to leave out for a position: its statement, or if that adds to a recipe builder in a variable, every
    statement with the variable in the block that declares it. So no recipe is saved without a part of it."""
    chain = source.chain(position)
    if not chain:
        return []
    span = chain[-1][0]
    use = BUILDER_USE.match(source.masked, *span)
    if not use or use[2] not in builder_methods():
        return [span]
    declaration = re.compile(rf'\b(?:var|GTRecipeBuilder|RecipeBuilder)\s+{use[1]}\s*=')
    for _, block in reversed(chain):
        siblings = source.statements(*block)
        if any(declaration.search(source.masked, *sibling) for sibling in siblings):
            return [sibling for sibling in siblings if re.search(rf'\b{use[1]}\b', source.masked[slice(*sibling)])]
    return [chain[-2][0] if len(chain) > 1 else span]


def blame(file, source, position, reason):
    return {span: omission(file.text[slice(*span)], reason) for span in whole_recipe(source, position)}


def leave_out_excluded(file):
    for name in EXCLUDED_RECIPES.get(file.source, ()):
        spans = magic.recipe_statements(file.text, Source(file.text), re.escape(name))
        if len(spans) != 1:
            raise ValueError(f'Review the recipe {name} of {file.source}, excluded from the port')
        file.edit({spans[0]: None})


def leave_out_mods(file):
    """Leaves out what needs a missing mod, or one whose recipes are not adapted, innermost statements first."""
    while True:
        source, edits = Source(file.text), {}
        for match in MOD_NAME.finditer(file.text):
            span = source.innermost(match.start())
            if span and (mod := missing_mod(file.text[slice(*span)])):
                state = 'integration deferred' if mod in PACK_MODS else 'not in the pack'
                edits |= blame(file, source, match.start(), f'mod {mod}, {state}')
        if not edits:
            return
        file.edit(edits)


# Generated files -----------------------------------------------------------------------------------------------------

def data_keys():
    """GTOCore's recipe data keys, as the names that GregTech Modern 8's recipe data uses."""
    source = 'common/data/GTORecipeDataKeys.java'
    text = (GTO_JAVA / source).read_text()
    keys = re.findall(r'public static final DataComponentKey<(\w+)> (\w+) = register\("(\w+)"', text)
    tiers = re.findall(r'public static final TierDataKey (\w+) = registerTier\((?:GTOValues|BlockMap)\.(\w+)\)', text)
    lines = [f'/** {kind} */\n    public static final String {field} = "{name}";' for kind, field, name in keys]
    lines.append('public static final String[] PARAM = { PARAM1, PARAM2, PARAM3 };')
    lines += [f'public static final String {field} = "{name.lower()}";' for field, name in tiers]
    write_changed(CORE_JAVA / source, header(source, 'port-recipes', [
        'Moved from com.gtocore to dev.gtoceum.core.',
        "GregTech Modern 8 keeps recipe data in a compound tag, so the keys are its string keys. The comment on each "
        "key names the type GTOCore's typed key held.",
        "The tier keys take their names from GTOLib's GTOValues, which is not available: each is its field name in "
        "lower case, as BlockMap's hermetic_casing is.",
        'The half and paired reaction extensions are left out with the half reaction recipe types.']) + f'''\
package dev.gtoceum.core.common.data;

public final class GTORecipeDataKeys {{

    private GTORecipeDataKeys() {{}}

    {'\n    '.join(lines)}
}}
''')


def loader():
    names = [class_name(entry.replace('.', '/')) for entry in ENTRY_POINTS]
    text = header('data/Data.java', 'port-recipes', [
        "Only commonInit's calls of the recipe loaders that core has ported, in GTOCore's order, and of the magic "
        "recipes. GregTech's own loaders run in GregTech Modern 8, before addons add theirs."]) + f'''\
package dev.gtoceum.core.data.recipe;

{'\n'.join(f'import {name};' for name, entry in zip(names, ENTRY_POINTS) if '.' in entry)}

public final class CoreRecipeLoader {{

    private CoreRecipeLoader() {{}}

    public static void init() {{
{'\n'.join(f'        {name.rpartition('.')[2]}.init();' for name in names)}
    }}
}}
'''
    return bind_processes(text, classified=False)


def finish(file):
    """The final text of a converted loader, with its license header."""
    changes = list(CHANGES)
    if file.source in chemical_specials.SOURCES:
        changes.append('Declare special chemistry through GregTech Chemistry after resolving installed ingredients.')
    if file.source == 'MachineRecipe.java':
        changes.append('Delegate the ULV Chemical Reactor crafts to GregTech Chemistry.')
    if file.source in chemical_equipment.COMPONENTS or file.source == 'classified/Vanilla.java':
        changes.append('Build chemical controllers from components and keep the earlier research requirements.')
    if file.source == 'classified/Vanilla.java':
        changes.append('Register the HV cleaning hatch before upgrades inherit its recycling materials.')
    if file.source == 'MiscRecipe.java':
        changes.append('GregTech Chemistry supplies the carbonate, lime and formic acid routes.')
    if file.source == 'magic/ArsNouveauRecipes.java':
        changes.append('Count pedestal ingredients by identity in first appearance order across reloads.')
    if what := file.left_out({'recipe': 'recipe', 'other': 'other statement'}):
        changes.append(f'Left out until what they use is ported: {what}. docs/generated/left-out-recipes.md lists '
                       'them.')
    text = tidy_process(file.source, file.text)
    return header(f'data/recipe/{file.source}', 'port-recipes', changes) + tidy_imports(text)


def report(omissions):
    recipes = sum(omission.kind == 'recipe' for _, omission in omissions)
    lines = [
        '# GTOCore recipes left out', '',
        'Generated by `.\\dev.ps1 port-recipes`. The ported recipe loaders leave out the statements below until core '
        'has what they use. The next run brings back what compiles by then.', '',
        "The recipes that the first magic machines need come from GTOCore's `ArsNouveauRecipes`, `BotaniaRecipes`, "
        '`MagicRecipesA`, `MagicRecipesB` and `MagicRecipesC`. The converter writes them to files of their own in '
        "`data/recipe/magic/`, and the ported loaders do not repeat them. A datapack recipe makes Heretical Mechanical "
        'Casings, because only JSON can name enchanted books.', '',
        f'{recipes} recipes and {len(omissions) - recipes} other statements are left out, by what they are missing:',
        '']
    for reason, sources in by_reason(omissions):
        lines += [f'## {reason}', '', *(f'- `{source}`: ' + '; '.join(f'`{text}`' for text in descriptions)
                                        for source, descriptions in sources.items()), '']
    write_changed(REPORT, '\n'.join(lines))
    return recipes


# Conversion ----------------------------------------------------------------------------------------------------------

def converted(nodes):
    """(GTOCore's loaders, core's own ones) before the first compilation."""
    classes = Classes([class_name(source) for source in (*SOURCES, *magic.SOURCES, *magic_recipes.LOADERS)])

    def port_loader(source):
        return Ported(source, OUT / source, convert(source, classes, nodes))

    own = [Ported(source, OUT / source, bind_fluids(write())) for source, write in magic_recipes.LOADERS.items()]
    ported = [port_loader(source) for source in SOURCES]
    for file in ported:
        leave_out_excluded(file)
        leave_out_mods(file)
    known = {recipe for file in own
             for recipe in re.findall(r'\b([A-Z_]+)_RECIPES\.recipeBuilder\(CoreRecipes\.id\("(\w+)"\)', file.text)}
    for file in map(port_loader, magic.SOURCES):
        file.edit({span: reason and omission(file.text[slice(*span)], reason)
                   for span, reason in magic.omissions(file, known).items()})
        ported.append(file)
    own.append(Ported('CoreRecipeLoader.java', OUT / 'CoreRecipeLoader.java', loader()))
    return ported, own


def port():
    nodes = research.port()
    data_keys()
    ported, own = converted(nodes)
    compile_and_leave_out(ported + own, blame)
    if incomplete := [file.source for file in own if file.omissions]:
        raise ValueError(f'Required recipes do not compile: {", ".join(incomplete)}')
    omissions = []
    for file in ported:
        if file.source in magic.SOURCES:
            file.text = magic.check_mods(file.text)
        recipes = {omission.description for omission in file.omissions if omission.kind == 'recipe'}
        file.omissions = [omission._replace(kind='recipe') if omission.kind == 'copy' else omission
                          for omission in file.omissions
                          if omission.kind != 'copy' or omission.description not in recipes]
        file.text = finish(file)
        omissions += [(file.source, omission) for omission in file.omissions]
    # Ownership is decided on the complete installed statements. Missing dependencies must not
    # silently turn a reviewed declaration into an omission in the next compilation pass.
    # Some magic loaders are required in full and are kept in own, outside the omission pass.
    complete = ported + own
    if missing := chemical_specials.SOURCES.keys() - {file.source for file in complete}:
        raise ValueError(f'Missing special chemistry loaders: {sorted(missing)}')
    for file in complete:
        file.text = chemical_specials.declare(file.source, file.text)
    if errors := compile_errors(complete):
        file = next(iter(errors))
        position, message = errors[file][0]
        line = file.text.count('\n', 0, position) + 1
        raise ValueError(f'Final recipe compilation failed in {file.source}:{line}: {message}')
    files = {file.path: file.text for file in complete}
    for path in set(OUT.rglob('*.java')) - files.keys():
        path.unlink()
    for path, text in files.items():
        write_changed(path, text)
    magic_recipes.data_recipes()
    recipes = report(omissions)
    print(f'{len(files) - 1} files; {recipes} recipes and {len(omissions) - recipes} other statements left out')
