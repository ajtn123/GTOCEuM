# SPDX-License-Identifier: MIT
"""Checks the generated worlds, travel and a factory's restart on a server that is thrown away afterwards."""
import re
import shutil
import tempfile
from pathlib import Path
from zipfile import ZipFile

from verify.instances import copy_server, require, staged_pack
from workspace import gradle, logged

SEED = 271828
RESULTS = ('Space sample ', 'Natural Saturn Ring meteorite', 'Space worlds failed', 'Space flight passed',
           'Command travel passed', 'Alfheim round trip', 'ME endpoint passed', 'Physical Quantum Bridge passed',
           'ME bootstrap passed', 'Equipped quantum terminal passed', 'ExtendedAE connector passed',
           'Starcore ME cell verified', 'Space station and elevator passed')


def restore_factory_backup(server, restored, text):
    """Unpacks the factory's FTB backup into another, empty server."""
    match = re.search(r'Scheduled factory backup ([0-9-]+\.zip)', text)
    if not match:
        raise ValueError('FTB Backups did not archive the completed factory')
    for folder in ('mods', 'config'):
        shutil.copytree(server / folder, restored / folder)
    for name in ('eula.txt', 'server.properties'):
        (server / name).copy_into(restored)
    world = restored / 'world'
    world.mkdir()
    with ZipFile(server / 'ftbbackups3' / match[1]) as backup:
        for entry in backup.infolist():
            name = entry.filename.replace('\\', '/')  # The archiver uses backslashes on Windows.
            if not name.startswith('world/') or name.endswith('/'):
                continue
            path = (restored / name).resolve()
            if not path.is_relative_to(world.resolve()):
                raise ValueError(f'Unexpected backup path {name}')
            path.parent.mkdir(parents=True, exist_ok=True)
            with backup.open(entry) as source, path.open('xb') as target:
                shutil.copyfileobj(source, target)
    if not (world / 'level.dat').is_file() or (world / 'gtoceum-factory-ready.txt').read_text() != 'ready':
        raise ValueError('The backup lacks the level data or the finished factory')


def verify_space(seed=SEED, start_only=False, restore_backup=False, reuse=False, build_local=False, timeout_scale=1):
    if not -(1 << 63) <= seed < (1 << 63):
        raise ValueError('A world seed has 64 bits.')
    name = ('verify-start' if start_only else 'verify-space') + (f'-{seed}' if seed != SEED else '')

    def run_server(root, suffix, passed, *properties, results=()):
        text = logged(gradle('runServer', f'-Pgame_run_root={root}', *properties), name + suffix)
        for line in text.splitlines():
            if any(marker in line for marker in (passed, *results)):
                print(line.split(']: ')[-1])
        require(text, f'local/dev/{name}{suffix}.log', passed)
        return text

    run = staged_pack(reuse, build_local)
    with tempfile.TemporaryDirectory(dir=run, prefix='world-check-') as folder:
        server = Path(folder) / 'server'
        copy_server(run, server, 'server-port=0', f'level-seed={seed}', timeout_scale=timeout_scale)
        if start_only:
            run_server(folder, '', 'Survival start passed', '-Pverify_start=true', results=['Survival start '])
            return
        if restore_backup:
            (server / 'config/ftbbackups3-server.json5').write_text(
                '{"auto": true, "backup_timer": 1, "only_if_players_online": false, "notify_admins_only": true}\n')
        text = run_server(folder, '', 'Space worlds passed', '-Pverify_space=true',
                          f'-Pverify_backup={str(restore_backup).lower()}', results=RESULTS)
        restart = ('Factory restart passed', '-Pverify_space=true', '-Pverify_restart=true')
        run_server(folder, '-restart', *restart)
        if restore_backup:
            fresh = Path(folder) / 'restored'
            restore_factory_backup(server, fresh / 'server', text)
            run_server(fresh, '-restored', *restart)
