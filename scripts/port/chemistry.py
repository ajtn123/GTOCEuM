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
    access = 'bind(GLASSMAP)' if kind == 'Glass' else 'entry'
    return f'ChemicalEquipment.{kind}.{field}.{access}'


HATCHES = {'catalyst_hatch', 'advanced_catalyst_hatch',
           'semipermeable_membrane_hatch', 'advanced_semipermeable_membrane_hatch'}


def bind_hatches(text):
    """Pack structures and progression recipes refer to the shared GT8 machine entries."""
    if 'class GTOMachines ' not in text:
        return text
    for path in sorted(HATCHES):
        field = path.upper()
        pattern = rf'(\bMachineEntry<MachineDefinition> {field} = )machine\("{path}",[^;]+?\.register\(\);'
        text, count = re.subn(pattern, rf'\1ChemicalHatches.{field};', text)
        if count != 1:
            raise ValueError(f'Check Chemistry hatch declaration {field}')
    return add_import(text, 'cc.aoii.chemistry.machine.ChemicalHatches')


@cache
def plants():
    """Use the addon's definitions as the list of chemical machines and their ordered operating modes."""
    source = (JAVA / 'machine/structure/IndustrialPlant.java').read_text()
    modes = {}
    for field, path, body in re.findall(r'(?ms)^    (\w+)\("(\w+)",\s*[^,]+,\s*types -> new GTRecipeTypeEntry\[\] '
                                        r'\{(.*?)\s*}\)', source):
        recipes = [gt or process + '_RECIPES' for gt, process in
                   re.findall(r'GTRecipeTypes\.(\w+)|ChemicalProcess\.(\w+)', body)]
        if not recipes or field in modes:
            raise ValueError(f'Check process modes of {field}')
        modes[field] = path, recipes
    if not modes:
        raise ValueError('Missing Chemistry plant definitions')
    return modes


# Reuse the original machine IDs, lore and casing art on removable vessel fittings.
PROCESS_FITTINGS = {
    'LARGE_CRACKER': ('crackingBank', ['CRACKING_RECIPES']),
    'CRACKER_HUB': ('pyrolysisSection', ['CRACKING_RECIPES', 'PYROLYSE_RECIPES']),
    'MEGA_BATH_TANK': ('washingSection', ['CHEMICAL_BATH_RECIPES', 'ORE_WASHER_RECIPES']),
    'DIGESTION_TANK': ('lid', ['DIGESTION_TREATMENT_RECIPES']),
    'DISSOLUTION_CORE': ('manifold', ['DISSOLUTION_TREATMENT_RECIPES', 'DIGESTION_TREATMENT_RECIPES']),
    'MEGA_VACUUM_DRYING_FURNACE': ('trays', ['VACUUM_DRYING_RECIPES']),
    'MOLECULAR_OSCILLATION_DEHYDRATOR': ('vibrationUnit', ['DEHYDRATOR_RECIPES']),
    'GIANT_FLOTATION_TANK': ('aerator', ['FLOTATING_BENEFICIATION_RECIPES']),
    'ADVANCED_RARE_EARTH_CENTRIFUGAL': ('cascade', ['RARE_EARTH_CENTRIFUGAL_RECIPES']),
    'LARGE_CRYSTALLIZATION_CHAMBER': ('cooling', ['CRYSTALLIZATION_RECIPES']),
}
FITTING_PATHS = {
    'ADVANCED_RARE_EARTH_CENTRIFUGAL': 'comprehensive_tombarthite_processing_facility',
}


def process_fitting(field, body, modes):
    method, expected = PROCESS_FITTINGS[field]
    story = re.search(r'\.tips\(GTOMachineStories\.\w+\)', body)
    casing = re.search(r'\.workableCasingRenderer\([^\n]+\)', body)
    path = FITTING_PATHS.get(field, field.lower())
    if modes != expected or not casing or not re.search(rf'multiblock\(\s*"{path}",', body):
        raise ValueError(f'Review the old machine shell for {field}')
    if not story and field not in {'LARGE_CRYSTALLIZATION_CHAMBER', 'LARGE_CRACKER'}:
        raise ValueError(f'Review the old machine story for {field}')
    lore = f'            {story[0]}\n' if story else ''
    renderer = casing[0].removesuffix('.recipeFluid()')
    return (f'    public static final MachineEntry<MachineDefinition> {field} = ProcessFitting.{method}()\n'
            f'{lore}            {renderer}\n'
            '            .register();')


