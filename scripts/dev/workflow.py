# SPDX-License-Identifier: MIT
"""Windows developer entry points. Commands other than these are passed straight to Gradle by dev.ps1."""
import argparse
import hashlib
import json
import os
import re
import shutil
import tempfile
import tomllib
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile

import diagnose
import licenses
from report import uv_run

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
CORE = ROOT / "core"
LOGS = ROOT / "local" / "dev"
PORT = ROOT / "scripts/core-port"
PYTHON = [sys.executable, "-u", "-B", "-X", "utf8"]
WRAPPER = "gradlew.bat" if os.name == "nt" else "gradlew"
GRADLE = [str(CORE / WRAPPER), "-p", str(CORE), "--console=plain"]
TESTS = CORE / "src/gameTest/resources/data/gtoceum_core/test_instance"


def logged(command, name):
    LOGS.mkdir(parents=True, exist_ok=True)
    log = LOGS / (name + ".log")
    print(f"{name}  {log.relative_to(ROOT)}", flush=True)
    with log.open("wb") as out:
        result = subprocess.run(command, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT)
    text = log.read_text(encoding="utf-8-sig", errors="replace")
    if result.returncode:
        report = diagnose.analyze(text, result.returncode)
        diagnose.display(report)
        if not report["problems"] or not name.startswith('verify-'):
            print('\n'.join(line[:240] for line in text.splitlines()[-6:]))
        raise SystemExit(result.returncode)
    return text


FORK_PUBLICATIONS = ('mods/modularui', 'mods/gregtech-modern', 'mods/applied-energistics-2', 'mods/ars-nouveau')


def build_project(path, *tasks):
    project = ROOT / path
    if not (project / WRAPPER).is_file():
        raise ValueError(f'Missing {path}. Run git submodule update --init --recursive.')
    logged([str(project / WRAPPER), '-p', str(project), '--console=plain', *tasks], 'build-' + project.name)


def publish_forks():
    for path in FORK_PUBLICATIONS:
        build_project(path, '-I', str(HERE / 'workspace-maven.init.gradle'),
                      'publishAllPublicationsToWorkspaceRepository')


def build_all():
    # Ars Meteorites reads Ars Nouveau's shaded JAR, also produced by publication.
    publish_forks()
    projects = (
        ('mods/cozyui-modern', 'build'),
        ('mods/betterp2p', 'jar'),
        ('mods/ars-meteorites', 'jar'),
        ('mods/stellaris-far-orbits', 'jar'),
        ('core', 'build', 'gameTestClasses'),
    )
    for path, *tasks in projects:
        build_project(path, *tasks)
    licenses.check([core_jar(), *fork_jars()])
    print(f'Built {len(FORK_PUBLICATIONS) + len(projects)} projects.')


def check_flight(text, name):
    # Describe the original failure before checking screenshots from later phases.
    failure = re.search(r'Survival flight failed in [^\r\n]+(?:\r?\n[^\r\n]+)?', text)
    if failure:
        raise ValueError(f'{failure.group()[:340]}. See local/dev/{name}.log')
    for marker in ('Caught error loading resourcepacks', 'Received passengers for unknown entity',
                   'Failed to load model gtoceum_core:'):
        if marker in text:
            raise ValueError(f'{marker} in local/dev/{name}.log')
    for marker in ('Saturn Ring shelter and roof breach verified', "Survival grid map showed the pilot's powered storage array",
                   'Survival flight passed'):
        if marker not in text:
            raise ValueError(f'Missing "{marker}" in local/dev/{name}.log')


def verify_flight(run):
    name = 'verify-flight'
    with tempfile.TemporaryDirectory(dir=run, prefix='flight-') as tmp:
        client = Path(tmp) / 'client'
        for folder in ('mods', 'config', 'resourcepacks', 'shaderpacks'):
            shutil.copytree(run / 'client' / folder, client / folder)
        # Warnings remain in the log. Actual loading errors still stop the client.
        (client / 'config/neoforge-client.toml').write_text('showLoadWarnings = false\n')
        (client / 'options.txt').write_text(
            (ROOT / 'pack/options.txt').read_text().rstrip() + '\n'
            'onboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:3\nsimulationDistance:5\nmaxFps:30\n')
        text = logged(GRADLE + ['runClient', f'-Pgame_run_root={tmp}', '-Pverify_flight=true'], name)
        check_flight(text, name)
        for shot_name in ('earth-research', 'earth-grid', 'earth-stock', 'earth-warning', 'orbit-elevator', 'earth-ascent', 'earth-map', 'earth-ring',
                          'moon-descent', 'moon-ascent', 'earth-descent'):
            shot = client / 'screenshots' / f'{shot_name}.png'
            if not shot.exists():
                raise ValueError(f'Missing {shot.name}. See local/dev/{name}.log')
            shutil.copyfile(shot, LOGS / f'{name}-{shot.name}')
        print('Survival flight passed')


