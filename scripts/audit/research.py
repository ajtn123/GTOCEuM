# SPDX-License-Identifier: MIT
"""Checks the exported tech tree against GTOCore's at its normal difficulty."""
import math
import re
import struct
from collections import Counter
from graphlib import TopologicalSorter

from audit.graph import CORE, load
from port.common import GTO_JAVA
from port.java import mask, split_args

SOURCE = GTO_JAVA / 'data/techtree'


def single(number):
    """Rounds like a Java float. GTOCore's sums do it at each step."""
    return struct.unpack('f', struct.pack('f', number))[0]


def declarations():
    """{field: (id, code)} of the nodes that GTOCore declares one by one."""
    nodes = {}
    for path in sorted(SOURCE.glob('*.java')):
        text = path.read_text()
        for match in re.finditer(r'public static final TechNode\s+(\w+)\s*=\s*([^;]+);', mask(text)):
            code = text[match.start(2):match.end(2)]
            if match[1] in nodes:
                raise ValueError(f'GTOCore has two nodes {match[1]}')
            nodes[match[1]] = re.search(r'\.builder\("(\w+)"', code)[1], code
    return nodes


def expected():
    """{id: values} of GTOCore's nodes."""
    declared = declarations()
    rates = dict(re.findall(r'float (eurekaRate\d+) = [^;]*? : ([\d.]+)f;', (SOURCE / 'BaseNodes.java').read_text()))
    nodes = {}

    def rate(token):
        return single(float(rates.get(token, token.rstrip('fF'))))

    def add(key, tier, work, discount, parents, points):
        if key in nodes:
            raise ValueError(f'GTOCore uses the node ID {key} twice')
        nodes[key] = {'tier': tier, 'work': work, 'scannedWork': int(single(single(work) * single(1 - discount))),
                      'parents': sorted(parents), 'points': points}

    for key, code in declared.values():
        code = re.sub(r'GTORules\.\w+\.is(?:Expert|Easy)\(\) \? [\d.fF]+ : ', '', code)
        code = code.replace('GTORules.TECH_TREE_TIER.level()', '1')
        code = code.replace('25L << (1 * 2)', '100L').replace('12L * 1)', '12L)')
        tier = re.search(r'\.tier\((\d+)\)', code)
        work = re.search(r'\.setCWUNeeded\(([\d *L]+)\)', code)[1]
        discount = split_args(re.search(r'\.setEureka\((.+?)\)\s*(?:\.|$)', code, re.M)[1])[-1]
        parents = [name.strip('"') if name.startswith('"') else declared[name.split('.')[-1]][0]
                   for names in re.findall(r'\.prerequisites\(([^)]+)\)', code) for name in split_args(names)]
        points = {tag.lower(): int(n) for tag, n in re.findall(r'\.addMaterialNeeded\((\w+), (\d+)L?\)', code)}
        if len(points) != code.count('.addMaterialNeeded('):
            raise ValueError(f'Cannot read the point costs of GTOCore\'s node {key}')
        add(key, int(tier[1]) if tier else 0, math.prod(int(n.strip().rstrip('L')) for n in work.split('*')),
            rate(discount), parents, points)

    # ComponentNodes makes two more series in a loop.
    loop = (SOURCE / 'ComponentNodes.java').read_text()
    tiers = [int(tier) for tier in re.search(r'EnergyIOsTiers = \{([^}]+)}', loop)[1].split(',')]
    discounts = [rate(token.strip()) for token in re.search(r'eurekaProgresses = \{([^}]+)}', loop)[1].split(',')
                 if token.strip()]
    for tier in range(6, 15):
        for prefix, multiplier in ('energy_io', 320), ('component_casing', 1800):
            parents = [f'{prefix}{tier - 1}'] if tier > 6 else []
            if prefix == 'energy_io':
                points = {'energy': 32 * tier * 2 ** (tier - 8)} if tier >= 8 else {}
                discount = discounts[tier]
            else:
                parents.append(f'component_in_assembly_line{tier - 6 if tier > 6 else ""}')
                points = {'assembly': 64 * 2 ** (tier - 7)} if tier >= 7 else {}
                discount = single(discounts[tier] - single(0.1))
            add(f'{prefix}{tier}', tiers[tier], multiplier * tier * 2 ** tier, discount, parents, points)
    return nodes


def audit_research():
    graph = load()
    nodes, reference = graph['research'], expected()
    order = list(TopologicalSorter({key: node['parents'] for key, node in nodes.items()}).static_order())
    if unknown := (set(order) ^ nodes.keys()) | (nodes.keys() ^ reference.keys()):
        raise ValueError(f'Nodes that only the pack or only GTOCore has: {sorted(unknown)}')
    findings = []
    made = set(graph['environment']).union(*(edge['outputs'] for edge in graph['recipes']))
    for key in order:
        node = nodes[key]
        if all(CORE in sample and sample not in made for sample in node['samples']):
            findings.append(f'{key}: no registered sample or no core producer for {node["discovery"]}')
        for field, value in reference[key].items():
            actual = sorted(node[field]) if field == 'parents' else node[field]
            if actual != value:
                findings.append(f'{key}.{field}: {value} in GTOCore, {actual} in the pack')
    gates = Counter(condition.removeprefix('research/') for requirement in graph['requirements'].values()
                    for condition in requirement['conditions'] if condition.startswith('research/'))
    if unknown := gates.keys() - nodes.keys():
        findings.append(f'Recipes need unknown nodes: {sorted(unknown)}')
    print(f'{len(nodes)} nodes, {sum(len(node["parents"]) for node in nodes.values())} prerequisites, '
          f'{sum(gates.values())} recipe gates, {len(findings)} findings')
    if findings:
        raise ValueError('\n'.join(findings))
