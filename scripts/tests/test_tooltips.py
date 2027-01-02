# SPDX-License-Identifier: MIT
import pathlib
import unittest
from unittest import mock

from port import tooltips


class TooltipWording(unittest.TestCase):
    def wording(self, changes=None):
        return tooltips.Wording(pathlib.Path('unused'), changes or {})

    def convert(self, code, changes=None):
        wording = self.wording(changes)
        return wording.convert(code, lambda position: 'mill'), wording

    def test_texts_become_keys(self):
        code, wording = self.convert('{ t.feature(t.tr("用emi查看%s", "See %s in EMI", tier)); }')
        self.assertEqual(code, '{ t.feature(t.tr("gtoceum_tooltips.mill.1", tier)); }')
        self.assertEqual(wording.texts['gtoceum_tooltips.mill.1'], ('See %s in JEI', '用JEI查看%s'))

    def test_joined_values_become_arguments(self):
        self.assertEqual(tooltips.template('"Saves " + share + "% of time"'), ('Saves %s%% of time', ['share']))

    def test_changed_lines(self):
        code, wording = self.convert('{ t.feature(t.tr("甲", "A")); t.feature(t.tr("乙", "B")); }',
                                     {'gtoceum_tooltips.mill.1': ('Ours', '我们')})
        self.assertEqual(code, '{ t.feature(t.tr("gtoceum_tooltips.mill.1")); t.feature(t.tr("gtoceum_tooltips.mill.2")); }')
        self.assertEqual(wording.texts, {'gtoceum_tooltips.mill.1': ('Ours', '我们'),
                                         'gtoceum_tooltips.mill.2': ('B', '乙')})

    def test_stale_lines_are_errors(self):
        with mock.patch.multiple(tooltips, BRIEF={}, LEFT_OUT=set()), self.assertRaisesRegex(ValueError, 'mill.9'):
            self.wording({'gtoceum_tooltips.mill.9': ('Ours', '我们')}).write(set())
        for lines in (dict(BRIEF={'mill': {'9': ''}}, LEFT_OUT=set()),
                      dict(BRIEF={}, LEFT_OUT={'gtoceum_tooltips.mill.9', 'gtocore.not.ours'})):
            with mock.patch.multiple(tooltips, **lines), self.assertRaisesRegex(ValueError, r"\['gtoceum_tooltips.mill.9'\]"):
                self.wording().write(set())

    def test_unused_tooltips_are_left_out(self):
        texts = {'Tips': 'final class Tips {\n    static final int USED = OTHER;\n\n    static final int OTHER = 1;\n\n'
                         '    static final int SPARE = 2;\n}\n'}
        pruned = tooltips.prune(texts, 'Tips.USED')['Tips']
        self.assertIn('OTHER = 1', pruned)
        self.assertNotIn('SPARE', pruned)


class BriefTooltips(unittest.TestCase):
    TOOLTIP = ('package port;\n\nimport static port.Slang.Grind;\nimport static port.Slang.Speed;\n\nfinal class Mills {\n'
               '    static final TipSpec MILL = of(t -> {\n%s    });\n}\n')

    def brief(self, *lines):
        """The lines that stay of a tooltip with these lines."""
        code = self.TOOLTIP % ''.join(f'        {line}\n' for line in lines)
        with mock.patch.multiple(tooltips, BRIEF={'mill': {'1': '', '3': 'feature', '5': ''}},
                                 LEFT_OUT={'gtoceum_tooltips.common.a_legend'}):
            self.result = tooltips.brief(code)
        return [line.strip() for line in self.result.split('{\n')[2].split('    }')[0].splitlines()]

    @staticmethod
    def line(key, call='t.feature'):
        return f'{call}(t.tr("gtoceum_tooltips.{key}"));'

    def test_only_brief_lines_stay(self):
        line = self.line
        self.assertEqual(self.brief('t.keepOrder();', line('mill.1'), line('mill.2', 't.lore'), line('mill.3', 't.detail'),
                                    line('kiln.1'), line('common.a_legend')),
                         [line('mill.1'), line('mill.3'), line('kiln.1')])

    def test_titles_go_unless_they_are_needed(self):
        line, heading = self.line, self.line('mill.5', 't.heading')
        plain = 't.heading(Grind);'
        module = 't.heading(AfterModuleInstallation(name));'
        self.assertEqual(self.brief(plain, line('mill.1'), 't.group();', line('mill.3')), [line('mill.1'), line('mill.3')])
        self.assertNotIn('Slang.Grind', self.result)
        # A title that stays ends where GTOCore's next section starts.
        self.assertEqual(self.brief(heading, line('mill.1'), plain, line('mill.3')),
                         [heading, line('mill.1'), 't.group();', line('mill.3')])
        self.assertEqual(self.brief(module, line('mill.1'), 't.group();', line('mill.2')), [module, line('mill.1')])

    def test_stories_leave_the_machines(self):
        code = ('multiblock("mill", "磨坊", Mill::new)\n'
                '            .tips(GTOMachineStories.Mill)\n'
                '            .tips(GTOMachineStories.Mill, GTOMachineTooltips.Mill)\n'
                '            .tips(Tips.stat(StatKind.SPEED, Tx.of(1, 2)), Tips.lore("gtoceum_tooltips.common.a_legend"))\n'
                '            .fromSourceTooltips("GregTech: New Horizons")\n'
                '            .register();')
        with mock.patch.object(tooltips, 'LEFT_OUT', {'gtoceum_tooltips.common.a_legend'}):
            self.assertEqual(tooltips.without_tips(code),
                             'multiblock("mill", "磨坊", Mill::new)\n'
                             '            .tips(GTOMachineTooltips.Mill)\n'
                             '            .tips(Tips.stat(StatKind.SPEED, Tx.of(1, 2)))\n'
                             '            .register();')

    def test_comments_of_lost_tooltips_go(self):
        texts = {'Mills': 'final class Mills {\n    // Water\n    static final int WATER = 1;\n\n    // Wind\n'
                          '    static final int WIND = 2;\n\n    // Steam\n    static final int STEAM = 3;\n}\n'}
        pruned = tooltips.prune(texts, 'Mills.WATER Mills.STEAM')['Mills']
        self.assertEqual([line for line in pruned.splitlines() if line], [
            'final class Mills {', '    // Water', '    static final int WATER = 1;',
            '    // Steam', '    static final int STEAM = 3;', '}'])
