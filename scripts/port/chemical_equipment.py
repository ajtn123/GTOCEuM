# SPDX-License-Identifier: MIT
"""Pack controller crafts. Keep the original process, unlock and output for each machine."""
import re


# Each tuple is one recipe's ordered item charge. The installed structure supplies most of
# the working volume. Its controller pays for the controls, connections and special parts.
COMPONENTS = {
    'MachineRecipe.java': {
        'wood_distillation': (
            'GTBlocks.CASING_STAINLESS_CLEAN.asItem(), 4', 'GTBlocks.COIL_NICHROME.asItem(), 2',
            'CustomTags.ZPM_CIRCUITS, 4', 'GTItems.EMITTER_LuV, 2', 'pipeHugeFluid, StainlessSteel, 8',
            'GTItems.ELECTRIC_PUMP_IV, 4', 'plate, WatertightSteel, 8', 'plateDouble, StainlessSteel, 8'),
    },
    'classified/Assembler.java': {
        'dissolving_tank': (
            'GTMachines.HULL[GTValues.EV].asItem()', 'CustomTags.EV_CIRCUITS, 2', 'GTItems.ELECTRIC_PUMP_EV, 2',
            'TagPrefix.pipeNormalFluid, GTMaterials.Gold, 4', 'TagPrefix.plateDouble, GTMaterials.StainlessSteel, 8'),
        'digestion_tank': (
            'TagPrefix.frameGt, GTMaterials.TungstenSteel', 'CustomTags.IV_CIRCUITS, 2', 'GTItems.ELECTRIC_PUMP_EV',
            'TagPrefix.pipeNormalFluid, GTMaterials.Chromium, 2', 'TagPrefix.plateDouble, GTMaterials.Electrum, 2',
            'TagPrefix.plateDouble, GTMaterials.Cupronickel, 2', 'TagPrefix.plateDouble, GTMaterials.TungstenSteel, 4'),
        'vacuum_drying_furnace': (
            'TagPrefix.frameGt, GTMaterials.HSSE', 'GTItems.ELECTRIC_PUMP_IV, 2',
            'TagPrefix.plateDouble, GTMaterials.TitaniumTungstenCarbide, 2', 'CustomTags.IV_CIRCUITS, 2',
            'GTItems.ELECTRIC_PISTON_IV', 'TagPrefix.gear, GTMaterials.Iridium, 2',
            'TagPrefix.gearSmall, GTMaterials.Titanium, 4', 'TagPrefix.screw, GTOMaterials.Tantalloy61, 8'),
        'petrochemical_plant': (
            'TagPrefix.frameGt, GTMaterials.WatertightSteel, 4', 'GTBlocks.CASING_PTFE_INERT.asItem(), 4',
            'GTBlocks.COIL_HSSG.asItem(), 2', 'CustomTags.UHV_CIRCUITS, 4', 'GTItems.EMITTER_ZPM, 2',
            'GTItems.FLUID_REGULATOR_ZPM, 4', 'TagPrefix.pipeNonupleFluid, GTMaterials.StainlessSteel, 8',
            'TagPrefix.plateDouble, GTMaterials.StainlessSteel, 8'),
        'rare_earth_centrifugal': (
            'TagPrefix.plate, GTMaterials.Europium, 4', 'GTItems.ELECTRIC_MOTOR_UHV, 4',
            'TagPrefix.gear, GTMaterials.HSSS, 4', 'TagPrefix.rodLong, GTOMaterials.Mithril, 4',
            'TagPrefix.plate, GTMaterials.HSSE, 8', 'TagPrefix.wireFine, GTMaterials.Naquadria, 16',
            'CustomTags.UHV_CIRCUITS, 4', 'TagPrefix.plate, GTOMaterials.Stellite, 8'),
    },
    'classified/AssemblyLine.java': {
        'chemical_plant': (
            'TagPrefix.foil, GTMaterials.Polybenzimidazole, 16', 'TagPrefix.plate, GTMaterials.WatertightSteel, 8',
            'TagPrefix.rodLong, GTMaterials.Cupronickel, 8',
            'TagPrefix.pipeLargeFluid, GTMaterials.Polytetrafluoroethylene, 4',
            'GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.asItem(), 2', 'GTBlocks.CASING_PTFE_INERT.asItem(), 2',
            'CustomTags.LuV_CIRCUITS, 2', 'GTItems.ELECTRIC_MOTOR_LuV, 2',
            'TagPrefix.plateDouble, GTMaterials.WatertightSteel, 2'),
        'large_chemical_plant': (
            'GTBlocks.CASING_PTFE_INERT.asItem(), 8', 'TagPrefix.spring, GTMaterials.Neutronium, 8',
            'GTItems.FIELD_GENERATOR_UV, 4', 'CustomTags.UEV_CIRCUITS, 4',
            'TagPrefix.pipeNonupleFluid, GTMaterials.Polytetrafluoroethylene, 8',
            'GTItems.ELECTRIC_MOTOR_UHV, 8', 'GTItems.ELECTRIC_PUMP_UHV, 8', 'GTItems.FLUID_REGULATOR_UHV, 8',
            'TagPrefix.plateDouble, GTMaterials.WatertightSteel, 16'),
        'integrated_vapor_deposition_system': (
            'GTBlocks.CASING_PTFE_INERT.asItem(), 4', 'GTBlocks.CASING_TITANIUM_STABLE.asItem(), 4',
            'GTItems.FLUID_REGULATOR_UEV, 4', 'GTItems.ROBOT_ARM_UEV, 2', 'GTItems.FIELD_GENERATOR_UEV, 2',
            'GTItems.SENSOR_UEV, 4', 'TagPrefix.pipeNormalFluid, GTOMaterials.Enderium, 8',
            'CustomTags.UIV_CIRCUITS, 4', 'TagPrefix.plateDouble, GTOMaterials.Ignatius, 8'),
        'flotation_cell_regulator': (
            'GTMachines.HULL[GTValues.LuV].asItem()', 'GTOBlocks.FLOTATION_CELL.asItem(), 2',
            'TagPrefix.plateDouble, GTOMaterials.HastelloyN75, 4', 'TagPrefix.plateDouble, GTMaterials.IncoloyMA956, 4',
            'CustomTags.LuV_CIRCUITS, 2', 'GTItems.ELECTRIC_PUMP_LuV, 2', 'TagPrefix.gear, GTOMaterials.Stellite, 2',
            'TagPrefix.gearSmall, GTOMaterials.HastelloyN75, 4', 'TagPrefix.foil, GTMaterials.TungstenSteel, 8',
            'TagPrefix.cableGtQuadruple, GTMaterials.VanadiumGallium, 2'),
        'comprehensive_tombarthite_processing_facility': (
            'GTBlocks.CASING_HSSE_STURDY.asItem(), 8', 'TagPrefix.gear, GTMaterials.HSSS, 8',
            'GTItems.FIELD_GENERATOR_UEV, 4', 'GTItems.ELECTRIC_MOTOR_UIV, 8', 'GTItems.CONVEYOR_MODULE_UIV, 4',
            'GTItems.ELECTRIC_PUMP_UIV, 4', 'TagPrefix.pipeHugeFluid, GTOMaterials.Enderium, 8',
            'GTOTagPrefix.NANITES, GTOMaterials.Enderium, 4'),
        'mega_bath_tank': (
            'GTBlocks.CASING_PTFE_INERT.asItem(), 8', 'GTBlocks.CASING_GRATE.asItem(), 4',
            'GTItems.ELECTRIC_PUMP_UEV, 4', 'GTItems.ELECTRIC_MOTOR_UEV, 4', 'GTItems.FIELD_GENERATOR_UEV, 2',
            'CustomTags.UIV_CIRCUITS, 4', 'TagPrefix.pipeQuadrupleFluid, GTMaterials.Neutronium, 8',
            'TagPrefix.plate, GTOMaterials.Quicksilver, 8'),
        'mega_vacuum_drying_furnace': (
            'GTBlocks.CASING_GRATE.asItem(), 8', 'GTOItems.UEV_VOLTAGE_COIL, 4', 'GTItems.EMITTER_UEV, 4',
            'GTItems.SENSOR_UEV, 4', 'GTItems.ELECTRIC_PUMP_UEV, 8', 'GTItems.ELECTRIC_PISTON_UEV, 4',
            'CustomTags.UIV_CIRCUITS, 4', 'TagPrefix.cableGtHex, GTOMaterials.AbyssalAlloy, 4',
            'TagPrefix.pipeNormalFluid, GTMaterials.Neutronium, 8',
            'TagPrefix.plateDouble, GTOMaterials.TitanSteel, 8'),
        'cracker_hub': (
            'GTBlocks.CASING_TUNGSTENSTEEL_PIPE.asItem(), 8', 'GTBlocks.COIL_TRITANIUM.asItem(), 4',
            'GTItems.ELECTRIC_PUMP_UHV, 8', 'GTItems.EMITTER_UHV, 4', 'GTItems.SENSOR_UHV, 4',
            'CustomTags.UIV_CIRCUITS, 4', 'TagPrefix.wireGtOctal, GTMaterials.Mendelevium, 8',
            'GTOTagPrefix.FLAKES, GTOMaterials.TricalciumPhosphateCeramic, 16'),
        'high_temperature_reaction_hub': (
            'GTBlocks.CASING_INVAR_HEATPROOF.asItem(), 8', 'GTBlocks.COIL_CUPRONICKEL.asItem(), 4',
            'GTItems.ELECTRIC_PUMP_UHV, 8', 'GTItems.FIELD_GENERATOR_UHV, 4', 'GTItems.SENSOR_UHV, 4',
            'CustomTags.UIV_CIRCUITS, 4', 'GTOItems.SPACE_COOLANT_CELL_30K, 4',
            'GTOTagPrefix.FLAKES, GTOMaterials.MagnesiumOxideCeramic, 16'),
        'fuel_refining_complex': (
            'GTBlocks.CASING_PTFE_INERT.asItem(), 4', 'GTItems.ELECTRIC_MOTOR_LuV, 4',
            'GTItems.FLUID_REGULATOR_LuV, 2', 'TagPrefix.pipeNonupleFluid, GTMaterials.TungstenCarbide, 4',
            'GTItems.EMITTER_LuV, 2', 'CustomTags.ZPM_CIRCUITS, 4', 'GTItems.ELECTRIC_PUMP_ZPM, 4',
            'TagPrefix.plateDouble, GTMaterials.HSSE, 8'),
        'compound_distillation_fractionator': (
            'GTBlocks.CASING_STAINLESS_CLEAN.asItem(), 8', 'GTBlocks.COIL_NICHROME.asItem(), 4',
            'TagPrefix.pipeHugeFluid, GTMaterials.TungstenSteel, 8', 'GTItems.ELECTRIC_PUMP_UHV, 4',
            'GTItems.SENSOR_UEV, 4', 'CustomTags.UIV_CIRCUITS, 4', 'TagPrefix.wireGtHex, GTMaterials.AnnealedCopper, 8',
            'TagPrefix.plate, GTMaterials.WatertightSteel, 8'),
        'mega_brewer': (
            'GTBlocks.CASING_STAINLESS_CLEAN.asItem(), 8', 'GTItems.ELECTRIC_MOTOR_UHV, 4',
            'GTItems.ELECTRIC_PUMP_UEV, 8', 'TagPrefix.spring, GTOMaterials.Mithril, 4',
            'TagPrefix.pipeQuadrupleFluid, GTMaterials.VanadiumSteel, 8', 'CustomTags.UEV_CIRCUITS, 4',
            'TagPrefix.wireGtQuadruple, GTMaterials.RutheniumTriniumAmericiumNeutronate, 4',
            'TagPrefix.plateDouble, GTMaterials.Naquadah, 8'),
    },
    'classified/AssemblyLineA.java': {
        'dissolution_core': (
            'CustomTags.UIV_CIRCUITS, 4', 'GTItems.ELECTRIC_PUMP_UHV, 4', 'GTItems.ELECTRIC_MOTOR_UHV, 4',
            'TagPrefix.pipeQuadrupleFluid, GTMaterials.Neutronium, 8', 'GTItems.ROBOT_ARM_UHV, 2',
            'GTItems.FLUID_REGULATOR_UEV, 4', 'GTItems.FLUID_REGULATOR_UHV, 4', 'GTItems.FIELD_GENERATOR_UHV',
            'TagPrefix.plateDouble, GTMaterials.MaragingSteel300, 16',
            'TagPrefix.plateDouble, GTOMaterials.HastelloyX78, 16'),
        'flotation_cell_regulator_mega': (
            'GTMachines.HULL[GTValues.UEV].asItem()', 'GTOBlocks.FLOTATION_CELL.asItem(), 4',
            'TagPrefix.plateDouble, GTOMaterials.HastelloyX78, 4', 'TagPrefix.plateDouble, GTMaterials.IncoloyMA956, 4',
            'CustomTags.UEV_CIRCUITS, 4', 'CustomTags.UIV_CIRCUITS, 4', 'GTItems.ELECTRIC_PUMP_LuV, 2',
            'TagPrefix.gearSmall, GTOMaterials.Quantanium, 8', 'TagPrefix.gear, GTOMaterials.HastelloyX78, 4',
            'TagPrefix.foil, GTMaterials.TungstenSteel, 8',
            'TagPrefix.cableGtQuadruple, GTMaterials.VanadiumGallium, 4'),
        'molecular_oscillation_dehydrator': (
            'CustomTags.UEV_CIRCUITS, 4', 'TagPrefix.wireGtQuadruple, GTOMaterials.TitanSteel, 4',
            'TagPrefix.wireGtQuadruple, GTOMaterials.AbyssalAlloy, 4', 'GTItems.ELECTRIC_MOTOR_UHV, 4',
            'GTItems.FLUID_REGULATOR_UHV, 4', 'GTMachines.ROTOR_HOLDER[GTValues.UHV].asItem(), 2',
            'TagPrefix.gear, GTMaterials.IncoloyMA956, 4', 'TagPrefix.plateDense, GTOMaterials.Calorite, 2',
            'TagPrefix.plateDense, GTOMaterials.Ostrum, 2', 'TagPrefix.rotor, GTOMaterials.Adamantium, 4',
            'TagPrefix.rotor, GTMaterials.Neutronium, 4', 'TagPrefix.rotor, GTMaterials.HSSS, 4'),
        'magnetic_energy_reaction_furnace': (
            'CustomTags.UIV_CIRCUITS, 4', 'GTBlocks.CASING_HSSE_STURDY.asItem(), 4',
            'GTOItems.UHV_VOLTAGE_COIL, 4', 'TagPrefix.wireGtHex, GTOMaterials.Adamantine, 4',
            'TagPrefix.wireGtHex, GTMaterials.Neutronium, 4', 'GTItems.EMITTER_UEV, 4',
            'GTMachines.HI_AMP_TRANSFORMER_2A[GTValues.UEV].asItem()',
            'GTMachines.HI_AMP_TRANSFORMER_4A[GTValues.UEV].asItem()', 'GTMachines.TRANSFORMER[GTValues.UEV].asItem()',
            'GTOItems.HIGHLY_INSULATING_FOIL, 8', 'TagPrefix.foil, GTMaterials.Polycaprolactam, 8',
            'GTOTagPrefix.FLAKES, GTOMaterials.MagnesiumOxideCeramic, 16'),
        'giant_electrochemical_workstation': (
            'CustomTags.UEV_CIRCUITS, 4', 'GTItems.EMITTER_UHV, 4', 'GTOItems.UHV_VOLTAGE_COIL, 4',
            'TagPrefix.wireFine, GTOMaterials.CarbonNanotubes, 16',
            'TagPrefix.wireFine, GTOMaterials.TitaniumDioxideNanotubes, 16', 'GTOItems.UEV_VOLTAGE_COIL, 4',
            'TagPrefix.plateDouble, GTMaterials.RhodiumPlatedPalladium, 8',
            'TagPrefix.plateDouble, GTMaterials.HSSS, 8',
            'TagPrefix.plateDouble, GTMaterials.CobaltBrass, 8', 'TagPrefix.plateDouble, GTMaterials.Platinum, 8',
            'TagPrefix.wireGtDouble, GTOMaterials.Enderite, 32'),
    },
}

