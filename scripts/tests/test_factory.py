# SPDX-License-Identifier: MIT
import unittest

from audit.activities import reactor_fluids
from audit.factory import (DIMER, NITROGEN, PLANT, PLANT_RESEARCH, PRESSURE_PIPE, SILICA, STRUCTURES,
                           Factory, alternative, checkpoint, itinerary, plant_shell, reactor_shell,
                           route, supply_profile)
from audit.graph import CORE, GT
from audit.survival import check_reactors


def fixture():
    return dict(items={'wood', 'ore', 'bench', 'hammer', 'plate', 'box', 'dust'},
                environment=['world'], handTools=set(), requirements={}, stations={'press': [['bench']]},
                craftingYields={'build': 1, 'forge': 1, 'pack': 1}, tools={'press': [1]},
                coproducts={'press': {'plate': 2, 'dust': 1}},
                sources={'gather': dict(inputs=[['world']], outputs=['wood', 'ore'])},
                research={}, recipes=[
                    dict(path='build', inputs=[['wood']], outputs=['bench']),
                    dict(path='forge', inputs=[['ore']], outputs=['hammer']),
                    dict(path='press', inputs=[['ore'], ['hammer']], outputs=['plate', 'dust']),
                    dict(path='pack', inputs=[['plate'], ['plate'], ['plate']], outputs=['box'])])


def plant_graph():
    """Small graph with real controller gates, pipe swaps and discrete 1,000 mB compressor runs."""
    raw = set(plant_shell()) | set(STRUCTURES['MV']) | {
        GT + 'assembly_line', GT + 'data_stick', CORE + 'data_export_machine', GT + 'cyan_dye_spray_can',
        GT + 'programmed_circuit', GT + 'silicon_dust', GT + 'sodium_hydroxide_dust', 'compressor', 'assembler',
        'fluid/minecraft:water', 'fluid/gtceu:nitrogen', 'fluid/gtceu:nitrogen_dioxide'}
    raw.remove(PLANT)
    graph = dict(environment=['world'], recipes=[], requirements={}, handTools=set(), furnaceTicks={},
                 assemblerEnergy={}, research={PLANT_RESEARCH[9:]: dict(tier=0, work=0, parents=[], points={})},
                 sources={'gather': dict(inputs=[['world']], outputs=[*sorted(raw), 'power/5'])},
                 items=raw | {PLANT, PRESSURE_PIPE}, hosts={})

    def amount(key, count, chance=10000):
        return dict(choices=[key], quantity=count, chance=chance, maxChance=10000)

    def recipe(path, host, voltage, inputs, output, conditions=()):
        machine = path.split('/')[0]
        graph['hosts'][machine] = {host: -1}
        graph['requirements'][path] = dict(machine=machine, voltage=voltage, amperage=1, duration=100,
                                           startupEU=0, inputs=inputs, outputs=[output], conditions=conditions)
        graph['recipes'].append(dict(path=path, inputs=[i['choices'] for i in inputs], outputs=output['choices']))

    recipe('assembly_line/chemical_plant', GT + 'assembly_line', 30720,
           [amount(GT + 'ptfe_pipe_casing', 2), amount(GT + 'inert_machine_casing', 2)],
           amount(PLANT, 1), [PLANT_RESEARCH])
    recipe('compress', 'compressor', 30, [amount('fluid/gtceu:nitrogen', 1000)], amount(NITROGEN, 1000))
    recipe('assembler/high_pressure_pipe_casing', 'assembler', 480,
           [amount(NITROGEN, 576)], amount(PRESSURE_PIPE, 1))
    recipe(SILICA, PLANT, 8000, [amount(GT + 'sodium_hydroxide_dust', 2), amount(GT + 'silicon_dust', 1),
                                amount('fluid/minecraft:water', 288)], amount('fluid/gtceu:hydrogen', 288))
    recipe(DIMER, PLANT, 30, [amount(GT + 'programmed_circuit', 1, 0), amount('fluid/gtceu:nitrogen_dioxide', 2000)],
           amount('fluid/gtceu:dinitrogen_tetroxide', 1000))
    return graph


