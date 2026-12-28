# SPDX-License-Identifier: MIT
"""Rewrites GTOCore's recipe loaders for core, NeoForge and GregTech Modern 8. recipes.py compiles the result.

`convert` renames what has moved, and turns GTOLib's calls into those of GregTech Modern 8. The functions under `before`
adapt single files in between, while they still have GTOCore's calls, and those under `after` once recipes have IDs.
"""
import re

from port import magic
from port.common import CORE_JAVA, GTO_JAVA, Rewrites
from port.java import Source, add_import, argument, replace, replace_calls, snake, split_args, sub
from port.javac import class_names
from port.mineralogy import ORE_REPLACEMENTS

before, after = Rewrites(), Rewrites()
LOADED = 'net.neoforged.fml.ModList.get().isLoaded("%s")'

# Renames in all files ------------------------------------------------------------------------------------------------

RENAMED = {
    # GregTech Modern has no machines for these, so core does.
    'GCYMMachines.LARGE_CRUSHER.': 'dev.gtoceum.core.common.data.machines.MagicMultiblocks.LARGE_CRUSHER.',
    # The retired Ad Astra duct supplied the pressure line inside the larger stainless pipe.
    '.inputItems("ad_astra:fluid_pipe_duct")': '.inputItems(TagPrefix.pipeNormalFluid, GTMaterials.TungstenSteel)',
    'Blocks.CHAIN.asItem()': 'net.minecraft.world.item.Items.IRON_CHAIN',
    'MultiBlockG.ANCIENT_REACTOR_CORE.asItem()': 'dev.gtoceum.core.ae.CoreAE.ancientReactor().asItem()',
    'CraftingComponents.BUFFER.get(GTValues.LuV)':
        'com.gregtechceu.gtceu.common.data.GTMachines.BUFFER[GTValues.LuV].asItem()',
    '"torchmaster:frozen_pearl"': 'dev.gtoceum.core.api.registry.CoreItems.FROZEN_PEARL.asItem()',
    # Modern's large furnace and alloy controllers replace the old GCYM mega variants.
    '"gtceu:mega_blast_furnace"': '"gtceu:rotary_hearth_furnace"',
    'GTOTagPrefix.MXene': 'GTOTagPrefix.MXENE',
    'DDItems.REINFORCED_ECHO_SHARD.get()': 'dev.gtoceum.core.common.data.GTOItems.REINFORCED_ECHO_SHARD',
    'DDItems.SCULK_BONE.get()': 'net.minecraft.world.item.Items.SCULK_CATALYST',
    '.chancedInput(GTOItems.WYVERN_CORE,': '.chancedInput(GTOItems.WYVERN_CORE.asItem(),',
    'SpaceMultiblock.SPACE_STATION_ENVIRONMENTAL_MAINTENANCE_MODULE.asItem()':
        'dev.gtoceum.core.api.space.SpaceInfrastructure.ENVIRONMENT.asItem()',
}
RENAMED_PATTERNS = {
    r'\bGCYMMachines\.(LARGE_(?:ROCK_CRUSHER|ROLLING|ARC_GENERATOR|LAMINATOR|LASER_WELDER))\b':
        r'dev.gtoceum.core.common.data.machines.LargeMachines.\1',
    r'RegistriesUtils\.getFluidStack\("ad_astra:hydrogen", ([\d /]+)\)':
        r'com.gregtechceu.gtceu.common.data.GTMaterials.Hydrogen.getFluid(\1)',
    r'RegistriesUtils\.getFluidStack\("ad_astra:oxygen", (\d+)\)':
        r'com.gregtechceu.gtceu.common.data.GTMaterials.Oxygen.getFluid(\1)',
    r'RegistriesUtils\.getFluidStack\("ad_astra:oil", (\d+)\)':
        r'com.gregtechceu.gtceu.common.data.GTMaterials.Oil.getFluid(\1)',
    # Names and signatures that changed between the two GregTech versions
    r'\bBlocks\.GRASS\b': 'Blocks.SHORT_GRASS',
    r'\bGraniteRed\b': 'RedGranite',
    r'\bOilHeavy\b': 'HeavyOil',
    r'\bOilLight\b': 'LightOil',
    r'\b(Trinium)\.getBlastTemperature\(\)': r'\1.get().getBlastTemperature()',
    r'\b(Concrete)\.getBucket\(\)': r'\1.get().getBucket()',
    r'new FluidContainerIngredient\((\w+)\.getFluid\((\d+)\)\)': r'new FluidContainerIngredient('
        r'net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient.of(\1.getFluid(), \2))',
    r'\.chancedOutput\((\w+)\.getFluid\(\), (\d+), ': r'.chancedOutput(\1.getFluid(\2), ',
}


def renamed(text):
    for old, new in RENAMED.items():
        text = text.replace(old, new)
    for pattern, new in RENAMED_PATTERNS.items():
        text = re.sub(pattern, new, text)
    if 'GCYMMachines.' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.common.data.machines.GCYMMachines')
    return text


# Single files, with GTOCore's calls ----------------------------------------------------------------------------------

@before('classified/Vanilla.java')
def vanilla(text):
    guard = f'if ({LOADED % "stellaris"}) VanillaRecipeHelper.addShapedRecipe('
    text = replace(text, {
        'VanillaRecipeHelper.addShapedRecipe(true, GTOCore.id("rocket_assembler"), '
        'MultiBlockG.ROCKET_ASSEMBLER.asItem(),':
            guard + 'GTOCore.id("rocket_assembler"), MultiBlockG.ROCKET_ASSEMBLER.asStack(),',
        'VanillaRecipeHelper.addShapedRecipe(true, GTOCore.id("astra_nasa_workbench"),':
            guard + 'GTOCore.id("stellaris_engineering_station"),',
        'RegistriesUtils.getItemStack("ad_astra:nasa_workbench")':
            'RegistriesUtils.getItem("stellaris:engineering_station")',
        # Same AE2 item and pattern. Carry the inert state through crafting, placement and dismantling.
        'new ItemStack(AEBlocks.CREATIVE_ENERGY_CELL.block().asItem())':
            'dev.gtoceum.core.api.recipe.CoreRecipes.craftedEnergyCell()',
        'GTOItems.ME_WIRELESS_MACHINE_CONFIGURATOR.asItem()': 'dev.gtoceum.core.ae.CoreAE.CONFIGURATOR.get()',
        'ManaMultiBlock.LARGE_ALCHEMICAL_DEVICE.':
            'dev.gtoceum.core.common.data.machines.MagicMultiblocks.LARGE_ALCHEMICAL_DEVICE.',
        'ManaMachine.ALCHEMY_CAULDRON.': 'dev.gtoceum.core.common.data.machines.MagicMultiblocks.ALCHEMY_CAULDRON.',
        'RegistriesUtils.getItemStack("ad_astra:airlock")': 'new ItemStack(net.minecraft.world.item.Items.IRON_DOOR)',
    })
    # Keep the ExtendedAE costs in the pack. Core also runs against plain AE2.
    for item, fallback in {'ex_molecular_assembler': 'MOLECULAR_ASSEMBLER',
                           'wireless_connect': 'WIRELESS_ACCESS_POINT'}.items():
        text = sub(rf'RegistriesUtils\.getItem(?:Stack)?\("expatternprovider:{item}"\)',
                   f'{LOADED % "extendedae"} ? RegistriesUtils.getItem("extendedae:{item}")'
                   f' : appeng.core.definitions.AEBlocks.{fallback}.asItem()', text)
    # Resolve machine outputs at conversion time so absent controllers enter the omission report.
    for item, owner in {'algae_access_hatch': 'GTAEMachines', 'pigment_mixer': 'MultiBlockI'}.items():
        text = sub(rf'RegistriesUtils\.getItemStack\("gtocore:{item}"\)', f'new ItemStack('
                   f'dev.gtoceum.core.common.data.machines.{owner}.{item.upper()}.asItem())', text)
    return sub(r'gtceu:((?:uhv|uev|uiv|uxv|opv|max)_parallel_hatch)', r'gtoceum_core:\1', text)


