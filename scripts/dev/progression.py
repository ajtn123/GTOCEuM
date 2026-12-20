# SPDX-License-Identifier: MIT
"""Trace the first available production route with explicit host, voltage and research constraints."""
import argparse
from collections import Counter, defaultdict, deque
from fractions import Fraction
from math import ceil
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = 'gtoceum_core:'
TIERS = 'ULV LV MV HV EV IV LuV ZPM UV UHV UEV UIV UXV OpV MAX'.split()
CARRIERS = ['gtceu:data_stick', 'gtceu:data_orb', 'gtceu:data_module'] + [
    CORE + item for item in ('neural_matrix', 'atomic_archives', 'obsidian_matrix',
                            'closed_timelike_curve_guidance_unit', 'microcosm')]


def report_dir(dev=False):
    profile = hashlib.sha256((ROOT / 'pack/index.toml').read_bytes()).hexdigest()
    if dev:
        profile += '-stellaris-dev'
    return ROOT / 'local/pack-runs' / profile / 'gameTestServer'


def load(dev=False):
    path = report_dir(dev) / 'supply-graph.json'
    if not path.exists():
        raise SystemExit('Run dev.ps1 verify-pack for the selected profile first.')
    graph = json.loads(path.read_text(encoding='utf-8'))
    if not graph.get('research') or not all('startupEU' in req for req in graph['requirements'].values()):
        raise SystemExit('The staged report predates the host audit. Rerun dev.ps1 verify-pack.')
    return graph


def constraints(graph, edge, voltage):
    yield from edge['inputs']
    yield from graph.get('stations', {}).get(edge['path'], ())
    req = graph['requirements'].get(edge['path'])
    if not req:
        return
    if req['voltage'] > voltage:
        yield []
        return
    def accepts(tier):
        if tier >= 0 and 8 * 4 ** tier < req['voltage']:
            return False
        if req['machine'] == 'gtceu:fusion_reactor':
            # Sixteen energy ports on a complete ring, from FusionReactorMachine.calculateEnergyStorageFactor.
            return tier >= 6 and 160_000_000 << (tier - 6) >= req['startupEU']
        return True

    hosts = graph['hosts'].get(req['machine'], {})
    if req['voltage'] > 0:
        hosts = graph.get('poweredHosts', {}).get(req['machine'], hosts)
    yield [host for host, tier in hosts.items() if accepts(tier)]
    if req['machine'] == CORE + 'neutron_irradiation':
        yield [CORE + 'neutron_irradiation_chamber']
    for condition in req['conditions']:
        if not condition.startswith('research/'):
            continue
        yield [condition]
        if edge['path'].startswith(('assembly_line/', 'suprachronal_assembly_line/')):
            yield [CORE + 'data_export_machine', CORE + 'data_center']
            yield [CARRIERS[graph['research'][condition.split('/')[1]]['tier']]]


