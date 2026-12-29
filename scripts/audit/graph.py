# SPDX-License-Identifier: MIT
"""The recipe graph that `dev.ps1 verify-pack` exports from the staged pack, and the ways to follow it."""
import json
from collections import Counter, defaultdict, deque
from fractions import Fraction
from math import ceil

from workspace import staged_run

GT = 'gtceu:'
MC = 'minecraft:'
CORE = 'gtoceum_core:'
TIERS = 'ULV LV MV HV EV IV LuV ZPM UV UHV UEV UIV UXV OpV MAX'.split()
COLORS = ('white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red '
          'black').split()
UNLIMITED = 2 ** 63 - 1
CARRIERS = ['gtceu:data_stick', 'gtceu:data_orb', 'gtceu:data_module'] + [
    CORE + item for item in ('neural_matrix', 'atomic_archives', 'obsidian_matrix',
                            'closed_timelike_curve_guidance_unit', 'microcosm')]


def tier_voltage(tier):
    """The highest voltage of a tier, or no limit without one."""
    return 8 * 4 ** TIERS.index(tier) if tier else UNLIMITED


def group(namespace, names):
    return [namespace + name for name in names.split()]


def exported(name, folder=None):
    path = (folder or staged_run('gameTestServer')) / f'{name}.json'
    if not path.exists():
        raise ValueError(f'Missing {path}. Run dev.ps1 verify-pack in the matching checkout first.')
    return json.loads(path.read_text())


def load(folder=None):
    return exported('supply-graph', folder)


def constraints(graph, edge, voltage):
    """The groups of alternatives that a job needs: its inputs, a host, its research and its data carrier."""
    yield from edge['inputs']
    yield from graph.get('stations', {}).get(edge['path'], ())
    req = graph['requirements'].get(edge['path'])
    if not req:
        return
    if req['voltage'] > voltage:
        yield []
        return
    if rate := req.get('outputEUPerTick'):
        # Limit the installed outlet tier. A high-current dynamo can carry more than one tier's EU/t.
        yield [key for key, tier in graph['cellOutlets'][rate].items() if tier <= voltage]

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
    hosts = graph.get('jobHosts', {}).get(edge['path'], hosts)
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
    participants = graph.get('cellParticipants', {})

    def release(key, path):
        if key not in known:
            known[key] = path
            ready.append(key)

    def finish(path):
        if witnesses is not None:
            witnesses[path] = chosen.pop(path)
        completed.add(path)
        # Count the registered electrode IDs for the first valid joint run only. An isolated
        # electrode has no edge, so it cannot release a product or satisfy a milestone.
        for member in participants.get(path, ()):
            if member not in completed:
                completed.add(member)
                if witnesses is not None:
                    witnesses[member] = witnesses[path]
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


def without_recipes(graph, excluded):
    participants = graph.get('cellParticipants', {})
    return dict(graph, recipes=[edge for edge in graph['recipes'] if edge['path'] not in excluded
                                and not any(key in excluded for key in participants.get(edge['path'], ()))])


def without_sources(graph, *names):
    """Omit activities by name. A name that ends with / stands for all activities below it."""
    def cut(source):
        return any(source.startswith(name) if name.endswith('/') else source == name for name in names)

    return dict(graph, sources={name: event for name, event in graph['sources'].items() if not cut(name)})


def without_research(graph, node):
    """Lock a research node by making it require itself."""
    return dict(graph, research=graph['research'] | {node: dict(graph['research'][node], parents=[node])})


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
        inputs = [dict(choices=choices, quantity=amounts[index] if amounts else 1, chance=int(index not in tools))
                  for index, choices in enumerate(edge['inputs'])]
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
