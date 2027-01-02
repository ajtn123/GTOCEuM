# SPDX-License-Identifier: MIT
"""Checks the license files of the JARs built here and writes the notice for archives. See docs/LICENSING.md."""
import io
import re
import tomllib
from fnmatch import fnmatch
from zipfile import ZipFile

from workspace import MODS, ROOT, git

METADATA = 'META-INF/neoforge.mods.toml'
NOTICE = 'META-INF/NOTICE.md'
TEXTS = 'META-INF/LICENSES/'


def license_field(archive):
    return tomllib.loads(archive.read(METADATA).decode())['license']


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
    notice = jar.read(NOTICE).decode()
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


def notice(files):
    """Writes the notice for an archive. Files are the mods and packs in it that were built here."""
    projects = {'gtoceum-core-*.jar': 'core', 'pastoral-compat.zip': 'resources/pastoral-compat',
                **{mod.jar: mod.path for mod in MODS}}
    rows = []

    def add(name, archive, place=''):
        project = next((project for pattern, project in projects.items() if fnmatch(name, pattern)), None)
        if not project:
            raise ValueError(f'Unknown source of {name}')
        if METADATA in archive.namelist():
            terms = license_field(archive)
        else:
            terms = re.search(r'SPDX-License-Identifier: (\S+)', archive.read('NOTICE.md').decode())[1]
        commit = git('rev-parse', 'HEAD', project=ROOT / project).strip()
        repository = git('remote', 'get-url', 'origin', project=ROOT / project).strip().removesuffix('.git')
        changed = git('status', '--porcelain', '--untracked-files=no', '--ignore-submodules=untracked',
                      project=ROOT / project)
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
The pack's settings are under the [MIT License](https://github.com/ajtn123/GTOCEuM/blob/26.1.2/LICENSE). Only the quest texts of the Machine Catalog and the Circuit Catalog, `machines.json5` and `circuits.json5` in `config/ftbquests/quests/lang/`, also contain changed texts of [GTOCore](https://github.com/GregTech-Odyssey/GTOCore-Main). Those are under the [PolyForm Noncommercial License 1.0.0](https://polyformproject.org/licenses/noncommercial/1.0.0) and [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/). All other mods, resource packs and shader packs are unmodified files of their authors, each with its own license.
'''])
