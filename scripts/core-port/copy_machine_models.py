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
import re
import shutil
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from java_source import Outputs  # noqa: E402

CORE = pathlib.Path(sys.argv[1]).resolve()
GENERATED = CORE / 'src/generated/resources'
ASSETS = 'assets/gtoceum_core'


def machine_names():
    call = re.compile(r'\bmultiblock\("([a-z0-9_]+)"')
    names = set()
    for path in (CORE / 'src/main/java/dev/gtoceum/core/common/data').rglob('*.java'):
        names |= set(call.findall(path.read_text(encoding='utf-8')))
    return sorted(names)


def main():
    if not GENERATED.exists():
        sys.exit('No data run output: run ./gradlew runData in core/ first')
    outputs = Outputs(CORE, 'copy_machine_models')
    names = machine_names()
    for name in names:
        files = [f'{ASSETS}/blockstates/{name}.json', f'{ASSETS}/items/{name}.json',
                 f'{ASSETS}/models/block/machine/{name}.json', f'{ASSETS}/models/item/{name}.json']
        parts = GENERATED / ASSETS / 'models/block/machine' / name
        files += [p.relative_to(GENERATED).as_posix() for p in sorted(parts.rglob('*.json'))] if parts.exists() else []
        for file in files:
            source = GENERATED / file
            if not source.exists():
                sys.exit(f'The data run wrote no {file}')
            outputs.json(CORE / 'src/main/resources' / file, json.loads(source.read_text(encoding='utf-8')))
    outputs.close()
    shutil.rmtree(CORE / 'src/generated')
    print(f'{len(names)} machines; {len(outputs.written)} files')


main()
