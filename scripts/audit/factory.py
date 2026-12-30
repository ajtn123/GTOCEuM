# SPDX-License-Identifier: MIT
"""Replays one factory through the milestones of the survival graph and accounts for every batch and leftover."""
import json
from collections import Counter, defaultdict
from fractions import Fraction
from math import ceil
from pathlib import Path

from audit.activities import build, reactor_ports
from audit.graph import CORE, GT, MC, constraints, quantities, resolve, tier_voltage, without_recipes, without_sources
from audit.survival import milestones, require_keys
from port import mbs
from workspace import LOGS, ROOT

COPPER_LINES = {
    'gtceu:shaped/plate_copper': 'gtceu:bender/bend_copper_to_plate',
    'gtceu:shaped/copper_wire_single': 'gtceu:wiremill/mill_copper_wire',
}
STRUCTURES = {
    'LV tooling': {GT + 'lv_bender': 1, GT + 'lv_wiremill': 1, GT + 'programmed_circuit': 2},
    'Bronze': {GT + 'firebricks': 32},
    'MV': {GT + 'electric_blast_furnace': 1, GT + 'heatproof_machine_casing': 10, GT + 'cupronickel_coil_block': 16,
           GT + 'mv_energy_input_hatch': 1, GT + 'mv_input_bus': 1, GT + 'mv_output_bus': 1,
           GT + 'mv_input_hatch': 1, GT + 'mv_output_hatch': 1, GT + 'mv_muffler_hatch': 1, GT + 'maintenance_hatch': 1},
}

PLANT = CORE + 'chemical_plant'
PLANT_ASSEMBLY = 'assembly_line/chemical_plant'
PIPE_ASSEMBLY = 'assembler/high_pressure_pipe_casing'
PLANT_RESEARCH = 'research/chemical_plant_environment_control'
PRESSURE_PIPE = 'gregtech_chemistry:high_pressure_pipe_casing'
NITROGEN = 'fluid/gregtech_chemistry:high_pressure_nitrogen'
SILICA = 'large_chemical_reactor/silicasol'
DIMER = GT + 'large_chemical_reactor/dinitrogen_tetroxide_from_dioxide'


def reactor_shell(lined):
    """A 3x3x3 vessel with enough fluid hatches for a single job at its rated tier."""
    parts = Counter(reactor_ports(lined))
    walls = 24 - parts.total()  # Controller, central pipe and one touching coil have fixed positions.
    if walls < 10:
        raise ValueError('Too many ports for the large reactor')
    parts[GT + 'large_chemical_reactor'] = parts[GT + 'cupronickel_coil_block'] = 1
    parts[GT + ('ptfe_pipe_casing' if lined else 'steel_pipe_casing')] = 1
    parts[GT + ('inert_machine_casing' if lined else 'solid_machine_casing')] = walls
    return parts


def reactor_fluids(graph, lined):
    """Fit one rated charge, reserving a distinct 1x tank for each feed and each product."""
    parts = reactor_ports(lined)
    capacity = {}
    for side in ('input', 'output'):
        # FluidHatchPartMachine.getTankCapacity scales its 8-bucket base by 2**tier.
        capacity[side + 's'] = [8000 << tier for tier, name in ((3, 'hv'), (2, 'mv'))
                                for _ in range(parts.get(f'{GT}{name}_{side}_hatch', 0))]
    host = 'reactor/lined' if lined else 'reactor/steel'
    limit = tier_voltage('HV' if lined else 'MV')
    checked = 0
    for path, hosts in graph.get('jobHosts', {}).items():
        job = graph['requirements'][path]
        if host not in hosts or job['voltage'] > limit:
            continue
        for side, tanks in capacity.items():
            amounts = sorted((slot['quantity'] for slot in job[side] if slot['choices'][0].startswith('fluid/')),
                             reverse=True)
            if len(amounts) > len(tanks) or any(need > tank for need, tank in zip(amounts, tanks)):
                raise ValueError(f'{host} cannot fit {path} {side}: {amounts} mB in {tanks}')
        checked += 1
    return dict(tanks=capacity, checked=checked)


def build_reactor(factory, plan, lined):
    """Reserve a second coil and ports alongside the blast furnace. Return old hardware only after the swap."""
    shell = reactor_shell(lined)
    previous = reactor_shell(False) if lined else Counter()
    blast = Counter(STRUCTURES['MV'])
    if lined and (blast + previous) - factory.reserved:
        raise ValueError('Missing steel reactor or blast furnace before relining')
    parts = blast + shell
    name = 'reactor/lined' if lined else 'reactor/steel'
    targets = {**parts, name: 1, 'power/3' if lined else 'power/2': 1}
    before, opened = factory.stock, factory.unlocked
    actions = factory.stage(name, plan, targets)
    returned = previous - shell
    factory.reserved = (factory.reserved | parts) - returned
    cost = summarize(factory, actions, before, opened)
    return actions, dict(parts=shell, installed=shell - previous, returned=returned, eu=cost['eu'], ticks=cost['ticks'],
                         fluids=reactor_fluids(factory.graph, lined))


