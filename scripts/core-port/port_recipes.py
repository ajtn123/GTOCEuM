"""Ports GTOCore's recipe loaders into GTOCEuM Core.

Usage: python port_recipes.py <GTOCore-Main checkout> <GTOCEuM core/ directory>
JAVA_HOME must point to JDK 25, and the workspace dependencies must be published (see docs/core-port.md).

Rewrites the GTOCore recipe sources listed in SOURCES into core/src/main/java/dev/gtoceum/core/data/recipe/:
- imports point to the classes on core's compile classpath, found by name when a class moved (Forge to NeoForge,
  ResourceLocation to Identifier, GTOCore to GTOCEuM Core), and GTOLib's helpers to the core's;
- recipes start from GregTech Modern 8's recipe types under gtoceum_core IDs and are saved to CoreRecipes.output();
- GTOLib's chances keep their base chance: GregTech Modern 8 has no per-tier chance boost.
Then it compiles the result with javac and removes the innermost statement at each error, round by round, until the
files compile. What it removes waits for content the core has not ported yet, such as machines, GTOLib features and
other mods' items; docs/core-port-recipes.md lists it. Rerunning after porting more brings those recipes back.

The output files keep GTOCore's license. CoreRecipeLoader runs the ported loaders in GTOCore's order.
"""
# SPDX-License-Identifier: MIT
import collections
import os
import pathlib
import re
import subprocess
import sys
import zipfile

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from java_source import Outputs, argument, split_args, write_changed  # noqa: E402
from java_structure import Source, mask  # noqa: E402
import port_magic  # noqa: E402
import port_research  # noqa: E402

from upstream import revision

REVISION = revision(sys.argv[1])
GTO_ROOT = pathlib.Path(sys.argv[1])
GTO = GTO_ROOT / 'src/main/java/com/gtocore'
CORE = pathlib.Path(sys.argv[2]).resolve()
CORE_JAVA = CORE / 'src/main/java'
OUT = CORE_JAVA / 'dev/gtoceum/core/data/recipe'
REPORT = CORE.parent / 'docs/core-port-recipes.md'
SCRIPT = pathlib.Path(__file__).parent

# GTOCore's own recipe loaders, under data/recipe/. Not yet: GTOCore's copies of GregTech's loaders (gtm/, the
# generated/ handlers, low tier ComponentRecipes and RecipeFilter), which need each change checked against GregTech
# Modern 8, and the broad loaders for other mods (magic/, mod/, ae2/, builder/).
ALTAR = 'magic/IndustrialAltarRecipes.java'
LEYLINE = 'magic/LeylineProcessingRecipes.java'
MANA_CRYSTAL = 'magic/ManaCrystalRecipes.java'
SOURCE_CATALYST = 'magic/SourceCatalystRecipes.java'
LEYLINE_CATALYST = 'magic/LeylineCatalystRecipes.java'
MANA_CONDENSER = 'magic/ManaCondenserRecipes.java'
ALCHEMY = 'magic/AlchemyRecipes.java'
LAURERIL = 'magic/LaurerilRecipes.java'  # Curated slice of three upstream magic loaders.
SOURCES = sorted(
    [p.relative_to(GTO / 'data/recipe').as_posix() for p in (GTO / 'data/recipe/classified').glob('*.java')
     if f'classified/{p.name}' not in port_magic.SOURCES]
    + [p.relative_to(GTO / 'data/recipe').as_posix() for p in (GTO / 'data/recipe/processing').glob('*.java')]
    + [p.relative_to(GTO / 'data/recipe').as_posix() for p in (GTO / 'data/recipe/research').glob('*.java')]
    + ['generated/DyeRecipes.java', 'generated/ElementCopying.java', 'generated/GlassRecipe.java',
       'generated/PetrochemRecipes.java', 'generated/RadiationHatchRecipes.java', 'generated/WoodRecipes.java',
       'misc/SpaceStationRecipes.java', 'misc/ComponentRecipes.java', 'FuelRecipe.java', 'GCYRecipes.java', 'GTMTRecipe.java', 'HatchRecipe.java',
       'MEHatchRecipes.java', 'MachineRecipe.java', 'MiscRecipe.java', 'OpticalRecipe.java', 'OrganRecipes.java',
       'Temporary.java'])
# The GTOCore loaders Data.commonInit runs, in its order, that are ported here
ENTRY_POINTS = ['OpticalRecipe', 'research.ResearchRecipes', 'misc.ComponentRecipes', 'GTMTRecipe', 'GCYRecipes', 'MachineRecipe', 'MiscRecipe',
                'misc.SpaceStationRecipes', 'OrganRecipes', 'FuelRecipe', 'processing.BrineRecipes',
                'processing.MembraneMaterialRecipes', 'processing.NaquadahProcess', 'processing.PlatGroupMetals',
                'processing.CompositeMaterialsProcessing', 'generated.ElementCopying', 'processing.StoneDustProcess',
                'processing.Lanthanidetreatment', 'processing.NewResearchSystem', 'generated.RadiationHatchRecipes',
                'generated.PetrochemRecipes', 'generated.GlassRecipe', 'generated.DyeRecipes', 'generated.WoodRecipes',
                'classified.$ClassifiedRecipe', 'Temporary', 'magic.LaurerilRecipes', 'magic.IndustrialAltarRecipes',
                'magic.LeylineProcessingRecipes', 'magic.ManaCrystalRecipes', 'magic.SourceCatalystRecipes', 'magic.LeylineCatalystRecipes', 'magic.ManaCondenserRecipes',
                'magic.AlchemyRecipes', 'magic.BotaniaRecipes', 'magic.ArsNouveauRecipes', 'magic.MagicRecipesA',
                'magic.MagicRecipesB']
# Keep unadapted references away from standalone core and distinguish optional pack mods in the report.
# Recipes that common/recipe/TradeRecipes writes by hand. The drinks use plain golden apples, regular apple cider and
# Far Orbits cheese, and the Virtual Coin Miner is defined in ArcadeMachines.
HAND_PORTED = {
    'processing/ColaRecipes.java': ['malic_acid_dust', 'malic_acid_d4ust', 'gto_exclusive_cola_lactic_acid',
                                    'gto_overseer_coke_'],
    'classified/AssemblyLineA.java': ['virtual_coin_miner'],
}
PACK_INTEGRATIONS = {'apotheosis', 'botania', 'ars_nouveau', 'ae2wtlib'}
GUARDED_MODS = {'ad_astra', 'ad_astra_rocketed', 'botania', 'mythicbotany', 'extrabotany', 'ars_nouveau',
               'farmersrespite', 'sophisticatedbackpacks', 'sophisticatedstorage', 'computercraft',
               'sfm', 'gtmthings', 'torchmaster', 'apotheosis', 'ae2wtlib', 'deeperdarker'}
GUARDED_RL = {'ad', 'bot', 'exbot', 'ars', 'fr', 'sp'}
# Classes that moved under another name
RENAMED = {'net.minecraft.resources.ResourceLocation': 'net.minecraft.resources.Identifier'}
CORE_PREFIXES = set(re.findall(r'public static (?:final )?\w+(?:<[^>]*>)? (\w+)\s*[=;]',
                                (CORE_JAVA / 'dev/gtoceum/core/api/data/tag/GTOTagPrefix.java')
                                .read_text(encoding='utf-8')))
GTOLIB = {
    'com.gtolib.GTOCore': 'dev.gtoceum.core.GtoceumCore',
    'com.gtolib.utils.RegistriesUtils': 'dev.gtoceum.core.utils.RegistriesUtils',
    'com.gtolib.utils.TagUtils': 'dev.gtoceum.core.utils.TagUtils',
    'com.gtolib.utils.RLUtils': 'dev.gtoceum.core.utils.RLUtils',
    'com.gtolib.api.recipe.RecipeBuilder': 'com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder',
    'com.gtolib.api.recipe.RecipeType': 'com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry',
}

HEADER = '''\
// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at {revision}:
// src/main/java/com/gtocore/data/recipe/{source}
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Generated by scripts/core-port/port_recipes.py. Moved from com.gtocore to dev.gtoceum.core. Imports point to
//   NeoForge 26.1, GregTech Modern 8 and GTOCEuM Core; the core's RegistriesUtils, TagUtils and RLUtils stand in
//   for GTOLib's.
// - Recipes start from GregTech Modern 8's recipe types under gtoceum_core IDs and are saved to GregTech's recipe
//   output. Chances keep their base chance: GregTech Modern 8 has no per-tier chance boost.
'''
LEFT_OUT = '''\
// - Left out until what they use is ported: {what}. docs/core-port-recipes.md lists them.
'''


# Class index -------------------------------------------------------------------------------------------------------

def classpath():
    out = subprocess.run([str(CORE / ('gradlew.bat' if os.name == 'nt' else 'gradlew')), '-q', '--init-script',
                          str(SCRIPT / 'classpath.init.gradle'), 'printCompileClasspath'],
                         cwd=CORE, stdout=subprocess.PIPE, text=True, check=True).stdout
    return [line[3:].strip() for line in out.splitlines() if line.startswith('CP ')]


def class_index(jars):
    """Every class name on the classpath and in core's sources, by simple name."""
    index = collections.defaultdict(set)
    for jar in jars:
        if not jar.endswith('.jar'):
            continue
        with zipfile.ZipFile(jar) as z:
            for name in z.namelist():
                # The optional adapter is not a source of automatic Ad Astra or GTOLib class replacements.
                if name.startswith('org/exodusstudio/stellaris/'):
                    continue
                if name.endswith('.class') and 'module-info' not in name and 'package-info' not in name:
                    fqn = name[:-6].replace('/', '.').replace('$', '.')
                    if not re.search(r'\.\d', fqn) and not name.startswith('META-INF'):
                        index[fqn.rsplit('.', 1)[1]].add(fqn)
    for path in CORE_JAVA.rglob('*.java'):
        fqn = path.relative_to(CORE_JAVA).with_suffix('').as_posix().replace('/', '.')
        index[fqn.rsplit('.', 1)[1]].add(fqn)
    for source in SOURCES + port_magic.SOURCES:
        fqn = target_class(source)
        index[fqn.rsplit('.', 1)[1]].add(fqn)
    return index


def target_class(source):
    return 'dev.gtoceum.core.data.recipe.' + source[:-5].replace('/', '.')


def resolve(fqn, index, known):
    """The class GTOCore's import of fqn means on core's classpath, or None."""
    if fqn in GTOLIB:
        return GTOLIB[fqn]
    fqn = RENAMED.get(fqn, fqn)
    if fqn.startswith('com.gtolib.') or fqn.startswith('java.') or fqn.startswith('javax.'):
        return fqn if fqn.startswith('java') else None
    if fqn.startswith('com.gtocore.'):
        fqn = 'dev.gtoceum.core.' + fqn[len('com.gtocore.'):]
        return fqn if fqn in known else None
    if fqn in known:
        return fqn
    candidates = index.get(fqn.rsplit('.', 1)[1], set())
    if fqn.split('.')[0] in ('net', 'com', 'org', 'it') and len(candidates) > 1:
        # A class that moved package: the candidate sharing most package names, if one does
        parts = set(fqn.split('.')[:-1])
        scored = sorted(((len(parts & set(c.split('.')[:-1])), c) for c in candidates), reverse=True)
        if scored[0][0] > scored[1][0] and scored[0][0] >= 2:
            return scored[0][1]
        return None
    return next(iter(candidates)) if len(candidates) == 1 else None


# Conversion --------------------------------------------------------------------------------------------------------

def port_imports(text, index, known):
    def line(m):
        static, name, wildcard = m.group(1), m.group(2), m.group(3)
        if static:
            cls, member = (name, '*') if wildcard else name.rsplit('.', 1)
            target = resolve(cls, index, known)
            return f'import static {target}.{member};' if target else ''
        if wildcard:
            package = name if not name.startswith('com.gtocore.') else 'dev.gtoceum.core.' + name[12:]
            return f'import {package}.*;' if any(k.startswith(package + '.') for k in known) else ''
        target = resolve(name, index, known)
        return f'import {target};' if target else ''

    return re.sub(r'^import (static )?([\w.$]+?)(\.\*)?;', line, text, flags=re.M)


def replace_calls(text, opening, convert):
    """Replaces each `opening(...)` call, whose argument text convert maps to the replacement."""
    out, pos = [], 0
    while (i := text.find(opening, pos)) >= 0:
        if opening[0].isalpha() and i > 0 and (text[i - 1].isalnum() or text[i - 1] in '_.'):
            out.append(text[pos:i + len(opening)])
            pos = i + len(opening)
            continue
        arg = argument(text[i:], opening)
        end = i + len(opening) + len(arg) + 1
        replacement, end = convert(arg, text, end)
        out.append(text[pos:i] + replacement)
        pos = end
    out.append(text[pos:])
    return ''.join(out)


def port_chances(text):
    def chance_of(arg, text, end):
        while (m := re.match(r'\s*\.(risePerOverclock|dropPerOverclock)\(', text[end:])):
            inner = argument(text[end:], m.group(0).lstrip())
            end += text[end:].index(m.group(0).lstrip()) + len(m.group(0).lstrip()) + len(inner) + 1
        return arg, end

    text = replace_calls(text, 'Chance.of(', chance_of)
    # The explicit one-step probabilities are already the combined base yields.
    text = re.sub(r'\s*\.chanceFunction\(ExpertFluidProcessing::oneStepChance\)', '', text)
    return replace_calls(text, 'new Chance(', lambda arg, text, end: (split_args(arg)[0], end))


def port_chanced_inputs(text):
    """GTOLib's chancedInput(prefix, material, chance): GregTech Modern 8 has no such overload, so the chance is set
    around a plain input, as its own chancedInput does."""
    def chanced(arg, text, end):
        args = split_args(arg)
        if len(args) != 3:
            return f'.chancedInput({arg})', end
        return (f'.chance({args[2].strip()}).inputItems({args[0].strip()}, {args[1].strip()})'
                f'.chance(ChanceLogic.getMaxChancedValue())'), end

    ported = replace_calls(text, '.chancedInput(', chanced)
    if ported != text:
        ported = add_import(ported, 'com.gregtechceu.gtceu.api.recipe.chance.logic.ChanceLogic')
    return ported


def port_recipe_ids(text):
    text = re.sub(r'\b([A-Z][A-Z_0-9]*)\.builder\(', r'\1.recipeBuilder(', text)

    def recipe_id(arg, text, end):
        return f'.recipeBuilder(CoreRecipes.id({arg}))', end

    return replace_calls(text, '.recipeBuilder(', recipe_id)


def add_import(text, fqn, static=False):
    line = f'import {"static " if static else ""}{fqn};'
    if line in text:
        return text
    return re.sub(r'^(package [^;]+;\n)', lambda m: m.group(1) + '\n' + line + '\n', text, count=1, flags=re.M)


def port_crafting(text):
    """GregTech Modern 8's crafting helpers take the recipe output first. A name given as a string gets the core's
    namespace, as GTOCore's did; GregTech's helpers would put it under gtceu."""
    out, pos = [], 0
    for m in re.finditer(r'\bVanillaRecipeHelper\.(\w+)\(', text):
        if m.start() < pos:
            continue
        args = split_args(argument(text[m.start():], m.group(0)))
        end = m.end() + len(argument(text[m.start():], m.group(0))) + 1
        i = 0
        while i < len(args) and args[i] in ('true', 'false'):
            i += 1
        if i < len(args) and args[i].startswith('"'):
            args[i] = f'GtoceumCore.id({args[i]})'
        # The native tag overload emits smelting, which collides with the wrought iron furnace recipe.
        if m.group(1) == 'addBlastingRecipe' and len(args) == 4 and 'hot_iron_ingot' in args[0]:
            out.append(text[pos:m.start()] + 'com.gregtechceu.gtceu.data.recipe.builder.SimpleCookingRecipeBuilder'
                       + f'.blasting({args[0]}).input({args[1]}).output({args[2]}).cookingTime(100).save(CoreRecipes.output())')
            pos = end
            continue
        out.append(text[pos:m.start()] + f'VanillaRecipeHelper.{m.group(1)}(CoreRecipes.output(), ' + ', '.join(args)
                   + ')')
        pos = end
    out.append(text[pos:])
    text = ''.join(out)
    if 'GtoceumCore.id(' in text:
        text = add_import(text, 'dev.gtoceum.core.GtoceumCore')
    return text


def port_tag_prefixes(text):
    """GTOCore's GTOTagPrefix extended GregTech's TagPrefix, so GregTech's prefixes were reachable through it."""
    def prefix(m):
        return m.group(0) if m.group(1) in CORE_PREFIXES else f'TagPrefix.{m.group(1)}'

    text = re.sub(r'\bGTOTagPrefix\.(\w+)\b(?!\()', prefix, text)
    if 'TagPrefix.' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.api.data.tag.TagPrefix')
    if 'import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.*;' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.api.data.tag.TagPrefix.*', static=True)
    return text


