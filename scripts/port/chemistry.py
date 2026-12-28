# SPDX-License-Identifier: MIT
"""Bind GTOCore's chemical references to native GT8 materials during conversion."""
import re
from functools import cache

from workspace import ROOT

from port.java import add_import

INDUSTRIAL = ('gelid_cryotheum', 'blazing_pyrotheum', 'cryo_fuel', 'nutrient_distillation',
              'hootch', 'fire_water', 'cloud_seed', 'cloud_seed_concentrated')
MAGICAL = ('dew_of_the_void', 'vapor_of_levity', 'xp_juice', 'liquid_sunshine')


JAVA = ROOT / 'mods/gregtech-chemistry/src/main/java/cc/aoii/chemistry'
SHARED_FLAGS = ('GENERATE_CATALYST', 'GENERATE_ION_MEMBRANE', 'GENERATE_TINY_DUST', 'GENERATE_SMALL_DUST',
                'GENERATE_FIBER', 'HAS_NANOSCALE_FORM', 'FLUID_TIER_EXCLUSIVE')
MATERIAL = re.compile(r'(?m)^        (\w+) = material\("([a-z0-9_]+)", [^;]*?;')


@cache
def equipment():
    """The component declarations double as registry names and localization keys."""
    source = (JAVA / 'machine/ChemicalEquipment.java').read_text()
    result = {}
    for kind, section in re.findall(r'public enum (Casing|Glass|Component) \{([^;]+);', source):
        for field in re.findall(r'(?m)^        ([0-9A-Z_]+)', section):
            result[field] = kind
    if set(result.values()) != {'Casing', 'Glass', 'Component'}:
        raise ValueError('Check Chemistry equipment declarations')
    return result


def bind_equipment(field, path, expression):
    kind = equipment().get(field)
    if not kind:
        return expression
    if field.lower() != path:
        raise ValueError(f'Check Chemistry component ID for {field}')
    params = 'REGISTRATE, GLASSMAP' if kind == 'Glass' else 'REGISTRATE'
    return f'ChemicalEquipment.{kind}.{field}.register({params})'


@cache
def process_types():
    """Use the limits from the same definitions the standalone controllers use."""
    text = (JAVA / 'recipe/ChemicalProcess.java').read_text()
    entries = re.findall(r'(?m)^    (\w+)\("(\w+)", (ELECTRIC|MULTIBLOCK), IO\.(\w+), ([0-9, ]+)\)[,;]', text)
    if not entries:
        raise ValueError('Missing Chemistry process declarations')
    return {f'{name}_RECIPES': (path, group, power, sizes) for name, path, group, power, sizes in entries}


@cache
def catalog():
    """The addon is authoritative. GTOCore's fields point at the same registered entries."""
    fields = {}
    for file in sorted((JAVA / 'material').glob('*.java')):
        for field, path in re.findall(r'\bMaterialRegistryEntry (\w+) = OWNER\.material\("([a-z0-9_]+)"',
                                      file.read_text()):
            if field in fields:
                raise ValueError(f'Duplicate chemical field {field}')
            fields[field] = file.stem, path
    if not fields:
        raise ValueError('GregTech Chemistry is missing. Initialize the submodule.')
    return fields


def bind_materials(text, bound):
    imports = set()

    def bind(match):
        field, key = match.groups()
        if field not in catalog():
            return match[0]
        group, path = catalog()[field]
        if key != path or field in bound:
            raise ValueError(f'Review Chemistry material {field}: {key} / {path}')
        bound.add(field)
        imports.add(group)
        return f'        {field} = {group}.{field};'

    text = MATERIAL.sub(bind, text)
    for name in sorted(imports):
        text = add_import(text, f'cc.aoii.chemistry.material.{name}')
    return text


def bind_flags(text):
    text = add_import(text, 'cc.aoii.chemistry.material.ChemicalFlags')
    for field in SHARED_FLAGS:
        text, count = re.subn(rf'(public static final MaterialFlag {field} = )[^;]+;',
                              rf'\1ChemicalFlags.{field};', text)
        if count != 1:
            raise ValueError(f'Review Chemistry flag {field}')
    return text


def industrial_sprites():
    """The licensed sprite files stay in Core. Chemistry selects them when Core is installed."""
    for name in INDUSTRIAL:
        if name in {'gelid_cryotheum', 'blazing_pyrotheum', 'cryo_fuel'}:
            yield f'block/fluid/{name}'
            yield f'block/fluid/{name}_flow'
        else:
            yield f'block/fluid/fluid_{name}_still'
            yield f'block/fluid/fluid_{name}_flowing'


def bind_fluids(text):
    """Both the old deferred registers and Registrate fluid entries referred to the source."""
    if 'GTOFluidStorageKey' in text:
        text = text.replace('dev.gtoceum.core.common.data.GTOFluidStorageKey', 'cc.aoii.chemistry.fluid.ChemicalPhases')
        text = text.replace('GTOFluidStorageKey.', 'ChemicalPhases.')
        if 'ChemicalPhases.' in text and 'import cc.aoii.chemistry.fluid.ChemicalPhases;' not in text:
            text = add_import(text, 'cc.aoii.chemistry.fluid.ChemicalPhases')
    text = re.sub(r'(?:\((?:net\.minecraft\.world\.level\.material\.)?Fluid\) )?'
                  r'((?:dev\.gtoceum\.core\.common\.data\.)?GTOFluids\.[A-Z_0-9]+)'
                  r'\.(?:get\(\)(?:\.getSource\(\))?|getSource\(\))', r'\1.getFluid()', text)
    text = re.sub(r'(GTOFluids\.[A-Z_0-9]+)::get(?:Source)?\b', r'\1::getFluid', text)
    if 'gtoceum_core:' in text:
        chemicals = {path for _, path in catalog().values()}
        text = re.sub(r'gtoceum_core:([a-z0-9_]+)', lambda m: 'gregtech_chemistry:' + m[1]
                      if m[1] in chemicals else m[0], text)
    for name in INDUSTRIAL:
        text = text.replace(f'GTOFluids.{name.upper()}', f'ChemicalMaterials.{name.upper()}')
        text = text.replace(f'gtoceum_core:{name}', f'gregtech_chemistry:{name}')
    text = text.replace('dev.gtoceum.core.common.data.ChemicalMaterials.', 'cc.aoii.chemistry.material.ChemicalMaterials.')
    if re.search(r'(?<!\.)\bChemicalMaterials\.', text) and 'import cc.aoii.chemistry.material.ChemicalMaterials;' not in text:
        text = add_import(text, 'cc.aoii.chemistry.material.ChemicalMaterials')
    if 'GTOFluids.' not in text:
        text = text.replace('import dev.gtoceum.core.common.data.GTOFluids;\n', '')
    return text


