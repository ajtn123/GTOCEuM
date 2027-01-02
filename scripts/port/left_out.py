# SPDX-License-Identifier: MIT
"""Why core does without some of GTOCore's recipes, machines and builder calls.

port-recipes and port-machines leave out what has a reason here, and write it to docs/generated/left-out-recipes.md and
left-out-machines.md. They still try what is MISSING: it comes back by itself once core has what it needs. check-tools
fails if something is left out without a reason, or if a reason is no longer needed.
"""
import re
from collections import defaultdict
from fnmatch import fnmatchcase
from typing import NamedTuple

from port import magic
from port.recipe_rewrites import ABSENT_MODS
from workspace import write_changed

MISSING, DONE, UNWANTED, UNKNOWN = 'Missing', 'Done another way', 'Left out on purpose', 'Not reviewed'
INTRODUCTIONS = {
    MISSING: 'Core does not have what these need yet. Each run tries them again.',
    DONE: 'The pack has these too, but not from this converter.',
    UNWANTED: 'The pack does without these.',
    UNKNOWN: 'They do not compile and have no reason yet.'}


class Reason(NamedTuple):
    title: str
    text: str  # With links from docs/generated/
    names: dict[str, str] = {}  # {loader: recipes, machines or builder calls}. A * stands for anything, even a loader.
    statements: dict[str, list[str]] = {}  # {loader: patterns that find its other statements}
    mods: frozenset[str] = frozenset()  # Whatever needs these mods


def code(path):
    """A link to one of core's classes."""
    return f'[{path.rpartition("/")[2]}](../../core/src/main/java/dev/gtoceum/core/{path}.java)'


SPACE = '[classes of its own](../../core/src/main/java/dev/gtoceum/core/api/space)'

# Recipes -------------------------------------------------------------------------------------------------------------

