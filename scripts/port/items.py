# SPDX-License-Identifier: MIT
"""Ports GTOCore's items (GTOItems) that need no item class of their own, with their models and tags.

Item definitions and tags are data here. GregTech's tags, which GTOCore names in its code, come from GregTech Modern
8's CustomTags. The names come with `dev.ps1 port-lang`.
"""
import json
import re

from port.common import (
    ASSETS, CORE_JAVA, GREGTECH_JAVA, GTO_GENERATED, GTO_JAVA, NAMESPACE, RESOURCES, Outputs, gto_json, header)
from port.java import argument, call, snake, statements, string
from port.mineralogy import rename_vein_essences
from workspace import write_changed

TIERS = ['ULV', 'LV', 'MV', 'HV', 'EV', 'IV', 'LuV', 'ZPM', 'UV', 'UHV', 'UEV', 'UIV', 'UXV', 'OpV', 'MAX']
SIMPLE_HELPERS = {'register', 'registerLang', 'registerCustomModel', 'registerTexture'}
# The item() builder calls of a plain item: properties stay, tags become data and models are data.
PLAIN_BUILDER_CALLS = {'properties', 'tag', 'model', 'noop', 'register'}
COLORS = {
    'dark_green': 'darkGreen', 'golden': 'golden', 'purplish_red': 'purplishRed',
    'dark_purplish_red': 'darkPurplishRed', 'full_color': 'fullColor', 'white_blue': 'whiteBlue',
}

CORE_ITEMS = 'dev.gtoceum.core.api.registry.CoreItems.'
# Items with a behavior: the call that registers each
COMPONENT_ITEMS = {
    'WIRELESS_CHARGER_COVER': 'chargerCover("{id}")',
    **dict.fromkeys(['AIR_VENT', 'STEAM_PUMP', 'HEAT_INTERFACE', 'HEAT_DETECTOR_COVER'], 'utilityCover("{id}")'),
    **dict.fromkeys(['COVER_INSPECTOR', 'GRASS_HARVESTER'], 'fieldTool("{id}")'),
    **dict.fromkeys(['ULV_ELECTRIC_PUMP', 'ULV_FLUID_REGULATOR', 'ULV_CONVEYOR_MODULE', 'ULV_ROBOT_ARM'],
                    CORE_ITEMS + 'ulvCover("{id}")'),
    **{f'{tier}_DRONE': CORE_ITEMS + f'drone("{{id}}", GTValues.{tier})' for tier in ('HV', 'EV', 'IV')},
    'DRONE_ULTIMATE_BATTERY': CORE_ITEMS + 'battery("{id}", GTValues.UHV, 4_800_000_000_000L)',
    **dict.fromkeys(['WREATH', 'MAGNETIZED_MANA_COOKIE'],
                    'dev.gtoceum.core.integration.magic.MagicFoods.register("{id}")'),
}
PLAIN = 'item("{id}")'
UNSTACKABLE = 'builder("{id}").properties(p -> p.stacksTo(1)).register()'
PLAIN_ITEMS = {
    # Reusable circuit ingredient. Flight behavior is separate.
    'HYPERDIMENSIONAL_DRONE': UNSTACKABLE,
    **dict.fromkeys(['MAX_ROBOT_ARM', 'MAX_CONVEYOR_MODULE', 'MAX_ELECTRIC_PUMP', 'INFINITY_SINGULARITY',
                     'COSMIC_SINGULARITY', 'STOPGAP_MEASURES'], PLAIN),
    # GTOCore's DataItemBehavior(true): the format and capacity of GregTech's TOOL_DATA_MODULE, for use as data media
    **dict.fromkeys(['OPTICAL_DATA_STICK', 'NEURAL_MATRIX', 'ATOMIC_ARCHIVES', 'OBSIDIAN_MATRIX',
                     'CLOSED_TIMELIKE_CURVE_GUIDANCE_UNIT', 'MICROCOSM'],
                    'builder("{id}").properties(p -> p.component(GTDataComponents.DATA_ITEM, '
                    'new DataItem(true, 256))).register()'),
}
# Items that core declares apart from GTOCore's statements
OWN_ITEMS = [
    # A crafting component of the normal preset. The organ equipment is outside this registry.
    ('TIER_0_HEART', 'tier_0_heart', PLAIN),
    # Deeper and Darker is absent. Keep the intermediate that its replacement recipes share.
    ('REINFORCED_ECHO_SHARD', 'reinforced_echo_shard', PLAIN),
    # GTOCore colors this name with a moving gradient. The rarity colors it here.
    ('PHILOSOPHERS_STONE', 'philosophers_stone', 'builder("{id}").properties(p -> p.rarity(Rarity.EPIC)).register()'),
]
# Early travel uses roads.
SKIPPED = {'PHILOSOPHERS_STONE', 'TRAVEL_STAFF'}