def effect_shader(client, shaderpacks, mode):
    """Use a pristine copy of the pinned shader or explicitly switch Iris off in the disposable client."""
    config = client / 'config/iris.properties'
    if mode == 'off':
        config.write_text('enableShaders=false\n', encoding='utf-8')
        return
    pin = tomllib.loads((ROOT / 'pack/shaderpacks/photon-shader.pw.toml').read_text(encoding='utf-8'))
    pack = shaderpacks / pin['filename']
    if not pack.is_file():
        raise ValueError(f'Missing staged shader {pack.name}. Run verify-effects without --reuse.')
    with pack.open('rb') as stream:
        digest = hashlib.file_digest(stream, pin['download']['hash-format']).hexdigest()
    if digest != pin['download']['hash']:
        raise ValueError(f'Staged {pack.name} does not match the Photon pin.')
    (client / 'shaderpacks').mkdir()
    shutil.copyfile(pack, client / 'shaderpacks' / pack.name)
    config.write_text(f'enableShaders=true\nshaderPack={pack.name}\n', encoding='utf-8')


def check_effects(text, names, only, mode, log):
    captures = re.findall(r'Effect capture (\S+) shaders=(true|false)', text)
    seen = {name for name, _ in captures}
    if 'Effect gallery passed' not in text or not seen:
        raise ValueError(f'The effect gallery did not finish with captures. See {log}')
    if 'Failed to load model gtoceum_core:' in text:
        raise ValueError(f'Failed to load a model in {log}')
    if any((active == 'true') != (mode == 'photon') for _, active in captures):
        raise ValueError(f'Iris did not stay in {mode} mode for every effect. See {log}')
    if seen != set(names) or len(seen) != len(captures):
        raise ValueError(f'Missing or duplicate effect screenshots. See {log}')
    if only and only != 'true' and seen != set(only.split(',')):
        raise ValueError(f'Effect names differ from --only. Check {sorted(seen ^ set(only.split(",")))}')


def verify_effects(run, only, mode):
    """Build the effects in a disposable client. Comparison runs use separate worlds and output names."""
    name = 'verify-effects' if mode == 'photon' else 'verify-effects-off'
    with tempfile.TemporaryDirectory(dir=run, prefix='effects-') as tmp:
        client = Path(tmp) / 'client'
        for folder in ('mods', 'config', 'resourcepacks'):
            shutil.copytree(run / 'client' / folder, client / folder)
        effect_shader(client, run / 'client/shaderpacks', mode)
        # It slows a client in the background to one frame per second.
        for mod in (client / 'mods').glob('dynamic-fps-*.jar'):
            mod.unlink()
        (client / 'config/neoforge-client.toml').write_text('showLoadWarnings = false\n')
        (client / 'options.txt').write_text(
            (ROOT / 'pack/options.txt').read_text().rstrip() + '\n'
            'onboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:16\nsimulationDistance:12\nmaxFps:60\n')
        text = logged(GRADLE + ['runClient', f'-Pgame_run_root={tmp}', f'-Pverify_effects={only or "true"}'], name)
        shots = sorted((client / 'screenshots').glob('effect-*.png'))
        check_effects(text, [shot.stem.removeprefix('effect-') for shot in shots], only, mode, LOGS / f'{name}.log')
        for shot in shots:
            shutil.copyfile(shot, LOGS / f'{name}-{shot.stem.removeprefix("effect-")}.png')
        print(f'{len(shots)} effects captured with shaders {mode}')


def restore_factory_backup(server, restored, log):
    """Extract a disposable FTB archive into a separate, initially empty server."""
    match = re.search(r'Scheduled factory backup ([0-9-]+\.zip)', log)
    if not match:
        raise ValueError('FTB Backups did not archive the completed factory')
    archive = server / 'ftbbackups3' / match[1]
    for folder in ('mods', 'config'):
        shutil.copytree(server / folder, restored / folder)
    for name in ('eula.txt', 'server.properties'):
        shutil.copyfile(server / name, restored / name)
    world = restored / 'world'
    world.mkdir()
    with ZipFile(archive) as backup:
        for entry in backup.infolist():
            # The Windows archiver can use backslashes for entry separators.
            name = entry.filename.replace('\\', '/')
            if not name.startswith('world/') or name.endswith('/'):
                continue
            path = (restored / name).resolve()
            if not path.is_relative_to(world.resolve()):
                raise ValueError(f'Unexpected backup path {name}')
            path.parent.mkdir(parents=True, exist_ok=True)
            with backup.open(entry) as source, path.open('xb') as target:
                shutil.copyfileobj(source, target)
    if not (world / 'level.dat').is_file() or (world / 'gtoceum-factory-ready.txt').read_text() != 'ready':
        raise ValueError('Backup is missing level metadata or the final factory checkpoint')