def component_recipes(text):
    """Keep specialized and bulk routes. GregTech supplies ordinary LV through IV assembler recipes."""
    text = add_import(text, 'dev.gtoceum.core.api.space.OrbitalComputing')
    for series in ('NICH', 'GWCA'):
        text = text.replace(f'ExResearchMachines.{series}_COMPUTING_COMPONENTS',
                            f'OrbitalComputing.{series}.processor()')
    start = text.index('    private static void assembler(')
    end = text.index('    private static void assembly_line(')
    bulk = re.sub(r'^        ASSEMBLER_RECIPES\.recipeBuilder\(.*?\.save\(\);\s*\n',
                  '', text[start:end], flags=re.S | re.M)
    text = text[:start] + bulk + text[end:]
    text = add_import(text, 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry')
    text = add_import(text, 'dev.gtoceum.core.api.research.ResearchNode')
    text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.ResearchCondition')
    text = text.replace('Material... material', 'MaterialRegistryEntry... material')
    text = text.replace('VN[tier].toLowerCase()', 'VNL[tier]')
    text = text.replace('CraftingComponents.FLUID_REGULATOR.get(tier)', 'FLUID_REGULATORS[tier]')
    text = text.replace('CraftingComponents.INTEGRATED_CONTROL_CORE.get(tier)',
                        'RegistriesUtils.getItem("gtoceum_core:" + VNL[tier] + "_integrated_control_core")')
    entries = {'MOTOR': 'ELECTRIC_MOTORS', 'CONVEYOR': 'CONVEYOR_MODULES', 'PUMP': 'ELECTRIC_PUMPS',
               'PISTON': 'ELECTRIC_PISTONS', 'ROBOT_ARM': 'ROBOT_ARMS', 'EMITTER': 'EMITTERS',
               'SENSOR': 'SENSORS', 'FIELD_GENERATOR': 'FIELD_GENERATORS'}
    for name, field in entries.items():
        text = text.replace(f'(Item) {name}.get(tier)', f'{field}[tier].asItem()')
        # Match Modern's recipe paths so CoreRecipes removes only the counterparts we actually emit.
        path = 'arm' if name == 'ROBOT_ARM' else name.lower()
        text = text.replace(f'String.format("{path}_%s"', f'String.format("{field[:-1].lower()}_%s"')
    text = re.sub(r'if \(ComponentInAssemblyLines\[tier] != null\) (\w+)\.researchNode\(ComponentInAssemblyLines\[tier]\);',
                  r'\1.addCondition(new ResearchCondition(ResearchNode.component(tier)));', text)
    return re.sub(r'[ \t]+$', '', text, flags=re.M)


def fuel_cell(text):
    """Use this reload's generator EU values. Modern's jetpack table only records durations."""
    text = text.replace('        IonCombinations.init();\n', '')
    text = text.replace('FlowFuelCellGenerator.Wrapper.ELECTROLYTES_PER_MATERIAL_PER_MILLIBUCKET.reference2LongEntrySet().fastForEach(entry -> {',
                        'FlowFuelCellGenerator.electrolytes().forEach((material, density) -> {')
    text = text.replace('            var material = entry.getKey();\n            long density = entry.getLongValue();\n', '')
    text = text.replace('material.getName()', 'material.getId().getPath()')
    # The amount of electrolyte is calculated from the selected fuel and membrane at run time.
    for key in ('ENERGY_STORAGE', 'ENERGY_RELEASE'):
        text = text.replace(f'material.getFluid(GTOFluidStorageKey.{key}), 1000',
                            f'material.getFluid(GTOFluidStorageKey.{key}, 1)')
        text = re.sub(rf'material.getFluid\(GTOFluidStorageKey.{key}\), (190|200)',
                      rf'material.getFluid(GTOFluidStorageKey.{key}, \1)', text)
    start = text.index('        PowerlessJetpack.FUELS.forEach')
    end = text.index('            long scaledFuelEnergy =', start)
    text = text[:start] + '''        var seen = new java.util.HashSet<Fluid>();
        CoreRecipes.fuels().forEach(source -> {
            // A shared tag can list another mod's fluid before the one with a known composition.
            var cap = FluidRecipeCapability.CAP;
            var input = cap.of(source.getInputContents(cap).getFirst().content());
            var composition = input.ingredient().fluids().stream()
                    .map(holder -> FuelCellFuel.find(BuiltInRegistries.FLUID.getKey(holder.value()).toString()))
                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
            if (composition == null) return;
            var fluid = BuiltInRegistries.FLUID.getValue(Identifier.parse(composition.fluidId()));
            if (!seen.add(fluid)) return;
            long generatorEnergy = Math.multiplyExact(source.getOutputEUt().getTotalEU(), source.duration);
''' + text[end:]
    text = text.replace('/ fuel.amount();', '/ input.amount();').replace('(long) fuelEnergy, FUEL_ENERGY_MULTIPLIER', 'generatorEnergy, FUEL_ENERGY_MULTIPLIER')
    text = text.replace('reaction.ions(new IonAmount(Ions.PROTON, fuel.protons()), new IonAmount(Ions.CHLORIDE,',
                        'reaction.ions(new IonAmount(Ions.CHLORIDE,')
    text = text.replace('.inputFluids(fluid, fuel.amount())', '.inputFluids(new FluidStack(fluid, Math.toIntExact(fuel.amount())))')
    text = re.sub(r'Fluids\((\w+)\.getFluid\(\), ([^;]+)\);', r'Fluids(\1.getFluid(Math.toIntExact(\2)));', text)
    text = text.replace(', "ad_astra:cryo_fuel"', '')
    text = re.sub(r' +case "ad_astra:cryo_fuel" -> fuel.amount\(\);\n', '', text)
    text = re.sub(r'if \(fuel.fluidId\(\).equals\("ad_astra:cryo_fuel"\)\) \{.*?} else if', 'if', text, flags=re.S)
    text = text.replace('import appeng.api.stacks.AEFluidKey;', '').replace(
        'import com.gregtechceu.gtceu.common.item.armor.PowerlessJetpack;', '')
    text = add_import(text, 'net.minecraft.core.registries.BuiltInRegistries')
    text = add_import(text, 'net.minecraft.resources.Identifier')
    text = add_import(text, 'com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability')
    return add_import(text, 'net.neoforged.neoforge.fluids.FluidStack')


def space_recipes(source, text):
    """Bind each gas output to its real dimension and keep drone tier indices from GTO."""
    if source == 'classified/Vanilla.java':
        text = text.replace('VanillaRecipeHelper.addShapedRecipe(true, GTOCore.id("rocket_assembler"), MultiBlockG.ROCKET_ASSEMBLER.asItem(),',
                            'if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) '
                            'VanillaRecipeHelper.addShapedRecipe(GTOCore.id("rocket_assembler"), MultiBlockG.ROCKET_ASSEMBLER.asStack(),')
        text = text.replace('VanillaRecipeHelper.addShapedRecipe(true, GTOCore.id("astra_nasa_workbench"),',
                            'if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) '
                            'VanillaRecipeHelper.addShapedRecipe(GTOCore.id("stellaris_engineering_station"),')
        text = text.replace('RegistriesUtils.getItemStack("ad_astra:nasa_workbench")',
                            'RegistriesUtils.getItem("stellaris:engineering_station")')
    if source == 'classified/RocketAssembler.java':
        # Native rocket construction belongs to Stellaris. The orbital machinery still has an
        # upstream route before the first space elevator can provide its own assembly module.
        text = add_import(text, 'dev.gtoceum.core.api.space.SpaceInfrastructure')
        text = add_import(text, 'dev.gtoceum.core.api.space.SpaceTravel')
        text = text.replace('public static void init() {',
                            'public static void init() {\n        if (!net.neoforged.fml.ModList.get().isLoaded("stellaris")) return;')
        text = re.sub(r'\.inputItems\("ad_astra(?:_rocketed)?:tier_(\d+)_rocket"\)',
                      r'.inputItems(SpaceTravel.drive(\1))', text)
        text = text.replace('RegistriesUtils.getFluid("ad_astra:cryo_fuel")', 'SpaceTravel.fuelFluid(6)')
        text = re.sub(r'GTOTagPrefix\.(?=[a-z])', 'TagPrefix.', text)
        text = text.replace('GCYMMachines.MEGA_ALLOY_BLAST_SMELTER', 'GCYMMachines.BLAST_ALLOY_SMELTER')
        text = text.replace('GCYMMachines.MEGA_BLAST_FURNACE', 'GCYMMachines.ROTARY_HEARTH_FURNACE')
        parts = {
            'SPACE_STATION': 'CORE', 'LARGE_EXPANDABLE_SPACE_STATION_CORE_MODULE': 'LARGE_CORE',
            'SPACE_STATION_EXTENSION_MODULE': 'EXTENSION', 'SPACE_STATION_DOCKING_MODULE': 'DOCK',
            'SPACE_STATION_TRANSPARENT_DOCKING_MODULE': 'GLASS_DOCK',
            'SPACE_STATION_OBSERVATION_DECK_MODULE': 'OBSERVATORY',
            'SPACE_STATION_ENVIRONMENTAL_MAINTENANCE_MODULE': 'ENVIRONMENT',
            'SPACE_ELEVATOR_CONNECTOR_MODULE': 'CONNECTOR', 'SPACE_STATION_ENERGY_CONVERSION_MODULE': 'CONVERTER',
            'ORBITAL_SMELTING_FACILITY': 'SMELTER', 'ORBITAL_FINE_MATERIALS_FACTORY': 'FORGE',
            'ORBITAL_NANOPRECISION_PROCESSING_CHAMBER': 'NANO', 'SPACE_DRONE_DOCK': 'DRONES',
            'SPACE_BIO_RESEARCH_MODULE': 'BIO', 'PLANETARY_GAS_COLLECTOR': 'COLLECTOR', 'SPACE_3D_PRINTER': 'PRINTER'}
        text = re.sub(r'SpaceMultiblock\.(\w+)(?:\.asItem\(\))?',
                      lambda m: f'SpaceInfrastructure.{parts[m[1]]}.asItem()', text)
        text = text.replace('"yellow_stripes_block_777a"', '"space_station_energy_conversion_module"')
    if source == 'classified/AssemblyLineA.java':
        text = text.replace('MultiBlockB.ROAD_OF_HEAVEN', 'dev.gtoceum.core.api.space.ElevatorMachines.SUPER')
        text = text.replace('MultiBlockD.SPACE_ELEVATOR.asItem(), 64', 'dev.gtoceum.core.api.space.ElevatorMachines.ELEVATOR.asItem(), 64')
    if source == 'classified/AssemblerModule.java':
        for old, new in [('MultiBlockD.RESOURCE_COLLECTION_MODULE', 'RESOURCES'),
                         ('MultiBlockD.ASSEMBLER_MODULE', 'ASSEMBLER'),
                         ('MultiBlockH.MEGA_RESOURCE_MINING', 'MEGA_RESOURCES'),
                         ('MultiBlockH.MEGA_ASSEMBLER', 'MEGA_ASSEMBLER')]:
            text = text.replace(old, 'dev.gtoceum.core.api.space.ElevatorMachines.' + new)
    if source in ('classified/AssemblyLine.java', 'classified/AssemblyLineA.java'):
        # Use the installed AE2 crafting infrastructure for the matrix upgrades.
        text = text.replace('"expatternprovider:assembler_matrix_crafter"', 'appeng.core.definitions.AEBlocks.MOLECULAR_ASSEMBLER.block().asItem()')
        text = text.replace('"expatternprovider:assembler_matrix_speed"', 'appeng.core.definitions.AEItems.SPEED_CARD.asItem()')
        # Modern has no storage access hatch. The testing port is an AE2 storage provider.
        text = text.replace('GTAEMachines.ME_STORAGE_ACCESS_HATCH', 'AEBlocks.INTERFACE.asItem()')
        text = text.replace('GTOBlocks.T4_ME_STORAGE_CORE.asItem()', 'AEItems.CELL_COMPONENT_64K.asItem()')
        text = text.replace('GTOBlocks.T5_ME_STORAGE_CORE.asItem()', 'AEItems.CELL_COMPONENT_256K.asItem()')
        if 'MEHatchRecipes.registerIntelligentScanningProxy();' in text:
            source_text = (GTO / 'data/recipe/MEHatchRecipes.java').read_text(encoding='utf-8')
            proxy = re.search(r'void registerIntelligentScanningProxy\(\) \{\s*(.*?\.save\(\);)', source_text, re.S)[1]
            text = text.replace('MEHatchRecipes.registerIntelligentScanningProxy();', proxy)
            text = add_import(text, 'com.gregtechceu.gtceu.common.data.machines.GTAEMachines')
        text = add_import(text, 'dev.gtoceum.core.api.space.DysonMachines')
        text = text.replace('GeneratorMultiblock.DYSON_SPHERE_LAUNCH_SILO', 'DysonMachines.SILO')
        text = text.replace('GeneratorMultiblock.DYSON_SPHERE_RECEIVING_STATION', 'DysonMachines.RECEIVER')
        text = text.replace('MultiBlockD.ENGINEERED_DATA_MODULE', 'dev.gtoceum.core.api.space.ElevatorMachines.DATA')
        # GTO's custom MAX battery series is not available in Modern.
        return re.sub(r'("dyson_sphere_launch_silo".*?)GTOItems.EXTREMELY_MAX_BATTERY',
                      r'\1GTItems.ENERGY_CLUSTER', text, count=1, flags=re.S)
    if source in ('classified/MinerModule.java', 'classified/DrillingModule.java'):
        text = add_import(text, 'dev.gtoceum.core.common.data.GTOFluids')
        text = re.sub(r'^        SpaceResourceIndex\.add.*\n', '', text, flags=re.M)
        if source == 'classified/MinerModule.java':
            for name in ('GTOMaterials', 'GTOItems'):
                text = add_import(text, 'dev.gtoceum.core.common.data.' + name)
            text = add_import(text, 'com.gregtechceu.gtceu.common.data.GTMaterials')
            text = add_import(text, 'net.neoforged.neoforge.fluids.FluidStack')
            text = add_import(text, 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry')
            rocket = (GTO / 'api/data/RocketFuels.java').read_text(encoding='utf-8')
            fuels = re.search(r'FluidStack\[\]\[\] fuels = \{.*?\n    };', rocket, re.S)[0]
            text = text.replace('    private static final int[] baseTime',
                                '    private static final ' + fuels + '\n    private static final int[] baseTime')
            text = text.replace('RocketFuels.fuels', 'fuels').replace('RocketFuels.drones', 'DrillingModule.drones')
            text = text.replace('IntObjectHolder<Material>', 'ItemStack').replace('    @SafeVarargs\n', '')
            text = re.sub(r'        ItemStack\[\] blocks = new ItemStack\[oreHolders.*?minDroneTire, blocks\);',
                          '        buildMinerModule(id, circuit, minDroneTire, oreHolders);', text, flags=re.S)
            text = text.replace('ore(int count, Material mat)', 'ore(int count, MaterialRegistryEntry mat)')
            text = text.replace('new IntObjectHolder<>(count, mat)', 'ChemicalHelper.get(TagPrefix.ore, mat, count)')
        text = text.replace('private static final Item[] drones', 'static final Item[] drones')
        text = text.replace('ModFluids.CRYO_FUEL.get()', '(net.minecraft.world.level.material.Fluid) GTOFluids.CRYO_FUEL.getSource()')
        return text
    if source == 'classified/SpaceDebrisCollection.java':
        text = add_import(text, 'dev.gtoceum.core.api.space.SpaceBody.Galaxy')
        text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.GalaxyCondition')
        text = add_import(text, 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry')
        text = add_import(text, 'net.minecraft.world.item.ItemStack')
        # The two rechargeable shuttles have no port yet. The six drones occupy indices 2 through 7.
        text = re.sub(r' +GTOItems.SMALL_SHUTTLE_MK[12].asItem\(\),', '                    null,', text)
        text = text.replace('int i = 0; i < drones.length', 'int i = 2; i < drones.length')
        text = re.sub(r' +case 8 -> GTOItems.REALLY_MAX_BATTERY;\n', '', text)
        text = re.sub(r'        for \(CosmicPileOutput output : outputs\) \{\s*SpaceResourceIndex.addDebris.*?\n        }\n', '', text)
        text = text.replace('galaxy.getName().toLowerCase()', 'galaxy.name().toLowerCase(java.util.Locale.ROOT)')
        text = text.replace('output(Material material,', 'output(MaterialRegistryEntry material,')
        text = text.replace('builder.inputItems(Ingredient.of((TagKey<Item>) tag))',
                            'builder.inputItems((TagKey<Item>) tag, 1)')
        text = text.replace('builder.inputItems(Ingredient.of(item))', 'builder.inputItems(item.asItem())')
        text = text.replace('builder.chancedOutput(output.item.asItem(), output.baseMultiplier * (1 << i), '
                            'new Chance(output.chancePer100Milli, output.chanceBoostPer100Milli))',
                            'builder.chancedOutput(new ItemStack(output.item, output.baseMultiplier * (1 << i)), '
                            'output.chancePer100Milli)')
        return text
    if source not in ('classified/GasCollector.java', 'classified/PlanetaryGasCollector.java'):
        return text
    text = add_import(text, 'dev.gtoceum.core.api.space.SpaceBody')
    text = re.sub(r'    private static void index\(.*?\n    }\n', '', text, flags=re.S)
    text = re.sub(r'^        index\(.*\n', '', text, flags=re.M)
    text = text.replace('Dimension.OVERWORLD.getOrbit()', 'SpaceBody.EARTH.orbit()')
    text = re.sub(r'Dimension\.(\w+)\.getOrbit\(\)', r'SpaceBody.\1.orbit()', text)
    text = re.sub(r'GTODimensions\.(BARNARDA_C|IO|GANYMEDE|GLACIO)\b', r'SpaceBody.\1.surface()', text)

    def bind(match):
        recipe = match[0]
        body = re.search(r'\.dimension\(SpaceBody\.(\w+)\.', recipe)
        if not body:
            return recipe
        return f'        if (SpaceBody.{body[1]}.installed()) ' + recipe.lstrip()

    return re.sub(r'        (?:SPACE_)?GAS_COLLECTOR_RECIPES\..*?\.save\(\);', bind, text, flags=re.S)


def port_research_gates(text, ids):
    """Turn GTOCore's research nodes into recipe conditions."""
    # Keep unknown nodes unconverted so the compiler reports their recipes as omitted.
    def gate(match):
        key = ids.get(match[1])
        return f'.addCondition(new ResearchCondition(ResearchNode.require("{key}")))' if key else match[0]

    gated = re.sub(r'\.researchNode\((?:\w+\.)?(\w+(?:\[\w+])?)\)', gate, text)
    if gated != text:
        text = add_import(gated, 'dev.gtoceum.core.api.research.ResearchNode')
        text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.ResearchCondition')
    return text


def port(source, index, known):
    text = (GTO / 'data/recipe' / source).read_text(encoding='utf-8').replace('\r\n', '\n')
    if source in port_magic.SOURCES:
        text = port_magic.prepare(source, text)
    text = text.replace('package com.gtocore.', 'package dev.gtoceum.core.', 1)
    text = port_imports(text, index, known)
    # GregTech Modern has no machines for these, so the core does.
    text = text.replace('GCYMMachines.LARGE_CRUSHER.',
                        'dev.gtoceum.core.common.data.machines.MagicMultiblocks.LARGE_CRUSHER.')
    text = re.sub(r'\bGCYMMachines\.(LARGE_(?:ROCK_CRUSHER|ROLLING|ARC_GENERATOR|LAMINATOR|LASER_WELDER))\b',
                  r'dev.gtoceum.core.common.data.machines.LargeMachines.\1', text)
    if 'GCYMMachines.' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.common.data.machines.GCYMMachines')
    if 'MultiStepItemHelper.' in text:
        text = add_import(text, 'dev.gtoceum.core.api.recipe.MultiStepItemHelper')
        text = re.sub(r'\.inputItems\((MultiStepItemHelper\.locateStep\(\w+, \d+\))\)',
                      r'.inputItems(MultiStepItemHelper.exact(\1))', text)
        text = re.sub(r"('H', )(MultiStepItemHelper\.toMultiStepItem\(GTOItems\.HOT_IRON_INGOT\.asStack\(\), \d+, 2\))",
                      r'\1MultiStepItemHelper.exact(\2)', text)
    text = space_recipes(source, text)
    # Same AE2 item and pattern. Carry the inert state through crafting, placement and dismantling.
    if source == 'classified/Vanilla.java':
        # Keep the ExtendedAE costs in the pack. Core also runs against plain AE2.
        for old, fallback in [('ex_molecular_assembler', 'MOLECULAR_ASSEMBLER'), ('wireless_connect', 'WIRELESS_ACCESS_POINT')]:
            text = re.sub(r'RegistriesUtils\.getItem(?:Stack)?\("expatternprovider:' + old + r'"\)',
                          f'net.neoforged.fml.ModList.get().isLoaded("extendedae") ? RegistriesUtils.getItem("extendedae:{old}")'
                          f' : appeng.core.definitions.AEBlocks.{fallback}.asItem()', text)
        text = text.replace('GTOItems.ME_WIRELESS_MACHINE_CONFIGURATOR.asItem()', 'dev.gtoceum.core.ae.CoreAE.CONFIGURATOR.get()')
        for old, controller in [('ManaMultiBlock', 'LARGE_ALCHEMICAL_DEVICE'), ('ManaMachine', 'ALCHEMY_CAULDRON')]:
            text = text.replace(f'{old}.{controller}.', f'dev.gtoceum.core.common.data.machines.MagicMultiblocks.{controller}.')
        text = text.replace('new ItemStack(AEBlocks.CREATIVE_ENERGY_CELL.block().asItem())',
                            'dev.gtoceum.core.api.recipe.CoreRecipes.craftedEnergyCell()')
    # The retired Ad Astra duct supplied the pressure line inside the larger stainless pipe.
    text = text.replace('.inputItems("ad_astra:fluid_pipe_duct")',
                        '.inputItems(TagPrefix.pipeNormalFluid, GTMaterials.TungstenSteel)')
    if source == 'classified/ExpertFluidProcessing.java':
        # The compiler can infer the two fixed Material arguments, but the tail holds registry entries.
        text = text.replace('Material... extra', 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry... extra')
        text = text.replace('for (Material m : extra)', 'for (var m : extra)')
        text = text.replace('c.chancedOutput(TagPrefix.dust, m,', 'c.chancedOutput(TagPrefix.dust, m.get(),')
    text = text.replace('Blocks.CHAIN.asItem()', 'net.minecraft.world.item.Items.IRON_CHAIN')
    text = text.replace('MultiBlockG.ANCIENT_REACTOR_CORE.asItem()', 'dev.gtoceum.core.ae.CoreAE.ancientReactor().asItem()')
    if source == 'classified/AssemblyLineA.java':
        for hatch in ('AUTO_CONFIGURATION_MAINTENANCE_HATCH', 'ADVANCED_HEAT_HATCH'):
            text = text.replace(f'.inputItems(GTOMachines.{hatch},', f'.inputItems(GTOMachines.{hatch}.asItem(),')
    text = text.replace('CraftingComponents.BUFFER.get(GTValues.LuV)',
                        'com.gregtechceu.gtceu.common.data.GTMachines.BUFFER[GTValues.LuV].asItem()')
    if source == 'HatchRecipe.java':
        text = text.replace('GTOMachines.TESSERACT_GENERATOR.asItem()', 'appeng.core.definitions.AEBlocks.INTERFACE.asItem()')
    if source == 'OpticalRecipe.java':
        text = text.replace('GTORecipeDataKeys.RAY_POLARIZATION, PI / 4', 'GTORecipeDataKeys.RAY_POLARIZATION, (float) (PI / 4)')
    if source == 'generated/PetrochemRecipes.java':
        text = text.replace('Material... cracked', 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry... cracked')
        text = text.replace('cracked[0].getName()', 'cracked[0].get().getName()')
        text = re.sub(r'\n[ \t]*\.HU\(2\)', '', text)  # The steam cracker reads its thermal bath directly.
    if source == 'classified/Vanilla.java':
        text = text.replace('RegistriesUtils.getItemStack("ad_astra:airlock")',
                            'new ItemStack(net.minecraft.world.item.Items.IRON_DOOR)')
    text = text.replace('"torchmaster:frozen_pearl"', 'dev.gtoceum.core.api.registry.CoreItems.FROZEN_PEARL.asItem()')
    if source == 'classified/CosmosSimulation.java':
        # Planetary simulations use the local survey registry and are built in CosmicSurveys.
        text = text[:text.index('        Int2ObjectOpenHashMap<')] + '    }\n}\n'
        text = text.replace('.inputFluids(GTOMaterials.CosmicElement, 1024000)',
                            '.inputFluids(GTOMaterials.CosmicElement, 1024000)\n'
                            '                .inputFluids(GTMaterials.Hydrogen, 1024000000)\n'
                            '                .inputFluids(GTMaterials.Helium, 1024000000)')
    # Modern's large furnace and alloy controllers replace the old GCYM mega variants.
    text = text.replace('"gtceu:mega_blast_furnace"', '"gtceu:rotary_hearth_furnace"')
    if source == 'classified/AssemblyLine.java':
        # Only map consumed controllers. Mapping the old upgrade output would craft a smelter from itself.
        text = text.replace('GCYMMachines.MEGA_BLAST_FURNACE', 'GCYMMachines.ROTARY_HEARTH_FURNACE')
        text = text.replace('GCYMMachines.MEGA_ALLOY_BLAST_SMELTER', 'GCYMMachines.BLAST_ALLOY_SMELTER')
        text = text.replace('GTOItems.CELL_COMPONENT_256M', 'RegistriesUtils.getItem("gtoceum_core:cell_component_256m")')
        text = text.replace('MultiBlockD.RESOURCE_COLLECTION_MODULE.asItem(), 64',
                            'dev.gtoceum.core.api.space.ElevatorMachines.RESOURCES.asItem(), 64')
    text = text.replace('GTOTagPrefix.MXene', 'GTOTagPrefix.MXENE')
    text = text.replace('DDItems.REINFORCED_ECHO_SHARD.get()', 'dev.gtoceum.core.common.data.GTOItems.REINFORCED_ECHO_SHARD')
    text = text.replace('DDItems.SCULK_BONE.get()', 'net.minecraft.world.item.Items.SCULK_CATALYST')
    text = re.sub(r'RegistriesUtils\.getFluidStack\("ad_astra:hydrogen", ([\d /]+)\)',
                  r'com.gregtechceu.gtceu.common.data.GTMaterials.Hydrogen.getFluid(\1)', text)
    text = re.sub(r'RegistriesUtils\.getFluidStack\("ad_astra:oxygen", (\d+)\)',
                  r'com.gregtechceu.gtceu.common.data.GTMaterials.Oxygen.getFluid(\1)', text)
    text = re.sub(r'RegistriesUtils\.getFluidStack\("ad_astra:oil", (\d+)\)',
                  r'com.gregtechceu.gtceu.common.data.GTMaterials.Oil.getFluid(\1)', text)
    # Names and signatures that changed between the two GregTech versions
    text = re.sub(r'\bBlocks\.GRASS\b', 'Blocks.SHORT_GRASS', text)
    text = re.sub(r'\bGraniteRed\b', 'RedGranite', text)
    text = re.sub(r'\b(Trinium)\.getBlastTemperature\(\)', r'\1.get().getBlastTemperature()', text)
    text = re.sub(r'\b(Concrete)\.getBucket\(\)', r'\1.get().getBucket()', text)
    text = re.sub(r'new FluidContainerIngredient\((\w+)\.getFluid\((\d+)\)\)', r'new FluidContainerIngredient('
                  r'net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient.of(\1.getFluid(), \2))', text)
    # GregTech Modern 8 has no recipe priorities. Nothing else takes Water Gas or burns Coal Slurry.
    if source in ('FuelRecipe.java', 'classified/Centrifuge.java'):
        text = re.sub(r'(recipeBuilder\("water_gas"\)(?:(?!\.save\().)*?) +\.priority\(1\)\n', r'\1', text, flags=re.S)
    if source in ('FuelRecipe.java', 'classified/AlchemyCauldron.java'):
        text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.HeatCondition')
        text = re.sub(r'\.temperature\((\d+)\)', r'.addCondition(new HeatCondition(false, \1))', text)
    text = re.sub(r'\.chancedOutput\((\w+)\.getFluid\(\), (\d+), ', r'.chancedOutput(\1.getFluid(\2), ', text)
    text = text.replace('.chancedInput(GTOItems.WYVERN_CORE,', '.chancedInput(GTOItems.WYVERN_CORE.asItem(),')
    if source == 'classified/ElectroPlating.java':
        fragment = 'CoreRecipes.optionalItem("extrabotany:spirit_fragment")'
        text = text.replace('ELECTROPLATING_RECIPES.builder("animium")',
                            f'if ({fragment} != null) ELECTROPLATING_RECIPES.builder("animium")')
        text = text.replace('"extrabotany:spirit_fragment"', fragment, 2).replace(
            f'CoreRecipes.optionalItem({fragment})', fragment)
    if source == 'generated/DyeRecipes.java':
        # The block map also serves GTOCore's spray can. GregTech Modern keys its dye fluids by colour.
        blocks = (GTO / 'common/block/ColorBlockMap.java').read_text(encoding='utf-8')
        colors = re.findall(r'ABSBuilder\.put\(DyeColor\.(\w+), (GTOBlocks\.ABS_\w+)\.get\(\)\);', blocks)
        if len(colors) != 16:
            raise ValueError('Review the changed ABS casing colours')
        loop = text.index('for (int i = 0; i < CHEMICAL_DYES.length; i++) {')
        text = text[:loop] + ''.join(f'abs(DyeColor.{color}, {block});\n        ' for color, block in colors if color != 'WHITE') \
            + text[text.index('EXTRACTOR_RECIPES.builder("farmersrespite_red_dye")'):]
        text = text.rstrip()[:-1] + '''
    private static void abs(DyeColor color, net.neoforged.neoforge.registries.DeferredHolder<Block, ? extends Block> block) {
        CHEMICAL_BATH_RECIPES.recipeBuilder("abs_" + color.getName())
                .inputItems(GTOBlocks.ABS_WHITE_CASING.asItem())
                .inputFluids(com.gregtechceu.gtceu.common.data.GTMaterials.DYE_MATERIALS.get(color), 144)
                .outputItems(block.get().asItem())
                .EUt(7).duration(200)
                .category(GTRecipeCategories.CHEM_DYES)
                .save();
    }
}
'''
    if source == 'generated/WoodRecipes.java':
        def botania_wood(match):
            wood = match[1]
            ids = {'Planks': '{}_planks', 'Log': '{}_log', 'LogStripped': 'stripped_{}_log', '': '{}', 'Stripped': 'stripped_{}',
                   'PlankSlab': '{}_planks_slab', 'Fence': '{}_fence', 'FenceGate': '{}_fence_gate',
                   'PlankStairs': '{}_planks_stairs'}
            return f'CoreRecipes.modItem("botania:{ids[match[2]].format(wood)}")'
        text = re.sub(r'BotaniaBlocks\.(livingwood|dreamwood)(\w*)\.asItem\(\)', botania_wood, text)
        text = text.replace('entries.add(new WoodTypeEntry.Builder(BotaniaAPI.MODID,',
                            'if (CoreRecipes.hasMods("botania")) entries.add(new WoodTypeEntry.Builder(CoreRecipes.BOTANIA,')
    if source == 'generated/GlassRecipe.java':
        text = text.replace('BlockEntry<Block> block', 'BlockEntry<? extends Block> block')
    if source == 'classified/FluidSolidfication.java':
        text = text.replace('                .category(GTORecipeCategories.CONDENSE_FLUID_TO_DUST)\n', '')
    if source in ('classified/BiochemicaReaction.java', 'classified/BiochemicalExtraction.java'):
        # Stellaris lacks these mobs. Use Glacio-gated catalysts and obtainable loot instead of creative spawn eggs.
        for mob, egg, loot in [('pygro', 'PIGLIN', 'GOLD_INGOT'), ('pygro_brute', 'PIGLIN_BRUTE', 'GILDED_BLACKSTONE'),
                               ('mogler', 'HOGLIN', 'PORKCHOP'), ('sulfur_creeper', 'CREEPER', 'GUNPOWDER')]:
            text = text.replace(f'"ad_astra:{mob}_spawn_egg"',
                                f'dev.gtoceum.core.api.registry.CoreItems.{mob.upper()}_SAMPLE.asItem()')
            text = text.replace(f'"{mob}_spawn_egg"', f'"{mob}_sample"')
            text = text.replace(f'.inputItems(Items.{egg}_SPAWN_EGG.asItem())', f'.inputItems(Items.{loot}, 16)')
    if source in ('classified/Incubator.java', 'classified/BiochemicalExtraction.java'):
        text = text.replace('GTOOrganItems.tierOrgan(OrganType.HEART, OrganTier.SPROUT)', 'GTOItems.TIER_0_HEART')
    if source == 'classified/Incubator.java':
        text = text.replace('ModFluids.CRYO_FUEL.get()', '(net.minecraft.world.level.material.Fluid) dev.gtoceum.core.common.data.GTOFluids.CRYO_FUEL.getSource()')
    if source == 'classified/BiochemicalExtraction.java':
        # Keep the guaranteed result and the heart used by the generator. Omit equipment-only byproducts.
        text = text.replace('.chancedOutput(GTOItems.TIER_0_HEART,', '.chancedOutput(GTOItems.TIER_0_HEART.asItem(),')
        text = text.replace('Tags.HUMAN_EGG', 'net.minecraft.world.item.crafting.Ingredient.of(Items.VILLAGER_SPAWN_EGG, Items.WITCH_SPAWN_EGG)')
        text = re.sub(r'^ +\.chancedOutput\(GTOOrganItems\.tierOrgan\(.*\n', '', text, flags=re.M)
    if source == 'MachineRecipe.java':
        # The leyline crystals need GTOCore's electric crusher. GregTech Modern has no such machine, so core does.
        # Modern's voltage coils stop at UV and MAX sensor defaults to LV. Resolve GTO's high tiers explicitly.
        def speed_hatch(match):
            name = match[1]
            rows = []
            for tier in ('LV MV HV EV IV LuV ZPM UV UHV UEV UIV UXV OpV MAX'.split() if name == 'ACCELERATE'
                         else 'UV UHV UEV UIV UXV OpV MAX'.split()):
                if name == 'OVERCLOCK':
                    c = f'GTOItems.INTEGRATED_CONTROL_CORE_{tier}'
                    f = 'GTItems.VOLTAGE_COIL_UV' if tier == 'UV' else f'GTOItems.{tier.upper()}_VOLTAGE_COIL'
                else:
                    c = 'GTOItems.MAX_SENSOR' if tier == 'MAX' else f'GTItems.SENSOR_{tier}'
                    f = 'GTOItems.MAX_FIELD_GENERATOR' if tier == 'MAX' else f'GTItems.FIELD_GENERATOR_{tier}'
                rows.append(f'VanillaRecipeHelper.addShapedRecipe(GTOCore.id("{tier.lower()}_{name.lower()}_hatch"), '
                            f'GTOMachines.{name}_HATCH[{tier}].asStack(), "CFC", "FAF", "CFC", '
                            f'\'A\', GTMachines.HULL[{tier}].asItem(), \'C\', {c}, \'F\', {f});')
            return '\n        '.join(rows)
        text = re.sub(r'registerMachineRecipe\(GTOMachines\.(ACCELERATE|OVERCLOCK)_HATCH,[^;]+;', speed_hatch, text)
        text = text.replace('registerMachineRecipe(GTOMachines.', 'registerMachineRecipe(CoreRecipes.output(), GTOMachines.')
        # Upgrading a stocked vault with a plain shaped recipe would discard its contents.
        for vault in ('ITEM_VAULT', 'FLUID_VAULT', 'GENERAL_VAULT'):
            text = re.sub(r"('[ABV]', )MultiBlockG\." + vault + r"\.asItem\(\)",
                          r"\1net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(true, MultiBlockG."
                          + vault + ".asStack())", text)
    text = text.replace('SpaceMultiblock.SPACE_STATION_ENVIRONMENTAL_MAINTENANCE_MODULE.asItem()',
                        'dev.gtoceum.core.api.space.SpaceInfrastructure.ENVIRONMENT.asItem()')
    if source == 'classified/AssemblerA.java':
        text = text.replace('GTOBlocks.HEAT_PIPES[0]', 'GTOBlocks.NORMAL_HEAT_PIPE')
        text = text.replace('.inputItems(GTOItems.AIR_VENT)', '.inputItems(GTOItems.AIR_VENT.asItem())')
        text = text.replace('.outputItems(GTOMachines.VACUUM_INTERFACE)',
                            '.outputItems(GTOMachines.VACUUM_INTERFACE.asItem())')
    # Both source limits on the canner check the same thermal contact in Modern.
    text = text.replace('                .addCondition(HeatCondition.maximumMachineTemperature(10))\n', '')
    if re.search(r'\.(?:heat|maxHeat)\(\d+\)', text):
        text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.HeatCondition')
        text = re.sub(r'\.heat\((\d+)\)', r'.addCondition(new HeatCondition(false, \1))', text)
        text = re.sub(r'\.maxHeat\((\d+)\)', r'.addCondition(new HeatCondition(true, \1))', text)
    if source == 'HatchRecipe.java':
        # Modern's arms and conveyors end at OpV. Inline the unavailable GTMThings provider's ingredients.
        text = text.replace('ASSEMBLER_RECIPES.recipeBuilder("programmablec_hatch_"',
                            'if (tier < GTValues.MAX && net.neoforged.fml.ModList.get().isLoaded("ae2")) '
                            'ASSEMBLER_RECIPES.recipeBuilder("programmablec_hatch_"')
        text = text.replace('.inputItems(CustomItems.VIRTUAL_ITEM_PROVIDER.asItem())',
                            '.inputItems(CustomTags.LV_CIRCUITS)\n'
                            '                    .inputItems(RegistriesUtils.getItem("ae2:quartz_vibrant_glass"))\n'
                            '                    .inputItems(TagPrefix.foil, GTMaterials.PolyvinylChloride, 8)')
        text = text.replace('.inputItems(ROBOT_ARM.get(tier))', '.inputItems(GTItems.ROBOT_ARMS[tier])')
        text = text.replace('.inputItems(CONVEYOR.get(tier))', '.inputItems(GTItems.CONVEYOR_MODULES[tier])')
    if source == 'classified/Vanilla.java':
        # Resolve machine outputs at conversion time so absent controllers enter the omission report.
        for owner, name in [('GTAEMachines', 'algae_access_hatch'), ('MultiBlockI', 'pigment_mixer')]:
            text = re.sub(r'RegistriesUtils\.getItemStack\("(?:gtocore|gtoceum_core):' + name + r'"\)',
                          f'new ItemStack(dev.gtoceum.core.common.data.machines.{owner}.{name.upper()}.asItem())', text)
        text = re.sub(r'gtceu:((?:uhv|uev|uiv|uxv|opv|max)_parallel_hatch)', r'gtoceum_core:\1', text)
    if source == 'GCYRecipes.java':
        text = add_import(text, 'com.gregtechceu.gtceu.common.data.machines.GCYMMachines.*', static=True)
        # Modern supplies IV through UV. Only the higher tiers need additional definitions.
        text = re.sub(r'(?m)^ +VanillaRecipeHelper\.addShapedRecipe\(true, "parallel_hatch_mk[1-4]"[^;]+;\n', '', text)
        text = text.replace('PARALLEL[', 'dev.gtoceum.core.common.data.AdvancedParallelHatches.HATCH[')
    if source == 'classified/FuelCellFuel.java':
        text = re.sub(r' +new FuelCellFuel\("ad_astra:cryo_fuel".*?\n', '', text)
        text = text.replace('throw new IllegalArgumentException("Missing fuel composition: " + fluidId);', 'return null;')
    if source == 'classified/FuelCell.java':
        text = fuel_cell(text)
    if '.restrictedMachine(' in text:
        text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.RestrictedMachineCondition')
        text = replace_calls(text, '.restrictedMachine(',
                             lambda args, _, end: (f'.addCondition(new RestrictedMachineCondition({args}))', end))
    if '.halfReaction(' in text:
        text = add_import(text, 'dev.gtoceum.core.api.electrochemistry.HalfReaction')
        # Preserve the entire ion declaration, including chained builders and repeated ion entries.
        text = replace_calls(text, '.halfReaction(',
                             lambda args, _, end: (f'.addData(HalfReaction.KEY, HalfReaction.encode({args}))', end))
    if source == 'misc/ComponentRecipes.java':
        text = component_recipes(text)
    if source == 'generated/ElementCopying.java':
        text = add_import(text, 'dev.gtoceum.core.api.recipe.DataDiscs')
        text = add_import(text, 'net.neoforged.neoforge.common.crafting.DataComponentIngredient')
        text = text.replace('List<Material> ', 'var ').replace('for (Material e : ', 'for (var e : ')
        text = re.sub(r' +Element element = [^;]+;\n', '', text)
        text = text.replace('(int) element.mass()', '(int) Math.max(1, e.getMass())')
        text = text.replace('GTOItems.DATA_DISC.get().getDisc(fluid)', 'DataDiscs.element(new FluidStack(fluid, 1000))')
        text = text.replace('GTOItems.DATA_DISC.get().getDisc(stack)', 'DataDiscs.element(stack)')
        text = text.replace('.inputItems(GTOItems.DATA_DISC)',
                            '.inputItems(DataComponentIngredient.of(true, GTOItems.DATA_DISC.asStack()))')
        text = text.replace('.notConsumable(data)', '.notConsumable(DataComponentIngredient.of(true, data))')
        text = text.replace('SCANNER_RECIPES.recipeBuilder(e.getName())',
                            'SCANNER_RECIPES.recipeBuilder("element_" + e.getName())')
    if source == 'research/ScanningRecipes.java':
        # Missing items must never turn into a scan for the common barrier fallback.
        text = re.sub(r'RegistriesUtils\.getItem\(("[\w.:/-]+")\)', r'\1', text)
    if re.search(r'\.vacuum\(\d+\)', text):
        text = re.sub(r'\.vacuum\((\d+)\)', r'.addCondition(new VacuumCondition(\1))', text)
        text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.VacuumCondition')
    if source == 'research/ResearchRecipes.java':
        text = text.replace('.researchPoints(ResearchTag.BIOLOGY, ', '.addData("biology_points", ')
        text = text.replace('ScanningRecipes.init();', 'DataScanningManager.reload(ScanningRecipes::init);')
        text = add_import(text, 'dev.gtoceum.core.api.research.scanning.DataScanningManager')
        text = text.replace('.CWUt(4L << (i * 2))', '.CWUt(4 << (i * 2))')
    if source == 'classified/AssemblyLine.java':
        # GTOCore's data/CraftingComponents.java extends PIPE_NORMAL beyond Modern's normal tiers.
        # Resolve these here to avoid the default bronze pipe above UHV.
        for tier, material in zip(('UHV', 'UEV', 'UIV', 'UXV', 'OpV', 'MAX'),
                                  ['GTMaterials.Neutronium'] * 2 + ['GTOMaterials.Enderium'] * 2 +
                                  ['GTOMaterials.HeavyQuarkDegenerateMatter'] * 2):
            text = text.replace(f'GTCraftingComponents.PIPE_NORMAL.get({tier})',
                                f'TagPrefix.pipeNormalFluid, {material}')
        # The storage component is registered only with the AE2 fork. Never substitute a barrier in standalone.
        text = text.replace('ASSEMBLY_LINE_RECIPES.builder("data_center")',
                            'if (dev.gtoceum.core.GtoceumCore.hasAE2Fork()) ASSEMBLY_LINE_RECIPES.builder("data_center")')
        text = text.replace('GTOItems.CELL_COMPONENT_16M, 8', 'RegistriesUtils.getItem("gtoceum_core:cell_component_16m"), 8')
    if source == 'classified/AssemblerA.java':
        text = text.replace('ASSEMBLER_RECIPES.builder("data_export_machine")',
                            'if (net.neoforged.fml.ModList.get().isLoaded("ae2")) ASSEMBLER_RECIPES.builder("data_export_machine")')
        text = text.replace('AEItems.CALCULATION_PROCESSOR_PRINT.asItem()',
                            'RegistriesUtils.getItem("ae2:printed_calculation_processor")')
    # MachinesNode awards one extra circuit per craft before parallel scaling.
    text = text.replace('.addModifier(GTORecipeModifiers.MAGNETO_RESONANCE_BOOST_MODIFIER)',
                        '.addData("gtoceum_core:yield_research", "magneto_resonatic_circuit_upgrade")')
    text = port_research_gates(text, RESEARCH_IDS)
    # GTO splits the receiver covers between GTMThings and GTOItems. Core registers both series by tier.
    text = text.replace('WirelessMachines.WIRELESS_ENERGY_INTERFACE.asItem()', 'WirelessReceivers.INTERFACE.asItem()')
    text = text.replace('WirelessMachines.WIRELESS_COMPUTATION_HATCH_', 'GTOMachines.WIRELESS_NETWORK_COMPUTATION_HATCH_')
    def receiver(match):
        tier = {'LUV': 'LuV', 'OPV': 'OpV'}.get(match[1], match[1])
        return f'WirelessReceivers.item(GTValues.{tier}, {4 if match[2] else 1})'

    converted = re.sub(r'\b(?:CustomItems|GTOItems)\.WIRELESS_ENERGY_RECEIVE_COVER_([A-Z]+)(_4A)?\b',
                       receiver, text)
    if converted != text:
        text = add_import(converted, 'dev.gtoceum.core.common.wireless.energy.WirelessReceivers')
        if 'import com.gregtechceu.gtceu.api.GTValues;' not in text:
            text = add_import(text, 'com.gregtechceu.gtceu.api.GTValues')
    text = re.sub(r'\bResourceLocation\b', 'Identifier', text)
    text = re.sub(r'new Identifier\(([^,()]+),', r'Identifier.fromNamespaceAndPath(\1,', text)
    text = re.sub(r'new Identifier\(', 'Identifier.parse(', text)
    text = re.sub(r'\bGTOCore\.', 'GtoceumCore.', text)
    if 'import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;' in text:
        text = re.sub(r'(?<![\w.])RecipeBuilder\b', 'GTRecipeBuilder', text)
    if 'import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;' in text:
        text = re.sub(r'(?<![\w.])RecipeType\b(?!<)', 'GTRecipeTypeEntry', text)
    text = text.replace('"gtocore:', '"gtoceum_core:')
    text = port_chances(text)
    text = port_chanced_inputs(text)
    # A fluid entry's source is generic, which matches both of FluidStack's fluid and holder constructors
    if re.search(r'new FluidStack\(GTOFluids\.\w+\.getSource\(\),', text):
        text = re.sub(r'new FluidStack\((GTOFluids\.\w+)\.getSource\(\),', r'new FluidStack((Fluid) \1.getSource(),',
                      text)
        text = add_import(text, 'net.minecraft.world.level.material.Fluid')
    text = text.replace('.dimension(GTODimensions.ANCIENT_WORLD)',
                        '.dimension(dev.gtoceum.core.ae.AncientWorld.DIMENSION)')
    # The two building worlds a Void Transporter opens. Their scanner recipes for Nether and End data stay out:
    # those dimensions are scanned on site, see api/recipe/DimensionRecords.
    if source != 'classified/WorldDataScanner.java':
        text = re.sub(r'\.dimension\(GTODimensions\.(FLAT|VOID)\)',
                      r'.dimension(dev.gtoceum.core.common.machine.multiblock.electric.voidseries.'
                      r'VoidTransporterMachine.\1)', text)
    vanilla = {'OVERWORLD': 'OVERWORLD', 'THE_NETHER': 'NETHER', 'THE_END': 'END'}
    # A dimension record must compare all stack components. A plain item ingredient aliases all three records.
    marker = r'GTOItems\.DIMENSION_DATA\.get\(\)\.getDimensionData\(GTODimensions\.(OVERWORLD|THE_NETHER|THE_END)\)'
    if re.search(marker, text):
        text = re.sub(marker, lambda m: f'DimensionRecords.stack(Level.{vanilla[m[1]]})', text)
        text = re.sub(r'\.notConsumable\((DimensionRecords\.stack\(Level\.\w+\))\)',
                      r'.notConsumable(net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(true, \1))',
                      text)
        text = add_import(text, 'dev.gtoceum.core.api.recipe.DimensionRecords')
        text = add_import(text, 'net.minecraft.world.level.Level')
    ported = re.sub(r'\.dimension\(GTODimensions\.(OVERWORLD|THE_NETHER|THE_END)\)',
                    lambda m: f'.dimension(Level.{vanilla[m.group(1)]})', text)
    if ported != text:
        text = add_import(ported, 'net.minecraft.world.level.Level')
    # GregTech's oils that GregTech Modern 8 renamed
    text = re.sub(r'\bOilHeavy\b', 'HeavyOil', text)
    text = re.sub(r'\bOilLight\b', 'LightOil', text)
    # Registrate's fluid entries hold the flowing fluid; GTOCore's recipes mean the source
    text = re.sub(r'\b(GTOFluids\.[A-Z_0-9]+)\.get\(\)(?!\.getSource)', r'\1.get().getSource()', text)
    # GregTech Modern 8 takes items, not blocks, as recipe items
    text = re.sub(r'\.(inputItems|outputItems|notConsumable|chancedOutput|chancedInput)\((GTO?Blocks\.[A-Z_0-9]+)(?:\.get\(\))?([,)])',
                  r'.\1(\2.asItem()\3', text)
    # GregTech Modern 8's crafting components hold item stacks where GTOCore's held items
    text = re.sub(r'\(Item\) ([A-Z_]+\.get\([^()]*\))', r'CoreRecipes.item(\1)', text)
    # GTOLib took item IDs as strings
    text = re.sub(r'\.(inputItems|outputItems)\(("[a-z0-9_]+:[a-z0-9_/.]+")', r'.\1(RegistriesUtils.getItem(\2)', text)
    if 'RegistriesUtils.' in text:
        text = add_import(text, 'dev.gtoceum.core.utils.RegistriesUtils')
    text = port_recipe_ids(text)
    if source in ('classified/RarityForge.java', 'classified/Assembler.java'):
        # The salvage materials changed IDs. Purity still has six grades, with a distinct floor per gem.
        materials = ('mysterious_scrap_metal', 'timeworn_fabric', 'luminous_crystal_shard',
                     'arcane_sands', 'godforged_pearl')
        for old, new in zip(('common', 'uncommon', 'rare', 'epic', 'mythic'), materials):
            text = text.replace(f'"apotheosis:{old}_material"', f'"apotheosis:{new}"')
        for name in (*materials, 'gem_dust', 'gem_fused_slate', 'gem_cutting_table',
                     'sigil_of_rebirth', 'sigil_of_enhancement'):
            text = text.replace(f'RegistriesUtils.getItem("apotheosis:{name}")',
                                f'CoreRecipes.optionalItem("apotheosis:{name}")')
        enabled = 'CoreRecipes.optionalItem("apotheosis:gem_dust") != null'
        if source.endswith('/Assembler.java'):
            text = re.sub(r'(ASSEMBLER_RECIPES\.recipeBuilder\(CoreRecipes\.id\("(?:[a-z]+_power_amplifiers|rarity_forge)"\)\))',
                          rf'if ({enabled}) \1', text)
            text = text.replace('RegistriesUtils.getItem("gtceu:double_steel_plate")', 'TagPrefix.plateDouble, GTMaterials.Steel')
        else:
            text = text.replace('public static void init() {', 'public static void init() {\n        if (CoreRecipes.optionalItem("apotheosis:gem_dust") == null) return;')
            for old, new in (('iron', 'Iron'), ('wrought_iron', 'WroughtIron'), ('steel', 'Steel')):
                text = text.replace(f'RegistriesUtils.getItem("gtceu:small_{old}_dust")', f'TagPrefix.dustSmall, GTMaterials.{new}')
            text = text[:text.index('        Item[] MATERIAL = {')] + (
                '        dev.gtoceum.core.api.recipe.GemUpgrades.register(gem);\n    }\n}\n')
            text = re.sub(r'^import (?:static )?.*(?:PrimordialReconstructor|adventure\.Adventure|GTORecipeCategories).*;\n',
                          '', text, flags=re.M)
    if source == 'classified/AssemblerA.java':
        text = text.replace('RegistriesUtils.getItem("gtmthings:mv_wireless_energy_receive_cover")',
                            'dev.gtoceum.core.common.wireless.energy.WirelessReceivers.item(GTValues.MV, 1).asItem()')
    if source == 'classified/Compressor.java':
        # Magmatter disables automatic material recipes. Compact it at the same cost as SpaceTime.
        compress = re.search(r'        COMPRESSOR_RECIPES\.recipeBuilder\(CoreRecipes\.id\("spacetime_block"\)\).*?\.save\(\);',
                             text, flags=re.S)[0]
        text = text.replace(compress, compress + '\n\n' + compress.replace('spacetime_block', 'magmatter_block')
                            .replace('GTOMaterials.SpaceTime', 'GTOMaterials.Magmatter'))
    if source == 'classified/StellarForge.java':
        builder = 'STELLAR_FORGE_RECIPES.recipeBuilder(CoreRecipes.id("blazecube_plasma"))'
        gem = 'CoreRecipes.optionalItem("apotheosis:gem_dust")'
        text = text.replace(builder, f'if ({gem} != null) ' + builder)
        text = text.replace('RegistriesUtils.getItem("apotheosis:gem_dust")', gem)
        text = text.replace('RegistriesUtils.getItem("deeperdarker:sculk_bone")', 'Items.SCULK_CATALYST')
    text = port_magic.scattered(source, text)
    if source == 'classified/Extractor.java':
        builder = 'EXTRACTOR_RECIPES.recipeBuilder(CoreRecipes.id("dragon_breath"))'
        breath = 'CoreRecipes.optionalItem("apothic_enchanting:infused_breath")'
        text = text.replace(builder, f'if ({breath} != null) ' + builder)
        text = text.replace('Ench.Items.INFUSED_BREATH.get()', breath)
        # Masterful Botany supplies the native way to fill the reusable horn (Yggdrasil Branch).
        well = 'EXTRACTOR_RECIPES.recipeBuilder(CoreRecipes.id("the_water_from_the_well_of_wisdom"))'
        text = text.replace('        ' + well, '''        var filledHorn = CoreRecipes.optionalItem("masterfulbotany:gjallar_horn_full");
        var emptyHorn = CoreRecipes.optionalItem("masterfulbotany:gjallar_horn_empty");
        if (filledHorn != null && emptyHorn != null) ''' + well)
        text = text.replace('RegistriesUtils.getItem("mythicbotany:gjallar_horn_full")', 'filledHorn')
        text = text.replace('RegistriesUtils.getItem("mythicbotany:gjallar_horn_empty")', 'emptyHorn')
    if source == 'HatchRecipe.java':
        # Modern stores registry entries in both arrays. Let the builder resolve them like the 4A hatches.
        text = text.replace('MachineDefinition hatch = GTOMachines.ENERGY_', 'var hatch = GTOMachines.ENERGY_')
        text = re.sub(r'MachineDefinition transformer;\s+transformer = GTMachines.TRANSFORMER',
                      'var transformer = GTMachines.TRANSFORMER', text)
    if source == 'processing/StoneDustProcess.java':
        # Far Orbits owns the terrain and its loot. Keep the standalone block for core-only runs.
        text = text.replace('GTOBlocks.SATURN_RING_STONE.asItem()',
                            'java.util.Objects.requireNonNullElse(CoreRecipes.optionalItem("stellaris_far_orbits:saturn_ring_stone"), '
                            'GTOBlocks.SATURN_RING_STONE.asItem())')
    if source == 'classified/BiochemicaReaction.java':
        for recipe, old, new in (
                ('eschericia_petri_dish', 'farmersdelight:minced_beef', 'farmersdelight:minced_beef'),
                ('brevibacterium_petri_dish', 'farmersdelight:rich_soil', 'farmersdelight:rich_soil'),
                ('hyperthermophilic_archaeon_dish', 'ad_astra:mercury_stone', 'stellaris_far_orbits:mercury_stone')):
            builder = f'BIOCHEMICAL_REACTION_RECIPES.recipeBuilder(CoreRecipes.id("{recipe}"))'
            item = f'CoreRecipes.optionalItem("{new}")'
            text = text.replace(builder, f'if ({item} != null) ' + builder)
            text = text.replace(f'RegistriesUtils.getItem("{old}")', item)
    if source == 'classified/Crystallization.java':
        builder = 'CRYSTALLIZATION_RECIPES.recipeBuilder(CoreRecipes.id("soul_crystal"))'
        text = text.replace(builder, 'if (CoreRecipes.soulShelf() != null && CoreRecipes.echoGrass() != null) ' + builder)
        text = text.replace('.notConsumable("apotheosis:soul_touched_sculkshelf")', '.notConsumable(CoreRecipes.soulShelf())')
        text = text.replace('RegistriesUtils.getItem("deeperdarker:echo_soil")', 'CoreRecipes.echoGrass()')
    if source == 'classified/ArcGenerator.java':
        # The staged pack has Botania Revived. Only register the industrial route if its ingredient exists.
        builder = 'ARC_GENERATOR_RECIPES.recipeBuilder(CoreRecipes.id("sanguinite_dust"))'
        text = text.replace(builder, 'if (CoreRecipes.blazeQuartz() != null) ' + builder)
        text = text.replace('RegistriesUtils.getItem("botania:quartz_blaze")', 'CoreRecipes.blazeQuartz()')
    if source == 'MiscRecipe.java':
        # Native carbon monoxide already owns circuit 1. Leave 2–6 for the other dimensions.
        text = re.sub(r'(AIR_SCRUBBER_RECIPES\.recipeBuilder\(CoreRecipes\.id\("overworld_scrubber"\)\)\s*\.circuitMeta\()1\)',
                      r'\g<1>7)', text)
        # A bare concrete fluid input masks GregTech's block mold in its lookup tree.
        builder = 'FLUID_SOLIDFICATION_RECIPES.recipeBuilder(CoreRecipes.id("light_concrete_cobblestone"))'
        text = text.replace(builder, builder + '.circuitMeta(1)')
    if source in ('classified/Cutter.java', 'classified/ElectricCooking.java'):
        # The food helpers take item IDs.
        text = re.sub(r'StringUtils\.decompose\((\w+)\)\[1\]', r"\1.substring(\1.indexOf(':') + 1)", text)
        text = re.sub(r'\.(inputItems|outputItems)\((input[12]?|output[12]?)\b', r'.\1(CoreRecipes.modItem(\2)', text)
        # Farmer's Delight dropped its filling tag. These are the fillings in its own recipe.
        fillings = ', '.join(f'CoreRecipes.ingredient(TagUtils.createCItemTag("{tag}"))' for tag in (
            'foods/raw_meat', 'foods/safe_raw_fish', 'foods/vegetable', 'mushrooms'))
        text = text.replace('TagUtils.createItemTag(RLUtils.fd("cabbage_roll_ingredients"))',
                            f'net.neoforged.neoforge.common.crafting.CompoundIngredient.of({fillings})')
    if source == 'classified/AssemblyLineA.java':
        # GregTech Modern's Large Material Press already forges and forms.
        text = text.replace('GCYMMachines.LARGE_FORMING.', 'GCYMMachines.LARGE_MATERIAL_PRESS.')
        stone = 'CoreRecipes.optionalItem("stellaris_far_orbits:mercury_stone")'
        builder = 'ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("laserdrill"))'
        text = text.replace(builder, f'if ({stone} != null) ' + builder)
        text = text.replace('RegistriesUtils.getItem("ad_astra:mercury_stone")', stone)
        text = text.replace('"ad_astra:mercury_stone"', stone)
    # Shared inputs also have native recipes. Give the GTO product a selector.
    if source == 'classified/Extractor.java':
        builder = '.recipeBuilder(CoreRecipes.id("liquid_sunshine"))'
        text = text.replace(builder, builder + '.circuitMeta(1)')
    if source == 'generated/WoodRecipes.java':
        builder = 'EXTRACTOR_RECIPES.recipeBuilder(CoreRecipes.id(mane + "_sapling"))'
        text = text.replace(builder, 'var extraction = ' + builder + ';\n'
                            '        if ("rubber".equals(mane)) extraction.circuitMeta(1);\n'
                            '        extraction')
    text = re.sub(r'\.save\(\)', '.save(CoreRecipes.output())', text)
    text = port_crafting(text)
    if source == 'classified/Vanilla.java':
        # Keep early travel on roads. The HV endpoint has its own assembler recipe.
        text = re.sub(r'(?m)^ *Ingredient lvBatteries = [^;]+;\n', '', text)
        text = re.sub(r'(?m)^ *VanillaRecipeHelper\.addShaped(?:EnergyTransfer)?Recipe\([^;]*?"travel_(?:staff|anchor)"[^;]*;\n', '', text)
        cooking = 'VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("electric_cooking"),'
        pot = 'CoreRecipes.optionalItem("farmersdelight:cooking_pot")'
        text = text.replace(cooking, f'if ({pot} != null) ' + cooking)
        text = text.replace("""'D', RegistriesUtils.getItemStack("farmersdelight:cooking_pot")""", "'D', " + pot)
    # GTOCore's catalyst: one catalyst item of the material, used up whole from a bus and by one durability point
    # from a catalyst hatch (CatalystHatchPartMachine)
    if re.search(r'\.catalyst\(', text):
        text = re.sub(r'\.catalyst\(([\w.]+)(?:,\s*1)?\)', r'.inputItems(GTOTagPrefix.CATALYST, \1)', text)
        text = add_import(text, 'dev.gtoceum.core.api.data.tag.GTOTagPrefix')
    text = port_tag_prefixes(text)
    # GregTech's lens tag by colour: GregTech Modern 8 has a field for each colour's tag
    text = re.sub(r'\bCustomTags\.lens\(DyeColor\.([A-Z_]+)\)', r'CustomTags.\1_LENS', text)
    text = re.sub(r'\.cleanroom\(1\)', '.cleanroom(CleanroomType.CLEANROOM)', text)
    text = re.sub(r'\.cleanroom\(2\)', '.cleanroom(CleanroomType.STERILE_CLEANROOM)', text)
    # The same levels given as a condition: GregTech Modern 8's takes the type
    text = re.sub(r'new CleanroomCondition\((\w+), 1\)', r'new CleanroomCondition(\1, CleanroomType.CLEANROOM)',
                  text)
    text = re.sub(r'new CleanroomCondition\((\w+), 2\)',
                  r'new CleanroomCondition(\1, CleanroomType.STERILE_CLEANROOM)', text)
    # GTOCore's third level, the law cleanroom
    if re.search(r'\.cleanroom\(3\)', text):
        text = re.sub(r'\.cleanroom\(3\)', '.cleanroom(GTOCleanroomTypes.LAW_CLEANROOM)', text)
        text = add_import(text, 'dev.gtoceum.core.common.data.GTOCleanroomTypes')
    if 'CleanroomType.' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType')
    text = re.sub(r'^(package [^;]+;\n)', r'\1\nimport dev.gtoceum.core.api.recipe.CoreRecipes;\n', text, count=1,
                  flags=re.M)
    return farmers_delight(text)


def absent_mod(statement):
    """The absent mod a statement names, if any: in an ID, or as a string of its own, such as a mod argument."""
    statement = re.sub(r'\bCoreRecipes\.(?:optionalItem|modItem|hasMods)\([^()]*\)', '', statement)
    for ns in re.findall(r'"(\w+)[:"]', statement):
        if ns in GUARDED_MODS:
            return ns
    if (m := re.search(r'\bRLUtils\.(\w+)\(', statement)) and m.group(1) in GUARDED_RL:
        return {'ad': 'ad_astra', 'bot': 'botania', 'exbot': 'extrabotany', 'ars': 'ars_nouveau',
                'fr': 'farmersrespite', 'sp': 'sophisticatedbackpacks'}[m.group(1)]
    return None


def farmers_delight(text):
    """Run each statement that names Farmer's Delight items only when the mod is installed."""
    text = re.sub(r'\.(inputItems|outputItems|notConsumable)\(("farmersdelight:\w+")',
                  r'.\1(CoreRecipes.modItem(\2)', text)
    source = Source(text)
    starts = set()
    for m in re.finditer(r'"farmersdelight[:"]|\bRLUtils\.fd\(', text):
        span = source.innermost(m.start())
        if not span:
            continue
        statement = text[span[0]:span[1]]
        if not re.match(r'\s*(?:if|private|public|static)\b', statement) and not absent_mod(statement):
            starts.add(span[0] + len(statement) - len(statement.lstrip()))
    for start in sorted(starts, reverse=True):
        text = text[:start] + 'if (CoreRecipes.hasMods("farmersdelight")) ' + text[start:]
    return text


# Compile and remove -------------------------------------------------------------------------------------------------

class Ported:
    def __init__(self, source, text):
        self.source, self.text = source, text
        self.path = OUT / source
        self.removed = []  # (reason, description)

    def remove(self, ranges, reasons):
        for (s, e), reason in sorted(zip(ranges, reasons), reverse=True):
            statement = self.text[s:e]
            # A beam variant and its electrical original represent one upstream statement.
            # Keep a separate diagnostic when only the derived recipe fails to compile.
            if not (statement.lstrip().startswith('MANA_FLOW_ASSEMBLER_RECIPES.') and
                    any(self.text[a:b].lstrip().startswith('ASSEMBLER_RECIPES.') and
                        describe(self.text[a:b]) == describe(statement) for a, b in ranges)):
                self.removed.append((reason, describe(statement)))
            # A statement on lines of its own takes its lines with it
            line_start = self.text.rfind('\n', 0, s) + 1
            line_end = self.text.find('\n', e)
            line_end = len(self.text) if line_end < 0 else line_end
            if not self.text[line_start:s].strip() and not self.text[e:line_end].strip():
                s, e = line_start, min(line_end + 1, len(self.text))
            self.text = self.text[:s] + self.text[e:]


def describe(statement):
    ids = re.findall(r'CoreRecipes\.id\(("[^"]*"[^()]*)\)', statement) or re.findall(
        r'\baddShape\w+\([^\n]*?\bid\(("[^"]*"|[^()]*"[^"]*")\)', statement)
    if ids:
        return 'recipe ' + ', '.join(i.replace('"', '') for i in ids)
    head = re.sub(r'\s+', ' ', statement).strip()
    brace = re.sub(r'\s+', ' ', mask(statement)).strip().find('{')
    head = head[:brace] + '{...}' if brace >= 0 else head
    return head[:100]


BUILDER_METHODS = set(re.findall(
    r'^    public [^=;(]*?\b(\w+)\(',
    (CORE.parent / 'mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/data/recipe/builder/GTRecipeBuilder.java')
    .read_text(encoding='utf-8'), re.M)) | {'save', 'MANAt', 'catalyst', 'temperature', 'researchStation',
                                             'researchNode', 'halfReaction', 'chancedFluidOutput'}
BUILDER_USE = re.compile(r'^(?:if\s*\([^;{]*?\)\s*)?\{?\s*([a-z]\w*)\.(\w+)\(')


def removal(source, text, pos):
    """The spans to remove for an error at pos: the innermost statement, or, when that statement adds to a recipe
    builder held in a variable, every statement using the variable in the block that declares it, so no recipe is
    saved without part of it."""
    chain = source.chain(pos)
    if not chain:
        return []
    span = chain[-1][0]
    m = BUILDER_USE.match(source.masked[span[0]:span[1]])
    if not m or m.group(2) not in BUILDER_METHODS:
        return [span]
    var = m.group(1)
    declaration = re.compile(r'\b(?:var|GTRecipeBuilder|RecipeBuilder)\s+' + var + r'\s*=')
    uses = re.compile(r'\b' + var + r'\b')
    for _, (bs, be) in reversed(chain):
        siblings = source.statements(bs, be)
        if any(declaration.search(source.masked[s:e]) for s, e in siblings):
            return [(s, e) for s, e in siblings if uses.search(source.masked[s:e])]
    return [chain[0][0] if len(chain) == 1 else chain[-2][0]]


def outer_ranges(ranges):
    """The ranges not inside another."""
    ranges = sorted(set(ranges), key=lambda r: (r[0], -r[1]))
    result = []
    for r in ranges:
        if not result or r[0] >= result[-1][1]:
            result.append(r)
    return result


def remove_absent_mods(ported):
    """Skip unadapted statements, innermost first. Guarded optional items survive standalone runs."""
    while True:
        source = Source(ported.text)
        hits = []
        for m in re.finditer(r'(?<!CoreRecipes\.optionalItem\()(?<!CoreRecipes\.modItem\()(?<!CoreRecipes\.hasMods\()"(\w+)[:"]|\bRLUtils\.(\w+)\(', ported.text):
            if (m.group(1) or '') in GUARDED_MODS or (m.group(2) or '') in GUARDED_RL:
                span = source.innermost(m.start())
                mod = absent_mod(ported.text[span[0]:span[1]]) if span else None
                if span and mod:
                    reason = (f'mod {mod}, integration deferred' if mod in PACK_INTEGRATIONS
                              else f'mod {mod}, not in the pack')
                    hits.extend((s, reason) for s in removal(source, ported.text, m.start()))
        if not hits:
            return
        spans = outer_ranges([h[0] for h in hits])
        reasons = {h[0]: h[1] for h in hits}
        ported.remove(spans, [reasons[s] for s in spans])


ERROR = re.compile(r'^(.+?\.java):(\d+): error: (.*)$')


def compile_errors(ported):
    work = CORE / 'build/port-recipes'
    work.mkdir(parents=True, exist_ok=True)
    # Keep intermediate (often uncompilable) rounds out of the source tree. Only rewrite changed units.
    files = {}
    for p in ported:
        path = work / 'src' / p.path.relative_to(CORE_JAVA)
        files[path] = p.path
        if not path.exists() or path.read_text(encoding='utf-8') != p.text:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(p.text, encoding='utf-8', newline='\n')
    jars = CLASSPATH
    args = ['-d', str(work / 'classes'), '-cp', os.pathsep.join(jars), '-sourcepath', str(CORE_JAVA),
            '-implicit:none', '-proc:none', '-encoding', 'UTF-8', '-nowarn', '-Xmaxerrs', '1000000',
            '--release', '25'] + [str(f) for f in files]
    (work / 'args.txt').write_text('\n'.join(f'"{a}"'.replace('\\', '\\\\') for a in args), encoding='utf-8')
    javac = pathlib.Path(os.environ['JAVA_HOME']) / 'bin' / 'javac'
    # Both porters parse English javac diagnostics, regardless of the workstation locale.
    result = subprocess.run([str(javac), '-J-Duser.language=en', '@' + str(work / 'args.txt')], capture_output=True, text=True,
                            encoding='utf-8', errors='replace')
    errors, lines = [], result.stderr.splitlines()
    for i, line in enumerate(lines):
        if (m := ERROR.match(line)):
            caret = next((lines[k] for k in range(i + 1, min(i + 4, len(lines))) if lines[k].strip() == '^'), None)
            column = caret.index('^') if caret else 0
            detail = next((lines[k].strip() for k in range(i + 1, min(i + 6, len(lines)))
                           if lines[k].strip().startswith('symbol:')), '')
            path = pathlib.Path(m.group(1)).resolve()
            errors.append((files.get(path, path), int(m.group(2)), column,
                           (m.group(3) + (' ' + detail if detail else '')).strip()))
    if result.returncode != 0 and not errors:
        raise RuntimeError(result.stderr)
    return errors


# Fixes for differences javac points at: (message pattern, fix). A fix gets the text, the error offset and the
# message's match, and returns (start, end, replacement) or None.
MATERIALISH = r'(?:MaterialRegistryEntry|Material)'
ITEMISH = r'(?:Item|Block|ItemEntry<[^,()]*>|BlockEntry<[^,()]*>|ItemLike|RegistryEntry<[^,()]*>)'
NUMBER = r'(?:int|long)'


def call_at(text, offset, names):
    """(start, end, name, args) of the call to one of names whose `.name(` starts near offset."""
    m = re.compile(r'\.?\s*(' + '|'.join(names) + r')\(').search(text, max(0, offset - 1), offset + 60)
    if not m or m.start() > offset + 2:
        return None
    inner = argument(text[m.start():], m.group(0).lstrip())
    start = m.start() + m.group(0).index(m.group(1))
    return start, m.end() + len(inner) + 1, m.group(1), split_args(inner)


def fix_fluid_amount(text, offset, match):
    """outputFluids(material, [key,] amount): GregTech Modern 8 takes the material's fluid stack."""
    call = call_at(text, offset, ['outputFluids', 'inputFluids', 'notConsumableFluid'])
    if not call or len(call[3]) not in (2, 3):
        return None
    start, end, name, args = call
    return start, end, f'{name}({args[0]}.getFluid({", ".join(args[1:])}))'


def fix_fluid_of(text, offset, match):
    """inputFluids(fluid, amount): GregTech Modern 8 takes a fluid stack."""
    call = call_at(text, offset, ['outputFluids', 'inputFluids'])
    if not call or len(call[3]) != 2:
        return None
    start, end, name, args = call
    return start, end, f'{name}(new FluidStack({args[0]}, (int) ({args[1]})))'


def fix_item_stack(text, offset, match):
    """chancedOutput(item, [count,] chance), notConsumable(item, count): GregTech Modern 8 takes an item stack."""
    call = call_at(text, offset, ['chancedOutput', 'chancedInput', 'notConsumable'])
    if not call:
        return None
    start, end, name, args = call
    if name == 'notConsumable' and len(args) == 2:
        return start, end, f'{name}(new ItemStack({args[0]}, {args[1]}))'
    if len(args) == 2:
        return start, end, f'{name}(new ItemStack({args[0]}), {args[1]})'
    if len(args) == 3:
        return start, end, f'{name}(new ItemStack({args[0]}, {args[1]}), {args[2]})'
    return None


def fix_item_id(text, offset, match):
    """notConsumable("id"): GTOLib looked the item up."""
    call = call_at(text, offset, ['notConsumable', 'inputItems', 'outputItems'])
    if not call or not call[3][0].startswith('"'):
        return None
    start, end, name, args = call
    return start, end, f'{name}(RegistriesUtils.getItem({args[0]}){"".join(", " + a for a in args[1:])})'


def fix_crafting_result(text, offset, match):
    """GregTech Modern 8's crafting helpers take an item stack as the result."""
    call = call_at(text, offset, [match.group(1)])
    if not call:
        return None
    start, end, name, args = call
    types = split_args(match.group(2))
    i = next((k for k, t in enumerate(types) if t in ('Identifier', 'String')), None)
    if i is None or i + 1 >= len(args) or not re.fullmatch(ITEMISH, types[i + 1]):
        return None
    args[i + 1] = f'new ItemStack({args[i + 1]})'
    return start, end, f'{name}({", ".join(args)})'


def fix_entry_value(text, offset, match):
    """A material or prefix entry where GregTech Modern 8 takes the material or prefix itself."""
    m = re.compile(r'[\w.]+').match(text, offset)
    if not m or text[m.end():m.end() + 1] == '(':
        return None
    return m.end(), m.end(), '.get()'


FIXES = [
    (re.compile(r'no suitable method found for (?:outputFluids|inputFluids|notConsumableFluid)\(' + MATERIALISH
                + r',(?:FluidStorageKey,)?' + NUMBER + r'\)'), fix_fluid_amount),
    (re.compile(r'no suitable method found for (?:outputFluids|inputFluids)\(Fluid,' + NUMBER + r'\)'), fix_fluid_of),
    (re.compile(r'no suitable method found for (?:chancedOutput|chancedInput|notConsumable)\(' + ITEMISH
                + r',int(?:,int)?\)'), fix_item_stack),
    (re.compile(r'no suitable method found for (?:notConsumable|inputItems|outputItems)\(String(?:,int)?\)'),
     fix_item_id),
    (re.compile(r'no suitable method found for (add\w+Recipe)\(([^)]*)\)'), fix_crafting_result),
    (re.compile(r'incompatible types: (?:MaterialRegistryEntry|TagPrefixEntry) cannot be converted to '
                r'(?:Material|TagPrefix)$'), fix_entry_value),
]
FIX_IMPORTS = {'new ItemStack(': 'net.minecraft.world.item.ItemStack',
               'new FluidStack(': 'net.neoforged.neoforge.fluids.FluidStack',
               'RegistriesUtils.': 'dev.gtoceum.core.utils.RegistriesUtils'}


def fix(text, offset, message):
    for pattern, fixer in FIXES:
        if (m := pattern.search(message)):
            return fixer(text, offset, m)
    return None


# GTMThings is not in the pack. Its covers, virtual providers and terminal are left out with it.
ABSENT_PACKAGES = {'CustomItems': 'mod gtmthings, not in the pack'}


def reason(message):
    if (m := re.fullmatch(r'package (\w+) does not exist', message)) and m[1] in ABSENT_PACKAGES:
        return ABSENT_PACKAGES[m[1]]
    if (m := re.search(r'symbol:\s+(\w+) (\S+)', message)):
        return f'{m.group(2)} ({m.group(1)})'
    return message


def compile_and_remove(ported):
    by_path = {p.path.resolve(): p for p in ported}
    for round_number in range(1, 100):
        errors = compile_errors(ported)
        print(f'round {round_number}: {len(errors)} errors')
        if not errors:
            return
        found, sources, line_starts = collections.defaultdict(list), {}, {}
        fixes = collections.defaultdict(list)
        for path, line, column, message in errors:
            if path not in by_path:
                raise RuntimeError(f'Error outside the ported files: {path}:{line}: {message}')
            p = by_path[path]
            if path not in sources:
                sources[path] = Source(p.text)
                line_starts[path] = [0] + [m.end() for m in re.finditer('\n', p.text)]
            offset = line_starts[path][line - 1] + column
            if (edit := fix(p.text, offset, message)) and edit[2] != p.text[edit[0]:edit[1]]:
                fixes[path].append(edit)
                continue
            spans = removal(sources[path], p.text, offset)
            if not spans:
                raise RuntimeError(f'No statement at {path}:{line}: {message}')
            found[path].extend((span, reason(message)) for span in spans)
        for path in set(found) | set(fixes):
            p, hits = by_path[path], found.get(path, [])
            spans = outer_ranges([h[0] for h in hits])
            reasons = {}
            for span, why in hits:
                reasons.setdefault(span, why)
            # Fixes outside the removed statements, applied from the end so offsets stay valid
            edits = [e for e in outer_ranges([(s, e, r) for s, e, r in fixes.get(path, [])])
                     if not any(s <= e[0] < t for s, t in spans)]
            for start, end, replacement in sorted(edits, reverse=True):
                shift = len(replacement) - (end - start)
                p.text = p.text[:start] + replacement + p.text[end:]
                spans = [(s + shift if s >= end else s, t + shift if t >= end else t) for s, t in spans]
                reasons = {(s + shift if s >= end else s, t + shift if t >= end else t): w
                           for (s, t), w in reasons.items()}
            p.remove(spans, [reasons[s] for s in spans])
            for marker, fqn in FIX_IMPORTS.items():
                if marker in p.text:
                    p.text = add_import(p.text, fqn)
    raise RuntimeError('Too many rounds')


# Recipe data keys --------------------------------------------------------------------------------------------------

def write_data_keys():
    """GTOCore's recipe data keys as the string keys GregTech Modern 8's recipe data uses."""
    source = (GTO / 'common/data/GTORecipeDataKeys.java').read_text(encoding='utf-8')
    keys = re.findall(r'public static final DataComponentKey<(\w+)> (\w+) = register\("(\w+)"', source)
    tiers = re.findall(r'public static final TierDataKey (\w+) = registerTier\((?:GTOValues\.(\w+)|BlockMap\.(\w+))\)',
                       source)
    lines = [f'    /** {kind} */\n    public static final String {field} = "{name}";' for kind, field, name in keys]
    lines.append('    public static final String[] PARAM = { PARAM1, PARAM2, PARAM3 };')
    lines += [f'    public static final String {field} = "{(value or block).lower()}";' for field, value, block in tiers]
    body = '\n'.join(lines)
    write_changed(CORE_JAVA / 'dev/gtoceum/core/common/data/GTORecipeDataKeys.java', f'''\
// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at {REVISION}:
// src/main/java/com/gtocore/common/data/GTORecipeDataKeys.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Generated by scripts/core-port/port_recipes.py. Moved from com.gtocore to dev.gtoceum.core.
// - GregTech Modern 8 keeps recipe data in a compound tag, so the keys are its string keys. The comment on each key
//   names the type GTOCore's typed key held.
// - The tier keys take their names from GTOLib's GTOValues, which is not available: each is its field name in lower
//   case, as BlockMap's hermetic_casing is.
// - The half and paired reaction extensions are left out with the half reaction recipe types.
package dev.gtoceum.core.common.data;

public final class GTORecipeDataKeys {{

    private GTORecipeDataKeys() {{}}

{body}
}}
''')


# Output ------------------------------------------------------------------------------------------------------------

def magic_recipe_slice(source, names):
    """Copy named upstream recipes. Qualify a name as TYPE:name when two recipe types reuse it."""
    recipes = []
    for name in names:
        recipe_type, _, name = name.rpartition(':')
        regex = rf'^ +({recipe_type or r"\w+"}_RECIPES)\.(?:recipeBuilder|builder)\("{name}"\)(.*?)\.save\(\);'
        matches = re.findall(regex, source, re.M | re.S)
        if len(matches) != 1:
            raise ValueError(f'Expected one upstream magic recipe: {name}')
        recipe_type, body = matches[0]
        calls = ['                ' + line.strip() for line in body.splitlines() if line.strip()]
        recipes.append(f'        {recipe_type}.recipeBuilder(CoreRecipes.id("{name}"))\n'
                       + '\n'.join(calls) + '\n                .save(CoreRecipes.output());')
    return '\n\n'.join(recipes)


def alchemy_loop(source):
    """Unroll GTOCore's four elemental gas recipe pairs into named recipes."""
    match = re.search(r'String\[\] names = \{(.*?)\};\s*Material\[\] Elements = \{(.*?)\};\s*'
                      r'Material\[\] Crystals = \{(.*?)\};\s*int\[\]\[\] param = .*?;\s*'
                      r'for \(int i = 0; i < 4; i\+\+\) \{\n(.*?)\n            \}', source, re.S)
    if not match:
        raise ValueError('Review the upstream elemental gas recipes')
    names = re.findall(r'"(\w+)"', match[1])
    elements, crystals = (re.findall(r'\w+', match[i]) for i in (2, 3))
    recipes = []
    for i, (name, element, crystal) in enumerate(zip(names, elements, crystals)):
        body = (match[4].replace('" + names[i] + 4 + "', name + '4').replace('" + names[i] + "', name)
                .replace('Elements[i]', element).replace('Crystals[i]', crystal))
        body = re.sub(r'circuitMeta\(i \+ (\d+)\)', lambda m: f'circuitMeta({i + int(m[1])})', body)
        if re.search(r'\[i\]|\bi\b', re.sub(r'param\[i\]\[\d\]', '', body)):
            raise ValueError('Review the unrolled elemental gas recipes')
        recipes.append(body)
    return '\n'.join(recipes)


def alchemy_recipes():
    """The Alchemy Cauldron's recipes that a lava bath can heat (1,300 K at most), with fully tuned yields."""
    source_a = (GTO / 'data/recipe/magic/MagicRecipesA.java').read_text(encoding='utf-8')
    source_b = (GTO / 'data/recipe/magic/MagicRecipesB.java').read_text(encoding='utf-8')
    items = {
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

    def adapt(source, names, indent=''):
        recipes = magic_recipe_slice(source, names)
        recipes = re.sub(r'\.temperature\((\d+)\)', r'.addCondition(new HeatCondition(false, \1))', recipes)
        recipes = re.sub(r' +\.addData\(GTORecipeDataKeys\.PARAM[123], [^\n]+\)\n', '', recipes)
        recipes = re.sub(r'Chance\.of\((\d+)\)(?:\.risePerOverclock\(\d+\))?', r'\1', recipes)
        # The upstream cauldron raises output chances below 11 to its tuning match rate, 10000 at an exact match.
        recipes = re.sub(r'\.chancedOutput\((.*\.getFluid\(.*\)), (?:[1-9]|10)\)$', r'.outputFluids(\1)', recipes,
                         flags=re.M)
        for field, replacement in items.items():
            recipes = recipes.replace(field, replacement)
        if re.search(r'\b(?:BlockRegistry|ItemsRegistry|BotaniaItems|GTORecipeDataKeys|Chance)\b|(?<!item)\("[a-z_]+:', recipes):
            raise ValueError('Review unmapped upstream Alchemy Cauldron input')
        return '\n'.join(indent + line if line else line for line in recipes.splitlines())

    gases = alchemy_loop(source_a)
    recipes = '\n\n'.join((
        adapt(source_a, ('fractal_petal_solvent_slow', 'cycle_of_blossoms_solvent', 'phantomic_electrolyte_buffer',
                         'phantomic_electrolyte_buffer1', 'gaia_solvent_slow', 'alchemy_aether_1_gas',
                         'alchemy_aether_2_gas', *(f'alchemy{i}' for i in range(1, 9)))),
        adapt(gases, [f'alchemy_{name}{tier}_gas' for name in ('gnome', 'sylph', 'undine', 'salamander')
                      for tier in ('', '4')]),
        # The fast Cycle of Blossoms Solvent waits for Star Stone blocks, and Soul Jade infiltration for the
        # refining line that purifies its dust.
        adapt(source_b, ('final_purifier',))))
    ars = adapt(source_a, ('wilden_essence_1', 'blaze_rod'), '    ')
    herbs = adapt(source_a, ('alchemy_herbs_ingot',), '    ')
    eye = adapt(source_a, ('alchemy_ender_eye',), '    ')
    animium = adapt(source_a, ('spirit_fragment',)).replace('ExtraBotanyItems.spiritFragment', 'spiritFragment')
    template = (SCRIPT / 'templates/alchemy.java.in').read_text(encoding='utf-8')
    return (template.replace('@REVISION@', REVISION).replace('@RECIPES@', recipes).replace('@ARS@', ars)
            .replace('@HERBS@', herbs).replace('@EYE@', eye)
            .replace('@ANIMIUM@', '\n'.join('    ' + line for line in animium.splitlines())))


def native_magic_recipes():
    """Emit the upstream recipes that run in native Botania blocks, guarded by the mods they use."""
    source = (GTO / 'data/recipe/magic/BotaniaRecipes.java').read_text(encoding='utf-8')
    out = Outputs(CORE, 'port_magic_native')
    recipes = CORE / 'src/main/resources/data/gtoceum_core/recipe'
    match = re.search(r'ElfExchangeRecipe\("colorful_mystical_flower", new ItemStack\(BotaniaItems.fertilizer, (\d+)\), '
                      r'new ItemStack\(COLORFUL_MYSTICAL_FLOWER, (\d+)\)\);', source)
    if not match:
        raise ValueError('Missing upstream Colorful Mystical Flower elven trade')
    out.json(recipes / 'elven_trade/colorful_mystical_flower.json', {
        'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'botania'}],
        'type': 'botania:elven_trade',
        'ingredients': ['botania:fertilizer'] * int(match[1]),
        'output': [{'id': 'gtoceum_core:colorful_mystical_flower', 'count': int(match[2])}],
    })
    # The first Gaiasteel comes from the native plate, so that the Mana Condenser has its catalyst fluid.
    match = re.search(r'TAgglomerationRecipe\("gaiasteel_ingot", (\d+), new ItemStack\(ChemicalHelper\.getItem\(ingot, '
                      r'Gaiasteel\), (\d+)\),\s*new Ingredient\[\] \{(.*?)\}\);', source, re.S)
    if not match:
        raise ValueError('Missing upstream Gaiasteel Terrestrial Agglomeration recipe')
    ingredients = []
    tokens = re.findall(r'Ingredient\.of\((MythicBotanyItems\.\w+|ChemicalHelper\.getItem\(ingot, \w+\))\)', match[3])
    if len(tokens) != match[3].count('Ingredient.of('):
        raise ValueError('Review changed Gaiasteel ingredient forms')
    for token in tokens:
        if rune := re.fullmatch(r'MythicBotanyItems\.(\w+)Rune', token):
            ingredients.append(f'masterfulbotany:{rune[1]}_rune')  # Mythic Botany's realm runes
        elif metal := re.fullmatch(r'ChemicalHelper\.getItem\(ingot, (Alfsteel|Runerock)\)', token):
            ingredients.append({'Alfsteel': 'masterfulbotany:alfsteel_ingot', 'Runerock': 'gtoceum_core:runerock_ingot'}[metal[1]])
        else:
            raise ValueError(f'Unmapped Gaiasteel ingredient: {token}')
    if len(ingredients) != 15:
        raise ValueError(f'Review changed Gaiasteel ingredients: {ingredients}')
    # The station's GregTech recipe is terra_plate/gaiasteel_ingot, and would replace a native one of that name.
    out.json(recipes / 'terrestrial_agglomeration/gaiasteel_ingot.json', {
        'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': mod} for mod in ('botania', 'masterfulbotany')],
        'type': 'botania:terra_plate',
        'mana': int(match[1]),
        'ingredients': ingredients,
        'result': {'id': 'gtoceum_core:gaiasteel_ingot', 'count': int(match[2])},
    })
    # Enchantments are data, so only a JSON recipe can ask for enchanted books.
    source = (GTO / 'data/recipe/magic/MagicRecipesA.java').read_text(encoding='utf-8')
    match = re.search(r'ASSEMBLER_RECIPES\.builder\("heretical_mechanical_casing"\)(.*?)\.save\(\)', source, re.S)
    enchantments = re.findall(r'getEnchantedBookByEnchantmentId\("([a-z_:]+)", 1\)', match[1])
    casing = re.search(r'ORIGINAL_BRONZE_CASING, (\d+)\).*HERETICAL_MECHANICAL_CASING, (\d+)\).*Aether\.getFluid\(LIQUID, (\d+)\)\)'
                       r'\s*\.duration\((\d+)\)\s*\.MANAt\((\d+)\)', match[1], re.S)
    if len(enchantments) != 8 or not casing:
        raise ValueError('Review changed Heretical Mechanical Casing recipe')
    bronze, made, aether, duration, power = map(int, casing.groups())
    books = [re.sub('^apotheosis:', 'apothic_enchanting:', name).replace(':exploitation', ':worker_exploitation')
             for name in enchantments]
    out.json(recipes / 'assembler/heretical_mechanical_casing.json', {
        'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': mod} for mod in ('apothic_enchanting', 'farmersdelight')],
        'type': 'gtceu:assembler',
        'duration': duration,
        'inputs': {
            'gtceu:item': [{'content': {'ingredient': {
                'neoforge:ingredient_type': 'neoforge:components', 'items': 'minecraft:enchanted_book',
                'components': {'minecraft:stored_enchantments': {book: 1}}}}} for book in books] + [
                {'content': {'ingredient': 'gtoceum_core:original_bronze_casing', 'count': bronze}}],
            'gtceu:fluid': [{'content': {'ingredient': 'gtoceum_core:liquid_aether', 'amount': aether}}],
        },
        'outputs': {'gtceu:item': [{'content': {'ingredient': 'gtoceum_core:heretical_mechanical_casing', 'count': made}}]},
        'tickInputs': {'gtceu:eu': [{'content': power}]},
    })
    out.close()


def mana_crystal_recipes():
    source = (GTO / 'data/recipe/magic/MagicRecipesB.java').read_text(encoding='utf-8')
    recipes = magic_recipe_slice(source, ('vacuum_mana_liquid', 'mana_crystal_seed', 'mana_crystal',
                                         'mana_crystal_to_mana_crystal_seed'))
    recipes, heat_checks = re.subn(r'(\.blastFurnaceTemp\(\d+\))',
                                   r'\1\n                .addData(REQUIRE_COIL_HEAT, true)', recipes)
    if heat_checks != 1:
        raise ValueError('Review changed Mana Crystal coil heat requirement')
    archwood = (GTO / 'data/recipe/magic/MagicRecipesC.java').read_text(encoding='utf-8')
    species = re.findall(r'archwoodDistillationRecipe\("(\w+)", getArchwoodIngredient\("\1"\), (\w+)\);', archwood)
    batches = re.findall(r'WOOD_DISTILLATION_RECIPES\.builder\(name \+ "([^"]+)"\)(.*?)\.save\(\);', archwood, re.S)
    if len(species) != 4 or len(batches) != 3:
        raise ValueError('Review changed upstream archwood distillation variants')
    conversions = '\n'.join(f'        archwoodDistillationRecipe("{wood}", {element}.get());' for wood, element in species)
    distillation = []
    for suffix, body in batches:
        distillation.append(f'        WOOD_DISTILLATION_RECIPES.recipeBuilder(CoreRecipes.id(name + "{suffix}"))'
                            + body.replace('TagPrefix.dust', 'dust').rstrip()
                            + '\n                .save(CoreRecipes.output());')
    template = (SCRIPT / 'templates/mana_crystal.java.in').read_text(encoding='utf-8')
    return (template.replace('@REVISION@', REVISION).replace('@ARCHWOODS@', conversions)
            .replace('@DISTILLATION_RECIPES@', '\n\n'.join(distillation)).replace('@CRYSTAL_RECIPES@', recipes))


def source_catalyst_recipes():
    source = (GTO / 'data/recipe/magic/MagicRecipesB.java').read_text(encoding='utf-8')
    recipes = magic_recipe_slice(source, ('source_energy_extract', 'origin_core_energy_body',
                                         'source_energy_catalyst_embryo', 'source_energy_catalyst_crystal'))
    template = (SCRIPT / 'templates/source_catalyst.java.in').read_text(encoding='utf-8')
    return template.replace('@REVISION@', REVISION).replace('@RECIPES@', recipes)


def leyline_catalyst_recipes():
    """The forward routes to the star vein, soul thought and remnant erosion catalysts that Runerock Nanites use.

    Their shard, waste and inactive-dust recycling waits for the refining line that produces those inputs."""
    source = (GTO / 'data/recipe/magic/MagicRecipesB.java').read_text(encoding='utf-8')
    recipes = magic_recipe_slice(source, (
        'REACTION_FURNACE:star_vein_fusion', 'ARC_GENERATOR:star_vein_fusion', 'remnant_erosion_activate',
        'star_vein_base', 'star_vein_active', 'star_vein_catalyst_precursor', 'star_vein_catalyst',
        'soul_thought_condensate', 'anchored_soul_core', 'soul_thought_catalyst_embryo', 'soul_thought_catalyst_core',
        'remnant_energy_adsorber', 'remnant_erosion_catalyst_embryo'))
    template = (SCRIPT / 'templates/leyline_catalyst.java.in').read_text(encoding='utf-8')
    return template.replace('@REVISION@', REVISION).replace('@RECIPES@', recipes)


def mana_condenser_recipes():
    """GTOCore's Mana Condenser recipes and controller. Gaia ingots still need Life Essence from the Guardian."""
    botania = (GTO / 'data/recipe/magic/BotaniaRecipes.java').read_text(encoding='utf-8')
    items = {
        'BotaniaItems.elfQuartz': 'botania:quartz_elven', 'BotaniaItems.elementium': 'botania:elementium_ingot',
        'BotaniaItems.pixieDust': 'botania:pixie_dust', 'BotaniaItems.dragonstone': 'botania:dragonstone',
        'BotaniaItems.lifeEssence': 'botania:life_essence', 'BotaniaItems.enderAirBottle': 'botania:ender_air_bottle',
        'ItemsRegistry.SOURCE_GEM': 'ars_nouveau:source_gem',
        'ItemsRegistry.MANIPULATION_ESSENCE': 'ars_nouveau:manipulation_essence',
    }

    def adapt(text):
        text = re.sub(r'\.inputItems\("(?:mythicbotany|botania)(:[a-z_]+)"', lambda m: '.inputItems(item("'
                      + ('masterfulbotany' if 'mythic' in m[0] else 'botania') + m[1] + '")', text)
        text = re.sub(r'\bMythicBotanyItems\.(\w+)Rune\b', lambda m: f'item("masterfulbotany:{m[1]}_rune")', text)
        text = re.sub(r'ExtraBotanyItems\.the([A-Z]\w*)', lambda m: f'item("extrabotany:the_{m[1].lower()}")', text)
        for field, id in items.items():
            text = text.replace(field, f'item("{id}")')
        # Mana recipes do not overclock here, so the Helheim rune's per-overclock saving has nothing to act on.
        text = re.sub(r'\.chancedInput\((item\("[a-z_:]+"\)), Chance\.of\((\d+)\)\.dropPerOverclock\(\d+\)\)',
                      r'.chancedInput(new ItemStack(\1), \2)', text)
        text = re.sub(r'\.notConsumableFluid\((\w+(?:\.\w+)?), (\d+)\)', r'.notConsumableFluid(\1.getFluid(\2))', text)
        if re.search(r'\b(?:BotaniaItems|MythicBotanyItems|ExtraBotanyItems|ItemsRegistry|Chance)\b|"[a-z_]+:[a-z_]+"(?!\))', text):
            raise ValueError('Review unmapped upstream Mana Condenser input')
        return text

    def indent(text):
        return '\n'.join('    ' + line for line in text.splitlines())

    recipes = adapt(magic_recipe_slice(botania, ['MANA_CONDENSER:' + name for name in (
        'enriched_naquadah_trinium_europium_duranide', 'ruthenium_trinium_americium_neutronate', 'nether_star',
        'terrasteel_ingot', 'alfsteel_ingot', 'gaiasteel_ingot', 'gaia_ingot', 'aerialite_ingot', 'the_universe')]))
    ars = adapt(magic_recipe_slice(botania, ['MANA_CONDENSER:thaumium_ingot']))
    # The controller and the Elementium Casing its structure needs, made with as much EU as GTOCore spends mana.
    controller = magic_recipe_slice((GTO / 'data/recipe/magic/MagicRecipesA.java').read_text(encoding='utf-8'),
                                    ['ASSEMBLER:mana_condenser', 'ASSEMBLER:elementium_casing'])
    controller = adapt(controller.replace('ManaMultiBlock.MANA_CONDENSER', 'MagicMultiblocks.MANA_CONDENSER')
                       .replace('ManaMachine.MANA_HULL[GTValues.IV]', 'ManaMachine.MANA_HULL[IV]'))
    if controller.count('.MANAt(128)') != 1 or controller.count('.MANAt(16)') != 1:
        raise ValueError('Review the upstream Mana Condenser controller and casing costs')
    controller = controller.replace('.MANAt(128)', '.EUt(VA[HV])').replace('.MANAt(16)', '.EUt(16)')

    eyes = re.search(r'String\[\] EndremEyes = \{(.*?)\};\s*String\[\] EndremEyes_input = \{(.*?)\};\s*'
                     r'for \(int i = 0; i < EndremEyes\.length; i\+\+\) \{\s*MANA_CONDENSER_RECIPES\.builder\(EndremEyes\[i\]\)\s*'
                     r'\.inputItems\(GTItems\.QUANTUM_EYE\)\s*\.inputItems\(EndremEyes_input\[i\]\)\s*'
                     r'\.outputItems\("endrem:" \+ EndremEyes\[i\]\)\s*\.duration\((\d+)\)\s*\.MANAt\((\d+)\)', botania, re.S)
    if not eyes:
        raise ValueError('Review the upstream End Remastered eye recipes')
    names, inputs = (re.findall(r'"([a-z_:]+)"', eyes[i]) for i in (1, 2))
    if len(names) != len(inputs) or dict(zip(names, inputs)).get('cold_eye') != 'ad_astra:ice_shard':
        raise ValueError('Review the upstream End Remastered eye inputs')
    eye_recipes = '\n'.join(
        f'            MANA_CONDENSER_RECIPES.recipeBuilder(CoreRecipes.id("{name}"))\n'
        f'                    .inputItems(GTItems.QUANTUM_EYE).inputItems(item("{input}"))\n'
        f'                    .outputItems(item("endrem:{name}")).duration({eyes[3]}).MANAt({eyes[4]})'
        f'.save(CoreRecipes.output());'
        for name, input in zip(names, inputs) if not input.startswith('ad_astra:'))
    template = (SCRIPT / 'templates/mana_condenser.java.in').read_text(encoding='utf-8')
    return (template.replace('@REVISION@', REVISION).replace('@RECIPES@', controller + '\n\n' + recipes)
            .replace('@ARS@', indent(ars)).replace('@EYES@', eye_recipes))


def leyline_processing_recipes():
    source = (GTO / 'data/recipe/magic/MagicRecipesB.java').read_text(encoding='utf-8')
    recipes = []
    for material in ('origin_core_crystal', 'star_blood_crystal', 'soul_jade_crystal', 'remnant_spirit_stone'):
        for recipe_type, suffix in (('CHEMICAL_BATH', 'crushed_ore_to_purified_ore'),
                                    ('ELECTROMAGNETIC_SEPARATOR', 'pure_dust_to_dust')):
            name = material + '_' + suffix
            start = f'{recipe_type}_RECIPES.recipeBuilder("{name}")'
            match = re.search(re.escape(start) + r'.*?\.save\(\);', source, re.S)
            if not match:
                raise ValueError(f'Missing upstream leyline recipe: {name}')
            recipe = '\n'.join('        ' + line[16:] if i else '        ' + line
                               for i, line in enumerate(match[0].splitlines()))
            recipe = recipe.replace(f'"{name}"', f'CoreRecipes.id("{name}")', 1)
            recipe = re.sub(r'Chance\.of\((\d+)\)(?:\.risePerOverclock\(\d+\))?', r'\1', recipe)
            recipe = re.sub(r'(\.chancedOutput\()(\w+\.asItem\(\))', r'\1new ItemStack(\2)', recipe)
            recipes.append(recipe.replace('.save();', '.save(CoreRecipes.output());'))
    template = (SCRIPT / 'templates/leyline_processing.java.in').read_text(encoding='utf-8')
    return template.replace('@REVISION@', REVISION).replace('@RECIPES@', '\n\n'.join(recipes))


def industrial_altar_recipes():
    source = (GTO / 'data/recipe/magic/BotaniaRecipes.java').read_text(encoding='utf-8')
    inputs = {
        'BotaniaItems.elementium': 'item("botania:elementium_ingot")',
        'ExtraBotanyItems.gildedPotatoMashed': 'item("extrabotany:gilded_potato_mashed")',
        'ExtraBotanyItems.spiritFragment': 'item("extrabotany:spirit_fragment")',
        'ExtraBotanyItems.nightmareFuel': 'item("extrabotany:nightmare_fuel")',
        'Items.POTATO': 'Items.POTATO', 'Items.GOLD_NUGGET': 'Items.GOLD_NUGGET',
    }
    batches = []
    for name in ('gilded_potato', 'photonium_ingot', 'shadowium_ingot'):
        match = re.search(r'IndustrialAltarRecipe2\("' + name + r'", (\d+), new ItemStack\(\w+\.\w+'
                          r'(?:, (\d+))?\), new Item\[\] \{ ([^}]+) \}\);', source)
        if not match or int(match[1]) % 50:
            raise ValueError(f'Review changed upstream industrial altar batch: {name}')
        ingredients = collections.Counter(match[3].split(', '))
        batches.extend([
            f'        INDUSTRIAL_ALTAR_RECIPES.recipeBuilder(CoreRecipes.id("{name}"))',
            '                .inputItems(item("botania:livingrock"), 4)',
            *(f'                .inputItems({inputs[key]}, {count * 4})' for key, count in ingredients.items()),
            f'                .outputItems(item("extrabotany:{name}"), {int(match[2] or 1) * 4})',
            f'                .circuitMeta(1).duration(300).MANAt({int(match[1]) // 50}).save(CoreRecipes.output());',
        ])
    template = (SCRIPT / 'templates/industrial_altar.java.in').read_text(encoding='utf-8')
    return template.replace('@REVISION@', REVISION).replace('@BATCHES@', '\n'.join(batches))


def laureril_recipes():
    # Reuse the reference Terra Plate conversion. The GT infuser handles it until a separate plate is ported.
    botania = (GTO / 'data/recipe/magic/BotaniaRecipes.java').read_text(encoding='utf-8')
    match = re.search(r'^            TERRA_PLATE_RECIPES\.builder\("thaumium_ingot"\).*?\.save\(\);', botania, re.M | re.S)
    if not match:
        raise ValueError('Missing upstream Thaumium recipe')
    thaumium = '\n'.join(line[4:] for line in match[0].splitlines())
    thaumium = (thaumium.replace('TERRA_PLATE_RECIPES.builder("thaumium_ingot")',
                                'MANA_INFUSER_RECIPES.recipeBuilder(CoreRecipes.id("thaumium_ingot"))')
                .replace('ingot, Livingsteel', 'ingot, GTOMaterials.Livingsteel')
                .replace('ingot, OriginalBronze', 'ingot, GTOMaterials.OriginalBronze')
                .replace('ItemsRegistry.SOURCE_GEM', 'sourceGem')
                .replace('ItemsRegistry.MANIPULATION_ESSENCE', 'manipulation')
                .replace('.save();', '.save(CoreRecipes.output());'))
    ars = (GTO / 'data/recipe/magic/ArsNouveauRecipes.java').read_text(encoding='utf-8')
    match = re.search(r'MultiblockImbuementRecipe\((\d+, true, "enchanting_laureril_ingot",.*?)\);', ars, re.S)
    if not match:
        raise ValueError('Missing upstream Laureril perfusion recipe')
    circuit, _, name, reagent, result, cost, pedestals, fluids = split_args(match[1])
    pattern = r'ChemicalHelper\.getItem\((plate|ingot), (?:GTOMaterials\.)?(\w+)\)'
    materials = re.findall(pattern, reagent + pedestals)
    result_material = re.search(pattern, result)
    if len(materials) != 5 or result_material is None or fluids.strip() != 'new FluidStack[0]' or int(cost) % 25:
        raise ValueError('Upstream Laureril perfusion recipe changed; review its port')
    output_prefix, output_material = result_material.groups()
    perfusion = '\n'.join([
        f'        INFUSER_CORE_RECIPES.recipeBuilder(CoreRecipes.id({name}))',
        *(f'                .inputItems({prefix}, GTOMaterials.{material})' for prefix, material in materials),
        f'                .circuitMeta({circuit}).outputItems({output_prefix}, GTOMaterials.{output_material})',
        f'                .duration(25).MANAt({int(cost) // 25}).save(CoreRecipes.output());',
    ])
    template = (SCRIPT / 'templates/laureril.java.in').read_text(encoding='utf-8')
    return template.replace('@REVISION@', REVISION).replace('@THAUMIUM@', thaumium).replace('@PERFUSION@', perfusion)


def loader(known):
    calls = '\n'.join(f'        {target_class(e.replace(".", "/") + ".java").rsplit(".", 1)[1]}.init();'
                      for e in ENTRY_POINTS)
    imports = '\n'.join(f'import {target_class(e.replace(".", "/") + ".java")};' for e in ENTRY_POINTS if '.' in e)
    return f'''// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at {REVISION}:
// the GTOCore recipe loaders in src/main/java/com/gtocore/data/Data.java (commonInit)
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Generated by scripts/core-port/port_recipes.py. Runs the GTOCore recipe loaders the core has ported, in GTOCore's
//   order. GregTech's own loaders run in GregTech Modern 8, before addons add theirs.
package dev.gtoceum.core.data.recipe;

{imports}

public final class CoreRecipeLoader {{

    private CoreRecipeLoader() {{}}

    public static void init() {{
{calls}
    }}
}}
'''


def finish(p):
    if p.source in (LAURERIL, ALTAR, LEYLINE, MANA_CRYSTAL, SOURCE_CATALYST, LEYLINE_CATALYST, MANA_CONDENSER, ALCHEMY):
        write_changed(p.path, p.text)  # Curated templates credit their upstream sources.
        return
    removed = collections.Counter('recipe' if d.startswith('recipe ') else 'other' for _, d in p.removed)
    header = HEADER.format(revision=REVISION, source=p.source)
    if p.removed:
        what = ' and '.join(f'{n} {kind}{"s" if n != 1 else ""}' if kind == 'recipe' else
                            f'{n} other statement{"s" if n != 1 else ""}' for kind, n in sorted(removed.items(),
                                                                                                  reverse=True))
        header += LEFT_OUT.format(what=what)
    # Ars imports can outlive recipes removed during the compile-and-prune pass.
    for registry in ('ItemsRegistry', 'BlockRegistry'):
        pattern = rf'^import com\.hollingsworth\.arsnouveau\.setup\.registry\.{registry};\n'
        body = re.sub(pattern, '', p.text, flags=re.M)
        if body != p.text and not re.search(rf'\b{registry}\b', Source(body).masked):
            p.text = body
    p.text = header + p.text
    write_changed(p.path, p.text)


def report(ported):
    by_reason = collections.defaultdict(list)
    for p in ported:
        for why, description in p.removed:
            by_reason[why].append((p.source, description))
    total = sum(len(v) for v in by_reason.values())
    recipes = sum(1 for v in by_reason.values() for _, d in v if d.startswith('recipe '))
    lines = ['# GTOCore recipes left out', '',
             'Generated by `scripts/core-port/port_recipes.py`. Its ported loaders leave out the statements below, '
             'until what they use is ported. Rerunning the script after a port brings back what now compiles.', '',
             'The curated Laureril slice of `ArsNouveauRecipes`, `BotaniaRecipes` and `MagicRecipesA` is emitted as '
             '`magic/LaurerilRecipes.java`. Three Industrial Altar batches are emitted as `magic/IndustrialAltarRecipes.java`. '
             'Eight ore-processing recipes from `MagicRecipesB` are emitted as `magic/LeylineProcessingRecipes.java`.',
             'The Mana Crystal and Source Energy Catalyst Crystal chains are emitted as `magic/ManaCrystalRecipes.java` '
             'and `magic/SourceCatalystRecipes.java`. The star vein, soul thought and remnant erosion catalysts are '
             'emitted as `magic/LeylineCatalystRecipes.java`. The Mana Condenser and its recipes are emitted as '
             '`magic/ManaCondenserRecipes.java`.',
             'The first Alchemy Cauldron recipes are emitted as `magic/AlchemyRecipes.java` alongside the native flower trade.',
             '`ArsNouveauRecipes`, `BotaniaRecipes`, `MagicRecipesA` and `MagicRecipesB` are otherwise ported like any '
             'other loader. Recipes the files above already have are not repeated. A datapack recipe makes Heretical '
             'Mechanical Casings, because only JSON can name enchanted books.', '',
             f'{recipes} recipes and {total - recipes} other statements are left out, by what they are missing:', '']
    for why, items in sorted(by_reason.items(), key=lambda kv: (-len(kv[1]), kv[0])):
        lines.append(f'## {why}')
        lines.append('')
        files = collections.defaultdict(list)
        for source, description in items:
            files[source].append(description)
        for source, descriptions in sorted(files.items()):
            lines.append(f'- `{source}`: ' + '; '.join(f'`{d}`' for d in descriptions))
        lines.append('')
    write_changed(REPORT, '\n'.join(lines))


def main():
    global CLASSPATH, RESEARCH_IDS
    RESEARCH_IDS = port_research.generate(GTO, CORE_JAVA / 'dev/gtoceum/core/api/research/ResearchBranches.java', REVISION)
    CLASSPATH = classpath()
    write_data_keys()
    index = class_index(CLASSPATH)
    known = {fqn for names in index.values() for fqn in names}
    ported = [Ported(source, port(source, index, known)) for source in SOURCES]
    guarded = {'classified/Polarizer.java': 'magnetized_mana_cookie',
               'classified/Vanilla.java': 'mana_beam_assembler'}
    for p in ported:
        if p.source in guarded:
            # The standalone pack has no Botania items. StarterMagicRecipes guards these conversions.
            spans = port_magic.spans(p.text, [(guarded[p.source], None)], set())
            if len(spans) != 1:
                raise ValueError(f'Review the {guarded[p.source]} recipe')
            p.remove([spans[0][0]], [None])
            p.removed.pop()  # Registered by StarterMagicRecipes.
        for name in HAND_PORTED.get(p.source, ()):
            spans = port_magic.spans(p.text, [(re.escape(name), None)], set())
            if len(spans) != 1:
                raise ValueError(f'Review the hand-ported recipe {name} in {p.source}')
            p.remove([spans[0][0]], [None])
            p.removed.pop()  # Registered by common/recipe/TradeRecipes.
        remove_absent_mods(p)
    laureril = Ported(LAURERIL, laureril_recipes())
    ported.append(laureril)  # Already guarded with runtime registry checks for the three magic mods.
    altar = Ported(ALTAR, industrial_altar_recipes())
    ported.append(altar)
    leyline = Ported(LEYLINE, leyline_processing_recipes())
    ported.append(leyline)
    mana_crystal = Ported(MANA_CRYSTAL, mana_crystal_recipes())
    source_catalyst = Ported(SOURCE_CATALYST, source_catalyst_recipes())
    leyline_catalyst = Ported(LEYLINE_CATALYST, leyline_catalyst_recipes())
    mana_condenser = Ported(MANA_CONDENSER, mana_condenser_recipes())
    alchemy = Ported(ALCHEMY, alchemy_recipes())
    ported.extend((mana_crystal, source_catalyst, leyline_catalyst, mana_condenser, alchemy))
    curated = {key for p in ported if p.source.startswith('magic/')
               for key in re.findall(r'\b([A-Z_]+)_RECIPES\.recipeBuilder\(CoreRecipes\.id\("(\w+)"\)', p.text)}
    magic = [port_magic.leave_out(Ported(source, port(source, index, known)), curated) for source in port_magic.SOURCES]
    ported.extend(magic)
    loader_path = OUT / 'CoreRecipeLoader.java'
    ported.append(Ported('CoreRecipeLoader.java', loader(known)))
    compile_and_remove(ported)
    for p in magic:
        p.text = port_magic.guard(p.text)
    if laureril.removed:
        raise ValueError(f'A required Laureril recipe failed to compile: {laureril.removed}')
    if altar.removed:
        raise ValueError(f'A required Industrial Altar recipe failed to compile: {altar.removed}')
    if leyline.removed:
        raise ValueError(f'A required leyline recipe failed to compile: {leyline.removed}')
    for required in (mana_crystal, source_catalyst, leyline_catalyst, mana_condenser, alchemy):
        if required.removed:
            raise ValueError(f'A required recipe in {required.source} failed to compile: {required.removed}')
    current = {p.path for p in ported}
    for old in OUT.rglob('*.java'):
        if old not in current:
            old.unlink()
    for p in ported:
        p.path.parent.mkdir(parents=True, exist_ok=True)
    loader_port = ported.pop()
    write_changed(loader_path, loader_port.text)
    for p in ported:
        finish(p)
    native_magic_recipes()
    report(ported)
    recipes = sum(1 for p in ported for _, d in p.removed if d.startswith('recipe '))
    print(f'{len(ported)} files; {recipes} recipes and '
          f'{sum(len(p.removed) for p in ported) - recipes} other statements left out')
    if loader_port.removed:
        print('Loader calls left out:', loader_port.removed)


CLASSPATH = []
if __name__ == '__main__':
    main()
