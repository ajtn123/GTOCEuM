# SPDX-License-Identifier: MIT
"""Copies of the staged pack that are thrown away after a run, and the checks of their logs."""
import shutil

from build import build_mods
from pack import staging
from workspace import PACK, ROOT, staged_run

EULA = ROOT / 'mods/stellaris-far-orbits/run/server/eula.txt'
MODEL_PROBLEMS = ('Missing block model: minecraft:block/',  # No mod of the pack refers to a missing one.
                  'net.minecraft.client.renderer.Sheets loaded too early',
                  *(marker + owner + ':' for owner in ('gtceu', 'gtoceum_core', 'gregtech_chemistry')
                    for marker in ('Failed to load model ', 'Missing block model: ', 'Missing textures in model ',
                                   'Missing item model for location ', "Missing model for variant: 'Block{",
                                   "Missing FluidModel for fluid '")))


def staged_pack(reuse, build_local):
    """The run folder of the current pack index, filled again unless it is reused."""
    if not reuse:
        return staging.stage(build_local)
    run = staged_run()
    if not any((run / 'gameTestServer/mods').glob('*.jar')):
        raise ValueError('The current pack index is not staged. Run the command without --reuse.')
    return run


def copy_client(run, client, *options, folders=('mods', 'config', 'resourcepacks')):
    for folder in folders:
        shutil.copytree(run / 'client' / folder, client / folder)
    # Errors while loading still stop the client. Warnings stay in the log.
    (client / 'config/neoforge-client.toml').write_text('showLoadWarnings = false\n')
    # The development widget inspector would cover the controls in player screenshots.
    (client / 'config/modularui.toml').write_text('[dev]\ndebugUI = false\n')
    lines = [(PACK / 'options.txt').read_text().rstrip(), 'onboardAccessibility:false', 'pauseOnLostFocus:false',
             *options]
    (client / 'options.txt').write_text('\n'.join(lines) + '\n')


def copy_server(run, server, *properties, timeout_scale=1):
    """Copies the staged server. It only listens to this computer."""
    if not 1 <= timeout_scale <= ((1 << 63) - 1) // 60_000:
        raise ValueError('The test server watchdog needs a positive timeout in signed 64-bit milliseconds.')
    if not EULA.is_file() or 'eula=true' not in EULA.read_text().splitlines():
        raise ValueError(f'Accept the EULA for test servers in {EULA.relative_to(ROOT)} first.')
    for folder in ('mods', 'config'):
        shutil.copytree(run / 'server' / folder, server / folder)
    EULA.copy_into(server)
    lines = ['server-ip=127.0.0.1', 'view-distance=3', 'simulation-distance=3', 'pause-when-empty-seconds=-1',
             *properties]
    if timeout_scale != 1:
        lines.append(f'max-tick-time={60_000 * timeout_scale}')
    (server / 'server.properties').write_text('\n'.join(lines) + '\n')


def require(text, log, *markers):
    if missing := [marker for marker in markers if marker not in text]:
        raise ValueError(f'Missing in {log}: {"; ".join(missing)}')


def reject(text, log, *markers):
    for line in text.splitlines():
        if any(marker in line for marker in markers):
            raise ValueError(f'Problem in {log}: {line.strip()[:300]}')