def plant_shell():
    """FactoryLines.pressure uses the former access link socket for a dedicated cyan MV inlet."""
    layout = mbs.read(ROOT / 'core/src/main/resources/gtoceum_core/pattern/chemical_plant.mbs')
    cells = Counter(symbol for aisle in layout.aisles for row in aisle for symbol in row if symbol != ' ')
    ports = Counter(GT + part for part in ('iv_input_bus', 'iv_output_bus', 'iv_input_hatch', 'iv_output_hatch_4x',
                                           'iv_energy_input_hatch', 'auto_maintenance_hatch', 'mv_input_hatch'))
    inert = cells['b'] - ports.total()
    if set(cells) != set('abcd') or cells['a'] != 1 or inert < 60 or cells['d'] < 2:
        raise ValueError(f'Invalid Chemical Plant layout {cells}')
    return ports + Counter({PLANT: 1, GT + 'inert_machine_casing': inert,
                            GT + 'cupronickel_coil_block': cells['c'], GT + 'ptfe_pipe_casing': cells['d']})


def route(graph, tier, preflight=False):
    if preflight:
        graph = without_sources(graph, 'fly/')
    if tier == 'steam':
        graph = without_sources(graph, 'turbine')
        tier = 'LV'
    witnesses = {}
    known, _ = resolve(graph, tier_voltage(tier), external=False, witnesses=witnesses, defer=graph.get('defer'))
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


def plant_charges(graph, plan):
    """Quote two separate first runs on the installed IV inlet and energy hatch, without claiming their outputs."""
    order = {key: i for i, key in enumerate(plan[0])}
    charges = {}
    require_keys('Chemical Plant charges', (SILICA, DIMER), graph['requirements'])
    for path, parallels in ((SILICA, 1), (DIMER, 4)):
        req = graph['requirements'][path]
        power = req['voltage'] * req['amperage']
        if PLANT not in graph['hosts'].get(req['machine'], {}) or power * parallels > tier_voltage('IV'):
            raise ValueError(f'Chemical Plant cannot run {path} on one IV amp')
        feed, tools = ingredients(graph, path, req['inputs'], order, len(order), Counter())
        charges[path] = dict(feed=feed, tools=tools, ticks=req['duration'], euPerTick=power)
    charges[DIMER].update(kelvin=293, kPa=600, circuit=2)
    return charges


def build_plant(factory, plan):
    """Use the LuV production plan for the basic plant and then each inner pipe replacement."""
    graph = factory.graph
    controller = graph['requirements'].get(PLANT_ASSEMBLY)
    if plan[0].get(PLANT) != PLANT_ASSEMBLY or not controller or PLANT_RESEARCH not in controller['conditions']:
        raise ValueError('Chemical Plant needs the researched Assembly Line controller')
    if plan[0].get(PRESSURE_PIPE) != PIPE_ASSEMBLY:
        raise ValueError('Chemical Plant upgrades need the High-Pressure Pipe Casing assembler job')
    shell = plant_shell()
    charges = plant_charges(graph, plan)
    tools = charges[SILICA]['tools'] | charges[DIMER]['tools'] | Counter({GT + 'cyan_dye_spray_can': 1})
    actions, steps = [], []
    previous = Counter()
    for lanes, label in enumerate(('AB', 'C', 'D'), start=2):
        # ChamberPressure.required gives the first parallel of each *job* a free regulator.
        # One chamber uses all lanes here. Separate one-charge jobs need no service gas.
        reservoir = 2 * (charges[DIMER]['kPa'] - 100) * (lanes - 1)
        if lanes > 2:
            shell[GT + 'ptfe_pipe_casing'] -= 1
            shell[PRESSURE_PIPE] += 1
        installed = shell + tools + Counter({NITROGEN: reservoir})
        added, returned = installed - previous, previous - installed
        # A part in an earlier machine cannot serve twice. In particular, the blast furnace
        # still needs its own 16 coils and MV inlet. Released PTFE pipes remain in inventory.
        reserve = Counter({k: factory.reserved[k] + count for k, count in added.items()})
        feed = charges[SILICA]['feed'].copy()
        for key, count in charges[DIMER]['feed'].items():
            feed[key] += count * lanes
        goals = reserve | Counter({k: factory.reserved[k] + count for k, count in feed.items()})
        goals[PLANT_RESEARCH] = goals['power/5'] = 1
        before, opened = factory.stock, factory.unlocked
        jobs = factory.stage('Chemical Plant ' + label, plan, goals)
        factory.reserved = (factory.reserved | reserve) - returned
        if lanes == 2:
            available = factory.unlocked.union(factory.reserved)
            for path in charges:
                edge = factory.edges[path]
                groups = list(constraints(graph, edge, tier_voltage('IV')))
                for group in groups[len(edge['inputs']):]:
                    if available.isdisjoint(group):
                        raise ValueError(f'Chemical Plant lacks a prerequisite of {path}: {group[:3]}')
        cost = summarize(factory, jobs, before, opened)
        crafts = {path: dict(batches=n, inputs=paid, held=held) for path, n, paid, held, *_ in jobs
                  if path in (PLANT_ASSEMBLY, PIPE_ASSEMBLY)}
        steps.append(dict(stage=label, chambers=lanes, parts=shell.copy(), returned=returned,
                          pressureParallels=lanes, pressureEUt=lanes * charges[DIMER]['euPerTick'],
                          reservoirMb=reservoir, firstFeed=feed, crafts=crafts, eu=cost['eu'], ticks=cost['ticks'],
                          nitrogenSpentMb=cost['fluidInputs'][NITROGEN]))
        actions[:0] = jobs
        previous = installed
    return actions, dict(steps=steps, firstRuns=charges, tools=tools)


