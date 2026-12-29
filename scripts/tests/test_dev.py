# SPDX-License-Identifier: MIT
import unittest
from contextlib import redirect_stderr
from importlib import import_module
from inspect import signature
from io import StringIO
from pathlib import Path
from unittest.mock import patch

import dev


class CommandTests(unittest.TestCase):
    def test_every_command_fits_its_function(self):
        cli = dev.commands()
        for name, parser in cli.group.choices.items():
            with self.subTest(name):
                arguments = vars(parser.parse_args(['x'] if name == 'diagnose' else []))
                module, function = arguments.pop('function').split(':')
                signature(getattr(import_module(module), function)).bind(**arguments)

    def test_other_words_go_to_gradle(self):
        with patch.object(dev, 'gradle', lambda *tasks: list(tasks)), \
                patch('subprocess.call', side_effect=lambda command: command):
            self.assertEqual(dev.main([]), ['build'])
            for command in (['build', '--info'], ['runGameTestServer'], ['-q', 'tasks'], ['clean', 'verify-core']):
                self.assertEqual(dev.main(command), command)
        with redirect_stderr(StringIO()) as errors, self.assertRaises(SystemExit):
            dev.main(['verfy-core'])
        self.assertIn("maybe you meant 'verify-core'", errors.getvalue())

    def test_output_path_is_not_an_exit_status(self):
        with patch('pack.staging.stage', return_value=Path('local/pack-runs/example')) as stage:
            self.assertIsNone(dev.main(['stage', '--published']))
        self.assertFalse(stage.call_args.kwargs['forks'])

    def test_only_given_options_reach_the_function(self):
        with patch('audit.survival.audit_survival') as audit:
            dev.main(['audit-survival', '--tier', 'luv', '--bill', '2', 'a:b'])
        self.assertEqual(audit.call_args.kwargs, dict(targets=['a:b'], tier='LuV', count=2, magic=False, check=False,
                                                      as_json=False))
