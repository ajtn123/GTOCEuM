# SPDX-License-Identifier: MIT
"""Summarize committed converter inventories without running Gradle or reading the upstream checkout."""
import argparse
from collections import Counter
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
JAVA = 'core/src/main/java/dev/gtoceum/core'
MODELS = 'scripts/core-port/outputs/copy_machine_models.txt'
BRANCHES = JAVA + '/api/research/ResearchBranches.java'


def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT, encoding='utf-8')


def uv_run(script, *args):
    """The command for a script whose header names the Python packages it needs."""
    if not shutil.which('uv'):
        raise ValueError(f'Install uv to run {Path(script).name}: https://docs.astral.sh/uv/')
    return ['uv', 'run', '--python', sys.executable, '--script', str(script), *args]


def snapshot(revision=None):
    def read(path):
        if revision:
            return git('show', f'{revision}:{path}')
        return (ROOT / path).read_text(encoding='utf-8')

    machines = read('docs/core-port-machines.md').split('## Builder calls')[0]
    recipes = read('docs/core-port-recipes.md')
    names = sorted(Path(line).stem for line in read(MODELS).splitlines() if '/blockstates/' in line)
    causes = {}
    for line in machines.splitlines():
        if match := re.match(r'^- (.+?) \((\d+)\): ', line):
            causes[match[1]] = int(match[2])
    reasons = Counter()
    for match in re.finditer(r'^## (.+?)\n([\s\S]*?)(?=^## |\Z)', recipes, re.M):
        reasons[match[1]] += match[2].count('`recipe ')
    tests = 'core/src/gameTest/resources/data/gtoceum_core/test_instance'
    if revision:
        paths = set(git('ls-tree', '-r', '--name-only', revision, JAVA + '/api/research', tests).splitlines())
        test_count = sum(p.startswith(tests + '/') and p.endswith('.json') for p in paths)
    else:
        paths = {p.relative_to(ROOT).as_posix() for p in (ROOT / JAVA / 'api/research').glob('*.java')}
        test_count = len(list((ROOT / tests).glob('*.json')))
    if BRANCHES in paths:
        nodes = re.findall(r'ResearchNode\.register\("(\w+)"', read(BRANCHES))
    else:
        # The original scanner port used an enum.
        old = JAVA + '/api/research/ResearchNode.java'
        nodes = re.findall(r'^\s+\w+\("(\w+)",', read(old), re.M) if old in paths else []
    pack = re.search(r'normal preset emits ([\d,]+) recipe IDs', read('docs/core-port.md'))
    machine_total = re.search(r'## Machines \((\d+)\)', machines)
    recipe_total = re.search(r'^(\d+) recipes and ', recipes, re.M)
    if not machine_total or not recipe_total:
        raise ValueError(f'Unsupported converter report format in {revision or "working tree"}')
    counts = {
        'machines': len(names),
        'nodes': len(nodes),
        'tests': test_count,
        'omitted_machines': int(machine_total[1]),
        'omitted_recipes': int(recipe_total[1]),
    }
    if pack:
        counts['documented_pack_ids'] = int(pack[1].replace(',', ''))
    if sum(causes.values()) != counts['omitted_machines'] or sum(reasons.values()) != counts['omitted_recipes']:
        raise ValueError("Converter report totals differ from the grouped reasons. Check the report format.")
    return {'counts': counts, 'machines': names, 'nodes': sorted(nodes),
            'machine_blockers': causes, 'recipe_blockers': dict(reasons.most_common())}


def compare(current, before):
    delta = {k: v - before['counts'][k] for k, v in current['counts'].items() if k in before['counts']}
    result = {'delta': delta}
    for kind in ('nodes', 'machines'):
        a, b = set(current[kind]), set(before[kind])
        result[kind] = {'added': sorted(a - b), 'removed': sorted(b - a)}
    for kind in ('recipe_blockers', 'machine_blockers'):
        a, b = current[kind], before[kind]
        result[kind] = {k: a.get(k, 0) - b.get(k, 0) for k in sorted(a.keys() | b.keys())
                        if a.get(k, 0) != b.get(k, 0)}
    return result


def check_tools():
    for folder in ('scripts/core-port', 'scripts/dev'):
        subprocess.run([sys.executable, '-B', '-X', 'utf8', '-m', 'unittest', 'discover', '-s', folder],
                       cwd=ROOT, check=True)
    subprocess.run(uv_run('scripts/core-port/translations.py', '--check'), cwd=ROOT, check=True)
    current = snapshot()
    if not current['nodes'] or len(set(current['nodes'])) != len(current['nodes']):
        raise ValueError('Missing or duplicate research nodes')
    for record in (ROOT / 'scripts/core-port/outputs').glob('*.txt'):
        for relative in record.read_text(encoding='utf-8').splitlines():
            path = ROOT / 'core' / relative
            if not path.is_file():
                raise ValueError(f'Missing generated resource {path}')
    for locale in ('en_us', 'zh_cn'):
        lang = json.loads((ROOT / f'localization/gtoceum_core/{locale}.json').read_text(encoding='utf-8'))
        for node in current['nodes']:
            if 'gtoceum_core.research.' + node not in lang:
                raise ValueError(f'Missing {locale} research name for {node}')
    for relative in git('ls-files', '-co', '--exclude-standard', '*.json5').splitlines():
        path = ROOT / relative
        try:
            if path.is_file():
                json.loads(path.read_text(encoding='utf-8'))
        except ValueError as error:
            raise ValueError(f'Write {relative} as normal JSON. {error}') from error
    for project in ('core', 'lib'):
        for path in (ROOT / project / 'src').rglob('*.java'):
            header = path.read_text(encoding='utf-8')[:1500]
            if 'SPDX-License-Identifier:' not in header:
                raise ValueError(f'Missing SPDX header in {path}')
            if 'Ported from GTOCore' in header and 'Required Notice:' not in header:
                raise ValueError(f'Missing GTO notice in {path}')
    print('Checked converter reports, resource manifests, research names, JSON5 files and Java notices.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    tasks = parser.add_subparsers(dest='command', required=True)
    tasks.add_parser('check-tools')
    for name in ('status', 'port-diff'):
        sub = tasks.add_parser(name)
        sub.add_argument('--json', action='store_true')
        if name == 'port-diff':
            sub.add_argument('base', nargs='?', default='HEAD')
    args = parser.parse_args()
    if args.command == 'check-tools':
        return check_tools()
    data = snapshot()
    if args.command == 'port-diff':
        base = git('rev-parse', '--verify', '--end-of-options', args.base + '^{commit}').strip()
        data = {'base': base, 'counts': data['counts'], **compare(data, snapshot(base))}
    if args.json:
        print(json.dumps(data, indent=2, ensure_ascii=False))
        return
    if 'base' in data:
        print('Working tree vs', data['base'][:10])
    for key, count in data['counts'].items():
        change = data.get('delta', {}).get(key)
        print(f"{key:24} {count:5}" + (f" ({change:+})" if change is not None else ""))
    for kind in ('machine_blockers', 'recipe_blockers'):
        ranked = sorted(data[kind].items(), key=lambda pair: (pair[0].startswith('mod '), -abs(pair[1])))
        if ranked:
            print(kind.replace('_', ' ') + (' (change)' if 'base' in data else ''))
            for reason, count in ranked[:4]:
                print(f"  {count:4}  {reason[:90]}")


if __name__ == '__main__':
    try:
        main()
    except (ValueError, OSError, subprocess.CalledProcessError) as exc:
        sys.exit(str(exc))