class Factory:
    def __init__(self, graph, low_yield=False, *, manual_copper=False):
        self.low_yield = low_yield
        self.manual_copper = manual_copper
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
            if COPPER_LINES.get(path) in self.edges and not self.manual_copper and self.reserved[GT + 'lv_wiremill']:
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
            if path.startswith('source/power/opv/'):
                # The tier boost requires two installed hatches even if both inputs chose the same model.
                held |= Counter(chosen)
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
                used['fluid/gtceu:oxygen'] += 1200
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
        # These are expedition budgets, not extra story locks.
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
                          CORE + 'dyson_swarm_module': 64, 'fluid/gregtech_chemistry:gelid_cryotheum': 1})
        if name == 'Cosmic':
            goals.update({'visit/' + level: 1 for level in graph['destinations']})
            goals.update({prefix + node: 1 for node in graph['research'] for prefix in ('research/', 'discovery/')})
            goals['elevator/5'] = 1
        yield name, tier, name == 'ME expansion', goals
        if name == 'LV':
            yield 'LV tooling', tier, False, STRUCTURES['LV tooling']
        if name == 'MV':
            # The engraver takes 30 EU/t, but its silicon plate needs the 120 EU/t hot-ingot bath.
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
    jobs, sources, fluids, lanes, hand, odds = (Counter() for _ in range(6))
    trips, origins, loads = {}, {}, []
    mining = Counter()
    peak_job = None
    energy = ticks = peak = ignition = burn = ae = steam = 0
    for path, batches, used, held, made, gates, unlock in reversed(actions):
        if path not in factory.edges:
            sources.update(made)
            origins.update(dict.fromkeys(made, path))
            if path.startswith(('source/mine/', 'source/silk/', 'source/deep_mining', 'source/surface_mining',
                                'source/stone')):
                mining.update(made)
            if path.startswith('source/fly/') or path == 'source/earth_orbit':
                trips[path] = dict(used)
            continue
        jobs[path] += batches
        fluids.update({k: n for k, n in used.items() if k.startswith('fluid/')})
        burn += batches * graph['furnaceTicks'].get(path, 0)
        ae += batches * graph['assemblerEnergy'].get(path, 0)
        req = graph['requirements'].get(path)
        if not req:
            if MC + 'crafting_table' in gates or ':shaped/' in path or path.startswith(('shaped/', 'shapeless/')):
                hand[path] += batches
            continue
        if any(0 < out['chance'] < out['maxChance'] for out in req['outputs']):
            odds[path] += batches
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