def resolve(graph, voltage, seeds=(), external=True, research=True, witnesses=None, defer=None):
    """Each input group needs one witness. Only completed edges release new witnesses."""
    waiting = defaultdict(list)
    remaining = {}
    produced = {}
    known = {key: 'environment' for key in graph['environment']}
    known.update(dict.fromkeys(seeds, 'scenario'))

    # Record the actual alternatives that made a job ready, before releasing any of its outputs.
    chosen = {}
    credits = defaultdict(list)

    def add(path, groups, outputs):
        if path in remaining:
            raise ValueError(f'Duplicate path {path}')
        remaining[path] = set()
        produced[path] = outputs
        if witnesses is not None:
            chosen[path] = []
        for index, choices in enumerate(groups):
            if witnesses is not None:
                chosen[path].append(None)
            remaining[path].add(index)
            for key in choices:
                waiting[key].append((path, index))
                if external and not key.startswith((CORE, 'fluid/' + CORE, 'research/')):
                    known.setdefault(key, 'external assumption')

    income = graph.get('income', {})
    thresholds = defaultdict(set)
    balances = Counter()
    for event, source in graph.get('sources', {}).items():
        if source.get('voltage', 0) <= voltage:
            add('source/' + event, source['inputs'], source['outputs'])
    if research:
        for node, gate in graph['research'].items():
            groups = [['research/' + parent] for parent in gate['parents']]
            if income:
                for domain, amount in gate['points'].items():
                    thresholds[domain].add(amount)
                    groups.append([f'points/{domain}/{amount}'])
                if gate['work']:
                    groups.append(['source/computation'] + (['discovery/' + node] if not gate['scannedWork'] else []))
            elif gate['work']:
                # The core-only check assumes external point income and computing infrastructure.
                groups.append([CORE + 'data_center'] + (gate['samples'] if not gate['scannedWork'] else []))
            add('unlock/' + node, groups, ['research/' + node])
    for edge in graph['recipes']:
        add(edge['path'], constraints(graph, edge, voltage), edge['outputs'])

    ready = deque(known)
    delayed = {}
    completed = set()

    def release(key, path):
        if key not in known:
            known[key] = path
            ready.append(key)

    def finish(path):
        if witnesses is not None:
            witnesses[path] = chosen.pop(path)
        completed.add(path)
        for key in produced[path]:
            if defer and key in defer.get(path, ()) and key not in known:
                delayed.setdefault(key, path)
            else:
                release(key, path)
        if path in graph.get('activities', ()):
            release('activity/' + path, path)
        if not income:
            return
        # One credit per material group. A repeatable award can reach any finite threshold once
        # its first full crystal is affordable. The threshold itself is team progress, never spent.
        for domain, amount in income.get(path, {}).items():
            if witnesses is not None:
                release('award/' + path, path)
                if amount is None:
                    credits[domain].clear()
                credits[domain].append(path)
            balances[domain] += amount if amount is not None else max(thresholds[domain], default=0)
            for cost in sorted(thresholds[domain]):
                if cost <= balances[domain]:
                    key = f'points/{domain}/{cost}'
                    if witnesses is not None:
                        # An award may have no physical outputs. Replay its inputs before the
                        # threshold. A repeatable source alone suffices for a finite threshold.
                        witnesses[key] = ['award/' + award for award in credits[domain]]
                    release(key, key if witnesses is not None else path)
                    thresholds[domain].remove(cost)

    for path, pending in remaining.items():
        if not pending:
            finish(path)
    while ready or delayed:
        if not ready:
            # Exhaust reliable routes before allowing another layer of random byproducts.
            for key, path in delayed.items():
                release(key, path)
            delayed.clear()
            continue
        key = ready.popleft()
        for path, index in waiting.pop(key, ()):
            if index not in remaining[path]:
                continue
            if witnesses is not None:
                chosen[path][index] = key
            remaining[path].remove(index)
            if not remaining[path]:
                finish(path)
    return known, completed


def without_machines(graph, excluded):
    """Omit recipes using unavailable machine types, even when their voltage is low."""
    return dict(graph, recipes=[edge for edge in graph['recipes']
                                if graph['requirements'].get(edge['path'], {}).get('machine') not in excluded])


def quantities(graph, edge, expected):
    path = edge['path']
    req = graph['requirements'].get(path)
    yields = Counter()
    if req:
        for out in req['outputs']:
            if len(out['choices']) != 1 or out['maxChance'] <= 0:
                continue
            key = out['choices'][0]
            if out['chance'] >= out['maxChance']:
                yields[key] += out['quantity']
            elif expected and out['chance'] > 0:
                yields[key] += Fraction(out['quantity'] * out['chance'], out['maxChance'])
        inputs = req['inputs']
    else:
        if path in graph.get('coproducts', {}):
            yields.update(graph['coproducts'][path])
        elif len(edge['outputs']) == 1:
            yields[edge['outputs'][0]] = graph.get('craftingYields', {}).get(path, 0)
        tools = graph.get('tools', {}).get(path, ())
        amounts = graph.get('quantities', {}).get(path)
        inputs = [dict(choices=group, quantity=amounts[index] if amounts else 1, chance=int(index not in tools))
                  for index, group in enumerate(edge['inputs'])]
    return yields, inputs


