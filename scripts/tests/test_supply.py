# SPDX-License-Identifier: MIT
import unittest
from unittest.mock import patch

from audit.activities import power, reactor_ports, reactor_vessels, research
from audit.graph import CORE, GT, bill, resolve
from audit.supply import source_sets
from audit.survival import (
    AMPROSIUM_JOBS, BLACKLIGHT_JOBS, check_amprosium, check_blacklight, check_first_chemistry, check_inputs,
    milestones, solve, unresolved_core)
from building import building_recipes


def research_graph():
    graph = dict(environment=[], recipes=[], requirements={}, sources={}, research={}, records={},
                 stations={}, destinations={})

    def source(name, outputs, *gates):
        graph['sources'][name] = dict(inputs=[[g] if isinstance(g, str) else g for g in gates], outputs=outputs)

    scans = dict(crystals={'small_1': 128, 'large_2': 256}, scans={})
    with patch('audit.activities.exported', return_value=scans):
        research(graph, source)
    return graph


class SupplyTest(unittest.TestCase):
    def test_computation_requires_chemistry_glass(self):
        graph = research_graph()
        graph['drives'] = {'1': dict(fuel='fuel', launchCost=1000)}
        zpm = next(goals for name, _, _, goals in milestones(graph) if name == 'ZPM')
        parts = ['source/hpca', CORE + 'data_center', 'fluid/gtceu:pcb_coolant']
        for namespace, expected in [('gregtech_chemistry:', True), (CORE, False)]:
            self.assertEqual(namespace + 'hsss_borosilicate_glass' in zpm, expected)
            known, _ = resolve(graph, 8, [*parts, namespace + 'hsss_borosilicate_glass'], external=False)
            self.assertEqual('source/computation' in known, expected)

    def test_catalysis_sampling_needs_chemistry_parts_and_a_core_plant(self):
        graph = research_graph()
        graph['research']['sample'] = dict(parents=[], work=0, points={'catalysis': 1})
        parts = {'gregtech_chemistry:catalyst_hatch', 'gregtech_chemistry:catalyst_base',
                 CORE + 'chemical_plant', CORE + 'catalysis_data_holder', 'activity/crystal_scan/crystal_2'}
        self.assertIn('research/sample', resolve(graph, 8, parts, external=False)[0])
        for missing in parts:
            with self.subTest(missing=missing):
                wrong = {CORE + 'catalyst_hatch', CORE + 'catalyst_base', 'activity/crystal_scan/crystal_1'}
                self.assertNotIn('research/sample', resolve(graph, 8, (parts - {missing}) | wrong, external=False)[0])

    def test_chemistry_starts_before_bulk_machines_or_recycling_can_supply_the_feed(self):
        chem = 'gregtech_chemistry:'
        gas = 'fluid/' + chem + 'high_pressure_nitrogen'
        slurry = 'fluid/' + chem + 'salt_crystal_slurry'
        ingot = 'gtceu:polytetrafluoroethylene_ingot'
        chloroform = 'fluid/gtceu:chloroform'
        monomer = 'fluid/gtceu:tetrafluoroethylene'
        resin = 'fluid/gtceu:polytetrafluoroethylene'
        graph = dict(environment=['feed'], recipes=[], requirements={}, research={}, hosts={})

        def recipe(path, host, voltage, feed, product):
            machine = path.split('/')[0]
            graph['hosts'][machine] = {host: 3 if host.startswith('gtceu:hv_') else 1}
            graph['requirements'][path] = dict(machine=machine, voltage=voltage, conditions=[])
            graph['recipes'].append(dict(path=path, inputs=[[feed]], outputs=[product]))
            graph['environment'].append(host)
            return graph['recipes'][-1]

        recipe(chem + 'evaporator/salt_crystals', chem + 'lv_evaporator', 30, 'feed', slurry)
        press = recipe(chem + 'filter_press/salt_crystals', chem + 'lv_filter_press', 16, slurry, 'salt')
        compressor = recipe(chem + 'compact_gas_compressor/high_pressure_nitrogen',
                            chem + 'lv_compact_gas_compressor', 30, 'feed', gas)
        reactor = 'gtceu:hv_alternative_reactor'
        start = recipe('gtceu:chemical_reactor/chloroform', reactor, 30, 'feed', chloroform)
        make = recipe('gtceu:chemical_reactor/tetrafluoroethylene_from_chloroform', reactor, 240, chloroform, monomer)
        recipe('gtceu:chemical_reactor/ptfe_from_oxygen', reactor, 30, monomer, resin)
        recipe('gtceu:fluid_solidifier/solidify_polytetrafluoroethylene_to_ingot',
               'gtceu:lv_fluid_solidifier', 7, resin, ingot)
        recipe('recycling/ingot', 'gtceu:hv_recycler', 240, 'feed', ingot)
        recipe('gtceu:large_chemical_reactor/precursor', 'gtceu:hv_large', 30, 'feed', 'precursor')
        casing, pipe = 'gtceu:inert_machine_casing', 'gtceu:ptfe_pipe_casing'
        graph['recipes'].extend([dict(path='bulk', inputs=[['feed']], outputs=[gas]),
                                 dict(path='casing', inputs=[[resin]], outputs=[casing]),
                                 dict(path='pipe', inputs=[[ingot]], outputs=[pipe])])
        check_first_chemistry(graph)
        for early in (monomer, resin, ingot, casing, pipe):
            graph['recipes'].append(dict(path='shortcut', inputs=[['feed']], outputs=[early]))
            with self.subTest(shortcut=early), self.assertRaisesRegex(ValueError, 'PTFE before HV'):
                check_first_chemistry(graph)
            graph['recipes'].pop()
        for edge, missing in ((compressor, gas), (make, ingot), (start, 'precursor'), (press, 'unobtainable')):
            edge['inputs'].append([missing])
            with self.subTest(edge['path']), self.assertRaises(ValueError):
                check_first_chemistry(graph)
            if edge is not press:
                self.assertIn(edge['path'], solve(graph, 'HV')[1])
            edge['inputs'].pop()
        graph['requirements'][make['path']]['voltage'] = 1920
        with self.assertRaisesRegex(ValueError, 'HV chemistry'):
            check_first_chemistry(graph)

    def test_blacklight_has_a_luv_supply_without_casing_scrap(self):
        metal, ingot = 'fluid/gtceu:europium', GT + 'europium_ingot'
        spring, lamp = GT + 'europium_spring', GT + 'blacklight'
        fusion = GT + 'fusion_reactor/neodymium_and_hydrogen_to_europium_plasma'
        solidifier = GT + 'fluid_solidifier/solidify_europium_to_ingot'
        jobs = [dict(path=path, inputs=[[lamp]], outputs=['result/' + path]) for path in BLACKLIGHT_JOBS]
        graph = dict(environment=['feed'], requirements={}, research={}, sources={
            'fusion_feed': dict(inputs=[], outputs=['plasma'], voltage=30720)}, recipes=[
                dict(path=fusion, inputs=[['plasma']], outputs=[metal]),
                dict(path=solidifier, inputs=[[metal]], outputs=[ingot]),
                dict(path='spring', inputs=[[ingot]], outputs=[spring]),
                dict(path=GT + 'shaped/blacklight', inputs=[[spring]], outputs=[lamp]), *jobs])
        check_blacklight(graph)
        for job in jobs:
            with self.subTest(job['path']), self.assertRaisesRegex(ValueError, 'LuV Blacklight chemistry'):
                check_blacklight(dict(graph, recipes=[r for r in graph['recipes'] if r is not job]))
        # A different source of melt must not hide a missing fusion job.
        bypass = dict(graph, environment=['feed', metal], recipes=graph['recipes'][1:])
        self.assertIn(lamp, solve(bypass, 'LuV')[0])
        with self.assertRaisesRegex(ValueError, 'LuV Blacklight supply'):
            check_blacklight(bypass)
        # A late fusion feed plus either stale recycler can fool an unrestricted reachability check.
        graph['sources']['fusion_feed']['voltage'] = 122880
        for method in ('arc_furnace/arc_', 'macerator/macerate_'):
            scrap = dict(path=GT + method + 'sturdy_machine_casing', inputs=[['feed']], outputs=[ingot])
            shortcut = dict(graph, recipes=[*graph['recipes'], scrap])
            self.assertIn(lamp, solve(shortcut, 'LuV')[0])
            with self.subTest(method), self.assertRaisesRegex(ValueError, 'LuV Blacklight parts'):
                check_blacklight(shortcut)

    def test_amprosium_jobs_and_hot_coils_cannot_depend_on_recycled_neutronium(self):
        early = CORE + 'amprosium_dust'
        late = GT + 'neutronium_dust'
        charges = [dict(path=name, inputs=[[early]], outputs=['part/' + name]) for name in AMPROSIUM_JOBS]
        coils = dict(path='coils', inputs=[edge['outputs'] for edge in charges], outputs=['heat/17690'])
        recovery = dict(path='recycle', inputs=[[early]], outputs=[late])
        graph = dict(recipes=[*charges, coils, recovery], environment=[early], requirements={}, research={})
        check_amprosium(graph)
        for edge in [*charges, coils]:
            edge['inputs'].append([late])
            with self.subTest(edge['path']), self.assertRaisesRegex(ValueError, 'before neutronium'):
                check_amprosium(graph)
            self.assertIn(edge['path'], solve(graph)[1])
            edge['inputs'].pop()
        graph['environment'].append(late)
        with self.assertRaisesRegex(ValueError, 'Unexpected neutronium source'):
            check_amprosium(graph)

    def test_magic_gaps_group_only_unsatisfied_inputs(self):
        gear = CORE + 'gaiasteel_gear'
        glass = 'fluid/' + CORE + 'elf_glass'
        graph = dict(recipes=[dict(path='blocked', inputs=[[gear], [glass]]),
                              dict(path='alternative', inputs=[[gear, 'minecraft:iron_ingot'], [glass]]),
                              dict(path='complete', inputs=[[gear]])], requirements={})
        groups, gaps = unresolved_core(graph, {'minecraft:iron_ingot': 'source'}, {'complete'})
        self.assertEqual(groups, {'magic': ['alternative', 'blocked']})
        self.assertEqual(gaps, {gear: ['blocked'], glass: ['alternative', 'blocked']})

    def test_generated_ore_variants_cannot_mask_a_missing_mine_or_host(self):
        path = 'integrated_ore_processor/processor_1_indium'
        inputs = [[GT + 'indium_ore']]
        edge = dict(path=path, inputs=inputs)
        graph = dict(recipes=[edge], requirements={})
        self.assertEqual(unresolved_core(graph, {}, set()), ({'unsupported ore form': [path]}, {}))
        for missing in ([[GT + 'indium_ore'], ['missing_host']], [[GT + 'raw_iron']], [[GT + 'copper_ore']]):
            edge['inputs'] = missing
            with self.subTest(missing=missing), self.assertRaisesRegex(ValueError, 'Unclassified'):
                unresolved_core(graph, {}, set())
        edge.update(path='mixer/indium', inputs=inputs)
        with self.assertRaisesRegex(ValueError, 'Unclassified'):
            unresolved_core(graph, {}, set())

    def test_extra_woodcuts_leave_planks_chains_and_doors_alone(self):
        prefix = 'building/woodcutting/'
        routes = {k: v for k, v in building_recipes().items() if k.startswith(prefix)}
        for source, result in [('oak_planks', 'oak_slab'), ('oak_planks', 'oak_trapdoor'),
                               ('oak_log', 'oak_wood'), ('oak_log', 'stripped_oak_log'),
                               ('oak_wood', 'stripped_oak_wood')]:
            self.assertEqual(routes[prefix + f'minecraft/{source}/minecraft/{result}'],
                             ('minecraft:' + source, 'minecraft:' + result))
        pairs = set(routes.values())
        self.assertEqual(len(routes), len(pairs))
        for source, result in pairs:
            self.assertFalse(result.endswith(('_planks', '_hanging_sign', '_door', '_fence_gate')), result)
            self.assertNotIn((result, source), pairs)

    def test_missing_building_material_is_reported_without_granting_the_block(self):
        path = 'building/ash_stone_slab'
        material, cutter = 'stellaris:ash_stone', 'minecraft:stonecutter'
        edge = dict(path=path, inputs=[[material]], outputs=[CORE + 'ash_stone_slab'])
        graph = dict(recipes=[edge], requirements={}, stations={path: [[cutter]]}, environment=[cutter],
                     sources={}, research={}, items={material, cutter, *edge['outputs']})
        known, done = solve(graph)
        self.assertEqual(unresolved_core(graph, known, done), ({'building base block': [path]}, {}))
        self.assertNotIn(material, known)
        self.assertNotIn(edge['outputs'][0], known)
        graph['environment'].append(material)
        self.assertEqual(unresolved_core(graph, *solve(graph)), ({}, {}))
        with self.assertRaisesRegex(ValueError, 'Unclassified'):
            unresolved_core(graph, {}, set())  # Neither the source nor the station is available.
        with self.assertRaisesRegex(ValueError, 'Unclassified'):
            unresolved_core(dict(graph, items=set()), known, done)
        for change in (dict(inputs=[['minecraft:stone']]), dict(path='mixer/ash_stone_slab'),
                       dict(path='building/unknown'),
                       dict(outputs=[CORE + 'unrelated']), dict(inputs=[[material], ['minecraft:stick']])):
            with self.subTest(change=change), self.assertRaisesRegex(ValueError, 'Unclassified'):
                unresolved_core(dict(graph, recipes=[edge | change]), known, done)

    def test_batch_costs_and_coproducts(self):
        def amount(key, n, chance=10000):
            return dict(choices=[key], quantity=n, chance=chance, maxChance=10000)

        known = dict(ore='environment', tool='external assumption', plate='press', wire='press', box='craft')
        graph = dict(recipes=[dict(path='press'), dict(path='craft', outputs=['box'],
                                                   inputs=[['plate', 'box'], ['plate']])],
                     craftingYields={'craft': 2},
                     requirements={'press': dict(inputs=[amount('ore', 3), amount('tool', 2, 0), amount('tool', 1, 0)],
                                                 outputs=[amount('plate', 2), amount('wire', 1)],
                                                 voltage=8, amperage=2, duration=50, startupEU=17)})
        costs = bill(graph, known, {'box': 5, 'wire': 2})
        self.assertEqual(costs['batches'], {'craft': 3, 'press': 3})
        self.assertEqual(costs['materials']['ore']['quantity'], 9)
        self.assertEqual(costs['materials']['tool']['reserved'], 3)
        self.assertEqual((costs['baseEU'], costs['baseTicks'], costs['peakStartupEU']), (2400, 150, 17))
        self.assertFalse(costs['unverified'])
        graph['requirements']['press']['outputs'][1]['chance'] = 1000
        self.assertEqual(bill(graph, known, {'wire': 1})['unverified']['wire']['quantity'], 1)
        estimate = bill(graph, known, {'wire': 1}, expected=True)
        self.assertEqual(estimate['batches']['press'], 10)
        self.assertEqual(estimate['stochastic'], {'wire': 'press'})
        self.assertEqual(estimate['materials']['tool']['quantity'], 3)
        with self.assertRaises(ValueError):
            bill(graph, known, {'missing': 1})
        with self.assertRaises(ValueError):
            bill(graph, known, {'plate': 0})

    def test_recycling_and_alternatives(self):
        routes = {
            'plate': [('press', [('ingot',)])],
            'ingot': [('recycle', [('plate',)]), ('blast', [('dust', 'ore'), ('gas',)])],
            'dust': [('grind', [('ingot',)])],
            'wire': [('mill', [('rod',)])],
            'rod': [('recycle', [('wire',)])],
        }
        known = source_sets(routes, {'ore', 'gas'})
        self.assertEqual(known['plate'], {'ore', 'gas'})
        self.assertNotIn('wire', known)
        self.assertNotIn('ingot', source_sets(routes, {'ore'}))

    def test_controller_cannot_make_itself(self):
        host = CORE + 'test_host'
        graph = dict(environment=[], research={}, hosts={'press': {host: 2}},
                     requirements={'create': dict(machine='press', voltage=120, conditions=[])},
                     recipes=[dict(path='create', inputs=[], outputs=[host])])
        self.assertNotIn(host, resolve(graph, 128)[0])
        self.assertNotIn('create', resolve(graph, 32, [host])[1])
        self.assertIn('create', resolve(graph, 128, [host])[1])

    def test_catalysts_need_the_voltage_and_the_right_socket(self):
        base = GT + 'opv_energy_input_hatch'
        large = base + '_16a'
        wireless = CORE + 'opv_wireless_input_hatch_64a'
        laser = CORE + 'opv_wireless_input_hatch_256a'
        low = CORE + 'iv_wireless_input_hatch_1048576a'
        maximum = GT + 'max_energy_input_hatch_4a'
        graph = dict(environment=['power/14', 'host'], recipes=[], requirements={}, sources={}, research={},
                     stations={}, temperatures={}, hosts={}, items={base, large, wireless, laser, low, maximum})

        def source(name, outputs, *inputs):
            graph['sources'][name] = dict(inputs=[[x] if isinstance(x, str) else x for x in inputs], outputs=outputs)

        for machine, eu in [(GT + 'autoclave', 8_053_063_680), (GT + 'chemical_bath', 8_053_063_680),
                            (CORE + 'quantum_force_transformer', 32_212_254_720)]:
            graph['hosts'][machine] = {'host': -1}
            graph['recipes'].append(dict(path=machine, inputs=[], outputs=[machine]))
            graph['requirements'][machine] = dict(machine=machine, voltage=eu, amperage=1, conditions=[])
        power(graph, source)

        def jobs(*hatches, cap=2 ** 35):
            _, completed = resolve(graph, cap, hatches, external=False)
            return completed & graph['requirements'].keys()

        catalysts = {GT + 'autoclave', GT + 'chemical_bath'}
        self.assertEqual(jobs(low, base), set())
        self.assertEqual(jobs(large), catalysts)
        self.assertEqual(jobs(base, laser), {CORE + 'quantum_force_transformer'})
        self.assertEqual(jobs(base, large), catalysts)
        self.assertEqual(jobs(maximum), catalysts)
        self.assertEqual(jobs(base, wireless), set(graph['requirements']))
        self.assertEqual(jobs(base, wireless, cap=2 ** 31), set())
        self.assertEqual(jobs(base, wireless, cap=2 ** 33), catalysts)

    def test_fusion_capacity_and_voltage(self):
        machine = 'gtceu:fusion_reactor'
        graph = dict(environment=[], research={}, hosts={machine: {CORE + 'mk4': 9, CORE + 'mk5': 10}},
                     requirements={'fusion': dict(machine=machine, voltage=1000, startupEU=2_100_000_000, conditions=[])},
                     recipes=[dict(path='fusion', inputs=[], outputs=[CORE + 'infinity'])])
        self.assertNotIn('fusion', resolve(graph, 1000, [CORE + 'mk4'])[1])
        self.assertIn('fusion', resolve(graph, 1000, [CORE + 'mk5'])[1])

    def test_first_template_requires_carrier_and_recording(self):
        edge = dict(path='assembly_line/test', inputs=[], outputs=[CORE + 'test'])
        graph = dict(environment=[], recipes=[edge], hosts={'line': {'gtceu:line': -1}},
                     requirements={edge['path']: dict(machine='line', voltage=1, conditions=['research/demo'])},
                     research={'demo': dict(parents=[], work=1, scannedWork=0, samples=['gtceu:sample'], tier=3)})
        seeds = [CORE + 'data_export_machine', CORE + 'neural_matrix']
        for grant in seeds:
            self.assertNotIn(edge['path'], resolve(graph, 1, [grant])[1])
        self.assertNotIn(edge['path'], resolve(graph, 1, seeds, research=False)[1])
        self.assertIn(edge['path'], resolve(graph, 1, seeds)[1])

    def test_first_points_are_cumulative_and_repeat_income_is_separate(self):
        graph = dict(environment=['overworld'], recipes=[], requirements={}, sources={
            'survey': dict(inputs=[['overworld']], outputs=[]),
            'early': dict(inputs=[['research/first']], outputs=[]),
            'sample': dict(inputs=[['lab']], outputs=[], voltage=120),
        }, income={'source/survey': {'space': 2}, 'source/early': {'space': 2},
                   'source/sample': {'space': None}}, research={
            'first': dict(parents=[], work=0, points={'space': 2}),
            'second': dict(parents=['first'], work=0, points={'space': 4}),
            'late': dict(parents=['second'], work=0, points={'space': 20}),
        })
        for ceiling, seeds in [(128, []), (32, ['lab'])]:
            known, _ = resolve(graph, ceiling, seeds, external=False)
            self.assertIn('research/second', known)
            self.assertNotIn('research/late', known)
        self.assertIn('research/late', resolve(graph, 128, ['lab'], external=False)[0])

    def test_scans_only_replace_zero_discounted_work(self):
        graph = dict(environment=['discovery/free', 'discovery/paid'], recipes=[], requirements={},
                     income={'source/scan': {}}, research={
                         name: dict(parents=[], work=100, scannedWork=discounted, points={})
                         for name, discounted in [('free', 0), ('paid', 1)]})
        known, _ = resolve(graph, 8, external=False)
        self.assertIn('research/free', known)
        self.assertNotIn('research/paid', known)
        self.assertIn('research/paid', resolve(graph, 8, ['source/computation'], external=False)[0])

    def test_large_reactor_needs_a_complete_shell_or_a_separate_controller(self):
        reactor = GT + 'large_chemical_reactor'
        plant = CORE + 'chemical_plant'
        coil = GT + 'cupronickel_coil_block'
        test_block = GT + 'connected_texture_test'
        steel = [GT + 'solid_machine_casing', GT + 'steel_pipe_casing']
        ptfe = [GT + 'inert_machine_casing', GT + 'ptfe_pipe_casing']
        jobs = ('magnesia', 'bulk')
        graph = dict(environment=[test_block], sources={}, research={}, coils={coil: 1800},
                     hosts={reactor: {reactor: -1, plant: -1, test_block: -1}},
                     recipes=[dict(path=k, inputs=[], outputs=[k]) for k in jobs],
                     requirements={k: dict(machine=reactor, voltage=30, conditions=[]) for k in jobs})

        def source(name, outputs, *inputs):
            graph['sources'][name] = dict(inputs=[g if isinstance(g, list) else [g] for g in inputs], outputs=outputs)

        def completed(*stock):
            return resolve(graph, 512, stock, external=False)[1].intersection(jobs)

        reactor_vessels(graph, source, ['magnesia'])
        mv = [*reactor_ports(False), 'power/2']
        hv = [*reactor_ports(True), 'power/3']
        self.assertFalse(completed(reactor, coil, *steel, *ptfe))
        self.assertFalse(completed(reactor, *steel, *ptfe, *mv, *hv))
        self.assertFalse(completed(coil, *steel, *ptfe, *mv, *hv))
        for missing in mv:
            self.assertFalse(completed(reactor, coil, *steel, *(set(mv) - {missing})))
        for wall, pipe in ((steel[0], ptfe[1]), (ptfe[0], steel[1])):
            self.assertEqual(completed(reactor, coil, wall, pipe, *mv), {'magnesia'})
        self.assertEqual(completed(reactor, coil, *steel, *mv), {'magnesia'})
        self.assertEqual(completed(reactor, coil, *ptfe, *hv), set(jobs))
        self.assertEqual(completed(plant), set(jobs))
        with self.assertRaisesRegex(ValueError, 'Unknown steel reactor'):
            reactor_vessels(graph, source, ['ordinary_reactor'])

    def test_host_and_its_fuel_must_both_be_available(self):
        graph = dict(environment=['steam', 'electric_press'], sources={
            'steam_press': dict(inputs=[['bronze_press'], ['steam']], outputs=['ready_steam']),
            'electric_press': dict(inputs=[['electric_press'], ['power']], outputs=['ready_electric']),
        }, research={}, hosts={}, poweredHosts={'press': {'ready_steam': 1, 'ready_electric': 2}},
            recipes=[dict(path='make', inputs=[], outputs=['plate'])], stations={'make': [['filter']]},
            requirements={'make': dict(machine='press', voltage=30, conditions=[])})
        self.assertNotIn('plate', resolve(graph, 32, ['filter'], external=False)[0])
        self.assertNotIn('plate', resolve(graph, 32, ['power'], external=False)[0])
        for extra in ('bronze_press', 'power'):
            self.assertIn('plate', resolve(graph, 32, ['filter', extra], external=False)[0])
        graph['requirements']['make']['voltage'] = 120
        self.assertNotIn('plate', resolve(graph, 128, ['filter', 'bronze_press'], external=False)[0])

    def test_station_quantities_and_tool_reservations(self):
        graph = dict(recipes=[dict(path='cut', inputs=[['wood'], ['knife']], outputs=['strips', 'bark']),
                             dict(path='assemble', inputs=[['strips'], ['bark']], outputs=['box'])],
                     requirements={}, coproducts={'cut': {'strips': 2, 'bark': 1}},
                     tools={'cut': [1]}, craftingYields={'assemble': 1}, quantities={'assemble': [4, 1]},
                     furnaceTicks={'cut': 150}, assemblerEnergy={'assemble': 40})
        known = dict(wood='source/logs', knife='source/tools', strips='cut', bark='cut', box='assemble')
        costs = bill(graph, known, {'box': 3})
        self.assertEqual(costs['batches'], {'assemble': 3, 'cut': 6})
        self.assertEqual(costs['materials']['knife']['reserved'], 1)
        self.assertEqual(costs['materials']['wood']['quantity'], 6)
        self.assertEqual((costs['furnaceTicks'], costs['crystalAssemblerAE']), (900, 120))

    def test_selector_conflict_after_tag_expansion(self):
        bend = dict(inputs=[dict(choices=['gtceu:iron_plate'], quantity=1, chance=10000)], machine='gtceu:bender')
        graph = dict(requirements={'bender/curved': bend, 'gtceu:bender/foil': bend},
                     selectors={'bender/curved': 3, 'gtceu:bender/foil': 1})
        check_inputs(graph)
        graph['selectors']['bender/curved'] = 1
        with self.assertRaisesRegex(ValueError, 'overlapping'):
            check_inputs(graph)
        bend['inputs'][0]['choices'] = []
        with self.assertRaisesRegex(ValueError, 'Empty material'):
            check_inputs(graph)

    def test_unresolved_empty_tag(self):
        self.assertNotIn('output', source_sets({'output': [('machine', [()])]}, set()))
