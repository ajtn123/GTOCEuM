# SPDX-License-Identifier: MIT
"""Follow the staged pack's own recipes from listed survival activities, without free external components."""
import argparse
from collections import Counter, defaultdict
import json
from progression import CORE, TIERS, bill, constraints, load, report_dir, resolve

GT = 'gtceu:'
MC = 'minecraft:'
OW = 'visit/minecraft:overworld'
NETHER = 'visit/minecraft:the_nether'
END = 'visit/minecraft:the_end'
MAGIC = [CORE + 'unstable_gaia_soul', 'fluid/' + CORE + 'the_water_from_the_well_of_wisdom', CORE + 'laureril_ingot',
         'botania:life_essence', 'botania:terrasteel_ingot', 'extrabotany:photonium_ingot', 'extrabotany:shadowium_ingot',
         'masterfulbotany:alfsteel_ingot', CORE + 'source_energy_catalyst_crystal']


def group(namespace, names):
    return [namespace + key for key in names.split()]


def build(dev=False):
    graph = load(dev)
    path = report_dir(dev) / 'supply-survival.json'
    if not path.exists():
        raise SystemExit('Rerun dev.ps1 verify-pack gto_recipes for the selected profile.')
    data = json.loads(path.read_text(encoding='utf8'))
    graph['recipes'].extend(data['recipes'])
    for key in ('requirements', 'craftingYields'):
        graph[key].update(data[key])
    graph['stations'] = data['stations']
    graph['tools'] = data['tools']
    graph['sources'] = {}
    graph['omitted'] = data['omitted']
    costs = json.loads((report_dir(dev) / 'supply-costs.json').read_text(encoding='utf8'))
    graph.update(costs)
    graph['handTools'] = set(graph['handTools'])
    graph['items'] = set(data['items'])
    graph['destinations'] = data['bodies']
    graph['environment'] = [OW]

    def source(name, outputs, *inputs):
        groups = [[value] if isinstance(value, str) else value for value in inputs]
        if name in graph['sources'] or not groups:
            raise ValueError(f'Invalid source {name}')
        graph['sources'][name] = dict(inputs=groups, outputs=sorted(set(outputs)))

    def vanilla(name, names, *inputs):
        source(name, group(MC, names), *inputs)

    # A witness is a repeatable activity. Quantities of raw drops are reported at that boundary.
    vanilla('foraging', 'flint stick gravel sand clay_ball dirt sugar_cane cactus kelp bamboo wheat_seeds '
            'oak_sapling dandelion poppy apple pumpkin sweet_berries cocoa_beans lily_pad '
            'brown_mushroom red_mushroom moss_block sea_pickle', OW)
    vanilla('wildflowers', 'allium azure_bluet blue_orchid glow_berries lilac lily_of_the_valley orange_tulip '
            'oxeye_daisy peony pink_petals pink_tulip red_tulip rose_bush spore_blossom sunflower white_tulip '
            'mangrove_propagule', OW)
    vanilla('sniffer', 'torchflower_seeds pitcher_plant', OW, MC + 'brush')
    vanilla('beach_treasure', 'heart_of_the_sea nautilus_shell', OW, GT + 'flint_shovel')
    vanilla('warm_ocean', 'bubble_coral fire_coral brain_coral horn_coral tube_coral', OW, 'source/silk_touch')
    vanilla('mangrove', 'mangrove_log', MC + 'mangrove_propagule', GT + 'flint_axe')
    vanilla('milking', 'milk_bucket', OW, MC + 'bucket')
    vanilla('wither_rose', 'wither_rose', MC + 'nether_star')
    trees = 'spruce birch jungle acacia dark_oak cherry pale_oak'.split()
    source('forest', [MC + tree + '_sapling' for tree in trees], OW)
    source('logs', [MC + tree + '_log' for tree in trees], OW, GT + 'flint_axe')
    vanilla('bees', 'honey_bottle', OW, MC + 'glass_bottle')
    vanilla('farming', 'wheat carrot potato beetroot beetroot_seeds melon_slice egg', OW)
    vanilla('shearing', 'honeycomb vine fern large_fern tall_grass azalea_leaves flowering_azalea_leaves mangrove_leaves', OW, MC + 'shears')
    vanilla('lush_caves', 'big_dripleaf', OW)
    vanilla('frogs', 'ochre_froglight verdant_froglight pearlescent_froglight', OW, NETHER)
    vanilla('snow', 'snowball', OW, GT + 'flint_shovel')
    vanilla('animals', 'feather leather rabbit_hide white_wool ink_sac chicken beef porkchop mutton '
            'cod salmon pufferfish tropical_fish rabbit rabbit_foot', OW)
    vanilla('hostile_drops', 'string bone rotten_flesh gunpowder spider_eye ender_pearl slime_ball '
            'phantom_membrane glow_ink_sac', OW)
    if 'easy_villagers:villager' in graph['items']:
        # Easy Villagers lets a player pick up a living, awake villager with an empty hand.
        source('villager_pickup', ['easy_villagers:villager'], OW)
    source('knife', [CORE + 'plant_fiber'], OW, 'farmersdelight:flint_knife')
    source('wood', [MC + 'oak_log', GT + 'rubber_log', GT + 'rubber_sapling', GT + 'sticky_resin'],
           OW, GT + 'flint_axe')
    vanilla('stone', 'cobblestone cobbled_deepslate granite diorite andesite coal tuff calcite sandstone pointed_dripstone',
            OW, [MC + 'wooden_pickaxe', GT + 'flint_pickaxe'])
    vanilla('surface_mining', 'raw_iron raw_copper amethyst_shard', OW, MC + 'stone_pickaxe')
    vanilla('deep_mining', 'raw_gold redstone lapis_lazuli diamond emerald', OW, MC + 'iron_pickaxe')
    source('chests', [GT + 'copper_coin'], OW)
    vanilla('ancient_city', 'echo_shard', OW, MC + 'iron_pickaxe')
    vanilla('silk_touch', 'ice packed_ice blue_ice grass_block iron_ore sculk_catalyst sculk sculk_sensor sculk_shrieker', OW, 'source/silk_touch')
    source('enchanting', ['source/silk_touch'], MC + 'enchanting_table', MC + 'lapis_lazuli', MC + 'diamond_pickaxe')
    # Table enchantments go on books, and Overworld loot holds the two vanilla curses. Ingredients that ask for one
    # enchantment share this item ID.
    source('enchanted_books', [MC + 'enchanted_book'], OW, MC + 'enchanting_table', MC + 'lapis_lazuli', MC + 'book')
    source('furnace_fuel', ['source/furnace_fuel'], [MC + 'oak_planks', MC + 'coal'])
    if 'farmersdelight:wild_cabbages' in graph['items']:
        # Wild crops grow in the Overworld. Planted rice ripens into panicles. A knife cuts ham from pigs, smoked if
        # the pig burns.
        source('wild_crops', group('farmersdelight:', 'cabbage cabbage_seeds onion tomato tomato_seeds rice'), OW)
        source('rice_paddy', ['farmersdelight:rice_panicle'], OW, 'farmersdelight:rice', 'fluid/minecraft:water')
        source('ham', group('farmersdelight:', 'ham smoked_ham'), OW, 'farmersdelight:flint_knife', MC + 'flint_and_steel')
    if 'ars_nouveau:blue_archwood_log' in graph['items']:
        # Ars adds a mixed archwood feature to Overworld biomes. A log from each tree is enough.
        # Ars places Sourceberry patches in taiga biomes and Wilden Dens in forests. Each den's Hunter, Stalker or
        # Guardian drops its horn, wing or spike.
        source('sourceberry', ['ars_nouveau:sourceberry_bush'], OW)
        source('wilden_dens', group('ars_nouveau:', 'wilden_horn wilden_wing wilden_spike'), OW, GT + 'flint_sword')
        # The Summon Wilden ritual calls the Chimera when fed one of each drop. The Chimera always drops its tribute.
        source('wilden_chimera', ['ars_nouveau:wilden_tribute'], OW, 'ars_nouveau:ritual_brazier',
               'ars_nouveau:ritual_wilden_summon', *group('ars_nouveau:', 'wilden_horn wilden_wing wilden_spike'),
               MC + 'diamond_sword', MC + 'diamond_chestplate')
        # Wild creatures leave their shards for a gold nugget, a Wilden drop or a tree grown beside them. A Shady
        # Wizard sells Wixie Shards, which a dispelled Witch leaves too.
        source('starbuncle', ['ars_nouveau:starbuncle_shards'], OW, MC + 'gold_nugget')
        source('drygmy', ['ars_nouveau:drygmy_shard'], OW, 'ars_nouveau:wilden_horn')
        source('whirlisprig', ['ars_nouveau:whirlisprig_shards'], OW, MC + 'oak_sapling')
        source('shady_wizard', ['ars_nouveau:wixie_shards'], OW, MC + 'emerald')
        source('disintegration', group('ars_nouveau:', 'experience_gem greater_experience_gem'), OW,
               'ars_nouveau:ritual_brazier', 'ars_nouveau:ritual_disintegration')
        archwood = ['ars_nouveau:' + color + '_archwood_' for color in 'blue green red purple'.split()]
        source('archwood_leaves', [tree + part for tree in archwood for part in ('leaves', 'sapling')], OW, MC + 'shears')
        source('archwood', group('ars_nouveau:', 'blue_archwood_log green_archwood_log red_archwood_log '
                     'purple_archwood_log'), OW, GT + 'flint_axe')
    if 'botania:fertilizer' in graph['items']:
        # The recipe export carries the native apothecary, daisy, infusion, altar and terra plate inputs.
        # Fertilizer and Endoflame fuel are repeatable activities rather than recipe serializers.
        # Floral Fertilizer grows a random colour out of all sixteen.
        source('botania_flowers', ['botania:' + color + '_mystical_flower' for color in
               'white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red '
               'black'.split()], OW, 'botania:fertilizer')
        source('tall_flowers', ['botania:' + color + '_double_flower' for color in
               'white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red '
               'black'.split()], 'botania:white_mystical_flower', MC + 'bone_meal')
        source('botania_endoflame', ['source/botania_mana'], 'botania:endoflame', 'botania:mana_spreader',
               'botania:mana_pool', 'source/furnace_fuel')
        # Throwing items through the native gateway does not travel to the Alfheim dimension.
        source('elven_trade', ['source/elven_trade'], OW, 'source/botania_mana', 'botania:twig_wand',
               'botania:alfheim_portal', 'botania:glimmering_livingwood_log', 'botania:livingwood_log',
               'botania:natura_pylon')
        # This is the player fight, not a recipe or a scenario grant. Keep the beacon base and combat gate.
        source('gaia_guardian', ['botania:life_essence'], OW, 'minecraft:beacon', 'minecraft:iron_block',
               'botania:gaia_pylon', 'botania:terrasteel_ingot', 'minecraft:diamond_sword', 'minecraft:diamond_chestplate')
        # Botania fills a glass bottle with Ender Air in the End, as with dragon's breath.
        source('ender_air', ['botania:ender_air_bottle'], END, MC + 'glass_bottle')
    if 'extrabotany:spirit_fuel' in graph['items']:
        source('convert_nightmare_fuel', ['extrabotany:spirit_fuel'], OW, 'extrabotany:nightmare_fuel',
               ['extrabotany:pedestal_livingrock', 'extrabotany:pedestal_calcite'])
        # The Ego fight uses the Gaia arena. A Pedestal ringed by four Natura Pylons charges the Nature Orb's
        # 200,000 energy for the summon. The fight always drops a Pandora's Box, which always holds a Hero Medal.
        source('ego', ['extrabotany:pandoras_box'], OW, 'minecraft:beacon', 'minecraft:iron_block', 'botania:gaia_pylon',
               'extrabotany:nature_orb', ['extrabotany:pedestal_livingrock', 'extrabotany:pedestal_calcite'],
               'botania:natura_pylon', 'minecraft:diamond_sword', 'minecraft:diamond_chestplate')
        source('open_pandoras_box', ['extrabotany:hero_medal'], 'extrabotany:pandoras_box')
    if 'masterfulbotany:gjallar_horn_full' in graph['items']:
        fill = 'activity/fill_gjallar_horn'
        graph['recipes'].append(dict(path=fill, inputs=[['masterfulbotany:gjallar_horn_empty']],
                                     outputs=['masterfulbotany:gjallar_horn_full']))
        graph['stations'][fill] = [['masterfulbotany:yggdrasil_branch'], ['source/botania_mana']]
        graph['quantities'][fill] = [1]
        graph['craftingYields'][fill] = 1
        # A Wither Aconite drains the star it is fed. Gaia II drops the tablet for a player who drank from the horn.
        source('wither_aconite', ['masterfulbotany:faded_nether_star'], 'masterfulbotany:wither_aconite', MC + 'nether_star')
        source('gaia_guardian_ii', ['masterfulbotany:fimbultyr_tablet', 'botania:dice'], OW, 'masterfulbotany:gjallar_horn_full',
               'botania:gaia_ingot', MC + 'beacon', MC + 'iron_block', 'botania:gaia_pylon', MC + 'diamond_sword',
               MC + 'diamond_chestplate')
        # The way into Alfheim. The export has no smithing, dice or rune rituals.
        source('dice_of_fate', group('botania:', 'king_key flugel_eye infinite_fruit thor_ring odin_ring loki_ring'),
               'botania:dice')
        holders = ['masterfulbotany:rune_holder', 'masterfulbotany:central_rune_holder', 'source/botania_mana']
        source('kvasir_ritual', ['masterfulbotany:kvasir_blood'], *holders, 'masterfulbotany:fimbultyr_tablet',
               'botania:ender_dagger', 'masterfulbotany:alfsteel_nugget', 'botania:vial', 'botania:rune_fire',
               'botania:rune_summer', 'masterfulbotany:helheim_rune', 'masterfulbotany:midgard_rune')
        source('mjoellnir_ritual', ['masterfulbotany:mjoellnir'], *holders, 'masterfulbotany:fimbultyr_tablet',
               MC + 'polished_andesite', MC + 'gold_ingot', 'botania:golden_seeds', 'botania:red_string',
               'botania:tiny_planet', *group('botania:', 'rune_air rune_earth rune_pride rune_wrath'),
               *group('masterfulbotany:', 'asgard_rune joetunheim_rune nidavellir_rune'))
        if 'extrabotany:hero_medal' in graph['items']:
            for made, template, base in (('gaia_hammer', 'botania:gaia_ingot', 'extrabotany:terrasteel_hammer'),
                                         ('excalibur', 'botania:dreamwood_twig', 'botania:terra_sword'),
                                         ('achilles_shield', 'extrabotany:orichalcos_ingot', 'extrabotany:terrasteel_shield')):
                source('smith_' + made, ['extrabotany:' + made], template, base, 'extrabotany:hero_medal')
            source('enter_alfheim', ['visit/masterfulbotany:alfheim'], CORE + 'elven_portal', 'masterfulbotany:kvasir_mead',
                   'masterfulbotany:mjoellnir', *group('botania:', 'king_key flugel_eye infinite_fruit thor_ring odin_ring '
                   'loki_ring'), *group('extrabotany:', 'excalibur failnaught rhein_hammer achilles_shield void_archives'))
            # One prize in 189. Hero Medals buy the bags by the fifty.
            source('open_vier_bag', ['extrabotany:void_archives'], 'extrabotany:vier_reward_bag')
    for name in ('water', 'lava'):
        source(name, ['fluid/' + MC + name, MC + name + '_bucket'], OW, MC + 'bucket')
    source('portal', [MC + 'obsidian'], MC + 'diamond_pickaxe', 'fluid/minecraft:water', 'fluid/minecraft:lava')
    source('otherside', ['world_of_silence:resonant_quarz', 'world_of_silence:echo_grass'],
           'world_of_silence:otherside', MC + 'diamond_pickaxe', MC + 'echo_shard')
    source('warden', ['apothic_enchanting:warden_tendril'], OW, MC + 'echo_shard')
    source('apotheosis_drops', ['apotheosis:gem'], OW, MC + 'iron_pickaxe')
    source('affix_salvage', group('apotheosis:', 'timeworn_fabric mysterious_scrap_metal luminous_crystal_shard '
           'arcane_sands godforged_pearl'), 'apotheosis:salvaging_table', END)
    if 'botania:mana_pool' in graph['items']:
        # The Primordial Reconstructor makes its own recipes, so the export has none. Affixed and enchanted equipment
        # comes from dungeons and bosses.
        source('reconstruct_equipment', [CORE + 'enchantment_essence', CORE + 'affix_essence'],
               CORE + 'the_primordial_reconstructor', OW, MC + 'diamond_sword', GT + 'programmed_circuit',
               *group(CORE, 'spell_prism_casing source_fiber_mechanical_casing source_stone_casing '
                      'heretical_mechanical_casing star_stone_1 runerock_block thaumium_frame laureril_frame gaia_frame'),
               *group('botania:', 'bifrost_perm conjuration_catalyst alchemy_catalyst elf_glass'),
               'extrabotany:dimension_catalyst', GT + 'lv_input_bus', GT + 'lv_output_bus')
    source('crush_gem', ['apotheosis:gem_dust'], 'apotheosis:gem', MC + 'anvil')
    # The two starter shelves accept water and regeneration respectively. Require both supply chains
    # before exposing the shared potion item ID to component-insensitive ingredient groups.
    vanilla('shelf_potions', 'potion', MC + 'brewing_stand', MC + 'glass_bottle', 'fluid/minecraft:water',
            MC + 'nether_wart', MC + 'blaze_powder', MC + 'ghast_tear')
    vanilla('ocean_monument', 'prismarine_shard prismarine_crystals sea_lantern wet_sponge', OW, MC + 'iron_pickaxe')
    source('infusion', ['source/infusion'], MC + 'enchanting_table', MC + 'lapis_lazuli',
           ['apothic_enchanting:hellshelf', 'apothic_enchanting:seashelf'])
    source('nether', [NETHER], MC + 'obsidian', MC + 'flint_and_steel')
    vanilla('nether_resources', 'netherrack ancient_debris quartz glowstone_dust magma_block soul_sand '
            'soul_soil blackstone basalt nether_wart crimson_fungus warped_fungus shroomlight', NETHER)
    vanilla('bastion', 'gilded_blackstone', NETHER, 'source/silk_touch')
    vanilla('nether_mobs', 'blaze_rod wither_skeleton_skull ghast_tear magma_cream', NETHER)
    vanilla('wither', 'nether_star', MC + 'soul_sand', MC + 'wither_skeleton_skull')
    # One specific set of twelve distinct End Remastered eyes. Vanilla eyes cannot fill the frame.
    eyes = group('endrem:', 'lost_eye black_eye old_eye cold_eye rogue_eye corrupted_eye magical_eye')
    source('eye_chests', eyes, OW, MC + 'iron_pickaxe')
    source('eye_nether', ['endrem:cursed_eye', 'endrem:nether_eye'], NETHER)
    source('eye_wither', ['endrem:wither_eye'], MC + 'nether_star')
    source('eye_guardian', ['endrem:guardian_eye'], MC + 'prismarine_shard')
    source('eye_witch', ['endrem:witch_pupil'], OW)
    source('end', [END], *eyes, *group('endrem:', 'cursed_eye nether_eye wither_eye guardian_eye witch_eye'))
    vanilla('end_resources', 'end_stone chorus_fruit chorus_flower shulker_shell dragon_egg elytra dragon_head', END)
    vanilla('dragon_breath', 'dragon_breath', END, MC + 'glass_bottle')

    # Apothic Spawners' Capturing enchantment. Limit the source to the ordinary Overworld mobs
    # named by extraction and heart recipes, excluding bosses and blacklisted species.
    source('capturing', [MC + mob + '_spawn_egg' for mob in
                         'bee chicken cow goat parrot phantom sheep witch'.split()],
           OW, MC + 'enchanting_table', MC + 'lapis_lazuli')
    if data['villagerCapturing']:
        source('capturing_villager', [MC + 'villager_spawn_egg'], OW, MC + 'enchanting_table',
               MC + 'lapis_lazuli', MC + 'iron_sword')
    source('recycler_salvage', [CORE + 'zero_point_module_fragments'], CORE + 'recycler', CORE + 'scrap_box', 'power/3')
    if 'ars_nouveau:wilden_hunter_se' in graph['items']:
        source('capturing_wilden', group('ars_nouveau:', 'wilden_hunter_se wilden_guardian_se wilden_stalker_se'),
               'ars_nouveau:wilden_horn', MC + 'enchanting_table', MC + 'lapis_lazuli')
    # Natural Overworld meteorites are disabled. The seven brush rewards are alternatives in a
    # repeatable Ancient World loot table. Access requires the complete 3x3 reactor.
    source('ancient', ['visit/' + CORE + 'ancient_world'], OW, CORE + 'ancient_reactor_core',
           MC + 'diamond_block', GT + 'steel_block')
    # The transporter charges above 480 EU/t. The block on top of it picks the world.
    for world, block in [('void', 'obsidian'), ('flat', 'crying_obsidian')]:
        source('transport_' + world, ['visit/' + CORE + world], OW, CORE + 'void_transporter', 'power/3', MC + block)
    source('archaeology', group('ae2:', 'silicon_press logic_processor_press engineering_processor_press '
                           'calculation_processor_press fluix_upgrade_smithing_template certus_quartz_crystal fluix_crystal'),
           'visit/' + CORE + 'ancient_world', MC + 'brush')
    source('entro', ['extendedae:entro_crystal'], 'extendedae:entro_seed', 'ae2:fluix_block')
    source('sky_stone', ['ae2:sky_stone_block'], 'visit/' + CORE + 'ancient_world', MC + 'diamond_pickaxe')
    source('vibration', ['source/ae_power'], 'ae2:vibration_chamber', 'source/furnace_fuel')
    source('me_supply', ['source/ae_power'], CORE + 'me_grid_supply', 'source/power')
    if 'botania:mana_pool' in graph['items']:
        source('me_mana_storage', ['source/me_mana'], 'source/botania_mana', 'source/ae_power',
               'ae2:drive', 'ae2:import_bus', 'ae2:export_bus', 'ae2:storage_bus', CORE + 'mana_storage_cell_1k')
    # The condenser operates outside the recipe manager. Reserve its component for repeat use.
    for product, size, units in [('singularity', '64k', 256_000), ('matter_ball', '1k', 256)]:
        condense = 'activity/condense_' + product
        inputs = [['ae2:condenser'], ['ae2:cell_component_' + size], [MC + 'cobblestone']]
        graph['recipes'].append(dict(path=condense, inputs=inputs, outputs=['ae2:' + product]))
        graph['tools'][condense] = [0, 1]
        graph['quantities'][condense] = [1, 1, units]
        graph['craftingYields'][condense] = 1
    source('steam', ['fluid/gtceu:steam', 'source/steam'], 'fluid/minecraft:water', 'source/furnace_fuel',
           [GT + 'lp_steam_solid_boiler', GT + 'hp_steam_solid_boiler', GT + 'lp_steam_solar_boiler'])
    source('turbine', ['source/power'], 'source/steam', GT + 'lv_steam_turbine')
    for grade in ('basic', 'cascade'):
        ingot = grade + '_mfpc_ingot'
        source('spent/' + grade, [CORE + 'invalidation_' + ingot], CORE + 'thermal_conductor_hatch',
               CORE + ingot, CORE + 'supercomputing_center', CORE + 'nich_computing_components',
               CORE + 'nich_cooling_components', 'source/computation')
    source('farm', group(CORE, 'red_algae green_algae blue_algae gold_algae brown_algae'),
           CORE + 'algae_farm', 'fluid/minecraft:water')

    for level, blocks in data['ores'].items():
        # Overworld iron and copper can be mined with stone. Require an iron pick for the wider vein catalog.
        drops = {key for values in blocks.values() for key in values}
        source('mine/' + level, drops, 'visit/' + level, MC + 'iron_pickaxe')
        source('silk/' + level, blocks, 'visit/' + level, 'source/silk_touch')
    for level, drops in data['fluids'].items():
        source('drill/' + level, drops, 'visit/' + level, GT + 'mv_fluid_drilling_rig', 'source/power')

    launch = group('stellaris:', 'rocket rocket_launch_pad space_suit_helmet space_suit_chestplate '
                   'space_suit_leggings space_suit_boots space_suit_oxygen_module_tier_1 fluid_cell')
    launch += ['fluid/stellaris:oxygen', GT + 'mv_scanner']
    specials = {'saturn_ring': 'debris_deflector', 'solar_surface': 'thermal_radiation_shield'}
    source('earth_orbit', ['visit/stellaris:earth_orbit'], *launch, CORE + 'rocket_drive_1', graph['drives']['1']['fuel'])
    for level, tier in data['bodies'].items():
        if tier == 0:
            continue
        name = level.split(':')[1].removesuffix('_orbit')
        gear = [CORE + specials[name]] if name in specials else []
        # The rocket upgrade does not protect a pilot arriving outside a pressurized shelter.
        if name in specials:
            plates = [GT + 'quark_matter_chestplate']
            if name == 'saturn_ring':
                plates.append(GT + 'nano_fiber_chestplate')
            gear.extend([plates, GT + 'equipment_foundry', GT + 'hv_lithium_battery', 'source/power'])
        source('fly/' + level, ['visit/' + level], *launch, CORE + name + '_data_chip',
               CORE + f'rocket_drive_{tier}', graph['drives'][str(tier)]['fuel'], *gear)
        stone = level + '_stone'
        if stone in graph['items']:
            source('terrain/' + level, [stone], 'visit/' + level)
    source('barnarda_forest', ['stellaris_far_orbits:barnarda_c_log'],
           'visit/stellaris_far_orbits:barnarda_c', GT + 'flint_axe')
    source('solar_ore', [CORE + 'tartarite_ore'], 'visit/stellaris_far_orbits:solar_surface', 'source/silk_touch')

    for galaxy, home in [('SOLAR', OW), ('PROXIMA_CENTAURI', 'visit/stellaris_far_orbits:glacio'),
                         ('BARNARDA', 'visit/stellaris_far_orbits:barnarda_c')]:
        source('galaxy/' + galaxy, ['galaxy/' + galaxy], home)
    for tier in range(1, 6):
        source(f'elevator/{tier}', [f'elevator/{tier}'], 'power/8', CORE + 'space_elevator', CORE + 'nanotube_spool',
               CORE + 'space_elevator_mechanical_casing', CORE + 'space_elevator_internal_support',
               CORE + 'space_elevator_module_base', GT + 'hv_input_bus', GT + 'uv_energy_input_hatch',
               [CORE + f'space_elevator_power_module_{n}' for n in range(tier, 6)])
    source('station', ['source/station'], 'visit/stellaris:earth_orbit', 'source/power',
           *group(CORE, 'space_station space_station_docking_module space_station_environmental_maintenance_module'))
    for host in group(CORE, 'orbital_smelting_facility orbital_fine_materials_factory orbital_nanoprecision_processing_chamber '
                      'space_drone_dock space_bio_research_module space_3d_printer'):
        key = 'station/' + host
        source(key, [key], 'source/station', host)
        for hosts in graph['hosts'].values():
            if host in hosts:
                hosts[key] = hosts.pop(host)

    environment(graph, source)
    # The engraving slot requires 16 copies of the output. It cannot establish the first circuit.
    graph['hosts'][GT + 'circuit_assembler'].pop(CORE + 'large_steam_circuit_assembler', None)
    # Pair each machine with its actual energy source before treating hosts as alternatives.
    # A bronze steam machine accepts up to LV, with twice the normal duration (SimpleSteamMachine).
    graph['poweredHosts'] = {}
    types = {q['machine'] for q in graph['requirements'].values() if q['voltage'] > 0}
    for machine in sorted(types):
        hosts = graph['hosts'].get(machine, {})
        steam = {host for host in hosts if 'steam_' in host and 'turbine' not in host}
        if not steam:
            continue
        aliases = graph['poweredHosts'][machine] = {}
        for host, tier in hosts.items():
            if host in steam:
                energy = 'steam'
                if tier < 0 or host.startswith(GT + 'lp_steam_'):
                    tier = 1
            else:
                energy = 'power'
            key = energy + '/' + host
            if key not in graph['sources']:
                source(key, [key], host, 'source/' + energy)
            aliases[key] = tier
    for edge in graph['recipes']:
        path = edge['path']
        req = graph['requirements'].get(path)
        if not req:
            continue
        gates = graph['stations'].setdefault(path, [])
        if req['voltage'] > 0 and req['machine'] not in graph['poweredHosts']:
            gates.append(['source/power'])
    research(graph, report_dir(dev), source)
    # A running controller returns one mB per mB of additive. The reactor exchanges
    # multiples of 20. Fuel and feed belong to the parent operation, never to each mB.
    for edge in graph['recipes']:
        path = edge['path']
        if path not in ('controller/fission_hot', 'controller/fission_supercritical', 'controller/flocculation'):
            continue
        fission = path.startswith('controller/fission')
        parent = 'fission_reactor/reactor_uranium_dual' if fission else 'water_purification_plant/c'
        graph['activities'].add(parent)
        feed, *parts, additive = edge['inputs']
        if feed != graph['requirements'][parent]['inputs'][0]['choices']:
            raise ValueError(f'Unexpected controller feed for {parent}')
        graph['stations'][path] = [*parts, ['activity/' + parent]]
        edge['inputs'] = [additive]
        graph['quantities'][path] = [20 if fission else 1]
        graph['craftingYields'][path] = graph['quantities'][path][0]
    power(graph, source)
    return graph


