# SPDX-License-Identifier: MIT
import hashlib
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from verify import effects, logins
from verify.flight import check_flight
from verify.gametests import check_results


class LoginTests(unittest.TestCase):
    def test_session_limits_match_on_the_server_and_both_clients(self):
        with (tempfile.TemporaryDirectory() as folder, patch.object(logins, 'LOGS', Path(folder)),
              patch.object(logins.socket, 'socket'), patch.object(logins, 'prepare_server'),
              patch.object(logins, 'prepare_client'),
              patch.object(logins, 'gradle', side_effect=lambda *args: args),
              patch.object(logins.subprocess, 'Popen') as process, patch.object(logins, 'wait_for') as wait):
            process.return_value.returncode = 0
            for args, scale in (((), 1), ((4,), 4)):
                process.reset_mock()
                wait.reset_mock()
                logins.play(None, Path(folder), False, None, *args)
                launches = [call.args[0] for call in process.call_args_list]
                self.assertEqual([cmd[0] for cmd in launches], ['runServer', 'runClient', 'runClient'])
                for cmd in launches:
                    self.assertIn(f'-Pverify_loginTimeoutScale={scale}', cmd)
                self.assertEqual([call.args[3] for call in wait.call_args_list],
                                 [scale * n for n in (210, 150, 150, 300)])
                self.assertEqual(wait.call_args.args[2], 'Multiplayer grid reconnect passed')


class EffectTests(unittest.TestCase):
    def test_screenshots(self):
        log = 'Effect capture star shaders=true\nEffect capture fusion shaders=true\nEffect gallery passed'
        names = ['star', 'fusion']
        effects.check_effects(log, names, 'fusion,star', 'photon', 'test.log')
        effects.check_effects(log.replace('true', 'false'), names, None, 'off', 'test.log')
        for bad, images, only in [
            (log.replace('true', 'false', 1), names, None),
            (log, ['fusion'], None),
            (log, names, 'fusion,typo'),
            (log.replace('passed', 'failed'), names, None),
            ('Effect gallery passed', [], None),
            (log + '\nError executing task on Server', names, None),
            (log + '\nEffect capture star shaders=true', names, None),
            (log + '\nFailed to load model gtoceum_core:broken', names, None),
        ]:
            with self.subTest(bad=bad, images=images, only=only), self.assertRaises(ValueError):
                effects.check_effects(bad, images, only, 'photon', 'test.log')
        with self.assertRaisesRegex(ValueError, 'Iris'):
            effects.check_effects(log, names, None, 'off', 'test.log')

    def test_shader_is_the_pinned_one(self):
        with tempfile.TemporaryDirectory() as folder, patch.object(effects, 'PACK', Path(folder)):
            stage = Path(folder) / 'stage'
            stage.mkdir()
            source = stage / 'photon.zip'
            source.write_bytes(b'fixture')
            (stage / 'photon.zip.txt').write_text('player overrides')
            pin = Path(folder) / 'shaderpacks/photon-shader.pw.toml'
            pin.parent.mkdir()
            (pin.parent / 'photon.zip.txt').write_text('NORMAL_MAPPING=true\n')
            pin.write_text('filename="photon.zip"\n[download]\nhash-format="sha512"\n'
                           f'hash="{hashlib.sha512(source.read_bytes()).hexdigest()}"\n')
            client = Path(folder) / 'client'
            (client / 'config').mkdir(parents=True)
            config = client / 'config/iris.properties'
            effects.set_shader(client, stage, 'off')
            self.assertEqual(config.read_text(), 'enableShaders=false\n')
            self.assertFalse((client / 'shaderpacks').exists())
            effects.set_shader(client, stage, 'photon')
            self.assertEqual(config.read_text(), 'enableShaders=true\nshaderPack=photon.zip\n')
            self.assertEqual({path.name for path in (client / 'shaderpacks').iterdir()}, {'photon.zip', 'photon.zip.txt'})
            self.assertEqual((client / 'shaderpacks/photon.zip.txt').read_text(), 'NORMAL_MAPPING=true\n')
            source.write_bytes(b'bad')
            with self.assertRaisesRegex(ValueError, 'Photon pin'):
                effects.set_shader(client, stage, 'photon')
            source.unlink()
            with self.assertRaisesRegex(ValueError, 'Missing staged shader'):
                effects.set_shader(client, stage, 'photon')


class FlightTests(unittest.TestCase):
    def test_log(self):
        trip = 'Saturn Ring shelter and roof breach verified\nSurvival flight passed'
        with self.assertRaisesRegex(ValueError, 'grid map'):
            check_flight(trip, 'flight')
        success = "Survival grid map showed the pilot's powered storage array\n" + trip
        check_flight(success, 'flight')
        for warning in ['Failed to load model gtoceum_core:models/item/unit.json',
                        'Received passengers for unknown entity', 'Caught error loading resourcepacks']:
            with self.subTest(warning=warning), self.assertRaises(ValueError):
                check_flight(warning + '\n' + success, 'flight')
        with self.assertRaisesRegex(ValueError, 'shelter'):
            check_flight('Survival flight passed', 'flight')
        with self.assertRaisesRegex(ValueError, 'Breached roof'):
            check_flight('Survival flight failed in DISCOVERY\r\nIllegalStateException: Breached roof', 'flight')


class GameTestReports(unittest.TestCase):
    def check(self, cases, counts=(), test='example', reload=False):
        with tempfile.TemporaryDirectory() as folder:
            report = Path(folder) / 'report.xml'
            report.write_text(f'<testsuite>{cases}</testsuite>')
            check_results({'status': 'passed', 'recipe_ids': counts}, report, test, reload)

    def test_exact_selection(self):
        self.check('<testcase name="gtoceum_core:example"/>')
        for cases in ('', '<testcase name="gtoceum_core:other"/>', '<testcase '):
            with self.subTest(cases=cases), self.assertRaises(ValueError):
                self.check(cases)

    def test_unsuccessful_cases(self):
        for result in ('failure', 'error', 'skipped'):
            with self.subTest(result=result), self.assertRaises(ValueError):
                self.check(f'<testcase name="gtoceum_core:example"><{result}/></testcase>')

    def test_reload(self):
        case = '<testcase name="gtoceum_core:datapack_reload"/>'
        self.check(case, [100, 100], 'datapack_reload', True)
        for counts in ([], [100], [100, 99]):
            with self.subTest(counts=counts), self.assertRaises(ValueError):
                self.check(case, counts, 'datapack_reload', True)
