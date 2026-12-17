# SPDX-License-Identifier: MIT
from pathlib import Path
import tempfile
import unittest

from workflow import check_flight, check_verification


class VerificationTests(unittest.TestCase):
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
