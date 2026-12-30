# SPDX-License-Identifier: MIT
"""Load GT8 without the pack, with and without the optional chemistry provider."""
import tempfile
from collections import Counter
from pathlib import Path

import diagnose
from audit.chemistry import GENERATED
from audit.routes import check_reload, delta, snapshot
from build import jar
from verify.gametests import check_results, checkout_revision
from verify.instances import MODEL_PROBLEMS, reject, require
from workspace import LOGS, MODS, ROOT, SCRIPTS, gradle, logged

GT = 'gtceu:'
CHEM = 'gregtech_chemistry:'
ALLOYS = GT + 'alloy_blast_smelter/'
RECYCLERS = (GT + 'macerator/macerate_', GT + 'arc_furnace/arc_')
SPLIT = GT + 'electrolyzer/decomposition_electrolyzing_'
REFINED_ORES = {SPLIT + 'monazite', SPLIT + 'bastnasite'}
METAL_PREMIX = 'tetrachloroauric_acid_silver_nitrate_premix_solution'
CONTROLLERS = {CHEM + 'process_plant': 12, CHEM + 'heated_reactor': 4, CHEM + 'electrochemical_cell': 3}
FUELS = [('combustion_generator', 'ethanol', 1, 6), ('gas_turbine', 'methane', 2, 7)]
# Keep one example of each builder branch so a missing family cannot make the full scan pass.
GENERATED_EXAMPLES = {
    'electrolyzer/decomposition_electrolyzing_salt', 'centrifuge/decomposition_centrifuging__battery_alloy',
    'autoclave/autoclave_dust_apatite_water', 'autoclave/autoclave_dust_apatite_distilled',
    'vacuum_freezer/cool_hot_black_bronze_ingot', 'vacuum_freezer/cool_hot_enriched_naquadah_ingot',
    'thermal_centrifuge/centrifuge_almandine_crushed_ore_to_refined_ore',
    'thermal_centrifuge/centrifuge_almandine_purified_ore_to_refined_ore',
    'chemical_bath/bathe_aluminium_crushed_ore_to_purified_ore',
    'centrifuge/centrifuge_almandine_dirty_dust_to_dust', 'centrifuge/centrifuge_almandine_pure_dust_to_dust',
    'electromagnetic_separator/separate_basaltic_mineral_sand_pure_dust_to_dust',
    'sifter/sift_almandine_purified_ore_to_gems', 'sifter/sift_diamond_purified_ore_to_gems',
}
CATALYST_TICKS = {
    GT + 'nickel': 232, GT + 'silver': 428, GT + 'platinum': 780, GT + 'palladium': 424,
    CHEM + 'titanium_dioxide_nanotubes': 104, CHEM + 'rhodium_rhenium_naquadah': 1084,
}
MEMBRANES = {
    'graphene': GT + 'platinum',
    'polyacrylic_acid': GT + 'palladium',
    'polytetrafluoroethylene': GT + 'nickel',
    'polyvinylidene_fluoride': GT + 'silver',
    'polous_polyolefin_sulfonate': CHEM + 'titanium_dioxide_nanotubes',
    'polypyrrole': CHEM + 'rhodium_rhenium_naquadah',
    'sdbhic_resin': CHEM + 'rhodium_rhenium_naquadah',
    'perfluorosulfonic_acid_polytetrafluoroethylene_copolymer': CHEM + 'rhodium_rhenium_naquadah',
}


def amounts(entries):
    return [(a['choices'][0], a['quantity']) if len(a['choices']) == 1 and a['chance'] == a['maxChance']
            else None for a in entries]


def check_composition(job, chemistry):
    """Check the two materials with different component lists in ChemicalExtensions."""
    platinum, palladium = ((CHEM + 'platinum_metal_dust', CHEM + 'palladium_metal_dust') if chemistry
                           else (GT + 'platinum_dust', GT + 'palladium_dust'))
    cooperite = job(SPLIT + 'cooperite')
    if (cooperite['euPerTick'] != 60 or cooperite['recipe']['duration'] != 648
            or amounts(cooperite['recipe']['inputs']) != [(GT + 'cooperite_dust', 6)]
            or amounts(cooperite['recipe']['outputs']) != [
                (platinum, 3), (GT + 'nickel_dust', 1), (GT + 'sulfur_dust', 1), (palladium, 1)]):
        raise ValueError('Wrong cooperite grades')
    charge, ticks, power, products = (
        (6, 48, 60, [('nitrogen', 1000), ('hydrogen', 4000), ('chlorine', 1000)]) if chemistry
        else (2, 20, 30, [('ammonia', 1000), ('hydrochloric_acid', 1000)]))
    chloride = job(SPLIT + 'ammonium_chloride')
    if (chloride['euPerTick'] != power or chloride['recipe']['duration'] != ticks
            or amounts(chloride['recipe']['inputs']) != [(GT + 'ammonium_chloride_dust', charge)]
            or amounts(chloride['recipe']['outputs']) != [('fluid/' + GT + key, n) for key, n in products]):
        raise ValueError('Wrong ammonium chloride decomposition')