@before('classified/RocketAssembler.java')
def rocket_assembler(text):
    """Native rocket construction belongs to Stellaris. The orbital machinery still has an upstream route before the
    first space elevator can provide its own assembly module."""
    parts = {
        'SPACE_STATION': 'CORE', 'LARGE_EXPANDABLE_SPACE_STATION_CORE_MODULE': 'LARGE_CORE',
        'SPACE_STATION_EXTENSION_MODULE': 'EXTENSION', 'SPACE_STATION_DOCKING_MODULE': 'DOCK',
        'SPACE_STATION_TRANSPARENT_DOCKING_MODULE': 'GLASS_DOCK',
        'SPACE_STATION_OBSERVATION_DECK_MODULE': 'OBSERVATORY', 'SPACE_ELEVATOR_CONNECTOR_MODULE': 'CONNECTOR',
        'SPACE_STATION_ENERGY_CONVERSION_MODULE': 'CONVERTER', 'ORBITAL_SMELTING_FACILITY': 'SMELTER',
        'ORBITAL_FINE_MATERIALS_FACTORY': 'FORGE', 'ORBITAL_NANOPRECISION_PROCESSING_CHAMBER': 'NANO',
        'SPACE_DRONE_DOCK': 'DRONES', 'SPACE_BIO_RESEARCH_MODULE': 'BIO', 'PLANETARY_GAS_COLLECTOR': 'COLLECTOR',
        'SPACE_3D_PRINTER': 'PRINTER', 'SPACE_STATION_ENVIRONMENTAL_MAINTENANCE_MODULE': 'ENVIRONMENT'}
    text = add_import(text, 'dev.gtoceum.core.api.space.SpaceInfrastructure')
    text = add_import(text, 'dev.gtoceum.core.api.space.SpaceTravel')
    text = replace(text, {
        'public static void init() {': f'public static void init() {{\n        if (!{LOADED % "stellaris"}) return;',
        'RegistriesUtils.getFluid("ad_astra:cryo_fuel")': 'SpaceTravel.fuelFluid(6)',
        'GCYMMachines.MEGA_ALLOY_BLAST_SMELTER': 'GCYMMachines.BLAST_ALLOY_SMELTER',
        'GCYMMachines.MEGA_BLAST_FURNACE': 'GCYMMachines.ROTARY_HEARTH_FURNACE',
        '"yellow_stripes_block_777a"': '"space_station_energy_conversion_module"',
    })
    text = sub(r'\.inputItems\("ad_astra(?:_rocketed)?:tier_(\d+)_rocket"\)', r'.inputItems(SpaceTravel.drive(\1))',
               text)
    text = sub(r'GTOTagPrefix\.(?=[a-z])', 'TagPrefix.', text)
    return sub(r'SpaceMultiblock\.(\w+)(?:\.asItem\(\))?', lambda m: f'SpaceInfrastructure.{parts[m[1]]}.asItem()',
               text)


@before('classified/AssemblerModule.java')
def assembler_module(text):
    machines = 'dev.gtoceum.core.api.space.ElevatorMachines.'
    return replace(text, {'MultiBlockD.RESOURCE_COLLECTION_MODULE': machines + 'RESOURCES',
                          'MultiBlockD.ASSEMBLER_MODULE': machines + 'ASSEMBLER',
                          'MultiBlockH.MEGA_RESOURCE_MINING': machines + 'MEGA_RESOURCES',
                          'MultiBlockH.MEGA_ASSEMBLER': machines + 'MEGA_ASSEMBLER'})


@before('classified/AssemblyLine.java')
def assembly_line(text):
    text = replace(text, {
        # Use the installed AE2 crafting infrastructure for the matrix upgrades.
        '"expatternprovider:assembler_matrix_crafter"':
            'appeng.core.definitions.AEBlocks.MOLECULAR_ASSEMBLER.block().asItem()',
        '"expatternprovider:assembler_matrix_speed"': 'appeng.core.definitions.AEItems.SPEED_CARD.asItem()',
        'GeneratorMultiblock.DYSON_SPHERE_RECEIVING_STATION': 'DysonMachines.RECEIVER',
        # Only map consumed controllers. Mapping the old upgrade output would craft a smelter from itself.
        'GCYMMachines.MEGA_BLAST_FURNACE': 'GCYMMachines.ROTARY_HEARTH_FURNACE',
        'GCYMMachines.MEGA_ALLOY_BLAST_SMELTER': 'GCYMMachines.BLAST_ALLOY_SMELTER',
        'GTOItems.CELL_COMPONENT_256M': 'RegistriesUtils.getItem("gtoceum_core:cell_component_256m")',
        'GTOItems.CELL_COMPONENT_16M, 8': 'RegistriesUtils.getItem("gtoceum_core:cell_component_16m"), 8',
        'MultiBlockD.RESOURCE_COLLECTION_MODULE.asItem(), 64':
            'dev.gtoceum.core.api.space.ElevatorMachines.RESOURCES.asItem(), 64',
        # The storage component is registered only with the AE2 fork. Never substitute a barrier in standalone.
        'ASSEMBLY_LINE_RECIPES.builder("data_center")':
            'if (dev.gtoceum.core.GtoceumCore.hasAE2Fork()) ASSEMBLY_LINE_RECIPES.builder("data_center")',
    })
    # GTOCore's data/CraftingComponents.java extends PIPE_NORMAL beyond Modern's normal tiers. Resolve these here to
    # avoid the default bronze pipe above UHV.
    pipes = {'UHV': 'GTMaterials.Neutronium', 'UEV': 'GTMaterials.Neutronium', 'UIV': 'GTOMaterials.Enderium',
             'UXV': 'GTOMaterials.Enderium', 'OpV': 'GTOMaterials.HeavyQuarkDegenerateMatter',
             'MAX': 'GTOMaterials.HeavyQuarkDegenerateMatter'}
    for tier, material in pipes.items():
        text = text.replace(f'GTCraftingComponents.PIPE_NORMAL.get({tier})', f'TagPrefix.pipeNormalFluid, {material}')
    return add_import(text, 'dev.gtoceum.core.api.space.DysonMachines')


@before('classified/AssemblyLineA.java')
def assembly_line_a(text):
    hatches = (GTO_JAVA / 'data/recipe/MEHatchRecipes.java').read_text()
    proxy = re.search(r'void registerIntelligentScanningProxy\(\) \{\s*(.*?\.save\(\);)', hatches, re.S)[1]
    text = replace(text, {
        'MultiBlockB.ROAD_OF_HEAVEN': 'dev.gtoceum.core.api.space.ElevatorMachines.SUPER',
        'MultiBlockD.SPACE_ELEVATOR.asItem(), 64': 'dev.gtoceum.core.api.space.ElevatorMachines.ELEVATOR.asItem(), 64',
        'MultiBlockD.ENGINEERED_DATA_MODULE': 'dev.gtoceum.core.api.space.ElevatorMachines.DATA',
        'GeneratorMultiblock.DYSON_SPHERE_LAUNCH_SILO': 'DysonMachines.SILO',
        # Modern has no storage access hatch. The testing port is an AE2 storage provider.
        'GTAEMachines.ME_STORAGE_ACCESS_HATCH': 'AEBlocks.INTERFACE.asItem()',
        'GTOBlocks.T4_ME_STORAGE_CORE.asItem()': 'AEItems.CELL_COMPONENT_64K.asItem()',
        'GTOBlocks.T5_ME_STORAGE_CORE.asItem()': 'AEItems.CELL_COMPONENT_256K.asItem()',
        'MEHatchRecipes.registerIntelligentScanningProxy();': proxy,
        '.inputItems(GTOMachines.AUTO_CONFIGURATION_MAINTENANCE_HATCH,':
            '.inputItems(GTOMachines.AUTO_CONFIGURATION_MAINTENANCE_HATCH.asItem(),',
        '.inputItems(GTOMachines.ADVANCED_HEAT_HATCH,': '.inputItems(GTOMachines.ADVANCED_HEAT_HATCH.asItem(),',
    })
    # GTO's custom MAX battery series is not available in Modern.
    text = re.sub(r'(?s)("dyson_sphere_launch_silo".*?)GTOItems.EXTREMELY_MAX_BATTERY', r'\1GTItems.ENERGY_CLUSTER',
                  text, count=1)
    text = add_import(text, 'com.gregtechceu.gtceu.common.data.machines.GTAEMachines')
    return add_import(text, 'dev.gtoceum.core.api.space.DysonMachines')


@after('classified/AssemblyLineA.java')
def assembly_line_a_presses(text):
    stone = 'CoreRecipes.optionalItem("stellaris_far_orbits:mercury_stone")'
    drill = 'ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("laserdrill"))'
    return replace(text, {
        # GregTech Modern's Large Material Press already forges and forms.
        'GCYMMachines.LARGE_FORMING.': 'GCYMMachines.LARGE_MATERIAL_PRESS.',
        drill: f'if ({stone} != null) {drill}',
        'RegistriesUtils.getItem("ad_astra:mercury_stone")': stone})


@before('classified/$ClassifiedRecipe.java')
def classified_loaders(text):
    return replace(text, {'        LargeVoidMiner.init();\n': ''})


@after('classified/Macerator.java')
def silicon_dust(text):
    """GT already grinds silicon ingots. The AE silicon shortcut is retired."""
    return sub(r'(?m)^        MACERATOR_RECIPES\.recipeBuilder\(CoreRecipes\.id\("silicon_dust"\)\)'
               r'\s+\.inputItems\(AEItems\.SILICON\.asItem\(\)\)[^;]+;\n\n', '', text, 1)


@after('classified/Incubator.java')
def space_essence(text):
    """Incubate the seed directly. The 37 vein variants only selected ore recipes on the former void miner."""
    text = sub(r'(?m)^        INCUBATOR_RECIPES\.recipeBuilder\(CoreRecipes\.id\("'
               r'(?:\w+_vein(?:_end)?|certus_quartz)_essence"\)\)[^;]+;\n\n', '', text, 37)
    return replace(text, {'TagUtils.createItemTag(GtoceumCore.id("vein_essence"))': 'GTOItems.ESSENCE_SEED'})