HATCHES = [r'\bMEHatchRecipes\.register\w+\(\);']
RECIPES = {
    MISSING: [
        Reason('Steam, mana and universal pipes',
               'The steam pipe carries any amount of steam. The six mana pipes carry 50,000 to 1,600,000 mana/t. The '
               'six universal pipes carry items and fluids together, 64 to 2,048 items and as many buckets a second. '
               'Core has no pipes of its own.',
               {'MiscRecipe.java': 'steam_pipe *_mana_pipe *_universal_pipe'}),
        Reason('Normal Muffler Pipe',
               'It leads the smoke of muffler hatches to an Exhaust Fan. Without it, the fan is an ordinary muffler '
               'that needs [three free blocks](../core/machines.md#parts) in front.',
               {'classified/AssemblerA.java': 'normal_muffler_pipe'}),
        Reason('Time Twister',
               'A click speeds up a machine for wireless EU or mana. The World Accelerators of GregTech Modern 8 come '
               'closest.', {'classified/Vanilla.java': 'time_twister'}),
        Reason('Vajras',
               'Electric tools from HV to IV that do the work of several others. Their tool types belong to GTOLib, '
               'which is private.', {'MiscRecipe.java': 'hv_vajra ev_vajra iv_vajra'}),
        Reason('Simple Crafting Terminal',
               'An early AE2 terminal that works on the container behind it, without a network or power.',
               {'classified/Vanilla.java': 'simple_crafting_terminal'}),
        Reason('Order and Pattern Modifier Pro',
               'An Order asks the ME network for all blocks of a multiblock, or for a list of goods, as one job. The '
               "Pattern Modifier Pro changes the amounts of all patterns inside a provider. ExtendedAE's Pattern "
               'Modifier does so for the patterns in its own window.',
               {'classified/Vanilla.java': 'order pattern_modifier_pro'}),
        Reason('Small Shuttles',
               'They serve the two lowest tiers of Space Debris Collection. The six drones above them work.',
               {'classified/AssemblerA.java': 'small_shuttle_mk1',
                'classified/PrecisionAssembler.java': 'small_shuttle_mk2'}),
        Reason('Data tests of large cells',
               'The Data Storage Testing Plant takes the cell components up to 256K and the infinite one, but not '
               'those of 1M to 256M. Core has them under other names.',
               {'research/ResearchRecipes.java': 'tier6 tier7 tier8 tier9 tier10'}),
        Reason('Cryo Fuel in the Rocket Engine',
               '10 mB give 512 EU/t for 480 ticks. Core has the fuel under another name.',
               {'FuelRecipe.java': 'rocket_engine_fuel_7'}),
        Reason('Air of the Otherside',
               'There, the Air Scrubber makes 800 mB of XP Juice from 1,000 mB of water. GTOCore means the dimension '
               'of Deeper and Darker, and the pack has that of World of Silence.',
               {'MiscRecipe.java': 'otherside_scrubber'}),
        Reason('Infused Breath in the Canner',
               "Dragon's Breath and 1,000 mB of XP Juice give three. Here only the enchanting table makes it.",
               {'classified/Canner.java': 'infused_breath'}),
        Reason('Happy Water God Statue',
               'A trophy for the end of the game. Core has the Happy Water God Core, which has no other use.',
               {'classified/SuprachronalAssemblyLine.java': 'happy_water_god_statue'}),
        Reason('Magnetized snacks', 'Five kinds of food from the Polarizer.',
               {'classified/Polarizer.java': 'magnetized_golden_apple magnetized_enchanted_golden_apple '
                                             'magnetized_golden_carrot magnetized_golden_melon_slice '
                                             'magnetized_guanyin_soil'})],
    DONE: [
        Reason('AE2 machines and parts',
               f"`port-ae` converts most of them into {code('ae/GeneratedAERecipes')}, also those of GTOCore's "
               f'`MEHatchRecipes.java`. They are not listed here. {code("ae/AEProgression")} has the others.',
               {'classified/Vanilla.java': 'exchange_storage_monitor me_pattern_content_sort_machine'},
               dict.fromkeys(['GTMTRecipe.java', 'classified/Assembler.java', 'classified/AssemblyLine.java',
                              'classified/AssemblyLineA.java'], HATCHES)
               | {'classified/Vanilla.java': [*HATCHES, r'addUpg\(GTAEMachines\.']}),
        Reason('Replaced by AE2 and its add-ons',
               "The [disk array](../core/ae2.md#storage) takes the place of the ME Storage, AE2's ME Interface that of "
               'the Tesseract Generator, the [Universal Terminal](../pack/ae-addons.md#terminals-and-parts) that of '
               'the wireless 2-in-1 terminal, and the [ME Teleportation '
               'Endpoint](../pack/transportation.md#me-teleportation) that of the Dimension Scepter. ME Requester has '
               'a recipe of its own for its wireless terminal. Algae farms use ordinary buses in place of the ME Algae '
               'Access Hatch.',
               {'classified/Assembler.java': 'me_storage',
                'classified/Vanilla.java': 'tesseract_generator me_2in1_terminal_wireless wireless_requester_terminal '
                                           'dimension_scepter algae_access_hatch'}),
        Reason('GTMThings',
               'The pack does not have the mod. [ME networks](../core/power.md) carry energy, items and fluids without '
               'wires, and the ME Energy Monitor shows their power.',
               {'GTMTRecipe.java': 'wireless_energy_monitor wireless_energy_terminal programmable_cover '
                                   '*_transfer_cover virtual_*_provider',
                'classified/Vanilla.java': 'creative_laser_hatch'}, mods=frozenset({'gtmthings'})),
        Reason('Space machines',
               f'Core has {SPACE} for them, with their recipes. See [Space](../core/space.md).',
               {'classified/Vanilla.java': 'satellite_control_center *_photovoltaic_sail_controller '
                                           '*_photovoltaic_power_station',
                'classified/AssemblyLine.java': 'space_elevator assembler_module resource_collection_module '
                                                'space_probe_surface_reception gwca_cooling_components '
                                                'graviton_computer_casing1',
                'classified/AssemblyLineA.java': 'planet_core_drilling',
                'processing/NewResearchSystem.java': 'make_nich_cooling_components make_nich_computing_components',
                'classified/CircuitAssembler.java': 'planet_data_chip', 'classified/Scanner.java': 'planet_data_chip'}),
        Reason('Ad Astra',
               'Stellaris and Far Orbits take its place, with [rockets, suits and stations](../core/space.md) of their '
               "own, so GTOCore's `SpaceStationRecipes.java` is not ported. GTOCore gives research points for scanned "
               f'rockets, and core for surveyed planets, see {code("api/space/PlanetDiscovery")}.',
               {'classified/ArcGenerator.java': 'ice_shard', 'classified/Assembler.java': 'rocket_nose_cone'},
               {'MiscRecipe.java': [r'for \(Identifier hasGlobe :'],
                'generated/WoodRecipes.java': [r'WoodTypeEntry\.Builder\(AdAstra\.']},
               frozenset({'ad_astra', 'ad_astra_rocketed'})),
        Reason('Dimension records',
               f'{code("api/recipe/DimensionRecords")} adds the recipes for all dimensions of the pack.',
               {'classified/WorldDataScanner.java': 'nether_data end_data otherside_data'},
               {'MiscRecipe.java': [r'for \(Identifier layer :']}),
        # Before the first magic machines, whose *_mana_input_hatch also fits these
        Reason('Wireless mana, amplifiers and the Mana Heater',
               'Mana Distributors, ME networks and the Advanced Heat Hatch [do their work](../core/magic.md#left-out).',
               {'magic/MagicRecipesA.java': '*_wireless_mana_input_hatch *_wireless_mana_output_hatch '
                                            'mana_amplifier_hatch me_mana_amplifier_hatch mana_heater',
                'magic/MagicRecipesB.java': '*_wireless_mana_input_hatch *_wireless_mana_output_hatch'}),
        Reason('First magic machines',
               f'{code("common/recipe/StarterMagicRecipes")} and {code("data/recipe/magic/LaurerilRecipes")} have '
               'their recipes. What these machines need from the loaders is in more files of `data/recipe/magic/` and '
               'not listed here. A datapack recipe makes Heretical Mechanical Casings, because only JSON can name '
               'enchanted books. The Mana Beam Assembler and GregTech assemblers do the work of the tiered mana '
               'assemblers.',
               {'classified/Vanilla.java': 'laureril_mana_pool large_laureril_mana_pool mana_beam_assembler',
                'classified/Polarizer.java': 'magnetized_mana_cookie',
                'magic/ArsNouveauRecipes.java': 'standard_laureril_source_jar large_laureril_source_jar',
                'magic/MagicRecipesA.java': 'heretical_mechanical_casing exp_obelisk '
                                            'pulse_machine_maintenance_pedestal *_mana_hull *_mana_generator '
                                            '*_primitive_magic_energy alchemy_cauldron village_trading_station '
                                            'stopgap_measures wreath *_mana_assembler',
                'magic/MagicRecipesB.java': '*_mana_input_hatch *_mana_output_hatch *_mana_extract_hatch'}),
        Reason(magic.NATIVE,
               "The mods' own kinds of recipe stay as the mods ship them. The pack's magic machines make the same "
               "things, except for GTOCore's two test recipes, Botania's Kvasir Mead and ores: flowers make "
               '[no ores](../core/mining.md#other-ore-sources) in this pack.'),
        Reason(magic.TRADES,
               "The portal machines run the pack's own elven trades, at their ratios and for their mana."),
        Reason('Trading and drinks',
               f"{code('common/recipe/TradeRecipes')} has the Virtual Coin Miner and the drinks of GTOCore's "
               "`ColaRecipes.java`, which is not ported. The drinks take plain golden apples, Farmer's Delight's apple "
               "cider and Mineralogy's lunar cheese.", {'classified/AssemblyLineA.java': 'virtual_coin_miner'}),
        Reason('Gem filter and General Vault',
               f"{code('integration/apotheosis/GemFilter')} has a recipe of its own. GTOCore's General Vault keeps the "
               'contents of the vaults it is made from. Here its recipe only takes [empty '
               'ones](../core/ae2.md#storage).',
               {'classified/Vanilla.java': 'gem_item_filter'},
               {'MachineRecipe.java': [r'GTRecipes\.RECIPE_MAP\.compute\(']}),
        Reason("GregTech's own recipes",
               'GregTech Modern 8 has recipes for resistors, dual hatches and its mega furnaces. Its Large Material '
               "Press stands in for the Large Bender and the Large Forming Press. GTOCore's changed copies of "
               "GregTech's loaders are [not ported](../core/recipes.md#gregtechs-own-recipes) either.",
               {'classified/Assembler.java': 'resistor', 'HatchRecipe.java': 'dual_import_bus_* dual_export_bus_*',
                'GCYRecipes.java': 'mega_blast_furnace', 'classified/Vanilla.java': 'mega_alloy_blast_smelter',
                'MachineRecipe.java': 'large_bender large_forming'}),
        Reason('Solid fuels',
               f"GregTech's boilers read the burn time of every item, and {code('common/recipe/FurnaceFuels')} does so "
               "for core's recipe types.", statements={
                   'FuelRecipe.java': [r'for \(var fuel : FurnaceFuels\.', r'addSolidFuel\(resLoc\.',
                                       r'for \(var fuelEntry : FurnaceBlockEntity\.']}),
        Reason('Recipes of other mods',
               'Apotheosis has its own for the Sigil of Socketing, and Ars Nouveau for the ME Source Jar.',
               {'classified/Vanilla.java': 'sigil_of_socketing'},
               {'magic/ArsNouveauRecipes.java': [r'MultiblockImbuementRecipe\(5, true, "arseng_me_source_jar"']})],
    UNWANTED: [
        Reason('Nuke and Area Destruction Tools',
               'They use explosions of GTOLib, which is private. The Leptonic Charge and the Naquadria Charge have '
               'recipes without the Nuke.',
               {'classified/Assembler.java': 'nuke_bomb leptonic_charge naquadria_charge_a',
                'magic/MagicRecipesA.java': 'area_destruction_tools'}),
        Reason('Monitors', 'The monitor system is [All Rights Reserved](../LICENSING.md#sources).',
               {'classified/AssemblerA.java': 'monitor_*'},
               {'classified/AssemblerA.java': [r'dyedCables\[dye\.getId\(\)\] =']}),
        Reason('Organs and implants',
               "The pack has no [organ system](../core/organs.md), so GTOCore's `OrganRecipes.java` is not ported."),
        Reason('Void Transporter and reactor cores',
               'The Void Transporter with its two worlds, the Nether Reactor Core and the Ancient Reactor Core are '
               '[not in the pack](../PORTING.md#syncing).',
               {'classified/Vanilla.java': 'void_transporter ancient_reactor_core',
                'classified/Scanner.java': 'nether_reactor_core', 'MiscRecipe.java': 'void_scrubber flat_scrubber'}),
        Reason('Endless water and goods',
               'The pack asks for [supplied water](../core/machines.md#water-collection), so it has neither the '
               'Infinite Water Hatch nor the Infinite Resource Provider.',
               {'classified/Vanilla.java': 'infinite_water_hatch', 'GTMTRecipe.java': 'infinite_resource_provider'}),
        Reason('Other mods',
               "The pack has neither Deeper and Darker, Farmer's Respite nor Chisel, and none of the mods with more "
               'biomes that GTOCore supports.',
               {'classified/Assembler.java': 'warden_quarktech_*', 'classified/Vanilla.java': 'automatic_chisel'},
               {'generated/DyeRecipes.java': [r'if \(Mods\.BIOMESWEVEGONE\.', r'public static final .+ BWG ='],
                'generated/WoodRecipes.java': [r'if \(Mods\.BIOMES(?:WEVEGONE|OPLENTY)\.',
                                               r'WoodTypeEntry\.Builder\(DeeperDarker\.']},
               frozenset(ABSENT_MODS - {'ad_astra', 'ad_astra_rocketed', 'gtmthings'})),
        Reason('No use in this pack',
               'Rain Film protects machines from weather explosions, which the pack '
               "[turns off](../pack/configuration.md#gregtech). The Super Capacitor is only a part of GTOCore's own "
               'solar panel. A Create Aggregatione Core only holds command blocks, which nobody can get. Light that '
               'charges Mana Tablets makes mana from nothing. The knife recipe turns an onion into an onion.',
               {'classified/Assembler.java': 'super_capacitor', 'MiscRecipe.java': 'rain_film',
                'classified/AssemblyLine.java': 'create_aggregatione_core',
                'magic/MagicRecipesB.java': 'add_mana_to_mana_tablet'},
               {'classified/Vanilla.java': [r'if \(Mods\.FARMERSDELIGHT\.']})]}

