# SPDX-License-Identifier: MIT
"""Size continuous Harmony feed lines from staged recipes and measured EU debits."""
import argparse
from fractions import Fraction
from math import ceil
import re

from progression import ROOT, load

HYDROGEN, HELIUM = 'fluid/gtceu:hydrogen', 'fluid/gtceu:helium'
COSMIC = 'fluid/gtoceum_core:cosmic_element'
FUEL = 'fluid/gtoceum_core:rocket_fuel_rp_1'
LINES = {HYDROGEN: 'drilling_module/space_fluid_1_5_1', HELIUM: 'drilling_module/space_fluid_2_5_1',
         COSMIC: 'space_probe_surface_reception/cosmic_element3', FUEL: 'mixer/rocket_fuel_rp_1'}


def amount(entries, key):
    entry, = (e for e in entries if key in e['choices'])
    if entry['chance'] != entry['maxChance'] or entry['quantity'] <= 0:
        raise ValueError(f'Expected guaranteed flow of {key}')
    return entry['quantity']


def line(demand, ticks, yield_per_job, duration, batches):
    # Give each stage one period of lead time, starting with empty output buffers.
    # Schedule as late as possible and carry any surplus into the next batch.
    lanes = ceil(Fraction(demand * duration, ticks * yield_per_job))
    stock = jobs = peak = lead = 0
    for batch in range(1, batches + 1):
        count = max(0, ceil(Fraction(demand - stock, yield_per_job)))
        jobs += count
        # Whole jobs finish on discrete boundaries. Track the extra head start
        # beyond one period needed to meet every cumulative delivery deadline.
        lead = max(lead, ceil(Fraction(jobs, lanes)) * duration - batch * ticks)
        stock += count * yield_per_job
        peak = max(stock, peak)
        stock -= demand
    return lanes, jobs, peak, stock, lead


def benchmark(dev, batches):
    requirements = load(dev)['requirements']
    eye = requirements['cosmos_simulation/overworld']
    log = ROOT / 'local/dev' / ('verify-pack-dev.log' if dev else 'verify-pack.log')
    match = re.search(r'Harmony bulk passed (\d+) batches of (\d+) ticks, (\d+) EU, (\d+) mB per gas',
                      log.read_text(encoding='utf8', errors='replace'))
    if not match:
        raise ValueError('Run a full verify-pack first to measure the payment and gas debits')
    runs, ticks, eu, gas = map(int, match.groups())
    demand = {k: amount(eye['inputs'], k) for k in (HYDROGEN, HELIUM, COSMIC)}
    if ticks != eye['duration'] or any(demand[k] * runs != gas for k in (HYDROGEN, HELIUM)):
        raise ValueError('Mismatch between loaded recipe and actual Eye batches')
    print(f'{batches} batches at {ticks} ticks, {ceil(Fraction(eu, runs * ticks)):,} EU/t for the Eye')
    demand[FUEL] = 0
    energy = 0
    for key, path in LINES.items():
        recipe = requirements[path]
        output = amount(recipe['outputs'], key)
        if key in (HYDROGEN, HELIUM):
            jobs, remainder = divmod(demand[key], output)
            if remainder:
                raise ValueError('Gas drill batches no longer divide exactly')
            demand[FUEL] += jobs * amount(recipe['inputs'], FUEL)
        lanes, jobs, peak, stock, lead = line(demand[key], ticks, output, recipe['duration'], batches)
        energy += jobs * recipe['duration'] * recipe['voltage'] * recipe['amperage']
        print(f'{key} {demand[key]:,} mB/batch, {lanes} lanes, {jobs:,} jobs, peak {peak:,}, ending {stock:,} mB, lead +{lead} ticks')
    print(f'Feed line average {ceil(Fraction(energy, ticks * batches)):,} EU/t')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    args = parser.parse_args()
    benchmark(args.stellaris_dev, 128)