@after('classified/ExpertFluidProcessing.java', 'magic/BotaniaRecipes.java')
def mineral_ores(text):
    """Replace mined materials without redirecting recipes for the refined chemicals."""
    for field, mineral in ORE_REPLACEMENTS.items():
        text = text.replace(f'"ores/{snake(field)}"', f'"ores/{mineral}"')
        entry = f'Minerals.{mineral.upper()}'
        text = re.sub(rf'(\bore\(\d+, ){field}\b', rf'\1{entry}', text)
        text = re.sub(rf'(TagPrefix\.(?:ore|dustImpure), )GTMaterials\.{field}\b', rf'\1{entry}', text)
        # Botania uses arrays of materials for its Orechid pools. Other recipes can use the chemicals.
        text = re.sub(r'new Material\[\] \{[^{}]+\}',
                      lambda row: re.sub(rf'\bGTMaterials\.{field}\b', entry, row[0]), text)
    return add_import(text, 'cc.aoii.mineralogy.Minerals') if 'Minerals.' in text else text


@before('classified/MinerModule.java')
def miner_module(text):
    """Keep the five space cargoes, their circuit, drone progression and fuels. Each shipment fits one stack."""
    cargoes = {14: 'AlienAlgae', 26: 'Uruium', 27: 'Bloodstone', 31: 'Vibranium', 32: 'Starmetal'}
    shipments = []
    for circuit, material in cargoes.items():
        route = re.search(rf'buildMinerModuleInputOres\({circuit}, (\d+), .*?ore\((\d+), {material}\)', text)
        if not route:
            raise ValueError(f'GTOCore changed space mining circuit {circuit} for {material}')
        tier, count = map(int, route.groups())
        shipments.append(f'        buildMinerModule({circuit}, {tier}, '
                         f'ChemicalHelper.get(TagPrefix.ore, GTOMaterials.{material}, {min(count, 64)}));')
    text = sub(r'(?s)    public static void init\(\) \{.*\Z',
               '    public static void init() {\n' + '\n'.join(shipments) + '\n    }\n}\n', text)
    text = sub(r'(?s)    @SafeVarargs\n.*?    private static void buildMinerModule\(String id, .*?\) \{',
               '    private static void buildMinerModule(int circuit, int minDroneTier, ItemStack cargo) {', text, 1)
    text = sub(r'(?m)^        SpaceResourceIndex\.add.*\n', '', text)
    text = sub(r'(?m)^import static [\w.]+\.GTO?Materials\.\*;\n', '', text, 2)
    for name in ('dev.gtoceum.core.common.data.GTOFluids', 'dev.gtoceum.core.common.data.GTOMaterials',
                 'com.gregtechceu.gtceu.common.data.GTMaterials', 'net.neoforged.neoforge.fluids.FluidStack'):
        text = add_import(text, name)
    fuels = (GTO_JAVA / 'api/data/RocketFuels.java').read_text()
    fuels = re.search(r'(?s)FluidStack\[\]\[\] fuels = \{.*?\n    };', fuels)
    return replace(text, {
        '    private static final int[] baseTime':
            f'    private static final {fuels[0]}\n    private static final int[] baseTime',
        'RocketFuels.fuels': 'fuels', 'minDroneTire': 'minDroneTier',
        'var build = MINER_MODULE_RECIPES.recipeBuilder(id +': 'MINER_MODULE_RECIPES.recipeBuilder("space_ore_" + circuit +',
        'notConsumable(RocketFuels.drones[i], 16)': 'notConsumable(new ItemStack(DrillingModule.drones[i], 16))',
        '.duration(baseTime[j] >> i);\n                for (ItemStack block : blocks) build.outputItems(block);\n'
        '                build.save();': '.duration(baseTime[j] >> i)\n                        .outputItems(cargo)\n'
        '                        .save();',
        'ModFluids.CRYO_FUEL.get()': '(net.minecraft.world.level.material.Fluid) GTOFluids.CRYO_FUEL.getSource()'})


@before('classified/DrillingModule.java')
def drilling_module(text):
    text = sub(r'(?m)^        SpaceResourceIndex\.add.*\n', '', text)
    text = add_import(text, 'dev.gtoceum.core.common.data.GTOFluids')
    return replace(text, {
        'private static final Item[] drones': 'static final Item[] drones',
        'ModFluids.CRYO_FUEL.get()': '(net.minecraft.world.level.material.Fluid) GTOFluids.CRYO_FUEL.getSource()'})


@before('classified/SpaceDebrisCollection.java')
def space_debris_collection(text):
    for name in ('dev.gtoceum.core.api.space.SpaceBody.Galaxy',
                 'dev.gtoceum.core.common.recipe.condition.GalaxyCondition',
                 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry',
                 'net.minecraft.world.item.ItemStack'):
        text = add_import(text, name)
    # The two rechargeable shuttles have no port yet. The six drones occupy indices 2 through 7.
    text = sub(r' +GTOItems.SMALL_SHUTTLE_MK[12].asItem\(\),', '                    null,', text)
    text = sub(r' +case 8 -> GTOItems.REALLY_MAX_BATTERY;\n', '', text)
    index = r'(?s) {8}for \(CosmicPileOutput output : outputs\) \{\s*SpaceResourceIndex.addDebris.*?\n {8}}\n'
    text = sub(index, '', text)
    return replace(text, {
        'int i = 0; i < drones.length': 'int i = 2; i < drones.length',
        'galaxy.getName().toLowerCase()': 'galaxy.name().toLowerCase(java.util.Locale.ROOT)',
        'output(Material material,': 'output(MaterialRegistryEntry material,',
        'builder.inputItems(Ingredient.of((TagKey<Item>) tag))': 'builder.inputItems((TagKey<Item>) tag, 1)',
        'builder.inputItems(Ingredient.of(item))': 'builder.inputItems(item.asItem())',
        'builder.chancedOutput(output.item.asItem(), output.baseMultiplier * (1 << i), '
        'new Chance(output.chancePer100Milli, output.chanceBoostPer100Milli))':
            'builder.chancedOutput(new ItemStack(output.item, output.baseMultiplier * (1 << i)), '
            'output.chancePer100Milli)'})


@before('classified/GasCollector.java', 'classified/PlanetaryGasCollector.java')
def gas_collector(text):
    """Binds each gas output to its real dimension."""
    text = add_import(text, 'dev.gtoceum.core.api.space.SpaceBody')
    text = re.sub(r'(?s)    private static void index\(.*?\n    }\n', '', text)
    text = re.sub(r'(?m)^        index\(.*\n', '', text)
    text = text.replace('Dimension.OVERWORLD.getOrbit()', 'SpaceBody.EARTH.orbit()')
    text = re.sub(r'Dimension\.(\w+)\.getOrbit\(\)', r'SpaceBody.\1.orbit()', text)
    text = re.sub(r'GTODimensions\.(BARNARDA_C|IO|GANYMEDE|GLACIO)\b', r'SpaceBody.\1.surface()', text)

    def bind(recipe):
        body = re.search(r'\.dimension\(SpaceBody\.(\w+)\.', recipe[0])
        return f'        if (SpaceBody.{body[1]}.installed()) {recipe[0].lstrip()}' if body else recipe[0]

    return sub(r'(?s)        (?:SPACE_)?GAS_COLLECTOR_RECIPES\..*?\.save\(\);', bind, text)


@before('classified/ExpertFluidProcessing.java')
def expert_fluid_processing(text):
    # The compiler can infer the two fixed Material arguments, but the tail holds registry entries.
    text = replace(text, {
        'Material... extra': 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry... extra',
        'for (Material m : extra)': 'for (var m : extra)',
        'c.chancedOutput(TagPrefix.dust, m,': 'c.chancedOutput(TagPrefix.dust, m.get(),'})
    # The explicit one-step probabilities are already the combined base yields.
    return sub(r'\s*\.chanceFunction\(ExpertFluidProcessing::oneStepChance\)', '', text)


@before('OpticalRecipe.java')
def optical_recipe(text):
    return replace(text, {'GTORecipeDataKeys.RAY_POLARIZATION, PI / 4':
                          'GTORecipeDataKeys.RAY_POLARIZATION, (float) (PI / 4)'})


@before('generated/PetrochemRecipes.java')
def petrochem_recipes(text):
    return sub(r'\n[ \t]*\.HU\(2\)', '', text)  # The steam cracker reads its thermal bath directly.


@before('classified/CosmosSimulation.java')
def cosmos_simulation(text):
    # Planetary simulations use the local survey registry and are built in CosmicSurveys.
    text = text[:text.index('        Int2ObjectOpenHashMap<')] + '    }\n}\n'
    element = '.inputFluids(GTOMaterials.CosmicElement, 1024000)'
    return replace(text, {element: element + '\n                .inputFluids(GTMaterials.Hydrogen, 1024000000)'
                                             '\n                .inputFluids(GTMaterials.Helium, 1024000000)'})


@before('FuelRecipe.java', 'classified/Centrifuge.java')
def water_gas(text):
    """GregTech Modern 8 has no recipe priorities. Nothing else takes Water Gas or burns Coal Slurry."""
    return re.sub(r'(?s)(recipeBuilder\("water_gas"\)(?:(?!\.save\().)*?) +\.priority\(1\)\n', r'\1', text)


