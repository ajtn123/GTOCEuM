# SPDX-License-Identifier: MIT
"""The survival graph: the pack's recipes with everything a player can do to get its first inputs, and no gifts.

An activity is repeatable. Raw drops are counted at this boundary.
"""
from collections import defaultdict

from audit.electrochemistry import electrochemistry
from audit.graph import COLORS, CORE, GT, MC, TIERS, exported, group, load, tier_voltage

OW = 'visit/minecraft:overworld'
NETHER = 'visit/minecraft:the_nether'
END = 'visit/minecraft:the_end'


def build(folder=None):
    graph = load(folder)
    data = exported('supply-survival', folder)
    graph['recipes'].extend(data['recipes'])
    for key in ('requirements', 'craftingYields'):
        graph[key].update(data[key])
    graph.update(exported('supply-costs', folder))
    graph.update(stations=data['stations'], tools=data['tools'], sources={}, handTools=set(graph['handTools']),
                 items=set(data['items']), destinations=data['bodies'], environment=[OW])

    def source(name, outputs, *inputs):
        groups = [[value] if isinstance(value, str) else value for value in inputs]
        if name in graph['sources'] or not groups:
            raise ValueError(f'Invalid source {name}')
        graph['sources'][name] = dict(inputs=groups, outputs=sorted(set(outputs)))

    def vanilla(name, names, *inputs):
        source(name, group(MC, names), *inputs)

    # The first activity that makes an item becomes its route, so the order counts.
    overworld(source, vanilla)
    ars(source)
    botania(graph, source)
    nether_and_end(source, vanilla, data.get('nativeOreDrops', {}))
    storage(graph, source)
    mines(data, source)
    flights(graph, data, source)
    electrochemistry(graph, data.get('electrochemistry'))
    stations(graph, source)
    environment(graph, source)
    hosts(graph, source)
    reactor_vessels(graph, source, data.get('steelReactorJobs', ()))
    research(graph, source, folder)
    controllers(graph)
    power(graph, source)
    return graph


