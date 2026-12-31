# SPDX-License-Identifier: MIT
"""Checks that a player can reach everything in the staged pack from the survival activities, without gifts."""
import json
from collections import defaultdict

from audit.activities import build, reactor_fluids
from audit.electrochemistry import check_cells
from audit.graph import (
    COLORS, CORE, GT, MC, UNLIMITED, bill, constraints, group, resolve, tier_voltage, without_machines, without_recipes,
    without_sources)
from building import building_recipes

MAGIC = [CORE + 'unstable_gaia_soul', 'fluid/' + CORE + 'the_water_from_the_well_of_wisdom', CORE + 'laureril_ingot',
         'botania:life_essence', 'botania:terrasteel_ingot', 'extrabotany:photonium_ingot',
         'extrabotany:shadowium_ingot', 'masterfulbotany:alfsteel_ingot', CORE + 'source_energy_catalyst_crystal']
PORT_TIERS = 'lv mv hv ev iv luv zpm uv uhv uev uiv uxv opv'.split()

# What a player must be able to get. A route that broke could otherwise hide behind another one.
ITEMS = {
    'Magic inputs': MAGIC,
    'Better P2P card and Ars Meteorites tablet': ['betterp2p:advanced_memory_card',
                                                  'arsmeteorites:ritual_conjure_meteorites'],
    'Native elven trade and Gaia Guardian': ['source/elven_trade', 'botania:elementium_ingot', 'botania:life_essence'],
    'Native Extra Botany alloys': group('extrabotany:', 'photonium_ingot shadowium_ingot'),
    'Ego, Orichalcos and Aerialite': [
        *group('extrabotany:', 'hero_medal orichalcos_ingot aerialite_ingot'),
        *group(CORE, 'double_orichalcos_plate aerialite_plate'), 'fluid/' + CORE + 'orichalcos'],
    'Native Masterful Botany Alfsteel': ['masterfulbotany:alfsteel_ingot'],
    # The native plate seeds Gaiasteel for its GregTech forms and the Mana Condenser catalyst.
    'Native Gaiasteel': [*group(CORE, 'gaiasteel_ingot double_gaiasteel_plate gaiasteel_gear'),
                         'fluid/' + CORE + 'gaiasteel'],
    'Industrial Altar controller': [CORE + 'industrial_altar'],
    'Mana Condenser controller': group(CORE, 'mana_condenser elementium_casing iv_mana_machine_hull'),
    'Elven portal machines': group(CORE, 'elven_portal elf_exchange philosophers_stone slot_enhancer '
                                         'transmutation_catalyst'),
    'Alfheim entry': [
        'masterfulbotany:kvasir_mead', 'masterfulbotany:mjoellnir',
        *group('botania:', 'king_key flugel_eye infinite_fruit thor_ring odin_ring loki_ring'),
        *group('extrabotany:', 'excalibur failnaught rhein_hammer achilles_shield void_archives')],
    'Alfheim ores': group(CORE, 'living_rock_elementium_ore living_rock_gaia_core_ore raw_manasteel raw_thaumium'),
    'Larger mana machines': group(
        CORE, 'mana_alloy_blast_smelter rune_engraving_chamber large_alchemical_device base_mana_distributor '
              'advanced_mana_distributor mana_greenhouse mana_garden super_mana_tank celestial_condenser '
              'lv_mana_extract_hatch luv_mana_extract_hatch luv_mana_input_hatch luv_mana_output_hatch '
              'zpm_mana_machine_hull large_crusher heretical_mechanical_casing'),
    'Resonance machines': group(CORE, 'the_primordial_reconstructor resonance_flower magica_module '
                                      'cosmic_celestial_spire_of_convergence star_stone_5 star_stone_12 affix_canvas '
                                      'heros_soul'),
    'Mana stations': group(CORE, 'pure_daisy mana_pool petal_apothecary runic_altar terra_plate pedestal '
                                 'imbuement_chamber enchanting_apparatus'),
    'Ancient World leyline byproducts': group(CORE, 'source_spirit_debris holy_root_mycelium star_debris_sand '
                                                    'vein_blood_mucus soul_shadow_dust consciousness_thread '
                                                    'bone_ash_granule spirit_bone_fragment'),
    'Source Energy Catalyst Crystal route': group(
        CORE, 'exquisite_mana_diamond_gem exquisite_sourcegem_gem mana_crystal origin_core_energy_body '
              'source_energy_catalyst_embryo source_energy_catalyst_crystal'),
    'Phantomic electrolyte chain': [
        CORE + 'colorful_mystical_flower',
        *group('fluid/' + CORE, 'fractal_petal_solvent cycle_of_blossoms_solvent animium phantomic_electrolyte_buffer'),
        *group('fluid/gregtech_chemistry:', 'superconducting_ion_energy_release superconducting_ion_energy_storage')],
    'ME mana storage': ['source/me_mana'],
    'Fifth-tier acceleration card': [CORE + 'speed_card_v'],
    'Mana infrastructure': group(CORE, 'ulv_mana_generator lv_mana_generator lv_mana_machine_hull '
                                       'lv_primitive_magic_energy mv_mana_generator hv_mana_machine_hull '
                                       'hv_mana_generator mv_primitive_magic_energy'),
    'Source infrastructure': [*group('ars_nouveau:', 'source_gem source_jar'), CORE + 'mana_to_source_converter'],
    'Magic ports': [f'{CORE}{tier}_{port}_hatch' for tier in PORT_TIERS
                    for port in ('mana_input', 'mana_output', 'mana_extract', 'source_input', 'source_output')],
    'Magic supplies': group(CORE, 'wreath magnetized_mana_cookie stopgap_measures exp_obelisk mana_beam_assembler'),
    'Pulse maintenance': group(CORE, 'pulse_core pulse_machine_maintenance_pedestal'),
    'Village automation': [CORE + 'village_trading_station'],
    'Native Botania and Well of Wisdom': [
        'source/botania_mana', 'botania:terrasteel_ingot', 'masterfulbotany:yggdrasil_branch',
        'masterfulbotany:gjallar_horn_full', 'fluid/' + CORE + 'the_water_from_the_well_of_wisdom'],
    'Laureril': group(CORE, 'mana_infuser large_perfusion_device runerock_plate thaumium_ingot white_wax_ingot '
                            'infused_gold_ingot herbs_ingot laureril_ingot laureril_rod'),
    'First production': [
        *group('source/', 'ae_power computation upload station'), 'elevator/1', 'research/wetware_tech',
        CORE + 'nanotube_spool', *group(GT, 'uv_scanner wetware_processor_mainframe uhv_electric_motor'),
        'visit/' + CORE + 'ancient_world', 'visit/stellaris:moon'],
    'ME add-ons': [
        GT + 'silicon_block',
        *group('extendedae:', 'assembler_matrix_frame assembler_matrix_wall assembler_matrix_glass '
                              'assembler_matrix_pattern assembler_matrix_crafter assembler_matrix_speed '
                              'me_packing_tape pattern_provider_upgrade ex_pattern_provider'), 'merequester:requester'],
    'ME hatches': group(
        CORE, 'me_tag_filter_input_bus_v2 me_tag_filter_input_hatch_v2 me_tag_filter_stock_bus_v2 '
              'me_tag_filter_stock_hatch_v2 me_requestable_input_bus_machine_v2 me_requestable_input_hatch_machine_v2 '
              'me_input_buffer_part_machine_v2 me_export_buffer_v2 me_extend_pattern_buffer_v2 '
              'me_extend_pattern_buffer_ultra_v2 me_muffler_hatch_v2 me_big_storage_access_hatch '
              'me_io_storage_access_hatch me_configurable_storage_access_hatch me_energy_access_hatch '
              'me_energy_substation me_void_box infinite_resource_provider me_storage_access_hatch_replacer '
              'me_bigint_storage_access_hatch_replacer me_io_port_storage_access_hatch_replacer '
              'ex_pattern_buffer_upgrader ex_pattern_buffer_ultra_upgrader'),
    'ME concrete cells': [f'{CORE}infinity_{color}_concrete_cell' for color in COLORS],
}