def bill(graph, known, targets, expected=False):
    """Expand only first-production witnesses. Keep reusable stock apart from consumed inputs."""
    if any(n < 1 for n in targets.values()):
        raise ValueError('Quantities must be positive')
    missing = set(targets) - known.keys()
    if missing:
        raise ValueError(f'No route for {sorted(missing)}')
    edges = {edge['path']: edge for edge in graph['recipes']}
    order = {key: i for i, key in enumerate(known)}
    # resolve releases every new product of a job together. Reverse the jobs, not the items,
    # so two demands for co-products of a single operation never pay twice.
    products = defaultdict(list)
    for key, path in known.items():
        products[path].append(key)
    needs, reusable = Counter(targets), Counter()
    leaves, gaps, batches, stochastic = {}, {}, {}, {}
    energy = ticks = startup = fuel_ticks = assembler_ae = 0
    for path, keys in reversed(products.items()):
        demand = {key: needs[key] + reusable[key] for key in keys if needs[key] + reusable[key]}
        if not demand:
            continue
        if path not in edges:
            for key, count in demand.items():
                leaves[key] = dict(quantity=count, reserved=reusable[key], source=path)
            continue
        edge = edges[path]
        req = graph['requirements'].get(path)
        yields, inputs = quantities(graph, edge, expected)
        if expected and req:
            for out in req['outputs']:
                if len(out['choices']) == 1 and out['choices'][0] in demand and 0 < out['chance'] < out['maxChance']:
                    stochastic[out['choices'][0]] = path
        for key in demand:
            if yields[key] <= 0:
                gaps[key] = dict(quantity=demand[key], path=path, reason='unverified or random yield')
        runs = max((ceil(Fraction(count, yields[k])) for k, count in demand.items() if yields[k] > 0), default=0)
        if not runs:
            continue
        batches[path] = runs
        fuel_ticks += runs * graph.get('furnaceTicks', {}).get(path, 0)
        assembler_ae += runs * graph.get('assemblerEnergy', {}).get(path, 0)
        if req:
            ticks += runs * req['duration']
            energy += runs * req['duration'] * req['voltage'] * req['amperage']
            startup = max(startup, req['startupEU'])
        held = Counter()
        for entry in inputs:
            # Only use alternatives available before this operation. In particular a recycling
            # shortcut discovered later cannot provide its own first ingredient.
            choices = [k for k in entry['choices'] if k in order and order[k] < order[keys[0]]]
            if not choices:
                raise ValueError(f'Missing earlier input for {path}: {entry["choices"]}')
            # Prefer common materials over exotic interchangeable variants, e.g. vanilla
            # chests and bronze hand tools on the primitive blast furnace and kiln routes.
            key = min(choices, key=lambda k: (not k.startswith('minecraft:'),
                                              not k.startswith('gtceu:bronze_'), order[k], k))
            if entry['chance'] == 0 or (not req and key in graph.get('handTools', ())):
                held[key] += entry['quantity']
            else:
                needs[key] += runs * entry['quantity']
        reusable |= held
    return dict(targets=targets, batches=batches, materials=leaves, unverified=gaps, stochastic=stochastic,
                baseEU=energy, baseTicks=ticks, peakStartupEU=startup, furnaceTicks=fuel_ticks,
                crystalAssemblerAE=assembler_ae)