def check_catalysts(job):
    """The standalone cell needs a first proton membrane before it can produce nanotube precursors."""
    base = CHEM + 'catalyst_base'
    assembler = CHEM + 'assembler/'
    frame = job(assembler + 'catalyst_base')
    if (frame['euPerTick'] != 120 or frame['recipe']['duration'] != 400
            or amounts(frame['recipe']['inputs']) != [(GT + 'dense_steel_plate', 1), (GT + 'steel_bolt', 16),
                                                      (GT + 'steel_foil', 8), ('fluid/' + GT + 'stainless_steel', 576)]
            or amounts(frame['recipe']['outputs']) != [(base, 1)]):
        raise ValueError('Wrong standalone catalyst base charge')
    tubes = job(CHEM + 'arc_furnace/titaniumdioxide_nanotube')
    if (tubes['euPerTick'] != 7680 or tubes['recipe']['duration'] != 1440
            or amounts(tubes['recipe']['inputs']) != [(CHEM + 'titanium_nanotube_precursor_dust', 1),
                                                      ('fluid/' + GT + 'oxygen', 576)]
            or amounts(tubes['recipe']['outputs']) != [(CHEM + 'titanium_dioxide_nanotubes_dust', 1)]):
        raise ValueError('Wrong standalone nanotube charge')
    for material, ticks in CATALYST_TICKS.items():
        assembly = job(assembler + material.split(':')[1] + '_catalyst')
        recipe = assembly['recipe']
        if (assembly['euPerTick'] != 120 or recipe['duration'] != ticks
                or recipe['conditions'] != ['CleanroomCondition']
                or amounts(recipe['inputs']) != [(base, 1), (material + '_dust', 16)]
                or amounts(recipe['outputs']) != [(material + '_catalyst', 1)]):
            raise ValueError(f'Wrong standalone catalyst assembly for {material}')
    for membrane, material in MEMBRANES.items():
        recipe = job(assembler + membrane + '_ion_membrane')['recipe']
        if (material + '_catalyst', 1) not in amounts(recipe['inputs']):
            raise ValueError(f'Wrong catalyst for the {membrane} membrane')


