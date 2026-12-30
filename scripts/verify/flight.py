# SPDX-License-Identifier: MIT
"""Flies from Earth to the Moon and back in a client that is thrown away afterwards."""
import re
import tempfile
from pathlib import Path

from verify.instances import MODEL_PROBLEMS, copy_client, reject, require, staged_pack
from workspace import LOGS, gradle, logged

SCREENSHOTS = ('earth-research', 'earth-grid', 'earth-stock', 'earth-warning', 'orbit-elevator', 'earth-ascent',
               'earth-map', 'earth-ring', 'moon-descent', 'moon-ascent', 'earth-descent')


def check_flight(text, log):
    # Name the phase that failed first. Later checks only miss what it did not reach.
    if failure := re.search(r'Survival flight failed in [^\r\n]+(?:\r?\n[^\r\n]+)?', text):
        raise ValueError(f'{failure[0][:340]}. See {log}')
    reject(text, log, 'Caught error loading resourcepacks', 'Received passengers for unknown entity',
           *MODEL_PROBLEMS)
    require(text, log, 'Saturn Ring shelter and roof breach verified',
            "Survival grid map showed the pilot's powered storage array", 'Survival flight passed')


def check_frames(text, log):
    screens = {'earth-research': 'ResearchScreen', 'earth-grid': 'GridScreen', 'earth-stock': 'SetStockAmountScreen',
               'earth-map': 'StarMapScreen', 'earth-ring': 'StarMapScreen'}
    rendered = re.findall(r'Flight rendered (\S+) on (\S+)', text)
    if rendered != [(name, screens.get(name, 'HUD')) for name in SCREENSHOTS]:
        raise ValueError(f'Expected each flight screen to render in order before capture. Got {rendered}. See {log}')
    warning = text.find('Flight received Saturn Ring warning')
    drawn = text.find('Flight drew Saturn Ring warning on two HUD frames')
    if not text.index('Flight rendered earth-stock') < warning < drawn < text.index('Flight rendered earth-warning'):
        raise ValueError(f'Missing Saturn Ring warning or HUD refresh before the flight screenshot. See {log}')


def verify_flight(reuse=False, build_local=False, timeout_scale=1, shaders='staged'):
    run = staged_pack(reuse, build_local)
    with tempfile.TemporaryDirectory(dir=run, prefix='flight-') as folder:
        client = Path(folder) / 'client'
        copy_client(run, client, 'renderDistance:3', 'simulationDistance:5', 'maxFps:30',
                    folders=('mods', 'config', 'resourcepacks', 'shaderpacks'))
        if shaders == 'off':
            (client / 'config/iris.properties').write_text('enableShaders=false\n')
        text = logged(gradle('runClient', f'-Pgame_run_root={folder}', '-Pverify_flight=true',
                             f'-Pverify_clientTimeoutScale={timeout_scale}'), 'verify-flight')
        check_flight(text, 'local/dev/verify-flight.log')
        check_frames(text, 'local/dev/verify-flight.log')
        for name in SCREENSHOTS:
            screenshot = client / f'screenshots/{name}.png'
            if not screenshot.exists():
                raise ValueError(f'Missing screenshot {name}. See local/dev/verify-flight.log')
            screenshot.copy(LOGS / f'verify-flight-{name}.png')
    print('Survival flight passed')