def overworld(source, vanilla):
    vanilla('foraging', 'flint stick gravel sand clay_ball dirt sugar_cane cactus kelp bamboo wheat_seeds '
            'oak_sapling dandelion poppy apple pumpkin sweet_berries cocoa_beans lily_pad '
            'brown_mushroom red_mushroom moss_block sea_pickle', OW)
    vanilla('wildflowers', 'allium azure_bluet blue_orchid glow_berries lilac lily_of_the_valley orange_tulip '
            'oxeye_daisy peony pink_petals pink_tulip red_tulip rose_bush spore_blossom sunflower white_tulip '
            'mangrove_propagule', OW)
    vanilla('sniffer', 'torchflower_seeds pitcher_pod', OW, MC + 'brush')
    vanilla('pitcher_crop', 'pitcher_plant', OW, MC + 'pitcher_pod')
    vanilla('beach_treasure', 'heart_of_the_sea nautilus_shell', OW, GT + 'flint_shovel')
    vanilla('warm_ocean', 'bubble_coral fire_coral brain_coral horn_coral tube_coral', OW, 'source/silk_touch')
    vanilla('mangrove', 'mangrove_log mangrove_roots', MC + 'mangrove_propagule', GT + 'flint_axe')
    vanilla('milking', 'milk_bucket', OW, MC + 'bucket')
    vanilla('wither_rose', 'wither_rose', MC + 'nether_star')
    trees = 'spruce birch jungle acacia dark_oak cherry pale_oak'.split()
    source('forest', [MC + tree + '_sapling' for tree in trees], OW)
    source('logs', [MC + tree + '_log' for tree in trees], OW, GT + 'flint_axe')
    vanilla('bees', 'honey_bottle', OW, MC + 'glass_bottle')
    vanilla('farming', 'wheat carrot potato beetroot beetroot_seeds melon_slice egg', OW)
    vanilla('shearing', 'honeycomb vine fern large_fern tall_grass azalea_leaves flowering_azalea_leaves '
            'mangrove_leaves', OW, MC + 'shears')
    vanilla('lush_caves', 'big_dripleaf', OW)
    vanilla('frogs', 'ochre_froglight verdant_froglight pearlescent_froglight', OW, NETHER)
    vanilla('snow', 'snowball', OW, GT + 'flint_shovel')
    vanilla('animals', 'feather leather rabbit_hide white_wool ink_sac chicken beef porkchop mutton '
            'cod salmon pufferfish tropical_fish rabbit rabbit_foot', OW)
    vanilla('hostile_drops', 'string bone rotten_flesh gunpowder spider_eye ender_pearl slime_ball '
            'phantom_membrane glow_ink_sac', OW)
    # Easy Villagers lets a player pick up a living, awake villager with an empty hand.
    source('villager_pickup', ['easy_villagers:villager'], OW)
    source('knife', [CORE + 'plant_fiber'], OW, 'farmersdelight:flint_knife')
    source('wood', [MC + 'oak_log', GT + 'rubber_log', GT + 'rubber_sapling', GT + 'sticky_resin'],
           OW, GT + 'flint_axe')
    vanilla('stone', 'cobblestone cobbled_deepslate granite diorite andesite coal tuff calcite sandstone '
            'pointed_dripstone', OW, [MC + 'wooden_pickaxe', GT + 'flint_pickaxe'])
    vanilla('surface_mining', 'raw_iron raw_copper amethyst_shard', OW, MC + 'stone_pickaxe')
    vanilla('deep_mining', 'raw_gold redstone lapis_lazuli diamond emerald', OW, MC + 'iron_pickaxe')
    source('chests', [GT + 'copper_coin'], OW)
    vanilla('ancient_city', 'echo_shard', OW, MC + 'iron_pickaxe')
    vanilla('silk_touch', 'ice packed_ice blue_ice grass_block iron_ore sculk_catalyst sculk sculk_sensor '
            'sculk_shrieker', OW, 'source/silk_touch')
    source('enchanting', ['source/silk_touch'], MC + 'enchanting_table', MC + 'lapis_lazuli', MC + 'diamond_pickaxe')
    # Table enchantments go on books, and Overworld loot holds the two vanilla curses. Ingredients that ask for one
    # enchantment share this item ID.
    source('enchanted_books', [MC + 'enchanted_book'], OW, MC + 'enchanting_table', MC + 'lapis_lazuli', MC + 'book')
    source('furnace_fuel', ['source/furnace_fuel'], [MC + 'oak_planks', MC + 'coal'])
    # Wild crops grow in the Overworld. Planted rice ripens into panicles. A knife cuts ham from pigs, smoked if
    # the pig burns.
    source('wild_crops', group('farmersdelight:', 'cabbage cabbage_seeds onion tomato tomato_seeds rice'), OW)
    source('rice_paddy', ['farmersdelight:rice_panicle'], OW, 'farmersdelight:rice', 'fluid/minecraft:water')
    source('ham', group('farmersdelight:', 'ham smoked_ham'), OW, 'farmersdelight:flint_knife', MC + 'flint_and_steel')


def ars(source):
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