# Retain access to these earlier research-gated controllers. A production run only needs
# one example in its bus, and disassembly excludes it from the refunded components.
TOOLS = {
    'petrochemical_plant': 'MultiBlockA.CHEMICAL_PLANT.asItem()',
    'flotation_cell_regulator_mega': 'MultiBlockA.INDUSTRIAL_FLOTATION_CELL.asItem()',
}

# Original output stacks and recycling flags stay in the loader. Use the same voltage
# progression as the machines formerly consumed in the center of the grid.
HAND = {
    'liquefaction_furnace': (
        'ABA', 'CDC', 'EFE', {
            'A': 'new MaterialEntry(TagPrefix.plate, GTMaterials.Invar)',
            'B': 'GTItems.ELECTRIC_PISTON_LV.asItem()',
            'C': 'new MaterialEntry(TagPrefix.cableGtDouble, GTMaterials.Nickel)',
            'D': 'GTMachines.HULL[GTValues.LV].asItem()',
            'E': 'GTItems.VOLTAGE_COIL_LV.asItem()',
            'F': 'CustomTags.LV_CIRCUITS'}),
    'gas_compressor': (
        'ABA', 'CDC', 'EFE', {
            'A': 'new MaterialEntry(TagPrefix.pipeHugeFluid, GTMaterials.Steel)',
            'B': 'GTItems.ELECTRIC_PISTON_LV.asItem()',
            'C': 'GTItems.FLUID_REGULATOR_LV.asItem()',
            'D': 'GTMachines.HULL[GTValues.LV].asItem()',
            'E': 'new MaterialEntry(TagPrefix.plateDense, GTMaterials.Steel)',
            'F': 'CustomTags.LV_CIRCUITS'}),
    'reaction_furnace': (
        'ABA', 'CDC', 'EFE', {
            'A': 'GTBlocks.COIL_CUPRONICKEL.asItem()',
            'B': 'GTItems.ELECTRIC_MOTOR_LV.asItem()',
            'C': 'new MaterialEntry(TagPrefix.cableGtOctal, GTMaterials.Iron)',
            'D': 'GTMachines.HULL[GTValues.MV].asItem()',
            'E': 'GTMachines.GOLD_DRUM.asItem()',
            'F': 'CustomTags.MV_CIRCUITS'}),
    'crystallization_chamber': (
        'ABA', 'CDC', 'EFE', {
            'A': 'GTBlocks.COIL_CUPRONICKEL.asItem()',
            'B': 'GTItems.ELECTRIC_PUMP_LV.asItem()',
            'C': 'GTItems.FLUID_REGULATOR_MV.asItem()',
            'D': 'GTMachines.HULL[GTValues.LV].asItem()',
            'E': 'new MaterialEntry(TagPrefix.pipeHugeFluid, GTMaterials.Gold)',
            'F': 'CustomTags.MV_CIRCUITS'}),
    # The Cracking Unit is placed immediately in front of the bank and paid for there.
    'large_cracker': (
        'ABA', 'C C', 'ABA', {
            'A': 'GTItems.FIELD_GENERATOR_LuV.asItem()',
            'B': 'CustomTags.UV_CIRCUITS',
            'C': 'new MaterialEntry(TagPrefix.spring, GTMaterials.Naquadah)'}),
    'large_crystallization_chamber': (
        'ABA', 'CDC', 'EFE', {
            'A': 'new MaterialEntry(TagPrefix.spring, GTMaterials.Naquadah)',
            'B': 'GTItems.ELECTRIC_PUMP_LuV.asItem()',
            'C': 'GTItems.FIELD_GENERATOR_LuV.asItem()',
            'D': 'GTMachines.HULL[GTValues.LuV].asItem()',
            'E': 'GTItems.SENSOR_LuV.asItem()',
            'F': 'CustomTags.UV_CIRCUITS'}),
    'chemical_vapor_deposition': (
        'ABA', 'CDC', 'EFE', {
            'A': 'new MaterialEntry(TagPrefix.pipeTinyFluid, GTMaterials.Polytetrafluoroethylene)',
            'B': 'new MaterialEntry(TagPrefix.plate, GTMaterials.StainlessSteel)',
            'C': 'GTItems.FLUID_REGULATOR_HV.asItem()',
            'D': 'GTMachines.HULL[GTValues.HV].asItem()',
            'E': 'new MaterialEntry(TagPrefix.pipeTinyFluid, GTMaterials.TungstenCarbide)',
            'F': 'CustomTags.HV_CIRCUITS'}),
}


