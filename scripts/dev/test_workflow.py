# SPDX-License-Identifier: MIT
import hashlib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from workflow import check_effects, check_flight, check_verification, effect_shader


class VerificationTests(unittest.TestCase):
    def test_effect_screenshots(self):
        log = 'Effect capture star shaders=true\nEffect capture fusion shaders=true\nEffect gallery passed'
        names = ['star', 'fusion']
        check_effects(log, names, 'fusion,star', 'photon', 'test.log')
        check_effects(log.replace('true', 'false'), names, None, 'off', 'test.log')
        for bad, images, only in [
            (log.replace('true', 'false', 1), names, None),
            (log, ['fusion'], None),
            (log, names, 'fusion,typo'),
            (log.replace('passed', 'failed'), names, None),
            ('Effect gallery passed', [], None),
            (log + '\nEffect capture star shaders=true', names, None),
            (log + '\nFailed to load model gtoceum_core:broken', names, None),
        ]:
            with self.subTest(bad=bad, images=images, only=only), self.assertRaises(ValueError):
                check_effects(bad, images, only, 'photon', 'test.log')
        with self.assertRaisesRegex(ValueError, 'Iris'):
            check_effects(log, names, None, 'off', 'test.log')

    def test_effect_shader_uses_only_the_pin(self):
        with tempfile.TemporaryDirectory() as tmp, patch('workflow.ROOT', Path(tmp)):
            stage = Path(tmp) / 'stage'
            stage.mkdir()
            source = stage / 'photon.zip'
            source.write_bytes(b'fixture')
            (stage / 'photon.zip.txt').write_text('player overrides')
            pin = Path(tmp) / 'pack/shaderpacks/photon-shader.pw.toml'
            pin.parent.mkdir(parents=True)
            pin.write_text('filename="photon.zip"\n[download]\nhash-format="sha512"\n'
                           f'hash="{hashlib.sha512(source.read_bytes()).hexdigest()}"\n')
            client = Path(tmp) / 'client'
            (client / 'config').mkdir(parents=True)
            config = client / 'config/iris.properties'
            effect_shader(client, stage, 'off')
            self.assertEqual(config.read_text(), 'enableShaders=false\n')
            self.assertFalse((client / 'shaderpacks').exists())
            effect_shader(client, stage, 'photon')
            self.assertEqual(config.read_text(), 'enableShaders=true\nshaderPack=photon.zip\n')
            self.assertEqual([p.name for p in (client / 'shaderpacks').iterdir()], ['photon.zip'])
            source.write_bytes(b'bad')
            with self.assertRaisesRegex(ValueError, 'Photon pin'):
                effect_shader(client, stage, 'photon')
            source.unlink()
            with self.assertRaisesRegex(ValueError, 'Missing staged shader'):
                effect_shader(client, stage, 'photon')

    def test_flight(self):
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

    def check(self, cases, counts=(), selected='example', pack=False):
        with tempfile.TemporaryDirectory() as tmp:
            xml = Path(tmp) / 'report.xml'
            xml.write_text(f'<testsuite>{cases}</testsuite>', encoding='utf-8')
            check_verification({'status': 'passed', 'recipe_ids': counts}, xml, selected, pack)

    def test_exact_selection(self):
        self.check('<testcase name="gtoceum_core:example"/>')
        for cases in ('', '<testcase name="gtoceum_core:other"/>'):
            with self.subTest(cases=cases), self.assertRaises(ValueError):
                self.check(cases)

    def test_unsuccessful_cases(self):
        for result in ('failure', 'error', 'skipped'):
            with self.subTest(result=result), self.assertRaises(ValueError):
                self.check(f'<testcase name="gtoceum_core:example"><{result}/></testcase>')

    def test_pack_reload(self):
        case = '<testcase name="gtoceum_core:datapack_reload"/>'
        self.check(case, [100, 100], 'datapack_reload', True)
        for counts in ([], [100], [100, 99]):
            with self.subTest(counts=counts), self.assertRaises(ValueError):
                self.check(case, counts, 'datapack_reload', True)