# Recipes that must run at some point.
JOBS = {
    'Mineral and sulfide recovery': [
        'macerator/tuff_dust', GT + 'electrolyzer/decomposition_electrolyzing_tuff',
        'centrifuge/gallium_sulfide_from_naquadria_waste', GT + 'electrolyzer/decomposition_electrolyzing_gallium_sulfide',
        'distillation_tower/naquadria_waste_separation', 'centrifuge/uelibrium_dust',
        GT + 'electric_blast_furnace/blast_uelibrium', GT + 'vacuum_freezer/cool_hot_uelibrium_ingot'],
    'Normal material and salvage routes': [
        *(f'autoclave/{material}_seed' for material in (
            'wide_bandgap_semiconductor_grade_diamond', 'boron_doped_diamond', 'silicon_doped_diamond',
            'phosphorus_doped_diamond')),
        'bender/beryllium_aluminium_alloy_curved_plate', 'shaped/curved_plate_beryllium_aluminium_alloy',
        'reaction_furnace/hydrogen_deuterium_separation', 'biochemical_reaction/wandering_trader_spawn_egg',
        'packer/zero_point_module'],
    'Industrial Altar batches': group('industrial_altar/', 'gilded_potato photonium_ingot shadowium_ingot'),
    'Mana Condenser jobs': group(
        'mana_condenser/', 'terrasteel_ingot alfsteel_ingot gaiasteel_ingot gaia_ingot aerialite_ingot thaumium_ingot '
                           'nether_star the_universe enriched_naquadah_trinium_europium_duranide '
                           'ruthenium_trinium_americium_neutronate black_eye nether_eye old_eye rogue_eye cursed_eye '
                           'guardian_eye magical_eye'),
    'Gaia mass production': ['alchemy_cauldron/alchemy_unstable_gaia_soul', 'mana_pool/life_essence',
                             'mana_infuser/life_essence'],
    'Elven trades': group('elven_portal/', 'botania/elven_trade/elementium pandoras_box eins philosophers_stone'),
    'Resonance jobs': [
        *group('elemental_resonance/', 'fluctuation recycle_life_essence_from_gaia_dust '
                                       'recycle_nether_star_from_netherember_dust'),
        *(job for crystal in ('origin_core_crystal', 'star_blood_crystal', 'soul_jade_crystal', 'remnant_spirit_stone')
          for job in (f'elemental_resonance/{crystal}_boost_resonance', f'sifter/{crystal}_boost_sifting')),
        'celestial_condenser/cruptix_dust'],
    'Mana station jobs': ['mana_pool/mana_quartz', 'mana_pool/quartz_dupe', 'terra_plate/gaiasteel_ingot',
                          'petal_apothecary/colorful_mystical_flower',
                          'digestion_treatment/regenerated_star_vein_active'],
    'Mana distillation and crystallization': [
        'wood_distillation/blue_archwood_distillation_with_water', 'vacuum_freezer/vacuum_mana_liquid',
        'autoclave/mana_crystal_seed', 'crystallization/mana_crystal', 'mixer/source_energy_extract',
        'dehydrator/source_energy_catalyst_crystal'],
    # Every Alchemy Cauldron recipe a lava bath heats, including the Wilden and Herbs reactions.
    'Lava-heated alchemy': [
        *group('alchemy_cauldron/', 'gaia_solvent_slow phantomic_electrolyte_buffer1 alchemy_aether_1_gas '
                                    'alchemy_aether_2_gas final_purifier wilden_essence_1 blaze_rod '
                                    'alchemy_herbs_ingot alchemy_ender_eye'),
        *(f'alchemy_cauldron/alchemy{number}' for number in range(1, 9)),
        *(f'alchemy_cauldron/alchemy_{element}{tier}_gas' for element in ('gnome', 'sylph', 'undine', 'salamander')
          for tier in ('', '4'))],
    'Superconducting-ion flow-cell cycle': [
        'large_chemical_reactor/superconducting_ion_energy_release_anode',
        'large_chemical_reactor/superconducting_ion_energy_release_cathode',
        'fuel_cell_energy_absorption/superconducting_ion_charge',
        'fuel_cell_energy_release/superconducting_ion_release'],
    'Laureril process and frozen pearl automation': ['infuser_core/enchanting_laureril_ingot',
                                                     'mana_infuser/mana_pearl'],
    'Before an operating elevator': ['rocket_assembler/orbital_fine_materials_factory', 'shaped/rocket_assembler'],
}