def botania(graph, source):
    # The recipe export carries the native apothecary, daisy, infusion, altar and terra plate inputs.
    # Fertilizer and Endoflame fuel are repeatable activities rather than recipe serializers.
    # Floral Fertilizer grows a random colour out of all sixteen.
    source('botania_flowers', [f'botania:{color}_mystical_flower' for color in COLORS], OW, 'botania:fertilizer')
    source('tall_flowers', [f'botania:{color}_double_flower' for color in COLORS],
           'botania:white_mystical_flower', MC + 'bone_meal')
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
    source('convert_nightmare_fuel', ['extrabotany:spirit_fuel'], OW, 'extrabotany:nightmare_fuel',
           ['extrabotany:pedestal_livingrock', 'extrabotany:pedestal_calcite'])
    # The Ego fight uses the Gaia arena. A Pedestal ringed by four Natura Pylons charges the Nature Orb's
    # 200,000 energy for the summon. The fight always drops a Pandora's Box, which always holds a Hero Medal.
    source('ego', ['extrabotany:pandoras_box'], OW, 'minecraft:beacon', 'minecraft:iron_block', 'botania:gaia_pylon',
           'extrabotany:nature_orb', ['extrabotany:pedestal_livingrock', 'extrabotany:pedestal_calcite'],
           'botania:natura_pylon', 'minecraft:diamond_sword', 'minecraft:diamond_chestplate')
    source('open_pandoras_box', ['extrabotany:hero_medal'], 'extrabotany:pandoras_box')
    fill = 'activity/fill_gjallar_horn'
    graph['recipes'].append(dict(path=fill, inputs=[['masterfulbotany:gjallar_horn_empty']],
                                 outputs=['masterfulbotany:gjallar_horn_full']))
    graph['stations'][fill] = [['masterfulbotany:yggdrasil_branch'], ['source/botania_mana']]
    graph['quantities'][fill] = [1]
    graph['craftingYields'][fill] = 1
    # A Wither Aconite drains the star it is fed. Gaia II drops the tablet for a player who drank from the horn.
    source('wither_aconite', ['masterfulbotany:faded_nether_star'], 'masterfulbotany:wither_aconite',
           MC + 'nether_star')
    source('gaia_guardian_ii', ['masterfulbotany:fimbultyr_tablet', 'botania:dice'], OW,
           'masterfulbotany:gjallar_horn_full', 'botania:gaia_ingot', MC + 'beacon', MC + 'iron_block',
           'botania:gaia_pylon', MC + 'diamond_sword', MC + 'diamond_chestplate')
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
    for made, template, base in (('gaia_hammer', 'botania:gaia_ingot', 'extrabotany:terrasteel_hammer'),
                                 ('excalibur', 'botania:dreamwood_twig', 'botania:terra_sword'),
                                 ('achilles_shield', 'extrabotany:orichalcos_ingot', 'extrabotany:terrasteel_shield')):
        source('smith_' + made, ['extrabotany:' + made], template, base, 'extrabotany:hero_medal')
    source('enter_alfheim', ['visit/masterfulbotany:alfheim'], CORE + 'elven_portal', 'masterfulbotany:kvasir_mead',
           'masterfulbotany:mjoellnir', *group('botania:', 'king_key flugel_eye infinite_fruit thor_ring odin_ring '
           'loki_ring'), *group('extrabotany:', 'excalibur failnaught rhein_hammer achilles_shield void_archives'))
    # One prize in 189. Hero Medals buy the bags by the fifty.
    source('open_vier_bag', ['extrabotany:void_archives'], 'extrabotany:vier_reward_bag')


