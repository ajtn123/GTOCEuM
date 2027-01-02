# SPDX-License-Identifier: MIT
import json
import tempfile
import unittest
from copy import deepcopy
from pathlib import Path
from unittest.mock import patch

import dev
from audit.routes import (LARGE, REACTOR, STILL, TOWER, access_changes, check_reload, delta, group_copies, progression,
                          review_routes, snapshot)
from verify import gametests
from workspace import digest


def amount(key, quantity=1, chance=10000):
    return dict(choices=[key], quantity=quantity, chance=chance, maxChance=10000)


def route(machine=REACTOR, **cost):
    recipe = dict(machine=machine, inputs=[amount('ore')], outputs=[amount('dust')], conditions=[],
                  amperage=1, voltage=30, duration=100, startupEU=0)
    recipe.update(cost)
    return dict(recipe=recipe, gates=dict(stations=[]))


class RouteTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.folder = Path(directory.name)

    def write(self, name, obj):
        path = self.folder / name
        path.write_text(json.dumps(obj))
        return path

    def test_power_output_is_independent_of_input_and_stored_energy(self):
        release = 'fuel_cell_energy_release/iron_chromium_release'
        charge = 'fuel_cell_energy_absorption/iron_chromium_charge'
        rows = {charge: route(voltage=1, duration=20), release: route(voltage=0, duration=200)}

        def capture():
            return snapshot(self.write('cells.json', dict(context={}, routes=rows)), ())

        legacy = capture()
        rows[charge]['convertedEnergy'] = 167772
        rows[release]['outputEUPerTick'] = 167772
        active = capture()
        self.assertEqual(delta(legacy, active)['changed'],
                         {charge: ['convertedEnergy'], release: ['outputEUPerTick']})
        self.assertEqual(active['routes'][release]['baseEU'], 0)
        self.assertNotIn('outputEUPerTick', legacy['routes'][release])
        rows[release]['outputEUPerTick'] += 1
        with self.assertRaisesRegex(ValueError, 'changed across reload'):
            check_reload(delta(active, capture()))
        for field, path in (('convertedEnergy', charge), ('outputEUPerTick', release)):
            for invalid in (0, -1, None, True, '1'):
                with self.subTest(field=field, invalid=invalid), self.assertRaisesRegex(ValueError, field):
                    rows[path][field] = invalid
                    capture()
            rows[path][field] = 167772

    def test_rejected_parent_does_not_hide_a_surviving_large_reactor_job(self):
        small, large = REACTOR + '/cold', LARGE + '/cold'
        rows = {small: dict(route(), indexed=False), large: dict(route(LARGE), indexed=True)}
        before = snapshot(self.write('before.json', dict(context={}, routes=rows)), ())
        self.assertEqual(set(before['routes']), {large})
        self.assertEqual(set(before['inactive']), {small})
        rows[small]['recipe']['duration'] += 1
        changed = snapshot(self.write('changed.json', dict(context={}, routes=rows)), ())
        with self.assertRaisesRegex(ValueError, 'inactive'):
            check_reload(delta(before, changed))
        rows[small] = route()  # Older active snapshots have no lookup flag.
        after = snapshot(self.write('after.json', dict(context={}, routes=rows)), ())
        self.assertEqual(set(after['routes'][small]['copies']), {large})
        self.assertEqual(delta(before, after)['added'], [small])
        rows[small]['indexed'] = 'false'
        with self.assertRaisesRegex(ValueError, 'lookup status'):
            snapshot(self.write('bad.json', dict(context={}, routes=rows)), ())

    def test_verify_pack_checks_the_run_it_launched(self):
        folder = self.folder / 'gameTestServer'
        folder.mkdir()
        for phase in ('before', 'after'):
            self.write(f'gameTestServer/routes-{phase}.json',
                       dict(context=dict(phase=phase), routes={phase: route()}))
        log = 'Ars Meteorites/]: Loaded 1 meteorite recipes\n' * 2
        with patch.object(gametests, 'staged_pack', return_value=self.folder), \
                patch.object(gametests, 'git', side_effect=['revision\n', 'modified']), \
                patch.object(gametests, 'run_tests', return_value=(log, {})) as run, \
                patch.object(gametests, 'METEORITES', self.folder), \
                self.assertRaisesRegex(ValueError, 'changed across reload'):
            gametests.verify_pack('datapack_reload')
        self.assertIn('-Ppack_smoke_revision=revision-dirty', run.call_args.args)

    def test_reload_checks_actual_data_and_normalizes_sets_only(self):
        material = amount('ore')
        material['choices'].append('ore_2')
        job = route(inputs=[material, amount('tool', chance=0)], outputs=[amount('dust'), amount('trace', chance=500)],
                    amperage=2, duration=60)
        job['gates'].update(selector=1, stations=[['warm', 'hot'], ['pressure']])
        job['conditions'] = [dict(type='heat', threshold=600), dict(type='gravity')]
        job.update(steel=False, towerOnly=False, design=dict(method='RULE', losses={'dust/x': 1}))
        before = dict(context=dict(phase='before', mods={'gtceu': '8'}, materials=['ore']), routes={'mix': job})
        self.write('routes-before.json', before)
        after = deepcopy(before)
        after['context']['phase'] = 'after'
        changed = after['routes']['mix']
        changed['recipe']['inputs'][0]['choices'].reverse()
        changed['gates']['stations'][0].reverse()
        changed['gates']['stations'].reverse()
        changed['conditions'].reverse()
        self.write('routes-after.json', after)
        with patch('audit.routes.staged_run', return_value=self.folder):
            output = self.folder / 'comparison.json'
            argv = ['audit-routes', '--check', '--output', str(output)]
            dev.main(argv)
            report = json.loads(output.read_text())
            self.assertEqual(report['current']['routes']['mix']['baseEU'], 3600)
            self.assertEqual(report['review']['summary']['counts']['unresolved'], 1)
            self.assertEqual(report['review']['rows']['mix']['candidates'], {'mix': []})
            dev.main(argv)
            self.assertEqual(json.loads(output.read_text()), report)
            changed['recipe']['outputs'].reverse()
            changed['recipe']['inputs'][1]['chance'] = 1
            changed['gates']['selector'] = 2
            changed['conditions'][1]['threshold'] += 1
            self.write('routes-after.json', after)
            with self.assertRaisesRegex(ValueError, 'changed across reload'):
                dev.main(argv)
            delta = json.loads(output.read_text())['changes']
            self.assertEqual(delta['changed']['mix'], ['conditions', 'inputs', 'outputs', 'selector'])
            before['context']['materials'].append('other')
            self.write('routes-after.json', before)
            with self.assertRaisesRegex(ValueError, 'materials'):
                dev.main(argv)

    def test_memo_export_keeps_active_handlers_and_scopes_by_parent_type(self):
        a = 'chemical_reactor/carbonate'
        b = 'large_chemical_reactor/carbonate'
        c = 'gtceu:mixer/handler'
        self.write('supply-graph.json', dict(requirements={a: route()['recipe'], b: route(LARGE)['recipe']}))
        self.write('supply-costs.json', dict(selectors={a: 1, b: 1}, temperatures={c: 1500}))
        other = dict(requirements={c: route('gtceu:mixer')['recipe'], 'scan': route(outputs=[])['recipe']},
                     stations={c: [['cleanroom']]})
        self.write('supply-survival.json', other)
        self.write('routes-context.json', dict(revision='ae752d34'))
        with self.assertRaisesRegex(ValueError, 'separate output'):
            dev.main(['audit-routes', '--baseline', str(self.folder), '--output', str(self.folder / 'supply-costs.json')])
        data = snapshot(self.folder, [])
        self.assertEqual(data['context']['revision'], 'ae752d34')
        self.assertEqual(set(data['routes']), {a, c})
        self.assertEqual(data['routes'][c]['gates'], dict(temperature=1500, stations=[['cleanroom']]))
        self.assertEqual(set(snapshot(self.folder, [REACTOR])['routes'][a]['copies']), {b})
        self.write('supply-costs.json', dict(selectors={a: 1, b: 2}, temperatures={}))
        self.assertEqual(set(snapshot(self.folder, [])['routes']), {a, b, c})
        other['requirements'][a] = route()['recipe']
        self.write('supply-survival.json', other)
        with self.assertRaisesRegex(ValueError, 'Duplicate supply'):
            snapshot(self.folder, [])

    def test_still_uses_fraction_order_feed_and_scale(self):
        path = 'distillation_tower/oil'
        still = 'gtceu:distillery/oil_to_residue'
        fluid = 'fluid/gtceu:'
        tower = route(TOWER, voltage=120, inputs=[amount(fluid + 'oil', 1000)],
                      outputs=[amount('carbon', 2, 3333), amount(fluid + 'gas', 800), amount(fluid + 'residue', 200)])
        cut = route(STILL, inputs=[amount('gtceu:programmed_circuit', chance=0), amount(fluid + 'oil', 500)],
                    outputs=[amount('carbon', chance=3333), amount(fluid + 'residue', 100)])
        cut['gates']['selector'] = 2
        for fail in ('circuit', 'feed', 'gate', 'amount', 'solid', 'roll', 'missing', 'hold', 'power', 'tower',
                     'ambiguity', 'override', None):
            with self.subTest(fail):
                jobs = deepcopy({path: tower, still: cut})
                if fail == 'circuit':
                    jobs[still]['gates']['selector'] = 1
                if fail == 'feed':
                    jobs[still]['recipe']['inputs'][1]['choices'] = [fluid + 'light_oil']
                if fail == 'gate':
                    jobs[still]['gates']['stations'] = [['cleanroom']]
                if fail == 'amount':
                    jobs[still]['recipe']['outputs'][1]['quantity'] += 5
                if fail == 'solid':
                    jobs[still]['recipe']['outputs'][0]['quantity'] += 1
                if fail == 'roll':
                    jobs[still]['recipe']['outputs'][0]['maxChance'] -= 1
                if fail == 'missing':
                    jobs[still]['recipe']['outputs'].pop(0)
                if fail == 'hold':
                    jobs[path]['waitForOutputs'] = True
                if fail == 'power':
                    jobs[still]['outputEUPerTick'] = 42
                if fail == 'tower':
                    jobs[path]['towerOnly'] = True
                if fail == 'ambiguity':
                    jobs['gtceu:' + path] = deepcopy(tower)
                if fail == 'override':
                    jobs[still]['design'] = dict(parent=path, reaction='replaced')
                group_copies(jobs)
                if fail:
                    self.assertIn(still, jobs)
                else:
                    self.assertEqual(jobs[path]['copies'][still], cut)

    def test_candidates_are_not_decisions_and_additions_stay_outside_the_denominator(self):
        old = {name: route() for name in 'abcdef'}
        new = {'a': route(), 'x': route(duration=200), 'y': route(), 'retort': route('gregtech_chemistry:retort'),
               'grade': route(inputs=[amount('purified_ore')])}
        decisions = {'a': dict(disposition='retained', method='handwritten'),
                     'b': dict(disposition='merged', to=['x']), 'c': dict(disposition='converted', to=['x']),
                     'd': dict(disposition='redesigned', to=['y']), 'e': dict(disposition='retired', note='Shortcut')}
        review = review_routes(old, new, dict(rows=decisions, additions=['retort']))
        self.assertEqual(review['summary']['reviewProgress'], 5 / 6)
        self.assertEqual(review['summary']['coverage'], 3 / 6)
        self.assertEqual(review['additions'], ['retort'])
        self.assertEqual(review['unassigned'], ['grade'])
        self.assertEqual(review['rows']['a']['method'], 'handwritten')
        self.assertEqual(review['rows']['f']['candidates'], {'a': [], 'x': ['duration'], 'y': []})
        self.assertIsNone(review_routes({}, new, {})['summary']['coverage'])

    def test_invalid_reviews(self):
        for review in (dict(rows={'b': {}}), dict(rows={'a': dict(disposition='other')}),
                       dict(rows={'a': dict(disposition='converted', to=['gone'])}),
                       dict(rows={'a': dict(disposition='retired')}),
                       dict(rows={'a': dict(disposition='retained')}, additions=['a'])):
            with self.subTest(review), self.assertRaises(ValueError):
                review_routes({'a': route()}, {'a': route()}, review)
        source = self.folder / 'bad.json'
        source.write_text('{"routes": {"a": {}, "a": {}}}')
        with self.assertRaisesRegex(ValueError, 'Duplicate key'):
            snapshot(source, [])

    def test_first_supply_includes_host_research_and_direct_quest_consumers(self):
        job = route(conditions=['research/node'])
        blocked = route(inputs=[amount('missing')])
        jobs = {'first': job, 'second': blocked}
        graph = dict(requirements={path: row['recipe'] for path, row in jobs.items()},
                     hosts={REACTOR: {'reactor': 1}}, environment=['ore', 'reactor'], temperatures={}, selectors={},
                     research={'node': dict(parents=[], work=0)},
                     recipes=[dict(path='first', inputs=[['ore']], outputs=['dust']),
                              dict(path='second', inputs=[['missing']], outputs=['dust'])])
        for name in ('example', 'machines'):  # A page of the catalog does not count.
            self.write(f'{name}.json5', dict(quests=[dict(id=name, tasks=[dict(type='item', item={'id': 'dust'})])]))
        result = progression(jobs, graph, self.folder)
        self.assertEqual(result['first'], dict(tier='LV', quests=['example'], sources={
            'ore': 'environment', 'reactor': 'environment', 'research/node': 'unlock/node'}))
        self.assertIsNone(result['second']['tier'])
        self.assertEqual(result['second']['limit'], dict(aboveMax=False, unmet=[['missing']]))
        graph['selectors']['first'] = 5
        with self.assertRaisesRegex(ValueError, 'Staged supply data'):
            progression(jobs, graph, self.folder)

    def test_voltage_ceiling_is_separate_from_a_missing_source(self):
        high = route(voltage=8_053_063_680)
        high['copies'] = {'copy': route(machine=LARGE, inputs=[amount('dust')], outputs=[amount('ingot')])}
        jobs = {'hot': high, 'no_feed': route(voltage=8_053_063_680, inputs=[amount('unobtainable')])}
        graph = dict(requirements={key: row['recipe'] for key, row in {**jobs, **high['copies']}.items()},
                     hosts={REACTOR: {'machine': -1}, LARGE: {'large': -1}}, temperatures={}, selectors={},
                     environment=['ore', 'machine', 'large'], research={},
                     recipes=[dict(path='hot', inputs=[['ore']], outputs=['dust']),
                              dict(path='copy', inputs=[['dust']], outputs=['ingot']),
                              dict(path='no_feed', inputs=[['unobtainable']], outputs=['dust'])])
        result = progression(jobs, graph, self.folder)
        self.assertTrue(all(row['tier'] is None for row in result.values()))
        self.assertEqual(result['hot']['limit'], dict(aboveMax=True, sources={
            'ore': 'environment', 'machine': 'environment'}))
        self.assertEqual(result['copy']['limit'], dict(aboveMax=True, sources={'dust': 'hot', 'large': 'environment'}))
        self.assertEqual(result['no_feed']['limit'], dict(aboveMax=False, unmet=[['unobtainable']]))

    def test_unmet_groups_keep_alternatives_and_empty_host_sets(self):
        job = route()
        graph = dict(requirements={'blocked': job['recipe']}, hosts={}, temperatures={}, selectors={},
                     environment=['ore'], research={}, stations={'blocked': [['hot', 'warm'], ['ore', 'unused']]},
                     recipes=[dict(path='blocked', inputs=[['ore']], outputs=['dust'])])
        result = progression({'blocked': job}, graph, self.folder)
        self.assertEqual(result['blocked']['limit'], dict(aboveMax=False, unmet=[['hot', 'warm'], []]))

    def test_unavailable_electrodes_do_not_gain_a_solo_operation(self):
        graph = dict(requirements={'half': route()['recipe']}, hosts={}, temperatures={}, selectors={},
                     environment=['ore'], research={}, recipes=[dict(path='pair', inputs=[['partner']], outputs=['dust'])],
                     cellParticipants={'pair': ['half', 'other']})
        result = progression({'half': route()}, graph, self.folder)
        self.assertEqual(result['half']['limit'], dict(aboveMax=False))
        graph['environment'].append('partner')
        self.assertEqual(progression({'half': route()}, graph, self.folder)['half']['tier'], 'ULV')

    def test_access_changes_use_only_reviewed_successors(self):
        previous = {'split': dict(tier='MV'), 'missing': dict(tier=None), 'retired': dict(tier='LV')}
        current = {'a': dict(tier='LV'), 'b': dict(tier='HV'), 'c': dict(tier=None), 'd': dict(tier='MV')}
        choices = {'rows': {'split': dict(to=['a', 'b', 'c', 'd']), 'missing': dict(to=['b']), 'retired': dict(to=[])}}
        changes = access_changes(previous, current, choices)
        self.assertEqual({k: v['change'] for k, v in changes['split'].items()},
                         {'a': 'earlier', 'b': 'later', 'c': 'lost'})
        self.assertEqual(changes['missing']['b'], dict(before=None, after='HV', change='gained'))
        self.assertNotIn('retired', changes)

    def test_baseline_pack_uses_its_own_graph_and_quests(self):
        index = self.folder / 'old/pack/index.toml'
        index.parent.mkdir(parents=True)
        index.write_text('old')
        run = self.folder / 'old/local/pack-runs' / digest(index) / 'gameTestServer'
        run.mkdir(parents=True)
        for name in ('old', 'new'):
            path = self.folder / name / 'pack/config/ftbquests/quests/chapters'
            path.mkdir(parents=True)
            self.write(path / 'story.json5', dict(quests=[dict(id=name, tasks=[dict(type='item', item={'id': 'dust'})])]))
        old, new = route(voltage=120), route(voltage=30)
        self.write(run / 'routes-before.json', dict(context={}, routes={'old': old}))
        self.write('routes-after.json', dict(context={}, routes={'new': new}))
        review = self.write('review.json', dict(rows={'old': dict(disposition='converted', to=['new'])}))

        def supply(folder=None):
            key, row = ('old', old) if folder == run else ('new', new)
            return dict(requirements={key: row['recipe']}, hosts={REACTOR: {'reactor': 2}},
                        environment=['ore', 'reactor'], temperatures={}, selectors={}, research={},
                        recipes=[dict(path=key, inputs=[['ore']], outputs=['dust'])])

        with patch('audit.routes.PACK', self.folder / 'new/pack'), patch('audit.routes.staged_run', return_value=self.folder), \
                patch('audit.activities.build', side_effect=supply):
            args = ['audit-routes', '--baseline-pack', str(self.folder / 'old'), '--review', str(review), '--output']
            with self.assertRaisesRegex(ValueError, 'separate output'):
                dev.main([*args, str(run / 'supply-scans.json')])
            result = self.folder / 'reviewed.json'
            dev.main([*args, str(result)])
            report = json.loads(result.read_text())
            self.assertEqual(report['baselineSurvival']['old']['quests'], ['old'])
            self.assertEqual(report['survival']['new']['quests'], ['new'])
            self.assertEqual(report['accessChanges']['old']['new'], dict(before='MV', after='LV', change='earlier'))