def solve(graph, tier=None, magic=False, extras=()):
    return resolve(graph, tier_voltage(tier), list(extras) + (MAGIC if magic else []), external=False)


def blockers(graph, known, target, limit_voltage=UNLIMITED, limit=6):
    pending = []
    for edge in graph['recipes']:
        if target not in edge['outputs']:
            continue
        groups = constraints(graph, edge, limit_voltage)
        missing = [g for g in groups if known.keys().isdisjoint(g)]
        pending.append((edge['path'], missing))
    for name, source in graph['sources'].items():
        if target in source['outputs']:
            pending.append(('source/' + name, [g for g in source['inputs'] if known.keys().isdisjoint(g)]))
    pending.sort(key=lambda row: (len(row[1]), row[0]))
    for path, missing in pending[:limit]:
        print(' ', path, ' '.join('/'.join(k.replace(CORE, '') for k in g[:3]) + ('/...' if len(g) > 3 else '')
                                    if g else '<empty>' for g in missing))


def milestones(graph):
    tier1 = graph['drives']['1']
    def one(*keys):
        return dict.fromkeys(keys, 1)

    return [
        ('Stone', 'ULV', False, one('farmersdelight:flint_knife', GT + 'flint_axe', MC + 'crafting_table',
                                    MC + 'stone_pickaxe', MC + 'furnace')),
        ('Bronze', 'ULV', False, one(*group(GT, 'lp_steam_solid_boiler lp_steam_alloy_smelter '
                                           'lp_steam_macerator primitive_blast_furnace'))),
        ('ULV', 'steam', False, one(*group(CORE, 'brick_kiln primitive_blast_furnace_hatch ulv_electric_motor '
                                        'ulv_electric_pump ulv_electric_piston ulv_robot_arm ulv_conveyor_module '
                                        'ulv_fluid_regulator'))),
        ('LV', 'LV', False, one(*group(GT, 'lv_steam_turbine lv_machine_hull basic_electronic_circuit '
                                       'lv_electric_motor lv_assembler ulv_super_chest ulv_super_tank'))),
        ('MV', 'MV', False, one(*group(GT, 'mv_scanner mv_machine_hull mv_electric_motor electric_blast_furnace'),
                                CORE + 'precision_steam_mechanism')),
        ('HV / ME', 'HV', False, {**one(GT + 'hv_electric_motor', CORE + 'ancient_reactor_core', MC + 'brush',
                                        *group('ae2:', 'energy_acceptor controller drive fluix_glass_cable inscriber '
                                               'pattern_provider molecular_assembler crafting_unit '
                                               'item_storage_cell_1k wireless_access_point wireless_terminal '
                                               'wireless_crafting_terminal'),
                                        *group(CORE, 'quest_ae_detector exchange_storage_monitor speed_card_ii '
                                               'me_interface_ii_part'), 'ae2wtlib:quantum_bridge_card',
                                        *group('ae2importexportcard:', 'import_card export_card'),
                                        *group('extendedae:', 'tag_storage_bus tag_export_bus precise_export_bus '
                                                              'ex_io_port')),
                                GT + 'steel_block': 4, MC + 'diamond_block': 4,
                                CORE + 'me_teleportation_endpoint': 2, 'ae2:quantum_ring': 16,
                                'ae2:quantum_link': 2, 'ae2:quantum_entangled_singularity': 2}),
        ('ME expansion', 'EV', False, one(*group(CORE, 'speed_card_iii me_interface_iii_part '
                                            'me_pattern_content_sort_machine infinity_factory_cell '
                                            'infinity_white_concrete_cell'))),
        ('Moon', 'EV', False, {**one(GT + 'ev_electric_motor', CORE + 'moon_data_chip', CORE + 'rocket_drive_1',
                                    *group('stellaris:', 'engineering_station rocket rocket_launch_pad '
                                           'space_suit_helmet space_suit_chestplate space_suit_leggings '
                                           'space_suit_boots space_suit_oxygen_module_tier_1')),
                                'stellaris:fluid_cell': 2, tier1['fuel']: 2 * tier1['launchCost'],
                                'fluid/gtceu:oxygen': 1200}),
        ('IV', 'IV', False, one(GT + 'iv_electric_motor', GT + 'iv_scanner', CORE + 'data_export_machine',
                                CORE + 'data_crystal_mk1', CORE + 'rocket_assembler')),
        ('LuV', 'LuV', False, one(GT + 'luv_electric_motor', CORE + 'chemical_plant')),
        ('ZPM', 'ZPM', False, one(*group(GT, 'zpm_electric_motor high_performance_computation_array '
                                          'hpca_computation_component hpca_heat_sink_component '
                                          'computation_receiver_hatch computation_transmitter_hatch '
                                          'normal_optical_pipe'),
                                  'gregtech_chemistry:hsss_borosilicate_glass',
                                  *group(CORE, 'data_crystal_mk2 dataunit_scanning_station data_center research_holder '
                                         'speed_card_iv me_interface_iv_part'))),
        ('UV', 'UV', False, one(GT + 'uv_electric_motor', CORE + 'space_elevator',
                                CORE + 'orbital_fine_materials_factory')),
        ('Lift', 'UHV', False, {GT + 'uhv_electric_motor': 1, CORE + 'nanotube_spool': 256,
                                 CORE + 'space_elevator_power_module_1': 1, CORE + 'space_elevator': 1,
                                 CORE + 'space_elevator_mechanical_casing': 18,
                                 CORE + 'space_elevator_internal_support': 4, CORE + 'space_elevator_module_base': 1,
                                 GT + 'hv_input_bus': 1, GT + 'uv_energy_input_hatch': 1}),
        ('UHV', 'UHV', True, one(GT + 'uhv_scanner', CORE + 'data_crystal_mk3', CORE + 'uhv_fusion_reactor',
                                  CORE + 'stellar_forge')),
        ('UEV', 'UEV', True, one(GT + 'uev_electric_motor', CORE + 'speed_card_v', CORE + 'me_interface_v_part')),
        ('UIV', 'UIV', True, one(GT + 'uiv_electric_motor', CORE + 'data_crystal_mk4', CORE + 'uev_fusion_reactor',
                                  CORE + 'gravity_bending_device')),
        ('UXV', 'UXV', True, one(GT + 'uxv_electric_motor')),
        ('OpV', 'OpV', True, one(GT + 'opv_electric_motor', CORE + 'data_crystal_mk5')),
        ('Cosmic', None, True, one(*group(CORE, 'max_electric_motor eye_of_harmony hyperdimensional_drone'))),
    ]


