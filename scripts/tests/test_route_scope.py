# SPDX-License-Identifier: MIT
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import dev
from audit.chemistry import ADDON, BUILDER, BOOK, CORE_BUILDER, Ids, calls, scope
from audit.routes import REACTOR, LARGE


def route(machine=REACTOR, item='ore'):
    def unit(choice):
        return dict(choices=[choice], quantity=1, chance=10000, maxChance=10000)
    recipe = dict(machine=machine, inputs=[unit(item)], outputs=[unit('dust')], conditions=[],
                  amperage=1, voltage=30, duration=100, startupEU=0)
    return dict(recipe=recipe, gates=dict(stations=[]))


def sources():
    types = {'CHEMICAL_RECIPES': 'chemical_reactor', 'MIXER_RECIPES': 'mixer', 'ASSEMBLER_RECIPES': 'assembler'}
    basic = Ids('CHEMICAL_RECIPES.recipeBuilder("lime")\nCHEMICAL_RECIPES.recipeBuilder("dye_" + color)',
                BUILDER, types)
    jobs = Ids('book.recipe(MIXER_RECIPES, "slurry")\nbook.recipe(ASSEMBLER_RECIPES, "ion_membrane")',
               BOOK, types)
    core = Ids('MIXER_RECIPES.recipeBuilder(CoreRecipes.id("exotic"))', CORE_BUILDER, types)
    return (dict(base=basic, gt8=basic, industrial=jobs, core=core), {'steam_cracker'},
            {'chemical_reactor', 'mixer'}, dict(pack='fixture'))


def snapshot(routes, installed=True):
    mods = {'gtceu': '8'}
    if installed:
        mods['gregtech_chemistry'] = '1'
    return dict(context=dict(revision='ae752d34-dirty', mods=mods), routes=routes)


class ScopeTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.folder = Path(tmp.name)
        self.inventory = self.enterContext(patch('audit.chemistry.inventory', return_value=sources()))

    def test_base_and_gt8_loops_need_the_machine_and_the_right_namespace(self):
        rows = {REACTOR + '/dye_red': route(), 'gtceu:mixer/dye_red': route('gtceu:mixer'),
                'other:chemical_reactor/lime': route(), REACTOR + '/unclassified': route(),
                'gtceu:wiremill/wire': route('gtceu:wiremill')}
        for installed, group in ((True, 'base'), (False, 'gt8')):
            data = snapshot(rows, installed)
            scope(data, {})
            self.assertEqual(data['scope']['groups'], {group: [REACTOR + '/dye_red']})
            self.assertEqual(data['scope']['counts'], dict(total=5, included=1, pending=3, excluded=0, outside=1))
        self.inventory.assert_called_with('ae752d34')

    def test_specialist_and_material_jobs(self):
        jobs = {
            'steam_cracker/steam_crack_oil': route('gtoceum_core:steam_cracker'),
            'gtceu:electrolyzer/decomposition_electrolyzing_salt': route('gtceu:electrolyzer'),
            'gtceu:centrifuge/decomposition_centrifuging__dust': route('gtceu:centrifuge'),
            'mixer/exotic': route('gtceu:mixer'),
            'mixer/slurry': route('gtceu:mixer'),
            'laser_engraver/make_extraction_nano_resin_1': route('gtceu:laser_engraver'),
            'electrochemical_deposition/oxygen': route('gtoceum_core:electrochemical_deposition'),
            ADDON + 'assembler/ion_membrane': route('gtceu:assembler'),
            ADDON + 'assembler/process_plant': route('gtceu:assembler'),
            'gtceu:extractor/extract_gear': route('gtceu:extractor', 'gtceu:gear'),
        }
        data = snapshot(jobs)
        scope(data, {})
        result = data['scope']
        self.assertEqual({key: len(ids) for key, ids in result['groups'].items()},
                         dict(industrial=3, material=2, core=1, process=1))
        self.assertEqual(result['excluded'], dict(halfCell=['electrochemical_deposition/oxygen'],
                                                  equipment=[ADDON + 'assembler/process_plant'],
                                                  recycling=['gtceu:extractor/extract_gear']))

    def test_shared_arc_and_assembler_jobs_need_a_specific_charge(self):
        rows = {
            'arc_furnace/anthracene': route('gtceu:arc_furnace'),
            ADDON + 'arc_furnace/titaniumdioxide_nanotube': route('gtceu:arc_furnace'),
            'gtceu:arc_furnace/arc_recycling_gear': route('gtceu:arc_furnace'),
            'assembler/catalyst_base': route('gtceu:assembler'),
            'assembler/platinum_catalyst': route('gtceu:assembler', 'gtoceum_core:catalyst_base'),
            ADDON + 'assembler/silver_catalyst': route('gtceu:assembler', ADDON + 'catalyst_base'),
            'assembler/other_catalyst': route('gtceu:assembler', 'gtceu:other'),
        }
        data = snapshot(rows)
        scope(data, {})
        self.assertEqual(data['scope']['groups']['core'],
                         ['arc_furnace/anthracene', 'assembler/catalyst_base', 'assembler/platinum_catalyst'])
        self.assertEqual(data['scope']['groups']['industrial'],
                         [ADDON + 'arc_furnace/titaniumdioxide_nanotube', ADDON + 'assembler/silver_catalyst'])
        self.assertEqual(data['scope']['counts']['outside'], 2)

    def test_live_overlaps_are_kept(self):
        data = snapshot({'chemical_reactor/lime': route(), REACTOR + '/lime': route()})
        scope(data, {})
        self.assertEqual(data['scope']['overlaps'], {'chemical_reactor/lime': ['chemical_reactor/lime', REACTOR + '/lime']})
        self.assertEqual(data['scope']['counts']['included'], 2)

    def test_manual_population_and_review_coverage_use_only_active_parents(self):
        old = {'chemical_reactor/lime': route(), 'large_chemical_reactor/lime': route(LARGE),
               'mixer/unknown': route('gtceu:mixer'), 'mixer/exotic': route('gtceu:mixer')}
        new = {REACTOR + '/lime': dict(route(), reaction='hydrate'), LARGE + '/lime': dict(route(LARGE), reaction='hydrate'),
               ADDON + 'retort/alternative': dict(route(ADDON + 'retort'), reaction='hydrate')}
        decisions = dict(scope=dict(baseline={
            'mixer/unknown': dict(include=True, note='Pack-only precursor'),
            'mixer/exotic': dict(include=False, note='Recipe for a fitting')}),
            rows={'chemical_reactor/lime': dict(disposition='merged', to=[REACTOR + '/lime'])},
            additions=[ADDON + 'retort/alternative'])
        for name, obj in [('routes-before', snapshot(old)), ('routes-after', snapshot(new)), ('review', decisions)]:
            (self.folder / f'{name}.json').write_text(json.dumps(obj))
        output = self.folder / 'report.json'
        with patch('audit.routes.staged_run', return_value=self.folder):
            dev.main(['audit-routes', '--chemistry', '--output', str(output), '--review', str(self.folder / 'review.json')])
        report = json.loads(output.read_text())
        baseline = report['baseline']['scope']
        self.assertEqual(baseline['counts'], dict(total=3, included=2, pending=0, excluded=1, outside=0))
        self.assertEqual(baseline['decisions'], decisions['scope']['baseline'])
        self.assertEqual(report['current']['scope']['counts']['included'], 2)
        summary = report['review']['summary']
        self.assertEqual(summary['coverage'], .5)
        self.assertEqual(summary['groups']['override']['coverage'], 1)
        self.assertEqual(summary['groups']['manual']['counts']['unresolved'], 1)
        self.assertEqual(report['review']['unassigned'], [])

    def test_explicit_scope_choices_and_metadata_required(self):
        data = snapshot({'mixer/unknown': route('gtceu:mixer')})
        for choice in ({'gone': dict(include=True, note='missing')}, {'mixer/unknown': {'include': True}},
                       {'mixer/unknown': dict(include='no', note='invalid')}):
            with self.subTest(choice), self.assertRaises(ValueError):
                scope(data, choice)
        for field in ('mods', 'revision'):
            other = snapshot(data['routes'])
            del other['context'][field]
            with self.subTest(field), self.assertRaises(ValueError):
                scope(other, {})

    def test_commented_builder_does_not_identify_a_live_job(self):
        path = self.folder / 'Separation.java'
        path.write_text('/*\n * CHEMICAL_RECIPES.recipeBuilder("seeds")\n */\nCHEMICAL_RECIPES.recipeBuilder("oil")')
        keys = Ids(calls(self.folder, None, path.name), BUILDER, {'CHEMICAL_RECIPES': 'chemical_reactor'})
        self.assertEqual(keys.paths, {'chemical_reactor/oil'})
