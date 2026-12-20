# SPDX-License-Identifier: MIT
"""Replay a no-grant factory route through the staged recipe graph."""
import argparse
import json
from collections import Counter, defaultdict
from fractions import Fraction
from math import ceil
from pathlib import Path

from progression import CORE, ROOT, TIERS, constraints, quantities, resolve
from survival import GT, MC, build, milestones, require_keys


COPPER_LINES = {
    'gtceu:shaped/plate_copper': 'gtceu:bender/bend_copper_to_plate',
    'gtceu:shaped/copper_wire_single': 'gtceu:wiremill/mill_copper_wire',
}
STRUCTURES = {
    'LV tooling': {GT + 'lv_bender': 1, GT + 'lv_wiremill': 1, GT + 'programmed_circuit': 2},
    'Bronze': {GT + 'firebricks': 32},
    'MV': {GT + 'heatproof_machine_casing': 12, GT + 'cupronickel_coil_block': 16,
           GT + 'mv_energy_input_hatch': 1, GT + 'mv_input_bus': 1, GT + 'mv_output_bus': 1,
           GT + 'mv_input_hatch': 1, GT + 'mv_muffler_hatch': 1},
}


def route(graph, tier, preflight=False):
    sources = graph['sources']
    if preflight:
        sources = {k: v for k, v in sources.items() if not k.startswith('fly/')}
    if tier == 'steam':
        sources = {k: v for k, v in sources.items() if k != 'turbine'}
        tier = 'LV'
    voltage = 8 * 4 ** TIERS.index(tier) if tier else 2 ** 63 - 1
    witnesses = {}
    known, _ = resolve(dict(graph, sources=sources), voltage, external=False,
                       witnesses=witnesses, defer=graph.get('defer'))
    products = defaultdict(list)
    for key, path in known.items():
        products[path].append(key)
    return known, [(path, products[path], chosen) for path, chosen in witnesses.items() if path in products]


def ingredients(graph, path, inputs, order, before, installed):
    used, held = Counter(), Counter()
    for entry in inputs:
        options = [k for k in entry['choices'] if k in order and
                   (order[k] < before or (entry['chance'] == 0 and installed[k] >= entry['quantity']))]
        if not options:
            raise ValueError(f'{path} has no earlier input for {entry["choices"][:3]}')
        key = min(options, key=lambda k: (not k.startswith(MC), not k.startswith(GT + 'bronze_'), order[k], k))
        tool = not entry['chance'] or (path not in graph['requirements'] and key in graph['handTools'])
        (held if tool else used)[key] += entry['quantity']
    return used, held


