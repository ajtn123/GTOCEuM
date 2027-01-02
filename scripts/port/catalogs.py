# SPDX-License-Identifier: MIT
"""Builds the two catalogs of the company: a page for each machine, and one for each circuit.

A page checks off once the team has had the item, or any item of its family. Its text is under its ID in
localization/{gto,mit}/<language>/quests/machines.yaml or circuits.yaml. The ID has the section and the place in the
section, so add a page at the end of its section, and the other texts keep their places.

The item tags gtoceum_core:catalog/machines and catalog/circuits have all items with a page. Their tooltips point to the
catalog.
"""
import json

from port.common import NAMESPACE, RESOURCES, Outputs
from workspace import PACK, write_changed

CHAPTERS = PACK / 'config/ftbquests/quests/chapters'
TAGS = RESOURCES / 'data' / NAMESPACE / 'tags/item/catalog'
STEP = 1.5
WIDTH = 10  # Machines in a row
TIERS = 'ulv lv mv hv ev iv luv zpm uv uhv uev uiv uxv opv max'.split()

# Section -> icon of its heading, and the machines and families of core in reading order
MACHINES = {
    '1': ('gtceu:lv_machine_hull', '''
        parallel_hatches thread_hatches overclock_hatches accelerate_hatches laser_hatches programmable_hatches
        huge_item_import_bus infinite_intake_hatch void_output_parts mirror_hatch maintenance_hatches
        drone_control_center vacuum_pumps heat_hatches sensors radiation_hatch exhaust_fan'''),
    '2': ('gtceu:steam_machine_casing', '''
        large_steam_hatches steam_vent_hatch steam_piston_hammer large_steam_forge_hammer steam_pressor steam_foundry
        large_steam_macerator steam_mixer large_steam_mixer steam_separator large_steam_centrifuge
        large_steam_thermal_centrifuge steam_bath large_steam_bath steam_ore_washer large_steam_ore_washer
        large_steam_furnace steam_crusher large_steam_crusher large_steam_circuit_assembler large_steam_solar_boiler
        large_steam_storage_tank heat_machines wind_mill_turbines thermal_generators leap_forward_one_blast_furnace
        large_coke_oven brick_kiln primitive_distillation_tower steam_cracker thermal_power_pump'''),
    '3': ('minecraft:iron_pickaxe', '''
        small_digital_miners digital_miner void_miner large_void_miner planet_core_drilling bedrock_drilling_rig
        void_fluid_drilling_rig infinity_fluid_drilling_rig advanced_infinite_driller drilling_control_center
        large_gas_collector mv_atmospheric_condenser large_water_intake_station lava_furnace large_rock_crusher
        mantle_crusher large_crusher isa_mill grind_ball_hatch nano_phagocytosis_plant industrial_flotation_cell
        giant_flotation_tank smart_siftering_hub holy_separator integrated_ore_processor
        advanced_integrated_ore_processor mega_bath_tank dissolving_tank digestion_tank dissolution_core
        vacuum_drying_furnace mega_vacuum_drying_furnace molecular_oscillation_dehydrator rare_earth_centrifugal
        comprehensive_tombarthite_processing_facility'''),
    '4': ('minecraft:anvil', '''
        magnetic_energy_reaction_furnace extreme_electric_furnace super_blast_smelter blaze_blast_furnace
        star_ultimate_material_forge_factory molten_core cold_ice_freezer compound_extreme_cooling_unit plasma_condenser
        atomizing_condenser phase_change_cube liquefaction_furnace high_temperature_reaction_hub sintering_furnace
        giant_sintering_array isostatic_press neutron_forging_anvil large_rolling heavy_rolling mega_wiremill
        gravity_bending_device superconducting_magnetic_presser field_extruder_factory electric_implosion_compressor
        extreme_compressor gas_compressor thermo_press neutronium_wire_cutting high_energy_laser_lathe
        large_laser_welder large_arc_generator lightning_rod superconducting_electromagnetism kerr_newman_homogenizer
        three_dimensional_printer iv_processing_array luv_processing_array machine_access_interface
        processing_plant'''),
    '5': ('minecraft:brewing_stand', '''
        chemical_plant chemical_complex reaction_furnace polymerization_reactor petrochemical_plant large_cracker
        cracker_hub desulfurizer fuel_refining_complex large_pyrolyse_oven wood_distillation
        compound_distillation_fractionator evaporation_plant drawing_tower fiber_extruder hand_of_arachne pigment_mixer
        chemical_vapor_deposition physical_vapor_deposition integrated_vapor_deposition_system electroplating_bath
        giant_electrochemical_workstation crystallization_chamber large_crystallization_chamber crystal_builder
        nanites_integrated_processing_center ore_extraction_module polymer_twisting_module bioengineering_module
        magica_module processing_encapsulator encapsulator_execution_module'''),
    '6': ('gtceu:hv_robot_arm', '''
        integrated_assembler component_assembler component_assembly_line circuit_assembly_line
        nanites_circuit_assembly_factory precision_assembler precision_assembly_center advanced_assembly_line
        nyarlathoteps_tentacle pcb_factory engraving_laser_plant dimensional_focus_engraving_array nano_forge swarm_core
        rocket_assembler large_laminator particle_stream_matrix_filling_machine gemini_containment_system
        disassembly'''),
    '7': ('gtceu:energy_crystal', '''
        large_semi_fluid_generator chemical_energy_devourer rocket_large_turbine supercritical_steam_turbine
        steam_mega_turbine gas_mega_turbine rocket_mega_turbine supercritical_mega_steam_turbine rotor_hatch
        heat_exchanger fission_reactor large_naquadah_reactor hyper_reactor advanced_hyper_reactor annihilate_generator
        magnetic_fluid_generator luv_kuangbiao_one_giant_nuclear_fusion_reactor uhv_fusion_reactor uev_fusion_reactor
        fuel_cell_generator bio_oscillation_generator bio_oscillation_electric_stimulator generator_array
        energetic_photovoltaic_power_station pulsating_photovoltaic_power_station vibrant_photovoltaic_power_station
        lightning_rods me_power_network wireless_energy_substation wireless_dimension_repeater me_energy_substation
        wireless_charger energy_injector'''),
    '8': ('gtceu:data_stick', '''
        supercomputing_center computing_components wireless_data_hatches data_center data_access_hatches
        data_export_machine world_data_scanners sampling_holders dataunit_scanning_station analysis_and_research_center
        intelligent_scanning_management_platform data_form_testing_plant thermodynamic_analysis_platform
        laser_computation_testing_platform beam_machines virtual_coin_miner'''),
    '9': ('minecraft:water_bucket', '''
        water_purification_plant clarifier_purification_unit ozonation_purification_unit flocculation_purification_unit
        ph_neutralization_purification_unit extreme_temperature_fluctuation_purification_unit
        high_energy_laser_purification_unit residual_decontaminant_degasser_purification_unit
        absolute_baryonic_perfection_purification_unit'''),
    'A': ('ae2:singularity', '''
        recycler mass_fabricator advanced_mass_fabricator matter_fabricator element_copying molecular_transformer
        decay_hastener entropy_flux_engine neutron_activator neutron_accelerators neutron_vortex
        neutron_irradiation_chamber neutron_irradiation_hatch fast_neutron_breeder_reactor neutron_compressor
        atomic_energy_excitation_plant super_particle_collider quantum_force_transformer stellar_forge
        hyperdimensional_plasma_fusion_core sps_crafting advanced_sps_crafting
        magnetic_confinement_dimensionality_shock_device eye_of_harmony block_conversion_room
        large_block_conversion_room dragon_egg_copier solar_storm_aggregation_reactor plasma_centrifuge
        plasma_extraction lhc god_forge'''),
    'B': ('minecraft:bread', '''
        electric_cooking fishing_ground greenhouse large_greenhouse tree_growth_simulator transliminal_oasis algae_farm
        large_algae_farm incubator large_incubator microorganism_master biochemical_reaction biochemical_extraction
        life_forge mega_brewer slaughterhouse boss_summoner'''),
    'C': ('ars_nouveau:source_gem', '''
        mana_hatches mana_generators mana_tanks magic_stations base_mana_distributor advanced_mana_distributor
        mana_infuser large_perfusion_device industrial_altar alchemy_cauldron large_alchemical_device mana_condenser
        mana_alloy_blast_smelter mana_beam_assembler mana_garden mana_greenhouse rune_engraving_chamber
        pulse_machine_maintenance_pedestal elven_portal elf_exchange celestial_condenser
        cosmic_celestial_spire_of_convergence the_primordial_reconstructor rarity_forge resonance_flower exp_obelisk
        village_trading_station'''),
    'D': ('minecraft:firework_rocket', '''
        satellite_control_center space_probe_surface_reception space_station large_expandable_space_station_core_module
        station_modules space_shield_hatch energetic_photovoltaic_sail_controller pulsating_photovoltaic_sail_controller
        vibrant_photovoltaic_sail_controller orbital_smelting_facility orbital_fine_materials_factory
        orbital_nanoprecision_processing_chamber space_3d_printer space_bio_research_module space_drone_dock
        planetary_gas_collector space_elevator assembler_module resource_collection_module engineered_data_module
        road_of_heaven mega_se_assembler mega_se_assembly_line mega_se_mining dyson_sphere_launch_silo
        dyson_sphere_receiving_station'''),
    'E': ('minecraft:barrel', '''
        item_vault fluid_vault general_vault drawer_storage disk_storage_hatches me_parts pattern_buffers
        super_molecular_assembler molecular_assembly_factory me_wireless_connection_machine me_teleportation_endpoint
        me_muffler_hatch_v2 me_void_box crafting_station redstone_timer performance_monitor
        industrial_platform_deployment_tools trading_stations game_machines'''),
}
# These do nothing yet and have no recipe, so the chapter is complete without them.
UNFINISHED = {'solar_storm_aggregation_reactor', 'plasma_centrifuge', 'plasma_extraction', 'lhc', 'god_forge'}
# Pages for several items of core. {lv-hv} stands for these voltage tiers, and {a|b} for a or b. The first item is the
# icon.
FAMILIES = {name: items.split() for name, items in {
    'parallel_hatches': '{uhv-max}_parallel_hatch',
    'thread_hatches': '{uv-max}_thread_hatch',
    'overclock_hatches': '{uv-max}_overclock_hatch',
    'accelerate_hatches': '{lv-max}_accelerate_hatch',
    'laser_hatches': '{iv-max}_{16384|65536|262144|1048576|4194304|16777216}a_laser_{target|source}_hatch',
    'programmable_hatches': '{lv-max}_programmablec_hatch',
    'void_output_parts': '{|filter_|tag_filter_}void_output_{bus|hatch}',
    'maintenance_hatches': '''
        {auto|modular|cleaning}_configuration_maintenance_hatch {gravity|vacuum}_{configuration_hatch|hatch}
        {sterile|law}_{configuration_cleaning|cleaning}_maintenance_hatch''',
    'vacuum_pumps': 'vacuum_interface {lp_steam|hp_steam|lv|mv|hv}_vacuum_pump',
    'heat_hatches': '{|advanced_}heat_hatch',
    'sensors': '{ph|heat|neutron|tissue}_sensor',
    'large_steam_hatches': '{large|high_pressure|supercritical}_steam_input_hatch',
    'heat_machines': '{|electric_}heater heat_valve boiler {|advanced_}cooler',
    'wind_mill_turbines': '{ulv-hv}_wind_mill_turbine',
    'thermal_generators': '{ulv-mv}_thermal_generator',
    'small_digital_miners': '{lv-hv}_digital_miner',
    'lightning_rods': '{ev-luv}_lightning_rod',
    'me_power_network': '''
        {lv-max}_wireless_{input|output}_hatch{|_4a|_16a} {ev-max}_wireless_{input|output}_hatch_64a
        {iv-max}_wireless_{input|output}_hatch_{256|1024|4096|16384|65536|262144|1048576|4194304|16777216}a
        {lv-max}_me_eu_output wireless_energy_interface{|_hatch} me_grid_supply''',
    'computing_components': '''
        {nich|gwca|stellar}_{computing|cooling}_components {nich|gwca}_empty_component nich_bridge_component''',
    'wireless_data_hatches': 'wireless_{data|network_computation}_{transmitter|receiver}_hatch',
    'data_access_hatches': '{bio|black_hole|virtual_universe}_data_access_hatch',
    'world_data_scanners': '{lv-opv}_world_data_scanner',
    'sampling_holders': '''
        {computational|catalysis|energy|thermodynamic|optical|storage|biology|interstellar_engineering}_data_holder''',
    'beam_machines': '''
        {uv-opv}_raybeam_generator {uv-opv}_crystal_exciter excitation_crystal beam_access_hatch beam_redirector
        adjustable_semi_reflector ray_beam_polarizer''',
    'neutron_accelerators': '{ulv-max}_neutron_accelerator',
    'mana_hatches': '{lv-opv}_mana_{input|output|extract}_hatch {lv-opv}_source_{input|output}_hatch',
    'mana_generators': '{ulv-hv}_mana_generator {lv-mv}_primitive_magic_energy mana_to_source_converter',
    'mana_tanks': 'super_mana_tank me_mana_interface',
    'magic_stations': '''
        mana_pool pure_daisy petal_apothecary runic_altar terra_plate imbuement_chamber enchanting_apparatus
        pedestal''',
    'station_modules': '''
        space_station_{docking|transparent_docking|extension|environmental_maintenance}_module
        space_station_{observation_deck|energy_conversion}_module''',
    'disk_storage_hatches': 'me_{big|io|configurable}_storage_access_hatch',
    'me_parts': '''
        me_tag_filter_{input|stock}_{bus|hatch}_v2 me_requestable_input_{bus|hatch}_machine_v2
        me_input_buffer_part_machine_v2 me_export_buffer_v2''',
    'pattern_buffers': 'me_extend_pattern_buffer_{v2|ultra_v2} me_{catalyst|wildcard}_pattern_buffer_v2',
    'trading_stations': '{lv-uv}_trading_station',
    'game_machines': '''
        {|wide_}slot_machine just_get_10_game_machine game_{2048|24}_machine minesweeper_core
        {klotski|number_puzzle|slidey|sokoban|sudoku|tetris}_machine''',
    'universal_circuits': 'universal_circuit_{ulv-max}',
    'magneto_resonatic_circuits': 'magneto_resonatic_circuit_{ulv-uiv}',
    'suprachronal_circuits': 'suprachronal_circuit_{ulv-max}',
    'crystal_circuits': '{ruby|sapphire|emerald|diamond}_crystal_circuit',
}.items()}

