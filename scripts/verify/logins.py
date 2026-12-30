# SPDX-License-Identifier: MIT
"""Starts a private server and two clients, plays with both and checks what they log and show."""
import re
import socket
import struct
import subprocess
import tempfile
import time
import tomllib
from pathlib import Path
from zipfile import ZipFile

from verify import fixtures
from verify.instances import MODEL_PROBLEMS, copy_client, copy_server, reject, require, staged_pack
from workspace import LOGS, PACK, ROOT, gradle

PLAYERS = ('GridEast', 'GridWest')
# The server logs these once for each client.
CLIENT_RESULTS = (
    'Better P2P pair linked and named', 'Mana bus, interface and processing pattern menus passed',
    'ME detector consent checks passed', 'Scheduled quest, mod, preset and gated turn-in passed',
    'Deferred FTB item reward delivered exactly once')
SERVER_RESULTS = (
    'Team changes, claim access, editor permissions and ME controller revocation passed',
    'Both respawns passed with Curios, Tool Belt, inventory and Corpse', 'Multiplayer optical load passed',
    'Multiplayer Chemical Plant delivery passed after reload and reconnect',
    'Wireless restock and live crafting passed', 'Equipped cells survived datapack reload',
    'Portable cell reconnect passed')
# Each client logs these.
SCREEN_RESULTS = (
    'Chemistry equipment and creative search passed, standalone=false',
    'Survival and creative inventory screens passed', 'ModularUI macerator passed', 'Three JEI nanite tabs passed',
    'Chemistry JEI layouts and costs passed',
    'Survival HUD with extra health, armor, toughness and absorption passed',
    'BetterF3, global resources and bilingual Jade and fluid names passed',
    'Patchouli JEI recipe and usage shortcuts passed', 'Ars guidebook search passed',
    'All 33 effects and machine models resolved in three display contexts', 'JEI quest input and output link passed',
    'Grid and dimension-aware map pins passed', 'Research tree search passed', 'Portable cell screens passed',
    'Inventory gesture checks passed', 'GregTech JEI recipe registration complete')
SCREEN_PROBLEMS = (
    'Caught error loading resourcepacks', 'Cannot prepare CozyUI Modern', 'Invalid CozyUI Modern SVG',
    'LockObtainFailedException', 'Failed to build the guidebook search index',
    'Missing block model: world_of_silence:item/sculk_slime_', *MODEL_PROBLEMS, 'GenericPacketSplitter.handle(')
SORT_KEYS = ('key_key.inventoryessentials.sort_inventory:key.keyboard.unknown',
             'key_key.invtweaks_sort_either.desc:key.mouse.middle')
SCREENSHOTS = (
    'main-menu', 'pause-menu', 'issue-terminal', 'jei-search', 'jei-crafting', 'jei-brewing', 'jei-research',
    'jei-nanites', 'jei-chemistry', 'grid-map', 'item-effects', 'item-effects-next', 'survival-hud', 'gt-macerator',
    'village-trading',
    'xp-obelisk', 'inventory', 'creative-inventory', 'pattern-content', 'pattern-filtered', 'cable-interface',
    'cable-amount', 'tag-storage', 'tag-export', 'tag-browser', 'exchange-monitor', 'mana-export', 'mana-interface',
    'mana-processing', 'mana-encoded', 'better-p2p', *(f'skin-{index}' for index in range(6)))


def read(log):
    return log.read_text(errors='replace')


def wait_for(process, log, marker, timeout, clients=()):
    end = time.monotonic() + timeout
    while marker not in read(log):
        if any(client.poll() is not None for client in clients):
            raise ValueError(f'A client ended before "{marker}". See local/dev/login-Grid*.log')
        if process.poll() is not None or time.monotonic() > end:
            raise ValueError(f'Missing "{marker}" in {log}')
        time.sleep(1)


def prepare_server(run, server, port, timeout_scale=1):
    copy_server(run, server, f'server-port={port}', 'level-seed=271828', 'online-mode=false',
                'enforce-secure-profile=false', 'spawn-protection=0', timeout_scale=timeout_scale)
    fixtures.add_data_pack(server)
    fixtures.add_detector_chapter(server)


def prepare_client(run, client, name, full_hd, shader):
    copy_client(run, client, *(('overrideWidth:1920', 'overrideHeight:1080') if full_hd else ()),
                f'guiScale:{(1 if name == "GridWest" else 2) + (2 if full_hd else 0)}',
                'key_key.ae2.portable_item_cell:key.keyboard.f22', 'key_key.ae2.portable_fluid_cell:key.keyboard.f23',
                'renderDistance:3', 'maxFps:15')
    fixtures.add_resource_pack(client)
    config = client / 'config'
    (config / 'iris.properties').write_text('enableShaders=false\n')
    if shader and name == 'GridEast':  # The other client stays without shaders for comparison.
        (client / 'shaderpacks').mkdir()
        shader.copy_into(client / 'shaderpacks')
        (config / 'iris.properties').write_text(f'shaderPack={shader.name}\nenableShaders=true\n')
    if name == 'GridWest':
        (config / 'gtceu-client.toml').write_text('[client.ui]\nanimationTime = 375\n')


