# SPDX-License-Identifier: MIT
"""Checks the license files of the JARs built here and writes the notice for archives. See docs/LICENSING.md."""
import io
import json
import re
import subprocess
import tomllib
from fnmatch import fnmatch
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
METADATA = 'META-INF/neoforge.mods.toml'
NOTICE = 'META-INF/NOTICE.md'
TEXTS = 'META-INF/LICENSES/'


def license_field(archive):
    return tomllib.loads(archive.read(METADATA).decode('utf-8'))['license']


def inner_jars(jar):
    for entry in sorted(jar.namelist()):
        if entry.startswith('META-INF/jarjar/') and entry.endswith('.jar'):
            with ZipFile(io.BytesIO(jar.read(entry))) as inner:
                yield entry.rsplit('/', 1)[1], inner


def missing(jar):
    """Lists the license files that a mod's JAR lacks. The mods inside it need their own."""
    entries = set(jar.namelist())
    if NOTICE not in entries:
        return [NOTICE]
    notice = jar.read(NOTICE).decode('utf-8')
    texts = {entry.removeprefix(TEXTS) for entry in entries if entry.startswith(TEXTS)}
    ids = {re.sub('-(only|or-later)$', '', word) for word in re.findall(r'[\w.-]+', license_field(jar))} - {'AND', 'OR'}
    if 'LGPL-3.0' in ids:
        ids.add('GPL-3.0')  # The LGPL only adds permissions to it.
    result = {f'{TEXTS}{name}.txt' for name in ids
              if not any(re.fullmatch(re.escape(name) + r'(-[A-Za-z].*)?\.txt', text) for text in texts)}
    result |= {TEXTS + name for name in re.findall(r'\(LICENSES/([^)]+)\)', notice) if name not in texts}
    for name, inner in inner_jars(jar):
        if METADATA in inner.namelist():
            result |= {f'{name}: {file}' for file in missing(inner)}
        elif name not in notice:
            result.add(f'{name} in {NOTICE}')
    return sorted(result)


def check(jars):
    problems = []
    for path in jars:
        with ZipFile(path) as jar:
            problems += [f'{path.name} lacks {file}' for file in missing(jar)]
    if problems:
        raise ValueError('\n'.join(problems))
    print(f'Checked the license files of {len(jars)} JARs.')


def git(project, *args):
    return subprocess.run(['git', '-C', str(ROOT / project), *args], check=True, capture_output=True,
                          encoding='utf-8').stdout.strip()


def notice(files):
    """Writes the notice for an archive. Files are the mods and packs in it that were built here."""
    projects = {'gtoceum-core-*.jar': 'core', 'modularui-*.jar': 'mods/modularui',
                'pastoral-compat.zip': 'resources/pastoral-compat'}
    for spec in json.loads((ROOT / 'scripts/local-mods.json').read_text(encoding='utf-8')):
        projects[spec['jar'].rsplit('/', 1)[1]] = spec['project']
    rows = []

    def add(name, archive, place=''):
        project = next((project for pattern, project in projects.items() if fnmatch(name, pattern)), None)
        if not project:
            raise ValueError(f'Unknown source of {name}')
        if METADATA in archive.namelist():
            terms = license_field(archive)
        else:
            terms = re.search(r'SPDX-License-Identifier: (\S+)', archive.read('NOTICE.md').decode('utf-8'))[1]
        commit = git(project, 'rev-parse', 'HEAD')
        repository = git(project, 'remote', 'get-url', 'origin').removesuffix('.git')
        changed = git(project, 'status', '--porcelain', '--untracked-files=no', '--ignore-submodules=untracked')
        rows.append(f'| {name}{place} | {terms} | [{commit[:9]}]({repository}/tree/{commit})'
                    f'{" with uncommitted changes" if changed else ""} |')
        for inner_name, inner in inner_jars(archive):
            if METADATA in inner.namelist():
                add(inner_name, inner, f' in {name}')

    for path in sorted(files, key=lambda path: path.name.lower()):
        with ZipFile(path) as archive:
            add(path.name, archive)
    return '\n'.join(['''# Notices

This pack contains work of GregTech Odyssey, so it may only be used and shared noncommercially. GregTech Odyssey does not endorse it.

Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)

These files were built for the pack. Each contains the texts of its licenses and a notice with its authors.

| File | Licenses | Source |
| --- | --- | --- |''', *rows, '''
The pack's settings are under the [MIT License](https://github.com/ajtn123/GTOCEuM/blob/26.1.2/LICENSE). All other mods, resource packs and shader packs are unmodified files of their authors, each with its own license.
'''])