# Section -> icon of its heading, namespace of the circuits, and rows that start at a voltage tier
CIRCUITS = {
    '1': ('gtceu:resin_printed_circuit_board', 'gtceu',
          'ulv vacuum_tube basic_electronic_circuit good_electronic_circuit',
          'ulv nand_chip basic_integrated_circuit good_integrated_circuit advanced_integrated_circuit'),
    '2': ('gtceu:plastic_printed_circuit_board', 'gtceu',
          'lv microchip_processor micro_processor micro_processor_assembly micro_processor_computer '
          'micro_processor_mainframe'),
    '3': ('gtceu:epoxy_printed_circuit_board', 'gtceu',
          'hv nano_processor nano_processor_assembly nano_processor_computer nano_processor_mainframe'),
    '4': ('gtceu:fiber_reinforced_printed_circuit_board', 'gtceu',
          'ev quantum_processor quantum_processor_assembly quantum_processor_computer quantum_processor_mainframe'),
    '5': ('gtceu:multilayer_fiber_reinforced_printed_circuit_board', 'gtceu',
          'iv crystal_processor crystal_processor_assembly crystal_processor_computer crystal_processor_mainframe'),
    '6': ('gtceu:wetware_printed_circuit_board', 'gtceu',
          'luv wetware_processor wetware_processor_assembly wetware_processor_computer wetware_processor_mainframe'),
    '7': ('gtoceum_core:bioware_printed_circuit_board', 'gtoceum_core',
          'zpm bioware_processor bioware_assembly bioware_computer bioware_mainframe'),
    '8': ('gtoceum_core:optical_printed_circuit_board', 'gtoceum_core',
          'uv optical_processor optical_assembly optical_computer optical_mainframe'),
    '9': ('gtoceum_core:exotic_printed_circuit_board', 'gtoceum_core',
          'uhv exotic_processor exotic_assembly exotic_computer exotic_mainframe'),
    'A': ('gtoceum_core:cosmic_printed_circuit_board', 'gtoceum_core',
          'uev cosmic_processor cosmic_assembly cosmic_computer cosmic_mainframe'),
    'B': ('gtoceum_core:supracausal_printed_circuit_board', 'gtoceum_core',
          'uiv supracausal_processor supracausal_assembly supracausal_computer supracausal_mainframe'),
    # These two are not sorted by voltage tier. Each page of the first one is about the circuits of all tiers.
    'C': ('gtoceum_core:universal_circuit_max', 'gtoceum_core',
          'ulv universal_circuits magneto_resonatic_circuits suprachronal_circuits'),
    'D': ('gtceu:computer_monitor_cover', 'gtoceum_core',
          'ulv crystal_circuits hui_circuit_1 hui_circuit_2 hui_circuit_3 hui_circuit_4 hui_circuit_5 '
          'suprachronal_mainframe_complex'),
}