# Machines ------------------------------------------------------------------------------------------------------------
# A builder call is MACHINE.call, or method.call in a helper that several machines share. The compiler finds them.

MACHINES = {
    MISSING: [
        Reason('Tooltips of energy hatches',
               'The hatches with 4 A and 16 A from LV to HV show neither voltage, amperes nor capacity. Those of '
               'GregTech from EV up do.',
               {'GTOMachines.java': 'ENERGY_INPUT_HATCH_4A.tips ENERGY_OUTPUT_HATCH_4A.tips '
                                    'ENERGY_INPUT_HATCH_16A.tips ENERGY_OUTPUT_HATCH_16A.tips'}),
        Reason('Bonuses in the window',
               'The windows of these four do not show how much time or energy their coils or glass save.',
               {'machines/MultiBlockA.java': 'LARGE_PYROLYSE_OVEN.additionalDisplay CHEMICAL_PLANT.additionalDisplay',
                'machines/MultiBlockC.java': 'PHYSICAL_VAPOR_DEPOSITION.additionalDisplay '
                                             'CHEMICAL_VAPOR_DEPOSITION.additionalDisplay'})],
    DONE: [
        Reason('AE2 machines',
               "Core has [its own](../core/ae2.md), so GTOCore's `GTAEMachines.java` is not ported. They include the "
               'disk array, the Storage Access Hatch, the ME Super Computer and the Advanced Tesseract. The ME Energy '
               f"Substation is in {code('ae/EnergyAccessHatch')}. AE2's ME Interface takes the place of the Tesseract "
               'Generator, and the [ME Teleportation Endpoint](../pack/transportation.md#me-teleportation) that of the '
               'Travel Anchor.',
               {'GTOMachines.java': 'TESSERACT_GENERATOR ADVANCED_TESSERACT_GENERATOR TRAVEL_ANCHOR',
                'machines/MultiBlockG.java': 'ME_CPU ME_STORAGE ME_DISK_STORAGE ME_ENERGY_SUBSTATION'}),
        Reason('Super storage',
               "The ME vault, the disk array and cells [take the place](../core/ae2.md#storage) of GTOLib's, which is "
               'private.',
               statements={'GTOMachines.java': [r'SuperStorageRegistration\.init\(\);']}),
        Reason('Space machines',
               f"Core has {SPACE} for stations, solar power, satellites, Dyson spheres and the Space Elevator, so "
               "GTOCore's `SpaceMultiblock.java`, `StationModules.java` and `Towers.java` are not ported. See "
               '[Space](../core/space.md).',
               {'machines/ExResearchMachines.java': 'NICH_COMPUTING_COMPONENTS NICH_COOLING_COMPONENTS '
                                                    'GWCA_COMPUTING_COMPONENTS GWCA_COOLING_COMPONENTS',
                'machines/GeneratorMultiblock.java': 'PHOTOVOLTAIC_POWER_STATION_* PHOTOVOLTAIC_SAIL_CONTROLLER_* '
                                                     'DYSON_SPHERE_LAUNCH_SILO DYSON_SPHERE_RECEIVING_STATION',
                'machines/MultiBlockB.java': 'ROAD_OF_HEAVEN', 'machines/MultiBlockC.java': 'PLANET_CORE_DRILLING',
                'machines/MultiBlockD.java': 'SPACE_ELEVATOR ASSEMBLER_MODULE RESOURCE_COLLECTION_MODULE '
                                             'SPACE_PROBE_SURFACE_RECEPTION ENGINEERED_DATA_MODULE',
                'machines/MultiBlockG.java': 'SATELLITE_CONTROL_CENTER',
                'machines/MultiBlockH.java': 'MEGA_RESOURCE_MINING MEGA_ASSEMBLER MEGA_ASSEMBLY_LINE'},
               {'machines/GeneratorMultiblock.java': [
                   r'private static \w+ (?:photovoltaicModel|registerPhotovoltaic\w+)\(']}),
        Reason('Magic machines',
               f'{code("common/data/machines/MagicPorts")} and {code("common/data/machines/MagicMultiblocks")} have '
               "them. From GTOCore's `ManaMachine.java`, this converter only takes the mana hulls, input and output "
               'hatches, generators and converters. Its wireless and amplifier hatches, tiered assemblers and Mana '
               'Heater are [not in core](../core/magic.md#left-out).', {'GTOMachines.java': 'VILLAGE_TRADING_STATION'}),
        Reason('Arcade and trading',
               f'{code("common/data/machines/ArcadeMachines")} has the games, the Trading Stations and the Virtual '
               'Coin Miner. See [arcade and trading](../core/machines.md#arcade-and-trading).',
               {'GTOMachines.java': 'SLOT_MACHINE WIDE_SLOT_MACHINE GAME_2048 GAME_24 JUST_GET_10 KLOTSKI '
                                    'MINESWEEPER_CORE NUMBER_PUZZLE SLIDEY SOKOBAN SUDOKU TETRIS TRADING_STATION',
                'machines/MultiBlockI.java': 'VIRTUAL_COIN_MINER'}),
        Reason('Creative Heat Source',
               f"It belongs to core's own heat network, see {code('common/machine/ThermalMachine')}.",
               {'GTOMachines.java': 'CREATIVE_HEAT_SOURCE'}),
        Reason("GregTech's machines",
               'GregTech Modern 8 has World Accelerators from LV to UV, a pattern buffer and a Large Plasma Turbine. '
               'GTOCore has two simple pattern buffers for another difficulty, and replaces the turbine by a dummy. It '
               "also changes GregTech's large machines. Core takes the five that GregTech Modern 8 lacks. The Large "
               'Material Press stands in for the Large Bender and the Large Forming Press, and the others keep '
               "GregTech's speed and energy use.",
               {'GTOMachines.java': 'WORLD_ACCELERATOR',
                'machines/GeneratorMultiblockRegisters.java': 'DUMMY_MULTIBLOCK'},
               {'machines/GeneratorMultiblockRegisters.java': [r'if \(Objects\.equals\(name, "plasma_large_turbine"']}),
        Reason('Overclocking',
               "These machines use GregTech's overclocking with the [shared upgrades](../core/machines.md#speed-and-"
               'parallels), or have limits of their own.', {'*': '*.recipeModifier *.recipeModifiers'}),
        Reason('Places of modules', 'The Nanite Integrated Processing Center checks the places of its modules itself.',
               {'machines/MultiBlockC.java': '*.mountedOn'}),
        Reason('Tips in the Machine Catalog',
               'The [catalog](../pack/quests.md#catalogs) says what modules add to these machines, what maintenance '
               'hatches can be set to, how heat hatches work and how much energy a fusion reactor stores.',
               {'*': '*.moduleTooltips',
                'GTOMachines.java': '*_CONFIGURATION_*.tips *_CLEANING_MAINTENANCE_HATCH.tooltipBuilder '
                                    'HEAT_HATCH.tips ADVANCED_HEAT_HATCH.tips',
                'machines/MultiBlockD.java': 'FUSION_REACTOR.tips'}),
        Reason('Models', 'These machines have other models in core.', {'*': '*.renderer'})],
    UNWANTED: [
        Reason('Notes on difficulty settings',
               'The pack has one difficulty, so its tooltips do not explain the others.', {'*': '*.ruleTooltips'},
               {'translation/GTOMachineTooltips.java': [
                   r'private static Component me(?:BaseCapacity|CapacityUpgrade)Tooltip\(',
                   r'if \(GTORules\.(?:ME_CAPACITY_LIMIT|MEGA_TURBINE_REGULATOR)\.']}),
        Reason('Tips without a use',
               'The Infinite Parallel Control Hatch has no recipe. The Processing Plant takes every electric '
               'single-block machine, so it needs no list. In the pack [1 EU is 1 '
               "AE](../pack/configuration.md#energy-conversion), so the ME Energy Substation's tooltip names no rate.",
               {'GTOMachines.java': 'INFINITE_PARALLEL_HATCH.tips',
                'machines/MultiBlockD.java': 'PROCESSING_PLANT.tips'},
               {'translation/GTOMachineTooltipsA.java': [r'PowerUnits\.FE\.convertTo']}),
        Reason('Order of structure checks', "It ordered GTOCore's wireless EU, which ME networks replace.",
               {'machines/MultiBlockG.java': '*.checkPriority'}),
        Reason('Bolts of the Lightning Rod', 'They are only a show and have no effect on its production.',
               {'machines/MultiBlockB.java': 'LIGHTNING_ROD.onWorking'}),
        Reason('Void Transporter and reactor cores',
               'The Void Transporter with its two worlds, the Nether Reactor Core and the Ancient Reactor Core are '
               '[not in the pack](../PORTING.md#syncing).',
               {'machines/MultiBlockG.java': 'VOID_TRANSPORTER NETHER_REACTOR_CORE ANCIENT_REACTOR_CORE'}),
        Reason('Infinite Water Hatch',
               'The pack asks for [supplied water](../core/machines.md#water-collection).',
               {'GTOMachines.java': 'INFINITE_WATER_HATCH'}),
        Reason('Carving Center', 'It needs Chisel, which the pack does not have.'),
        Reason('Area Destruction Tools', 'They use explosions of GTOLib, which is private.'),
        Reason('Development tools and client setup', 'Core does not need them.',
               statements={'GTOMachines.java': [r'if \(GTCEu\.isDev\(\)', r'if \(GTCEu\.isClientSide\(\)']})]}