# Addon entry points replace each group in the same position in the progression loader.
# Mixed loaders keep their pack-only recipes. No second recipe list lives in the converter.
PROCESSES = {
    'processing/BrineRecipes.java': 'BrineProcessing',
    'processing/MembraneMaterialRecipes.java': 'MembraneProcessing',
    'processing/PlatGroupMetals.java': 'PlatinumGroup',
    'processing/Lanthanidetreatment.java': 'RareEarthProcessing',
    'classified/ChemicaRreactor.java': 'ChemicalReactions',
    'classified/ChemicalBath.java': 'ChemicalBaths',
    'classified/ChemicalVaporDepositio.java': 'VaporDeposition',
    'classified/Electrolyzer.java': 'Electrolysis',
    'classified/Cracking.java': 'Cracking',
    'classified/Distillery.java': 'Distillation',
    'classified/WaterPurificationPlant.java': 'WaterPurification',
    'classified/PetrochemicalPlant.java': 'Petrochemistry',
    'classified/PolymerizationReactor.java': 'Polymerization',
    'classified/ReactionFurnace.java': 'ReactionFurnace',
    'classified/FuelRefining.java': 'FuelRefining',
    'classified/DissolutionTreatment.java': 'Dissolution',
    'classified/Dehydrator.java': 'Dehydration',
    'classified/Evaporation.java': 'Evaporation',
    'classified/GasCompressor.java': 'GasCompression',
    'classified/ElectroPlating.java': 'Electroplating',
    'classified/Centrifuge.java': 'Centrifugation',
    'classified/Autoclave.java': 'Autoclaving',
    'classified/Fermenting.java': 'Fermentation',
    'classified/FluidHeater.java': 'Heating',
    'classified/Mixer.java': 'Mixing',
    'processing/NaquadahProcess.java': 'NaquadahProcessing',
    'processing/StoneDustProcess.java': 'MineralSeparation',
    'generated/PetrochemRecipes.java': 'SteamCracking',
}
RETIRED_LOADERS = {
    'processing/BrineRecipes.java',
    'classified/Cracking.java',
    'classified/WaterPurificationPlant.java',
    'classified/PetrochemicalPlant.java',
    'classified/PolymerizationReactor.java',
    'classified/Evaporation.java',
    'classified/GasCompressor.java',
    'generated/PetrochemRecipes.java',
}
PROCESS_CALL = re.compile(r'book\.recipe\(([A-Z_0-9]+_RECIPES), "([a-z0-9_./-]+)"\)')
PACK_RECIPE = re.compile(r'(?m)^        ([A-Z_0-9]+_RECIPES)\.recipeBuilder\(CoreRecipes\.id\("([a-z0-9_./-]+)"\)\)'
                         r'\s*\.[^;]+?\.save\(CoreRecipes\.output\(\)\);\n?')


def bind_processes(text, classified):
    for source, group in PROCESSES.items():
        if classified != source.startswith('classified/'):
            continue
        name = source.rsplit('/', 1)[1].removesuffix('.java')
        call = f'        {name}.init();'
        if text.count(call) != 1:
            raise ValueError(f'Expected one {name} call in the progression loader')
        target = f'        cc.aoii.chemistry.recipe.{group}.register(CoreChemistry.book());'
        if source in RETIRED_LOADERS:
            package = source.removesuffix('.java').replace('/', '.')
            text = text.replace(f'import dev.gtoceum.core.data.recipe.{package};\n', '')
        else:
            target += '\n' + call
        text = text.replace(call, target)
    return add_import(text, 'dev.gtoceum.core.common.recipe.CoreChemistry')


def pack_recipes(source, text):
    if source not in PROCESSES or source in RETIRED_LOADERS:
        return text
    file = JAVA / 'recipe' / f'{PROCESSES[source]}.java'
    moved = set(PROCESS_CALL.findall(file.read_text()))
    if not moved:
        raise ValueError(f'Missing Chemistry recipes in {file.name}')

    def keep(match):
        if match.groups() not in moved:
            return match[0]
        moved.remove(match.groups())
        return ''

    result = PACK_RECIPE.sub(keep, text)
    if moved:
        raise ValueError(f'Check Chemistry ownership of {source}: {sorted(moved)}')
    # The names of the remaining hooks (and any calls to them) are local to their loader.
    for method in re.findall(r'private static void (\w+)\(\) \{\s*}', result):
        result = re.sub(rf'(?m)^ +{method}\(\);\n|^    private static void {method}\(\) \{{\s*}}\n', '', result)
    result = re.sub(r'\{\n\n+', '{\n', result)
    result = re.sub(r'\n\n+(\s*})', r'\n\1', result)
    return re.sub(r'\n{3,}', '\n\n', result)
