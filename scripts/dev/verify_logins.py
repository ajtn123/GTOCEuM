# SPDX-License-Identifier: MIT
"""Start a private disposable server and two real development clients on loopback."""
import argparse
import hashlib
import shutil
import socket
import struct
import subprocess
import tempfile
import time
from pathlib import Path

from workflow import GRADLE, LOGS, ROOT


def wait_for(process, log, marker, timeout):
    end = time.monotonic() + timeout
    while marker not in log.read_text(encoding='utf-8', errors='replace'):
        if process.poll() is not None or time.monotonic() > end:
            raise RuntimeError(f'Missing {marker} in {log}')
        time.sleep(1)


def main():
    parser = argparse.ArgumentParser(prog='dev.ps1 verify-logins')
    parser.add_argument('--1080p', dest='full_hd', action='store_true', help='Capture 1920×1080 at GUI scales 3 and 4')
    full_hd = parser.parse_args().full_hd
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
            if kind == 'server':
                shutil.copyfile(eula, work / 'eula.txt')
                (work / 'server.properties').write_text(
                    f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nenforce-secure-profile=false\n'
                    'level-seed=271828\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\npause-when-empty-seconds=-1\n')
            else:
                shutil.copytree(profile / 'client/resourcepacks', work / 'resourcepacks')
                if name == 'GridWest':
                    (work / 'config/gtceu-client.toml').write_text('[client.ui]\nanimationTime = 375\n')
                (work / 'config/neoforge-client.toml').write_text('showLoadWarnings = false\n')
                scale = (1 if name == 'GridWest' else 2) + (2 if full_hd else 0)
                size = 'overrideWidth:1920\noverrideHeight:1080\n' if full_hd else ''
                (work / 'options.txt').write_text(
                    (ROOT / 'pack/options.txt').read_text().rstrip() + '\n'
                    f'{size}guiScale:{scale}\n'
                    'key_key.ae2.portable_item_cell:key.keyboard.f22\n'
                    'key_key.ae2.portable_fluid_cell:key.keyboard.f23\n'
                    'onboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:3\nmaxFps:15\n')
            log = LOGS / f'login-{name}.log'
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
            wait_for(server, log, 'Multiplayer grid reconnect passed', 230)
        finally:
            for process in jobs:
                process.wait(timeout=420)

        evidence = (LOGS / 'login-server.log').read_text(encoding='utf-8', errors='replace')
        if 'Equipped cells survived datapack reload' not in evidence:
            raise RuntimeError('Missing Curios reload check')
        if 'Portable cell reconnect passed' not in evidence or evidence.count('Equipped shortcut passed for') < 3:
            raise RuntimeError('Missing equipped shortcut or portable cell reconnect check')
        screen_checks = 0
        for name in ('GridEast', 'GridWest'):
            for menu in ('main-menu', 'pause-menu', 'issue-terminal', 'jei-search', 'jei-crafting', 'jei-brewing',
                         *(f'skin-{i}' for i in range(6))):
                capture = root / name / 'client/screenshots' / f'{menu}.png'
                suffix = '-1080p' if full_hd else ''
                if full_hd:
                    with capture.open('rb') as png:
                        width, height = struct.unpack('>II', png.read(24)[16:24])
                    if (width, height) != (1920, 1080):
                        raise RuntimeError(f'Expected 1920x1080, got {width}x{height} in {capture}')
                shutil.copyfile(capture, LOGS / f'{name}-{menu}{suffix}.png')
            output = LOGS / f'login-{name}.log'
            text = output.read_text(encoding='utf-8', errors='replace')
            if 'Loaded 21 container skins' not in text or 'Caught error loading resourcepacks' in text:
                raise RuntimeError(f'CozyUI+ container rules did not load in {output}')
            if 'file/CozyUI+_v1.11_no-fonts.zip, file/cozyui-sequent.zip' not in text:
                raise RuntimeError(f'Missing CozyUI Sequent overlay in {output}')
            options = (root / name / 'client/options.txt').read_text(encoding='utf-8').splitlines()
            if 'Research tree search passed' not in text:
                raise RuntimeError(f'Missing research screen check in {output}')
            if 'Portable cell screens passed' not in text:
                raise RuntimeError(f'Missing portable cell screens in {output}')
            screen_checks += text.count('Portable cell screens passed')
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
        if screen_checks < 3:
            raise RuntimeError('Missing portable cell screens on rejoin')
        print('Multiplayer grid and portable cell reconnect, screens and GregTech JEI registration passed')


if __name__ == '__main__':
    main()