CHANGES = [
    "Moved from com.gtocore to dev.gtoceum.core. Items register through GTOCEuM Core's registrate, under "
    'gtoceum_core.',
    "GTOLib's item helpers are replaced by CoreItems. Names, models and tags are data from GTOCore's generated "
    'resources, so the Chinese names, texture paths and tags are not repeated here.',
    "Vein essences and algae are declared by their item IDs. GTOLib's registerCircuits is CoreItems.circuits.",
    "Tooltip lines use translatable components; GTOLib's StringUtils colours are TextStyles stand-ins.",
    'Item.Properties.defaultDurability is durability in 26.1.',
    'The Gelid Cryotheum and Blazing Pyrotheum buckets are declared with their fluids, in GTOFluids.',
]
BODY = '''\
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.common.item.datacomponents.DataItem;

import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import dev.gtoceum.core.api.lang.TextStyles;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;
import static dev.gtoceum.core.api.registry.CoreItems.*;

@SuppressWarnings("unused")
public final class GTOItems {

    private GTOItems() {}

    static {
        REGISTRATE.creativeModeTab(GTOCreativeModeTabs.ITEM);
    }

    public static void init() {}

%s
}
'''


def tooltip(supplier):
    """Converts a GTOCore tooltip supplier to translatable components."""
    text = re.sub(r'\s+', ' ', supplier)
    text = re.sub(r'I18n\.get\("gtocore\.([\w.]+)"', r'Component.translatable("gtoceum_core.\1"', text)
    text = re.sub(r'StringUtils\.(\w+)\(', lambda m: f'TextStyles.{COLORS[m[1]]}(', text)
    # Component.literal(<translatable>) is the translatable itself
    text = re.sub(r'Component\.literal\((Component\.translatable\(.*\))\)\.withStyle', r'\1.withStyle', text)
    if 'I18n' in text or 'StringUtils' in text:
        raise ValueError(f'Unconverted tooltip: {supplier}')
    return text


def circuit_tooltip(body):
    """A circuit's tooltip line for its tier."""
    text = tooltip(body).replace('"gtocore.', '"gtoceum_core.')
    # Component.literal(<styled component>) is the styled component itself
    return re.sub(r'^Component\.literal\((TextStyles\.\w+\(.*\))\)$', r'\1', text)


