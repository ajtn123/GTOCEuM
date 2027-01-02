# SPDX-License-Identifier: MIT
"""Ports GTOCore's blocks (GTOBlocks) that need no block class of their own, with their models, loot and tags.

Hermetic casings, coils and cleanroom filters use GregTech Modern 8's templates. A block without a generated model in
GTOCore gets one of core's panel textures. The names come with `dev.ps1 port-names`.
"""
import json
import re

from port.chemistry import bind_equipment, bind_model, equipment
from port.common import (
    ASSETS, CORE_JAVA, GTO_GENERATED, GTO_JAVA, NAMESPACE, RESOURCES, Outputs, gto_json, header)
from port.java import call, chained_calls, statements, string
from workspace import write_changed

# GTOLib's block helpers: the class of the block and core's call. {n} is the helper's n-th argument.
HELPERS = {
    **dict.fromkeys(['createCasingBlock', 'createTwoLayerCasingBlock', 'createSidedCasingBlock',
                     'createCustomModelCasingBlock'], ('Block', 'casing({0})')),
    **dict.fromkeys(['createVoltageTierCasings', 'createTierCasings'], ('Block', 'casing({0}, {3}, {4})')),
    'createGlassCasingBlock': ('TransparentBlock', 'glass({0})'),
    'createTierGlassCasings': ('TransparentBlock', 'glass({0}, GLASSMAP, {3})'),
    **dict.fromkeys(['createActiveCasing', 'createAcceleratorCoil'], ('ActiveBlock', 'active({0})')),
    'createActiveTierCasing': ('ActiveBlock', 'active({0}, {4}, {5})'),
    'createStoneBlock': ('Block', 'stone({0})'),
}
# The block() calls of a plain block: properties stay, the rest is data or done by CoreBlocks.
PLAIN_BLOCK_CALLS = {'properties', 'tag', 'blockstate', 'item', 'simpleItem', 'build', 'register', 'addLayer'}
PLAIN_FACTORIES = {'Block::new', 'RotatedPillarBlock::new'}
# GTOCore's cleanroom filter casings and their filter types in core's CleanroomFilterType
FILTER_TYPES = {'LAW_FILTER_CASING': 'FILTER_CASING_LAW'}
# Capacity variants of Botania's and Ars Nouveau's containers, written by hand in core's integration.magic package
MAGIC_STORAGE = {'LAURERIL_MANA_POOL', 'LARGE_LAURERIL_MANA_POOL', 'STANDARD_LAURERIL_JAR', 'LARGE_LAURERIL_JAR'}
# Far Orbits supplies these blocks, their world generation, drops and block items. It calls Barnarda C Viridia.
FAR_ORBITS = (
    'ceres_stone', 'enceladus_stone', 'ganymede_stone', 'io_stone',
    'pluto_stone', 'saturn_ring_stone', 'titan_stone', 'ceres_grunt',
    'ganymede_grunt', 'io_ash', 'pluto_grunt', 'saturn_ring_grunt',
    'titan_grunt', 'barnarda_c_log', 'barnarda_c_leaves')
STAR_STONES = [f'star_stone_{grade}' for grade in range(1, 13)]  # GlowingBlock.createStarStone()
# Blocks that borrow a vanilla model
NATURAL = {'variation_wood': 'stripped_crimson_hyphae'}

CHANGES = [
    "Moved from com.gtocore to dev.gtoceum.core. Blocks register through GTOCEuM Core's registrate, under "
    "gtoceum_core, in the core's block tab.",
    "GTOLib's block helpers are replaced by CoreBlocks, which follows GregTech Modern 8's block helpers. Names, "
    "blockstates, models, loot tables and tags are data from GTOCore's generated resources, so the Chinese names and "
    'texture paths are not repeated here.',
    "Render layers are left out: 26.1 picks a block's layer from its textures.",
    "Use Chemistry’s entries and resources for its enclosures, glass and pipe casings.",
    "Far Orbits supplies the planetary terrain and Viridia's tree blocks.",
    "Glass casings are TransparentBlocks, as GregTech Modern 8's are.",
    'The Laureril mana pools and source jars are in dev.gtoceum.core.integration.magic.',
]
BODY = '''\
package dev.gtoceum.core.common.data;

import cc.aoii.chemistry.machine.ChemicalEquipment;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.ActiveBlock;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.block.CleanroomFilterType;
import dev.gtoceum.core.common.block.CoilType;
import dev.gtoceum.core.common.block.WirelessTowerUnit;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;
import static dev.gtoceum.core.api.registry.CoreBlocks.*;
import static dev.gtoceum.core.common.block.BlockMap.*;

@SuppressWarnings("unused")
public final class GTOBlocks {

    private GTOBlocks() {}

    static {
        REGISTRATE.creativeModeTab(GTOCreativeModeTabs.BLOCK);
    }

%s

    public static void init() {
        BlockMap.init();
    }
}
'''