def environment(graph, source):
    source('explosion', ['source/explosion'], MC + 'tnt', MC + 'flint_and_steel')
    source('cold_contact', ['source/cold_contact'], CORE + 'heat_hatch', 'fluid/gtceu:liquid_helium')
    source('heater', ['source/heater'], CORE + 'heater', 'source/furnace_fuel')
    source('electric_heat', ['source/heater', 'source/electric_heater'], CORE + 'electric_heater', 'power/1')
    # Earth orbit and the Solar Surface supply the two natural gravity conditions. A vacuum pump
    # is also usable beside a single-block host before any orbital infrastructure is available.
    source('orbit', ['source/zero_gravity'] + [f'vacuum/{i}' for i in range(1, 5)], 'visit/stellaris:earth_orbit')
    source('gravity', ['source/strong_gravity'], 'visit/stellaris_far_orbits:solar_surface')
    source('pump/steam', ['vacuum/1', 'source/running_pump'], CORE + 'lp_steam_vacuum_pump', GT + 'bronze_huge_fluid_pipe', 'source/steam')
    source('pump/hp', ['vacuum/1', 'vacuum/2', 'source/running_pump'], CORE + 'hp_steam_vacuum_pump', GT + 'bronze_huge_fluid_pipe', 'source/steam')
    for tier in range(1, 4):
        prefix = TIERS[tier].lower()
        source('pump/' + prefix, ['source/running_pump'] + [f'vacuum/{i}' for i in range(1, tier + 2)],
               CORE + prefix + '_vacuum_pump', GT + prefix + '_fluid_regulator', f'power/{tier}')
    # RawVacuumTubeHandler consumes one tube per interaction. Orbital vacuum alone cannot seal it.
    seal = 'controller/seal_vacuum_tube'
    graph['recipes'].append(dict(path=seal, inputs=[[CORE + 'raw_vacuum_tube']], outputs=[GT + 'vacuum_tube']))
    graph['stations'][seal] = [['source/running_pump']]
    graph['craftingYields'][seal] = 1
    # The tested straight beam uses low frequency with selector 2, 128 intensity at 750 nm.
    source('beam', ['source/beam'], CORE + 'beam_access_hatch', CORE + 'uhv_raybeam_generator',
           CORE + 'low_frequency_laser', GT + 'programmed_circuit', 'power/9')