def checkpoint(factory, name, plan, goals, supply=None):
    start, opened = factory.stock, factory.unlocked
    actions, reactor = [], None
    if name == 'MV':
        # Price the furnace first so the reactor subtotal cannot include the furnace's own ports or coils.
        actions = factory.stage('MV', plan, STRUCTURES['MV'])
    if name in ('MV', 'HV / ME'):
        install, reactor = build_reactor(factory, plan, name == 'HV / ME')
        actions[:0] = install
    if name == 'LuV':
        actions, plant = build_plant(factory, plan)
        feed = plant['steps'][-1]['firstFeed']
        goals = Counter(goals) | Counter({k: factory.reserved[k] + count for k, count in feed.items()})
    # The replay log is stored in reverse order. Price the commissioned plant once
    # within LuV, retaining its installed parts while building the rest of that stage.
    actions[:0] = factory.stage(name, plan, goals)
    row = summarize(factory, actions, start, opened, supply)
    if reactor is not None:
        row['largeReactor'] = reactor
    if name == 'LuV':
        row['chemicalPlant'] = plant
    return row, len(actions)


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
    manual = None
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
            # Compare the same workshop and cell from the same stock. Only the mechanized
            # branch buys the optional copper tooling. Both branches pay for the MV furnace.
            manual = Factory(graph, manual_copper=True)
            manual.stock, manual.reserved, manual.unlocked = normal.stock, normal.reserved, normal.unlocked
            by_hand, with_tooling = [], []
        opened = normal.unlocked
        if name == 'Moon' and 'visit/stellaris:moon' in opened:
            raise ValueError('Moon reached before launch')
        if name == 'Lift' and 'elevator/1' in opened:
            raise ValueError('Used elevator before construction')
        # One nominal amp at this ceiling unless a user supplies a different generation budget.
        rated = tier_voltage('LV' if tier == 'steam' else tier or 'MAX')
        row, step_count = checkpoint(normal, name, plan, goals, supply or rated)
        adverse, _ = checkpoint(low, name, plan, goals)
        row['halfYieldEU'] = adverse['eu']
        row['halfYieldTicks'] = adverse['ticks']
        row.update(name=name, tier=tier, targets=goals)
        if manual is not None:
            with_tooling.append(row)
            if name != 'LV tooling':
                by_hand.append(checkpoint(manual, name, plan, goals)[0])
        if name == 'First cell':
            row['copperComparison'] = {}
            for key, count in [('minecraft:raw_copper', lambda r: r['sources']['minecraft:raw_copper']),
                               ('craftGrid', lambda r: sum(r['craftGrid'].values()))]:
                row['copperComparison'][key] = dict(manual=sum(map(count, by_hand)),
                                                    withTooling=sum(map(count, with_tooling)))
            manual = None
        if name == 'Dyson launch' and (row['consumedStock'][CORE + 'dyson_swarm_module'] != 64
                                       or row['batches'] != {'dyson_sphere/a': 1}):
            raise ValueError('First Dyson launch must spend 64 stored modules in one operation')
        if name == 'Moon' and (row['batches'] or row['sources']):
            raise ValueError('Moon trip used materials beyond the preflight stock')
        row['newRoutes'] = sorted(k for k in plan[0] if k not in reachable and
                                  (k in graph['items'] or k.startswith(('visit/', 'research/', 'elevator/'))))
        reachable.update(plan[0])
        rows.append(row)
        print(f"{name:14} {row['eu']:22} EU {row['ticks']:18} ticks {step_count:5} steps", flush=True)
    require_keys('All research and scans', [prefix + node for prefix in ('research/', 'discovery/')
                                            for node in graph['research']], normal.unlocked)
    require_keys('All destinations', ['visit/' + key for key in graph['destinations']], normal.unlocked)
    return rows


def alternative(graph, excluded):
    """Remove whole production routes before choosing any suppliers, including pairs that need a removed half."""
    paths = {edge['path'] for edge in graph['recipes']}
    members = {member for pair in graph.get('cellParticipants', {}).values() for member in pair}
    require_keys('Recipe exclusions', excluded, paths | members)
    result = without_recipes(graph, excluded)
    # The Plant quotes two real jobs independently of the first-producer graph. A removed
    # recipe cannot be quoted there or counted as fitting the commissioned reactor's tanks.
    removed = paths.difference(edge['path'] for edge in result['recipes']) | set(excluded)
    for field in ('requirements', 'jobHosts'):
        if field in graph:
            result[field] = {k: v for k, v in graph[field].items() if k not in removed}
    return result


def audit_factory(output=None, supply=None, excluded=()):
    graph = build()
    if excluded:
        graph = alternative(graph, set(excluded))
    if output is None:
        output = LOGS / ('factory-alternative.json' if excluded else 'factory.json')
    rows = simulate(graph, supply)
    if excluded:
        rows[0]['excludedRecipes'] = sorted(set(excluded))
    output = Path(output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(rows, indent=2) + '\n')
    print(f'Passed {len(rows)} checkpoints, {len(graph["research"])} research nodes and '
          f'{len(graph["destinations"])} destinations. Ledger saved to {output}')