def check_profile(data, chemistry):
    context, jobs = data['context'], data['routes']
    mods, hosts = context['mods'], context['hosts']
    extra = mods.keys() - {'gtceu', 'minecraft', 'neoforge', 'modularui', 'registrate', 'gregtech_chemistry'}
    if extra or 'gtceu' not in mods or ('gregtech_chemistry' in mods) != chemistry:
        raise ValueError(f'Wrong standalone mod list: {sorted(mods)}')
    if any(key.startswith(CHEM) for key in context['materials']) != chemistry:
        raise ValueError('Unexpected Chemistry materials in the GT registry')
    modes = Counter(host for machines in hosts.values() for host in machines if host in CONTROLLERS)
    if modes != (CONTROLLERS if chemistry else {}):
        raise ValueError(f'Unexpected standalone controller modes: {modes}')

    def job(path):
        if path not in jobs:
            raise ValueError(f'Missing {path}')
        row = jobs[path]
        if not hosts.get(row['recipe']['machine']):
            raise ValueError(f'No host for {path}')
        return row

    def special(path, process):
        row = job(path)
        if (row.get('reaction') != 'special/' + path.split(':', 1)[1] or row.get('direction') != 'forward'
                or row.get('special') != process or row['recipe']['machine'].split(':')[-1] != path.split('/')[0].split(':')[-1]):
            raise ValueError(f'Expected a {process} special reaction for {path}')
        return row

    if chemistry:
        # Core alone supplies the silver solution and the amber gold bath. A GT-generated split
        # would treat each bucket of dilute premix as an entire charge of precious metals.
        forbidden = {CHEM + 'mixer/' + METAL_PREMIX, CHEM + 'chemical_bath/amber_gold_nano_fusilli',
                     GT + 'electrolyzer/decomposition_electrolyzing_' + METAL_PREMIX,
                     GT + 'centrifuge/decomposition_centrifuging__' + METAL_PREMIX}
        if leaked := forbidden.intersection(jobs.keys() | data.get('inactive', {}).keys()):
            raise ValueError(f'Unexpected standalone metal premix routes: {sorted(leaked)}')

    def generated(paths):
        return {path for path in paths if path.startswith(GT) and GENERATED.fullmatch(path[len(GT):])}

    inactive = generated(data.get('inactive', {}))
    if inactive:
        raise ValueError(f'Unindexed generated treatments: {sorted(inactive)[:5]}')
    active = generated(jobs)
    required = {GT + path for path in GENERATED_EXAMPLES}
    if chemistry:
        if leaked := active & REFINED_ORES:
            raise ValueError(f'Unexpected rare earth shortcuts: {sorted(leaked)}')
        required.add(GT + 'electrolyzer/decomposition_electrolyzing_1_octene')
    else:
        required.update(REFINED_ORES)
    if missing := required - active:
        raise ValueError(f'Missing generated treatments: {sorted(missing)}')
    for path in sorted(active):
        row = job(path)
        if row['recipe']['machine'] != path.split('/')[0] or row.get('waitForOutputs') is not True:
            raise ValueError(f'Wrong machine or missing output protection for {path}')
        if chemistry and (row.get('reaction') != 'material/' + path[len(GT):] or row.get('direction') != 'forward'):
            raise ValueError(f'Wrong material treatment owner or direction for {path}')
    check_composition(job, chemistry)

    # GT emits alloy recipes after offering the hot ingot to the cooling provider.
    for suffix in ('black_bronze', 'black_bronze_gas'):
        job(ALLOYS + suffix)

    # This base job is available under one GT ID in either installation, with the same material balance.
    soda = job(GT + 'electrolyzer/soda_ash_from_bicarbonate')
    recipe = soda['recipe']
    if (amounts(recipe['inputs']) != [('gtceu:sodium_bicarbonate_dust', 12)]
            or amounts(recipe['outputs']) != [('gtceu:soda_ash_dust', 6), ('fluid/gtceu:carbon_dioxide', 1000),
                                               ('fluid/minecraft:water', 1000)]
            or recipe['duration'] != 200 or soda['euPerTick'] != 120
            or soda.get('reaction') != ('solvay/soda_ash' if chemistry else None)):
        raise ValueError('Unexpected soda ash charge or chemistry owner')
    if chemistry:
        unhosted = sorted(path for path, row in jobs.items()
                          if row.get('reaction') and not hosts.get(row['recipe']['machine']))
        if unhosted:
            raise ValueError(f'Catalog jobs without a registered machine: {unhosted[:5]}')
        for controller in CONTROLLERS:
            job(CHEM + 'assembler/' + controller.split(':')[1])
        check_catalysts(job)
        source = job(CHEM + 'arc_furnace/anthracene')
        bath = 'fluid/' + CHEM + 'anthracene'
        held = job(CHEM + 'chemical_reactor/hydrogen_peroxide')['recipe']['inputs'][:1]
        if (source.get('reaction') != 'peroxide/bath' or source['recipe']['duration'] != 400 or source['euPerTick'] != 120
                or amounts(source['recipe']['inputs']) != [(GT + 'coke_gem', 1), ('fluid/' + GT + 'oxygen', 400)]
                or amounts(source['recipe']['outputs']) != [(bath, 100)] or not held
                or held[0]['choices'] != [bath] or held[0]['quantity'] != 1000 or held[0]['chance']):
            raise ValueError('Ten coke charges must prime the reusable peroxide bath')
        special(GT + 'brewery/biomass_from_sapling', 'brewing')
        apple = special(GT + 'chemical_reactor/golden_apple', 'workpiece')
        copy = apple.get('copies', {}).get(GT + 'large_chemical_reactor/golden_apple', {})
        if (copy.get('special'), copy.get('reaction')) != ('workpiece', apple['reaction']):
            raise ValueError('The large golden apple copy must retain its workpiece declaration')
        electrode = special(CHEM + 'electrochemical_deposition/titanium_nanotube_precursor', 'electrode')
        foils = electrode['recipe']['inputs'][:2]
        if (amounts(foils[:1]) != [(GT + 'titanium_foil', 16)] or len(foils) != 2
                or foils[1]['choices'] != [GT + 'platinum_foil'] or foils[1]['quantity'] != 16 or foils[1]['chance']):
            raise ValueError('The nanotube charge needs titanium foil and reusable platinum foil')
        retort = job(CHEM + 'retort/soda_ash_from_bicarbonate')
        if (retort['recipe']['duration'] != 120 or retort['euPerTick'] != 120
                or any(recipe[key] != retort['recipe'][key] for key in ('inputs', 'outputs'))):
            raise ValueError('The Retort must process the same soda ash charge in 120 ticks')
        for electrolyte in ('iron_chromium', 'all_vanadium', 'zinc_iodide', 'organic_molecule', 'superconducting_ion'):
            charge = special(CHEM + 'fuel_cell_energy_absorption/' + electrolyte + '_charge', 'flow_charge')
            release = special(CHEM + 'fuel_cell_energy_release/' + electrolyte + '_release', 'flow_discharge')
            fluid = 'fluid/' + CHEM + electrolyte + '_energy_'
            if (charge.get('convertedEnergy', 0) <= 0 or release.get('outputEUPerTick') != charge['convertedEnergy']
                    or release['recipe']['duration'] != 200 or not release.get('waitForOutputs')
                    or amounts(charge['recipe']['inputs']) != [(fluid + 'release', 1)]
                    or amounts(charge['recipe']['outputs']) != [(fluid + 'storage', 1)]
                    or amounts(release['recipe']['inputs']) != [(fluid + 'storage', 200)]
                    or amounts(release['recipe']['outputs']) != [(fluid + 'release', 190)]):
                raise ValueError(f'Flow-cell charge, discharge power or electrolyte return changed for {electrolyte}')
    elif any(path.startswith(CHEM) or 'reaction' in row or 'special' in row for path, row in jobs.items()):
        raise ValueError('Addon recipes leaked into GT8 alone')

    calcite = job(GT + 'chemical_reactor/calcite_from_quicklime')
    if (calcite['gates'].get('selector') != (1 if chemistry else None)
            or GT + 'large_chemical_reactor/calcite_from_quicklime' not in calcite.get('copies', {})):
        raise ValueError('Incorrect calcite selector or large reactor copy')
    owner = CHEM if chemistry else GT
    acid = job(owner + 'chemical_reactor/formic_acid')
    if ((GT if chemistry else CHEM) + 'chemical_reactor/formic_acid' in jobs
            or acid['gates'].get('selector') != (1 if chemistry else None)
            or acid['recipe']['duration'] != (15 if chemistry else 100)):
        raise ValueError('Wrong formic acid route')
    tower = job(owner + 'distillation_tower/acidic_osmium_solution_separation')
    cut = tower.get('copies', {}).get(GT + 'distillery/acidic_osmium_solution_separation_to_hydrochloric_acid')
    if not cut or cut['gates'].get('selector') != (2 if chemistry else 1):
        raise ValueError('Wrong osmium tower or derived acid cut')

    for machine, name, quantity, duration in FUELS:
        fuel = context['generators'].get(f'{GT}{machine}/{name}')
        if (not fuel or fuel['duration'] != duration or fuel['euPerTick'] != 32
                or amounts(fuel['inputs']) != [('fluid/' + GT + name, quantity)]):
            raise ValueError(f'Unexpected generator value for {name}')
        if chemistry:
            oxidation = special(CHEM + 'fuel_cell_energy_absorption/gtceu_' + name, 'fuel_oxidation')
            expected = fuel['euPerTick'] * duration * 1000 // quantity
            if (oxidation.get('convertedEnergy') != expected
                    or amounts(oxidation['recipe']['inputs'])[:1] != [('fluid/' + GT + name, 1000)]):
                raise ValueError(f'Oxidation energy disagrees with the current {name} generator')