class Factory:
    def __init__(self, graph, low_yield=False):
        self.low_yield = low_yield
        self.graph = graph
        self.edges = {edge['path']: edge for edge in graph['recipes']}
        self.stock = Counter()
        self.reserved = Counter()
        self.unlocked = set(graph['environment'])

    def physical(self, key):
        return key in self.graph['items'] or key.startswith('fluid/')

    def stage(self, name, plan, targets):
        graph = self.graph
        known, steps = plan
        require_keys(name, targets, known)
        order = {key: i for i, key in enumerate(known)}
        # Walk first-producer jobs backwards, aggregating all demand before rounding a batch.
        # Milestone items remain available to be consumed in later stages. Installed equipment
        # and tools are separate minima and cannot also pay for consumed inputs.
        need, keep = Counter(), self.reserved | Counter(STRUCTURES.get(name, {}))
        goals = Counter(targets)
        gates = {key for key in goals if not self.physical(key)}
        actions = []
        for path, keys, chosen in reversed(steps):
            demand = {k: need[k] + max(keep[k], goals[k]) - self.stock[k] for k in keys
                      if self.physical(k) and need[k] + max(keep[k], goals[k]) > self.stock[k]}
            unlock = [k for k in keys if k in gates and k not in self.unlocked]
            if not demand and not unlock:
                continue
            used, held, made = Counter(), Counter(), Counter()
            runs = 1
            edge = self.edges.get(path)
            if edge:
                chosen = chosen[len(edge['inputs']):]
            # These two single-output jobs can use machines installed in a previous stage.
            # Check the actual selector, machine and power. No new host can fund itself.
            if path in COPPER_LINES and self.reserved[GT + 'lv_wiremill']:
                path = COPPER_LINES[path]
                replacement = self.edges[path]
                if replacement['outputs'] != keys:
                    raise ValueError(f'Copper line output changed for {path}')
                groups = list(constraints(graph, replacement, 32))
                chosen = []
                edge = replacement
                for group in groups[len(edge['inputs']):]:
                    available = [k for k in group if self.reserved[k] or k in self.unlocked]
                    if not available:
                        raise ValueError(f'{path} needs installed equipment from {group[:3]}')
                    chosen.append(available[0])
            if edge:
                yields, inputs = quantities(graph, edge, expected=True)
                if self.low_yield:
                    guaranteed, _ = quantities(graph, edge, expected=False)
                    for key in yields:
                        yields[key] = (yields[key] + guaranteed[key]) / Fraction(2)
                for key, count in demand.items():
                    if yields[key] <= 0:
                        raise ValueError(f'{name}: unknown yield of {key} in {path}')
                    runs = max(runs, ceil(Fraction(count, yields[key])))
                made.update({k: int(q * runs) for k, q in yields.items() if self.physical(k)})
                used, held = ingredients(graph, path, inputs, order, min(order[k] for k in keys), self.reserved)
                used = Counter({k: q * runs for k, q in used.items()})
            else:
                made.update(demand)
            for key in chosen:
                if self.physical(key):
                    held[key] = max(held[key], 1)
                else:
                    gates.add(key)
            if path == 'source/ancient':
                held[MC + 'diamond_block'] = held[GT + 'steel_block'] = 4
            if path.startswith('source/elevator/'):
                held[CORE + 'nanotube_spool'] = 256
                held[CORE + 'space_elevator_mechanical_casing'] = 18
                held[CORE + 'space_elevator_internal_support'] = 4
            if path.startswith('source/fly/') or path == 'source/earth_orbit':
                level = path.removeprefix('source/fly/') if path.startswith('source/fly/') else 'stellaris:earth_orbit'
                drive = graph['drives'][str(max(1, graph['destinations'][level]))]
                used[drive['fuel']] += 2 * drive['launchCost']
                used['fluid/stellaris:oxygen'] += 1200
                held['stellaris:fluid_cell'] = 2
                for key in used:
                    held.pop(key, None)
            need.update(used)
            keep |= held
            actions.append((path, runs, used, held, made, chosen, unlock))

        # Replay independently in dependency order. Do not borrow output from future operations.
        stock, unlocked = self.stock.copy(), self.unlocked.copy()
        for path, runs, used, held, made, chosen, unlock in reversed(actions):
            missing = (used + held) - stock
            if missing:
                raise ValueError(f'{name}: {path} short {missing.most_common(4)}')
            require_keys(path, (k for k in chosen if not self.physical(k)), unlocked)
            stock.subtract(used)
            stock.update(made)
            unlocked.update(unlock)
        missing = (keep | Counter({k: n for k, n in goals.items() if self.physical(k)})) - stock
        if missing:
            raise ValueError(f'{name}: missing stock {missing.most_common(4)}')
        require_keys(name, gates, unlocked)
        self.stock, self.reserved, self.unlocked = +stock, keep, unlocked
        return actions


def itinerary(graph):
    for name, tier, _, targets in milestones(graph):
        goals = {**targets, **STRUCTURES.get(name, {})}
        if name == 'Bronze':
            goals['source/steam'] = 1
        if name == 'ULV':
            goals['source/running_pump'] = 1
        if name == 'LV':
            goals['source/power'] = 1
            goals['activity/gtceu:assembler/electric_motor_lv_iron'] = 1
        if name == 'MV':
            goals[CORE + 'dark_steel_ingot'] = 1
        if name == 'HV / ME':
            goals['betterp2p:advanced_memory_card'] = 1
        if name == 'ME expansion':
            # Zero gravity for the Quantum Eye makes Earth orbit part of this build.
            yield 'Earth orbit', tier, True, {'visit/stellaris:earth_orbit': 1}
        if name == 'Moon':
            goals.update({CORE + 'satellite_control_center': 1, GT + 'mv_scanner': 1,
                          'visit/stellaris:earth_orbit': 1})
            yield 'Preflight', tier, True, goals
            goals = {'visit/stellaris:moon': 1}
        # These are expedition budgets, not extra story locks. The two profiles differ on Mars.
        drive = {'IV': 4, 'LuV': 5, 'ZPM': 6, 'UV': 7, 'Lift': 8}.get(name)
        if drive:
            for level, destination in graph['destinations'].items():
                if destination == drive or (drive == 4 and 1 < destination < 4):
                    goals['visit/' + level] = 1
        if name == 'LuV':
            goals[GT + 'assembly_line'] = 1
        if name == 'ZPM':
            goals['source/computation'] = goals['source/upload'] = 1
        if name == 'UV':
            goals['source/station'] = 1
        if name == 'Lift':
            goals['elevator/1'] = 1
        if name == 'UXV':
            goals.update({CORE + 'dyson_sphere_launch_silo': 1, CORE + 'dyson_sphere_receiving_station': 1,
                          CORE + 'dyson_swarm_module': 64, 'fluid/' + CORE + 'gelid_cryotheum': 1})
        if name == 'Cosmic':
            goals.update({'visit/' + level: 1 for level in graph['destinations']})
            goals.update({prefix + node: 1 for node in graph['research'] for prefix in ('research/', 'discovery/')})
            goals['elevator/5'] = 1
        yield name, tier, name == 'ME expansion', goals
        if name == 'LV':
            yield 'LV tooling', tier, False, STRUCTURES['LV tooling']
            first = ['ae2:' + item for item in ('inscriber', 'item_storage_cell_1k', 'silicon_press',
                     'logic_processor_press', 'engineering_processor_press', 'calculation_processor_press')]
            yield 'First cell', tier, False, dict.fromkeys([*first, 'source/ae_power'], 1)
        if name == 'UXV':
            yield 'Dyson launch', tier, False, {'activity/dyson_sphere/a': 1, 'source/computation': 1}