# IntegratedOreRecipes offers block and raw variants for every ore property, including
# materials obtained only as process outputs. Keep the exceptions narrow and visible.
PROCESS_ORES = {
    GT: ('enriched_naquadah', 'indium', 'rubidium', 'tellurium'),
    CORE: ('adamantine_compounds', 'rare_earth_metal'),
}
UNAVAILABLE_ORES = {
    namespace + form.format(name)
    for namespace, names in PROCESS_ORES.items() for name in names for form in ('{}_ore', 'raw_{}')
} | set(group(CORE, 'raw_alien_algae raw_bloodstone raw_starmetal raw_uruium raw_vibranium'))


def unresolved_core(graph, known, done):
    """Keep residual jobs visible. Fail on a new unclassified block, including a closed conversion cycle."""
    # Classify by a specific unavailable input. These groups never satisfy an ingredient.
    classes = {
        'magic': set(group(CORE, 'gaiasteel_gear gaiasteel_plate double_gaiasteel_plate orichalcos_plate '
                           'double_orichalcos_plate colorful_mystical_flower aerialite_plate '
                           'fibrillation_magebloom_carbon_fiber chaos_infinity_glass')
                     + group('fluid/' + CORE, 'gaiasteel orichalcos phantomic_electrolyte_buffer bifrost_perm '
                             'elf_glass superconducting_ion_energy_release superconducting_ion_energy_storage '
                             'flowing_ciphers')),
        'operator': {MC + 'command_block', CORE + 'command_block_core'},
        'unverified drops': {MC + 'player_head'},
    }
    building = building_recipes()
    groups = defaultdict(list)
    magic_gaps = defaultdict(list)
    for edge in graph['recipes']:
        path = edge['path']
        if ':' in path.split('/')[0] or path in done:
            continue
        absent = {k for choices in constraints(graph, edge, UNLIMITED)
                  if known.keys().isdisjoint(choices) for k in choices}
        if path.startswith('integrated_ore_processor/') and len(absent) == 1 and absent <= UNAVAILABLE_ORES:
            reason = 'unsupported ore form'
        elif path in building:
            # The GameTest crafts the variant from its registered source. Keep that source's own
            # availability visible, without granting it or excusing other missing inputs or stations.
            source, result = building[path]
            valid = (absent == {source} and source in graph['items'] and [source] in edge['inputs']
                     and edge['outputs'] == [result] and path not in graph['requirements'])
            reason = 'building base block' if valid else None
        else:
            reason = next((name for name, keys in classes.items() if keys & absent), None)
        if not reason:
            raise ValueError(f'Unclassified blocked core recipe {path}, missing {sorted(absent)[:5]}')
        groups[reason].append(path)
        if reason == 'magic':
            for key in classes['magic'] & absent:
                magic_gaps[key].append(path)
    return ({name: sorted(paths) for name, paths in sorted(groups.items())},
            {key: sorted(paths) for key, paths in sorted(magic_gaps.items())})