def power(graph, source):
    # Four low-tier amps can be stepped up one tier. This checks that the transformers can
    # actually be built in sequence. It does not promise continuous production at peak load.
    source('grid/1', ['power/1'], 'source/power')
    for tier in range(2, len(TIERS)):
        source(f'grid/{tier}', [f'power/{tier}'], f'power/{tier - 1}', GT + TIERS[tier - 1].lower() + '_transformer_1a')

    # The UXV transformer already takes the OpV cable. Its crystal matrix comes through two multiblocks that run one
    # voltage higher on two matching energy hatches (dualChamberPressurizationMode in the pack's gtceu.toml).
    boosted = {CORE + 'ultimate_material_forge', CORE + 'plasma_condenser'}
    source('two_uxv_hatches', ['two_uxv_hatches'], 'power/12', GT + 'uxv_energy_input_hatch')

    def delivery(voltage):
        return 'power/' + str(next((n for n in range(1, len(TIERS)) if 8 * 4 ** n >= voltage), len(TIERS) - 1))

    def high_current(demand):
        for index in range(1, len(TIERS)):
            tier = TIERS[index].lower()
            for amps in [2] + [4 ** n for n in range(1, 13)]:
                if 8 * 4 ** index * amps < demand:
                    continue
                suffix = '' if amps == 2 else f'_{amps}a'
                for key in (GT + tier + '_energy_input_hatch' + suffix, CORE + tier + '_wireless_input_hatch' + suffix):
                    if key in graph['items']:
                        yield key

    for event in graph['sources'].values():
        if event.get('voltage', 0) > 32:
            event['inputs'].append([delivery(event['voltage'])])
    for path, req in graph['requirements'].items():
        if req['voltage'] > 32:
            gates = graph['stations'].setdefault(path, [])
            supply = delivery(req['voltage'])
            two = supply == 'power/13' and req['machine'] in boosted
            gates.append([supply, 'two_uxv_hatches'] if two else [supply])
            demand = req['voltage'] * req['amperage']
            if demand > 8 * 4 ** 14:
                gates.append(list(high_current(demand)))
    temperatures = set()
    for path, heat in graph['temperatures'].items():
        if graph['requirements'][path]['machine'] != 'gtceu:electric_blast_furnace':
            continue
        key = f'heat/{heat}'
        if heat not in temperatures:
            temperatures.add(heat)
            coils = defaultdict(list)
            for coil, capacity in graph['coils'].items():
                tier = max(2, 2 + (heat - capacity + 99) // 100)
                if tier < len(TIERS):
                    coils[tier].append(coil)
            for tier, options in coils.items():
                source(key + '/' + str(tier), [key], options, f'power/{tier}')
        graph['stations'].setdefault(path, []).append([key])


def research(graph, directory, source):
    data = json.loads((directory / 'supply-scans.json').read_text(encoding='utf8'))
    crystals = data['crystals']
    scans = data['scans']
    graph['income'] = {}
    graph['activities'] = set()
    graph['scans'] = scans
    graph['crystals'] = crystals

    def award(name, rewards, *gates):
        source(name, [], *gates)
        graph['income']['source/' + name] = rewards

    def activity(path):
        graph['activities'].add(path)
        return 'activity/' + path

    # Native recipes require a written data item with the corresponding research key, not a blank.
    for path, records in graph['records'].items():
        source('record/' + path, records, activity(path))

    def powered(name, voltage, outputs, *gates):
        source(name, outputs, 'source/power', *gates)
        graph['sources'][name]['voltage'] = voltage

    def upload(size):
        return [activity('crystal_scan/crystal_' + key[-1]) for key, capacity in crystals.items() if capacity >= size]

    # A discovery is recorded by the scanner. Uploading its points separately consumes the crystal.
    source('hpca', ['source/hpca'], 'source/power', *group(GT, 'high_performance_computation_array '
           'hpca_computation_component hpca_heat_sink_component hpca_empty_component '
           'computation_receiver_hatch computation_transmitter_hatch normal_optical_pipe'))
    source('computation', ['source/computation'], 'source/hpca', CORE + 'data_center',
           CORE + 'hsss_borosilicate_glass', 'fluid/gtceu:pcb_coolant')
    source('upload', ['source/upload'], 'source/hpca', CORE + 'research_holder',
           [CORE + 'dataunit_scanning_station', CORE + 'analysis_and_research_center'])
    for level, tier in graph['destinations'].items():
        if tier <= 0 or level.endswith('_orbit'):
            continue
        body = level.split(':')[1]
        award('survey/' + body, {'interstellar_engineering': 1 << tier}, CORE + body + '_data_chip', GT + 'mv_scanner')
    for crystal in crystals:
        path = 'crystal_scan/crystal_' + crystal[-1]
        graph['stations'].setdefault(path, []).append(['source/upload'])
    relevant = {domain for gate in graph['research'].values() for domain in gate['points']}
    discoveries = {gate['discovery'] for gate in graph['research'].values()}
    samples = {}
    for group_id, record in scans.items():
        if not (relevant & record['first'].keys() or group_id in discoveries):
            continue
        for key in record['samples']:
            samples[key] = group_id
        energy = 8 * (1 + record['bytes'])
        mediums = [key for key, capacity in crystals.items() if capacity >= record['bytes']]
        scanners = [key for key, tier in graph['hosts'][GT + 'scanner'].items()
                    if tier < 0 or 8 * 4 ** tier >= energy]
        powered('scan/' + group_id, energy, ['scan/' + group_id], record['samples'], mediums, scanners)
        rewards = {domain: None if record['repeat'].get(domain) else value
                   for domain, value in record['first'].items() if domain in relevant}
        if rewards:
            award('credit/' + group_id, rewards, 'scan/' + group_id, upload(record['bytes']))
    for node, gate in graph['research'].items():
        matches = sorted({'scan/' + samples[key] for key in gate['samples'] if key in samples})
        target = 'discovery/' + node
        if matches:
            source(target, [target], gate['samples'], matches)
        else:
            powered(target, 8, [target], gate['samples'], list(crystals), list(graph['hosts'][GT + 'scanner']))

    # Production sampling bypasses the one-time scan reward. Require a compatible controller,
    # a usable holder and a sufficiently large blank crystal for at least one point.
    def holder(domain, part, size, *gates):
        award('holder/' + domain, {domain: None}, CORE + part + '_data_holder', upload(size), *gates)

    holder('computation', 'computational', 128, 'source/hpca')
    holder('data_storage', 'storage', 64, CORE + 'data_form_testing_me_interface', 'source/ae_power',
           activity('data_form_density_testing/tier1'))
    holder('thermodynamics', 'thermodynamic', 128, CORE + 'thermodynamic_analysis_platform',
           CORE + 'heat_hatch', 'fluid/minecraft:water', 'fluid/minecraft:lava')
    holder('catalysis', 'catalysis', 256, CORE + 'catalyst_hatch', CORE + 'catalyst_base',
           CORE + 'chemical_plant')
    holder('interstellar_engineering', 'interstellar_engineering', 512, CORE + 'space_elevator',
           CORE + 'engineered_data_module', 'visit/stellaris:moon')
    holder('optics', 'optical', 65536, CORE + 'beam_access_hatch',
           activity('beam_guided_computation_testing/optical_computing_channel'))
    holder('biology', 'biology', 4096, CORE + 'space_bio_research_module',
           activity('bio_research/contaminated_petri_dish1'))


def solve(graph, tier=None, magic=False, extras=()):
    voltage = 8 * 4 ** TIERS.index(tier) if tier else 2 ** 63 - 1
    return resolve(graph, voltage, list(extras) + (MAGIC if magic else []), external=False)


def blockers(graph, known, target, voltage=2 ** 63 - 1, limit=6):
    pending = []
    for edge in graph['recipes']:
        if target not in edge['outputs']:
            continue
        groups = constraints(graph, edge, voltage)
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
                                               'pattern_provider molecular_assembler crafting_unit item_storage_cell_1k '
                                               'wireless_access_point wireless_terminal wireless_crafting_terminal'),
                                        *group(CORE, 'quest_ae_detector exchange_storage_monitor speed_card_ii '
                                               'me_interface_ii_part'), 'ae2wtlib:quantum_bridge_card',
                                        *group('ae2importexportcard:', 'import_card export_card'),
                                        *group('extendedae:', 'tag_storage_bus tag_export_bus precise_export_bus ex_io_port')),
                                GT + 'steel_block': 4, MC + 'diamond_block': 4,
                                CORE + 'me_teleportation_endpoint': 2, 'ae2:quantum_ring': 16,
                                'ae2:quantum_link': 2, 'ae2:quantum_entangled_singularity': 2}),
        ('ME expansion', 'EV', False, one(*group(CORE, 'speed_card_iii me_interface_iii_part '
                                            'me_pattern_content_sort_machine infinity_factory_cell '
                                            'infinity_white_concrete_cell'))),
        ('Moon', 'EV', False, {**one(GT + 'ev_electric_motor', CORE + 'moon_data_chip', CORE + 'rocket_drive_1',
                                    *group('stellaris:', 'engineering_station rocket rocket_launch_pad space_suit_helmet '
                                           'space_suit_chestplate space_suit_leggings space_suit_boots '
                                           'space_suit_oxygen_module_tier_1')),
                                'stellaris:fluid_cell': 2, tier1['fuel']: 2 * tier1['launchCost'],
                                'fluid/stellaris:oxygen': 1200}),
        ('IV', 'IV', False, one(GT + 'iv_electric_motor', GT + 'iv_scanner', CORE + 'data_export_machine',
                                CORE + 'data_crystal_mk1', CORE + 'rocket_assembler')),
        ('LuV', 'LuV', False, one(GT + 'luv_electric_motor', CORE + 'chemical_plant')),
        ('ZPM', 'ZPM', False, one(*group(GT, 'zpm_electric_motor high_performance_computation_array '
                                          'hpca_computation_component hpca_heat_sink_component '
                                          'computation_receiver_hatch computation_transmitter_hatch normal_optical_pipe'),
                                  *group(CORE, 'data_crystal_mk2 dataunit_scanning_station data_center research_holder '
                                         'hsss_borosilicate_glass speed_card_iv me_interface_iv_part'))),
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


