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

CORE = pathlib.Path(sys.argv[1]).resolve()
GENERATED = CORE / 'src/generated/resources'
ASSETS = 'assets/gtoceum_core'


# Machines that core registers outside the ported definitions and ships hand-written files for: the AE2 integration's,
# and the Mana-to-Source Converter, which reuses the Source hatch's overlay.
OWNED_ELSEWHERE = {'me_catalyst_pattern_buffer_v2', 'me_wildcard_pattern_buffer_v2', 'me_teleportation_endpoint',
                   'mana_to_source_converter'}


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
        for machine, vanilla in (('redstone_timer', 'repeater'), ('crafting_station', 'crafting_table')):
            if file.endswith(f'/machine/{machine}/part_0.json'):
                model = {'parent': f'minecraft:block/{vanilla}'}
        outputs.json(CORE / 'src/main/resources' / file, model)
    outputs.close()
    shutil.rmtree(CORE / 'src/generated')
    print(f'{len(names)} machines; {len(outputs.written)} files')


main()