def shared_charges(jobs):
    """Keep only native production that should survive the change of provider."""
    shared = {}
    for path, row in jobs.items():
        if path.startswith(ALLOYS):
            shared[path] = row
        elif path.startswith(RECYCLERS):
            if not path.endswith('_chemical_reactor'):
                shared[path] = row
                continue
            # Reactor hardware changes both the metals recovered and time spent melting them.
            # The arc furnace still consumes one mB of oxygen per tick.
            recipe = row['recipe']
            expected = [('fluid/gtceu:oxygen', recipe['duration'])] if path.startswith(GT + 'arc_furnace/') else []
            if amounts(recipe['inputs'][1:]) != expected:
                raise ValueError(f'Wrong reactor recycling feed for {path}')
            shared[path] = recipe['inputs'][0]
        elif path.startswith(GT) and GENERATED.fullmatch(path[len(GT):]):
            # ChemicalExtensions disables two shortcuts and replaces two sets of components.
            if path in REFINED_ORES or path in (SPLIT + 'cooperite', SPLIT + 'ammonium_chloride'):
                continue
            shared[path] = {k: v for k, v in row.items() if k not in ('reaction', 'direction')}
    return shared


def check_shared_charges(native, provided):
    # Chemistry introduces more materials, each with their own treatments and recyclers.
    # Both installations must still offer the exact same set of alloy blast charges.
    compared = native.keys() | {k for k in provided if k.startswith(ALLOYS)}
    changed = sorted(k for k in compared if native.get(k) != provided.get(k))
    if changed:
        raise ValueError(f'Changed native charges ({len(changed)}): {changed[:5]}')


