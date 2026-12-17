# SPDX-License-Identifier: MIT
"""Start a private disposable server and two real development clients on loopback."""
import argparse
import hashlib
import json
import shutil
import socket
import struct
import subprocess
import tempfile
import time
import zipfile
from pathlib import Path

from workflow import GRADLE, LOGS, ROOT
from compat_packs import prepare as prepare_compat_packs


def detector_chapter(work):
    """Stock, submission and exclusion cases exist only in the disposable server."""
    tasks = [
        {'count': 16}, {'count': 6, 'consume_items': True},
        {'count': 3, 'consume_items': True}, {'count': 40, 'consume_items': True},
        {'only_from_crafting': True}, {'task_screen_only': True},
        {'type': 'fluid', 'fluid': {'fluid': 'minecraft:water', 'amount': 2000}},
    ]
    quests = []
    for index, task in enumerate(tasks, 1):
        if 'type' not in task:
            task = {'type': 'item', 'item': {'id': 'minecraft:emerald', 'count': 1},
                    'consume_items': False, **task}
        quests.append({'id': f'480000000000010{index}', 'x': index * 1.5, 'y': 0.0,
                       'can_repeat': index == 3, 'repeat_cooldown': 300,
                       'tasks': [{'id': f'480000000000020{index}', **task}]})
    # A temporary gated turn-in with one visible reward exercises both FTB and its native JEI plugin.
    quests.extend([
        {'id': '4800000000000108', 'x': 0.0, 'y': 2.0, 'tasks': [
            {'id': '4800000000000208', 'type': 'gtoceum_core:mod', 'mod_id': 'gtceu'},
            {'id': '4800000000000209', 'type': 'gtoceum_core:difficulty', 'preset': 'normal'},
            {'id': '480000000000020A', 'type': 'gtoceum_core:scheduled', 'interval_seconds': 3600,
             'in_game_time': True},
        ]},
        {'id': '4800000000000109', 'x': 2.0, 'y': 2.0, 'dependencies': ['4800000000000108'],
         'progression_mode': 'linear', 'disable_recipe_mod': False,
         'tasks': [{'id': '480000000000020B', 'type': 'item', 'consume_items': True, 'count': 3,
                    'item': {'id': 'minecraft:prismarine_shard', 'count': 1}}],
         'rewards': [{'id': '4800000000000301', 'type': 'item', 'auto': 'disabled', 'count': 67,
                      'item': {'id': 'minecraft:prismarine_crystals', 'count': 1}}]},
    ])
    chapter = {'id': '4800000000000001', 'group': '', 'filename': 'detector', 'order_index': 1, 'quests': quests}
    (work / 'config/ftbquests/quests/chapters/detector.json5').write_text(json.dumps(chapter), encoding='utf-8')


def wait_for(process, log, marker, timeout, clients=()):
    end = time.monotonic() + timeout
    while marker not in log.read_text(encoding='utf-8', errors='replace'):
        if any(client.poll() is not None for client in clients):
            raise RuntimeError(f'A test client exited before {marker}. See local/dev/login-*Grid*.log')
        if process.poll() is not None or time.monotonic() > end:
            raise RuntimeError(f'Missing {marker} in {log}')
        time.sleep(1)


