# SPDX-License-Identifier: MIT
"""Copies the ported machines' blockstates, models and client items from core's data run into its resources.

GregTech Modern 8 makes machine models with its own model builders in data runs. The converters write every other
block's and item's resources.
"""
import json
import shutil
import tempfile
from pathlib import Path, PurePosixPath

from port.chemistry import HATCHES, bind_model
from port.common import NAMESPACE, RESOURCES, Outputs
from port.part_art import part_art, templates
from workspace import CORE, LOGS, ROOT, gradle, logged

GENERATED = CORE / 'src/generated'
ASSETS = f'assets/{NAMESPACE}'
MACHINES = f'{ASSETS}/models/block/machine/'
# Core registers these four machines separately and supplies their own model variants.
OWNED_ELSEWHERE = {'me_catalyst_pattern_buffer_v2', 'me_wildcard_pattern_buffer_v2', 'me_teleportation_endpoint',
                   'mana_to_source_converter'} | HATCHES
# Machines with the look of a vanilla block, and how far to turn it. The arrow of a repeater points north, but the
# timer's output is at its back.
VANILLA = {'redstone_timer': ('repeater_1tick', 180), 'crafting_station': ('crafting_table', 0)}
CONTROLLERS = f'{NAMESPACE}:block/controllers/'
STATUS = {'idle': '', 'working': '_active', 'waiting': '_waiting', 'suspend': '_paused'}


def controller_states(model):
    """Read GT's variant and multipart bindings. Part numbering is independent of state."""
    states = {variant['model'].rsplit('/', 1)[-1]: key.removeprefix('recipe_logic_status=')
              for key, variant in model.get('variants', {}).items() if key.startswith('recipe_logic_status=')}
    for part in model.get('multipart', []):
        if state := part.get('when', {}).get('recipe_logic_status'):
            states[part['apply']['model'].rsplit('/', 1)[-1]] = state
    return states


def controller_art(machine, model, state=None):
    """Keep each shell's casing and fitted panels. Replace stock controller markings in every state."""
    textures = model.get('textures', {})
    front = textures.get('overlay_front', '')
    if not front.startswith(('gtceu:block/', f'{NAMESPACE}:block/')):
        return
    if state not in STATUS:
        raise ValueError(f'Missing controller state for {machine}: {state}')
    folder = front.rsplit('/', 1)[0]
    if front.startswith(('gtceu:block/', CONTROLLERS)):
        target = CONTROLLERS + machine
    elif folder in {f'{NAMESPACE}:block/multiblock/general{i}' for i in range(3)} or machine in {
            'large_steam_mixer', 'large_steam_ore_washer', 'steam_separator'}:
        target = f'{NAMESPACE}:block/multiblock/{machine}'
    elif machine in {'lp_steam_vacuum_pump', 'hp_steam_vacuum_pump'}:
        target = f'{NAMESPACE}:block/machines/steam_vacuum_pump'
    elif machine in {'data_export_machine', 'primitive_blast_furnace_hatch'}:
        target = f'{NAMESPACE}:block/machines/{machine}'
    else:
        target = folder
    # GT binds the active art to waiting on the source models. Retain each casing and its fitted sides.
    for face in ('front', 'side', 'top', 'bottom', 'back'):
        slot = f'overlay_{face}'
        if slot in textures:
            sprite = f'{target}/{slot}{STATUS[state]}'
            textures[slot] = sprite
            textures[slot + '_emissive'] = sprite + '_emissive'


def cabinet_item(machine, model):
    """Carry the cabinet's display transform through to inventory. The GT loader only imports the quads."""
    path = RESOURCES / ASSETS / f'models/block/arcade/{machine}.json'
    if path.is_file() and json.loads(path.read_text()).get('parent') == f'{NAMESPACE}:block/arcade/cabinet':
        model['parent'] = f'{NAMESPACE}:block/arcade/{machine}'


def copy():
    root = GENERATED / 'resources'
    names = sorted(path.stem for path in (root / MACHINES).glob('*.json') if path.stem not in OWNED_ELSEWHERE)
    if not names:
        raise ValueError('The data run wrote no machine models.')
    files = []
    for name in names:
        files += [f'{ASSETS}/blockstates/{name}.json', f'{ASSETS}/items/{name}.json',
                  f'{MACHINES}{name}.json', f'{ASSETS}/models/item/{name}.json']
        files += sorted(path.relative_to(root).as_posix() for path in (root / MACHINES / name).rglob('*.json'))
    # Outputs publishes nothing before it has read all files.
    out = Outputs('machine_models')
    states = {}
    for file in files:
        model = bind_model(json.loads((root / file).read_text()))
        path = PurePosixPath(file)
        if path.parent == PurePosixPath(MACHINES):
            states[path.stem] = controller_states(model)
            if path.stem in VANILLA and VANILLA[path.stem][1]:
                model['variants']['']['y'] = VANILLA[path.stem][1]
        elif file.startswith(MACHINES):
            controller_art(path.parent.name, model, states[path.parent.name].get(path.stem))
            if path.name == 'part_0.json':
                part_art(path.parent.name, model)
            if path.name == 'part_0.json' and path.parent.name in VANILLA:
                model = {'parent': f'minecraft:block/{VANILLA[path.parent.name][0]}'}
        elif file.startswith(f'{ASSETS}/models/item/'):
            cabinet_item(path.stem, model)
        out.json(RESOURCES / file, model)
    for name, template in templates().items():
        out.json(RESOURCES / ASSETS / f'models/block/parts/{name}.json', template)
    out.close()
    print(f'{len(names)} machines with {len(out.written)} model files')


def port():
    if GENERATED.exists():
        raise ValueError(f'Remove {GENERATED.relative_to(ROOT)} first. It is the rest of another data run.')
    try:
        logged(gradle('runData'), 'port-data')
        copy()
        shutil.rmtree(GENERATED)
    finally:
        # Core's build would pack these files next to the converted ones. Keep what a failed run wrote for inspection.
        if GENERATED.is_dir() and not GENERATED.is_symlink():
            backup = Path(tempfile.mkdtemp(dir=LOGS, prefix='failed-datagen-')) / 'generated'
            GENERATED.rename(backup)
            print(f'Incomplete generated resources saved under {backup.relative_to(ROOT)}')