def expand(pattern):
    """['lv_hatch', 'mv_hatch'] for '{lv-mv}_hatch'."""
    before, brace, rest = pattern.partition('{')
    if not brace:
        return [pattern]
    choice, _, rest = rest.partition('}')
    if '|' in choice:
        options = choice.split('|')
    else:
        first, last = map(TIERS.index, choice.split('-'))
        options = TIERS[first:last + 1]
    return [before + option + end for option in options for end in expand(rest)]


def members(family):
    return [f'{NAMESPACE}:{name}' for pattern in FAMILIES[family] for name in expand(pattern)]


def code(line, section, slot=0, kind=1):
    """The ID of a page, or of its task with kind 2. Slot 0 is the heading, and section 0 the first page."""
    return f'0000000000F{line}{kind}{section}{slot:02X}'


def stack(item):
    return dict(id=item, count=1)


def heading(line, section, x, y, icon, size=1.35):
    return dict(id=code(line, section), x=x, y=y, shape='hexagon', size=size, icon=stack(icon), optional=True,
                tasks=[dict(id=code(line, section, kind=2), type='checkmark')])


def page(line, section, slot, x, y, name, namespace=NAMESPACE, **options):
    """A machine, circuit or family. It checks off without a message, as the tech line already has quests for many."""
    item = stack(f'{namespace}:{name}')
    if name in FAMILIES:
        options['icon'] = stack(members(name)[0])
        item = stack('ftbfiltersystem:smart_filter') | dict(
            components={'ftbfiltersystem:filter': f'item_tag({NAMESPACE}:catalog/{name})'})
    return dict(id=code(line, section, slot), x=x, y=y, disable_toast=True, **options,
                tasks=[dict(id=code(line, section, slot, 2), type='item', item=item)])


