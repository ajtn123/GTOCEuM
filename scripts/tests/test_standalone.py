# SPDX-License-Identifier: MIT
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import dev
from verify.chemistry import CHEM, GT, check_profile, run_profile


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
        bath = 'fluid/' + CHEM + 'anthracene'
        source = job(CHEM + 'arc_furnace/anthracene', 400)
        source['reaction'] = 'peroxide/bath'
        source['recipe'].update(inputs=[amount(GT + 'coke_gem', 1), amount('fluid/' + GT + 'oxygen', 400)],
                                outputs=[amount(bath, 100)])
        job(CHEM + 'chemical_reactor/hydrogen_peroxide')['recipe']['inputs'] = [dict(amount(bath, 1000), chance=0)]
        job(CHEM + 'electrochemical_deposition/titanium_nanotube_precursor')['recipe']['inputs'] = [
            amount(GT + 'titanium_foil', 16), dict(amount(GT + 'platinum_foil', 16), chance=0)]
        job(CHEM + 'retort/soda_ash_from_bicarbonate', 120)['recipe'].update(inputs=inputs, outputs=outputs)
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
            oxidation = job(CHEM + 'fuel_cell_energy_absorption/gtceu_' + fluid)
            oxidation['convertedEnergy'] = 32 * ticks * 1000 // count
            oxidation['recipe']['inputs'] = [amount(key, 1000)]
    return dict(context=dict(mods=mods, hosts=hosts, materials=materials, generators=generators), routes=jobs)


class StandaloneTests(unittest.TestCase):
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
                    self.assertEqual(len(run_profile(profile, 'version')), 2)
                    self.assertEqual(jar.called, addon)

    def test_expected_owners_and_stray_mods(self):
        for chemistry in (False, True):
            data = installation(chemistry)
            check_profile(data, chemistry)
            with self.assertRaisesRegex(ValueError, 'mod list'):
                check_profile(data, not chemistry)
            data['context']['mods']['ae2'] = '26'
            with self.assertRaisesRegex(ValueError, 'mod list'):
                check_profile(data, chemistry)

    def test_same_count_substitutions_fail(self):
        def failures(data):
            context, jobs = data['context'], data['routes']
            yield context['hosts']['process_plant_0'], CHEM + 'process_plant', None
            yield context['generators']['gtceu:gas_turbine/methane'], 'duration', 8
            yield jobs[CHEM + 'fuel_cell_energy_absorption/gtceu_ethanol'], 'convertedEnergy', 0
            yield jobs[GT + 'electrolyzer/soda_ash_from_bicarbonate']['recipe']['inputs'][0], 'quantity', 11
            yield jobs[GT + 'chemical_reactor/calcite_from_quicklime'], 'copies', {}
            yield jobs[CHEM + 'chemical_reactor/formic_acid']['gates'], 'selector', 2
            yield jobs[CHEM + 'arc_furnace/anthracene']['recipe']['outputs'][0], 'quantity', 1000
            yield jobs[CHEM + 'chemical_reactor/hydrogen_peroxide']['recipe']['inputs'][0], 'chance', 10000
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
                patch('verify.chemistry.run_profile', side_effect=[{}, {'changed': 1}, {}]) as run:
            with self.assertRaisesRegex(ValueError, 'native combustion'):
                dev.main(['verify-chemistry'])
            self.assertEqual([c.args[0] for c in run.call_args_list], ['gt8', 'chemistry'])
            dev.main(['verify-chemistry', '--profile', 'gt8'])
            self.assertEqual(run.call_args.args, ('gt8', 'revision'))
