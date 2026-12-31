# SPDX-License-Identifier: MIT
"""The folders of the workspace and the helpers that all commands share."""
import hashlib
import os
import re
import shutil
import subprocess
import tempfile
from contextlib import contextmanager
from functools import cache
from pathlib import Path
from typing import NamedTuple

import diagnose

SCRIPTS = Path(__file__).resolve().parent
ROOT = SCRIPTS.parent
CORE = ROOT / 'core'
PACK = ROOT / 'pack'
LOCAL = ROOT / 'local'
LOGS = LOCAL / 'dev'
WRAPPER = 'gradlew.bat' if os.name == 'nt' else 'gradlew'


class Mod(NamedTuple):
    path: str
    id: str
    jar: str  # In build/libs. Its sources, Javadoc and raw JARs do not count.
    side: str = 'both'  # Where the pack needs it.
    published: bool = False  # Goes to local/maven, because other projects compile against it.
    tested: bool = False  # `dev.ps1 build` also runs its tests.
    replaces: str = ''  # The pinned download that it stands in for.


# The mods that are submodules, in the order they are built.
MODS = [
    Mod('mods/modularui', 'modularui', 'modularui-*.jar', side='', published=True),  # Is inside GregTech Modern's JAR.
    Mod('mods/gregtech-modern', 'gtceu', 'gtceu-26.1.2-*.jar', published=True),
    Mod('mods/gregtech-chemistry', 'gregtech_chemistry', 'gregtech-chemistry-*.jar', tested=True),
    Mod('mods/gregtech-mineralogy', 'gregtech_mineralogy', 'gregtech-mineralogy-*.jar', tested=True),
    Mod('mods/applied-energistics-2', 'ae2', 'appliedenergistics2-*-gto.jar', published=True,
        replaces='applied-energistics-2.pw.toml'),
    # Ars Meteorites reads Ars Nouveau's shaded JAR, which publishing also builds.
    Mod('mods/ars-nouveau', 'ars_nouveau', 'ars_nouveau-26.1.2-*-gto.jar', published=True),
    Mod('mods/cozyui-modern', 'cozyui_modern', 'cozyui-modern-26.1.2-*.jar', side='client', tested=True),
    Mod('mods/betterp2p', 'betterp2p', 'betterp2p-*.jar'),
    Mod('mods/ars-meteorites', 'arsmeteorites', 'arsmeteorites-26.1.2-*.jar'),
    Mod('mods/stellaris-far-orbits', 'stellaris_far_orbits', 'stellaris-far-orbits-*.jar'),
]


def digest(path, algorithm='sha256'):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, algorithm).hexdigest()


def git(*args, project=ROOT):
    return subprocess.run(['git', '-C', str(project), *args], check=True, stdout=subprocess.PIPE, text=True).stdout


def gradle(*tasks, project=CORE):
    """The command that runs tasks with a project's own Gradle, on a JDK 25."""
    use_jdk()
    return [str(project / WRAPPER), '-p', str(project), '--console=plain', *tasks]


def staged_run(side=''):
    """The run folder that holds the pack at its current index. `dev.ps1 stage` fills it."""
    return LOCAL / 'pack-runs' / digest(PACK / 'index.toml') / side


def write_changed(path, text):
    """Writes a file with LF line endings, unless it has this text already."""
    if path.is_file() and path.read_text() == text:
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, newline='\n')


@contextmanager
def replacing(target):
    """Gives a temporary file that takes the target's place once the block has ended without an error."""
    target.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=target.parent, suffix='.partial', delete=False) as stream:
        pending = Path(stream.name)
    try:
        yield pending
        pending.replace(target)
    finally:
        pending.unlink(missing_ok=True)


@cache
def use_jdk():
    """Points JAVA_HOME to a JDK 25 for the programs that this process starts, and returns its folder."""
    homes = [Path(home) for home in [os.environ.get('JAVA_HOME')] if home]
    if java := shutil.which('java'):
        homes.append(Path(java).resolve().parents[1])
    programs = Path(os.environ.get('ProgramFiles', '/usr/lib/jvm'))
    for vendor in ('Microsoft', 'Eclipse Adoptium', 'Java'):
        homes += sorted((programs / vendor).glob('jdk-25*'), reverse=True)
    for home in homes:
        release = home / 'release'
        if (any((home / 'bin' / name).is_file() for name in ('javac', 'javac.exe')) and release.is_file()
                and re.search(r'^JAVA_VERSION="25[."+-]', release.read_text(), re.M)):
            os.environ['JAVA_HOME'] = str(home)
            return home
    raise ValueError('JDK 25 is required. Set JAVA_HOME to its folder.')


def logged(command, name):
    """Runs a command and returns its output, which is saved as local/dev/<name>.log. Exits after a failure."""
    LOGS.mkdir(parents=True, exist_ok=True)
    log = LOGS / f'{name}.log'
    print(f'{name}  {log.relative_to(ROOT)}')
    with log.open('wb') as out:
        result = subprocess.run(command, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT)
    text = log.read_text(encoding='utf-8-sig', errors='replace')
    if result.returncode:
        report = diagnose.analyze(text, result.returncode)
        diagnose.display(report)
        if not report['problems'] or not name.startswith('verify-'):
            print('\n'.join(line[:240] for line in text.splitlines()[-6:]))
        raise SystemExit(result.returncode)
    return text