def play(run, root, full_hd, shader, timeout_scale=1):
    """Runs the server and both clients until the server has seen all checks."""
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    jobs = []

    def start(name, task, *properties):
        log = LOGS / f'login-{name}.log'
        with log.open('wb') as out:
            command = gradle(task, f'-Pgame_run_root={root / name}', f'-Pverify_loginTimeoutScale={timeout_scale}',
                             *properties)
            jobs.append(subprocess.Popen(command, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT))
        return jobs[-1], log

    try:
        prepare_server(run, root / 'server/server', port, timeout_scale)
        server, server_log = start('server', 'runServer', '-Pverify_logins=true')
        wait_for(server, server_log, 'Multiplayer test terrain ready', 210 * timeout_scale)
        for name in PLAYERS:
            prepare_client(run, root / name / 'client', name, full_hd, shader)
            client, log = start(name, 'runClient', f'-Plogin_port={port}', f'-Plogin_name={name}')
            wait_for(client, log, 'ModernFix reached bootstrap stage', 150 * timeout_scale)
        wait_for(server, server_log, 'Multiplayer grid reconnect passed', 300 * timeout_scale, jobs[1:])
    except BaseException:
        (root / 'stop-login-test').touch()
        for screenshot in root.glob('Grid*/client/screenshots/*.png'):
            screenshot.copy(LOGS / f'failed-{screenshot.parents[2].name}-{screenshot.name}')
        raise
    finally:
        for job in jobs:
            job.wait(timeout=420)
    if any(job.returncode for job in jobs):
        raise ValueError('A game failed while it closed. See local/dev/login-*.log')
    return server_log


def check_server(log):
    text = read(log)
    require(text, log, *SERVER_RESULTS)
    for marker in CLIENT_RESULTS:
        if (count := text.count(marker)) != 2:
            raise ValueError(f'Expected "{marker}" twice in {log}, found it {count} times')
    if text.count('Equipped shortcut passed for') < 3:
        raise ValueError(f'Missing shortcuts of equipped cells in {log}')


def check_shader(text, log, shader):
    require(text, log, f'Using shaderpack: {shader.name}', 'Creating pipeline for dimension minecraft:overworld')
    outline = 'Missing program minecraft:pipeline/entity_outline_blit in override list'  # Iris then uses the game's.
    if errors := [line for line in text.splitlines() if '[Iris/' in line and '/ERROR]' in line and outline not in line]:
        raise ValueError(f'Unexpected Iris error in {log}: {errors[0][:240]}')


def check_client(text, log, options):
    pastoral = tomllib.loads((PACK / 'resourcepacks/pastoral.pw.toml').read_text())['filename']
    require(text, log, *SCREEN_RESULTS, f'file/{pastoral}', 'file/pastoral-compat.zip')
    reject(text, log, *SCREEN_PROBLEMS)
    if text.count('guidebook documents') < 2:
        raise ValueError(f'The Ars guidebook was not indexed again after the reload in {log}')
    if 'Mounted terminal reopened after recipe sync' in text:
        require(text, log, 'Map session reset passed')
        phases = re.findall(r'Chemistry JEI checks passed after (recipe sync|reconnect)', text)
        if phases != ['recipe sync', 'reconnect']:
            raise ValueError(f'Missing or repeated chemistry JEI checks across recipe sync and reconnect in {log}')
    if any('Caught an error from mod plugin' in line and 'gtceu:jei_plugin' in line for line in text.splitlines()):
        raise ValueError(f"GregTech's JEI plugin failed in {log}")
    if missing := set(SORT_KEYS) - set(options.splitlines()):
        raise ValueError(f'The keys for sorting are not saved in {log}: {sorted(missing)}')


def save_screenshots(folder, name, full_hd, shaded):
    suffix = ('-1080p' if full_hd else '') + ('-shader' if shaded else '')
    for screen in SCREENSHOTS:
        screenshot = folder / f'{screen}.png'
        content = screenshot.read_bytes()
        if full_hd and (size := struct.unpack('>II', content[16:24])) != (1920, 1080):
            raise ValueError(f'Expected 1920 × 1080 in {screenshot}, got {size[0]} × {size[1]}')
        (LOGS / f'{name}-{screen}{suffix}.png').write_bytes(content)
    if (folder / 'item-effects.png').read_bytes() == (folder / 'item-effects-next.png').read_bytes():
        raise ValueError(f'The animated items did not move for {name}')


def verify_logins(full_hd=False, shader=None, timeout_scale=1):
    if shader:
        with ZipFile(shader) as archive:
            if not any(path.startswith('shaders/') for path in archive.namelist()):
                raise ValueError(f'{shader} has no shaders/ folder')
    run = staged_pack(reuse=True, build_local=False)
    with tempfile.TemporaryDirectory(dir=run, prefix='logins-') as folder:
        root = Path(folder)
        check_server(play(run, root, full_hd, shader, timeout_scale))
        screens = reopened = 0
        for name in PLAYERS:
            client, log = root / name / 'client', LOGS / f'login-{name}.log'
            text = read(log)
            shaded = bool(shader) and name == 'GridEast'
            save_screenshots(client / 'screenshots', name, full_hd, shaded)
            check_client(text, log, (client / 'options.txt').read_text())
            if shaded:
                check_shader(text, log, shader)
            for size in re.findall(r'Created: (.*minecraft:textures/atlas/gui\.png-atlas.*)', text):
                print(name, size.strip())
            screens += text.count('Portable cell screens passed')
            reopened += text.count('Mounted terminal reopened after recipe sync')
        if reopened != 1:
            raise ValueError('Expected one client to reopen the issued terminal after the reload')
        if screens < 3:
            raise ValueError('Missing portable cell screens after rejoining')
    print('Multiplayer ME automation, detector consent, terminal reload, reconnect and GregTech JEI passed')
