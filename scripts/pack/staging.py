# SPDX-License-Identifier: MIT
"""Installs the pack into run folders: the pinned downloads, the mods built here and the settings."""
import shutil
import tomllib
import urllib.request
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from typing import NamedTuple
from urllib.parse import quote

from build import build_mods, jar
from pack import pastoral
from workspace import LOCAL, MODS, PACK, digest, replacing, staged_run

CACHE = LOCAL / 'pack-downloads'
RUNS = {'client': 'client', 'data': 'client', 'server': 'server', 'gameTestServer': 'server'}
CLIENT_SETTINGS = {'options.txt', 'config/iris.properties', 'config/particlemuter.json'}


class Pin(NamedTuple):
    metafile: str
    folder: str
    name: str
    side: str
    url: str
    algorithm: str
    hash: str


def read_index():
    """The index entries of the pack's files. Fails if packwiz has not indexed what the files contain now."""
    index = tomllib.loads((PACK / 'index.toml').read_text())
    entries = {entry['file']: entry for entry in index['files']}
    files = {path.relative_to(PACK).as_posix(): path for path in PACK.rglob('*') if path.is_file()}
    changed = files.keys() - {'pack.toml', 'index.toml'} ^ entries.keys()
    changed |= {file for file in files.keys() & entries.keys() if digest(files[file]) != entries[file]['hash']}
    if tomllib.loads((PACK / 'pack.toml').read_text())['index']['hash'] != digest(PACK / 'index.toml'):
        changed.add('index.toml')
    if changed:
        raise ValueError(f'Run packwiz refresh in pack/ first. Changed files: {", ".join(sorted(changed))}')
    return entries


def read_pins(entries):
    pins = []
    for file in (file for file, entry in entries.items() if entry.get('metafile')):
        folder, metafile = file.split('/')
        mod = tomllib.loads((PACK / file).read_text())
        name, download = mod['filename'], mod['download']
        if '/' in name or '\\' in name or not name.endswith('.jar' if folder == 'mods' else '.zip'):
            raise ValueError(f'Unexpected filename in {file}: {name}')
        if folder != 'mods' and mod['side'] != 'client':
            raise ValueError(f'{file} is a pack for clients, so its side must be client.')
        if download.get('mode') == 'metadata:curseforge':
            id = mod['update']['curseforge']['file-id']
            url = f'https://edge.forgecdn.net/files/{id // 1000}/{id % 1000}/{quote(name, safe="")}'
        else:
            url = download['url']
        pins.append(Pin(metafile, folder, name, mod['side'], url, download['hash-format'], download['hash']))
    if repeated := [name for name, count in Counter(pin.name for pin in pins).items() if count > 1]:
        raise ValueError(f'Two pins have the same filename: {", ".join(repeated)}')
    return pins


def download(pin):
    """Brings a file into the cache and checks it, also if it was there already. Returns the problem, if any."""
    cached = CACHE / pin.hash
    try:
        if not cached.exists():
            request = urllib.request.Request(pin.url, headers={'User-Agent': 'pack-staging'})
            with replacing(cached) as pending:
                with urllib.request.urlopen(request, timeout=60) as response, pending.open('wb') as out:
                    shutil.copyfileobj(response, out)
                if digest(pending, pin.algorithm) != pin.hash:
                    raise ValueError('The download does not match its hash.')
        elif digest(cached, pin.algorithm) != pin.hash:
            raise ValueError(f'{cached} does not match its hash. Delete it.')
    except (OSError, ValueError) as error:
        return f'{pin.name} ({pin.url}): {error}'


def install(root, runs, forks=True):
    """Fills the run folders under root and returns the pins used. Forks replace the pins they stand in for."""
    entries = read_index()
    pins = read_pins(entries)
    forks = {mod: jar(mod) for mod in MODS if mod.side} if forks else {}
    replaced = [pin for pin in pins for mod in forks if pin.metafile == mod.replaces]
    for mod in forks:
        if any(pin.metafile == mod.replaces and pin.side != mod.side for pin in replaced):
            raise ValueError(f'{mod.path} is for {mod.side}, but {mod.replaces} is not.')
    pins = [pin for pin in pins if pin not in replaced]
    with ThreadPoolExecutor(8) as pool:
        if problems := [problem for problem in pool.map(download, pins) if problem]:
            raise ValueError('\n'.join(problems))

    def copy(source, target):
        target.parent.mkdir(parents=True, exist_ok=True)
        source.copy(target)

    for run in runs:
        folder, sides = root / run, ('both', RUNS[run])
        # An earlier run may have left older builds, or the pin that a fork replaces.
        for old in [path for mod in MODS if mod.side for path in (folder / 'mods').glob(mod.jar)]:
            old.unlink()
        for pin in replaced:
            (folder / pin.folder / pin.name).unlink(missing_ok=True)
        for pin in pins:
            if pin.side in sides:
                copy(CACHE / pin.hash, folder / pin.folder / pin.name)
        for mod, path in forks.items():
            if mod.side in sides:
                copy(path, folder / 'mods' / path.name)
        if RUNS[run] == 'client' and any(pin.metafile == 'pastoral.pw.toml' for pin in pins):
            pastoral.build(folder / 'resourcepacks/pastoral-compat.zip')
        for file, entry in entries.items():
            client_only = file in CLIENT_SETTINGS or file.startswith('shaderpacks/')
            if entry.get('metafile') or RUNS[run] == 'server' and client_only:
                continue
            if not entry.get('preserve') or not (folder / file).exists():
                copy(PACK / file, folder / file)
    return pins


def stage(build_local=False, forks=True):
    """Installs the pack for core's runs and returns the folder."""
    if build_local:
        build_mods()
    root = staged_run()
    install(root, RUNS, forks)
    print(root)
    return root