def read():
    """Core's declarations, the {block ID: kind of model} table and the blocks that wait for a feature."""
    source = (GTO_JAVA / 'common/data/GTOBlocks.java').read_text()
    declarations, blocks, left_out = [], {}, {}

    def declare(typ, field, block_id, expression, kind='generated'):
        expression = bind_equipment(field, block_id, expression)
        if field not in equipment():
            blocks[block_id] = 'active' if typ == 'ActiveBlock' else kind
        declarations.append(f'    public static final BlockEntry<{typ}> {field} = {expression};')

    # Copper pipes are passive conductors. Thermal endpoints traverse loaded neighbors on demand.
    declare('Block', 'NORMAL_HEAT_PIPE', 'normal_heat_pipe', 'casing("normal_heat_pipe")', 'heat_pipe')
    # An array, which statements() does not match
    blocks.update(dict.fromkeys(STAR_STONES, 'generated'))
    declarations.append(f'    public static final BlockEntry<Block>[] STAR_STONE = starStones({len(STAR_STONES)});')
    for typ, field, init in statements(source, 'BlockEntry'):
        if field in MAGIC_STORAGE or field.lower() in FAR_ORBITS:
            continue
        helper, args, chain = call(init) if re.match(r'\w+\(', init) else ('custom', [], '')
        block_id = string(args[0]) if args and args[0].startswith('"') else field.lower()
        if helper in HELPERS:
            block, expression = HELPERS[helper]
            declare(block, field, block_id, expression.format(*args))
        elif re.fullmatch(r'create(Super)?WirelessEnergy(Transfer)?Unit', helper):
            options = ', '.join(str(word in helper).lower() for word in ('Transfer', 'Super'))
            declare('WirelessTowerUnit', field, block_id, f'wirelessUnit("{block_id}", {args[0]}, {options})')
        elif helper == 'createCleanroomFilter':
            # GTOLib's filter helper takes no arguments: the field names the block and its filter type
            declare('Block', field, block_id,
                    f'cleanroomFilter("{block_id}", CleanroomFilterType.{FILTER_TYPES[field]})', 'filter')
        elif helper == 'createHermeticCasing':
            tier = args[0].removeprefix('GTValues.')
            declare('Block', field, f'{tier.lower()}_hermetic_casing',
                    f'hermetic(GTValues.{tier}, HERMETIC_CASING)', 'hermetic')
        elif helper == 'createCoilBlock':
            name = args[0].removeprefix('CoilType.').lower()
            declare('CoilBlock', field, f'{name}_coil_block', f'coil({args[0]})', 'coil')
        elif helper == 'block' and args[2] == 'ActiveBlock::new' and \
                '.initialProperties(() -> Blocks.IRON_BLOCK)' in chain:
            declare('ActiveBlock', field, block_id, f'active("{block_id}")')
        elif helper == 'block' and args[2] in PLAIN_FACTORIES and set(chained_calls(chain)) <= PLAIN_BLOCK_CALLS:
            properties = re.search(r'\.properties\((.*?)\)\s*\.tag\(', chain, re.S)[1]
            properties = re.sub(r'\s+', ' ', properties).replace('( ', '(').replace(' .', '.')
            declare(typ, field, block_id, f'block("{block_id}", {args[2]},\n            {properties})')
        else:
            left_out.setdefault(typ if helper == 'block' else f'{typ} ({helper})', []).append(field)
    return declarations, blocks, left_out