def bind_plants(text):
    """Preserve the pack's controller adapters, progression modifiers and display calls."""
    from port.java import argument
    if 'multiblock(' not in text:
        return text

    def bind(match):
        body, field = match[0], match[1]
        if field not in plants() and field not in PROCESS_FITTINGS:
            return body
        types = re.findall(r'\.recipeTypes\(([^)]+)\)', body)
        actual = re.findall(r'\b([A-Z_0-9]+_RECIPES)\b', ','.join(types))
        if field in PROCESS_FITTINGS:
            return process_fitting(field, body, actual)
        path, expected = plants()[field]
        if field == 'INDUSTRIAL_FLOTATION_CELL':
            marker = '.tips(GTOMachineTooltips.IndustrialFlotationCellTooltips)'
            if body.count(marker) != 1:
                raise ValueError('Review flotation housing tooltips')
            body = body.replace(marker, marker + '\n            .tips(Component.translatable("gtoceum_core.flotation.install"))')
        if field == 'DISSOLVING_TANK':
            actual.append('DIGESTION_TREATMENT_RECIPES')
            body = body.replace('.parallelizableTooltips()', '.parallelizableTooltips()\n'
                                '            .multipleRecipesTooltips()\n'
                                '            .tips(Component.translatable("gtoceum_core.leaching.install"))')
        if expected != actual:
            raise ValueError(f'Check process modes of {field}: {actual} / {expected}')
        header = re.search(r'multiblock\(\s*"(\w+)",\s*"[^"]+",\s*', body)
        structure = argument(body, '.structure(')
        if not header or header[1] != path or not structure:
            raise ValueError(f'Review Chemistry controller {field}')
        body = body.replace(header[0], f'CorePlants.create(IndustrialPlant.{field}, ')
        for call in ['.structure(' + structure + ')', *(f'.recipeTypes({names})' for names in types)]:
            body = body.replace(call, '', 1)
        return re.sub(r'\n[ \t]*(?=\n)', '', body)

    text = re.sub(r'(?ms)^    public static final MachineEntry<MultiblockMachineDefinition> (\w+) = '
                  r'multiblock\(.*?\.register\(\);', bind, text)
    if ' = ProcessFitting.' in text:
        text = add_import(text, 'dev.gtoceum.core.common.chemistry.ProcessFitting')
        text = add_import(text, 'com.gregtechceu.gtceu.api.machine.MachineDefinition')
    if 'CorePlants.create(' in text:
        text = add_import(text, 'cc.aoii.chemistry.machine.structure.IndustrialPlant')
        text = add_import(text, 'dev.gtoceum.core.common.chemistry.CorePlants')
    return text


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
        for field, path in re.findall(r'\bMaterialRegistryEntry (\w+) =\s+OWNER\.material\("([a-z0-9_]+)"',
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


@cache
def slurries():
    """Local process fluids have no corresponding GTOCore material field."""
    text = (JAVA / 'material/ProcessSlurries.java').read_text()
    return set(re.findall(r'^\s+slurry\("([a-z0-9_]+)"', text, re.M))


@cache
def chemical_ids():
    return ({path for _, path in catalog().values()} | {name.lower() for name in equipment()}
            | set(INDUSTRIAL) | HATCHES | slurries())


def bind_casing(path):
    """Casing art has a single path for blocks, controllers and previews."""
    if path.startswith('gtoceum_core:block/') and path.rsplit('/', 1)[-1].upper() in equipment():
        return 'gregtech_chemistry:block/' + path.rsplit('/', 1)[-1]
    return path


def bind_model(model):
    if model.get('machine') == 'gtoceum_core:digestion_tank':
        # Only the tank controller has a recorded liquid volume.
        renderers = [r for r in model.get('dynamic_renders', []) if r.get('type') != 'gtceu:fluid_area']
        if renderers:
            model['dynamic_renders'] = renderers
        else:
            model.pop('dynamic_renders', None)
    for field in ('textures', 'texture_overrides'):
        for slot, path in model.get(field, {}).items():
            model[field][slot] = bind_casing(path)
    return model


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
        chemicals = chemical_ids()
        text = re.sub(r'gtoceum_core:([a-z0-9_]+)', lambda m: 'gregtech_chemistry:' + m[1]
                      if m[1] in chemicals else m[0], text)
    if 'GtoceumCore.id("block/' in text:
        def casing(match):
            location = bind_casing('gtoceum_core:' + match[1])
            if location.startswith('gregtech_chemistry:'):
                return f'cc.aoii.chemistry.Chemistry.id("{location.split(":", 1)[1]}")'
            return match[0]
        text = re.sub(r'GtoceumCore\.id\("(block/[^"]+)"\)', casing, text)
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
# Mixed loaders keep their pack-only recipes.
PROCESSES = {
    'classified/DigestionTeatment.java': 'Digestion',
    'classified/Desulfurizer.java': 'Desulfurization',
    'classified/HeatExchanger.java': 'HeatExchange',
    'classified/Crystallization.java': 'CrystalGrowth',
    'classified/BiochemicaReaction.java': 'BiochemicalReactions',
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
    'classified/VacuumDrying.java': 'VacuumDrying',
    'classified/FlotatingBeneficiation.java': 'Flotation',
    'classified/Evaporation.java': 'Evaporation',
    'classified/GasCompressor.java': 'GasCompression',
    'classified/ElectroPlating.java': 'Electroplating',
    'classified/Centrifuge.java': 'Centrifugation',
    'classified/Autoclave.java': 'Autoclaving',
    'classified/Fermenting.java': 'Fermentation',
    'classified/FluidHeater.java': 'Heating',
    'classified/Vacuum.java': 'Cooling',
    'classified/Mixer.java': 'Mixing',
    'processing/NaquadahProcess.java': 'NaquadahProcessing',
    'processing/StoneDustProcess.java': 'MineralSeparation',
    'generated/PetrochemRecipes.java': 'SteamCracking',
}
RETIRED_LOADERS = {
    'classified/Mixer.java',
    'classified/DigestionTeatment.java',
    'processing/MembraneMaterialRecipes.java',
    'processing/PlatGroupMetals.java',
    'processing/Lanthanidetreatment.java',
    'classified/ChemicalVaporDepositio.java',
    'classified/Electrolyzer.java',
    'classified/Dehydrator.java',
    'classified/VacuumDrying.java',
    'classified/FlotatingBeneficiation.java',
    'classified/Crystallization.java',
    'classified/FuelRefining.java',
    'classified/ReactionFurnace.java',
    'classified/FluidHeater.java',
    'classified/Vacuum.java',
    'classified/Desulfurizer.java',
    'classified/HeatExchanger.java',
    'classified/DissolutionTreatment.java',
    'processing/BrineRecipes.java',
    'classified/Cracking.java',
    'classified/WaterPurificationPlant.java',
    'classified/PetrochemicalPlant.java',
    'classified/PolymerizationReactor.java',
    'classified/Evaporation.java',
    'classified/GasCompressor.java',
    'generated/PetrochemRecipes.java',
}
PROCESS_CALL = re.compile(r'(?:book\.recipe\(|special\([A-Z_]+,\s*)'
                          r'([A-Z_0-9]+_RECIPES), "([a-z0-9_./-]+)"(?=[,)])')
PACK_RECIPE = re.compile(r'(?m)^        ([A-Z_0-9]+_RECIPES)\.recipeBuilder\(CoreRecipes\.id\("([a-z0-9_./-]+)"\)\)'
                         r'\s*\.[^;]+?\.save\(CoreRecipes\.output\(\)\);\n?')

# Source identities retired by catalog rules. The circuit choices from Core are already part
# of the native plans. These IDs also cover GT8's automatic copies into the large reactor.
CATALOG_REPLACEMENTS = {
    'classified/ArcFurnace.java': {('ARC_FURNACE_RECIPES', 'anthracene'),
                                   ('ARC_FURNACE_RECIPES', 'titaniumdioxide_nanotube')},
    'classified/Assembler.java': {('ASSEMBLER_RECIPES', 'catalyst_base')},
    'MiscRecipe.java': {
        ('CHEMICAL_RECIPES', 'calcium_hydroxide'),
        ('CHEMICAL_RECIPES', 'calcite_from_quicklime'),
        ('CHEMICAL_RECIPES', 'soda_ash_from_carbon_dioxide'),
        ('CHEMICAL_RECIPES', 'formic_acid'),
        ('CHEMICAL_RECIPES', 'polyethylene_from_air'),
        ('CHEMICAL_RECIPES', 'polyethylene_from_oxygen'),
        ('CHEMICAL_RECIPES', 'polyvinyl_chloride_from_oxygen'),
        ('CHEMICAL_RECIPES', 'ethylene_from_ethanol'),
        ('CHEMICAL_RECIPES', 'vinyl_chloride_from_ethane'),
        ('CHEMICAL_RECIPES', 'styrene_from_ethylbenzene'),
        ('CHEMICAL_RECIPES', 'methanol_from_monoxide'),
        ('LARGE_CHEMICAL_RECIPES', 'iron_2_chloride'),
        ('CHEMICAL_RECIPES', 'hypochlorous_acid'),
        ('CHEMICAL_RECIPES', 'hypochlorous_acid_mercury'),
        ('CHEMICAL_RECIPES', 'dimethylchlorosilane_from_chloromethane'),
        ('CHEMICAL_RECIPES', 'benzene_from_biphenyl'),
        ('CHEMICAL_RECIPES', 'polychlorinated_biphenyl'),
        ('MIXER_RECIPES', 'pcb_coolant'),
    },
    'processing/NewResearchSystem.java': {
        ('CHEMICAL_RECIPES', 'polydimethylsiloxane_from_silicon'),
    },
    'processing/StoneDustProcess.java': {
        *(('MIXER_RECIPES', path) for path in (
            'neutralised_red_mud_output', 'ultraacidic_residue_solution_output', 'exotic_heavy_residues_input',
        )),
        *(('CENTRIFUGE_RECIPES', path) for path in (
            'red_slurry_output', 'ferric_ree_chloride', 'metallic_residues_input',
            'heavy_metallic_residues_input', 'diamagnetic_residues_input', 'paramagnetic_residues_input',
            'ferromagnetic_residues_input', 'heavy_diamagnetic_residues_input',
            'heavy_paramagnetic_residues_input', 'heavy_ferromagnetic_residues_input',
        )),
        ('DISTILLATION_RECIPES', 'helium_iii_hydride_output'),
        *(('CHEMICAL_RECIPES', path) for path in (
            'tritium_hydride_output', 'uncommon_residues_output', 'partially_oxidized_residues_output',
            'dioxygen_difluoride_output',
        )),
        ('LARGE_CHEMICAL_RECIPES', 'xenic_acid_output'),
        *(('REACTION_FURNACE_RECIPES', path) for path in (
            'tritium_hydride_output_inverted', 'metallic_residues_output', 'heavy_metallic_residues_output',
        )),
        ('ARC_GENERATOR_RECIPES', 'nitrogen_pentoxide'),
        ('CHEMICAL_BATH_RECIPES', 'asteroid_fragment_dust'),
        ('DEHYDRATOR_RECIPES', 'oxidized_residues_output'),
        ('CHEMICAL_RECIPES', 'titanyl_sulfate_output'),
        ('CHEMICAL_RECIPES', 'titanyl_sulfate'),
        ('ELECTROLYZER_RECIPES', 'ozone_output_1'),
        ('MIXER_RECIPES', 'dirty_hexafluorosilicic_acid_output'),
        ('CENTRIFUGE_RECIPES', 'stone_dust_residue_output'),
        ('DISTILLATION_RECIPES', 'dilute_hexafluorosilicic_acid'),
        ('CHEMICAL_RECIPES', 'ammonium_fluoride_output'),
        ('CENTRIFUGE_RECIPES', 'ammonium_bifluoride_output'),
        ('MIXER_RECIPES', 'ammonium_bifluoride_soluition_output'),
        ('CENTRIFUGE_RECIPES', 'ammonium_bifluoride_solution'),
        ('MIXER_RECIPES', 'sodium_hydroxide_solution_output'),
        ('DISTILLATION_RECIPES', 'hydrofluoric_acid_output'),
    },
    'processing/NaquadahProcess.java': {
        *(('CHEMICAL_RECIPES', path) for path in (
            'antimony_trioxide', 'antimony_trifluoride', 'fluoroantimonic_acid',
            'hexafluoride_enriched_naquadah_solution', 'xenon_hexafluoro_enriched_naquadate',
            'bromine_trifluoride', 'gold_chloride', 'hexafluoride_naquadria_solution',
            'radon_naquadria', 'radon_naquadria_octafluoride', 'xenon_trioxide', 'caesium_fluoride',
            'caesium_xenontrioxide_fluoride', 'naquadria_caesium_xenonnonfluoride', 'nitryl_fluoride',
            'nitrosonium_octafluoroxenate', 'indium_phosphide_separation',
        )),
        ('LARGE_CHEMICAL_RECIPES', 'enriched_naquadah_residue_solution'),
        *(('MIXER_RECIPES', path) for path in (
            'low_purity_naquadah_solution', 'enriched_naquadah_solution_separation',
            'naquadria_solution_separation', 'acidic_naquadria_caesiumfluoride',
        )),
        ('CENTRIFUGE_RECIPES', 'acidic_enriched_naquadah_separation'),
        ('CENTRIFUGE_RECIPES', 'acidic_naquadria_solution_separation'),
        ('DISTILLATION_RECIPES', 'enriched_naquadah_waste_separation'),
        ('DISTILLATION_RECIPES', 'naquadria_waste_separation'),
        *(('REACTION_FURNACE_RECIPES', path) for path in (
            'enriched_naquadah_sulfate_separation', 'naquadria_sulfate_separation',
            'trinium_sulfide_separation', 'titanium_trifluoride_separation', 'low_purity_naquadah_emulsion',
        )),
        ('ELECTROLYZER_RECIPES', 'xenoauric_fluoroantimonic_acid'),
        ('ELECTROLYZER_RECIPES', 'gold_chloride'),
    },
    'classified/BiochemicaReaction.java': {
        ('BIOCHEMICAL_REACTION_RECIPES', path) for path in (
            'rawgrowthmedium', 'succinic_acid_dust', 'succinic_anhydride', 'linoleic_acid', 'chitosan',
            'biotin', 'clear_ammonia_solution', 'raw_growth_medium', 'unknownnutrientagar', 'alpha_lipoic_acid',
        )
    },
    'classified/Autoclave.java': {
        ('AUTOCLAVE_RECIPES', path) for path in (
            'dry_graphene_gel_dust', 'sterilized_petri_dish', 'hassium_seed_crystal',
            'impregnated_alkane_filled_mfpc_dust', 'impregnated_alkane_filled_recycled_mfpc_dust',
            'etched_carbon_nanotube_dust',
        )
    },
    'classified/Centrifuge.java': {
        *(('CENTRIFUGE_RECIPES', path) for path in (
            'actinium_radium_nitrate_solution', 'blood', 'blood_plasma', 'clean_bedrock_solution', 'glacial_air',
            'jupiter_air', 'recycle_basic_mfpc_dust', 'small_apatite_dust', 'superheavyradox',
            'uranium_sulfate_waste_solution', 'water_gas',
        )),
        ('CENTRIFUGE_RECIPES', 'heavily_fluorinated_trinium_solution'),
        ('CENTRIFUGE_RECIPES', 'iodine_dust'),
        ('CENTRIFUGE_RECIPES', 'rare_earth_chlorides'),
        ('CENTRIFUGE_RECIPES', 'inert_residues_dust'),
    },
    'classified/Distillery.java': {
        ('DISTILLERY_RECIPES', path) for path in (
            'enriched_potassium_iodide_slurry', 'kerosene', 'cyclopentadiene', 'rp_1', 'fluoro_benzene',
            'poly_aluminium_chloride',
        )
    },
    'classified/Fermenting.java': {
        ('FERMENTING_RECIPES', path) for path in (
            'poisonous_potato', 'rotten_flesh', 'nutrient_distillation', 'fermented_biomass',
            'cloud_seed_concentrated', 'hootch',
        )
    },
    'classified/ChemicalBath.java': {
        ('CHEMICAL_BATH_RECIPES', path) for path in (
            'metal_residue_dust', 'naquadria_sulfate_dust', 'caesium_hydroxide_dust', 'glucose', 'end_stone',
            'leached_turpentine', 'sculk_vein', 'netherrack', 'black_candle', 'ash_leaching_solution',
            'fullerene_polymer_matrix_pulp_dust', 'platinum_sdb_resin_dust', 'petri_dish', 'kevlar_plate',
            'photon_carrying_wafer', 'high_strength_concrete', 'resonating_gem', 'x_ray_waveguide', 'x_ray_mirror_plate',
            'yellow_dye_masterbatch', 'blue_dye_masterbatch', 'red_dye_masterbatch', 'black_dye_masterbatch',
            'white_dye_masterbatch', 'xenotime_copper_i_kpba_nanotubes_dust',
        )
    },
    'classified/ChemicaRreactor.java': {
        *(('CHEMICAL_RECIPES', path) for path in (
            'butyl_lithium', 'propargyl_alcohol', 'propargyl_chloride', 'phosgene', 'carbon_tetrachloride',
            'isochloropropane', 'benzyl_chloride', 'trimethylsilane', 'chlorosulfonic_acid', 'benzenesulfonic_acid',
            'dibromomethylbenzene', 'hexadecyl_bromide', 'ctab_dust', 'sodium_tetrafluoroborate_dust',
            'silver_tetrafluoroborate', 'nitronium_tetrafluoroborate_dust', 'benzenediazonium_tetrafluoroborate',
            'phenylsodium', 'perfluorobenzene',
        )),
        *(('CHEMICAL_RECIPES', path) for path in (
            'acetylene', 'attuned_tengam_ingot', 'californium_cyclopentadienide', 'chloroauric_acid',
            'chloroethoxyethane', 'chromic_acid_waste_recycle', 'crude_hexanitrohexaaxaisowurtzitane_dust',
            'difluoroaniline', 'dmap_dust', 'ethylene_sulfide', 'ferrocene', 'fluorotoluene', 'fuming_nitric_acid',
            'hexabenzylhexaazaisowurtzitane_dust', 'hexamethylenetetramine_dust',
            'hexanitrohexaaxaisowurtzitane_dust', 'highly_reflective_mirror', 'hmxexplosive_dust',
            'hydrogenchromatesolution', 'hydroiodic_acid', 'lithium_cyclopentadienide', 'mecury_acetate',
            'nitrosonium_tetrafluoroborate_dust', 'p_nitroaniline', 'prasiolite_dust', 'quantum_dots',
            'rare_earth_chlorides', 'rhodium_triphenylphosphine_chloride', 'sodium_azanide_dust',
            'sodium_azide_dust', 'tert_butyl_chloride', 'tricotylphosphine', 'trifluoroacetic_phosphate_ester_dust',
            'trifluoromethanesulfonyl_chloride', 'triphenylphosphine', 'tris', 'tris_hydrochloride',
            'uranium_sulfate_waste_solution',
        )),
        *(('LARGE_CHEMICAL_RECIPES', path) for path in (
            'acac', 'aluminum_acetylacetonate_dust', 'aminated_fullerene', 'ammonia', 'b27supplement',
            'benzoyl_peroxide_dust', 'bis_cyclopentadienyl_hafnium_oxide_dust', 'bromodihydrothiine',
            'californium_trichloride_dust', 'cesium_carborane_dust', 'cesium_carborane_precursor_dust',
            'chloroplatinic_acid', 'co_ac_ab_dust', 'copper_acetylide_dust', 'cosmic_computing_mixture',
            'cosmic_superconductor', 'cycloparaphenylene', 'decaborane_dust',
            'dibenzyltetraacetylhexaazaisowurtzitane_dust', 'dibromoacrolein',
            'dichlorocyclooctadieneplatinium_dust', 'dichlorodicyanobenzoquinone', 'dichlorodiphenylsulfone',
            'dietoxythiophene', 'difluorodiphenylsulfone', 'diiodobiphenyl_dust', 'dinitrodipropanyloxybenzene',
            'disulfonate_dichlorodiphenylsulfone', 'emulsified_dye_carrier_resin', 'ethylenedioxythiophene',
            'fluorocarborane_dust', 'hydrazine', 'hydroxylamine_hydrochloride',
            'interface_supramolecular_self_assembly_mfpc_dust', 'isophthaloylbis', 'liquidcrystalkevlar',
            'lithium_bis_trifluoromethanesulfonylimide_dust', 'lithium_niobate_nanoparticles_dust',
            'magnesium_chloride_dust0propylene_carbonate', 'magnesium_chloride_dustsodium_allylsulfonate',
            'methylbenzophenanthrene_dust', 'n_hydroxysuccinimide_lipoic_ester_dust', 'n_methylphthalimide',
            'nano_gold_deposited_carbon_nanotube_modified_nhs_lipoic_ester_q_dot_dust', 'nano_scale_aluminum_dust',
            'optical_wafer', 'organic_molecule_energy_storage_cathode', 'p_phenylenediamine_dust',
            'palladium_fullerene_matrix_dust', 'pcbs', 'pedot', 'perbromothiophene', 'phenylpentanoic_acid',
            'photopolymer', 'photoresist', 'preformed_boron_oxygen_framework_dust', 'pyrrole_dust',
            'rhenium_hassium_thallium_isophtaloylbisdiethylthiourea_hexaf_dust',
            'rhenium_nanoparticle_radiation_reduction', 'rhenium_pentacarbonyl_chloride_dust', 'salt_duserrt',
            'salt_dust_ditert_butyl_1_methoxy_methoxyethoxy_benzene', 'silver_perchlorate_dust', 'sodium_molybdate',
            'sodium_seaborgate_dust', 'sulfonated_poly_arylene_ether_sulfone_random_copolymer_dust',
            'superconducting_ion_energy_release_anode', 'superconducting_ion_energy_release_cathode', 'tempo',
            'terephthalaldehyde_dust', 'terephthaloyl_chloride_dust', 'tertbuthylcarbonylazide',
            'tetraacetyldinitrosohexaazaisowurtzitane_dust', 'tetramethylpiperidine', 'toluene_diisocyanate',
            'trichloroflerane', 'unfolded_fullerene_dust', 'vinyl_2_bipyridine', 'vitamina',
        )),
        ('LARGE_CHEMICAL_RECIPES', 'ethyl_trifluoroacetate'),
        ('CHEMICAL_RECIPES', 'nitrated_triniite_compound_solution'),
        ('CHEMICAL_RECIPES', 'actinium_oxalate_dust'),
        *(('CHEMICAL_RECIPES', path) for path in (
            'phenolic_board', 'coated_board', 'phenolic_resin', 'sodium_ethylxanthate_dust', 'sodium_hydride_dust',
            'germanium_tetrachloride_solution', 'potassium_ethylxanthate_dust', 'sodium_borohydride_dust',
            'titanium_dioxide_dust', 'cobalt_oxide_ceramic_dust', 'strontium_carbonate_ceramic_dust',
            'silica_ceramic_dust',
        )),
        *(('LARGE_CHEMICAL_RECIPES', path) for path in (
            'bismuth_nitrate_solution', 'potassium_ethylate_dust', 'undried_hydroxyapatite_dust',
            'phosphoric_acid_chromium_phosphate_cement', 'phosphoric_acid_magnesium_phosphate_cement',
            'barium_titanate_ceramic_dust', 'bioware_printed_circuit_board', 'bioware_printed_circuit_board1',
        )),
        *(('LARGE_CHEMICAL_RECIPES', f'{board}_circuit_board_{bath}')
          for board in ('advanced', 'extreme', 'elite', 'wetware') for bath in ('iron3', 'persulfate')),
        *(('CHEMICAL_RECIPES', path) for path in (
            'betaionone', 'citral', 'beta_pinene', 'aniline', 'lithium_aluminium_hydride_dust', 'ethylamine',
            'succinic_anhydride_dust', 'acrylic_acid', 'n_hydroxysuccinimide_dust', 'ethyleneglycol',
            'diethyleneglycol', 'edta_dust', 'chloroaceticacid', 'trimethylamine', 'butane_1_4_diol',
            'bromo_succinimide_dust', 'ethyl_acrylate', 'sodium_toluenesulfonate', 'acetyl_chloride',
            'acrylonitrile', 'tetraethylammonium_bromide', 'tert_butanol', 'ethylene_oxide',
            'succinic_acid_dust', 'succinimidyl_acetate_dust', 'ethanolamine', 'oxydianiline',
            'maleic_anhydride', 'ethylenediamine', 'pyridine', 'dimethylterephthalate', 'nmethylpyrolidone',
            'isopropyl_alcohol', 'gammabutyrolactone', 'succinimide_dust', 'dimethoxyethane', 'benzaldehyde',
        )),
        ('LARGE_CHEMICAL_RECIPES', 'diphenylmethanediisocyanatemixture'),
        ('LARGE_CHEMICAL_RECIPES', 'diaminodiphenylmethanmixture'),
        ('CHEMICAL_RECIPES', 'fluorite_dust'),
        ('CHEMICAL_RECIPES', 'zirconium_hafnium_chloride'),
        ('LARGE_CHEMICAL_RECIPES', 'saturated_fullerene_sieving_matrix'),
        *(('CHEMICAL_RECIPES', path) for path in (
            'sodium_fluoride_dust', 'iron_sulfate', 'copper_nitrate', 'barium_nitrate', 'yttrium_nitrate',
            'yttrium_oxide', 'aluminium_trifluoride', 'thallium_chloride_dust', 'silver_oxide_dust',
            'potassium_bromide_dust', 'potassium_bisulfite_dust', 'potassium_fluoride_dust', 'nitrous_acid',
            'ammonium_nitrate_solution', 'ammonium_chloride_dust', 'germanium_dioxide_dust',
            'fluoroboric_acide', 'potash_dust', 'hafnium_chloride_dust', 'tungsten_trioxide_dust',
            'boron_fluoride', 'sodium_hydroxide_dust', 'hydrobromic_acid', 'caesium_iodide_dust',
            'thionyl_chloride', 'sodium_nitrite_dust', 'rhenium_dust', 'iodine_monochloride',
            'potassium_hydroxide_dust', 'sodium_oxide_dust', 'silver_nitrate_dust_chemical_compound',
            'lithium_chloride_dust', 'aluminium_trifluoride_dust_a', 'tungsten_dust', 'barium_chloride_dust',
            'boric_acide', 'silver_chloride_dust', 'phosphorus_trichloride', 'selenium_oxide_dust',
            'ammonium_bromide_dust', 'sodium_sulfate_dust', 'aluminium_chloride', 'barium_hydroxide_dust',
            'magnesium_chloride_dust', 'strontium_sulfate_dust', 'ammonium_perrhenate',
            'zirconiu_hafnium_oxychloride', 'sapphire_sodium_aluminate_dust',
            'greensapphire_sodium_aluminate_dust',
        )),
        ('CHEMICAL_RECIPES', 'iodine_containing_slurry'),
        *(('LARGE_CHEMICAL_RECIPES', path) for path in (
            'dimethylacetamide', 'benzoic_acid', 'benzoic_anhydride', 'pentaerythritol_dust',
            'succinaldehyde', 'glyoxal', 'acetonitrile_dust', 'sarcosine_dust',
        )),
        *(('LARGE_CHEMICAL_RECIPES', path) for path in (
            'phosphorus_pentachloride', 'aluminium_sulfite_dust', 'barium_sulfide_dust',
            'osmium_tetroxide_dust', 'zirconium_oxide_dust', 'benzylamine', 'citric_acid',
        )),
        ('CHEMICAL_RECIPES', 'titanium_tetrachloride_1'),
        ('CHEMICAL_RECIPES', 'titanium_tetrafluoride'),
        *(('CHEMICAL_RECIPES', path) for path in (
            'soap_2', 'soap_1', 'deglycerated_soap', 'aluminium_hydride_dust', 'diborane',
            'dimethyl_sulfide', 'borane_dimethyl_sulfide',
        )),
        *(('LARGE_CHEMICAL_RECIPES', path) for path in (
            'iron_chromium_energy_release_cathode', 'hydrogen_vanadium_energy_release_cathode',
            'all_vanadium_energy_release_anode', 'zinc_iodide_energy_release_cathode',
            'zinc_iodide_energy_release_anode', 'organic_molecule_energy_storage_anode',
        )),
        *(('CHEMICAL_RECIPES', path) for path in (
            'durene_dust', 'pyromellitic_dianhydride_dust', 'dimethylnaphthalene', 'propadiene', 'cyclooctadiene',
            'sodium_cyanide', 'sodium_thiocyanate', 'gold_cyanide', 'gold_depleted_molybdenite_dust',
            'molybdenum_concentrate_dust', 'potassium_hydroxylaminedisulfonate_dust', 'hydroxylammonium_sulfate_dust',
        )),
        ('LARGE_CHEMICAL_RECIPES', 'cyclopentadienyl_titanium_trichloride_dust'),
        *(('CHEMICAL_RECIPES', path) for path in (
            'bismuth_tellurite_dust', 'dibismuthhydroborat_dust', 'francium_carbide_dust',
            'boron_francium_carbide_dust', 'lithium_thiinediselenide_dust',
            'sodium_perchlorate_dust', 'nitrogen_pentoxide', 'krypton_difluoride',
            'n_difluorophenylpyrrole', 'ditertbutyl_dicarbonate_dust', 'dichlorodicyanobenzoquinone_1',
        )),
        *(('LARGE_CHEMICAL_RECIPES', path) for path in (
            'iridium_chloride_dust', 'trimethyltin_chloride', 'difluorobenzophenone_dust',
            'well_mixed_ybcoxides',
            'phenylenedioxydiacetic_acid', 'diethylthiourea', 'dicarboxy_biphenyl_dust', 'acetylating_reagent',
            'benzophenanthrenylacetonitrile_dust', 'dihydroiodotetracene', 'tetracene_dust',
        )),
        *(('CHEMICAL_RECIPES', path) for path in (
            'dimethylether', 'formaldehyde', 'formaldehyde_a', 'acetaldehyde', 'terephthalicacid',
            'ethylanthraquinone', 'ethylanthrahydroquinone', 'hydrogen_peroxide',
            'methylamine', 'sodium_hypochlorite_dust', 'dichloromethane',
            'trimethylchlorosilane', 'para_benzoquinone', 'antimony_trifluoride_dust_a', 'antimony_pentafluoride',
        )),
        *(('LARGE_CHEMICAL_RECIPES', path) for path in (
            'glycerol_a', 'siliconoil', 'hydroquinone', 'hexafluorophosphoric_acid', 'titanium_trifluoride_dust',
        )),
        *(('CHEMICAL_RECIPES', f'desulfurize_{feed}') for feed in (
            'heavy_fuel', 'light_fuel', 'naphtha', 'refinery_gas',
        )),
    },
    'classified/ElectroPlating.java': {
        ('ELECTROPLATING_RECIPES', 'hydrogen_oxidation'),
        ('ELECTROPLATING_RECIPES', 'oxygen_reduction'),
        ('ELECTROPLATING_RECIPES', 'oxygen_reduction_acidic'),
        ('ELECTROPLATING_RECIPES', 'sodium_oxidation'),
        ('ELECTROPLATING_RECIPES', 'chlorine_reduction'),
        ('ELECTROPLATING_RECIPES', 'supercritical_carbon_dioxide'),
        ('ELECTROPLATING_RECIPES', 'aniline'),
        ('ELECTROPLATING_RECIPES', 'acetaldehyde'),
        ('ELECTROPLATING_RECIPES', 'titanium_nanotube_precursor'),
        ('ELECTROPLATING_RECIPES', 'eutron_reflector'),
        ('ELECTROPLATING_RECIPES', 'beryllium_plating'),
        ('ELECTROPLATING_RECIPES', 'bipyridine'),
        ('ELECTROPLATING_RECIPES', 'hydroquinone'),
        ('ELECTROPLATING_RECIPES', 'tetrahydrofuran'),
        ('ELECTROPLATING_RECIPES', 'prussian_blue_copper_i_nanotubes_dust'),
        ('ELECTROPLATING_RECIPES', 'chlorine'),
        ('ELECTROPLATING_RECIPES', 'rhodium_plated_palladium_ingot'),
        ('ELECTROPLATING_RECIPES', 'rhodium_plating'),
        ('ELECTROPLATING_RECIPES', 'emerald_plating'),
        ('ELECTROPLATING_RECIPES', 'nano_gold_deposited_carbon_nanotube_dust'),
    },
}


@cache
def needs_inputs(group):
    return 'public interface Inputs {' in (JAVA / 'recipe' / f'{group}.java').read_text()


def bind_process(text, source):
    group = PROCESSES[source]
    name = source.rsplit('/', 1)[1].removesuffix('.java')
    call = f'        {name}.init();'
    inputs = ', CoreReagents.INSTANCE' if needs_inputs(group) else ''
    target = f'        cc.aoii.chemistry.recipe.{group}.register(CoreChemistry.book(){inputs});'
    if text.count(call) != 1 or target in text:
        raise ValueError(f'Expected one unbound {name} call in the progression loader')
    if source in RETIRED_LOADERS:
        package = source.removesuffix('.java').replace('/', '.')
        text = text.replace(f'import dev.gtoceum.core.data.recipe.{package};\n', '')
    else:
        target += '\n' + call
    return text.replace(call, target)


def bind_processes(text, classified):
    for source in PROCESSES:
        if classified == source.startswith('classified/'):
            text = bind_process(text, source)
    if 'CoreReagents.INSTANCE' in text:
        text = add_import(text, 'dev.gtoceum.core.common.recipe.CoreReagents')
    return add_import(text, 'dev.gtoceum.core.common.recipe.CoreChemistry')


def pack_recipes(source, text):
    if source in RETIRED_LOADERS or (source not in PROCESSES and source not in CATALOG_REPLACEMENTS):
        return text
    catalog_ids = CATALOG_REPLACEMENTS.get(source, set())
    moved = catalog_ids.copy()
    if source in PROCESSES:
        file = JAVA / 'recipe' / f'{PROCESSES[source]}.java'
        builders = set(PROCESS_CALL.findall(file.read_text()))
        if builders & catalog_ids:
            raise ValueError(f'Duplicate catalog replacement in {file.name}')
        moved.update(builders)
    if not moved:
        raise ValueError(f'Missing Chemistry recipes for {source}')

    def keep(match):
        if match.groups() not in moved:
            if match.groups() in catalog_ids:
                raise ValueError(f'Duplicate catalog replacement in {source}')
            return match[0]
        moved.remove(match.groups())
        return ''

    # Native overrides do not replace the surrounding loader or its helper methods.
    pattern = PACK_RECIPE if source in PROCESSES else re.compile(PACK_RECIPE.pattern + r'\n?')
    text = pattern.sub(keep, text)
    if moved:
        raise ValueError(f'Check Chemistry ownership of {source}: {sorted(moved)}')
    if source not in PROCESSES:
        return text
    # The names of the remaining hooks (and any calls to them) are local to their loader.
    for method in re.findall(r'private static void (\w+)\(\) \{\s*}', text):
        text = re.sub(rf'(?m)^ +{method}\(\);\n|^    private static void {method}\(\) \{{\s*}}\n', '', text)
    return tidy_process(source, text)


def tidy_process(source, text):
    """Keep mixed loaders stable when ownership or a later compiler omission removes the last job."""
    if source not in PROCESSES:
        return text
    text = re.sub(r'\{\n\n+', '{\n', text)
    text = re.sub(r'\n\n+(\s*})', r'\n\1', text)
    return re.sub(r'\n{3,}', '\n\n', text)