class Items:
    def __init__(self):
        custom_tags = (GREGTECH_JAVA / 'data/recipe/CustomTags.java').read_text()
        self.gregtech_tags = {name: f'gtceu:{path}' for name, path in re.findall(
            r'TagKey<Item> (\w+) = TagUtil\.createModItemTag\("([^"]+)"\)', custom_tags)}
        self.declarations, self.ids, self.tags, self.left_out = [], [], {}, {}

    def declare(self, field, item_id, expression, kind='Item'):
        self.ids.append(item_id)
        self.declarations.append(f'    public static final ItemEntry<{kind}> {field} = '
                                 f'{expression.replace("{id}", item_id)};')

    def tag(self, item_id, constant):
        self.tags.setdefault(self.gregtech_tags[constant.removeprefix('CustomTags.')], []).append(item_id)

    def add(self, kind, field, helper, args, chain):
        """Declares an item, or returns False for one that waits for a feature."""
        item_id = string(args[0]) if args and args[0].startswith('"') else ''
        if kind == 'SlotBoostingItems':
            self.declare(field, item_id, 'slotEnhancer("{id}")')
        elif field.endswith('_POWER_AMPLIFIERS'):
            tier = field.split('_')[0].replace('LUV', 'LuV')
            self.declare(field, item_id, f'amplifier("{{id}}", GTValues.{tier})', 'ComponentItem')
        elif kind == 'HeatInsulationArmorItem':
            slot = field.removeprefix('HEAT_INSULATION_')
            self.declare(field, item_id,
                         f'insulation("{{id}}", net.minecraft.world.item.equipment.ArmorType.{slot})')
            part = {'HELMET': 'head', 'CHESTPLATE': 'chest', 'LEGGINGS': 'leg', 'BOOTS': 'foot'}[slot]
            self.tags.setdefault(f'minecraft:{part}_armor', []).append(item_id)
        elif kind == 'UpgradeModuleItem':
            self.declare(field, item_id, f'upgrade("{{id}}", {str(field == "SPEED_UPGRADE_MODULE").lower()})')
        elif helper == 'registerRotor':
            self.declare(field, item_id, CORE_ITEMS + f'rotor("{{id}}", {args[2]})', 'ComponentItem')
        elif field in COMPONENT_ITEMS:
            self.declare(field, item_id, COMPONENT_ITEMS[field], 'ComponentItem')
            if field == 'DRONE_ULTIMATE_BATTERY':
                self.tag(item_id, 'UHV_BATTERIES')
        elif field.endswith('_MAX_BATTERY') and (
                battery := re.search(r'createRechargeableBattery\(Long.MAX_VALUE, (?:GTValues\.)?(\w+)\)', chain)):
            self.declare(field, item_id, CORE_ITEMS + f'battery("{{id}}", GTValues.{battery[1]})', 'ComponentItem')
        elif field in PLAIN_ITEMS:
            self.declare(field, item_id, PLAIN_ITEMS[field])
        elif kind in ('DataCrystalItem', 'DiscItem', 'DimensionDataItem') and helper == 'item':
            self.declare(field, item_id, UNSTACKABLE)
        elif kind != 'Item':
            return False
        elif helper == 'item' and len(args) == 2 and set(re.findall(
                r'\.(\w+)\(', re.sub(r'\(p -> .*?\)\)', '', chain))) <= PLAIN_BUILDER_CALLS:
            for constant in re.findall(r'\.tag\(([\w.]+)\)', chain):
                self.tag(item_id, constant)
            if properties := argument(chain, '.properties('):
                properties = properties.replace('.defaultDurability(', '.durability(')
                self.declare(field, item_id, f'builder("{{id}}")\n            .properties({properties}).register()')
            else:
                self.declare(field, item_id, PLAIN)
        elif chain:
            return False
        elif helper in SIMPLE_HELPERS:
            self.declare(field, item_id, PLAIN)
        elif helper == 'registerEssence':
            self.declare(field, item_id + '_essence', PLAIN)
        elif helper in ('registerAlgae', 'registerAlgaeFiber'):
            suffix = '_fiber' if helper == 'registerAlgaeFiber' else ''
            self.declare(field, snake(args[0].removeprefix('Algae.')) + suffix, PLAIN)
        elif helper == 'registerTooltip':
            self.declare(field, item_id, f'item("{{id}}", {tooltip(args[2])})')
        elif helper == 'registerCircuit':
            self.tag(item_id, args[2])
            self.declare(field, item_id, f'item("{{id}}", {tooltip(args[3])})')
        else:
            return False
        return True

    def add_series(self, source, field, helper, args, chain):
        """Declares an array of items, one per tier or kind, or returns False."""
        if helper == 'registerIndustrialComponents':
            rows = []
            for kind in re.findall(r'"(\w+)"', re.search(r'IndustrialComponents = \{([^}]+)', source)[1]):
                row = [f'{kind}_industrial_components_{size}' for size in ('small', 'medium', 'large')]
                self.ids += row
                rows.append('            { ' + ', '.join(f'item("{name}")' for name in row) + ' }')
            self.declarations.append('    @SuppressWarnings("unchecked")\n'
                                     f'    public static final ItemEntry<Item>[][] {field} = '
                                     '(ItemEntry<Item>[][]) new ItemEntry<?>[][] {\n' + ',\n'.join(rows) + '\n    };')
            return True
        # GTOLib's registerCircuits: <name>_<tier> for each tier, in GregTech's circuit tag of that tier
        tiers = helper == 'registerCircuits' and len(args) == 4 and not chain and re.fullmatch(
            r'GTValues\.tiersBetween\(GTValues\.(\w+), GTValues\.(\w+)\)', args[2].strip())
        if not tiers:
            return False
        name = string(args[0])
        for tier in TIERS[TIERS.index(tiers[1]):TIERS.index(tiers[2]) + 1]:
            self.ids.append(f'{name}_{tier.lower()}')
            self.tag(f'{name}_{tier.lower()}', f'{tier}_CIRCUITS')
        parameter, body = re.fullmatch(r'\s*(\w+)\s*->\s*(.*)', args[3], re.S).groups()
        self.declarations.append(f'    public static final ItemEntry<Item>[] {field} = circuits("{name}", '
                                 f'GTValues.{tiers[1]}, GTValues.{tiers[2]},\n            {parameter} -> '
                                 f'{circuit_tooltip(body)});')
        return True

    def read(self):
        source = rename_vein_essences((GTO_JAVA / 'common/data/GTOItems.java').read_text())
        # Some plain items are declared without the usual final modifier.
        source = source.replace('public static ItemEntry<Item> ', 'public static final ItemEntry<Item> ')
        for field, item_id, expression in OWN_ITEMS:
            self.declare(field, item_id, expression)
        for entry, add in (('ItemEntry', self.add),
                           (r'ItemEntry<(?:.+?)>(?:\[\])+', lambda _, *item: self.add_series(source, *item))):
            for kind, field, init in statements(source, entry):
                # Fluids register their buckets and WirelessReceivers its whole series, including MAX.
                if field in SKIPPED or kind == 'BucketItem' or field.startswith('WIRELESS_ENERGY_RECEIVE_COVER_'):
                    continue
                helper, args, chain = call(init) if re.match(r'\w+\(', init) else ('custom', [], '')
                if not add(kind, field, helper, args, chain):
                    self.left_out.setdefault(kind if helper == 'item' else f'{kind} ({helper})', []).append(field)


