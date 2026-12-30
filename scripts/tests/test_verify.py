# SPDX-License-Identifier: MIT
import hashlib
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import dev
from verify import effects, flight, instances, logins
from verify.flight import check_flight
from verify.gametests import check_results


class ClientTests(unittest.TestCase):
    def test_only_the_disposable_client_disables_the_widget_inspector(self):
        with tempfile.TemporaryDirectory() as folder, patch.object(instances, 'PACK', Path(folder)):
            stage = Path(folder) / 'stage'
            client = Path(folder) / 'test'
            (Path(folder) / 'options.txt').write_text('guiScale:2\n')
            config = Path('config/modularui.toml')
            original = stage / 'client' / config
            original.parent.mkdir(parents=True)
            original.write_text('[dev]\ndebugUI = true\n')
            instances.copy_client(stage, client, folders=('config',))
            self.assertIn('debugUI = false', (client / config).read_text())
            self.assertIn('debugUI = true', original.read_text())

    def test_limit_reaches_the_selected_client(self):
        for module in (effects, flight):
            command = 'verify-' + module.__name__.split('.')[-1]
            with (self.subTest(command=command), tempfile.TemporaryDirectory() as folder,
                  patch.object(module, 'staged_pack', return_value=Path(folder)),
                  patch.object(module, 'copy_client'), patch.object(effects, 'set_shader'),
                  patch.object(module, 'gradle', side_effect=lambda *args: args),
                  patch.object(module, 'logged', side_effect=InterruptedError) as launched):
                for options, expected in (([], 1), (['--timeout-scale', '4'], 4)):
                    with self.assertRaises(InterruptedError):
                        dev.main([command, '--reuse', *options])
                    args = launched.call_args.args[0]
                    self.assertEqual(args[0], 'runClient')
                    self.assertIn(f'-Pverify_clientTimeoutScale={expected}', args)
                with patch('sys.stderr'), self.assertRaises(SystemExit):
                    dev.main([command, '--timeout-scale', '0'])


class LoginTests(unittest.TestCase):
    def test_chemistry_is_rechecked_on_the_returning_client(self):
        with tempfile.TemporaryDirectory() as folder, patch.object(logins, 'PACK', Path(folder)):
            pack = Path(folder) / 'resourcepacks/pastoral.pw.toml'
            pack.parent.mkdir()
            pack.write_text('filename = "pastoral.zip"\n')
            options = '\n'.join(logins.SORT_KEYS)
            log = '\n'.join((*logins.SCREEN_RESULTS, 'file/pastoral.zip', 'file/pastoral-compat.zip',
                             'guidebook documents', 'guidebook documents', ''))
            logins.check_client(log, 'other.log', options)
            returned = log + 'Mounted terminal reopened after recipe sync\nMap session reset passed\n'
            sync = 'Chemistry JEI checks passed after recipe sync\n'
            reconnect = 'Chemistry JEI checks passed after reconnect\n'
            logins.check_client(returned + sync + reconnect, 'returning.log', options)
            for phases in (sync, reconnect, reconnect + sync, sync + sync + reconnect):
                with self.subTest(phases=phases), self.assertRaisesRegex(ValueError, 'chemistry JEI'):
                    logins.check_client(returned + phases, 'returning.log', options)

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
    def test_chemistry_screens_require_the_interactions(self):
        names = ['window_chemistry_jei', 'window_reactor_ulv', 'window_reactor_lv', 'window_reactor_large',
                 'window_chemical_plant', 'window_chemical_complex', 'window_plant_restart']
        captures = [f'Effect rendered {name} on Screen\nEffect capture {name} shaders=false' for name in names]
        captures.append('Effect gallery passed')
        actions = ['Chemistry JEI layouts and costs passed for seven categories and twelve recipes',
                   *(f'Reactor at {pos} held the paid batch and displayed [quote]\n'
                     f'Reactor at {pos} applied 320 K, 300 kPa and reset on both sides' for pos in range(3)),
                   'PLANT chamber B lock, ports and preview passed',
                   'COMPLEX chamber I lock, ports and preview passed',
                   'Plant pressure, vacuum and chamber routing passed',
                   'Chemical Plant chunk unloaded and reformed with paused A and held B',
                   'Saved paid Chemical Plant and closed the integrated server',
                   'Reopened Chemical Plant with paused A and held B',
                   'Saved Chemical Plant resumed and delivered both paid orders exactly once']
        text = '\n'.join(captures + actions)
        effects.check_effects(text, names, ','.join(names), 'off', 'test.log')
        for action in actions:
            with self.subTest(missing=action), self.assertRaises(ValueError):
                effects.check_effects(text.replace(action, ''), names, None, 'off', 'test.log')
        with self.assertRaisesRegex(ValueError, 'synchronized'):
            effects.check_effects(text.replace(actions[1], actions[2]), names, None, 'off', 'test.log')
        with self.assertRaisesRegex(ValueError, 'synchronized'):
            effects.check_effects(text.replace('at 1 held', 'at 4 held'), names, None, 'off', 'test.log')
        with self.assertRaisesRegex(ValueError, 'does not form'):
            effects.check_effects('Effect gallery failed\r\nIllegalStateException: reactor does not form',
                                  [], None, 'off', 'test.log')
        # A filtered run needs only the one action it was asked to exercise.
        effects.check_effects('\n'.join([captures[1], actions[1], captures[-1]]), names[1:2], names[1], 'off', 'test.log')

    def test_window_capture_must_follow_its_rendered_frame(self):
        names = ['window_chemistry_jei']
        ready = 'Chemistry JEI layouts and costs passed for seven categories and twelve recipes'
        rendered = 'Effect rendered window_chemistry_jei on RecipesGui'
        capture = 'Effect capture window_chemistry_jei shaders=false'
        for sequence in ([capture], [capture, rendered], [rendered, rendered, capture],
                         ['Effect rendered window_reactor_lv on Screen', capture]):
            with self.subTest(sequence=sequence), self.assertRaisesRegex(ValueError, 'rendered frame'):
                text = '\n'.join([ready, *sequence, 'Effect gallery passed'])
                effects.check_effects(text, names, None, 'off', 'test.log')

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
            (log + '\nFailed to load model gregtech_chemistry:models/block/machine/heated_reactor.json', names, None),
            (log + '\nMissing block model: gregtech_chemistry:block/machine/electrochemical_cell', names, None),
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
                        'Failed to load model gregtech_chemistry:models/block/machine/process_plant.json',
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