def controller_components(text, path, inputs):
    """Change only the item inputs, retaining every original fluid, output and condition."""
    head = f'.recipeBuilder(CoreRecipes.id("{path}"))'
    if text.count(head) != 1:
        raise ValueError(f'Check controller craft {path}')
    start = text.index(head) + len(head)
    end = text.index(';', start)
    body = text[start:end]
    suffix = re.search(r'\.(?:inputFluids|outputItems)\(', body)
    if not suffix or body.count('.outputItems(') != 1 or '.save(' not in body:
        raise ValueError(f'Check craft order of {path}')
    item_calls = r'(?:\s*\.(?:inputItems|notConsumable)\((?:[^()\n]|\([^()\n]*\))*\))+\s*'
    if (not re.fullmatch(item_calls, body[:suffix.start()]) or
            re.search(r'\.(inputItems|notConsumable)\(', body[suffix.start():])):
        raise ValueError(f'Check item charge of {path}')
    parts = [f'.inputItems({item})' for item in inputs]
    if path in TOOLS:
        parts.append(f'.notConsumable({TOOLS[path]})')
    machine = text[:start - len(head)].rpartition('\n')[2].strip()
    limit = {'ASSEMBLER_RECIPES': 9, 'ASSEMBLY_LINE_RECIPES': 16}.get(machine)
    if limit is None or len(parts) > limit:
        raise ValueError(f'Check {len(parts)} input slots for {path} on {machine}')
    step = '\n                '
    return text[:start] + step + step.join(parts) + step + text[start + suffix.start():]