def require_keys(label, required, available):
    missing = sorted(set(required) - set(available))
    if missing:
        raise ValueError(f'{label} missing {len(missing)} routes, including {missing[:6]}')


def unresolved_core(graph, known, done):
    """Keep residual jobs visible. Fail on a new unclassified block, including a closed conversion cycle."""
    # Classify by a specific unavailable input. These groups never satisfy an ingredient.
    classes = {
        'magic': set(group(CORE, 'gaiasteel_gear gaiasteel_plate double_gaiasteel_plate orichalcos_plate '
                           'double_orichalcos_plate colorful_mystical_flower aerialite_plate '
                           'fibrillation_magebloom_carbon_fiber chaos_infinity_glass')
                     + group('fluid/' + CORE, 'gaiasteel orichalcos phantomic_electrolyte_buffer bifrost_perm elf_glass '
                             'superconducting_ion_energy_release superconducting_ion_energy_storage flowing_ciphers')),
        'operator': {MC + 'command_block', CORE + 'command_block_core'},
        'unverified drops': {MC + 'player_head'},
    }
    groups = defaultdict(list)
    magic_gaps = defaultdict(list)
    for edge in graph['recipes']:
        path = edge['path']
        if ':' in path.split('/')[0] or path in done:
            continue
        absent = {k for choices in constraints(graph, edge, 2 ** 63 - 1)
                  if known.keys().isdisjoint(choices) for k in choices}
        if path.startswith(('integrated_ore_processor/', 'isa_mill/')) and any(
                key.startswith((GT + 'raw_', CORE + 'raw_')) for key in absent):
            reason = 'unsupported ore form'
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