# Lookup --------------------------------------------------------------------------------------------------------------

def reasons(table):
    return [reason for section in table.values() for reason in section]


def patterns(reason, loader):
    return ' '.join(names for name, names in reason.names.items() if name in (loader, '*')).split()


def find(table, loader, name):
    """The first reason for leaving out something of a loader, or None."""
    return next((reason for reason in reasons(table)
                 if any(fnmatchcase(name, pattern) for pattern in patterns(reason, loader))), None)


def decided(table, loader, name):
    """The reason for what a converter takes out before it compiles. It leaves what is missing to the compiler."""
    reason = find(table, loader, name)
    return None if reason in table[MISSING] else reason


def mod(table, name):
    """The title for what needs a mod that is not in the pack, or whose recipes nobody has adapted yet."""
    return next((reason.title for reason in reasons(table) if name in reason.mods), f'Needs {name}')


def statements(table, loader, text):
    """(position, reason) of the other statements of a loader that have a reason."""
    for reason in reasons(table):
        for pattern in reason.statements.get(loader, ()):
            found = [match.start() for match in re.finditer(pattern, text)]
            if not found:
                raise ValueError(f'{loader} no longer has this statement. Review left_out.py: {pattern}')
            yield from ((position, reason) for position in found)


# Pages ---------------------------------------------------------------------------------------------------------------