def shaped(text, path, grid):
    head = f'VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("{path}"), '
    if text.count(head) != 1:
        raise ValueError(f'Check hand craft {path}')
    begin = text.index(head) + len(head)
    end = text.index(');', begin)
    stack = text[begin:end].partition(', "')[0]
    # GTO passes the item. GT8's helper takes its stack, including on a second conversion.
    if stack.endswith('.asItem()'):
        stack = f'new ItemStack({stack})'
    if not re.fullmatch(rf'new ItemStack\(MultiBlock[A-Z]\.{path.upper()}\.asItem\(\)\)', stack):
        raise ValueError(f'Check controller output of {path}')
    *rows, ingredients = grid
    parts = [f'"{row}"' for row in rows]
    parts.extend(f"'{key}', {value}" for key, value in ingredients.items())
    return text[:begin] + stack + ', ' + ', '.join(parts) + text[end:]


def cleaning_hatch_order(text):
    """GT8 snapshots shaped recycling inputs when the craft is registered."""
    def craft(name):
        prefix = f'VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), true, GtoceumCore.id("{name}"), '
        rows = list(re.finditer(r'(?m)^ +' + re.escape(prefix) + r'[^;]+;\n', text))
        if len(rows) != 1 or 'RegistriesUtils.getItemStack("gtceu:cleaning_maintenance_hatch")' not in rows[0][0]:
            raise ValueError(f'Check cleaning hatch craft {name}')
        return rows[0]

    base = craft('cleaning_maintenance_hatch')
    upgrade = craft('cleaning_configuration_maintenance_hatch')
    if base.start() < upgrade.start():
        return text
    # Replace GT8's UV composition before valuing any of the four HV hatches in the upgrade.
    return text[:upgrade.start()] + base[0] + text[upgrade.start():base.start()] + text[base.end():]


def apply(source, text):
    for name, parts in COMPONENTS.get(source, {}).items():
        text = controller_components(text, name, parts)
    if source == 'classified/Vanilla.java':
        text = cleaning_hatch_order(text)
        for name, grid in HAND.items():
            text = shaped(text, name, grid)
    return text