def check_milestones(graph):
    # These are nominal recipe voltage limits. A pair of LV inputs can supply a 120 EU/t blast furnace.
    stages = {
        'ULV': ['primitive_blast_furnace_hatch', 'brick_kiln', 'ulv_electric_motor', 'ulv_electric_pump',
                'ulv_robot_arm', 'ulv_electric_piston', 'ulv_conveyor_module', 'ulv_fluid_regulator'],
        'MV': ['precision_steam_mechanism'],
        'HV': ['planet_data_chip', 'planet_scan_satellite', 'rocket_drive_1', 'data_export_machine'],
        'LuV': ['data_center'],
    }
    for tier, targets in stages.items():
        stage = without_machines(graph, {'gtceu:alloy_blast_smelter'}) if tier == 'MV' else graph
        known, _ = resolve(stage, 8 * 4 ** TIERS.index(tier))
        missing = [target for target in targets if CORE + target not in known]
        if missing:
            raise ValueError(f'No route at {tier} recipe voltage for {missing}')
        costs = bill(stage, known, {CORE + item: 1 for item in targets})
        if tier == 'MV' and not any('electric_blast_furnace/blast_dark_steel' in p for p in costs['batches']):
            raise ValueError('Recheck the early Dark Steel route without an alloy blast smelter')
        if costs['unverified']:
            raise ValueError(f"Missing {tier} quantities: {costs['unverified']}")
        print(tier, ' '.join(targets), costs['baseEU'], 'base EU', costs['baseTicks'], 'machine ticks')
    magic = [CORE + 'unstable_gaia_soul', 'fluid/' + CORE + 'the_water_from_the_well_of_wisdom',
             CORE + 'laureril_ingot']
    known, completed = resolve(graph, 2 ** 63 - 1, magic)
    assemblies = [edge['path'] for edge in graph['recipes']
                  if edge['path'].startswith(('assembly_line/', 'suprachronal_assembly_line/'))]
    blocked = sorted(set(assemblies) - completed)
    if blocked:
        raise ValueError(f'{len(blocked)} blocked assembly recipes with magic inputs, including {blocked[:5]}')
    for item in ['uhv_fusion_reactor', 'uev_fusion_reactor', 'stellar_forge', 'eye_of_harmony', 'max_electric_motor']:
        if CORE + item not in known:
            raise ValueError(f'Missing late-game output {item}')
        estimate = bill(graph, known, {CORE + item: 1}, expected=True)
        print(item, estimate['baseEU'], 'nominal EU,', len(estimate['stochastic']), 'random outputs,',
              len(estimate['unverified']), 'unmetered outputs (magic scenario)')
    print(f'Diagnostic only. With three magic inputs, all {len(assemblies)} assemblies have a route.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    parser.add_argument('--exclude-machine', action='append', default=[], help='Exclude a recipe type ID. Repeatable.')
    parser.add_argument('--expected', action='store_true', help='For --bill, use mean output at base chances.')
    parser.add_argument('--bill', type=int, metavar='COUNT', help='Combined recipe bill for COUNT of each target, in JSON.')
    parser.add_argument('--check', action='store_true', help='Check the milestone and magic-isolation scenarios.')
    parser.add_argument('--tier', choices=TIERS, help='Optional nominal voltage ceiling. Multiblocks may exceed MAX.')
    parser.add_argument('--gaia', action='store_true', help='Diagnostic only. Supply one deferred magic input.')
    parser.add_argument('--magic', action='store_true', help='Diagnostic only. Supply Gaia, wisdom water and Laureril.')
    parser.add_argument('targets', nargs='*')
    args = parser.parse_args()
    graph = load(args.stellaris_dev)
    if args.exclude_machine:
        unknown = set(args.exclude_machine) - {req['machine'] for req in graph['requirements'].values()}
        if unknown:
            parser.error(f'Unrecognized machine types: {sorted(unknown)}')
        graph = without_machines(graph, set(args.exclude_machine))
    seeds = [CORE + 'unstable_gaia_soul'] if args.gaia or args.magic else []
    if args.magic:
        seeds += ['fluid/' + CORE + 'the_water_from_the_well_of_wisdom', CORE + 'laureril_ingot']
    voltage = 8 * 4 ** TIERS.index(args.tier) if args.tier else 2 ** 63 - 1
    known, completed = resolve(graph, voltage, seeds)
    if args.expected and args.bill is None:
        parser.error('--expected requires --bill')
    if args.bill is not None:
        if not args.targets or args.bill <= 0:
            parser.error('--bill requires a positive count and targets')
        targets = Counter()
        for name in args.targets:
            key = name if ':' in name else ('fluid/' + CORE + name[6:] if name.startswith('fluid/') else CORE + name)
            targets[key] += args.bill
        try:
            result = bill(graph, known, targets, expected=args.expected)
        except ValueError as exc:
            parser.error(str(exc))
        result['excludedMachines'] = args.exclude_machine
        result['voltageTier'] = args.tier
        result['diagnosticGrants'] = seeds
        result['assumptions'] = ('First route, external supplies, installed infrastructure and research. '
                                 'No incidental byproduct credit, overclocking or returned containers. '
                                 'Unmetered controllers stop expansion. ' +
                                 ('Random output uses mean yield per batch, with no guarantee.' if args.expected
                                  else 'Only guaranteed yields are counted.'))
        print(json.dumps(result, indent=2, sort_keys=True))
        return
    ceiling = args.tier or 'No'
    print(f'{ceiling} voltage cap, {len(seeds)} diagnostic grants. Assumes external ingredients and machines, '
          'research points, adequate installed power and valid environments.')
    blocked = [edge for edge in graph['recipes'] if edge['path'] not in completed and
               edge['path'].startswith(('assembly_line/', 'suprachronal_assembly_line/'))]
    print(f'{len(blocked)} blocked assemblies. {sum(k.startswith("research/") for k in known)} reachable research nodes.')
    if args.check:
        check_milestones(graph)
    for name in args.targets:
        key = name if ':' in name or name.startswith('research/') else (
            'fluid/' + CORE + name[6:] if name.startswith('fluid/') else CORE + name)
        print(name, known.get(key, 'unresolved'))
        for edge in graph['recipes']:
            if key not in edge['outputs'] or key in known and known[key] != edge['path']:
                continue
            req = graph['requirements'].get(edge['path'])
            if req:
                print(' ', edge['path'], req['machine'], f"{req['voltage']} V x {req['amperage']} A x {req['duration']} ticks")
                hosts = graph['hosts'].get(req['machine'], {})
                if req['startupEU']:
                    print('   startup', req['startupEU'], 'EU')
                print('   registered hosts', ', '.join(hosts))
                for entry in req['inputs']:
                    if not entry['choices']:
                        print('   empty ingredient')
                        continue
                    choice = next((k for k in entry['choices'] if k in known), entry['choices'][0])
                    unit = 'mB' if choice.startswith('fluid/') else 'items'
                    print('  ', entry['quantity'], unit, choice,
                          '(reusable)' if not entry['chance'] else '')
            missing = {tuple(choices) for choices in constraints(graph, edge, voltage)
                       if not any(k in known for k in choices)}
            for choices in sorted(missing):
                print('   missing', ' | '.join(choices) or 'voltage or host')


if __name__ == '__main__':
    main()