def line(loader, omissions, in_full):
    """The names of what a loader leaves out. Other statements are only counted unless they are to be shown in full."""
    other = [omission for omission in omissions if omission.kind == 'other statement']
    shown = [f'`{omission.name[:100]}`' for omission in sorted(omissions) if in_full or omission not in other]
    if other and not in_full:
        shown.append(f'{len(other)} {"other " if shown else ""}statement{"s" if len(other) > 1 else ""}')
    return f'- `{loader}`: {", ".join(shown)}'


def write(path, title, command, table, left_out):
    """Writes the page of a converter from its (loader, Omission) pairs, and returns {section: number of omissions}."""
    found = defaultdict(lambda: defaultdict(set))
    for loader, omission in left_out:
        found[omission.reason][loader].add(omission)
    unknown = [Reason(title, '') for title in sorted(found.keys() - {reason.title for reason in reasons(table)})]
    lines = [f'# {title}', '', f'Generated by `.\\dev.ps1 {command}`. '
             '[left_out.py](../../scripts/port/left_out.py) has the reasons.', '']
    counts = {}
    for section, entries in {**table, UNKNOWN: unknown}.items():
        counts[section] = 0
        if entries:
            lines += [f'## {section}', '', INTRODUCTIONS[section], '']
        for reason in entries:
            loaders = found[reason.title]
            count = sum(map(len, loaders.values()))
            counts[section] += count
            # status.py adds these up. The other headings keep their links.
            lines += [f'### {reason.title}' + (f' ({count})' if section in (MISSING, UNKNOWN) else ''), '']
            lines += [reason.text, ''] if reason.text else []
            if loaders:
                lines += [*(line(loader, loaders[loader], section == UNKNOWN) for loader in sorted(loaders)), '']
    write_changed(path, '\n'.join(lines))
    return counts


def problems(path, table):
    """What is wrong with a page: omissions without a reason, and reasons that have changed or are no longer needed."""
    page = path.read_text()
    if f'\n## {UNKNOWN}\n' in page:
        yield f'{path.name}: left_out.py needs a reason for what is under "{UNKNOWN}"'
    for reason in reasons(table):
        entry = re.search(rf'(?ms)^### {re.escape(reason.title)}(?: \(\d+\))?\n\n(.*?)(?=^##|\Z)', page)
        if not entry or not entry[1].startswith(reason.text + '\n'):
            yield f'{path.name}: "{reason.title}" in left_out.py has changed. Run the converter again.'
            continue
        found = {loader: re.findall('`(.+?)`', names) for loader, names in re.findall('(?m)^- `(.+?)`: (.+)', entry[1])}
        for loader, names in reason.names.items():
            entries = sum(found.values(), []) if loader == '*' else found.get(loader, [])
            yield from (f'{path.name}: "{reason.title}" in left_out.py is out of date. {loader} has no {name}.'
                        for name in names.split() if not any(fnmatchcase(entry, name) for entry in entries))
