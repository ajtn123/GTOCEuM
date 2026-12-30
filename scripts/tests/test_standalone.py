# SPDX-License-Identifier: MIT
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import dev
from verify.chemistry import (ALLOYS, CATALYST_TICKS, CHEM, GENERATED_EXAMPLES, GT, MEMBRANES, METAL_PREMIX,
                              SPLIT, check_profile, check_shared_charges, run_profile, shared_charges)


def installation(chemistry):
    jobs, hosts, generators = {}, {}, {}
    mods = {'gtceu': '8', 'minecraft': '26.1.2', 'modularui': '3'}
    materials = ['gtceu:calcite']
    owner = CHEM if chemistry else GT

    def amount(key, count):
        return dict(choices=[key], quantity=count, chance=10000, maxChance=10000)

    def job(path, ticks=1, **gates):
        machine = path.split('/')[0]
        hosts.setdefault(machine, {machine: 1})
        recipe = dict(machine=machine, duration=ticks, inputs=[], outputs=[])
        jobs[path] = dict(recipe=recipe, gates=gates, euPerTick=120)
        return jobs[path]

    def special(path, process, ticks=1):
        row = job(path, ticks)
        row.update(reaction='special/' + path.split(':')[1], special=process, direction='forward')
        return row

    for name in ('black_bronze', 'black_bronze_gas'):
        job(GT + 'alloy_blast_smelter/' + name)
    generated = set(GENERATED_EXAMPLES)
    generated.update('electrolyzer/decomposition_electrolyzing_' + s for s in ('ammonium_chloride', 'cooperite'))
    if chemistry:
        generated.add('electrolyzer/decomposition_electrolyzing_1_octene')
    else:
        generated.update('electrolyzer/decomposition_electrolyzing_' + s for s in ('monazite', 'bastnasite'))
    for path in generated:
        treatment = job(GT + path)
        treatment['waitForOutputs'] = True
        if chemistry:
            treatment.update(reaction='material/' + path, direction='forward')
    cooperite = jobs[SPLIT + 'cooperite']
    cooperite['euPerTick'] = 60
    cooperite['recipe'].update(duration=648, inputs=[amount(GT + 'cooperite_dust', 6)], outputs=[
        amount(CHEM + 'platinum_metal_dust' if chemistry else GT + 'platinum_dust', 3),
        amount(GT + 'nickel_dust', 1), amount(GT + 'sulfur_dust', 1),
        amount(CHEM + 'palladium_metal_dust' if chemistry else GT + 'palladium_dust', 1)])
    chloride = jobs[SPLIT + 'ammonium_chloride']
    chloride['euPerTick'] = 60 if chemistry else 30
    products = [('nitrogen', 1000), ('hydrogen', 4000), ('chlorine', 1000)] if chemistry else [
        ('ammonia', 1000), ('hydrochloric_acid', 1000)]
    chloride['recipe'].update(duration=48 if chemistry else 20,
                              inputs=[amount(GT + 'ammonium_chloride_dust', 6 if chemistry else 2)],
                              outputs=[amount('fluid/gtceu:' + k, n) for k, n in products])
    soda = job(GT + 'electrolyzer/soda_ash_from_bicarbonate', 200)
    inputs = soda['recipe']['inputs'] = [amount(GT + 'sodium_bicarbonate_dust', 12)]
    outputs = soda['recipe']['outputs'] = [amount(GT + 'soda_ash_dust', 6), amount('fluid/gtceu:carbon_dioxide', 1000),
                                          amount('fluid/minecraft:water', 1000)]
    if chemistry:
        mods['gregtech_chemistry'] = '1'
        materials.append(CHEM + 'sodium_formate')
        for name, count in [('process_plant', 12), ('heated_reactor', 4), ('electrochemical_cell', 3)]:
            job(CHEM + 'assembler/' + name)
            for i in range(count):
                hosts[f'{name}_{i}'] = {CHEM + name: -1}
        soda['reaction'] = 'solvay/soda_ash'
        base = CHEM + 'catalyst_base'
        assembler = CHEM + 'assembler/'
        job(assembler + 'catalyst_base', 400)['recipe'].update(
            inputs=[amount(GT + 'dense_steel_plate', 1), amount(GT + 'steel_bolt', 16), amount(GT + 'steel_foil', 8),
                    amount('fluid/' + GT + 'stainless_steel', 576)], outputs=[amount(base, 1)])
        tube = job(CHEM + 'arc_furnace/titaniumdioxide_nanotube', 1440)
        tube['euPerTick'] = 7680
        tube['recipe'].update(inputs=[amount(CHEM + 'titanium_nanotube_precursor_dust', 1),
                                      amount('fluid/' + GT + 'oxygen', 576)],
                              outputs=[amount(CHEM + 'titanium_dioxide_nanotubes_dust', 1)])
        for material, ticks in CATALYST_TICKS.items():
            job(assembler + material.split(':')[1] + '_catalyst', ticks)['recipe'].update(
                inputs=[amount(base, 1), amount(material + '_dust', 16)], outputs=[amount(material + '_catalyst', 1)],
                conditions=['CleanroomCondition'])
        for membrane, material in MEMBRANES.items():
            job(assembler + membrane + '_ion_membrane')['recipe']['inputs'] = [amount(material + '_catalyst', 1)]
        bath = 'fluid/' + CHEM + 'anthracene'
        source = job(CHEM + 'arc_furnace/anthracene', 400)
        source['reaction'] = 'peroxide/bath'
        source['recipe'].update(inputs=[amount(GT + 'coke_gem', 1), amount('fluid/' + GT + 'oxygen', 400)],
                                outputs=[amount(bath, 100)])
        job(CHEM + 'chemical_reactor/hydrogen_peroxide')['recipe']['inputs'] = [dict(amount(bath, 1000), chance=0)]
        special(GT + 'brewery/biomass_from_sapling', 'brewing')
        apple = special(GT + 'chemical_reactor/golden_apple', 'workpiece')
        apple['copies'] = {GT + 'large_chemical_reactor/golden_apple': dict(apple)}
        electrode = special(CHEM + 'electrochemical_deposition/titanium_nanotube_precursor', 'electrode')
        electrode['recipe']['inputs'] = [
            amount(GT + 'titanium_foil', 16), dict(amount(GT + 'platinum_foil', 16), chance=0)]
        job(CHEM + 'retort/soda_ash_from_bicarbonate', 120)['recipe'].update(inputs=inputs, outputs=outputs)
        for electrolyte in ('iron_chromium', 'all_vanadium', 'zinc_iodide', 'organic_molecule', 'superconducting_ion'):
            fluid = 'fluid/' + CHEM + electrolyte + '_energy_'
            charge = special(CHEM + 'fuel_cell_energy_absorption/' + electrolyte + '_charge', 'flow_charge', 20)
            charge['convertedEnergy'] = 167772
            charge['recipe'].update(inputs=[amount(fluid + 'release', 1)], outputs=[amount(fluid + 'storage', 1)])
            release = special(CHEM + 'fuel_cell_energy_release/' + electrolyte + '_release', 'flow_discharge', 200)
            release.update(outputEUPerTick=167772, waitForOutputs=True)
            release['recipe'].update(inputs=[amount(fluid + 'storage', 200)], outputs=[amount(fluid + 'release', 190)])
    selector = dict(selector=1) if chemistry else {}
    calcite = job(GT + 'chemical_reactor/calcite_from_quicklime', **selector)
    calcite['copies'] = {GT + 'large_chemical_reactor/calcite_from_quicklime': {}}
    job(owner + 'chemical_reactor/formic_acid', 15 if chemistry else 100, **selector)
    tower = job(owner + 'distillation_tower/acidic_osmium_solution_separation')
    tower['copies'] = {'gtceu:distillery/acidic_osmium_solution_separation_to_hydrochloric_acid':
                       dict(gates=dict(selector=2 if chemistry else 1))}
    for machine, fluid, count, ticks in [('combustion_generator', 'ethanol', 1, 6), ('gas_turbine', 'methane', 2, 7)]:
        key = 'fluid/gtceu:' + fluid
        generators[f'gtceu:{machine}/{fluid}'] = dict(duration=ticks, euPerTick=32, inputs=[amount(key, count)])
        if chemistry:
            oxidation = special(CHEM + 'fuel_cell_energy_absorption/gtceu_' + fluid, 'fuel_oxidation')
            oxidation['convertedEnergy'] = 32 * ticks * 1000 // count
            oxidation['recipe']['inputs'] = [amount(key, 1000)]
    return dict(context=dict(mods=mods, hosts=hosts, materials=materials, generators=generators), routes=jobs)