def models(ids, out):
    names = set(ids)
    items, definitions = ASSETS / 'models/item', ASSETS / 'items'
    flat = 'minecraft:item/generated'

    def define(item_id, **options):
        out.json(definitions / f'{item_id}.json',
                 {'model': {'type': 'minecraft:model', 'model': f'{NAMESPACE}:item/{item_id}'} | options})

    # The sprite compiler draws these in-house. Keep definitions here with the other generated items.
    effects = {'neutron_coin', 'cosmic_singularity', 'entangled_singularity', 'eternity_catalyst',
               'infinity_catalyst', 'spacetime_catalyst', *(f'combined_singularity_{index}' for index in range(16))}
    if effects - names:
        raise ValueError(f'Unregistered effect items: {sorted(effects - names)}')
    # Extra client models are composited behind the existing GT forms when models are baked.
    for glow in ('white', 'quantum', 'cosmic', 'chaos', 'neutron', 'star', 'infinite', 'magmatter',
                 'astral', 'asteroid', 'radioactive'):
        out.json(items / f'halo/{glow}.json',
                 {'parent': flat, 'textures': {'layer0': f'{NAMESPACE}:item/effects/halo_{glow}'}})
        define(f'halo/{glow}')
    # GT resolves the material family before its parent and supplies material tint on layer zero.
    for form in ('dust', 'dust_small', 'dust_tiny', 'ingot', 'foil', 'nugget', 'plate', 'plate_double',
                 'rod', 'rod_long', 'wire_fine'):
        out.json(items / f'material_sets/cosmic/{form}.json', {'parent': flat, 'textures': {
            'layer0': f'{NAMESPACE}:item/effects/cosmic_base/{form}',
            'layer1': f'{NAMESPACE}:item/effects/cosmic/{form}'}})
    # GT resolves a prefix not supplied by its material family against the root dull icon set.
    # Preserve tint layers using the nearest installed material shapes.
    dull = RESOURCES / 'assets/gtceu/models/item/material_sets/dull'
    forms = {
        'gem': 'artificial_gem', 'gem_chipped': 'crystal_seed', 'gem_flawed': 'catalyst', 'plate': 'mxene',
        'plate_double': 'carbon_fiber_mesh membrane_electrode', 'plate_dense': 'field_generator_casing',
        'ingot': 'motor_enclosure', 'ingot_double': 'piston_housing', 'rod': 'carbon_fiber',
        'wire_fine': 'carbon_fibres', 'round': 'coin', 'lens': 'emitter_base sensor_casing', 'ring': 'pump_barrel',
        'foil': 'curved_plate flake', 'dust': 'milled', 'dust_small': 'nanites', 'dust_pure': 'mxene_precursor',
        'gear_small': 'superconductor_base', 'gear': 'target_base',
    }
    for parent, prefixes in forms.items():
        for name in prefixes.split():
            out.json(dull / f'{name}.json', {'parent': f'gtceu:item/material_sets/dull/{parent}'})
    # Keep the isotope tint on the payload, with an independent casing for each target material.
    for name in ('beryllium_target', 'stainless_steel_target', 'zirconium_carbide_target', 'particle_source',
                 'breeder_rod'):
        texture = f'{NAMESPACE}:item/isotopes/{name}'
        out.json(dull / f'{name}.json', {'parent': texture})
        out.json(items / f'isotopes/{name}.json',
                 {'parent': flat, 'textures': {'layer0': texture, 'layer1': texture + '_frame'}})

    # These use Core's own palette and geometry. The cookie keeps GT's second, magnetic layer.
    artwork = {'air_vent', 'heat_interface', 'heat_detector_cover', 'grass_harvester', 'cover_inspector',
               'hv_drone', 'ev_drone', 'iv_drone', 'drone_ultimate_battery', 'tier_0_heart', 'data_disc',
               'wreath', 'stopgap_measures', 'magnetized_mana_cookie', 'reinforced_echo_shard',
               'steam_pump', 'wireless_charger_cover', 'speed_upgrade_module', 'energy_upgrade_module',
               'optical_data_stick', 'slot_enhancer', 'ulv_robot_arm', 'ulv_electric_pump', 'ulv_fluid_regulator',
               'ulv_conveyor_module', 'ulv_electric_motor', 'ulv_electric_piston'}
    artwork.update(name for name in ids if name.startswith('heat_insulation_') or
                   name.endswith(('_power_amplifiers', '_dish')) or '_industrial_components_' in name)
    # WirelessReceivers registers these separately. The same IDs select their mounted plates in Core.
    receivers = [f'{tier.lower()}_{amps}wireless_energy_receive_cover' for tier in TIERS[1:] for amps in ('', '4a_')]
    artwork.update(receivers)
    for item_id in ids + receivers:
        target = items / f'{item_id}.json'
        if item_id.endswith('_kinetic_rotor'):
            tint = {'wood': 0xB88354, 'iron': 0xEEEEEE, 'steel': 0x95B1C5, 'carbon': 0x555565}[item_id.split('_')[0]]
            out.json(target, {'parent': flat, 'textures': {'layer0': 'gtceu:item/material_sets/dull/rotor'}})
            define(item_id, tints=[{'type': 'minecraft:constant', 'value': tint}])
            continue
        model = GTO_GENERATED / f'assets/gtocore/models/item/{item_id}.json'
        if item_id.endswith('_vein_essence'):
            sprite = item_id.removesuffix('_essence')
            out.json(target, {'parent': flat, 'textures': {'layer0': f'{NAMESPACE}:item/essence/{sprite}'}})
        elif item_id in artwork or item_id in effects or not model.exists():
            layers = {'layer0': f'{NAMESPACE}:item/' + ('effects/' if item_id in effects else '') + item_id}
            if item_id == 'magnetized_mana_cookie':
                layers['layer1'] = 'gtceu:item/material_sets/magnetic/magnetic_overlay'
            out.json(target, {'parent': 'minecraft:item/handheld' if item_id == 'grass_harvester' else flat,
                              'textures': layers})
        else:
            out.json(target, gto_json(model))
        define(item_id)