def chapter(line, name, icon, quests):
    return dict(id=f'0000000000F{line}0000', group='0000000000F00000', filename=name, order_index=line - 1,
                icon=stack(icon), autofocus_id=code(line, '0'), default_quest_shape='rsquare', default_min_width=300,
                quests=quests)


def machines():
    quests = [heading(2, '0', 0, 0, 'minecraft:book', 1.5)]
    sections = [(section, icon, names.split()) for section, (icon, names) in MACHINES.items()]
    top = 0
    for index in range(0, len(sections), 2):  # Two sections stand side by side.
        height = 0
        for center, (section, icon, names) in zip((-9, 9), sections[index:index + 2]):
            quests.append(heading(2, section, center, top, icon))
            rows = -(-len(names) // WIDTH)
            height = max(height, rows)
            slot = 0
            for row in range(rows):
                length = (len(names) + rows - 1 - row) // rows  # The rows are as equal as they can be.
                for column in range(length):
                    options = dict(optional=True) if names[slot] in UNFINISHED else {}
                    quests.append(page(2, section, slot + 1, center + (column - (length - 1) / 2) * STEP,
                                       top + 2 + row * STEP, names[slot], **options))
                    slot += 1
        top += height * STEP + 3
    return chapter(2, 'machines', 'gtceu:assembly_line', quests)


def circuits():
    quests = [heading(3, '0', 7 * STEP, STEP, 'minecraft:book', 1.5)]
    top = 0
    for section, (icon, namespace, *rows) in CIRCUITS.items():
        if section in 'CD':
            top += STEP / 2
        first = min(TIERS.index(row.split()[0]) for row in rows)
        quests.append(heading(3, section, (first - 1.5) * STEP, top + (len(rows) - 1) * STEP / 2, icon, 1.2))
        for line, row in enumerate(rows, 1):
            tier, *names = row.split()
            for column, name in enumerate(names, TIERS.index(tier)):
                quests.append(page(3, section, line * 16 + column, column * STEP, top, name, namespace))
            top += STEP
    return chapter(3, 'circuits', 'gtceu:advanced_integrated_circuit', quests)


def generate():
    """{chapter file: chapter}"""
    return {book['filename']: book for book in (machines(), circuits())}


def tags():
    """{tag below catalog/: entries}: one for each family, and one with all items of each catalog."""
    result = {family: members(family) for family in FAMILIES}
    for name, book in generate().items():
        items = [quest['tasks'][0].get('item', {}) for quest in book['quests']]
        filters = [item['components']['ftbfiltersystem:filter'] for item in items if 'components' in item]
        result[name] = [item['id'] for item in items if item and 'components' not in item] + [
            f"#{text.removeprefix('item_tag(').removesuffix(')')}" for text in filters]
    return result


def port():
    for name, book in generate().items():
        write_changed(CHAPTERS / f'{name}.json5', json.dumps(book, indent=2) + '\n')
        print(f"{sum('disable_toast' in quest for quest in book['quests'])} pages in the catalog of {name}")
    out = Outputs('catalogs')
    for name, values in tags().items():
        out.json(TAGS / f'{name}.json', dict(values=values))
    out.close()
