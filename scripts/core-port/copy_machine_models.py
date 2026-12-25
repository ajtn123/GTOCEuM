"""Copies the ported machines' blockstates, models and client items from core's data run into its resources.

Usage: python copy_machine_models.py <GTOCEuM core/ directory>
Run `./gradlew runData` in core/ first. GregTech Modern 8 makes machine models with its own model builders in data
runs, so the core's data run writes them; the port scripts write every other block's and item's resources. This
script copies the files of the machines the ported definitions register into src/main/resources, then removes the
data run's output, which core's build would otherwise pack next to the script-written files.
"""
# SPDX-License-Identifier: MIT
import json
import pathlib
import shutil
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from java_source import Outputs  # noqa: E402
sys.path.insert(0, str(pathlib.Path(__file__).parents[1]))
from port.part_art import part_art, templates  # noqa: E402

CORE = pathlib.Path(sys.argv[1]).resolve()
GENERATED = CORE / 'src/generated/resources'
ASSETS = 'assets/gtoceum_core'


# Core registers these four machines separately and supplies their own model variants.
OWNED_ELSEWHERE = {'me_catalyst_pattern_buffer_v2', 'me_wildcard_pattern_buffer_v2', 'me_teleportation_endpoint',
                   'mana_to_source_converter'}


def controller_art(machine, model):
    """Give distinct controllers their own face sets. Voltage tiers keep the same symbols."""
    textures = model.get('textures', {})
    front = textures.get('overlay_front', '')
    if not front.startswith('gtoceum_core:block/'):
        return
    folder = front.rsplit('/', 1)[0]
    if folder in {f'gtoceum_core:block/multiblock/general{i}' for i in range(3)} or machine in {
            'large_steam_mixer', 'large_steam_ore_washer', 'steam_separator'}:
        target = f'gtoceum_core:block/multiblock/{machine}'
    elif machine in {'lp_steam_vacuum_pump', 'hp_steam_vacuum_pump'}:
        target = 'gtoceum_core:block/machines/steam_vacuum_pump'
    elif machine in {'data_export_machine', 'primitive_blast_furnace_hatch'}:
        target = f'gtoceum_core:block/machines/{machine}'
    else:
        return
    for key, value in textures.items():
        if value.startswith(folder + '/overlay_'):
            textures[key] = target + value[len(folder):]


def cabinet_item(machine, model):
    """Carry the cabinet's display transform through to inventory. The GT loader only imports the quads."""
    path = CORE / 'src/main/resources' / ASSETS / 'models/block/arcade' / f'{machine}.json'
    if path.is_file() and json.loads(path.read_text(encoding='utf-8')).get('parent') == 'gtoceum_core:block/arcade/cabinet':
        model['parent'] = f'gtoceum_core:block/arcade/{machine}'


def machine_names():
    """The machines the data run made models for: every machine the ported definitions register."""
    return sorted(p.stem for p in (GENERATED / ASSETS / 'models/block/machine').glob('*.json')
                  if p.stem not in OWNED_ELSEWHERE)


def main():
    if not GENERATED.exists():
        sys.exit('No data run output: run ./gradlew runData in core/ first')
    names = machine_names()
    if not names:
        sys.exit('The data run wrote no machine models: check that ./gradlew runData succeeded')
    files = []
    for name in names:
        files += [f'{ASSETS}/blockstates/{name}.json', f'{ASSETS}/items/{name}.json',
                  f'{ASSETS}/models/block/machine/{name}.json', f'{ASSETS}/models/item/{name}.json']
        parts = GENERATED / ASSETS / 'models/block/machine' / name
        files += [p.relative_to(GENERATED).as_posix() for p in sorted(parts.rglob('*.json'))] if parts.exists() else []
    for file in files:
        if not (GENERATED / file).exists():
            sys.exit(f'The data run wrote no {file}')
    # Publish changes only after checking all generated files.
    outputs = Outputs(CORE, 'copy_machine_models')
    for file in files:
        model = json.loads((GENERATED / file).read_text(encoding='utf-8'))
        if file.startswith(f'{ASSETS}/models/block/machine/'):
            part = pathlib.PurePosixPath(file)
            controller_art(part.parent.name, model)
            if part.name == 'part_0.json':
                part_art(part.parent.name, model)
        elif file.startswith(f'{ASSETS}/models/item/'):
            cabinet_item(pathlib.PurePosixPath(file).stem, model)
        for machine, vanilla in (('redstone_timer', 'repeater'), ('crafting_station', 'crafting_table')):
            if file.endswith(f'/machine/{machine}/part_0.json'):
                model = {'parent': f'minecraft:block/{vanilla}'}
        outputs.json(CORE / 'src/main/resources' / file, model)
    for name, template in templates().items():
        outputs.json(CORE / 'src/main/resources' / ASSETS / f'models/block/parts/{name}.json', template)
    outputs.close()
    shutil.rmtree(CORE / 'src/generated')
    print(f'{len(names)} machines; {len(outputs.written)} files')


if __name__ == '__main__':
    main()
