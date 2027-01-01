# SPDX-License-Identifier: MIT
"""Pack the companion without Node or Pastoral. Only the optional gallery uses Node."""
import json
import subprocess
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile, ZipInfo

from workspace import LOGS, ROOT, replacing

SOURCE = ROOT / 'resources/pastoral-compat'


def build(target):
    if not (SOURCE / 'pack.mcmeta').is_file():
        raise ValueError('Missing Pastoral Compat. Run git submodule update --init resources/pastoral-compat.')
    names = ['pack.mcmeta', 'pack.png', 'LICENSE', 'NOTICE.md']
    # Fusion mounts its override folder as a second resource pack. Ordinary
    # clients keep the single-tile artwork under assets/.
    names += [path.relative_to(SOURCE).as_posix() for root in ('assets', 'fusion/assets')
              for path in (SOURCE / root).rglob('*')
              if path.suffix in ('.json', '.png', '.mcmeta', '.properties')]
    with replacing(target) as pending, ZipFile(pending, 'w') as archive:
        for name in sorted(names):
            entry = ZipInfo(name, date_time=(2000, 1, 1, 0, 0, 0))  # Equal files give an equal archive.
            entry.compress_type = ZIP_STORED if name.endswith('.png') else ZIP_DEFLATED
            archive.writestr(entry, (SOURCE / name).read_bytes())


def pastoral_compat(gallery=False):
    target = LOGS / 'pastoral-compat.zip'
    build(target)
    print(target)
    if gallery:
        from audit.mineral_art import examples
        page = LOGS / 'pastoral-compat.html'
        subprocess.run(['node', '--v8-pool-size=1', 'draw.mjs', '--check', '--catalog', page], cwd=SOURCE,
                       input=json.dumps(examples(SOURCE)), text=True, encoding='utf-8', check=True)
        print(page)
