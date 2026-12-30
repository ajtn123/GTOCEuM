# SPDX-License-Identifier: MIT
"""Builds and photographs every machine effect in a client that is thrown away afterwards."""
import re
import tempfile
import tomllib
from pathlib import Path

from verify.instances import MODEL_PROBLEMS, copy_client, reject, require, staged_pack
from workspace import LOGS, PACK, digest, gradle, logged


def set_shader(client, shaderpacks, mode):
    """Use the shipped Photon defaults, independent of the staged player's options."""
    config = client / 'config/iris.properties'
    if mode == 'off':
        config.write_text('enableShaders=false\n')
        return
    pin = tomllib.loads((PACK / 'shaderpacks/photon-shader.pw.toml').read_text())
    staged = shaderpacks / pin['filename']
    if not staged.is_file():
        raise ValueError(f'Missing staged shader {staged.name}. Run verify-effects without --reuse.')
    if digest(staged, pin['download']['hash-format']) != pin['download']['hash']:
        raise ValueError(f'Staged {staged.name} does not match the Photon pin.')
    (client / 'shaderpacks').mkdir()
    staged.copy_into(client / 'shaderpacks')
    (PACK / 'shaderpacks' / (staged.name + '.txt')).copy_into(client / 'shaderpacks')
    config.write_text(f'enableShaders=true\nshaderPack={staged.name}\n')


def check_effects(text, screenshots, only, mode, log):
    if failure := re.search(r'Effect gallery failed(?:\r?\n[^\r\n]+)?', text):
        raise ValueError(f'{failure[0][:340]}. See {log}')
    captures = re.findall(r'Effect capture (\S+) shaders=(true|false)', text)
    names = {name for name, _ in captures}
    if 'Effect gallery passed' not in text or not names:
        raise ValueError(f'The effect gallery did not finish. See {log}')
    if 'Error executing task on Server' in text:
        raise ValueError(f'An integrated server task failed. See {log}')
    reject(text, log, *MODEL_PROBLEMS)
    if any((active == 'true') != (mode == 'photon') for _, active in captures):
        raise ValueError(f'Iris did not stay in {mode} mode for every effect. See {log}')
    if names != set(screenshots) or len(names) != len(captures):
        raise ValueError(f'Screenshots are missing or were taken twice. See {log}')
    windows = [name for name, _ in captures if name.startswith('window_')]
    frames = re.findall(r'Effect (rendered|capture) (window_\S+)', text)
    if frames != [(event, name) for name in windows for event in ('rendered', 'capture')]:
        raise ValueError(f'Expected a rendered frame of each window immediately before its capture. See {log}')
    if only and names != set(only.split(',')):
        raise ValueError(f'Unknown or missing effects: {sorted(names ^ set(only.split(",")))}')
    # A picture of an open panel alone cannot prove that the server applied its changes.
    if 'window_chemistry_jei' in names:
        require(text, log, 'Chemistry JEI layouts and costs passed for seven categories and twelve recipes')
    reactors = names & {'window_reactor_ulv', 'window_reactor_lv', 'window_reactor_large'}
    if reactors:
        quotes = re.findall(r'Reactor at (.+?) held the paid batch and displayed ', text)
        positions = re.findall(r'Reactor at (.+?) applied 320 K, 300 kPa and reset on both sides', text)
        if quotes != positions or len(positions) != len(reactors) or len(set(positions)) != len(reactors):
            raise ValueError(f'Expected one synchronized quote and reset for each of {sorted(reactors)}. See {log}')
    if 'window_chemical_plant' in names:
        require(text, log, 'PLANT chamber B lock, ports and preview passed')
    if 'window_chemical_complex' in names:
        require(text, log, 'COMPLEX chamber I lock, ports and preview passed')
    if 'window_plant_restart' in names:
        # The screenshot must show the saved orders on a new controller, before either order is released.
        steps = ['Plant pressure, vacuum and chamber routing passed',
                 'Original Chemical Plant removed before return',
                 'Chemical Plant chunk unloaded and reformed with paused A and held B',
                 'Saved paid Chemical Plant and closed the integrated server',
                 'Reopened Chemical Plant with paused A and held B',
                 'Effect capture window_plant_restart shaders=',
                 'Saved Chemical Plant resumed and delivered both paid orders exactly once']
        require(text, log, *steps)
        if re.findall('|'.join(map(re.escape, steps)), text) != steps:
            raise ValueError(f'Expected each Chemical Plant restart step once and in order. See {log}')


def capture(run, only, mode, timeout_scale):
    name = 'verify-effects' if mode == 'photon' else 'verify-effects-off'
    with tempfile.TemporaryDirectory(dir=run, prefix='effects-') as folder:
        client = Path(folder) / 'client'
        copy_client(run, client, 'renderDistance:16', 'simulationDistance:12', 'maxFps:60')
        set_shader(client, run / 'client/shaderpacks', mode)
        for mod in (client / 'mods').glob('dynamic-fps-*.jar'):
            mod.unlink()  # It slows a client in the background to one frame per second.
        text = logged(gradle('runClient', f'-Pgame_run_root={folder}', f'-Pverify_effects={only or "true"}',
                             f'-Pverify_clientTimeoutScale={timeout_scale}'), name)
        images = (client / 'screenshots').glob('effect-*.png')
        screenshots = {path.stem.removeprefix('effect-'): path for path in images}
        check_effects(text, screenshots, only, mode, f'local/dev/{name}.log')
        for effect, path in screenshots.items():
            path.copy(LOGS / f'{name}-{effect}.png')
    print(f'{len(screenshots)} effects captured with shaders {mode}')


def verify_effects(only=None, shaders='photon', reuse=False, build_local=False, timeout_scale=1):
    run = staged_pack(reuse, build_local)
    for mode in ('photon', 'off') if shaders == 'both' else (shaders,):
        capture(run, only, mode, timeout_scale)
