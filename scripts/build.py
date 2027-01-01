# SPDX-License-Identifier: MIT
"""Builds core and the mods that are submodules."""
import re
from zipfile import ZipFile

import licenses
from port import translations
from workspace import CORE, MODS, ROOT, SCRIPTS, WRAPPER, gradle, logged


def run(path, *tasks):
    project = ROOT / path
    if not (project / WRAPPER).is_file():
        raise ValueError(f'Missing {path}. Run git submodule update --init --recursive.')
    logged(gradle(*tasks, project=project), f'build-{project.name}')


def build_mods(tests=False):
    """Builds the mods that the pack needs."""
    for mod in MODS:
        if mod.published:
            run(mod.path, '-I', str(SCRIPTS / 'workspace-maven.init.gradle'),
                'publishAllPublicationsToWorkspaceRepository')
        else:
            run(mod.path, 'build' if tests and mod.tested else 'jar')


def build():
    """Builds all projects, compiles core's GameTests and checks the texts and the licenses of the JARs."""
    translations.check()
    build_mods(tests=True)
    run('core', 'build', 'gameTestClasses')
    licenses.check([core_jar(), *(jar(mod) for mod in MODS if mod.side)])
    print(f'Built {len(MODS) + 1} projects.')


def jar(mod):
    jars = [path for path in (ROOT / mod.path / 'build/libs').glob(mod.jar)
            if not re.search(r'-(sources|javadoc|raw)\.jar$', path.name)]
    if len(jars) != 1:
        raise ValueError(f'Expected one {mod.jar} in {mod.path}/build/libs, found {len(jars)}. '
                         'Build it with dev.ps1 build-runtime.')
    return jars[0]


def core_jar():
    version = re.search(r'^mod_version\s*=\s*(\S+)', (CORE / 'gradle.properties').read_text(), re.M)[1]
    return CORE / 'build/libs' / f'gtoceum-core-{version}.jar'


def check_core_jar():
    """Checks core's licenses and that its JAR has all generated art, but not the classes that draw it."""
    path = core_jar()
    licenses.check([path])
    sprites, animations = set(), set()
    with ZipFile(path) as archive:
        entries = set(archive.namelist())
        for filename in ('odyssey.zip', 'building.zip'):
            with ZipFile(CORE / 'build/generated/artwork' / filename) as artwork:
                images = {name for name in artwork.namelist() if name.endswith('.png')}
                if not images or sprites.intersection(images):
                    raise ValueError(f'Empty or overlapping artwork in {filename}')
                sprites.update(images)
                animations.update(name for name in artwork.namelist() if name.endswith('.png.mcmeta'))
                for entry in artwork.infolist():
                    if entry.filename in entries and archive.getinfo(entry.filename).CRC != entry.CRC:
                        raise ValueError(f'Stale sprite or metadata in {path.name}: {entry.filename}')
        missing = (sprites | animations) - entries
    if any(entry.startswith('dev/gtoceum/artwork/') for entry in entries):
        raise ValueError(f'{path.name} contains the classes that draw the art. Only the build needs them.')
    if not sprites or not animations or missing:
        raise ValueError(f'{path.name} lacks generated art: {sorted(missing)[:5]}')
    print(f'Packaged {len(sprites)} generated sprites and {len(animations)} animation definitions')