def coverage(graph, known, completed):
    return {
        'recipes': sum(edge['path'] in completed for edge in graph['recipes']),
        'assemblies': sum(p.startswith(('assembly_line/', 'suprachronal_assembly_line/')) for p in completed),
        'research': sum(p.startswith('research/') for p in known),
        'discoveries': sum(p.startswith('discovery/') for p in known),
        'destinations': sum('visit/' + key in known for key in graph['destinations']),
    }


def check_inputs(graph):
    """Reject unavailable GT ingredients and shared selector settings across the two loaders."""
    by_input = defaultdict(list)
    selectors = graph['selectors']
    for path, req in graph['requirements'].items():
        if not req['inputs']:
            continue
        if any(not row['choices'] for row in req['inputs']):
            raise ValueError(f'Empty material or tag in {path}')
        if not req['machine'].startswith(GT):
            continue
        # Compare the alternatives after tag expansion. A circuit occupies a slot in both recipes,
        # but its configured value is part of the machine's lookup key.
        inputs = tuple(sorted((tuple(row['choices']), row['quantity'], row['chance']) for row in req['inputs']))
        by_input[req['machine'], inputs, selectors.get(path)].append(path)
    for paths in by_input.values():
        if len(paths) > 1 and any(path.startswith(GT) for path in paths) and any(
                ':' not in path.split('/')[0] for path in paths):
            raise ValueError(f'Check overlapping core and GT inputs: {paths[:5]}')


def direct_wire_jobs(graph):
    # A multi-wire can be split back into singles. Keep packers, splitters and fine wire.
    wires = {key.removesuffix('_superconductor_base') + '_' + size + '_wire'
             for key in graph['items'] if key.endswith('_superconductor_base')
             for size in ('single', 'double', 'quadruple', 'octal', 'hex')}
    return {edge['path'] for edge in graph['recipes'] if wires.intersection(edge['outputs'])
            and edge['path'].startswith(('gtceu:extruder/', 'gtceu:wiremill/', 'gtceu:shaped/'))}