def nether_and_end(source, vanilla, native_ores):
    for name in ('water', 'lava'):
        source(name, ['fluid/' + MC + name, MC + name + '_bucket'], OW, MC + 'bucket')
    source('portal', [MC + 'obsidian'], MC + 'diamond_pickaxe', 'fluid/minecraft:water', 'fluid/minecraft:lava')
    otherside = ['visit/world_of_silence:otherside', 'world_of_silence:echo_grass']
    if 'world_of_silence:otherside' not in native_ores:
        otherside.append('world_of_silence:resonant_quarz')
    source('otherside', otherside,
           'world_of_silence:otherside', MC + 'diamond_pickaxe', MC + 'echo_shard')
    source('warden', ['apothic_enchanting:warden_tendril'], OW, MC + 'echo_shard')
    source('apotheosis_drops', ['apotheosis:gem'], OW, MC + 'iron_pickaxe')
    source('affix_salvage', group('apotheosis:', 'timeworn_fabric mysterious_scrap_metal luminous_crystal_shard '
           'arcane_sands godforged_pearl'), 'apotheosis:salvaging_table', END)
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
    if MC + 'the_nether' not in native_ores:
        vanilla('ancient_debris', 'ancient_debris', NETHER, MC + 'diamond_pickaxe')
    vanilla('nether_resources', 'netherrack quartz glowstone_dust magma_block soul_sand '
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
    source('capturing_villager', [MC + 'villager_spawn_egg'], OW, MC + 'enchanting_table',
           MC + 'lapis_lazuli', MC + 'iron_sword')
    source('recycler_salvage', [CORE + 'zero_point_module_fragments'], CORE + 'recycler', CORE + 'scrap_box', 'power/3')
    source('capturing_wilden', group('ars_nouveau:', 'wilden_hunter_se wilden_guardian_se wilden_stalker_se'),
           'ars_nouveau:wilden_horn', MC + 'enchanting_table', MC + 'lapis_lazuli')


def storage(graph, source):
    # Natural Overworld meteorites are disabled. The seven brush rewards are alternatives in a
    # repeatable Ancient World loot table. Access requires the complete 3x3 reactor.
    source('ancient', ['visit/' + CORE + 'ancient_world'], OW, CORE + 'ancient_reactor_core',
           MC + 'diamond_block', GT + 'steel_block')
    # The transporter charges above 480 EU/t. The block on top of it picks the world.
    for world, block in [('void', 'obsidian'), ('flat', 'crying_obsidian')]:
        source('transport_' + world, ['visit/' + CORE + world], OW, CORE + 'void_transporter', 'power/3', MC + block)
    source('archaeology', group('ae2:', 'silicon_press logic_processor_press engineering_processor_press '
                                        'calculation_processor_press fluix_upgrade_smithing_template '
                                        'certus_quartz_crystal fluix_crystal'),
           'visit/' + CORE + 'ancient_world', MC + 'brush')
    source('entro', ['extendedae:entro_crystal'], 'extendedae:entro_seed', 'ae2:fluix_block')
    source('sky_stone', ['ae2:sky_stone_block'], 'visit/' + CORE + 'ancient_world', MC + 'diamond_pickaxe')
    source('vibration', ['source/ae_power'], 'ae2:vibration_chamber', 'source/furnace_fuel')
    source('me_supply', ['source/ae_power'], CORE + 'me_grid_supply', 'source/power')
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


def mines(data, source):
    for level, tools in data.get('nativeOreDrops', {}).items():
        for tool, drops in tools.items():
            source(f'mine/{level}/{tool}', drops, 'visit/' + level, tool)
    for level, blocks in data['ores'].items():
        # Overworld iron and copper can be mined with stone. Require an iron pick for the wider vein catalog.
        drops = {key for values in blocks.values() for key in values}
        source('mine/' + level, drops, 'visit/' + level, MC + 'iron_pickaxe')
        source('silk/' + level, blocks, 'visit/' + level, 'source/silk_touch')
    # Pockets, feature bands and fringes are hand-mined even when absent from miner targets.
    for level, blocks in data.get('specialOres', {}).items():
        for block, ore in blocks.items():
            source(f'mine/{level}/{block}', [ore['drop']], 'visit/' + level, ore['tool'])
        source(f'silk/{level}/special', blocks, 'visit/' + level, 'source/silk_touch')
    for level, drops in data['fluids'].items():
        source('drill/' + level, drops, 'visit/' + level, GT + 'mv_fluid_drilling_rig', 'source/power')


def flights(graph, data, source):
    launch = group('stellaris:', 'rocket rocket_launch_pad space_suit_helmet space_suit_chestplate '
                   'space_suit_leggings space_suit_boots space_suit_oxygen_module_tier_1 fluid_cell')
    launch += ['fluid/gtceu:oxygen', GT + 'mv_scanner']
    specials = {'saturn_ring': 'debris_deflector', 'solar_surface': 'thermal_radiation_shield'}
    source('earth_orbit', ['visit/stellaris:earth_orbit'], *launch, CORE + 'rocket_drive_1',
           graph['drives']['1']['fuel'])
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
        # The terrain drops Far Orbits' selector. The similarly named Core dust is a different item.
        if level == 'stellaris_far_orbits:saturn_ring' and level + '_grunt' in graph['items']:
            source('ring_surface', [level + '_grunt'], 'visit/' + level)
    source('barnarda_forest', ['stellaris_far_orbits:barnarda_c_log'],
           'visit/stellaris_far_orbits:barnarda_c', GT + 'flint_axe')
    # Reports predating specialOres only checked the Tartarite feature's Silk Touch route.
    if 'specialOres' not in data and 'stellaris_far_orbits:solar_surface' in data['bodies']:
        source('solar_ore', [CORE + 'tartarite_ore'], 'visit/stellaris_far_orbits:solar_surface', 'source/silk_touch')


def stations(graph, source):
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
    for host in group(CORE, 'orbital_smelting_facility orbital_fine_materials_factory '
                            'orbital_nanoprecision_processing_chamber space_drone_dock space_bio_research_module '
                            'space_3d_printer'):
        key = 'station/' + host
        source(key, [key], 'source/station', host)
        for hosts in graph['hosts'].values():
            if host in hosts:
                hosts[key] = hosts.pop(host)


def environment(graph, source):
    source('explosion', ['source/explosion'], MC + 'tnt', MC + 'flint_and_steel')
    source('cold_contact', ['source/cold_contact'], CORE + 'heat_hatch', 'fluid/gtceu:liquid_helium')
    source('heater', ['source/heater'], CORE + 'heater', 'source/furnace_fuel')
    source('electric_heat', ['source/heater', 'source/electric_heater'], CORE + 'electric_heater', 'power/1')
    # Earth orbit and the Solar Surface supply the two natural gravity conditions. A vacuum pump
    # is also usable beside a single-block host before any orbital infrastructure is available.
    source('orbit', ['source/zero_gravity'] + [f'vacuum/{i}' for i in range(1, 5)], 'visit/stellaris:earth_orbit')
    source('gravity', ['source/strong_gravity'], 'visit/stellaris_far_orbits:solar_surface')
    source('pump/steam', ['vacuum/1', 'source/running_pump'], CORE + 'lp_steam_vacuum_pump',
           GT + 'bronze_huge_fluid_pipe', 'source/steam')
    source('pump/hp', ['vacuum/1', 'vacuum/2', 'source/running_pump'], CORE + 'hp_steam_vacuum_pump',
           GT + 'bronze_huge_fluid_pipe', 'source/steam')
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


def hosts(graph, source):
    # The engraving slot requires 16 copies of the output. It cannot establish the first circuit.
    graph['hosts'][GT + 'circuit_assembler'].pop(CORE + 'large_steam_circuit_assembler', None)
    # Pair each machine with its actual energy source before treating hosts as alternatives.
    # A bronze steam machine accepts up to LV, with twice the normal duration (SimpleSteamMachine).
    graph['poweredHosts'] = {}
    types = {job['machine'] for job in graph['requirements'].values() if job['voltage'] > 0}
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


def reactor_ports(lined):
    """One reproducible layout per tier. A separate 1x hatch carries each fluid in a single charge."""
    ports = dict.fromkeys(group(GT, 'maintenance_hatch mv_input_bus mv_output_bus'), 1)
    ports[GT + 'mv_input_hatch'] = 3
    # Chloroplatinic acid and dietoxythiophene each return four different fluids at HV.
    ports[GT + 'mv_output_hatch'] = 3 if lined else 2
    if lined:
        ports[GT + 'hv_energy_input_hatch'] = 1
        ports[GT + 'hv_input_hatch'] = 2
        ports[GT + 'hv_output_hatch'] = 1
    else:
        ports[GT + 'mv_energy_input_hatch'] = 1
    return ports


def reactor_fluids(graph, lined):
    """Fit one rated charge, reserving a distinct 1x tank for each feed and each product."""
    parts = reactor_ports(lined)
    capacity = {}
    for side in ('input', 'output'):
        # FluidHatchPartMachine.getTankCapacity scales its 8-bucket base by 2**tier.
        capacity[side + 's'] = [8000 << tier for tier, name in ((3, 'hv'), (2, 'mv'))
                                for _ in range(parts.get(f'{GT}{name}_{side}_hatch', 0))]
    host = 'reactor/lined' if lined else 'reactor/steel'
    limit = tier_voltage('HV' if lined else 'MV')
    checked = 0
    for path, hosts in graph.get('jobHosts', {}).items():
        job = graph['requirements'][path]
        if host not in hosts or job['voltage'] > limit:
            continue
        for side, tanks in capacity.items():
            amounts = sorted((slot['quantity'] for slot in job[side] if slot['choices'][0].startswith('fluid/')),
                             reverse=True)
            if len(amounts) > len(tanks) or any(need > tank for need, tank in zip(amounts, tanks)):
                raise ValueError(f'{host} cannot fit {path} {side}: {amounts} mB in {tanks}')
        checked += 1
    return dict(tanks=capacity, checked=checked)


def reactor_vessels(graph, source, steel_jobs):
    """Only a completed vessel can run a large reactor recipe. Older exports predate the steel shell."""
    machine = GT + 'large_chemical_reactor'
    hosts = graph['hosts'].get(machine, {})
    if machine not in hosts:
        return
    jobs = {path for path, job in graph['requirements'].items() if job['machine'] == machine}
    steel = set(steel_jobs)
    if unknown := steel - jobs:
        raise ValueError(f'Unknown steel reactor jobs: {sorted(unknown)[:5]}')
    coils = sorted(graph['coils'])
    source('reactor/lined', ['reactor/lined'], machine, GT + 'inert_machine_casing', GT + 'ptfe_pipe_casing',
           coils, *reactor_ports(True), 'power/3')
    if steel:
        # Partially relined reactors keep their steel rating until the last exposed part is replaced.
        source('reactor/steel', ['reactor/steel'], machine, group(GT, 'solid_machine_casing inert_machine_casing'),
               group(GT, 'steel_pipe_casing ptfe_pipe_casing'), coils, *reactor_ports(False), 'power/2')
    # Leave the Plant and Complex as independent hosts. A steel-capable job also accepts a full lining.
    lined = {host: tier for host, tier in hosts.items() if host not in (machine, GT + 'connected_texture_test')}
    lined['reactor/lined'] = hosts[machine]
    either = {**lined, 'reactor/steel': hosts[machine]}
    graph['jobHosts'] = {path: either if path in steel else lined for path in jobs}


def research(graph, source, folder=None):
    data = exported('supply-scans', folder)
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
           'gregtech_chemistry:hsss_borosilicate_glass', 'fluid/gtceu:pcb_coolant')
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
    holder('catalysis', 'catalysis', 256, 'gregtech_chemistry:catalyst_hatch',
           'gregtech_chemistry:catalyst_base', CORE + 'chemical_plant')
    holder('interstellar_engineering', 'interstellar_engineering', 512, CORE + 'space_elevator',
           CORE + 'engineered_data_module', 'visit/stellaris:moon')
    holder('optics', 'optical', 65536, CORE + 'beam_access_hatch',
           activity('beam_guided_computation_testing/optical_computing_channel'))
    holder('biology', 'biology', 4096, CORE + 'space_bio_research_module',
           activity('bio_research/contaminated_petri_dish1'))


