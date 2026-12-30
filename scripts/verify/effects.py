# SPDX-License-Identifier: MIT
"""Builds and photographs every machine effect in a client that is thrown away afterwards."""
import re
import tempfile
import tomllib
from pathlib import Path

from verify.instances import copy_client, staged_pack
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
    captures = re.findall(r'Effect capture (\S+) shaders=(true|false)', text)
    names = {name for name, _ in captures}
    if 'Effect gallery passed' not in text or not names:
        raise ValueError(f'The effect gallery did not finish. See {log}')
    if 'Error executing task on Server' in text:
        raise ValueError(f'An integrated server task failed. See {log}')
    if 'Failed to load model gtoceum_core:' in text:
        raise ValueError(f'A model did not load. See {log}')
    if any((active == 'true') != (mode == 'photon') for _, active in captures):
        raise ValueError(f'Iris did not stay in {mode} mode for every effect. See {log}')
    if names != set(screenshots) or len(names) != len(captures):
        raise ValueError(f'Screenshots are missing or were taken twice. See {log}')
    if only and names != set(only.split(',')):
        raise ValueError(f'Unknown or missing effects: {sorted(names ^ set(only.split(",")))}')


def capture(run, only, mode):
    name = 'verify-effects' if mode == 'photon' else 'verify-effects-off'
    with tempfile.TemporaryDirectory(dir=run, prefix='effects-') as folder:
        client = Path(folder) / 'client'
        copy_client(run, client, 'renderDistance:16', 'simulationDistance:12', 'maxFps:60')
        set_shader(client, run / 'client/shaderpacks', mode)
        for mod in (client / 'mods').glob('dynamic-fps-*.jar'):
            mod.unlink()  # It slows a client in the background to one frame per second.
        text = logged(gradle('runClient', f'-Pgame_run_root={folder}', f'-Pverify_effects={only or "true"}'), name)
        images = (client / 'screenshots').glob('effect-*.png')
        screenshots = {path.stem.removeprefix('effect-'): path for path in images}
        check_effects(text, screenshots, only, mode, f'local/dev/{name}.log')
        for effect, path in screenshots.items():
            path.copy(LOGS / f'{name}-{effect}.png')
    print(f'{len(screenshots)} effects captured with shaders {mode}')


def verify_effects(only=None, shaders='photon', reuse=False, build_local=False):
    run = staged_pack(reuse, build_local)
    for mode in ('photon', 'off') if shaders == 'both' else (shaders,):
        capture(run, only, mode)