def require_keys(label, required, available):
    missing = sorted(set(required) - set(available))
    if missing:
        raise ValueError(f'{label} missing {len(missing)} routes, including {missing[:6]}')


def check_first_chemistry(graph):
    """Prove the entry routes without letting an industrial alternative provide the first batch."""
    def first(stage, tier, equipment, products):
        alternatives = {edge['path'] for edge in stage['recipes']
                        if edge['path'] not in products.values() and not products.keys().isdisjoint(edge['outputs'])}
        known, done = solve(without_recipes(stage, alternatives), tier)
        require_keys(tier + ' chemistry equipment', equipment, known)
        for product, path in products.items():
            if known.get(product) != path:
                raise ValueError(f'{tier} chemistry needs {product} from {path}, got {known.get(product)}')
        return done

    chem = 'gregtech_chemistry:'
    compact = first(graph, 'LV', group(chem, 'lv_evaporator lv_filter_press lv_compact_gas_compressor'), {
        'fluid/' + chem + 'salt_crystal_slurry': chem + 'evaporator/salt_crystals',
        'fluid/' + chem + 'high_pressure_nitrogen': chem + 'compact_gas_compressor/high_pressure_nitrogen',
    })
    # Salt and brine have other early sources. The actual press job still has to run.
    require_keys('LV salt recovery', [chem + 'filter_press/salt_crystals'], compact)
    # Keep every alternative enabled at MV, including recycling and the steel reactor.
    lining = group(GT, 'inert_machine_casing ptfe_pipe_casing')
    ptfe = {
        'fluid/' + GT + 'tetrafluoroethylene': GT + 'chemical_reactor/tetrafluoroethylene_from_chloroform',
        'fluid/' + GT + 'polytetrafluoroethylene': GT + 'chemical_reactor/ptfe_from_oxygen',
        GT + 'polytetrafluoroethylene_ingot': GT + 'fluid_solidifier/solidify_polytetrafluoroethylene_to_ingot',
    }
    early, _ = solve(graph, 'MV')
    if shortcut := set(ptfe).union(lining).intersection(early):
        raise ValueError(f'PTFE before HV: {sorted(shortcut)}')
    # No intermediate, including the first chloroform and its feeds, may require a large reactor job.
    first(without_machines(graph, {GT + 'large_chemical_reactor'}), 'HV', lining, {
        'fluid/' + GT + 'chloroform': GT + 'chemical_reactor/chloroform', **ptfe,
    })


BLACKLIGHT_JOBS = (
    'chemical_reactor/benzyl_chloride',
    'chemical_reactor/krypton_difluoride',
    'large_chemical_reactor/benzyl_chloride',
    'large_chemical_reactor/krypton_difluoride',
    'large_chemical_reactor/tempo',
    'polymerization_reactor/polyacrylamide',
    'large_chemical_reactor/benzylamine',
    'large_chemical_reactor/all_vanadium_energy_release_anode',
    'large_chemical_reactor/hydrogen_vanadium_energy_release_cathode',
)


def check_blacklight(graph):
    """Prove the LuV spring and its users without the old europium credit for a tungsten frame."""
    without_casings = without_recipes(graph, {
        GT + 'arc_furnace/arc_sturdy_machine_casing', GT + 'macerator/macerate_sturdy_machine_casing'})
    known, done = solve(without_casings, 'LuV')
    require_keys('LuV Blacklight parts', group(GT, 'europium_ingot europium_spring blacklight'), known)
    require_keys('LuV Blacklight supply', [
        GT + 'fusion_reactor/neodymium_and_hydrogen_to_europium_plasma',
        GT + 'fluid_solidifier/solidify_europium_to_ingot', GT + 'shaped/blacklight'], done)
    require_keys('LuV Blacklight chemistry', BLACKLIGHT_JOBS, done)


AMPROSIUM_JOBS = (
    'gtceu:mixer/ruthenium_trinium_americium_neutronate',
    'chemical_vapor_deposition/ce_ox_poly_dopamine_reinforced_polytetrafluoroethylene_foil',
    'chemical_bath/xenotime_copper_i_kpba_nanotubes_dust',
    'dissolution_treatment/cosmic_dust_dispersant',
    'crystallization/neutronium_boule',
    'reaction_furnace/fissioned_uranium_235_dust',
)