def verify(graph):
    """Check both the no-grants route and the explicitly separated magic scenario."""
    check_inputs(graph)
    if len(graph['research']) != 153 or len(graph['crystals']) != 5:
        raise ValueError('Expected 153 normal research nodes and five crystal tiers')
    if len(graph['drives']) != 8 or not graph['destinations']:
        raise ValueError('Missing installed travel data. Refresh the staged pack reports.')
    # A stale registry name must fail here even when another alternative happens to work.
    for name, event in graph['sources'].items():
        keys = event['outputs'] + [k for group in event['inputs'] for k in group]
        require_keys(name, (k for k in keys if ':' in k and '/' not in k), graph['items'])
    jobs = {edge['path'] for edge in graph['recipes']}
    assemblies = {p for p in jobs if p.startswith(('assembly_line/', 'suprachronal_assembly_line/'))}
    if len(assemblies) < 359:
        raise ValueError(f'Expected at least 359 core assemblies, found {len(assemblies)}')
    base, completed = solve(graph)
    if {'scenario', 'external assumption'} & set(base.values()):
        raise ValueError('The survival check must start without grants')
    shortcuts = direct_wire_jobs(graph)
    if shortcuts:
        raise ValueError(f'Direct superconductor crafting: {sorted(shortcuts)[:5]}')
    require_keys('Finished superconductors', (k.removesuffix('_superconductor_base') + '_single_wire'
                 for k in graph['items'] if k.endswith('_superconductor_base')), base)
    creative = {e['path'] for e in graph['recipes'] if e['path'].startswith('botania:creative/')}
    if 'botania:creative_pool' in graph['items']:
        if len(creative) != 4:
            raise ValueError(f'Expected four Botania creative jobs, got {sorted(creative)}')
        require_keys('MAX creative crafting', creative, completed)
    require_keys('Better P2P card and Ars Meteorites tablet', [
        'betterp2p:advanced_memory_card', 'arsmeteorites:ritual_conjure_meteorites'], base)
    require_keys('Normal material and salvage routes', [
        'autoclave/' + material + '_seed' for material in (
            'wide_bandgap_semiconductor_grade_diamond', 'boron_doped_diamond',
            'silicon_doped_diamond', 'phosphorus_doped_diamond')
    ] + ['bender/beryllium_aluminium_alloy_curved_plate', 'shaped/curved_plate_beryllium_aluminium_alloy',
         'reaction_furnace/hyplatinum_sdb_resin_catalystdrogen', 'biochemical_reaction/wandering_trader_spawn_egg',
         'packer/zero_point_module'], completed)
    if 'botania:mana_pool' in graph['items']:
        require_keys('Native elven trade and Gaia Guardian', ['source/elven_trade', 'botania:elementium_ingot',
                     'botania:life_essence'], base)
        if 'extrabotany:spirit_fuel' in graph['items']:
            require_keys('Native Extra Botany alloys', group('extrabotany:', 'photonium_ingot shadowium_ingot'), base)
            require_keys('Ego, Orichalcos and Aerialite', group('extrabotany:', 'hero_medal orichalcos_ingot aerialite_ingot')
                         + group(CORE, 'double_orichalcos_plate aerialite_plate') + ['fluid/' + CORE + 'orichalcos'], base)
        if 'masterfulbotany:mana_infuser' in graph['items']:
            require_keys('Native Masterful Botany Alfsteel', ['masterfulbotany:alfsteel_ingot'], base)
            # The native plate seeds Gaiasteel for its GregTech forms and the Mana Condenser catalyst.
            require_keys('Native Gaiasteel', group(CORE, 'gaiasteel_ingot double_gaiasteel_plate gaiasteel_gear')
                         + ['fluid/' + CORE + 'gaiasteel'], base)
        if 'extrabotany:spirit_fuel' in graph['items']:
            require_keys('Industrial Altar controller', [CORE + 'industrial_altar'], base)
            require_keys('Industrial Altar batches', ['industrial_altar/' + item for item in
                         ('gilded_potato', 'photonium_ingot', 'shadowium_ingot')], completed)
            # The standard form outside Alfheim. Gaia ingots still wait for Life Essence from the Guardian.
            require_keys('Mana Condenser controller', group(CORE, 'mana_condenser elementium_casing iv_mana_machine_hull'),
                         base)
            require_keys('Mana Condenser jobs', ['mana_condenser/' + job for job in (
                'terrasteel_ingot alfsteel_ingot gaiasteel_ingot gaia_ingot aerialite_ingot thaumium_ingot nether_star '
                'the_universe enriched_naquadah_trinium_europium_duranide ruthenium_trinium_americium_neutronate '
                'black_eye nether_eye old_eye rogue_eye cursed_eye guardian_eye magical_eye').split()], completed)
        if {'ars_nouveau:source_jar', 'extrabotany:spirit_fuel', 'masterfulbotany:mana_infuser'} <= graph['items']:
            require_keys('Magic inputs', MAGIC, base)
            # The machines only multiply Gaia Spirits. The first ones come from the Guardian.
            unfought, _ = solve(dict(graph, sources={name: event for name, event in graph['sources'].items()
                                                     if name != 'gaia_guardian'}))
            if 'botania:life_essence' in unfought:
                raise ValueError('Gaia Spirits have a route without the Guardian of Gaia')
            require_keys('Gaia mass production', ['alchemy_cauldron/alchemy_unstable_gaia_soul', 'mana_pool/life_essence',
                         'mana_infuser/life_essence'], completed)
            require_keys('Elven portal machines', group(CORE, 'elven_portal elf_exchange philosophers_stone '
                         'slot_enhancer transmutation_catalyst'), base)
            require_keys('Alfheim entry', ['masterfulbotany:kvasir_mead', 'masterfulbotany:mjoellnir']
                         + group('botania:', 'king_key flugel_eye infinite_fruit thor_ring odin_ring loki_ring')
                         + group('extrabotany:', 'excalibur failnaught rhein_hammer achilles_shield void_archives'), base)
            require_keys('Alfheim ores', group(CORE, 'living_rock_elementium_ore living_rock_gaia_core_ore raw_manasteel '
                         'raw_thaumium'), base)
            require_keys('Elven trades', ['elven_portal/botania/elven_trade/elementium', 'elven_portal/pandoras_box',
                         'elven_portal/eins', 'elven_portal/philosophers_stone'], completed)
            require_keys('Larger mana machines', group(CORE, 'mana_alloy_blast_smelter rune_engraving_chamber '
                         'large_alchemical_device base_mana_distributor advanced_mana_distributor mana_greenhouse '
                         'mana_garden super_mana_tank celestial_condenser lv_mana_extract_hatch luv_mana_extract_hatch '
                         'luv_mana_input_hatch luv_mana_output_hatch zpm_mana_machine_hull large_crusher '
                         'heretical_mechanical_casing'), base)
            require_keys('Resonance machines', group(CORE, 'the_primordial_reconstructor resonance_flower magica_module '
                         'cosmic_celestial_spire_of_convergence star_stone_5 star_stone_12 affix_canvas heros_soul'), base)
            require_keys('Resonance jobs', ['elemental_resonance/' + job for job in (
                'fluctuation recycle_life_essence_from_gaia_dust recycle_nether_star_from_netherember_dust '
                'origin_core_crystal_boost_resonance star_blood_crystal_boost_resonance soul_jade_crystal_boost_resonance '
                'remnant_spirit_stone_boost_resonance').split()] + ['sifter/' + crystal + '_boost_sifting' for crystal in (
                'origin_core_crystal star_blood_crystal soul_jade_crystal remnant_spirit_stone').split()] + [
                'celestial_condenser/cruptix_dust'], completed)
            require_keys('Mana stations', group(CORE, 'pure_daisy mana_pool petal_apothecary runic_altar terra_plate '
                         'pedestal imbuement_chamber enchanting_apparatus'), base)
            require_keys('Mana station jobs', ['mana_pool/mana_quartz', 'mana_pool/quartz_dupe', 'terra_plate/gaiasteel_ingot',
                         'petal_apothecary/colorful_mystical_flower', 'digestion_treatment/regenerated_star_vein_active'],
                         completed)
        if CORE + 'ancient_reactor_core' in graph['items']:
            require_keys('Ancient World leyline byproducts', group(CORE, 'source_spirit_debris holy_root_mycelium '
                         'star_debris_sand vein_blood_mucus soul_shadow_dust consciousness_thread '
                         'bone_ash_granule spirit_bone_fragment'), base)
        if 'ars_nouveau:blue_archwood_log' in graph['items']:
            require_keys('Source Energy Catalyst Crystal route', group(CORE,
                         'exquisite_mana_diamond_gem exquisite_sourcegem_gem mana_crystal '
                         'origin_core_energy_body source_energy_catalyst_embryo source_energy_catalyst_crystal'), base)
            require_keys('Mana distillation and crystallization', [
                'wood_distillation/blue_archwood_distillation_with_water', 'vacuum_freezer/vacuum_mana_liquid',
                'autoclave/mana_crystal_seed', 'crystallization/mana_crystal', 'mixer/source_energy_extract',
                'dehydrator/source_energy_catalyst_crystal'], completed)
            # Every Alchemy Cauldron recipe a lava bath heats, including the Wilden and Herbs reactions.
            require_keys('Lava-heated alchemy', ['alchemy_cauldron/' + job for job in (
                'gaia_solvent_slow phantomic_electrolyte_buffer1 alchemy_aether_1_gas alchemy_aether_2_gas '
                'alchemy1 alchemy2 alchemy3 alchemy4 alchemy5 alchemy6 alchemy7 alchemy8 final_purifier '
                'wilden_essence_1 blaze_rod alchemy_herbs_ingot alchemy_ender_eye').split()]
                         + ['alchemy_cauldron/alchemy_' + element + tier + '_gas' for element in
                            ('gnome', 'sylph', 'undine', 'salamander') for tier in ('', '4')], completed)
        if {'extrabotany:spirit_fragment', 'masterfulbotany:gjallar_horn_full'} <= graph['items']:
            require_keys('Phantomic electrolyte chain', [CORE + 'colorful_mystical_flower',
                         *group('fluid/' + CORE, 'fractal_petal_solvent cycle_of_blossoms_solvent animium '
                                'phantomic_electrolyte_buffer superconducting_ion_energy_release '
                                'superconducting_ion_energy_storage')], base)
            require_keys('Superconducting-ion flow-cell cycle', [
                'large_chemical_reactor/superconducting_ion_energy_release_anode',
                'large_chemical_reactor/superconducting_ion_energy_release_cathode',
                'fuel_cell_energy_absorption/superconducting_ion_charge',
                'fuel_cell_energy_release/superconducting_ion_release'], completed)
        require_keys('ME mana storage', ['source/me_mana'], base)
        require_keys('Fifth-tier acceleration card', [CORE + 'speed_card_v'], base)
        require_keys('Starter mana infrastructure', group(CORE, 'ulv_mana_generator lv_mana_generator '
                     'lv_mana_machine_hull lv_mana_input_hatch lv_mana_output_hatch lv_primitive_magic_energy '
                     'mv_mana_generator mv_mana_input_hatch mv_mana_output_hatch'), base)
        if 'ars_nouveau:source_jar' in graph['items']:
            require_keys('Starter Source infrastructure', group('ars_nouveau:', 'source_gem source_jar') + group(
                         CORE, 'lv_source_input_hatch lv_source_output_hatch mv_source_input_hatch mv_source_output_hatch '
                               'mana_to_source_converter'), base)
        for tier in ('lv', 'mv', 'hv', 'ev', 'iv', 'luv', 'zpm', 'uv', 'uhv', 'uev', 'uiv', 'uxv', 'opv'):
            ports = ['mana_input', 'mana_output', 'mana_extract']
            if 'ars_nouveau:source_jar' in graph['items']:
                ports += ['source_input', 'source_output']
            require_keys('Magic ports ' + tier, [CORE + tier + '_' + port + '_hatch' for port in ports], base)
        flow = [edge['path'] for edge in graph['recipes'] if edge['path'].startswith('manaflow_assemble/')]
        if not flow:
            raise ValueError('No Mana Beam Assembler recipes loaded')
        require_keys('Mana Beam Assembler jobs', flow, completed)
        require_keys('Magic supplies', group(CORE, 'wreath magnetized_mana_cookie stopgap_measures exp_obelisk mana_beam_assembler'), base)
        if 'endrem:magical_eye' in graph['items']:
            require_keys('Pulse maintenance', group(CORE, 'pulse_core pulse_machine_maintenance_pedestal'), base)
        if 'easy_villagers:villager' in graph['items']:
            require_keys('Village automation', [CORE + 'village_trading_station'], base)
        require_keys('Later mana infrastructure', group(CORE, 'hv_mana_machine_hull hv_mana_generator '
                     'hv_mana_input_hatch hv_mana_output_hatch mv_primitive_magic_energy'), base)
        if 'ars_nouveau:source_jar' in graph['items']:
            require_keys('Later Source infrastructure', group(CORE, 'hv_source_input_hatch hv_source_output_hatch'), base)
    if 'masterfulbotany:gjallar_horn_full' in graph['items']:
        require_keys('Native Botania and Well of Wisdom', [
            'source/botania_mana', 'botania:terrasteel_ingot', 'masterfulbotany:yggdrasil_branch',
            'masterfulbotany:gjallar_horn_full', 'fluid/' + CORE + 'the_water_from_the_well_of_wisdom',
        ], base)
        if 'ars_nouveau:source_jar' in graph['items']:
            require_keys('Laureril', group(CORE, 'mana_infuser large_perfusion_device runerock_plate '
                         'thaumium_ingot white_wax_ingot infused_gold_ingot herbs_ingot laureril_ingot laureril_rod'), base)
            require_keys('Laureril process and frozen pearl automation', ['infuser_core/enchanting_laureril_ingot',
                         'mana_infuser/mana_pearl'], completed)
    require_keys('First production', [CORE + 'nanotube_spool', 'elevator/1', 'source/ae_power',
                 'source/computation', 'source/upload', 'source/station',
                 'research/wetware_tech', GT + 'uv_scanner', GT + 'wetware_processor_mainframe', 'visit/' + CORE + 'ancient_world',
                 'visit/stellaris:moon', GT + 'uhv_electric_motor'], base)
    require_keys('Installed worlds', ('visit/' + key for key in graph['destinations']), base)
    require_keys('ME add-ons', [*group('extendedae:', 'silicon_block assembler_matrix_frame assembler_matrix_wall '
                 'assembler_matrix_glass assembler_matrix_pattern assembler_matrix_crafter assembler_matrix_speed '
                 'me_packing_tape pattern_provider_upgrade ex_pattern_provider'), 'merequester:requester'], base)
    require_keys('ME hatches', group(CORE, 'me_tag_filter_input_bus_v2 me_tag_filter_input_hatch_v2 '
                 'me_tag_filter_stock_bus_v2 me_tag_filter_stock_hatch_v2 me_requestable_input_bus_machine_v2 '
                 'me_requestable_input_hatch_machine_v2 me_input_buffer_part_machine_v2 me_export_buffer_v2 '
                 'me_extend_pattern_buffer_v2 me_extend_pattern_buffer_ultra_v2 me_muffler_hatch_v2 '
                 'me_big_storage_access_hatch me_io_storage_access_hatch me_configurable_storage_access_hatch '
                 'me_energy_access_hatch me_energy_substation me_void_box infinite_resource_provider '
                 'me_storage_access_hatch_replacer me_bigint_storage_access_hatch_replacer '
                 'me_io_port_storage_access_hatch_replacer ex_pattern_buffer_upgrader '
                 'ex_pattern_buffer_ultra_upgrader'), base)
    require_keys('ME concrete cells', (CORE + 'infinity_' + color + '_concrete_cell' for color in
                 'white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()), base)
    require_keys('Before an operating elevator', ['rocket_assembler/orbital_fine_materials_factory',
                 'shaped/rocket_assembler'], completed)
    # No first UV scanner may require the very technology that needs its scans.
    wetware = {GT + 'wetware_processor_computer', GT + 'wetware_processor_mainframe'}
    early = dict(graph, recipes=[e for e in graph['recipes'] if wetware.isdisjoint(e['outputs'])])
    prereqs, _ = solve(early)
    require_keys('Before wetware computers', [GT + 'uv_scanner', 'research/wetware_tech'], prereqs)
    # Prove the first spools without relying on the queue order when several producers exist.
    ground = dict(graph, sources={k: v for k, v in graph['sources'].items() if not k.startswith('elevator/')})
    before, _ = solve(ground)
    require_keys('Without an elevator', [CORE + 'nanotube_spool', CORE + 'orbital_fine_materials_factory'], before)
    record = {'loaded': len(jobs), 'survival': coverage(graph, base, completed), 'magicInputs': MAGIC,
              'missingMagicInputs': [key for key in MAGIC if key not in base], 'milestones': []}
    previous = None
    for name, tier, magic, items in milestones(graph):
        if previous != (tier, magic):
            if tier == 'steam':
                steam = dict(graph, sources={k: v for k, v in graph['sources'].items() if k != 'turbine'})
                known, done = solve(steam, 'LV')
                if 'source/power' in known:
                    raise ValueError('The steam-only scenario received grid power')
                require_keys('Steam bootstrap', [GT + 'lv_steam_turbine', GT + 'basic_electronic_circuit', 'source/running_pump'], known)
            else:
                known, done = solve(graph, tier, magic)
            previous = (tier, magic)
        require_keys(name, items, known)
        if name == 'Moon':
            require_keys(name, ['visit/stellaris:moon'], known)
            # Earth orbit is available before planetary surveys. It supplies zero gravity for the
            # Quantum Eye in the control center. No planetary drop can fund its own first flight.
            preflight = dict(graph, sources={key: value for key, value in graph['sources'].items()
                                             if not key.startswith('fly/')})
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
        record['milestones'].append(dict(name=name, ceiling=tier, magic=magic, targets=items,
                operations=len(costs['batches']), expectedYields=len(costs['stochastic']),
                **{k: costs[k] for k in ('baseEU', 'baseTicks', 'peakStartupEU', 'furnaceTicks', 'crystalAssemblerAE')}))
    # Only the final scenario has unrestricted throughput.
    require_keys('Assembly line', assemblies, done)
    require_keys('Native assembly line', (p for p in jobs if p.startswith('gtceu:assembly_line/')), done)
    require_keys('Assembly bootstrap', ['assembler/upgrade_zpm_scanner', 'assembler/upgrade_uv_scanner',
                 'fuel_cell_energy_absorption/metallic_hydrogen_charge',
                 'source/holder/optics', 'source/holder/biology', 'source/holder/catalysis',
                 'source/holder/thermodynamics', 'source/holder/interstellar_engineering',
                 'source/holder/computation', 'source/holder/data_storage'], done)
    require_keys('Crystal processing', (p for p in graph['activities'] if p not in graph['records']), done)
    for prefix in ('research/', 'discovery/'):
        require_keys(prefix, (prefix + node for node in graph['research']), known)
    record['withMagic'] = coverage(graph, known, done)
    record['unresolvedCore'], record['magicRecipeGaps'] = unresolved_core(graph, known, done)
    return record


def check(graph, as_json=False):
    report = verify(graph)
    if as_json:
        print(json.dumps(report, indent=2))
        return
    for row in report['milestones']:
        print(f"{row['name']:9} {row['operations']:4} recipes, {row['baseEU']:25} base EU, "
              f"{row['baseTicks']:22} machine ticks, {row['expectedYields']:3} mean yields"
              + (' (magic scenario)' if row['magic'] else ''))
    print('Remaining core recipes', {name: len(paths) for name, paths in report['unresolvedCore'].items()})
    for label in ('survival', 'withMagic'):
        result = report[label]
        print(f"{label} {result['recipes']}/{report['loaded']} recipes, {result['assemblies']} assemblies, "
              f"{result['research']} research, {result['discoveries']} scan targets, "
              f"{result['destinations']} installed destinations")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    parser.add_argument('--check', action='store_true', help='Verify both scenarios and milestone quantities')
    parser.add_argument('--json', action='store_true', help='Emit a machine-readable milestone report with --check')
    parser.add_argument('--magic', action='store_true', help='Supply the nine original magic inputs')
    parser.add_argument('--tier', choices=TIERS)
    parser.add_argument('--bill', type=int)
    parser.add_argument('targets', nargs='*')
    args = parser.parse_args()
    if args.check and (args.targets or args.tier or args.bill is not None or args.magic):
        parser.error('--check selects its own tiers, inputs and quantities')
    if args.json and not args.check:
        parser.error('Use --json with --check')
    if args.bill is not None and (not args.targets or args.bill < 1):
        parser.error('--bill requires a positive quantity and at least one target')
    graph = build(args.stellaris_dev)
    if args.check:
        return check(graph, args.json)
    known, completed = solve(graph, args.tier, args.magic)
    targets = [item if ':' in item or '/' in item else CORE + item for item in args.targets]
    if args.bill:
        print(json.dumps(bill(graph, known, dict.fromkeys(targets, args.bill), expected=True), indent=2))
        return
    print(len(known), 'available,', len(completed), 'completed;', len(graph['recipes']), 'loaded recipes')
    for target in targets:
        print(target, known.get(target, 'BLOCKED'))
        if target not in known:
            blockers(graph, known, target, 8 * 4 ** TIERS.index(args.tier) if args.tier else 2 ** 63 - 1)


if __name__ == '__main__':
    main()