class FactoryTest(unittest.TestCase):
    def test_large_reactor_uses_separate_tanks_with_enough_capacity(self):
        def amounts(*quantities):
            return [dict(choices=[f'fluid/product_{i}'], quantity=q) for i, q in enumerate(quantities)]

        job = dict(voltage=120, inputs=amounts(1000, 1000, 1000), outputs=amounts(16000, 2000))
        bulk = dict(voltage=480, inputs=amounts(9000, 54000), outputs=amounts(1000, 54000, 9000))
        graph = dict(requirements={'steel': job, 'bulk': bulk}, jobHosts={
            'steel': {'reactor/steel', 'reactor/lined'}, 'bulk': {'reactor/lined'}})
        self.assertEqual(reactor_fluids(graph, False)['checked'], 1)
        self.assertEqual(reactor_fluids(graph, True)['checked'], 2)
        job['inputs'] = amounts(1, 1, 1, 1)
        with self.assertRaisesRegex(ValueError, 'steel inputs'):
            reactor_fluids(graph, False)
        bulk['outputs'] = amounts(33000, 33000)
        with self.assertRaisesRegex(ValueError, 'bulk outputs'):
            reactor_fluids(graph, True)

    def test_survival_needs_both_reactors_and_checks_every_rated_job(self):
        graph = dict(requirements={'steel': dict(voltage=120, inputs=[], outputs=[]),
                                   'bulk': dict(voltage=480, inputs=[], outputs=[])},
                     jobHosts={'steel': {'reactor/steel', 'reactor/lined'}, 'bulk': {'reactor/lined'}})
        result = check_reactors(graph)
        self.assertEqual((result['steel']['checked'], result['lined']['checked']), (1, 2))
        graph['requirements']['bulk']['outputs'] = [dict(choices=['fluid/product'], quantity=64001)]
        with self.assertRaisesRegex(ValueError, 'reactor/lined cannot fit bulk outputs'):
            check_reactors(graph)
        graph['requirements']['bulk']['voltage'] = 2048  # Above the quoted tier.
        self.assertEqual(check_reactors(graph)['lined']['checked'], 1)
        del graph['jobHosts']['steel']
        with self.assertRaisesRegex(ValueError, 'No rated recipes for the steel reactor'):
            check_reactors(graph)

    def test_hv_reactor_has_one_outlet_for_each_product(self):
        outlets = [dict(choices=[f'fluid/product_{i}'], quantity=n)
                   for i, n in enumerate((1000, 3000, 3000, 1000))]
        job = dict(voltage=480, inputs=[], outputs=outlets)
        graph = dict(requirements={'acid': job}, jobHosts={'acid': {'reactor/lined'}})
        tanks = reactor_fluids(graph, True)['tanks']['outputs']
        self.assertEqual(tanks, [64000, 32000, 32000, 32000])
        outlets.append(dict(choices=['fluid/extra'], quantity=1))
        with self.assertRaisesRegex(ValueError, 'acid outputs'):
            reactor_fluids(graph, True)

    def test_large_reactor_relines_without_reusing_the_blast_furnace(self):
        shell, lined = reactor_shell(False), reactor_shell(True)
        blast = STRUCTURES['MV']
        raw = set(blast) | set(shell) | set(lined)
        graph = dict(environment=['world'], recipes=[], requirements={}, handTools=set(), furnaceTicks={},
                     assemblerEnergy={}, research={}, items=raw, hosts={}, sources={
                         'gather': dict(inputs=[['world']], outputs=[*sorted(raw), 'power/2', 'power/3']),
                         'steel': dict(inputs=[[k] for k in shell], outputs=['reactor/steel']),
                         'lined': dict(inputs=[[k] for k in lined], outputs=['reactor/lined'])})
        plan = route(graph, 'HV')
        factory = Factory(graph)
        with self.assertRaisesRegex(ValueError, 'before relining'):
            checkpoint(factory, 'HV / ME', plan, {})
        steel, _ = checkpoint(factory, 'MV', plan, {})
        self.assertEqual(sum(blast.values()), 34)  # 3x4x3 with two internal air blocks.
        self.assertEqual(steel['largeReactor']['parts'].total(), 27)
        self.assertEqual(steel['reserved'][GT + 'cupronickel_coil_block'], 17)
        self.assertEqual(steel['reserved'][GT + 'mv_energy_input_hatch'], 2)
        self.assertEqual(steel['reserved'][GT + 'mv_input_hatch'], 4)
        self.assertEqual(steel['reserved'][GT + 'mv_output_hatch'], 3)
        self.assertEqual(steel['reserved'][GT + 'maintenance_hatch'], 2)
        hv, _ = checkpoint(factory, 'HV / ME', plan, {})
        self.assertEqual(hv['largeReactor']['parts'].total(), 27)
        self.assertEqual(hv['largeReactor']['returned'], {GT + 'solid_machine_casing': 15, GT + 'steel_pipe_casing': 1,
                                                         GT + 'mv_energy_input_hatch': 1})
        self.assertEqual(hv['reserved'][GT + 'mv_energy_input_hatch'], 1)
        self.assertEqual(hv['reserved'][GT + 'hv_energy_input_hatch'], 1)
        self.assertEqual(hv['reserved'][GT + 'hv_input_hatch'], 2)
        self.assertEqual(hv['reserved'][GT + 'hv_output_hatch'], 1)
        self.assertEqual(hv['reserved'][GT + 'mv_output_hatch'], 4)  # One still belongs to the blast furnace.
        self.assertEqual(hv['largeReactor']['installed'][GT + 'mv_output_hatch'], 1)
        self.assertEqual(hv['reserved'][GT + 'inert_machine_casing'], 11)
        self.assertEqual(hv['reserved'][GT + 'solid_machine_casing'], 0)
        self.assertEqual(hv['carried'][GT + 'solid_machine_casing'], 15)
        self.assertEqual(hv['carried'][GT + 'large_chemical_reactor'], 1)

    def test_first_cell_follows_the_mv_silicon_bath(self):
        graph = dict(drives={'1': dict(fuel='fuel', launchCost=1)}, destinations={}, research={})
        stages = list(itinerary(graph))
        names = [stage[0] for stage in stages]
        self.assertLess(names.index('LV tooling'), names.index('MV'))
        self.assertLess(names.index('MV'), names.index('First cell'))
        self.assertLess(names.index('First cell'), names.index('HV / ME'))
        _, tier, _, goals = stages[names.index('First cell')]
        self.assertEqual(tier, 'MV')
        self.assertEqual(goals['ae2:item_storage_cell_1k'], 1)

    def test_first_receiver_uses_the_chemistry_coolant(self):
        graph = dict(drives={'1': dict(fuel='fuel', launchCost=1)}, destinations={}, research={})
        goals = next(goals for name, _, _, goals in itinerary(graph) if name == 'UXV')
        self.assertEqual(goals['fluid/gregtech_chemistry:gelid_cryotheum'], 1)
        self.assertNotIn('fluid/' + CORE + 'gelid_cryotheum', goals)

    def test_working_chemical_plant_and_pipe_swaps(self):
        graph = plant_graph()
        plan = route(graph, 'LuV')
        factory = Factory(graph)
        factory.stage('MV', plan, STRUCTURES['MV'])
        row, _ = checkpoint(factory, 'LuV', plan, {PLANT: 1})
        bill = row['chemicalPlant']
        ab, c, d = bill['steps']
        self.assertEqual([s['chambers'] for s in bill['steps']], [2, 3, 4])
        self.assertEqual(ab['parts'].total(), 101)
        self.assertEqual(ab['parts'][GT + 'inert_machine_casing'], 66)
        self.assertEqual(ab['parts'][GT + 'cupronickel_coil_block'], 15)
        self.assertEqual(ab['parts'][GT + 'ptfe_pipe_casing'], 12)
        self.assertEqual(ab['parts'][GT + 'iv_output_hatch_4x'], 1)
        self.assertEqual(row['reserved'][GT + 'cupronickel_coil_block'], 31)
        self.assertEqual(row['reserved'][GT + 'mv_input_hatch'], 2)
        self.assertEqual(row['reserved'][GT + 'ptfe_pipe_casing'], 10)
        self.assertEqual(row['carried'][GT + 'ptfe_pipe_casing'], 12)
        self.assertEqual(row['sources'][GT + 'ptfe_pipe_casing'], 14)
        self.assertEqual(row['reserved'][PRESSURE_PIPE], 2)
        for step in (c, d):
            self.assertEqual(step['returned'], {GT + 'ptfe_pipe_casing': 1})
            self.assertEqual(step['nitrogenSpentMb'], 576)
            self.assertEqual(step['crafts']['assembler/high_pressure_pipe_casing']['inputs'], {NITROGEN: 576})
        self.assertEqual(ab['crafts']['assembly_line/chemical_plant']['inputs'][GT + 'ptfe_pipe_casing'], 2)
        self.assertEqual(row['research'], [PLANT_RESEARCH[9:]])
        self.assertEqual(row['batches']['assembly_line/chemical_plant'], 1)
        self.assertEqual(row['batches']['assembler/high_pressure_pipe_casing'], 2)
        self.assertEqual(row['batches']['compress'], 5)
        self.assertEqual(row['eu'], sum(s['eu'] for s in bill['steps']))
        self.assertEqual([s['reservoirMb'] for s in bill['steps']], [1000, 2000, 3000])
        self.assertEqual([s['pressureEUt'] for s in bill['steps']], [60, 90, 120])
        self.assertEqual(row['reserved'][NITROGEN], 3000)
        self.assertEqual(row['carried'][NITROGEN], 5000 - 2 * 576)
        self.assertEqual(row['reserved'][GT + 'cyan_dye_spray_can'], 1)
        self.assertEqual(row['reserved'][GT + 'programmed_circuit'], 1)
        self.assertEqual(d['firstFeed'], {GT + 'sodium_hydroxide_dust': 2, GT + 'silicon_dust': 1,
                                          'fluid/minecraft:water': 288, 'fluid/gtceu:nitrogen_dioxide': 8000})
        self.assertFalse(d['firstFeed'] - row['carried'])
        self.assertNotIn(SILICA, row['batches'])
        self.assertNotIn(DIMER, row['batches'])

    def test_plant_needs_research_pressure_supply_and_compatible_ports(self):
        for item in ('compressor', GT + 'iv_output_hatch_4x', GT + 'data_stick', GT + 'cyan_dye_spray_can'):
            graph = plant_graph()
            graph['sources']['gather']['outputs'].remove(item)
            with self.subTest(item=item), self.assertRaises(ValueError):
                checkpoint(Factory(graph), 'LuV', route(graph, 'LuV'), {PLANT: 1})
        graph = plant_graph()
        with self.assertRaisesRegex(ValueError, 'researched'):
            checkpoint(Factory(graph), 'LuV', route(graph, 'IV'), {PLANT: 1})
        graph['requirements']['assembly_line/chemical_plant']['conditions'].clear()
        with self.assertRaisesRegex(ValueError, 'researched'):
            checkpoint(Factory(graph), 'LuV', route(graph, 'LuV'), {PLANT: 1})

    def test_plant_quotes_follow_the_loaded_recipe_and_check_its_gates(self):
        graph = plant_graph()
        graph['requirements'][DIMER]['inputs'][1]['quantity'] = 3000
        row, _ = checkpoint(Factory(graph), 'LuV', route(graph, 'LuV'), {PLANT: 1})
        self.assertEqual(row['carried']['fluid/gtceu:nitrogen_dioxide'], 12000)
        graph['stations'] = {DIMER: [['missing']]}
        with self.assertRaisesRegex(ValueError, 'prerequisite'):
            checkpoint(Factory(graph), 'LuV', route(graph, 'LuV'), {PLANT: 1})
        graph['requirements'][DIMER]['voltage'] = 4096
        with self.assertRaisesRegex(ValueError, 'IV amp'):
            checkpoint(Factory(graph), 'LuV', route(graph, 'LuV'), {PLANT: 1})

    def test_carry_and_reservation(self):
        graph = fixture()
        factory = Factory(graph)
        plan = route(graph, 'LV')
        first = factory.stage('a', plan, {'box': 1, 'dust': 1})
        self.assertEqual(factory.stock, {'bench': 1, 'hammer': 1, 'plate': 1, 'dust': 2, 'box': 1})
        self.assertEqual(factory.reserved, {'bench': 1, 'hammer': 1})
        self.assertEqual(next(a[4]['ore'] for a in first if a[0] == 'source/gather'), 3)
        second = factory.stage('b', plan, {'box': 2})
        self.assertEqual({a[0] for a in second}, {'source/gather', 'press', 'pack'})
        self.assertEqual(factory.stock['dust'], 3)
        self.assertEqual(factory.stock['plate'], 0)
        self.assertFalse(factory.stage('c', plan, {'box': 2}))

    def test_matching_hatches_occupy_two_sockets(self):
        graph = fixture()
        opv = GT + 'opv_energy_input_hatch_16a'
        graph['items'].add(opv)
        graph['recipes'][0]['outputs'] = [opv]
        graph['sources']['power/opv/16a'] = dict(inputs=[[opv], [opv]], outputs=['power/opv/16a'])
        graph['stations']['press'] = [['power/opv/16a']]
        factory = Factory(graph)
        actions = factory.stage('a', route(graph, 'LV'), {'plate': 1})
        self.assertEqual(next(a[1] for a in actions if a[0] == 'build'), 2)
        self.assertEqual(factory.reserved[opv], 2)

    def test_cannot_spend_installed_machine(self):
        graph = fixture()
        graph['recipes'][-1]['inputs'] = [['plate'], ['bench']]
        factory = Factory(graph)
        actions = factory.stage('a', route(graph, 'ULV'), {'box': 1})
        self.assertEqual(next(a[1] for a in actions if a[0] == 'build'), 2)
        self.assertEqual(factory.stock['bench'], 1)

    def test_no_self_bootstrap_or_free_scenario_inputs(self):
        graph = fixture()
        graph['stations']['build'] = [['plate']]
        with self.assertRaisesRegex(ValueError, 'missing'):
            Factory(graph).stage('a', route(graph, 'MAX'), {'box': 1})

    def test_no_invented_yield(self):
        graph = fixture()
        del graph['craftingYields']['forge']
        with self.assertRaisesRegex(ValueError, 'unknown yield'):
            Factory(graph).stage('a', route(graph, 'LV'), {'plate': 1})

    def test_first_reliable_alternative(self):
        graph = fixture()
        graph['sources']['lucky'] = dict(inputs=[['world']], outputs=['plate'])
        graph['defer'] = {'source/lucky': {'plate'}}
        self.assertEqual(route(graph, 'LV')[0]['plate'], 'press')
        graph['stations']['press'] = [['plate']]
        self.assertEqual(route(graph, 'LV')[0]['plate'], 'source/lucky')

    def test_exclusions_replay_the_remaining_suppliers_from_empty_stock(self):
        graph = fixture()
        graph['recipes'].append(dict(path='hammering', inputs=[['ore'], ['ore']], outputs=['plate']))
        graph['craftingYields']['hammering'] = 1
        other = alternative(graph, {'press'})
        self.assertEqual(route(other, 'LV')[0]['plate'], 'hammering')
        jobs = Factory(other).stage('box', route(other, 'LV'), {'box': 1})
        self.assertEqual(next(job[4]['ore'] for job in jobs if job[0] == 'source/gather'), 6)
        self.assertNotIn('press', {job[0] for job in jobs})
        both = alternative(graph, {'press', 'hammering'})
        with self.assertRaisesRegex(ValueError, 'missing.*box'):
            Factory(both).stage('box', route(both, 'LV'), {'box': 1})
        with self.assertRaisesRegex(ValueError, 'misspelled'):
            alternative(graph, {'misspelled'})
        self.assertIn('press', Factory(graph).edges)

    def test_excluded_wiremill_cannot_replace_a_hand_craft(self):
        graph = fixture()
        manual = GT + 'shaped/copper_wire_single'
        machine = GT + 'wiremill/mill_copper_wire'
        wiremill = GT + 'lv_wiremill'
        graph['items'].add(wiremill)
        graph['sources']['gather']['outputs'].append(wiremill)
        for path in (manual, machine):
            graph['recipes'].append(dict(path=path, inputs=[['ore']], outputs=['plate']))
            graph['craftingYields'][path] = 1
        for excluded, expected in (({'press'}, machine), ({'press', machine}, manual)):
            other = alternative(graph, excluded)
            factory = Factory(other)
            factory.stock[wiremill] = factory.reserved[wiremill] = 1
            jobs = factory.stage('wire', route(other, 'LV'), {'plate': 1})
            self.assertEqual({job[0] for job in jobs}, {expected, 'source/gather'})

    def test_exclusions_remove_paired_inputs_and_plant_quotes(self):
        graph = fixture()
        graph['cellParticipants'] = {'press': ('positive', 'negative')}
        graph['jobHosts'] = {'press': {'reactor/lined'}}
        other = alternative(graph, {'positive'})
        self.assertNotIn('press', Factory(other).edges)
        self.assertNotIn('plate', route(other, 'LV')[0])
        self.assertEqual(other['jobHosts'], {})
        graph = alternative(plant_graph(), {DIMER})
        with self.assertRaisesRegex(ValueError, 'Chemical Plant charges missing'):
            checkpoint(Factory(graph), 'LuV', route(graph, 'LuV'), {PLANT: 1})

    def test_income_threshold_requires_both_samples(self):
        graph = fixture()
        graph['research'] = {'test': dict(parents=[], work=0, points={'science': 2})}
        graph['income'] = {'source/one': {'science': 1}, 'source/two': {'science': 1}}
        graph['sources']['one'] = dict(inputs=[['bench']], outputs=[])
        graph['sources']['two'] = dict(inputs=[['hammer']], outputs=[])
        factory = Factory(graph)
        factory.stage('a', route(graph, 'LV'), {'research/test': 1})
        self.assertEqual(factory.stock, {'bench': 1, 'hammer': 1})
        self.assertIn('points/science/2', factory.unlocked)

    def test_low_yield_only_scales_chance_outputs(self):
        graph = fixture()
        graph['hosts'] = {'press': {'bench': 1}}
        graph['requirements']['press'] = dict(machine='press', voltage=8, conditions=[],
            inputs=[dict(choices=['ore'], quantity=1, chance=10000),
                    dict(choices=['hammer'], quantity=1, chance=0)],
            outputs=[dict(choices=['plate'], quantity=2, chance=10000, maxChance=10000),
                     dict(choices=['dust'], quantity=1, chance=5000, maxChance=10000)])
        plan = route(graph, 'LV')
        for stress, plates in [(False, 4), (True, 8)]:
            factory = Factory(graph, low_yield=stress)
            factory.stage('a', plan, {'dust': 1})
            self.assertEqual(factory.stock['plate'], plates)
            self.assertEqual(factory.stock['hammer'], 1)

    def test_activity_consumes_saved_inputs_once(self):
        graph = fixture()
        graph['activities'] = {'launch'}
        graph['recipes'].append(dict(path='launch', inputs=[['box']], outputs=[]))
        plan = route(graph, 'LV')
        factory = Factory(graph)
        factory.stage('a', plan, {'box': 1})
        actions = factory.stage('b', plan, {'activity/launch': 1})
        self.assertEqual([a[0] for a in actions], ['launch'])
        self.assertEqual(factory.stock['box'], 0)
        self.assertFalse(factory.stage('c', plan, {'activity/launch': 1}))

    def test_preflight_excludes_all_landings(self):
        graph = fixture()
        graph['sources']['fly/moon'] = dict(inputs=[['bench']], outputs=['visit/moon'])
        self.assertNotIn('visit/moon', route(graph, 'EV', preflight=True)[0])
        self.assertIn('visit/moon', route(graph, 'EV')[0])

    def test_power_buffer_allows_recharge(self):
        profile = supply_profile([(120, 10, 3), (16, 5, 1)], 32)
        self.assertEqual(profile['singleRunBufferEU'], 880)
        self.assertEqual(profile['generationTicks'], 115)
        with self.assertRaises(ValueError):
            supply_profile([], 0)