def verify_space(run, seed, start_only=False, restore_backup=False):
    if not -(1 << 63) <= seed < (1 << 63):
        raise ValueError("World seed must fit a signed 64-bit integer")
    name = 'verify-start' if start_only else 'verify-space'
    if seed != 271828:
        name += f'-{seed}'
    eula = ROOT / 'mods/stellaris-far-orbits/run/server/eula.txt'
    if not eula.exists() or 'eula=true' not in eula.read_text().splitlines():
        raise ValueError(f'No accepted development server EULA at {eula}')
    with tempfile.TemporaryDirectory(dir=run, prefix='world-check-') as tmp:
        server = Path(tmp) / 'server'
        for folder in ('mods', 'config'):
            shutil.copytree(run / 'server' / folder, server / folder)
        shutil.copyfile(eula, server / 'eula.txt')
        (server / 'server.properties').write_text(
            f'server-ip=127.0.0.1\nserver-port=0\nlevel-seed={seed}\n'
            'view-distance=3\nsimulation-distance=3\npause-when-empty-seconds=-1\n')
        if start_only:
            text = logged(GRADLE + ['runServer', f'-Pgame_run_root={tmp}', '-Pverify_start=true'], name)
            for line in text.splitlines():
                if 'Survival start ' in line:
                    print(line.split(']: ')[-1])
            if 'Survival start passed' not in text:
                raise ValueError(f'Survival start failed. See local/dev/{name}.log')
            return
        if restore_backup:
            # Shorten the interval only in this empty, loopback-only test server.
            (server / 'config/ftbbackups3-server.json5').write_text(
                '{"auto": true, "backup_timer": 1, "only_if_players_online": false, "notify_admins_only": true}\n')
        text = logged(GRADLE + ['runServer', f'-Pgame_run_root={tmp}', '-Pverify_space=true',
                                f'-Pverify_backup={str(restore_backup).lower()}'], name)
        for line in text.splitlines():
            if any(marker in line for marker in ('Space sample ', 'Natural Saturn Ring meteorite', 'Space worlds failed', 'Space flight passed',
                                                  'Command travel passed', 'Alfheim round trip', 'ME endpoint passed', 'Physical Quantum Bridge passed',
                                                  'ME bootstrap passed', 'Equipped quantum terminal passed',
                                                  'ExtendedAE connector passed', 'Starcore ME cell verified',
                                                  'Space station and elevator passed')):
                print(line.split(']: ')[-1])
        if 'Space worlds passed' not in text:
            raise ValueError(f"World verification did not pass. See local/dev/{name}.log")
        print('Space worlds passed')
        restart = logged(GRADLE + ['runServer', f'-Pgame_run_root={tmp}', '-Pverify_space=true',
                                   '-Pverify_restart=true'], name + '-restart')
        if 'Factory restart passed' not in restart:
            raise ValueError(f"Factory restart failed. See local/dev/{name}-restart.log")
        print('Factory restart passed')
        if restore_backup:
            fresh = Path(tmp) / 'restored'
            restore_factory_backup(server, fresh / 'server', text)
            recovered = logged(GRADLE + ['runServer', f'-Pgame_run_root={fresh}', '-Pverify_space=true',
                                         '-Pverify_restart=true'], name + '-restored')
            if 'Factory restart passed' not in recovered:
                raise ValueError(f'Factory restore failed. See local/dev/{name}-restored.log')
            print('Scheduled FTB backup restored and factory checks passed')


