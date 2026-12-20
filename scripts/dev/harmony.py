# SPDX-License-Identifier: MIT
"""Size continuous Harmony feed lines from staged recipes and measured EU debits."""
import argparse
from fractions import Fraction
from math import ceil
import re

from progression import ROOT
from survival import build

HYDROGEN, HELIUM = 'fluid/gtceu:hydrogen', 'fluid/gtceu:helium'
COSMIC = 'fluid/gtoceum_core:cosmic_element'
FUEL = 'fluid/gtoceum_core:rocket_fuel_rp_1'
RP1, LOX = 'fluid/gtoceum_core:rp_1', 'fluid/gtceu:liquid_oxygen'
KEROSENE, COMPRESSED = 'fluid/gtoceum_core:kerosene', 'fluid/gtoceum_core:high_pressure_oxygen'
LINES = {HYDROGEN: 'drilling_module/space_fluid_1_5_1', HELIUM: 'drilling_module/space_fluid_2_5_1',
         COSMIC: 'space_probe_surface_reception/cosmic_element3', FUEL: 'mixer/rocket_fuel_rp_1',
         RP1: 'distillery/rp_1', LOX: 'vacuum_freezer/liquid_oxygen',
         KEROSENE: 'distillery/kerosene', COMPRESSED: 'gas_compressor/high_pressure_oxygen'}
FEEDS = {HYDROGEN: [FUEL], HELIUM: [FUEL], FUEL: [RP1, LOX], RP1: [KEROSENE], LOX: [COMPRESSED],
         KEROSENE: ['gtceu:coke_dust', 'fluid/gtceu:coal_tar'], COMPRESSED: ['fluid/gtceu:oxygen']}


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
    requirements = build(dev)['requirements']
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
    energy = 0
    for key, path in LINES.items():
        recipe = requirements[path]
        output = amount(recipe['outputs'], key)
        if key in FEEDS:
            jobs, remainder = divmod(demand[key], output)
            if remainder:
                raise ValueError(f'{key} batches no longer divide exactly')
            for feed in FEEDS[key]:
                demand[feed] = demand.get(feed, 0) + jobs * amount(recipe['inputs'], feed)
        lanes, jobs, peak, stock, lead = line(demand[key], ticks, output, recipe['duration'], batches)
        energy += jobs * recipe['duration'] * recipe['voltage'] * recipe['amperage']
        print(f'{key} {demand[key]:,} mB/batch, {lanes} lanes, {jobs:,} jobs, peak {peak:,}, ending {stock:,} mB, lead +{lead} ticks')
    print(f'Feed line average {ceil(Fraction(energy, ticks * batches)):,} EU/t')
    for key in sorted(demand.keys() - LINES.keys()):
        print(f'{key} {demand[key]:,} per batch')
    alternate = requirements['fuel_refining/rocket_fuel_rp_1']
    output = amount(alternate['outputs'], FUEL)
    lanes = line(demand[FUEL], ticks, output, alternate['duration'], batches)[0]
    print(f'Alternative fuel refining: {lanes:,} base lanes')
    regular = 'fluid/gtceu:rocket_fuel'
    fuel = 0
    for index, key in enumerate((HYDROGEN, HELIUM), start=1):
        drill = requirements[f'drilling_module/space_fluid_{index}_5_0']
        output = amount(drill['outputs'], key)
        lanes, jobs, *_ = line(demand[key], ticks, output, drill['duration'], batches)
        fuel += jobs * amount(drill['inputs'], regular)
        print(f'Regular fuel {key}: {lanes} drill lanes')
    mixer = requirements['gtceu:mixer/rocket_fuel_from_oxygen']
    rate = Fraction(fuel, batches)
    lanes = line(rate, ticks, amount(mixer['outputs'], regular), mixer['duration'], batches)[0]
    print(f'Regular rocket fuel: {rate} mB/batch, {lanes} mixer lanes')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    args = parser.parse_args()
    benchmark(args.stellaris_dev, 128)