def controllers(graph):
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

    def high_current(machine, demand):
        # The multiblock checks its recipe tier before considering total input power. Above MAX, use a
        # MAX input or boost an OpV input with a second OpV hatch (dual chamber mode 2). The large
        # autoclave and bath only accept energy hatches. Wireless hatches above 64 A are laser parts.
        lasers = machine in group(CORE, 'quantum_force_transformer dimensionally_transcendent_plasma_forge '
                                        'suprachronal_assembly_line')
        for index in (TIERS.index('OpV'), TIERS.index('MAX')):
            tier = TIERS[index].lower()
            for n in range(1, 13):
                amps = 4 ** n
                if amps > 64 and not lasers:
                    break
                if 8 * 4 ** index * amps < demand:
                    continue
                choices = [item for item in (f'{GT}{tier}_energy_input_hatch_{amps}a',
                                             f'{CORE}{tier}_wireless_input_hatch_{amps}a')
                           if item in graph['items']]
                if not choices:
                    continue
                if tier == 'max':
                    yield from choices
                else:
                    pair = f'power/opv/{amps}a'
                    if pair not in graph['sources']:
                        # A standard hatch can supply the second socket, or build the high-current one twice.
                        source(pair, [pair], [GT + 'opv_energy_input_hatch', *choices], choices)
                    yield pair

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
                gates.append(list(high_current(req['machine'], demand)))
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
