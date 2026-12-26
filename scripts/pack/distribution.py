# SPDX-License-Identifier: MIT
"""Runs and packages the pack from new, clean folders. A player's files never get into an archive."""
import json
import subprocess
import tempfile
import tomllib
from pathlib import Path, PurePosixPath
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

import licenses
from build import build_mods, check_core_jar, core_jar
from pack import staging
from workspace import LOCAL, PACK, ROOT, digest, gradle, logged, replacing

STATE = '.gtoceum-managed.json'
BINARY_DIRS = {'mods', 'resourcepacks', 'shaderpacks'}
ARCHIVES = {'launcher': 'pack.mrpack', 'client': 'pack-full.zip', 'server': 'pack-server.zip'}


def is_binary(key):
    """Shader option sidecars are text settings, so player edits should survive refreshes."""
    return key.split('/')[0] in BINARY_DIRS and not (
        key.startswith('shaderpacks/') and key.endswith('.zip.txt'))


def files(folder):
    return {path.relative_to(folder).as_posix(): path for path in sorted(folder.rglob('*')) if path.is_file()}


def managed_path(client, key):
    rel = PurePosixPath(key)
    if (not rel.parts or rel.parts[0] not in BINARY_DIRS | {'config', 'options.txt'}
            or '..' in rel.parts or '\\' in key or ':' in key or rel.as_posix() != key):
        raise ValueError(f'Invalid managed path: {key}')
    target = client / key
    if target.resolve() != client.resolve() / key:
        raise ValueError(f'Refusing to update linked file: {target}')
    return target


def sync_client(source, profile):
    """Updates a player's profile. Keeps settings the player has changed and files that did not come from here."""
    client = profile / 'client'
    client.mkdir(parents=True, exist_ok=True)
    state = profile / STATE
    old = json.loads(state.read_text()) if state.exists() else {}
    new = {}
    for key, path in files(source).items():
        target = managed_path(client, key)
        current = digest(target) if target.exists() else None
        binary = is_binary(key)
        if current and not binary and (key in ('options.txt', 'config/iris.properties') or current != old.get(key)):
            continue
        new[key] = digest(path)
        if new[key] != current:
            with replacing(target) as pending:
                path.copy(pending)
    for key in old.keys() - new.keys():
        if is_binary(key):
            target = managed_path(client, key)
            if target.is_file() and digest(target) == old[key]:
                target.unlink()
    with replacing(state) as pending:
        pending.write_text(json.dumps(new, indent=2))


def add(archive, key, path):
    archive.write(path, key, compress_type=ZIP_STORED if path.suffix in ('.jar', '.zip') else ZIP_DEFLATED)


def add_launcher_files(archive, directory, pins):
    """Lists the pinned downloads in a Modrinth index and adds all other files as overrides."""
    meta = tomllib.loads((PACK / 'pack.toml').read_text())
    urls = {f'{pin.folder}/{pin.name}': pin.url for pin in pins}
    downloads = []
    client, server = files(directory / 'client'), files(directory / 'server')
    for key in sorted(client.keys() | server.keys()):
        path = client.get(key) or server[key]
        if key in client and key in server and digest(path) != digest(server[key]):
            raise ValueError(f'Client and server have a different {key}')
        if key in urls:
            env = {side: 'required' if key in entries else 'unsupported'
                   for side, entries in (('client', client), ('server', server))}
            downloads.append(dict(path=key, hashes={name: digest(path, name) for name in ('sha1', 'sha512')}, env=env,
                                  downloads=[urls[key]], fileSize=path.stat().st_size))
        else:
            side = 'server-' if key not in client else 'client-' if key not in server else ''
            add(archive, f'{side}overrides/{key}', path)
    index = dict(formatVersion=1, game='minecraft', name=meta['name'], versionId=meta['version'],
                 dependencies=meta['versions'], files=downloads)
    archive.writestr('modrinth.index.json', json.dumps(index, indent=2), compress_type=ZIP_DEFLATED)


def export(directory, pins, target):
    folders = ('client', 'server') if target == 'launcher' else (target,)
    pinned = {pin.name for pin in pins}
    built = {path.name: path for folder in folders for path in files(directory / folder).values()
             if path.suffix in ('.jar', '.zip') and path.name not in pinned}
    licenses.check([path for path in built.values() if path.suffix == '.jar'])
    notice = licenses.notice(built.values())
    output = ROOT / ARCHIVES[target]
    with replacing(output) as pending, ZipFile(pending, 'w') as archive:
        if target == 'launcher':
            add_launcher_files(archive, directory, pins)
        else:
            for key, path in files(directory / target).items():
                add(archive, key, path)
        archive.writestr('overrides/NOTICE.md' if target == 'launcher' else 'NOTICE.md', notice,
                         compress_type=ZIP_DEFLATED)
    print(f'Created {output} ({output.stat().st_size / 1048576:.1f} MiB)')


def pack(target='launcher'):
    LOCAL.mkdir(exist_ok=True)
    build_mods()
    with tempfile.TemporaryDirectory(dir=LOCAL, prefix='stage-') as folder:
        directory = Path(folder)
        pins = staging.install(directory, ('client', 'server'))
        logged(gradle('jar', f'-Pgame_run_root={directory}'), 'build-core')
        check_core_jar()
        for side in ('client', 'server'):
            core_jar().copy_into(directory / side / 'mods')
        export(directory, pins, target)


def play(fresh=False):
    LOCAL.mkdir(exist_ok=True)
    build_mods()
    profile = Path(tempfile.mkdtemp(prefix='play-fresh-', dir=LOCAL)) if fresh else LOCAL / 'play-modern'
    with tempfile.TemporaryDirectory(dir=LOCAL, prefix='stage-') as folder:
        staging.install(Path(folder), ['client'])
        sync_client(Path(folder) / 'client', profile)
    print(f'Launching {profile / "client"}')
    return subprocess.call(gradle('runClient', f'-Pgame_run_root={profile}'), cwd=ROOT)
