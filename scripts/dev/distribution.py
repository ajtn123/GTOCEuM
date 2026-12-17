# SPDX-License-Identifier: MIT
"""Build from clean staging trees. Player files are never inputs to an archive."""
import hashlib
import json
import shutil
import subprocess
import tempfile
import tomllib
from pathlib import Path, PurePosixPath
from urllib.parse import urlsplit
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

from workflow import GRADLE, HERE, ROOT, WRAPPER, check_jar, core_jar, logged

LOCAL = ROOT / 'local'
PACK = ROOT / 'pack'
STATE = '.gtoceum-managed.json'
BINARY_DIRS = {'mods', 'resourcepacks', 'shaderpacks'}


def digest(path, algorithm='sha256'):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, algorithm).hexdigest()


def build_runtime():
    # GregTech embeds ModularUI. Core compiles against both publications and the AE2 fork.
    specs = json.loads((HERE.parent / 'local-mods.json').read_text(encoding='utf-8'))
    projects = [('mods/modularui', 'publishToMavenLocal')]
    for spec in specs:
        project = spec['project']
        task = 'publishToMavenLocal' if project == 'mods/gregtech-modern' else spec['task']
        projects.append((project, task))
    for project, task in projects:
        path = ROOT / project
        if not (path / WRAPPER).is_file():
            raise ValueError(f'Missing {project}. Run git submodule update --init --recursive.')
        logged([str(path / WRAPPER), '-p', str(path), '--console=plain', task], 'build-' + path.name)


def stage(directory, package):
    build_runtime()
    logged(['pwsh', '-NoProfile', '-File', 'scripts/stage-pack.ps1', '-CleanRoot', str(directory)], 'stage-pack')
    if package:
        logged([*GRADLE, 'jar', f'-Pgame_run_root={directory}'], 'build-core')
        check_jar()
        for side in ('client', 'server'):
            shutil.copyfile(core_jar(), directory / side / 'mods' / core_jar().name)


def files(folder):
    return {f.relative_to(folder).as_posix(): f for f in sorted(folder.rglob('*')) if f.is_file()}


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
    client = profile / 'client'
    client.mkdir(parents=True, exist_ok=True)
    state = profile / STATE
    old = json.loads(state.read_text(encoding='utf-8')) if state.exists() else {}
    new = {}
    for key, src in files(source).items():
        target = managed_path(client, key)
        current = digest(target) if target.exists() else None
        binary = key.split('/')[0] in BINARY_DIRS
        # Keep player settings and pre-existing configs. Refresh defaults only while unmodified.
        if current and not binary and (key in ('options.txt', 'config/iris.properties') or current != old.get(key)):
            continue
        new[key] = digest(src)
        if new[key] != current:
            target.parent.mkdir(parents=True, exist_ok=True)
            with tempfile.NamedTemporaryFile(dir=target.parent, delete=False) as out:
                tmp = Path(out.name)
            try:
                shutil.copyfile(src, tmp)
                tmp.replace(target)
            finally:
                tmp.unlink(missing_ok=True)
    for key in old.keys() - new.keys():
        if key.split('/')[0] not in BINARY_DIRS:
            continue
        target = managed_path(client, key)
        if target.is_file() and digest(target) == old[key]:
            target.unlink()
    pending = state.with_suffix('.tmp')
    pending.write_text(json.dumps(new, indent=2), encoding='utf-8')
    pending.replace(state)


def add(archive, key, src):
    compression = ZIP_STORED if src.suffix in ('.jar', '.zip') else ZIP_DEFLATED
    archive.write(src, key, compress_type=compression)


def modrinth(archive, directory):
    meta = tomllib.loads((PACK / 'pack.toml').read_text(encoding='utf-8'))
    index = dict(formatVersion=1, game='minecraft', name=meta['name'], versionId=meta['version'],
                 dependencies=meta['versions'], files=[])
    pins = {}
    for folder in sorted(BINARY_DIRS):
        for pin in (PACK / folder).glob('*.pw.toml'):
            spec = tomllib.loads(pin.read_text(encoding='utf-8'))
            url = spec['download'].get('url', '')
            if urlsplit(url).hostname == 'cdn.modrinth.com' and url.startswith('https://'):
                pins[folder + '/' + spec['filename']] = url
    client, server = files(directory / 'client'), files(directory / 'server')
    for key in sorted(client.keys() | server.keys()):
        src = client.get(key) or server[key]
        if key in client and key in server and digest(src) != digest(server[key]):
            raise ValueError(f'Conflicting common file: {key}')
        if key in pins:
            env = {side: 'required' if key in entries else 'unsupported'
                   for side, entries in [('client', client), ('server', server)]}
            hashes = {algo: digest(src, algo) for algo in ('sha1', 'sha512')}
            index['files'].append(dict(path=key, hashes=hashes, env=env,
                                       downloads=[pins[key]], fileSize=src.stat().st_size))
        else:
            # Local builds and non-Modrinth files stay in the personal archive.
            prefix = 'server-' if key not in client else 'client-' if key not in server else ''
            add(archive, prefix + 'overrides/' + key, src)
    archive.writestr('modrinth.index.json', json.dumps(index, indent=2), compress_type=ZIP_DEFLATED)


def export(directory, output, side):
    # Replace the last usable archive only after the new central directory is complete.
    with tempfile.NamedTemporaryFile(dir=output.parent, delete=False) as stream:
        pending = Path(stream.name)
    try:
        with ZipFile(pending, 'w') as archive:
            if side == 'modrinth':
                modrinth(archive, directory)
            else:
                for key, src in files(directory / side).items():
                    add(archive, key, src)
        pending.replace(output)
    finally:
        pending.unlink(missing_ok=True)
    print(f'Created {output} ({output.stat().st_size / 1048576:.1f} MiB)')


def run(args):
    LOCAL.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=LOCAL, prefix='stage-') as tmp:
        directory = Path(tmp) / 'run'
        stage(directory, args.command == 'pack')
        if args.command == 'pack':
            side = 'modrinth' if args.modrinth else 'server' if args.server else 'client'
            names = {'client': 'pack.zip', 'server': 'pack-server.zip', 'modrinth': 'pack.mrpack'}
            export(directory, ROOT / names[side], side)
            return
        profile = Path(tempfile.mkdtemp(prefix='play-fresh-', dir=LOCAL)) if args.fresh else LOCAL / 'play-modern'
        sync_client(directory / 'client', profile)
    print(f'Launching {profile / "client"}', flush=True)
    return subprocess.call([*GRADLE, 'runClient', f'-Pgame_run_root={profile}'], cwd=ROOT)