def tags(ids, tagged, out):
    names = set(ids)
    own = GTO_GENERATED / 'data/gtocore/tags/items'
    for path in sorted(own.rglob('*.json')):
        values = [rename_vein_essences(value.removeprefix('gtocore:'))
                  for value in json.loads(path.read_text())['values']
                  if isinstance(value, str) and value.startswith('gtocore:')]
        if values := [value for value in values if value in names]:
            name = path.relative_to(own).with_suffix('').as_posix()
            tagged.setdefault(f'{NAMESPACE}:{name}', []).extend(values)
    for tag, item_ids in sorted(tagged.items()):
        namespace, name = tag.split(':')
        out.json(RESOURCES / 'data' / namespace / f'tags/item/{name}.json',
                 {'values': [f'{NAMESPACE}:{item_id}' for item_id in item_ids]})


def port():
    items = Items()
    items.read()
    changes = CHANGES + [('Research data is stored on the five data crystals by the scanner. Left out until their '
                          'features:', items.left_out)]
    write_changed(CORE_JAVA / 'common/data/GTOItems.java',
                  header('common/data/GTOItems.java', 'port-items', changes) + BODY % '\n'.join(items.declarations))
    out = Outputs('items')
    models(items.ids, out)
    tags(items.ids, items.tags, out)
    out.close()
    print(f'{len(items.ids)} items, {sum(map(len, items.tags.values()))} tag entries in {len(items.tags)} tags')