@before('FuelRecipe.java', 'classified/AlchemyCauldron.java')
def temperatures(text):
    return sub(r'\.temperature\((\d+)\)', r'.heat(\1)', text)


@before('classified/ElectroPlating.java')
def electro_plating(text):
    fragment = 'CoreRecipes.optionalItem("extrabotany:spirit_fragment")'
    return replace(text, {'"extrabotany:spirit_fragment"': fragment, 'ELECTROPLATING_RECIPES.builder("animium")':
                          f'if ({fragment} != null) ELECTROPLATING_RECIPES.builder("animium")'})


@before('generated/DyeRecipes.java')
def dye_recipes(text):
    # The block map also serves GTOCore's spray can. GregTech Modern keys its dye fluids by colour.
    blocks = (GTO_JAVA / 'common/block/ColorBlockMap.java').read_text()
    colors = re.findall(r'ABSBuilder\.put\(DyeColor\.(\w+), (GTOBlocks\.ABS_\w+)\.get\(\)\);', blocks)
    if len(colors) != 16:
        raise ValueError('Review the changed ABS casing colours')
    head, tail = text.split('for (int i = 0; i < CHEMICAL_DYES.length; i++) {', 1)
    dyes = ''.join(f'abs(DyeColor.{color}, {block});\n        ' for color, block in colors if color != 'WHITE')
    text = head + dyes + tail[tail.index('EXTRACTOR_RECIPES.builder("farmersrespite_red_dye")'):]
    return text.rstrip().removesuffix('}') + '''
    private static void abs(DyeColor color,
                            net.neoforged.neoforge.registries.DeferredHolder<Block, ? extends Block> block) {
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


@before('generated/WoodRecipes.java')
def wood_recipes(text):
    names = {'Planks': '{}_planks', 'Log': '{}_log', 'LogStripped': 'stripped_{}_log', '': '{}',
             'Stripped': 'stripped_{}', 'PlankSlab': '{}_planks_slab', 'Fence': '{}_fence',
             'FenceGate': '{}_fence_gate', 'PlankStairs': '{}_planks_stairs'}
    text = sub(r'BotaniaBlocks\.(livingwood|dreamwood)(\w*)\.asItem\(\)',
               lambda m: f'CoreRecipes.modItem("botania:{names[m[2]].format(m[1])}")', text)
    entry = 'entries.add(new WoodTypeEntry.Builder('
    return replace(text, {f'{entry}BotaniaAPI.MODID,':
                          f'if (CoreRecipes.hasMods("botania")) {entry}CoreRecipes.BOTANIA,'})


@after('generated/WoodRecipes.java')
def saplings(text):
    # Shared inputs also have native recipes. Give the GTO product a selector.
    builder = 'EXTRACTOR_RECIPES.recipeBuilder(CoreRecipes.id(mane + "_sapling"))'
    return replace(text, {builder: f'var extraction = {builder};\n'
                                   '        if ("rubber".equals(mane)) extraction.circuitMeta(1);\n        extraction'})


@before('generated/GlassRecipe.java')
def glass_recipe(text):
    return replace(text, {'BlockEntry<Block> block': 'BlockEntry<? extends Block> block'})


@before('classified/FluidSolidfication.java')
def fluid_solidification(text):
    return replace(text, {'                .category(GTORecipeCategories.CONDENSE_FLUID_TO_DUST)\n': ''})


@before('classified/BiochemicaReaction.java', 'classified/BiochemicalExtraction.java')
def mob_samples(text):
    """Stellaris lacks these mobs. Use Glacio-gated catalysts and obtainable loot instead of creative spawn eggs."""
    for mob, egg, loot in [('pygro', 'PIGLIN', 'GOLD_INGOT'), ('pygro_brute', 'PIGLIN_BRUTE', 'GILDED_BLACKSTONE'),
                           ('mogler', 'HOGLIN', 'PORKCHOP'), ('sulfur_creeper', 'CREEPER', 'GUNPOWDER')]:
        sample = f'dev.gtoceum.core.api.registry.CoreItems.{mob.upper()}_SAMPLE.asItem()'
        text = text.replace(f'"ad_astra:{mob}_spawn_egg"', sample).replace(f'"{mob}_spawn_egg"', f'"{mob}_sample"')
        text = text.replace(f'.inputItems(Items.{egg}_SPAWN_EGG.asItem())', f'.inputItems(Items.{loot}, 16)')
    return text


@before('classified/Incubator.java', 'classified/BiochemicalExtraction.java')
def sprout_hearts(text):
    return replace(text, {'GTOOrganItems.tierOrgan(OrganType.HEART, OrganTier.SPROUT)': 'GTOItems.TIER_0_HEART'})


@before('classified/Incubator.java')
def incubator(text):
    return replace(text, {'ModFluids.CRYO_FUEL.get()': '(net.minecraft.world.level.material.Fluid) '
                                                       'dev.gtoceum.core.common.data.GTOFluids.CRYO_FUEL.getSource()'})


@before('classified/BiochemicalExtraction.java')
def biochemical_extraction(text):
    # Keep the guaranteed result and the heart used by the generator. Omit equipment-only byproducts.
    text = replace(text, {
        '.chancedOutput(GTOItems.TIER_0_HEART,': '.chancedOutput(GTOItems.TIER_0_HEART.asItem(),',
        'Tags.HUMAN_EGG': 'net.minecraft.world.item.crafting.Ingredient.of(Items.VILLAGER_SPAWN_EGG, '
                          'Items.WITCH_SPAWN_EGG)'})
    return sub(r'(?m)^ +\.chancedOutput\(GTOOrganItems\.tierOrgan\(.*\n', '', text)


@before('MachineRecipe.java')
def machine_recipe(text):
    # Modern's voltage coils stop at UV and MAX sensor defaults to LV. Resolve GTO's high tiers explicitly.
    def speed_hatch(match):
        rows = []
        tiers = 'LV MV HV EV IV LuV ZPM UV UHV UEV UIV UXV OpV MAX'.split()
        for tier in tiers if match[1] == 'ACCELERATE' else tiers[7:]:
            if match[1] == 'OVERCLOCK':
                corner = f'GTOItems.INTEGRATED_CONTROL_CORE_{tier}'
                side = 'GTItems.VOLTAGE_COIL_UV' if tier == 'UV' else f'GTOItems.{tier.upper()}_VOLTAGE_COIL'
            else:
                corner = 'GTOItems.MAX_SENSOR' if tier == 'MAX' else f'GTItems.SENSOR_{tier}'
                side = 'GTOItems.MAX_FIELD_GENERATOR' if tier == 'MAX' else f'GTItems.FIELD_GENERATOR_{tier}'
            rows.append(f'VanillaRecipeHelper.addShapedRecipe(GTOCore.id("{tier.lower()}_{match[1].lower()}_hatch"), '
                        f'GTOMachines.{match[1]}_HATCH[{tier}].asStack(), "CFC", "FAF", "CFC", '
                        f"'A', GTMachines.HULL[{tier}].asItem(), 'C', {corner}, 'F', {side});")
        return '\n        '.join(rows)

    text = sub(r'registerMachineRecipe\(GTOMachines\.(ACCELERATE|OVERCLOCK)_HATCH,[^;]+;', speed_hatch, text)
    text = replace(text, {'registerMachineRecipe(GTOMachines.':
                          'registerMachineRecipe(CoreRecipes.output(), GTOMachines.'})
    # Upgrading a stocked vault with a plain shaped recipe would discard its contents.
    return sub(r"('[ABV]', )MultiBlockG\.((?:ITEM|FLUID|GENERAL)_VAULT)\.asItem\(\)", r'\1net.neoforged.neoforge.'
               r'common.crafting.DataComponentIngredient.of(true, MultiBlockG.\2.asStack())', text)


@before('classified/AssemblerA.java')
def assembler_a(text):
    return replace(text, {
        'GTOBlocks.HEAT_PIPES[0]': 'GTOBlocks.NORMAL_HEAT_PIPE',
        '.inputItems(GTOItems.AIR_VENT)': '.inputItems(GTOItems.AIR_VENT.asItem())',
        '.outputItems(GTOMachines.VACUUM_INTERFACE)': '.outputItems(GTOMachines.VACUUM_INTERFACE.asItem())',
        'ASSEMBLER_RECIPES.builder("data_export_machine")':
            f'if ({LOADED % "ae2"}) ASSEMBLER_RECIPES.builder("data_export_machine")',
        'AEItems.CALCULATION_PROCESSOR_PRINT.asItem()':
            'RegistriesUtils.getItem("ae2:printed_calculation_processor")',
        '"gtmthings:mv_wireless_energy_receive_cover"':
            'dev.gtoceum.core.common.wireless.energy.WirelessReceivers.item(GTValues.MV, 1).asItem()'})


@before('HatchRecipe.java')
def hatch_recipe(text):
    text = replace(text, {
        'GTOMachines.TESSERACT_GENERATOR.asItem()': 'appeng.core.definitions.AEBlocks.INTERFACE.asItem()',
        # Modern's arms and conveyors end at OpV. Inline the unavailable GTMThings provider's ingredients.
        'ASSEMBLER_RECIPES.recipeBuilder("programmablec_hatch_"':
            f'if (tier < GTValues.MAX && {LOADED % "ae2"}) ASSEMBLER_RECIPES.recipeBuilder("programmablec_hatch_"',
        '.inputItems(CustomItems.VIRTUAL_ITEM_PROVIDER.asItem())':
            '.inputItems(CustomTags.LV_CIRCUITS)\n'
            '                    .inputItems(RegistriesUtils.getItem("ae2:quartz_vibrant_glass"))\n'
            '                    .inputItems(TagPrefix.foil, GTMaterials.PolyvinylChloride, 8)',
        '.inputItems(ROBOT_ARM.get(tier))': '.inputItems(GTItems.ROBOT_ARMS[tier])',
        '.inputItems(CONVEYOR.get(tier))': '.inputItems(GTItems.CONVEYOR_MODULES[tier])',
        # Modern stores registry entries in both arrays. Let the builder resolve them like the 4A hatches.
        'MachineDefinition hatch = GTOMachines.ENERGY_': 'var hatch = GTOMachines.ENERGY_'})
    return sub(r'MachineDefinition transformer;\s+transformer = GTMachines.TRANSFORMER',
               'var transformer = GTMachines.TRANSFORMER', text)


@before('GCYRecipes.java')
def gcy_recipes(text):
    text = add_import(text, 'com.gregtechceu.gtceu.common.data.machines.GCYMMachines.*', static=True)
    # Modern supplies IV through UV. Only the higher tiers need additional definitions.
    text = sub(r'(?m)^ +VanillaRecipeHelper\.addShapedRecipe\(true, "parallel_hatch_mk[1-4]"[^;]+;\n', '', text)
    return replace(text, {'PARALLEL[': 'dev.gtoceum.core.common.data.AdvancedParallelHatches.HATCH['})


@before('classified/FuelCellFuel.java')
def fuel_cell_fuel(text):
    text = replace(text, {'whole mol; see docs/fuel-cell-fuels.md.': 'whole mol.'})  # GTOCore has not published it.
    text = sub(r' +new FuelCellFuel\("ad_astra:cryo_fuel".*?\n', '', text)
    missing = 'throw new IllegalArgumentException("Missing fuel composition: " + fluidId);'
    return replace(text, {missing: 'return null;'})


@before('classified/FuelCell.java')
def fuel_cell(text):
    """Uses this reload's generator EU values. Modern's jetpack table only records durations."""
    text = replace(text, {
        '        IonCombinations.init();\n': '',
        'FlowFuelCellGenerator.Wrapper.ELECTROLYTES_PER_MATERIAL_PER_MILLIBUCKET.reference2LongEntrySet()'
        '.fastForEach(entry -> {': 'FlowFuelCellGenerator.electrolytes().forEach((material, density) -> {',
        '            var material = entry.getKey();\n            long density = entry.getLongValue();\n': '',
        'material.getName()': 'material.getId().getPath()',
        # Both source limits on the canner check the same thermal contact in Modern.
        '                .addCondition(HeatCondition.maximumMachineTemperature(10))\n': ''})
    # The amount of electrolyte is calculated from the selected fuel and membrane at run time.
    text = sub(r'material\.getFluid\(GTOFluidStorageKey\.(ENERGY_(?:STORAGE|RELEASE))\), 1000',
               r'material.getFluid(GTOFluidStorageKey.\1, 1)', text)
    text = sub(r'material\.getFluid\(GTOFluidStorageKey\.(ENERGY_(?:STORAGE|RELEASE))\), (190|200)',
               r'material.getFluid(GTOFluidStorageKey.\1, \2)', text)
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
    text = replace(text, {
        '/ fuel.amount();': '/ input.amount();',
        '(long) fuelEnergy, FUEL_ENERGY_MULTIPLIER': 'generatorEnergy, FUEL_ENERGY_MULTIPLIER',
        'reaction.ions(new IonAmount(Ions.PROTON, fuel.protons()), new IonAmount(Ions.CHLORIDE,':
            'reaction.ions(new IonAmount(Ions.CHLORIDE,',
        '.inputFluids(fluid, fuel.amount())': '.inputFluids(new FluidStack(fluid, Math.toIntExact(fuel.amount())))',
        ', "ad_astra:cryo_fuel"': ''})
    text = sub(r'Fluids\((\w+)\.getFluid\(\), ([^;]+)\);', r'Fluids(\1.getFluid(Math.toIntExact(\2)));', text)
    text = sub(r' +case "ad_astra:cryo_fuel" -> fuel.amount\(\);\n', '', text)
    text = sub(r'(?s)if \(fuel.fluidId\(\).equals\("ad_astra:cryo_fuel"\)\) \{.*?} else if', 'if', text)
    text = sub(r'import com\.gregtechceu\.gtceu\.common\.item\.armor\.PowerlessJetpack;', '', text)
    for name in ('net.minecraft.core.registries.BuiltInRegistries', 'net.minecraft.resources.Identifier',
                 'com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability',
                 'net.neoforged.neoforge.fluids.FluidStack'):
        text = add_import(text, name)
    return text


@before('misc/ComponentRecipes.java')
def component_recipes(text):
    """Keeps specialized and bulk routes. GregTech supplies ordinary LV through IV assembler recipes."""
    start = text.index('    private static void assembler(')
    end = text.index('    private static void assembly_line(')
    bulk = sub(r'(?ms)^        ASSEMBLER_RECIPES\.recipeBuilder\(.*?\.save\(\);\s*\n', '', text[start:end])
    text = replace(text[:start] + bulk + text[end:], {
        'ExResearchMachines.NICH_COMPUTING_COMPONENTS': 'OrbitalComputing.NICH.processor()',
        'ExResearchMachines.GWCA_COMPUTING_COMPONENTS': 'OrbitalComputing.GWCA.processor()',
        'Material... material': 'MaterialRegistryEntry... material',
        'VN[tier].toLowerCase()': 'VNL[tier]',
        'CraftingComponents.FLUID_REGULATOR.get(tier)': 'FLUID_REGULATORS[tier]',
        'CraftingComponents.INTEGRATED_CONTROL_CORE.get(tier)':
            'RegistriesUtils.getItem("gtoceum_core:" + VNL[tier] + "_integrated_control_core")'})
    fields = {'MOTOR': 'ELECTRIC_MOTORS', 'CONVEYOR': 'CONVEYOR_MODULES', 'PUMP': 'ELECTRIC_PUMPS',
              'PISTON': 'ELECTRIC_PISTONS', 'ROBOT_ARM': 'ROBOT_ARMS', 'EMITTER': 'EMITTERS',
              'SENSOR': 'SENSORS', 'FIELD_GENERATOR': 'FIELD_GENERATORS'}
    for name, field in fields.items():
        # Match Modern's recipe paths so CoreRecipes removes only the counterparts we actually emit.
        path = 'arm' if name == 'ROBOT_ARM' else name.lower()
        text = text.replace(f'(Item) {name}.get(tier)', f'{field}[tier].asItem()')
        text = text.replace(f'String.format("{path}_%s"', f'String.format("{field[:-1].lower()}_%s"')
    text = sub(r'if \((ComponentInAssemblyLines\[tier]) != null\) (\w+)\.researchNode\(\1\);',
               r'\2.addCondition(new ResearchCondition(ResearchNode.component(tier)));', text)
    for name in ('dev.gtoceum.core.api.space.OrbitalComputing', 'dev.gtoceum.core.api.research.ResearchNode',
                 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry',
                 'dev.gtoceum.core.common.recipe.condition.ResearchCondition'):
        text = add_import(text, name)
    return re.sub(r'(?m)[ \t]+$', '', text)


@before('generated/ElementCopying.java')
def element_copying(text):
    text = add_import(text, 'dev.gtoceum.core.api.recipe.DataDiscs')
    text = add_import(text, 'net.neoforged.neoforge.common.crafting.DataComponentIngredient')
    text = sub(r' +Element element = [^;]+;\n', '', text)
    return replace(text, {
        'List<Material> ': 'var ', 'for (Material e : ': 'for (var e : ',
        '(int) element.mass()': '(int) Math.max(1, e.getMass())',
        'GTOItems.DATA_DISC.get().getDisc(fluid)': 'DataDiscs.element(new FluidStack(fluid, 1000))',
        'GTOItems.DATA_DISC.get().getDisc(stack)': 'DataDiscs.element(stack)',
        '.inputItems(GTOItems.DATA_DISC)':
            '.inputItems(DataComponentIngredient.of(true, GTOItems.DATA_DISC.asStack()))',
        '.notConsumable(data)': '.notConsumable(DataComponentIngredient.of(true, data))',
        'SCANNER_RECIPES.recipeBuilder(e.getName())': 'SCANNER_RECIPES.recipeBuilder("element_" + e.getName())'})


@before('research/ScanningRecipes.java')
def scanning_recipes(text):
    # Missing items must never turn into a scan for the common barrier fallback.
    return sub(r'RegistriesUtils\.getItem\(("[\w.:/-]+")\)', r'\1', text)


@before('research/ResearchRecipes.java')
def research_recipes(text):
    text = add_import(text, 'dev.gtoceum.core.api.research.scanning.DataScanningManager')
    return replace(text, {'.researchPoints(ResearchTag.BIOLOGY, ': '.addData("biology_points", ',
                          'ScanningRecipes.init();': 'DataScanningManager.reload(ScanningRecipes::init);',
                          '.CWUt(4L << (i * 2))': '.CWUt(4 << (i * 2))'})


# Calls in all files --------------------------------------------------------------------------------------------------

def conditions(text):
    """GTOLib's recipe conditions."""
    patterns = {r'\.heat\((\d+)\)': r'new HeatCondition(false, \1)',
                r'\.maxHeat\((\d+)\)': r'new HeatCondition(true, \1)',
                r'\.vacuum\((\d+)\)': r'new VacuumCondition(\1)',
                r'\.restrictedMachine\(([^()]*(?:\([^()]*\)[^()]*)*)\)': r'new RestrictedMachineCondition(\1)'}
    for pattern, condition in patterns.items():
        text, count = re.subn(pattern, rf'.addCondition({condition})', text)
        if count:
            name = re.search(r'new (\w+)', condition)[1]
            text = add_import(text, f'dev.gtoceum.core.common.recipe.condition.{name}')
    if '.halfReaction(' in text:
        # Preserve the entire ion declaration, including chained builders and repeated ion entries.
        text = add_import(text, 'dev.gtoceum.core.api.electrochemistry.HalfReaction')
        text = replace_calls(text, '.halfReaction(', lambda arguments, _, end:
                             (f'.addData(HalfReaction.KEY, HalfReaction.encode({arguments}))', end))
    # MachinesNode awards one extra circuit per craft before parallel scaling.
    return text.replace('.addModifier(GTORecipeModifiers.MAGNETO_RESONANCE_BOOST_MODIFIER)',
                        '.addData("gtoceum_core:yield_research", "magneto_resonatic_circuit_upgrade")')


def research_gates(text, nodes):
    """GTOCore's research nodes as recipe conditions. An unknown one stays, so that its recipe does not compile."""
    def gate(match):
        node = nodes.get(match[1])
        return f'.addCondition(new ResearchCondition(ResearchNode.require("{node}")))' if node else match[0]

    gated = re.sub(r'\.researchNode\((?:\w+\.)?(\w+(?:\[\w+])?)\)', gate, text)
    if gated != text:
        text = add_import(gated, 'dev.gtoceum.core.api.research.ResearchNode')
        text = add_import(text, 'dev.gtoceum.core.common.recipe.condition.ResearchCondition')
    return text


def receivers(text):
    """GTO splits the receiver covers between GTMThings and GTOItems. Core registers both series by tier."""
    text = text.replace('WirelessMachines.WIRELESS_ENERGY_INTERFACE.asItem()', 'WirelessReceivers.INTERFACE.asItem()')
    text = text.replace('WirelessMachines.WIRELESS_COMPUTATION_HATCH_',
                        'GTOMachines.WIRELESS_NETWORK_COMPUTATION_HATCH_')
    tiers = {'LUV': 'LuV', 'OPV': 'OpV'}
    text, count = re.subn(
        r'\b(?:CustomItems|GTOItems)\.WIRELESS_ENERGY_RECEIVE_COVER_([A-Z]+)(_4A)?\b',
        lambda m: f'WirelessReceivers.item(GTValues.{tiers.get(m[1], m[1])}, {4 if m[2] else 1})', text)
    if count:
        text = add_import(text, 'dev.gtoceum.core.common.wireless.energy.WirelessReceivers')
        text = add_import(text, 'com.gregtechceu.gtceu.api.GTValues')
    return text


def chances(text):
    """GregTech Modern 8 has no chance per tier, so chances keep their base."""
    def base(arguments, text, end):
        while m := re.match(r'\s*\.(?:rise|drop)PerOverclock\(', text[end:]):
            end += m.end() + len(argument(text[end:], m[0])) + 1
        return arguments, end

    def input_chance(arguments, _, end):
        # The builder has no chanced input for a prefix and a material. Set the chance around a plain input, as its
        # own chancedInput does.
        match split_args(arguments):
            case [prefix, material, chance]:
                arguments = f'{prefix}, {material}).chance(ChanceLogic.getMaxChancedValue()'
                return f'.chance({chance}).inputItems({arguments})', end
        return f'.chancedInput({arguments})', end

    text = replace_calls(text, 'Chance.of(', base)
    text = replace_calls(text, 'new Chance(', lambda arguments, _, end: (split_args(arguments)[0], end))
    text = replace_calls(text, '.chancedInput(', input_chance)
    if 'ChanceLogic.' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.api.recipe.chance.logic.ChanceLogic')
    return text


def dimensions(source, text):
    text = text.replace('GTODimensions.ANCIENT_WORLD)', 'dev.gtoceum.core.ae.AncientWorld.DIMENSION)')
    # The two building worlds a Void Transporter opens. Their scanner recipes for Nether and End data stay out: those
    # dimensions are scanned on site, see api/recipe/DimensionRecords.
    if source != 'classified/WorldDataScanner.java':
        text = re.sub(r'\.dimension\(GTODimensions\.(FLAT|VOID)\)', r'.dimension(dev.gtoceum.core.common.machine.'
                      r'multiblock.electric.voidseries.VoidTransporterMachine.\1)', text)
    # A dimension record must compare all stack components. A plain item ingredient aliases all three records.
    levels = {'OVERWORLD': 'OVERWORLD', 'THE_NETHER': 'NETHER', 'THE_END': 'END'}
    names = '|'.join(levels)
    text, records = re.subn(rf'GTOItems\.DIMENSION_DATA\.get\(\)\.getDimensionData\(GTODimensions\.({names})\)',
                            lambda m: f'DimensionRecords.stack(Level.{levels[m[1]]})', text)
    text = re.sub(r'\.notConsumable\((DimensionRecords\.stack\(Level\.\w+\))\)', r'.notConsumable('
                  r'net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(true, \1))', text)
    text, found = re.subn(rf'\.dimension\(GTODimensions\.({names})\)', lambda m: f'.dimension(Level.{levels[m[1]]})',
                          text)
    if records:
        text = add_import(text, 'dev.gtoceum.core.api.recipe.DimensionRecords')
    return add_import(text, 'net.minecraft.world.level.Level') if records or found else text


def stacks(text):
    """Items and fluids in the forms that GregTech Modern 8's builders take."""
    # A fluid entry's source is generic, which matches both of FluidStack's fluid and holder constructors
    text, count = re.subn(r'new FluidStack\((GTOFluids\.\w+\.getSource\(\)),', r'new FluidStack((Fluid) \1,', text)
    if count:
        text = add_import(text, 'net.minecraft.world.level.material.Fluid')
    # Registrate's fluid entries hold the flowing fluid; GTOCore's recipes mean the source
    text = re.sub(r'\b(GTOFluids\.[A-Z_0-9]+)\.get\(\)(?!\.getSource)', r'\1.get().getSource()', text)
    # The builders take items, not blocks
    text = re.sub(r'\.(inputItems|outputItems|notConsumable|chancedOutput|chancedInput)\((GTO?Blocks\.[A-Z_0-9]+)'
                  r'(?:\.get\(\))?([,)])', r'.\1(\2.asItem()\3', text)
    # Crafting components hold item stacks where GTOCore's held items
    text = re.sub(r'\(Item\) ([A-Z_]+\.get\([^()]*\))', r'CoreRecipes.item(\1)', text)
    # GTOLib took item IDs as strings
    text = re.sub(r'\.(inputItems|outputItems)\(("[a-z0-9_]+:[a-z0-9_/.]+")', r'.\1(RegistriesUtils.getItem(\2)', text)
    return add_import(text, 'dev.gtoceum.core.utils.RegistriesUtils') if 'RegistriesUtils.' in text else text


def recipe_ids(text):
    text = re.sub(r'\b([A-Z][A-Z_0-9]*)\.builder\(', r'\1.recipeBuilder(', text)
    return replace_calls(text, '.recipeBuilder(',
                         lambda arguments, _, end: (f'.recipeBuilder(CoreRecipes.id({arguments}))', end))


# Single files, with core's recipe IDs --------------------------------------------------------------------------------

def guard(text, recipes, check):
    """Puts a condition in front of recipes, given as `TYPE:name`."""
    for recipe in recipes:
        recipe_type, name = recipe.split(':')
        builder = f'{recipe_type}_RECIPES.recipeBuilder(CoreRecipes.id("{name}"))'
        text = replace(text, {builder: f'if ({check}) {builder}'})
    return text


@after('classified/RarityForge.java', 'classified/Assembler.java')
def salvage(text):
    """The salvage materials changed IDs. Purity still has six grades, with a distinct floor per gem."""
    materials = {'common': 'mysterious_scrap_metal', 'uncommon': 'timeworn_fabric', 'rare': 'luminous_crystal_shard',
                 'epic': 'arcane_sands', 'mythic': 'godforged_pearl'}
    text = re.sub(rf'"apotheosis:({"|".join(materials)})_material"', lambda m: f'"apotheosis:{materials[m[1]]}"', text)
    names = '|'.join([*materials.values(), 'gem_dust', 'gem_fused_slate', 'gem_cutting_table', 'sigil_of_rebirth',
                      'sigil_of_enhancement'])
    return sub(rf'RegistriesUtils\.getItem\(("apotheosis:(?:{names})")\)', r'CoreRecipes.optionalItem(\1)', text)


@after('classified/Assembler.java')
def assembler(text):
    text = replace(text, {'RegistriesUtils.getItem("gtceu:double_steel_plate")':
                          'TagPrefix.plateDouble, GTMaterials.Steel'})
    return sub(r'(ASSEMBLER_RECIPES\.recipeBuilder\(CoreRecipes\.id\("(?:[a-z]+_power_amplifiers|rarity_forge)"\)\))',
               r'if (CoreRecipes.optionalItem("apotheosis:gem_dust") != null) \1', text)


@after('classified/RarityForge.java')
def rarity_forge(text):
    text = replace(text[:text.index('        Item[] MATERIAL = {')], {
        'public static void init() {': 'public static void init() {\n        '
                                       'if (CoreRecipes.optionalItem("apotheosis:gem_dust") == null) return;',
        'RegistriesUtils.getItem("gtceu:small_iron_dust")': 'TagPrefix.dustSmall, GTMaterials.Iron',
        'RegistriesUtils.getItem("gtceu:small_wrought_iron_dust")': 'TagPrefix.dustSmall, GTMaterials.WroughtIron',
        'RegistriesUtils.getItem("gtceu:small_steel_dust")': 'TagPrefix.dustSmall, GTMaterials.Steel'})
    text = re.sub(r'(?m)^import .*(?:PrimordialReconstructor|adventure\.Adventure|GTORecipeCategories).*;\n', '', text)
    return text + '        dev.gtoceum.core.api.recipe.GemUpgrades.register(gem);\n    }\n}\n'


@after('classified/Compressor.java')
def compressor(text):
    # Magmatter disables automatic material recipes. Compact it at the same cost as SpaceTime.
    return sub(r'(?s)        COMPRESSOR_RECIPES\.recipeBuilder\(CoreRecipes\.id\("spacetime_block"\)\).*?\.save\(\);',
               lambda m: m[0] + '\n\n' + m[0].replace('spacetime_block', 'magmatter_block')
               .replace('GTOMaterials.SpaceTime', 'GTOMaterials.Magmatter'), text)


@after('classified/StellarForge.java')
def stellar_forge(text):
    gem = 'CoreRecipes.optionalItem("apotheosis:gem_dust")'
    text = guard(text, ['STELLAR_FORGE:blazecube_plasma'], f'{gem} != null')
    return replace(text, {'RegistriesUtils.getItem("apotheosis:gem_dust")': gem,
                          'RegistriesUtils.getItem("deeperdarker:sculk_bone")': 'Items.SCULK_CATALYST'})


@after('classified/Extractor.java')
def extractor(text):
    breath = 'CoreRecipes.optionalItem("apothic_enchanting:infused_breath")'
    text = guard(text, ['EXTRACTOR:dragon_breath'], f'{breath} != null')
    # Masterful Botany supplies the native way to fill the reusable horn (Yggdrasil Branch).
    well = 'EXTRACTOR_RECIPES.recipeBuilder(CoreRecipes.id("the_water_from_the_well_of_wisdom"))'
    sunshine = '.recipeBuilder(CoreRecipes.id("liquid_sunshine"))'
    return replace(text, {
        'Ench.Items.INFUSED_BREATH.get()': breath,
        '        ' + well: '''        var filledHorn = CoreRecipes.optionalItem("masterfulbotany:gjallar_horn_full");
        var emptyHorn = CoreRecipes.optionalItem("masterfulbotany:gjallar_horn_empty");
        if (filledHorn != null && emptyHorn != null) ''' + well,
        'RegistriesUtils.getItem("mythicbotany:gjallar_horn_full")': 'filledHorn',
        'RegistriesUtils.getItem("mythicbotany:gjallar_horn_empty")': 'emptyHorn',
        # Shared inputs also have native recipes. Give the GTO product a selector.
        sunshine: sunshine + '.circuitMeta(1)'})


@after('processing/StoneDustProcess.java')
def stone_dust_process(text):
    # Far Orbits owns the terrain and its loot. Keep the standalone block for core-only runs.
    return replace(text, {'GTOBlocks.SATURN_RING_STONE.asItem()': 'java.util.Objects.requireNonNullElse('
                          'CoreRecipes.optionalItem("stellaris_far_orbits:saturn_ring_stone"), '
                          'GTOBlocks.SATURN_RING_STONE.asItem())'})


@after('processing/StoneDustProcess.java')
def gaia_core_dust(text):
    return replace(text, {
        'CoreRecipes.id("gaia_core_or1e")': 'CoreRecipes.id("gaia_core_dust_from_asteroid")',
        '.outputItems(TagPrefix.ore, GTOMaterials.GaiaCore)': '.outputItems(TagPrefix.dust, GTOMaterials.GaiaCore)',
    })


@after('processing/Lanthanidetreatment.java')
def adamantine_residue(text):
    return replace(text, {
        'CoreRecipes.id("raw_adamantine")': 'CoreRecipes.id("adamantine_compounds_dust")',
        '.chancedOutput(TagPrefix.rawOre, GTOMaterials.AdamantineCompounds,':
            '.chancedOutput(TagPrefix.dust, GTOMaterials.AdamantineCompounds,',
    })


@after('classified/IsaMill.java')
def mill_naquadah(text):
    # Enrichment happens in the mill and flotation cell. Both the raw and whole-block paths take a batch.
    text = sub(r'\.inputItems\(TagPrefix\.rawOre, GTMaterials\.NaquadahEnriched, 16\)',
               '.inputItems(TagPrefix.rawOre, GTMaterials.Naquadah, 16)', text, count=2)
    return sub(r'\.inputItems\(TagUtils\.createCItemTag\("ores/enriched_naquadah"\)\)',
               '.inputItems(TagUtils.createCItemTag("ores/naquadah"), 16)', text, count=2)


@after('magic/BotaniaRecipes.java')
def quartz_infusion(text):
    return replace(text, {
        '"iron_ore_to_quartz_ore", Items.IRON_ORE, new ItemStack(Items.NETHER_QUARTZ_ORE)':
            '"iron_ingot_to_quartz", Items.IRON_INGOT, new ItemStack(Items.QUARTZ)',
    })


@after('classified/BiochemicaReaction.java')
def biochemical_reaction(text):
    for recipe, item, ours in [
            ('eschericia_petri_dish', 'farmersdelight:minced_beef', 'farmersdelight:minced_beef'),
            ('brevibacterium_petri_dish', 'farmersdelight:rich_soil', 'farmersdelight:rich_soil'),
            ('hyperthermophilic_archaeon_dish', 'ad_astra:mercury_stone', 'stellaris_far_orbits:mercury_stone')]:
        found = f'CoreRecipes.optionalItem("{ours}")'
        text = guard(text, [f'BIOCHEMICAL_REACTION:{recipe}'], f'{found} != null')
        text = replace(text, {f'RegistriesUtils.getItem("{item}")': found})
    return text


@after('classified/Crystallization.java')
def crystallization(text):
    text = guard(text, ['CRYSTALLIZATION:soul_crystal'],
                 'CoreRecipes.soulShelf() != null && CoreRecipes.echoGrass() != null')
    return replace(text, {'.notConsumable("apotheosis:soul_touched_sculkshelf")':
                          '.notConsumable(CoreRecipes.soulShelf())',
                          'RegistriesUtils.getItem("deeperdarker:echo_soil")': 'CoreRecipes.echoGrass()'})


@after('classified/ArcGenerator.java')
def arc_generator(text):
    # The staged pack has Botania Revived. Only register the industrial route if its ingredient exists.
    text = guard(text, ['ARC_GENERATOR:sanguinite_dust'], 'CoreRecipes.blazeQuartz() != null')
    return replace(text, {'RegistriesUtils.getItem("botania:quartz_blaze")': 'CoreRecipes.blazeQuartz()'})


@after('MiscRecipe.java')
def misc_recipe(text):
    # Native carbon monoxide already owns circuit 1. Leave 2–6 for the other dimensions.
    text = sub(r'(AIR_SCRUBBER_RECIPES\.recipeBuilder\(CoreRecipes\.id\("overworld_scrubber"\)\)\s*\.circuitMeta\()1\)',
               r'\g<1>7)', text)
    # A bare concrete fluid input masks GregTech's block mold in its lookup tree.
    builder = 'FLUID_SOLIDFICATION_RECIPES.recipeBuilder(CoreRecipes.id("light_concrete_cobblestone"))'
    return replace(text, {builder: builder + '.circuitMeta(1)'})


@after('classified/Cutter.java', 'classified/ElectricCooking.java')
def food(text):
    """The food helpers take item IDs."""
    text = sub(r'StringUtils\.decompose\((\w+)\)\[1\]', r"\1.substring(\1.indexOf(':') + 1)", text)
    text = sub(r'\.(inputItems|outputItems)\((input[12]?|output[12]?)\b', r'.\1(CoreRecipes.modItem(\2)', text)
    # Farmer's Delight dropped its filling tag. These are the fillings in its own recipe.
    fillings = ', '.join(f'CoreRecipes.ingredient(TagUtils.createCItemTag("{tag}"))' for tag in (
        'foods/raw_meat', 'foods/safe_raw_fish', 'foods/vegetable', 'mushrooms'))
    return text.replace('TagUtils.createItemTag(RLUtils.fd("cabbage_roll_ingredients"))',
                        f'net.neoforged.neoforge.common.crafting.CompoundIngredient.of({fillings})')


@after('classified/Vanilla.java')
def travel_and_cooking(text):
    # Keep early travel on roads. The HV endpoint has its own assembler recipe.
    text = sub(r'(?m)^ *Ingredient lvBatteries = [^;]+;\n', '', text)
    text = sub(r'(?m)^ *VanillaRecipeHelper\.addShaped\w*Recipe\([^;]*?"travel_(?:staff|anchor)"[^;]*;\n', '', text)
    cooking = 'VanillaRecipeHelper.addShapedRecipe(true, GtoceumCore.id("electric_cooking"),'
    pot = 'CoreRecipes.optionalItem("farmersdelight:cooking_pot")'
    return replace(text, {cooking: f'if ({pot} != null) {cooking}',
                          """'D', RegistriesUtils.getItemStack("farmersdelight:cooking_pot")""": f"'D', {pot}"})


# Crafting, tags and mods in all files --------------------------------------------------------------------------------

def crafting(text):
    """GregTech Modern 8's crafting helpers take the recipe output first. A name given as a string gets core's
    namespace, as GTOCore's did; GregTech's helpers would put it under gtceu."""
    def helper(match):
        def convert(arguments, _, end):
            arguments = split_args(arguments)
            name = next((i for i, value in enumerate(arguments) if value not in ('true', 'false')), None)
            if name is not None and arguments[name].startswith('"'):
                arguments[name] = f'GtoceumCore.id({arguments[name]})'
            # The native tag overload emits smelting, which collides with the wrought iron furnace recipe.
            if match == 'addBlastingRecipe' and len(arguments) == 4 and 'hot_iron_ingot' in arguments[0]:
                name, ingredient, result, _ = arguments
                return ('com.gregtechceu.gtceu.data.recipe.builder.SimpleCookingRecipeBuilder'
                        f'.blasting({name}).input({ingredient}).output({result}).cookingTime(100)'
                        '.save(CoreRecipes.output())'), end
            return f'VanillaRecipeHelper.{match}(CoreRecipes.output(), {", ".join(arguments)})', end
        return convert

    for name in sorted(set(re.findall(r'\bVanillaRecipeHelper\.(\w+)\(', text))):
        text = replace_calls(text, f'VanillaRecipeHelper.{name}(', helper(name))
    return add_import(text, 'dev.gtoceum.core.GtoceumCore') if 'GtoceumCore.id(' in text else text


def tag_prefixes(text):
    """GTOCore's GTOTagPrefix extended GregTech's TagPrefix, so GregTech's prefixes were reachable through it."""
    own = set(re.findall(r'public static (?:final )?\w+(?:<[^>]*>)? (\w+)\s*[=;]',
                         (CORE_JAVA / 'api/data/tag/GTOTagPrefix.java').read_text()))
    text = re.sub(r'\bGTOTagPrefix\.(\w+)\b(?!\()', lambda m: m[0] if m[1] in own else f'TagPrefix.{m[1]}', text)
    if 'TagPrefix.' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.api.data.tag.TagPrefix')
    if 'import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.*;' in text:
        text = add_import(text, 'com.gregtechceu.gtceu.api.data.tag.TagPrefix.*', static=True)
    return text


def cleanrooms(text):
    """GTOCore's three levels as cleanroom types. The third is the law cleanroom."""
    levels = {'1': 'CleanroomType.CLEANROOM', '2': 'CleanroomType.STERILE_CLEANROOM',
              '3': 'GTOCleanroomTypes.LAW_CLEANROOM'}
    text = re.sub(r'(\.cleanroom\(|new CleanroomCondition\(\w+, )([123])\)', lambda m: f'{m[1]}{levels[m[2]]})', text)
    if 'GTOCleanroomTypes.' in text:
        text = add_import(text, 'dev.gtoceum.core.common.data.GTOCleanroomTypes')
    if re.search(r'\bCleanroomType\.', text):
        text = add_import(text, 'com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType')
    return text


# Mods that are not in the pack or whose recipes need an adapted loader. The report tells them apart.
PACK_MODS = {'apotheosis', 'botania', 'ars_nouveau', 'ae2wtlib'}
ABSENT_MODS = {'ad_astra', 'ad_astra_rocketed', 'mythicbotany', 'extrabotany', 'farmersrespite', 'computercraft', 'sfm',
               'sophisticatedbackpacks', 'sophisticatedstorage', 'gtmthings', 'torchmaster', 'deeperdarker'}
# RLUtils' shorthands for some of their namespaces
SHORTHANDS = {'ad': 'ad_astra', 'bot': 'botania', 'exbot': 'extrabotany', 'ars': 'ars_nouveau',
              'fr': 'farmersrespite', 'sp': 'sophisticatedbackpacks'}
MOD_NAME = re.compile(r'(?<!CoreRecipes\.optionalItem\()(?<!CoreRecipes\.modItem\()(?<!CoreRecipes\.hasMods\()'
                      rf'(?:"({"|".join(sorted(PACK_MODS | ABSENT_MODS))})[:"]|\bRLUtils\.({"|".join(SHORTHANDS)})\()')


def missing_mod(statement):
    """The mod that a statement needs without checking for it: in an ID, or as a string of its own."""
    statement = re.sub(r'\bCoreRecipes\.(?:optionalItem|modItem|hasMods)\([^()]*\)', '', statement)
    match = MOD_NAME.search(statement)
    return match and (match[1] or SHORTHANDS[match[2]])


def farmers_delight(text):
    """Runs each statement that names Farmer's Delight items only when the mod is installed."""
    text = re.sub(r'(\.(?:inputItems|outputItems|notConsumable)\()("farmersdelight:\w+")', r'\1CoreRecipes.modItem(\2)',
                  text)
    source, starts = Source(text), set()
    for match in re.finditer(r'"farmersdelight[:"]|\bRLUtils\.fd\(', text):
        if span := source.innermost(match.start()):
            statement = text[slice(*span)]
            if not re.match(r'\s*(?:if|private|public|static)\b', statement) and not missing_mod(statement):
                starts.add(span[0])
    for start in sorted(starts, reverse=True):
        text = text[:start] + 'if (CoreRecipes.hasMods("farmersdelight")) ' + text[start:]
    return text


def convert(source, classes, nodes):
    """A loader's text for core, before the compiler has seen it. `nodes` are the research nodes by GTOCore's names."""
    text = (GTO_JAVA / 'data/recipe' / source).read_text()
    if source in magic.SOURCES:
        text = magic.prepare(source, text)
    text = classes.port_imports(text.replace('package com.gtocore.', 'package dev.gtoceum.core.', 1))
    text = renamed(before.apply(source, text))
    if 'MultiStepItemHelper.' in text:
        text = add_import(text, 'dev.gtoceum.core.api.recipe.MultiStepItemHelper')
        text = re.sub(r'\.inputItems\((MultiStepItemHelper\.locateStep\(\w+, \d+\))\)',
                      r'.inputItems(MultiStepItemHelper.exact(\1))', text)
        text = re.sub(r"('H', )(MultiStepItemHelper\.toMultiStepItem\(GTOItems\.HOT_IRON_INGOT\.asStack\(\), \d+, 2\))",
                      r'\1MultiStepItemHelper.exact(\2)', text)
    text = receivers(research_gates(conditions(text), nodes))
    text = recipe_ids(stacks(dimensions(source, chances(class_names(text)))))
    text = after.apply(source, magic.guard(source, text))
    text = crafting(text.replace('.save()', '.save(CoreRecipes.output())'))
    # GTOCore's catalyst: one catalyst item of the material, used up whole from a bus and by one durability point from a
    # catalyst hatch (CatalystHatchPartMachine)
    text, catalysts = re.subn(r'\.catalyst\(([\w.]+)(?:,\s*1)?\)', r'.inputItems(GTOTagPrefix.CATALYST, \1)', text)
    if catalysts:
        text = add_import(text, 'dev.gtoceum.core.api.data.tag.GTOTagPrefix')
    # GregTech's lens tag by colour: GregTech Modern 8 has a field for each colour's tag
    text = re.sub(r'\bCustomTags\.lens\(DyeColor\.([A-Z_]+)\)', r'CustomTags.\1_LENS', text)
    text = farmers_delight(cleanrooms(tag_prefixes(text)))
    return add_import(text, 'dev.gtoceum.core.api.recipe.CoreRecipes')