class StandaloneTests(unittest.TestCase):
    def test_client_profiles_check_reload_and_model_errors(self):
        with (tempfile.TemporaryDirectory() as directory, patch('verify.chemistry.LOGS', Path(directory)),
              patch('verify.chemistry.checkout_revision', return_value='revision'),
              patch('verify.chemistry.jar', return_value='chemistry.jar'),
              patch('verify.chemistry.gradle', side_effect=lambda *args, project: args),
              patch('verify.chemistry.logged') as logged):
            tabs = 'Chemistry equipment and creative search passed, standalone=true\n'

            def result(addon):
                checks = tabs if addon == 'true' else ''
                return '\n'.join(checks + f'Standalone controller models passed {phase} reload, Chemistry={addon}'
                                 for phase in ('before', 'after'))

            logged.side_effect = [result('false'), result('true')]
            dev.main(['verify-chemistry', '--client'])
            self.assertEqual(logged.call_count, 2)
            for n, call in enumerate(logged.call_args_list):
                args, _ = call.args
                self.assertEqual('-Proute_chemistry=chemistry.jar' in args, n == 1)
                self.assertIn('-Proute_models=true', args)
                self.assertIn('runClient', args)
            self.assertFalse(list(Path(directory).iterdir()))
            logged.side_effect = None
            for bad in (result('false'), result('true').replace(tabs, '', 1),
                        result('true').replace('after reload', 'before reload'),
                        result('true') + '\nFailed to load model gtceu:models/block/machine/me_input_hatch.json',
                        result('true') + "\nMissing FluidModel for fluid 'gregtech_chemistry:flowing_acetylene'",
                        result('true') + '\nMissing block model: gregtech_chemistry:block/machine/heated_reactor'):
                logged.return_value = bad
                with self.subTest(log=bad), self.assertRaises(ValueError):
                    dev.main(['verify-chemistry', '--client', '--profile', 'chemistry'])

    def test_runner_selects_exact_case_and_keeps_the_addon_out_of_gt8(self):
        with tempfile.TemporaryDirectory() as directory:
            for profile in ('gt8', 'chemistry'):
                addon = profile == 'chemistry'
                folder = Path(directory) / 'standalone' / profile

                def launch(args, name):
                    self.assertIn('-Proute_run=' + str(folder), args)
                    self.assertEqual('-Proute_chemistry=chemistry.jar' in args, addon)
                    self.assertIn('runGameTestServer', args)
                    (folder / 'gametest-report.xml').write_text(
                        '<testsuite><testcase name="gtceu:standaloneroutes.reload"/></testsuite>')
                    return 'All 1 required tests passed'

                def export(path, machines):
                    data = installation(addon)
                    data['context']['phase'] = path.stem.split('-')[1]
                    return data

                with self.subTest(profile), patch('verify.chemistry.LOGS', Path(directory)), \
                        patch('verify.chemistry.gradle', side_effect=lambda *args, project: args), \
                        patch('verify.chemistry.jar', return_value='chemistry.jar') as jar, \
                        patch('verify.chemistry.logged', side_effect=launch), \
                        patch('verify.chemistry.snapshot', side_effect=export):
                    fuels, shared = run_profile(profile, 'version')
                    self.assertEqual(len(fuels), 2)
                    self.assertEqual({k for k in shared if k.startswith(ALLOYS)},
                                     {ALLOYS + name for name in ('black_bronze', 'black_bronze_gas')})
                    self.assertIn(GT + 'autoclave/autoclave_dust_apatite_water', shared)
                    self.assertEqual(jar.called, addon)

    def test_expected_owners_and_stray_mods(self):
        self.assertEqual(set(CATALYST_TICKS), set(MEMBRANES.values()))
        for chemistry in (False, True):
            data = installation(chemistry)
            check_profile(data, chemistry)
            with self.assertRaisesRegex(ValueError, 'mod list'):
                check_profile(data, not chemistry)
            data['context']['mods']['ae2'] = '26'
            with self.assertRaisesRegex(ValueError, 'mod list'):
                check_profile(data, chemistry)

    def test_generated_treatments_are_active_hosted_and_wait_for_output_space(self):
        for chemistry in (False, True):
            data = installation(chemistry)
            jobs = data['routes']
            extra = GT + 'sifter/sift_emerald_purified_ore_to_gems'
            jobs[extra] = dict(jobs[GT + 'sifter/sift_diamond_purified_ore_to_gems'])
            if chemistry:
                with self.assertRaisesRegex(ValueError, 'material treatment owner'):
                    check_profile(data, chemistry)
                jobs[extra]['reaction'] = 'material/' + extra[len(GT):]
            jobs[GT + 'sifter/other'] = dict(recipe=jobs[extra]['recipe'], waitForOutputs=False)
            check_profile(data, chemistry)
            del jobs[extra]['waitForOutputs']
            with self.assertRaisesRegex(ValueError, 'output protection.*sift_emerald'):
                check_profile(data, chemistry)
            jobs[extra]['waitForOutputs'] = True
            data['inactive'] = {extra: jobs.pop(extra)}
            with self.assertRaisesRegex(ValueError, 'Unindexed.*sift_emerald'):
                check_profile(data, chemistry)
            del data['inactive']
            machine = GT + 'thermal_centrifuge'
            hosts = data['context']['hosts']
            saved = hosts.pop(machine)
            with self.assertRaisesRegex(ValueError, 'No host.*thermal_centrifuge'):
                check_profile(data, chemistry)
            hosts[machine] = saved
            del jobs[GT + 'electrolyzer/decomposition_electrolyzing_' + ('1_octene' if chemistry else 'salt')]
            with self.assertRaisesRegex(ValueError, 'Missing generated treatments'):
                check_profile(data, chemistry)

    def test_cooling_must_preserve_blast_furnace_neighbors(self):
        for chemistry in (False, True):
            data = installation(chemistry)
            del data['routes'][GT + 'alloy_blast_smelter/black_bronze_gas']
            with self.subTest(chemistry), self.assertRaisesRegex(ValueError, 'black_bronze_gas'):
                check_profile(data, chemistry)
        with patch('verify.chemistry.checkout_revision', return_value='revision'), \
                patch('verify.chemistry.run_profile', side_effect=[({}, {'steel': 1}), ({}, {'steel': 2})]):
            with self.assertRaisesRegex(ValueError, r'Changed native charges \(1\)'):
                dev.main(['verify-chemistry'])

    def test_native_output_order_and_grades_survive_the_new_provider(self):
        native, addon = [installation(flag)['routes'] for flag in (False, True)]
        scrap = GT + 'macerator/macerate_ev_extruder'
        reactor = GT + 'arc_furnace/arc_lv_chemical_reactor'
        grade = GT + 'autoclave/autoclave_dust_apatite_water'
        for jobs in native, addon:
            jobs[scrap] = dict(recipe=dict(outputs=['aluminium', 'kanthal']))
            ticks = 10 if jobs is native else 20
            oxygen = dict(choices=['fluid/gtceu:oxygen'], quantity=ticks, chance=10000, maxChance=10000)
            jobs[reactor] = dict(recipe=dict(inputs=['reactor', oxygen], duration=ticks, outputs=[ticks]))
        before, after = shared_charges(native), shared_charges(addon)
        check_shared_charges(before, after)
        for changed in (after | {scrap: dict(recipe=dict(outputs=['kanthal', 'aluminium']))},
                        {k: v for k, v in after.items() if k != grade},
                        after | {grade: dict(after[grade], euPerTick=512)},
                        after | {reactor: ['wrong machine']},
                        after | {ALLOYS + 'extra': 1}):
            with self.assertRaisesRegex(ValueError, r'Changed native charges \(1\)'):
                check_shared_charges(before, changed)
        addon[reactor]['recipe']['duration'] += 1
        with self.assertRaisesRegex(ValueError, 'reactor recycling feed'):
            shared_charges(addon)

    def test_deliberate_changes_to_material_decomposition(self):
        for chemistry in (False, True):
            for key in ('ammonium_chloride', 'cooperite'):
                data = installation(chemistry)
                data['routes'][SPLIT + key]['recipe']['outputs'].reverse()
                with self.subTest(key), self.assertRaisesRegex(ValueError, key.split('_')[0]):
                    check_profile(data, chemistry)
        for ore in ('monazite', 'bastnasite'):
            data = installation(True)
            data['routes'][SPLIT + ore] = installation(False)['routes'][SPLIT + ore]
            with self.assertRaisesRegex(ValueError, 'rare earth shortcuts'):
                check_profile(data, True)

    def test_premix_requires_the_pack_and_has_no_automatic_metal_return(self):
        for path in (CHEM + 'mixer/' + METAL_PREMIX, CHEM + 'chemical_bath/amber_gold_nano_fusilli',
                     GT + 'electrolyzer/decomposition_electrolyzing_' + METAL_PREMIX,
                     GT + 'centrifuge/decomposition_centrifuging__' + METAL_PREMIX):
            data = installation(True)
            machine = path.replace(CHEM, GT).split('/')[0]
            data['routes'][path] = dict(recipe=dict(machine=machine), waitForOutputs=True)
            with self.subTest(path), self.assertRaisesRegex(ValueError, 'metal premix'):
                check_profile(data, True)

    def test_same_count_substitutions_fail(self):
        def failures(data):
            context, jobs = data['context'], data['routes']
            yield context['hosts']['process_plant_0'], CHEM + 'process_plant', None
            yield context['generators']['gtceu:gas_turbine/methane'], 'duration', 8
            yield jobs[CHEM + 'fuel_cell_energy_absorption/gtceu_ethanol'], 'convertedEnergy', 0
            release = jobs[CHEM + 'fuel_cell_energy_release/iron_chromium_release']
            yield release, 'special', 'flow_charge'
            yield release, 'direction', 'reverse'
            yield release, 'reaction', 'special/fuel_cell_energy_release/all_vanadium_release'
            yield jobs[GT + 'chemical_reactor/golden_apple'], 'copies', {}
            yield release, 'outputEUPerTick', 167773
            yield release, 'outputEUPerTick', None
            yield release, 'waitForOutputs', False
            yield release['recipe']['outputs'][0], 'quantity', 200
            yield release['recipe']['inputs'][0], 'choices', ['fluid/' + CHEM + 'all_vanadium_energy_storage']
            yield jobs[GT + 'electrolyzer/soda_ash_from_bicarbonate']['recipe']['inputs'][0], 'quantity', 11
            yield jobs[GT + 'chemical_reactor/calcite_from_quicklime'], 'copies', {}
            yield jobs[CHEM + 'chemical_reactor/formic_acid']['gates'], 'selector', 2
            yield jobs[CHEM + 'arc_furnace/anthracene']['recipe']['outputs'][0], 'quantity', 1000
            yield jobs[CHEM + 'chemical_reactor/hydrogen_peroxide']['recipe']['inputs'][0], 'chance', 10000
            yield jobs[CHEM + 'assembler/catalyst_base']['recipe']['outputs'][0], 'quantity', 2
            yield jobs[CHEM + 'arc_furnace/titaniumdioxide_nanotube'], 'euPerTick', 1920
            yield jobs[CHEM + 'assembler/silver_catalyst']['recipe'], 'conditions', []
            yield jobs[CHEM + 'assembler/platinum_catalyst']['recipe'], 'duration', 779
            yield jobs[CHEM + 'assembler/palladium_catalyst']['recipe']['inputs'][1], 'quantity', 15
            yield jobs[CHEM + 'assembler/polyacrylic_acid_ion_membrane']['recipe'], 'inputs', []
            electrode = jobs[CHEM + 'electrochemical_deposition/titanium_nanotube_precursor']
            yield electrode['recipe']['inputs'][1], 'chance', 10000
            yield electrode['recipe']['inputs'][0], 'choices', []

        data = installation(True)
        for obj, key, replacement in failures(data):
            old = obj.pop(key)
            if replacement is not None:
                obj[key] = replacement
            with self.subTest(key), self.assertRaises(ValueError):
                check_profile(data, True)
            obj[key] = old

    def test_command_compares_native_fuels_and_supports_a_single_profile(self):
        with patch('verify.chemistry.checkout_revision', return_value='revision'), \
                patch('verify.chemistry.run_profile', side_effect=[({}, {}), ({'changed': 1}, {}), ({}, {})]) as run:
            with self.assertRaisesRegex(ValueError, 'native combustion'):
                dev.main(['verify-chemistry'])
            self.assertEqual([c.args[0] for c in run.call_args_list], ['gt8', 'chemistry'])
            dev.main(['verify-chemistry', '--profile', 'gt8'])
            self.assertEqual(run.call_args.args, ('gt8', 'revision'))
