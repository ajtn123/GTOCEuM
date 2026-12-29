# SPDX-License-Identifier: MIT
"""Executable serial batches from the installed controller's two electrode banks."""
from audit.graph import CORE, GT, TIERS, tier_voltage

CHEM = 'gregtech_chemistry:'
HATCHES = [CHEM + name + 'semipermeable_membrane_hatch' for name in ('', 'advanced_')]
PLATING = CORE + 'electrochemical_deposition'
CHARGE = CORE + 'fuel_cell_energy_absorption'
DISCHARGE = CORE + 'fuel_cell_energy_release'
ROTOR = GT + 'turbine_rotor'


def output_hatches(graph, rate):
    # EnergyContainerList keeps the normal 2 A dynamo at nominal voltage. A single
    # 4^n A hatch is exposed to the generator as one amp at the full power rating.
    for tier in TIERS:
        voltage = tier_voltage(tier)
        for amps in [2] + [4 ** n for n in range(1, 13)]:
            if voltage * (1 if amps == 2 else amps) < rate:
                continue
            suffix = '' if amps == 2 else f'_{amps}a'
            for hatch in (GT + tier.lower() + '_energy_output_hatch' + suffix,
                          CORE + tier.lower() + '_wireless_output_hatch' + suffix,
                          GT + tier.lower() + f'_{amps}a_laser_source_hatch'):
                if hatch in graph['items']:
                    yield hatch, voltage


def electrochemistry(graph, data):
    """Keep raw registrations for snapshot checks, but publish only real, jointly paid work."""
    jobs, stations = graph['requirements'], graph['stations']
    cells = {path for path, req in jobs.items() if req['machine'] in (PLATING, CHARGE, DISCHARGE)}
    graph['cellRegistrations'] = cells
    if not cells:
        return
    if not data or not data['uses']:
        raise ValueError('Missing electrode pair and membrane data. Run verify-pack in the matching checkout.')
    graph['recipes'] = [edge for edge in graph['recipes'] if edge['path'] not in cells]
    participants = graph['cellParticipants'] = {}

    # A new membrane pays for a finite stock of single runs. Serial wear is one point in either
    # hatch. Giving each grade its own stock also lets the factory carry the remainder across stages.
    wear = {}
    for grade, uses in sorted(data['uses'].items()):
        if grade not in graph['items'] or uses < 1:
            raise ValueError(f'Invalid membrane {grade} with {uses} uses')
        key = CORE + 'membrane_use/' + grade.replace(':', '/')
        path = CHEM + 'install/' + grade
        graph['items'].add(key)
        graph['recipes'].append(dict(path=path, inputs=[[grade]], outputs=[key]))
        graph['craftingYields'][path] = uses
        wear[grade] = dict(choices=[key], quantity=1, chance=1, maxChance=1)

    def publish(path, req, gates):
        jobs[path] = req
        stations[path] = gates
        outputs = sorted({key for row in req['outputs'] if row['chance'] > 0 for key in row['choices']})
        graph['recipes'].append(dict(path=path, inputs=[row['choices'] for row in req['inputs']], outputs=outputs))

    # GT stores all base materials under the same item ID. The live selector was applied to
    # each assembler's fresh output. Crafting the selected rotor must still pay that exact job.
    rotors = {}
    for maker in sorted({path for makers in data['rotors'].values() for path in makers}):
        key = CORE + 'plain_rotor/' + maker.replace(':', '/')
        graph['items'].add(key)
        rotors[maker] = key
        req = jobs[maker]
        if len(req['outputs']) != 1 or req['outputs'][0]['choices'] != [ROTOR]:
            raise ValueError(f'Unexpected rotor output from {maker}')
        output = dict(req['outputs'][0], choices=[key])
        path = CHEM + 'plain_rotor/' + maker
        publish(path, dict(req, outputs=[output]), list(stations.get(maker, ())))
        participants[path] = (maker,)

    def inputs(member, index):
        rows = data['jobs'][index]['inputs']
        if member not in data['rotors']:
            return rows
        accepted = [rotors[maker] for maker in data['rotors'][member]]
        if not accepted or rows[0]['choices'] != [ROTOR]:
            raise ValueError(f'Missing undamaged rotor source for {member}')
        return [dict(rows[0], choices=accepted), *rows[1:]]

    def run(members, grade, req, feed):
        path = CHEM + 'paired/' + '/'.join((*members, grade))
        gates = [group for member in members for group in stations.get(member, ())]
        gates.append(HATCHES)
        publish(path, dict(req, inputs=[*feed, wear[grade]]), gates)
        participants[path] = members

    for pair in data['pairs']:
        a, b = pair['left'], pair['right']
        for batch in pair['batches']:
            req = data['jobs'][batch['combined']]
            if req['inputs'] or req['machine'] != jobs[a]['machine'] or req['machine'] != jobs[b]['machine']:
                raise ValueError(f'Inconsistent paired recipe {a} with {b}')
            # The combined job already includes both product streams and the net ion products.
            # Its input banks are exported separately, scaled by the live charge balance.
            run((a, b), batch['membrane'], req, inputs(a, batch['left']) + inputs(b, batch['right']))

    for path, rate in sorted(data['discharge'].items()):
        if rate <= 0 or jobs[path]['machine'] != DISCHARGE:
            raise ValueError(f'Invalid flow-cell discharge {path}')
        req = dict(jobs[path], outputEUPerTick=rate)
        graph.setdefault('cellOutlets', {})[rate] = dict(output_hatches(graph, rate))
        for grade in wear:
            run((path,), grade, req, req['inputs'])


def check_cells(graph, completed):
    """Every installed electrode or discharge needs at least one reachable complete operation."""
    cells = graph['cellRegistrations']
    missing = cells.difference(completed)
    if missing:
        raise ValueError(f'No payable electrode pair or discharge for {len(missing)} jobs: {sorted(missing)[:6]}')
    members = graph.get('cellParticipants', {})
    pairs = {group for path, group in members.items() if len(group) == 2 and path in completed}
    variants = sum(len(group) == 2 and path in completed for path, group in members.items())
    return dict(registrations=len(cells), pairs=len(pairs), membraneVariants=variants)