def supply_profile(loads, supply):
    """A constant generator serving serial jobs. Recharge between runs is allowed."""
    if supply <= 0:
        raise ValueError('Generation must be a positive EU/t value')
    energy = sum(power * duration * runs for power, duration, runs in loads)
    buffer = max((max(0, power - supply) * duration for power, duration, _ in loads), default=0)
    return dict(euPerTick=supply, generationTicks=(energy + supply - 1) // supply,
                singleRunBufferEU=buffer)


def summarize(factory, actions, start, opened, supply=None):
    graph = factory.graph
    jobs, sources, fluids, lanes, hand = (Counter() for _ in range(5))
    trips, odds, origins, loads = {}, {}, {}, []
    mining = Counter()
    peak_job = None
    energy = ticks = peak = ignition = burn = ae = steam = 0
    for path, batches, used, held, made, gates, unlock in reversed(actions):
        if path not in factory.edges:
            sources.update(made)
            origins.update(dict.fromkeys(made, path))
            if path.startswith(('source/mine/', 'source/silk/', 'source/deep_mining', 'source/surface_mining', 'source/stone')):
                mining.update(made)
            if path.startswith('source/fly/') or path == 'source/earth_orbit':
                trips[path] = dict(used)
            continue
        jobs[path] = batches
        fluids.update({k: n for k, n in used.items() if k.startswith('fluid/')})
        burn += batches * graph['furnaceTicks'].get(path, 0)
        ae += batches * graph['assemblerEnergy'].get(path, 0)
        req = graph['requirements'].get(path)
        if not req:
            if MC + 'crafting_table' in gates or ':shaped/' in path or path.startswith(('shaped/', 'shapeless/')):
                hand[path] = batches
            continue
        for out in req['outputs']:
            if 0 < out['chance'] < out['maxChance']:
                odds[path] = batches
        duration = batches * req['duration']
        power = req['voltage'] * req['amperage']
        if any(key.startswith('steam/') for key in gates):
            steam += 2 * duration * power
            if any(key.startswith('steam/gtceu:lp_steam_') for key in gates):
                duration *= 2
        else:
            energy += duration * power
            if power > peak:
                peak, peak_job = power, path
            loads.append((power, req['duration'], batches))
        ignition = max(ignition, req['startupEU'])
        lanes[req['machine']] += duration
        ticks += duration
    new = factory.unlocked - opened
    # A fully heated LP solid boiler makes 60 mB every ten ticks. A 32 EU/t LV
    # turbine consumes 640 mB in ten ticks. Ignore startup, idle losses and overclocks.
    direct = steam + sources['fluid/gtceu:steam']
    lp = dict(directSteamMb=direct, boilerTicks=10 * ((direct + 59) // 60),
              waterMb=(direct + 59) // 60, boilersPerTurbine=(640 + 59) // 60)
    work = {k[9:]: graph['research'][k[9:]]['work'] for k in new if k.startswith('research/')}
    return dict(batches=jobs, sources=sources, origins=origins, mining=mining,
                fluidInputs=fluids, craftGrid=hand, chanceJobs=odds, peakJob=peak_job,
                unscannedWork=work, lpReference=lp, power=supply_profile(loads, supply or max(32, peak)),
                machineTicks=lanes, ticks=ticks, eu=energy, peakEUt=peak, ignitionEU=ignition,
                furnaceTicks=burn, ae=ae, steam=steam, trips=trips,
                research=sorted(k[9:] for k in new if k.startswith('research/')),
                scans=sorted(k[10:] for k in new if k.startswith('discovery/')),
                consumedStock=start - factory.stock, carried=factory.stock, reserved=factory.reserved)


def simulate(graph, supply=None):
    # Keep the graph unchanged for the independent reachability audit.
    graph = dict(graph, activities=graph['activities'] | {'gtceu:assembler/electric_motor_lv_iron', 'dyson_sphere/a'})
    graph['defer'] = {}
    for path, req in graph['requirements'].items():
        chance = {key for out in req['outputs'] if out['chance'] < out['maxChance'] for key in out['choices']}
        certain = {key for out in req['outputs'] if out['chance'] >= out['maxChance'] for key in out['choices']}
        if chance - certain:
            graph['defer'][path] = chance - certain
    normal = Factory(graph)
    low = Factory(graph, low_yield=True)
    rows, previous = [], None
    reachable = set()
    for name, tier, preflight, goals in itinerary(graph):
        mode = tier, preflight
        if previous != mode:
            plan = route(graph, tier, preflight)
            previous = mode
        if tier == 'steam' and 'source/power' in plan[0]:
            raise ValueError('Steam route leaked grid power')
        if preflight and any('visit/' + level in plan[0] for level, n in graph['destinations'].items() if n):
            raise ValueError('Preflight used planetary access')
        if name == 'LV tooling':
            manual = Factory(graph)
            manual.stock, manual.reserved, manual.unlocked = normal.stock, normal.reserved, normal.unlocked
        start, opened = normal.stock, normal.unlocked
        if name == 'Moon' and 'visit/stellaris:moon' in opened:
            raise ValueError('Moon reached before launch')
        if name == 'Lift' and 'elevator/1' in opened:
            raise ValueError('Used elevator before construction')
        actions = normal.stage(name, plan, goals)
        # One nominal amp at this ceiling unless a user supplies a different generation budget.
        rated = 8 * 4 ** TIERS.index('LV' if tier == 'steam' else tier or 'MAX')
        row = summarize(normal, actions, start, opened, supply or rated)
        adverse = summarize(low, low.stage(name, plan, goals), Counter(), set())
        row['halfYieldEU'] = adverse['eu']
        row['halfYieldTicks'] = adverse['ticks']
        row.update(name=name, tier=tier, targets=goals)
        if name == 'First cell':
            original, active = manual.stock, manual.unlocked
            hand = summarize(manual, manual.stage(name, plan, goals), original, active)
            row['copperComparison'] = {}
            for key, count in [('minecraft:raw_copper', lambda r: r['sources']['minecraft:raw_copper']),
                               ('craftGrid', lambda r: sum(r['craftGrid'].values()))]:
                row['copperComparison'][key] = dict(manual=count(hand), withTooling=count(rows[-1]) + count(row))
            del manual
        if name == 'Dyson launch' and (row['consumedStock'][CORE + 'dyson_swarm_module'] != 64
                                       or row['batches'] != {'dyson_sphere/a': 1}):
            raise ValueError('First Dyson launch must spend 64 stored modules in one operation')
        if name == 'Moon' and (row['batches'] or row['sources']):
            raise ValueError('Moon trip used materials beyond the preflight stock')
        row['newRoutes'] = sorted(k for k in plan[0] if k not in reachable and
                                  (k in graph['items'] or k.startswith(('visit/', 'research/', 'elevator/'))))
        reachable.update(plan[0])
        rows.append(row)
        print(f"{name:14} {row['eu']:22} EU {row['ticks']:18} ticks {len(actions):5} steps", flush=True)
    require_keys('All research and scans', [prefix + node for prefix in ('research/', 'discovery/')
                                            for node in graph['research']], normal.unlocked)
    require_keys('All destinations', ['visit/' + key for key in graph['destinations']], normal.unlocked)
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    parser.add_argument('--output', type=Path, help='Write the full stage ledger as JSON')
    parser.add_argument('--eu-per-tick', type=int, help='Constant supply to compare against each stage peak')
    args = parser.parse_args()
    if args.eu_per_tick is not None and args.eu_per_tick <= 0:
        parser.error('Supply must be positive')
    graph = build(args.stellaris_dev)
    rows = simulate(graph, args.eu_per_tick)
    default = 'factory-dev.json' if args.stellaris_dev else 'factory.json'
    output = args.output or ROOT / 'local/dev' / default
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(rows, indent=2) + '\n', encoding='utf8')
    print(f'Passed {len(rows)} checkpoints, {len(graph["research"])} research nodes and '
          f'{len(graph["destinations"])} destinations. Ledger saved to {output}')


if __name__ == '__main__':
    main()