def check_amprosium(graph):
    """Prove the first hot coils and all six charges without importing or recycling the later metal."""
    metal = {'fluid/' + GT + 'neutronium',
             *group(GT, 'neutronium_ingot neutronium_dust tiny_neutronium_dust neutronium_plate')}
    producers = {edge['path'] for edge in graph['recipes'] if not metal.isdisjoint(edge['outputs'])}
    known, done = solve(without_recipes(graph, producers))
    if supplied := metal.intersection(known):
        raise ValueError(f'Unexpected neutronium source in the Amprosium check: {sorted(supplied)}')
    require_keys('Amprosium charges before neutronium', AMPROSIUM_JOBS, done)
    require_keys('Coils before neutronium', ['heat/17690'], known)


def check_routes(graph, base, completed):
    """Checks what must be reachable without any gifts, and that some things need the way meant for them."""
    for label, keys in ITEMS.items():
        require_keys(label, keys, base)
    for label, jobs in JOBS.items():
        require_keys(label, jobs, completed)
    check_first_chemistry(graph)
    check_blacklight(graph)
    check_amprosium(graph)
    for namespace, minerals in PROCESS_ORES.items():
        require_keys('Process-only ore materials', (namespace + name + '_dust' for name in minerals), base)
    jobs = {edge['path'] for edge in graph['recipes']}
    superconductors = [key.removesuffix('_superconductor_base') for key in graph['items']
                       if key.endswith('_superconductor_base')]
    require_keys('Finished superconductors', (key + '_single_wire' for key in superconductors), base)
    if shortcuts := direct_wire_jobs(graph):
        raise ValueError(f'Direct superconductor crafting: {sorted(shortcuts)[:5]}')
    beams = [job for job in jobs if job.startswith('manaflow_assemble/')]
    if not beams:
        raise ValueError('No Mana Beam Assembler recipes loaded')
    require_keys('Mana Beam Assembler jobs', beams, completed)
    require_keys('Installed worlds', ('visit/' + key for key in graph['destinations']), base)
    # The machines only multiply Gaia Spirits. The first ones come from the Guardian.
    unfought, _ = solve(without_sources(graph, 'gaia_guardian'))
    if 'botania:life_essence' in unfought:
        raise ValueError('Gaia Spirits have a route without the Guardian of Gaia')
    # No first UV scanner may require the very technology that needs its scans.
    wetware = {GT + 'wetware_processor_computer', GT + 'wetware_processor_mainframe'}
    early, _ = solve(dict(graph, recipes=[edge for edge in graph['recipes'] if wetware.isdisjoint(edge['outputs'])]))
    require_keys('Before wetware computers', [GT + 'uv_scanner', 'research/wetware_tech'], early)
    ground, _ = solve(without_sources(graph, 'elevator/'))
    require_keys('Without an elevator', [CORE + 'nanotube_spool', CORE + 'orbital_fine_materials_factory'], ground)


def check_graph(graph):
    """Checks that the export is complete and that every activity names existing items."""
    check_inputs(graph)
    if len(graph['research']) != 153 or len(graph['crystals']) != 5:
        raise ValueError('Expected 153 normal research nodes and five crystal tiers')
    if len(graph['drives']) != 8 or not graph['destinations']:
        raise ValueError('Missing installed travel data. Refresh the staged pack reports.')
    for name, event in graph['sources'].items():
        keys = event['outputs'] + [key for choices in event['inputs'] for key in choices]
        require_keys(name, (key for key in keys if ':' in key and '/' not in key), graph['items'])


def check_reactors(graph):
    tanks = {name: reactor_fluids(graph, name == 'lined') for name in ('steel', 'lined')}
    for name, result in tanks.items():
        if not result['checked']:
            raise ValueError(f'No rated recipes for the {name} reactor')
    return tanks