def models_of(node):
    """The model IDs in a blockstate."""
    if isinstance(node, list):
        return [model for value in node for model in models_of(value)]
    if not isinstance(node, dict):
        return []
    own = [node['model']] if isinstance(node.get('model'), str) else []
    return own + [model for value in node.values() for model in models_of(value)]


def generated_models(model_id, found):
    """Collects a core model and its core parents from GTOCore's generated models. False if one is hand-made."""
    namespace, path = model_id.split(':', 1)
    if namespace != NAMESPACE or model_id in found:
        return True
    file = GTO_GENERATED / f'assets/gtocore/models/{path}.json'
    if not file.exists():
        return False
    model = bind_model(gto_json(file))
    # Use native parents while the legacy perspective and layered casing loaders are unavailable.
    if model.get('loader') == 'forge:separate_transforms' and 'parent' in model.get('base', {}):
        model = {'parent': model['base']['parent']}
    if model.get('loader') == f'{NAMESPACE}:y_layered':
        model = {'parent': 'minecraft:block/cube_all',
                 'textures': {'all': 'gtceu:block/casings/hpca/computer_casing/side'}}
    if unit := re.fullmatch(r'block/(uhv|uev|uiv|uxv|opv|max)_super_wireless_energy(_transfer)?_unit', path):
        casing = f'gtceu:block/casings/voltage/{unit[1]}'
        model = {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
            'bottom': f'{casing}/bottom', 'side': f'{casing}/side',
            'top': 'gtceu:block/casings/hpca/high_power_casing' if unit[2] else f'{casing}/top'}}
    found[model_id] = model
    parent = model.get('parent', '')
    return ':' not in parent or generated_models(parent, found)


def cube(texture):
    return {'parent': 'minecraft:block/cube_all', 'textures': {'all': texture}}


def looks(block_id, kind):
    """(blockstate, {model ID: model}, item model ID, whether core draws the texture) of a block."""
    model = f'{NAMESPACE}:block/{block_id}'
    single = {'variants': {'': {'model': model}}}

    def lit(texture):
        active = model + '_active'
        return ({'variants': {'active=false': {'model': model}, 'active=true': {'model': active}}},
                {model: cube(texture), active: {'parent': 'gtceu:block/cube_2_layer/all',
                                                'textures': {'bot_all': texture, 'top_all': texture + '_bloom'}}})

    if block_id in NATURAL:
        return single, {model: {'parent': 'minecraft:block/' + NATURAL[block_id]}}, model, False
    if kind == 'heat_pipe':
        return single, {model: {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
            'side': 'minecraft:block/copper_block', 'top': 'minecraft:block/chiseled_copper',
            'bottom': 'minecraft:block/chiseled_copper'}}}, model, False
    if kind == 'coil':  # GregTech Modern 8's createCoilModel
        return *lit(f'{NAMESPACE}:block/coil/{block_id}'), model, False
    if kind == 'filter':  # GregTech Modern 8's createCleanroomFilterModel
        return single, {model: cube(f'{NAMESPACE}:block/casings/cleanroom/{block_id}')}, model, False
    if kind == 'hermetic':  # GregTech Modern 8's createHermeticCasingModel
        voltage = f'gtceu:block/casings/voltage/{block_id.removesuffix("_hermetic_casing")}/'
        return single, {model: {'parent': 'gtceu:block/hermetic_casing', 'textures': {
            f'bot_{side}': voltage + side for side in ('bottom', 'side', 'top')}}}, model, False
    state = GTO_GENERATED / f'assets/gtocore/blockstates/{block_id}.json'
    if state.exists():
        blockstate, models = gto_json(state), {}
        if all(generated_models(name, models) for name in models_of(blockstate)):
            item = f'{NAMESPACE}:item/{block_id}'
            if not ((GTO_GENERATED / f'assets/gtocore/models/item/{block_id}.json').exists()
                    and generated_models(item, models)):
                item = models_of(blockstate)[0]
            return blockstate, models, item, False
    texture = f'{NAMESPACE}:block/panels/{block_id}'
    return *(lit(texture) if kind == 'active' else (single, {model: cube(texture)})), model, True