def main():
    parser = argparse.ArgumentParser(prog='dev.ps1 verify-logins')
    parser.add_argument('--1080p', dest='full_hd', action='store_true', help='Capture 1920×1080 at GUI scales 3 and 4')
    parser.add_argument('--better-p2p', action='store_true', help='Test the optional local Better P2P JAR on both sides')
    parser.add_argument('--cozyui-modern', action='store_true', help='Use procedural chests without CozyUI+ or Sequent')
    parser.add_argument('--shader', type=Path, help='Use a local shader ZIP at default settings on GridEast only')
    flags = parser.parse_args()
    shader = flags.shader
    if shader:
        if not shader.is_file() or shader.suffix.lower() != '.zip':
            parser.error('--shader needs a local shader pack ZIP')
        with zipfile.ZipFile(shader) as archive:
            if not any(path.startswith('shaders/') for path in archive.namelist()):
                parser.error('Missing shaders/ at the root of the shader pack')
    full_hd = flags.full_hd
    addon = None
    if flags.better_p2p:
        jars = [p for p in (ROOT / 'mods/betterp2p/build/libs').glob('betterp2p-*.jar')
                if not p.name.endswith(('-sources.jar', '-javadoc.jar', '-raw.jar'))]
        if len(jars) != 1:
            raise ValueError('Build one Better P2P JAR in mods/betterp2p/build/libs first')
        addon = jars[0]
    prefix = 'login-better-p2p' if addon else 'login'
    modern = None
    if flags.cozyui_modern:
        jars = list((ROOT / 'mods/cozyui-modern/build/libs').glob('cozyui-modern-26.1.2-*.jar'))
        if len(jars) != 1:
            parser.error('Build one CozyUI Modern JAR in mods/cozyui-modern first')
        modern = jars[0]
        prefix += '-modern'
    profile = ROOT / 'local/pack-runs' / hashlib.sha256((ROOT / 'pack/index.toml').read_bytes()).hexdigest()
    eula = ROOT / 'mods/stellaris-far-orbits/run/server/eula.txt'
    if 'eula=true' not in eula.read_text().splitlines():
        raise ValueError('Missing development server EULA')
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    with tempfile.TemporaryDirectory(dir=profile, prefix='logins-') as tmp:
        root = Path(tmp)
        jobs = []

        def start(name, kind, args):
            work = root / name / kind
            for folder in ('mods', 'config'):
                shutil.copytree(profile / kind / folder, work / folder)
            prepare_compat_packs(work, kind)
            if addon:
                shutil.copyfile(addon, work / 'mods' / addon.name)
                args = [*args, f'-PbetterP2pTestJar={addon}']
            if kind == 'server':
                detector_chapter(work)
                shutil.copyfile(eula, work / 'eula.txt')
                (work / 'server.properties').write_text(
                    f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nenforce-secure-profile=false\n'
                    'level-seed=271828\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\npause-when-empty-seconds=-1\n')
            else:
                options = (ROOT / 'pack/options.txt').read_text().rstrip()
                if modern:
                    shutil.copyfile(modern, work / 'mods' / modern.name)
                    options = '\n'.join('resourcePacks:["vanilla","mod_resources"]' if line.startswith('resourcePacks:')
                                        else line for line in options.splitlines())
                else:
                    shutil.copytree(profile / 'client/resourcepacks', work / 'resourcepacks')
                if shader and name == 'GridEast':
                    (work / 'shaderpacks').mkdir(exist_ok=True)
                    shutil.copyfile(shader, work / 'shaderpacks' / shader.name)
                    (work / 'config/iris.properties').write_text(
                        f'shaderPack={shader.name}\nenableShaders=true\n', encoding='utf-8')
                if name == 'GridWest':
                    (work / 'config/gtceu-client.toml').write_text('[client.ui]\nanimationTime = 375\n')
                # Exercise the production machine layout without the development widget inspector.
                (work / 'config/modularui.toml').write_text('[dev]\ndebugUI = false\n')
                (work / 'config/neoforge-client.toml').write_text('showLoadWarnings = false\n')
                scale = (1 if name == 'GridWest' else 2) + (2 if full_hd else 0)
                size = 'overrideWidth:1920\noverrideHeight:1080\n' if full_hd else ''
                (work / 'options.txt').write_text(
                    options + '\n'
                    f'{size}guiScale:{scale}\n'
                    'key_key.ae2.portable_item_cell:key.keyboard.f22\n'
                    'key_key.ae2.portable_fluid_cell:key.keyboard.f23\n'
                    'onboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:3\nmaxFps:15\n')
            log = LOGS / f'{prefix}-{name}.log'
            with log.open('wb') as out:
                jobs.append(subprocess.Popen(GRADLE + ['run' + kind.capitalize(), f'-Pgame_run_root={work.parent}', *args],
                                             cwd=ROOT, stdout=out, stderr=subprocess.STDOUT))
            return jobs[-1], log

        try:
            server, log = start('server', 'server', ['-Pverify_logins=true'])
            wait_for(server, log, 'Dedicated server took', 210)
            for name in ('GridEast', 'GridWest'):
                client, output = start(name, 'client', [f'-Plogin_port={port}', f'-Plogin_name={name}'])
                wait_for(client, output, 'ModernFix reached bootstrap stage', 150)
            wait_for(server, log, 'Multiplayer grid reconnect passed', 300, jobs[1:])
        except BaseException:
            (root / 'stop-login-test').touch()
            for capture in root.glob('Grid*/client/screenshots/*.png'):
                shutil.copyfile(capture, LOGS / f'failed-{capture.parents[2].name}-{capture.name}')
            raise
        finally:
            for process in jobs:
                process.wait(timeout=420)

        if any(job.returncode for job in jobs):
            raise RuntimeError(f'A game process failed during shutdown. See local/dev/{prefix}-*.log')
        evidence = log.read_text(encoding='utf-8', errors='replace')
        if addon and evidence.count('Better P2P pair linked and named') != 2:
            raise RuntimeError('Missing optional Better P2P link checks')
        if evidence.count('ME detector consent checks passed') != 2:
            raise RuntimeError('Missing independent detector checks')
        if evidence.count('Scheduled quest, mod, preset and gated turn-in passed') != 2:
            raise RuntimeError('Missing independent quest gate or exchange checks')
        if evidence.count('Deferred FTB item reward delivered exactly once') != 2:
            raise RuntimeError('Missing deferred reward checks')
        if 'Team changes, claim access, editor permissions and ME controller revocation passed' not in evidence:
            raise RuntimeError('Missing multiplayer permission or revocation checks')
        if 'Both respawns passed with Curios, Tool Belt, inventory and Corpse' not in evidence:
            raise RuntimeError('Missing real death and equipment checks')
        if 'Multiplayer optical load passed' not in evidence:
            raise RuntimeError('Missing optical load and remote chunk unload')
        if 'Wireless restock and live crafting passed' not in evidence:
            raise RuntimeError('Missing real-player wireless restock and simultaneous crafting check')
        if 'Equipped cells survived datapack reload' not in evidence:
            raise RuntimeError('Missing Curios reload check')
        if 'Portable cell reconnect passed' not in evidence or evidence.count('Equipped shortcut passed for') < 3:
            raise RuntimeError('Missing equipped shortcut or portable cell reconnect check')
        screen_checks = sync_checks = 0
        for name in ('GridEast', 'GridWest'):
            for menu in ('main-menu', 'pause-menu', 'issue-terminal', 'jei-search', 'jei-crafting', 'jei-brewing', 'jei-research', 'jei-nanites', 'grid-map',
                         'item-effects', 'item-effects-next', 'survival-hud', 'gt-macerator', 'inventory', 'creative-inventory',
                         'pattern-content', 'pattern-filtered', 'cable-interface', 'cable-amount',
                         'tag-storage', 'tag-export', 'tag-browser', 'exchange-monitor',
                         *(('better-p2p',) if addon else ()), *(f'skin-{i}' for i in range(6))):
                capture = root / name / 'client/screenshots' / f'{menu}.png'
                suffix = ('-p2p' if addon and menu != 'better-p2p' else '') + ('-1080p' if full_hd else '')
                if modern:
                    suffix += '-modern'
                if shader and name == 'GridEast':
                    suffix += '-shader'
                if full_hd:
                    with capture.open('rb') as png:
                        width, height = struct.unpack('>II', png.read(24)[16:24])
                    if (width, height) != (1920, 1080):
                        raise RuntimeError(f'Expected 1920x1080, got {width}x{height} in {capture}')
                shutil.copyfile(capture, LOGS / f'{name}-{menu}{suffix}.png')
            output = LOGS / f'{prefix}-{name}.log'
            text = output.read_text(encoding='utf-8', errors='replace')
            if 'Survival and creative inventory screens passed' not in text:
                raise RuntimeError(f'Missing player inventory checks in {output}')
            if 'ModularUI macerator passed' not in text:
                raise RuntimeError(f'Missing GregTech machine and atlas checks in {output}')
            if 'Three JEI nanite tabs passed' not in text:
                raise RuntimeError(f'Missing nanite module categories in {output}')
            if 'Survival HUD with extra health, armor, toughness and absorption passed' not in text:
                raise RuntimeError(f'Missing survival HUD checks in {output}')
            if shader and name == 'GridEast':
                if (f'Using shaderpack: {shader.name}' not in text
                        or 'Creating pipeline for dimension minecraft:overworld' not in text):
                    raise RuntimeError(f'Iris failed to activate {shader.name} in {output}')
                for line in text.splitlines():
                    if '[Iris/' not in line or '/ERROR]' not in line:
                        continue
                    if 'Missing program minecraft:pipeline/entity_outline_blit in override list' in line:
                        print('Iris used the vanilla entity outline pass')
                    else:
                        raise RuntimeError(f'Unexpected Iris error in {output}: {line[:240]}')
            if 'Caught error loading resourcepacks' in text:
                raise RuntimeError(f'Resource pack loading failed in {output}')
            if modern:
                if 'CozyUI Modern drew a 3-row chest' not in text or 'file/cozyui' in text.lower():
                    raise RuntimeError(f'Expected procedural chest without CozyUI resource packs in {output}')
            elif ('Loaded 21 container skins' not in text
                  or 'file/CozyUI+_v1.11_no-fonts.zip, file/cozyui-sequent.zip' not in text):
                raise RuntimeError(f'Missing CozyUI+ rules or Sequent overlay in {output}')
            for line in text.splitlines():
                if 'minecraft:textures/atlas/gui.png-atlas' in line:
                    print(name, line.split('Created:')[-1].strip())
            options = (root / name / 'client/options.txt').read_text(encoding='utf-8').splitlines()
            if ('BetterF3, global resources and bilingual Jade and fluid names passed' not in text
                    or 'Patchouli JEI recipe and usage shortcuts passed' not in text):
                raise RuntimeError(f'Missing compatibility checks in {output}')
            if (text.count('guidebook documents') < 2 or 'Ars guidebook search passed' not in text
                    or 'LockObtainFailedException' in text or 'Failed to build the guidebook search index' in text):
                raise RuntimeError(f'Ars guidebook index failed after reload in {output}')
            if ('Missing block model: world_of_silence:item/sculk_slime_' in text
                    or 'Missing textures in model gtoceum_core:' in text
                    or 'Missing block model: gtoceum_core:' in text
                    or 'Missing item model for location gtoceum_core:' in text
                    or "Missing model for variant: 'Block{gtoceum_core:" in text):
                raise RuntimeError(f'Missing pack textures or models in {output}')
            if 'All 33 effects and machine models resolved in three display contexts' not in text:
                raise RuntimeError(f'Missing item render checks in {output}')
            if (root / name / 'client/screenshots/item-effects.png').read_bytes() == (
                    root / name / 'client/screenshots/item-effects-next.png').read_bytes():
                raise RuntimeError(f'Animated items did not advance in {output}')
            if 'JEI quest input and output link passed' not in text:
                raise RuntimeError(f'Missing JEI quest link check in {output}')
            if 'Grid and dimension-aware map pins passed' not in text:
                raise RuntimeError(f'Missing grid and Xaero check in {output}')
            if 'Mounted terminal reopened after recipe sync' in text and 'Map session reset passed' not in text:
                raise RuntimeError(f'Missing Xaero session reset on reconnect in {output}')
            if 'Research tree search passed' not in text:
                raise RuntimeError(f'Missing research screen check in {output}')
            if 'Portable cell screens passed' not in text:
                raise RuntimeError(f'Missing portable cell screens in {output}')
            screen_checks += text.count('Portable cell screens passed')
            sync_checks += text.count('Mounted terminal reopened after recipe sync')
            if 'GenericPacketSplitter.handle(' in text:
                raise RuntimeError(f'Split packet incomplete during reload or reconnect in {output}')
            if ('Inventory gesture checks passed' not in text
                    or 'key_key.inventoryessentials.sort_inventory:key.keyboard.unknown' not in options
                    or 'key_key.invtweaks_sort_either.desc:key.mouse.middle' not in options):
                bindings = [line for line in options if 'sort_inventory' in line or 'sort_either' in line]
                raise RuntimeError(f'Inventory gesture or sort binding check failed in {output}: {bindings}')
            if 'GregTech JEI recipe registration complete' not in text or any(
                'Caught an error from mod plugin' in line and 'gtceu:jei_plugin' in line
                for line in text.splitlines()
            ):
                raise RuntimeError(f'GregTech JEI registration failed or missing in {output}')
        if sync_checks != 1:
            raise RuntimeError('Expected one client to reopen the issued terminal after reload')
        if screen_checks < 3:
            raise RuntimeError('Missing portable cell screens on rejoin')
        print('Multiplayer ME automation, detector consent, terminal reload, reconnect and GregTech JEI passed')


if __name__ == '__main__':
    main()