def verify(graph):
    check_graph(graph)
    reactors = check_reactors(graph)
    jobs = {edge['path'] for edge in graph['recipes']}
    assemblies = {job for job in jobs if job.startswith(('assembly_line/', 'suprachronal_assembly_line/'))}
    if len(assemblies) < 359:
        raise ValueError(f'Expected at least 359 core assemblies, found {len(assemblies)}')
    creative = {job for job in jobs if job.startswith('botania:creative/')}
    if len(creative) != 4:
        raise ValueError(f'Expected four Botania creative jobs, got {sorted(creative)}')
    base, completed = solve(graph)
    if {'scenario', 'external assumption'} & set(base.values()):
        raise ValueError('The survival check must start without grants')
    check_routes(graph, base, completed)
    require_keys('MAX creative crafting', creative, completed)
    record = {'loaded': len(jobs), 'survival': coverage(graph, base, completed), 'magicInputs': MAGIC,
              'reactors': reactors, 'electrochemistry': check_cells(graph, completed),
              'missingMagicInputs': [key for key in MAGIC if key not in base], 'milestones': []}
    previous = None
    for name, tier, magic, items in milestones(graph):
        if previous != (tier, magic):
            if tier == 'steam':
                known, done = solve(without_sources(graph, 'turbine'), 'LV')
                if 'source/power' in known:
                    raise ValueError('The steam-only scenario received grid power')
                require_keys('Steam bootstrap', [GT + 'lv_steam_turbine', GT + 'basic_electronic_circuit',
                                                 'source/running_pump'], known)
            else:
                known, done = solve(graph, tier, magic)
            previous = (tier, magic)
        require_keys(name, items, known)
        if name == 'Moon':
            require_keys(name, ['visit/stellaris:moon'], known)
            # Earth orbit is available before planetary surveys. It supplies zero gravity for the
            # Quantum Eye in the control center. No planetary drop can fund its own first flight.
            preflight = without_sources(graph, 'fly/')
            launch, _ = solve(preflight, tier)
            require_keys('Before the first planetary landing', [*items, CORE + 'satellite_control_center',
                         GT + 'mv_scanner', 'visit/stellaris:earth_orbit'], launch)
            if 'visit/stellaris:moon' in launch:
                raise ValueError('The preflight graph already has lunar access')
            costs = bill(preflight, launch, items, expected=True)
        else:
            costs = bill(graph, known, items, expected=True)
        if name == 'OpV' and creative.intersection(done):
            raise ValueError(f'Creative crafting before MAX: {sorted(creative.intersection(done))}')
        if name == 'Lift':
            require_keys(name, ['elevator/1'], known)
        if costs['unverified']:
            raise ValueError(f'{name} unmetered yields: {list(costs["unverified"])[:8]}')
        record['milestones'].append(dict(
            name=name, ceiling=tier, magic=magic, targets=items, operations=len(costs['batches']),
            expectedYields=len(costs['stochastic']), **{key: costs[key] for key in (
                'baseEU', 'baseTicks', 'peakStartupEU', 'furnaceTicks', 'crystalAssemblerAE')}))
    # Only the final scenario has unrestricted throughput.
    require_keys('Assembly line', assemblies, done)
    require_keys('Native assembly line', (job for job in jobs if job.startswith('gtceu:assembly_line/')), done)
    require_keys('Assembly bootstrap', [
        'assembler/upgrade_zpm_scanner', 'assembler/upgrade_uv_scanner',
        'fuel_cell_energy_absorption/metallic_hydrogen_charge',
        *group('source/holder/', 'optics biology catalysis thermodynamics interstellar_engineering computation '
                                 'data_storage')], done)
    require_keys('Crystal processing', (job for job in graph['activities'] if job not in graph['records']), done)
    for prefix in ('research/', 'discovery/'):
        require_keys(prefix, (prefix + node for node in graph['research']), known)
    record['withMagic'] = coverage(graph, known, done)
    record['unresolvedCore'], record['magicRecipeGaps'] = unresolved_core(graph, known, done)
    return record


def display(report):
    for row in report['milestones']:
        print(f"{row['name']:9} {row['operations']:4} recipes, {row['baseEU']:25} base EU, "
              f"{row['baseTicks']:22} machine ticks, {row['expectedYields']:3} mean yields"
              + (' (magic scenario)' if row['magic'] else ''))
    print('Remaining core recipes', {name: len(paths) for name, paths in report['unresolvedCore'].items()})
    reactors = report['reactors']
    print(f"Reactor tanks fit {reactors['steel']['checked']} steel jobs at MV and "
          f"{reactors['lined']['checked']} lined jobs through HV")
    cells = report['electrochemistry']
    print(f"Cells: {cells['registrations']} registrations covered, {cells['pairs']} payable pairs, "
          f"{cells['membraneVariants']} pair and membrane combinations")
    for label in ('survival', 'withMagic'):
        result = report[label]
        print(f"{label} {result['recipes']}/{report['loaded']} recipes, {result['assemblies']} assemblies, "
              f"{result['research']} research, {result['discoveries']} scan targets, "
              f"{result['destinations']} installed destinations")


def audit_survival(targets=(), tier=None, count=None, magic=False, check=False, as_json=False):
    if check and (targets or tier or count or magic) or as_json and not check or count and not targets:
        raise ValueError('--check has its own tiers and targets, --json needs --check and --bill needs targets.')
    graph = build()
    if check:
        report = verify(graph)
        print(json.dumps(report, indent=2)) if as_json else display(report)
        return
    known, completed = solve(graph, tier, magic)
    targets = [item if ':' in item or '/' in item else CORE + item for item in targets]
    if count:
        print(json.dumps(bill(graph, known, dict.fromkeys(targets, count), expected=True), indent=2))
        return
    reached = coverage(graph, known, completed)['recipes']
    print(len(known), 'available,', reached, 'completed;', len(graph['recipes']), 'loaded recipes')
    for target in targets:
        print(target, known.get(target, 'BLOCKED'))
        if target not in known:
            blockers(graph, known, target, tier_voltage(tier))