def resources(blocks, out):
    """Writes each block's loot, blockstate and models. Returns the blocks with core's own panel texture."""
    panels = []
    for block_id, kind in blocks.items():
        # GTOCore's default block loot: the block itself
        out.json(RESOURCES / 'data' / NAMESPACE / f'loot_table/blocks/{block_id}.json', {
            'type': 'minecraft:block',
            'pools': [{'bonus_rolls': 0.0, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
                       'entries': [{'type': 'minecraft:item', 'name': f'{NAMESPACE}:{block_id}'}], 'rolls': 1.0}],
            'random_sequence': f'{NAMESPACE}:blocks/{block_id}',
        })
        blockstate, models, item, own = looks(block_id, kind)
        if own:
            panels.append(block_id)
        out.json(ASSETS / f'blockstates/{block_id}.json', blockstate)
        for model_id, model in models.items():
            out.json(ASSETS / 'models' / (model_id.split(':', 1)[1] + '.json'), model)
        out.json(ASSETS / f'items/{block_id}.json', {'model': {'type': 'minecraft:model', 'model': item}})
    return panels


def tags(blocks, out):
    """Copies GTOCore's block tags. Forge's tags become common (c) tags.

    GTOCore's pickaxe-and-wrench casings use GregTech Modern 8's gtceu:mineable/pickaxe_or_wrench, as GregTech's do."""
    tagged = {}
    root = GTO_GENERATED / 'data'
    for path in sorted(root.glob('*/tags/blocks/**/*.json')):
        namespace = path.relative_to(root).parts[0]
        name = path.relative_to(root / namespace / 'tags/blocks').with_suffix('').as_posix()
        tag = {'forge': 'c', 'gtocore': NAMESPACE}.get(namespace, namespace) + ':' + name
        for value in json.loads(path.read_text())['values']:
            owner, block_id = (value if isinstance(value, str) else value['id']).split(':', 1)
            if owner == 'gtocore' and block_id in blocks:
                tagged.setdefault(tag, []).append(block_id)
    pickaxe = set(tagged.pop('minecraft:mineable/pickaxe', []))
    wrench = set(tagged.pop('c:mineable/wrench', []))
    # GregTech Modern 8's filter helper tags its filters pickaxe-or-wrench; GTOCore's data has only the wrench tag
    filters = {block_id for block_id, kind in blocks.items() if kind == 'filter'}
    pickaxe |= filters
    wrench |= filters
    for tag, ids in (('gtceu:mineable/pickaxe_or_wrench', pickaxe & wrench),
                     ('minecraft:mineable/pickaxe', pickaxe - wrench), ('c:mineable/wrench', wrench - pickaxe)):
        if ids:
            tagged[tag] = [block_id for block_id in blocks if block_id in ids]
    extra = {'gtceu:mineable/pickaxe_or_wrench': ['ae_machines', 'source_jars'],
             'minecraft:mineable/pickaxe': ['mana_pools']}
    for tag, ids in sorted(tagged.items()):
        namespace, name = tag.split(':')
        out.json(RESOURCES / 'data' / namespace / f'tags/block/{name}.json', {
            'values': [f'{NAMESPACE}:{block_id}' for block_id in ids]
                      + [f'#{NAMESPACE}:{other}' for other in extra.get(tag, [])]})
    out.json(RESOURCES / 'data' / NAMESPACE / 'tags/item/star_stone.json',
             {'values': [f'{NAMESPACE}:{name}' for name in STAR_STONES]})
    return tagged


def port():
    declarations, blocks, left_out = read()
    changes = CHANGES + [('Wireless tower units store their tier and role. The controller saves the energy. Left out '
                          'until their features:', left_out)]
    write_changed(CORE_JAVA / 'common/data/GTOBlocks.java',
                  header('common/data/GTOBlocks.java', 'port-blocks', changes) + BODY % '\n'.join(declarations))
    out = Outputs('blocks')
    panels = resources(blocks, out)
    tagged = tags(blocks, out)
    out.close()
    print(f'{len(blocks)} blocks, {len(panels)} with core\'s panel textures, '
          f'{sum(map(len, tagged.values()))} tag entries in {len(tagged)} tags')
