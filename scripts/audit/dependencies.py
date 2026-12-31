# SPDX-License-Identifier: MIT
"""Writes docs/generated/dependency-forest.md from the staged pack and the logs of `dev.ps1 verify-logins`."""
import io
import re
import tomllib
from collections import defaultdict
from contextlib import ExitStack
from zipfile import ZipFile

from workspace import CORE, LOGS, ROOT, staged_run, write_changed

PAGE = ROOT / 'docs/generated/dependency-forest.md'
MANIFEST = 'META-INF/neoforge.mods.toml'
PLATFORM = {'minecraft', 'neoforge'}
INTRODUCTION = """\
# Mod dependency forest

[Client](#client-forest) · [Client lookup](#client-lookup) · [Server](#server-forest) · [Server lookup](#server-lookup)

Read from a mod down to its required dependencies. `+` marks a bundled mod supplied by the parent JAR. `↗` means the \
branch was expanded earlier. Shared dependencies may appear under several parents.

Use **Required by** to check direct dependents before removal. **Optional integrations** lists installed mods that the \
row declares optional. Empty columns do not rule out recipe, quest or code dependencies. Minecraft, NeoForge and \
non-mod Java libraries are omitted.

Pack index `{index}`. Regenerate with `.\\dev.ps1 audit-dependencies` after `.\\dev.ps1 verify-pack` and \
`.\\dev.ps1 verify-logins`.
"""


def manifest(folder, path):
    """The metadata of a mod, whose path is 'outer.jar > inner.jar' for a bundled one."""
    if path == 'core':
        return tomllib.loads((CORE / 'src/main/resources' / MANIFEST).read_text())
    outer, *nested = path.split(' > ')
    with ExitStack() as stack:
        jar = stack.enter_context(ZipFile(folder / outer))
        for name in nested:
            jar = stack.enter_context(ZipFile(io.BytesIO(jar.read(f'META-INF/jarjar/{name}'))))
        if MANIFEST not in jar.namelist():
            return {}  # NeoForge also logs Java libraries without mod metadata.
        return tomllib.loads(jar.read(MANIFEST).decode('utf-8-sig'))


def loaded_mods(side, log, folder):
    """{mod ID: path} from NeoForge's list in the log, which names the chosen file of a mod that several JARs bundle."""
    text = (LOGS / f'{log}.log').read_text(errors='replace')
    mods = dict(re.findall(r'^ - ([\w.-]+) \(jar\(mods/(.+?)\)\)$', text, re.M))
    early = set(re.findall(r'\]:  - mods/([^>\n]+\.jar)$', text, re.M))  # NeoForge starts these first. Some have no mod ID.
    loaded = {path.split(' > ')[0] for path in mods.values()} | early
    others = loaded ^ {path.name for path in folder.glob('*.jar')}
    if others or ' - gtoceum_core (composite(' not in text:
        raise ValueError(f'The log of the {side} does not match the staged pack. Run dev.ps1 verify-logins again: '
                         f'{sorted(others)}')
    return mods | {'gtoceum_core': 'core'}


def tree(names, children, bundled):
    """The lines of the forest. A mod that several others need is expanded once."""
    lines = []
    visited = set()

    def branch(key, prefix='', edge='', marker=''):
        links = sorted(children[key])
        lines.append(f'{prefix}{edge}{marker}{key}{" ↗" if key in visited and links else ""}')
        if key in visited:
            return
        visited.add(key)
        if edge:
            prefix += '    ' if edge == '└── ' else '│   '
        for index, child in enumerate(links, 1):
            branch(child, prefix, '└── ' if index == len(links) else '├── ', '+ ' if child in bundled[key] else '')

    roots = set(names).difference(*children.values())
    for key in sorted(roots) + sorted(set(names) - roots):
        if key not in visited:
            branch(key)
    return lines


def section(side, log):
    folder = staged_run(side) / 'mods'
    paths = loaded_mods(side, log, folder)
    names, dependencies = {}, {}
    for key, path in sorted(paths.items()):
        data = manifest(folder, path)
        for mod in data.get('mods', []):
            if mod['modId'] == key:
                names[key] = mod.get('displayName', key)
                dependencies[key] = data.get('dependencies', {}).get(key, [])
    required, optional, bundled, parents = (defaultdict(set) for _ in range(4))
    owners = {path: key for key, path in paths.items() if ' > ' not in path and key in names}
    for key, entries in dependencies.items():
        for entry in entries:
            other = entry['modId']
            if other in PLATFORM or entry.get('side', 'BOTH').lower() not in ('both', side):
                continue
            kind = entry.get('type', 'required').lower()
            if kind == 'required':
                if other not in names:
                    raise ValueError(f'{side}: {key} needs {other}, which is missing')
                required[key].add(other)
                parents[other].add(key)
            elif kind == 'optional' and other in names:
                optional[key].add(other)
        owner = owners.get(paths[key].split(' > ')[0])
        if owner and owner != key:
            bundled[owner].add(key)

    def ids(keys):
        return ', '.join(f'`{key}`' for key in sorted(keys)) or '—'

    title = side.title()
    jars = {path.name for path in folder.glob('*.jar')}
    unnamed = sorted(jars - {path.split(' > ')[0] for path in paths.values()})
    return ['', f'## {title} forest', '',
            f'{len(jars)} staged JARs · {len(names)} mod IDs including core · '
            f'{sum(map(len, required.values()))} required links'
            + (f' · without a mod ID: {", ".join(f"`{jar}`" for jar in unnamed)}' if unnamed else ''), '',
            '```text', *tree(names, {key: required[key] | bundled[key] for key in names}, bundled), '```', '',
            f'## {title} lookup', '', '| Mod | ID | Required by | Optional integrations | Loaded from |',
            '| --- | --- | --- | --- | --- |',
            *(f'| {names[key].replace("|", r"\|")} | `{key}` | {ids(parents[key])} | {ids(optional[key])} '
              f'| `{paths[key]}` |' for key in sorted(names, key=lambda key: names[key].casefold()))]


def audit_dependencies():
    lines = [INTRODUCTION.format(index=staged_run().name[:12]).rstrip()]
    for side, log in ('client', 'login-GridEast'), ('server', 'login-server'):
        lines += section(side, log)
    write_changed(PAGE, '\n'.join(lines) + '\n')
    print(PAGE.relative_to(ROOT))