def verify(args):
    pack = args.command in ('verify-pack', 'verify-space', 'verify-flight', 'verify-effects')
    selected = getattr(args, 'test', None)
    if selected and (not selected.isidentifier() or not (TESTS / (selected + '.json')).is_file()):
        raise ValueError("Use the name of a core test_instance JSON file without its suffix")
    tasks = ['runGameTestServer']
    run = CORE / "run"
    if pack:
        digest = hashlib.sha256((ROOT / 'pack/index.toml').read_bytes()).hexdigest()
        run = ROOT / "local/pack-runs" / digest
        if not args.reuse:
            stage = ['pwsh', '-NoProfile', '-File', 'scripts/stage-pack.ps1']
            if args.build_local:
                stage.append('-BuildLocalMods')
            logged(stage, 'stage-pack')
        if args.command == 'verify-flight':
            return verify_flight(run)
        if args.command == 'verify-effects':
            for mode in (('photon', 'off') if args.shaders == 'both' else (args.shaders,)):
                verify_effects(run, args.only, mode)
            return
        if args.command == 'verify-space':
            return verify_space(run, args.seed, args.start_only, args.restore_backup)
        if not any((run / 'gameTestServer/mods').glob('*.jar')):
            raise ValueError("No staged mods for the current pack index. Run verify-pack without --reuse.")
        tasks.extend([f'-Pgame_run_root={run}', '-Ppack_smoke_reload=true'])
    elif not selected:
        tasks.insert(0, 'build')
    if selected:
        tasks.append('-Pgame_tests=gtoceum_core:' + selected)
    xml = run / 'gameTestServer/gametest-report.xml'
    previous = xml.stat().st_mtime_ns if xml.exists() else None
    text = logged(GRADLE + tasks, args.command + ('-focused' if selected else ''))
    report = diagnose.analyze(text, 0)
    if not xml.exists() or xml.stat().st_mtime_ns == previous:
        raise ValueError("Missing fresh GameTest report")
    if report['problems']:
        diagnose.display(report)
    check_verification(report, xml, selected, pack)
    if pack and selected in (None, 'datapack_reload'):
        meteorites = [int(n) for n in re.findall(r'Ars Meteorites/\]: Loaded (\d+) meteorite recipes', text)]
        expected = 49  # Includes the fork's bundled obsidian palette.
        if len(meteorites) < 2 or set(meteorites) != {expected}:
            raise ValueError(f'Expected {expected} meteorites across pack reload, got {meteorites}')
    if not selected and not pack:
        check_jar()
    if pack and not selected:
        audit = logged(PYTHON + [str(HERE / 'survival.py'), '--check'], 'survival')
        for line in audit.splitlines()[-2:]:
            print(line)
    diagnose.display(report)


def core_jar():
    props = (CORE / 'gradle.properties').read_text(encoding='utf-8')
    version = re.search(r'^mod_version\s*=\s*(\S+)', props, re.M)
    if not version:
        raise ValueError('Missing core mod_version')
    return CORE / 'build/libs' / f'gtoceum-core-{version[1]}.jar'


def fork_jars():
    jars = []
    for spec in json.loads((HERE.parent / 'local-mods.json').read_text(encoding='utf-8')):
        found = [jar for jar in (ROOT / spec['project']).glob(spec['jar'])
                 if not re.search(r'-(sources|javadoc|raw)\.jar$', jar.name)]
        if len(found) != 1:
            raise ValueError(f"{spec['name']}: expected one JAR, found {[jar.name for jar in found]}")
        jars += found
    return jars


def check_jar():
    jar = core_jar()
    licenses.check([jar])
    with ZipFile(jar) as artifact:
        entries = set(artifact.namelist())
        if any(entry.startswith("dev/gtoceum/artwork/") for entry in entries):
            raise ValueError("Build-only artwork classes leaked into the runtime JAR")
        with ZipFile(CORE / 'build/generated/artwork/odyssey.zip') as art:
            sprites = {name for name in art.namelist() if name.endswith('.png')}
            animations = {name for name in art.namelist() if name.endswith('.png.mcmeta')}
            missing = (sprites | animations) - entries
            if not sprites or not animations or missing:
                raise ValueError(f'Incomplete generated art in {jar.name}: {sorted(missing)[:5]}')
            print(f'Packaged {len(sprites)} generated sprites and {len(animations)} animation definitions')


def check_verification(report, xml, selected, pack):
    cases = list(ET.parse(xml).iter('testcase'))
    expected = {f'gtoceum_core:{selected}'} if selected else {
        f'gtoceum_core:{p.stem}' for p in TESTS.glob('*.json')}
    names = {case.get('name') for case in cases}
    if names != expected or not cases or any(c.find('failure') is not None or c.find('error') is not None or
                                             c.find('skipped') is not None for c in cases):
        raise ValueError(f'Unexpected GameTest results. Missing {sorted(expected - names)[:5]}, see {xml}')
    if report['status'] != 'passed':
        raise ValueError('New diagnostics found. See the saved log.')
    if pack and selected in (None, 'datapack_reload'):
        counts = report['recipe_ids']
        if len(counts) < 2 or len(set(counts)) != 1:
            raise ValueError(f'Expected identical recipe counts across pack reload, got {counts}')