def profile_args(profile, revision, folder):
    args = ['-I', str(SCRIPTS / 'workspace-maven.init.gradle'), '-I', str(SCRIPTS / 'verify/standalone.init.gradle'),
            f'-Proute_run={folder}', f'-Proute_revision={revision}']
    if profile == 'chemistry':
        chemistry = next(mod for mod in MODS if mod.path == 'mods/gregtech-chemistry')
        args.append(f'-Proute_chemistry={jar(chemistry)}')
    return args


def run_models(profile, revision):
    LOGS.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=LOGS, prefix='model-check-') as temp:
        folder = Path(temp)
        (folder / 'options.txt').write_text('onboardAccessibility:false\npauseOnLostFocus:false\nmaxFps:30\n'
                                            'renderDistance:3\nsimulationDistance:5\n')
        args = profile_args(profile, revision, folder)
        name = f'verify-chemistry-{profile}-models'
        command = gradle(*args, '-Proute_models=true', 'runClient', project=ROOT / 'mods/gregtech-modern')
        text = logged(command, name)
        log = LOGS / (name + '.log')
        reject(text, log, *MODEL_PROBLEMS, 'Standalone controller models failed', 'Caught error loading resourcepacks')
        enabled = str(profile == 'chemistry').lower()
        if profile == 'chemistry' and text.count('Chemistry equipment and creative search passed, standalone=true') != 2:
            raise ValueError(f'Expected Chemistry equipment and creative search before and after reload in {log}')
        for phase in ('before', 'after'):
            require(text, log, f'Standalone controller models passed {phase} reload, Chemistry={enabled}')
        print(f'{profile} controller models passed on first load and reload')


def run_profile(profile, revision):
    folder = LOGS / 'standalone' / profile
    folder.mkdir(parents=True, exist_ok=True)
    if any((folder / 'mods').glob('*.jar')):
        raise ValueError(f'Unexpected mods in {folder / "mods"}')
    args = profile_args(profile, revision, folder)
    xml = folder / 'gametest-report.xml'
    first, second = folder / 'routes-before.json', folder / 'routes-after.json'
    for path in (xml, first, second):
        path.unlink(missing_ok=True)
    text = logged(gradle(*args, 'runGameTestServer', project=ROOT / 'mods/gregtech-modern'),
                  'verify-chemistry-' + profile)
    report = diagnose.analyze(text, 0)
    diagnose.display(report)
    check_results(report, xml, 'standaloneroutes.reload', namespace='gtceu')
    before, after = snapshot(first, ()), snapshot(second, ())
    if (before['context']['phase'], after['context']['phase']) != ('before', 'after'):
        raise ValueError(f'Missing one side of the reload in {folder}')
    check_reload(delta(before, after))
    check_profile(after, profile == 'chemistry')
    print(f'{profile}: {len(after["routes"])} stable routes in {folder}')
    return after['context']['generators'], shared_charges(after['routes'])


def verify_chemistry(profile=None, client=False):
    revision = checkout_revision()
    if client:
        for name in ([profile] if profile else ['gt8', 'chemistry']):
            run_models(name, revision)
        return
    if profile:
        run_profile(profile, revision)
        return
    native, original = run_profile('gt8', revision)
    provided, delegated = run_profile('chemistry', revision)
    if native != provided:
        raise ValueError('Chemistry changed the native combustion or gas turbine recipes')
    check_shared_charges(original, delegated)
