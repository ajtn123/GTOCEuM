# SPDX-License-Identifier: MIT
"""Show why an assembly ingredient still lacks a starting route after external supplies are granted."""
import argparse
import hashlib
import json
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def short(key):
    return key.replace('gtoceum_core:', '')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('targets', nargs='*', default=['exotic_mainframe', 'fluid/spacetime', 'fluid/infinity',
                                                        'hyperdimensional_drone'])
    parser.add_argument('--stellaris-dev', action='store_true')
    args = parser.parse_args()
    profile = hashlib.sha256((ROOT / 'pack/index.toml').read_bytes()).hexdigest()
    if args.stellaris_dev:
        profile += '-stellaris-dev'
    path = ROOT / 'local/pack-runs' / profile / 'gameTestServer/supply-blockers.json'
    if not path.exists():
        parser.error('Run dev.ps1 verify-pack --reuse for this profile first.')
    routes = defaultdict(list)
    for recipe in json.loads(path.read_text(encoding='utf-8')):
        for output in recipe['outputs']:
            key = short(output)
            groups = tuple(sorted(tuple(sorted(map(short, group))) for group in recipe['inputs']))
            # Recycling a resource cannot provide the first unit of that resource.
            if any(group == (key,) for group in groups):
                continue
            routes[key].append((recipe['path'], groups))
    for target in args.targets:
        print(target)
        for name, groups in sorted(routes[target], key=lambda pair: (len(pair[1]), pair[0]))[:8]:
            print(' ', name, 'requires', ' + '.join(' or '.join(options) for options in groups))
        if not routes[target]:
            print('  No unresolved route in the report. Check the ID and the ungranted supply audit.')


if __name__ == '__main__':
    main()