def port(command):
    def convert(script, *args):
        path = PORT / (script + '.py')
        needs_packages = path.read_text(encoding='utf-8').startswith('# /// script')
        output = logged(uv_run(path, *args) if needs_packages else PYTHON + [str(path), *args], script)
        for line in output.splitlines()[-2:]:
            print(line[:200])

    convert('translations')
    reference = 'local/original/GTOCore-Main'
    if not (ROOT / reference / 'src/main/java/com/gtocore').is_dir():
        raise ValueError(f"Missing {reference} checkout. See docs/core-port.md.")
    inputs = (reference, 'core')
    if command == 'port-all':
        convert('port_space_ores', *inputs)
        convert('port_space_fluids', *inputs)
    if command in ('port-machines', 'port-all'):
        convert('port_machines', *inputs)
        generated = CORE / 'src/generated'
        existed = generated.exists()
        try:
            logged(GRADLE + ['runData'], 'port-data')
            convert('copy_machine_models', 'core')
        finally:
            # Partial data runs duplicate main resources and prevent Gradle from running again.
            # Preserve the failed run for inspection, leaving any pre-existing directory alone.
            if not existed and generated.is_dir() and not generated.is_symlink():
                backup = Path(tempfile.mkdtemp(dir=LOGS, prefix='failed-datagen-')) / 'generated'
                generated.rename(backup)
                print(f'Incomplete generated resources saved under {backup.relative_to(ROOT)}')
    if command in ('port-recipes', 'port-all'):
        convert('port_recipes', *inputs)
    convert('gen_lang', *inputs)
    return subprocess.call(PYTHON + [str(HERE / 'report.py'), 'port-diff'], cwd=ROOT)


def main():
    command, *args = sys.argv[1:]
    if command in ('audit-factory', 'audit-balance'):
        return subprocess.call(PYTHON + [str(HERE / (command.removeprefix('audit-') + '.py')), *args], cwd=ROOT)
    if command == 'verify-logins':
        return subprocess.call(PYTHON + [str(HERE / 'verify_logins.py'), *args], cwd=ROOT)
    if command in ('refs', 'diagnose'):
        return subprocess.call(PYTHON + [str(HERE / (command + '.py')), *args])
    if command in ('status', 'port-diff', 'check-tools'):
        return subprocess.call(PYTHON + [str(HERE / 'report.py'), command, *args], cwd=ROOT)
    parser = argparse.ArgumentParser(prog=f'dev.ps1 {command}')
    parser.set_defaults(command=command)
    if command in ('play', 'pack'):
        from distribution import run
        if command == 'play':
            parser.add_argument('--fresh', action='store_true', help='Create a separate clean profile, keeping existing saves')
        else:
            targets = parser.add_mutually_exclusive_group()
            parser.set_defaults(target='modrinth')
            parser.description = 'Build pack.mrpack for Prism Launcher import by default.'
            targets.add_argument('--full', dest='target', action='store_const', const='client',
                                 help='Include downloadable client files in pack-full.zip')
            targets.add_argument('--server', dest='target', action='store_const', const='server',
                                 help='Build the dedicated server files ZIP')
        return run(parser.parse_args(args))
    if command in ('build', 'build-all', 'build-runtime'):
        parser.parse_args(args)
        if command == 'build-runtime':
            from distribution import build_runtime
            return build_runtime()
        return build_all()
    if command.startswith('verify-'):
        if command == 'verify-space':
            scope = parser.add_mutually_exclusive_group()
            scope.add_argument('--start-only', action='store_true', help='Check fresh Overworld progression only')
            scope.add_argument('--restore-backup', action='store_true', help='Restore a scheduled factory backup in another server')
            parser.add_argument('--seed', type=int, default=271828, help='dedicated world seed (default 271828)')
        if command not in ('verify-space', 'verify-flight', 'verify-effects'):
            parser.add_argument('test', nargs='?', help='exact test ID without namespace')
        if command in ('verify-pack', 'verify-space', 'verify-flight', 'verify-effects'):
            if command == 'verify-effects':
                parser.add_argument('--only', help='comma-separated effect names, as in EffectGallery')
                parser.add_argument('--shaders', choices=('photon', 'off', 'both'), default='photon',
                                    help='use pinned Photon (default), no shaders, or capture both in sequence')
            mode = parser.add_mutually_exclusive_group()
            mode.add_argument('--reuse', action='store_true', help='use an existing staged pack at the current index')
            mode.add_argument('--build-local', action='store_true', help='build local mods before staging')
        verify(parser.parse_args(args))
    else:
        parser.parse_args(args)
        return port(command)


if __name__ == '__main__':
    try:
        sys.exit(main())
    except (OSError, ValueError, ET.ParseError) as exc:
        sys.exit(str(exc))
