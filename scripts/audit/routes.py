# SPDX-License-Identifier: MIT
"""Compare active production, keeping native copies with their parent and review decisions separate from matches."""
import json
from collections import Counter, defaultdict

from audit.graph import GT, TIERS, resolve, tier_voltage
from workspace import PACK, replacing, staged_run

REPLACEMENTS = ('converted', 'redesigned', 'merged')
DISPOSITIONS = (*REPLACEMENTS, 'retained', 'retired', 'unresolved')
REACTOR = GT + 'chemical_reactor'
LARGE = GT + 'large_chemical_reactor'
TOWER = GT + 'distillation_tower'
STILL = GT + 'distillery'


def unique(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f'Duplicate key {key}')
        result[key] = value
    return result


def read(path):
    return json.loads(path.read_text(), object_pairs_hook=unique)


def legacy(folder):
    """Before paired exports, gto_recipes partitioned GT production across two supply files."""
    recipes = read(folder / 'supply-graph.json')['requirements']
    other = read(folder / 'supply-survival.json')
    duplicates = recipes.keys() & other['requirements'].keys()
    if duplicates:
        raise ValueError(f'Duplicate supply paths {sorted(duplicates)[:5]}')
    recipes.update(other['requirements'])
    costs = read(folder / 'supply-costs.json')
    context = folder / 'routes-context.json'
    rows = {}
    for path, recipe in recipes.items():
        if recipe['outputs']:
            gates = dict(selector=costs['selectors'].get(path), temperature=costs['temperatures'].get(path),
                         stations=other['stations'].get(path, []))
            rows[path] = dict(recipe=recipe, gates=gates)
    return dict(context=read(context) if context.exists() else {}, routes=rows)


def normalize(row):
    # Ingredient alternatives are sets. Slot and product order, stack boundaries and separate rolls matter.
    recipe = row['recipe']
    recipe['conditions'].sort()
    for side in ('inputs', 'outputs'):
        for amount in recipe[side]:
            amount['choices'].sort()
    gates = row['gates']
    gates['stations'] = sorted(sorted(group) for group in gates.get('stations', ()))
    row['gates'] = {key: value for key, value in gates.items() if value is not None}
    if row.get('conditions'):
        row['conditions'].sort(key=lambda condition: json.dumps(condition, sort_keys=True))
    for key in ('conditions', 'reaction', 'direction', 'steel', 'towerOnly', 'waitForOutputs'):
        if not row.get(key):
            row.pop(key, None)
    row['euPerTick'] = recipe['voltage'] * recipe['amperage']
    row['baseEU'] = row['euPerTick'] * recipe['duration']


def fluids(amounts):
    return [a for a in amounts if len(a['choices']) == 1 and a['choices'][0].startswith('fluid/')]


def native_cut(tower, cut, output, circuit):
    """Check GT's selected fraction, amount ratio and costs, even for historical data without parent tags."""
    parent, child = tower['recipe'], cut['recipe']
    feeds, charges = fluids(parent['inputs']), fluids(child['inputs'])
    products = fluids(child['outputs'])
    if (child['machine'] != STILL or cut['gates'] != dict(tower['gates'], selector=circuit)
            or tower.get('conditions') != cut.get('conditions') or child['startupEU']
            or len(feeds) != 1 or len(charges) != 1 or len(products) != 1
            or feeds[0]['choices'] != charges[0]['choices'] or output['choices'] != products[0]['choices']
            or len(child['inputs']) != 2 or any(a['chance'] for a in child['inputs'] if a != charges[0])
            or charges[0]['quantity'] <= 0):
        return False
    ratio, remainder = divmod(feeds[0]['quantity'], charges[0]['quantity'])
    if (ratio not in (1, 2, 5, 10, 25, 50) or remainder
            or tower.get('waitForOutputs') != cut.get('waitForOutputs')):
        return False

    def scaled(amount):
        return dict(amount, quantity=amount['quantity'] * ratio)

    # Group only identical cuts. A missing solid, altered roll or substituted grade is a separate route.
    tower_fluids = fluids(parent['outputs'])
    solids = [a for a in parent['outputs'] if a not in tower_fluids]
    return (scaled(charges[0]) == feeds[0] and [scaled(a) for a in child['outputs']] == [*solids, output]
            and child['duration'] == max(1, parent['duration'] * 2 // ratio)
            and child['voltage'] == max(1, parent['voltage'] // 4)
            and child['amperage'] == parent['amperage'] and child['conditions'] == parent['conditions'])


def group_copies(routes):
    """Only group a live copy with an unambiguous live parent. Keep the whole child available for comparison."""
    parents = defaultdict(list)
    for path, row in routes.items():
        recipe = row['recipe']
        namespace, _, name = path.rpartition(':')
        kind, _, suffix = name.partition('/')
        if recipe['machine'] == REACTOR and kind == 'chemical_reactor':
            child = (namespace + ':' if namespace else '') + 'large_chemical_reactor/' + suffix
            large = routes.get(child)
            if (large and large['recipe'] == dict(recipe, machine=LARGE) and large['gates'] == row['gates']
                    and all(large.get(k) == row.get(k)
                            for k in ('conditions', 'reaction', 'direction', 'steel', 'waitForOutputs'))):
                parents[child].append(path)
        elif recipe['machine'] == TOWER and kind == 'distillation_tower' and not row.get('towerOnly'):
            for circuit, product in enumerate(fluids(recipe['outputs']), 1):
                fluid = product['choices'][0].split(':')[-1]
                child = f'{STILL}/{suffix}_to_{fluid}'
                if child in routes and native_cut(row, routes[child], product, circuit):
                    parents[child].append(path)
    for child, options in parents.items():
        if design := routes[child].get('design'):
            parent = design.get('parent')
            if parent not in options or routes[parent].get('reaction') != design['reaction']:
                continue
        elif len(options) == 1:
            parent = options[0]
        else:
            continue
        routes[parent].setdefault('copies', {})[child] = routes.pop(child)


def snapshot(source, machines):
    try:
        data = legacy(source) if source.is_dir() else read(source)
        routes = data['routes']
        if not isinstance(data['context'], dict) or not isinstance(routes, dict):
            raise ValueError(f'Invalid route snapshot {source}')
        for row in routes.values():
            normalize(row)
        group_copies(routes)
    except (KeyError, TypeError, AttributeError) as error:
        raise ValueError(f'Invalid route snapshot {source}: {error}') from error
    if not routes:
        raise ValueError(f'No active production in {source}')
    if machines:
        data['routes'] = {key: row for key, row in routes.items() if row['recipe']['machine'] in machines}
    return data


def differences(a, b):
    return sorted(key for key in a.keys() | b.keys() if a.get(key) != b.get(key))


def changes(a, b):
    fields = set(differences(a, b)) - {'recipe', 'gates'}
    return sorted(fields | set(differences(a['recipe'], b['recipe'])) | set(differences(a['gates'], b['gates'])))


def delta(before, after):
    old, new = before['routes'], after['routes']
    context = sorted(set(differences(before['context'], after['context'])) - {'phase'})
    changed = {p: changes(old[p], new[p]) for p in sorted(old.keys() & new.keys()) if old[p] != new[p]}
    return dict(context=context, changed=changed, added=sorted(new.keys() - old), removed=sorted(old.keys() - new))


def signature(row):
    # Suggestions can survive a renamed ID or a new batch size. They never supply a disposition.
    recipe = row['recipe']
    feeds = sorted(tuple(a['choices']) for a in recipe['inputs'] if a['chance'])
    products = sorted(tuple(a['choices']) for a in recipe['outputs'])
    if feeds and products and all(feeds) and all(products):
        return recipe['machine'], tuple(feeds), tuple(products)


def review_routes(old, new, review):
    if not isinstance(review, dict) or not isinstance(review.get('rows', {}), dict):
        raise ValueError('Expected a review object with rows keyed by baseline route')
    decisions = review.get('rows', {})
    additions = review.get('additions', [])
    if review.keys() - {'rows', 'additions'} or decisions.keys() - old.keys():
        raise ValueError('Unknown review fields or baseline routes')
    if (not isinstance(additions, list) or not all(isinstance(key, str) for key in additions)
            or len(set(additions)) != len(additions) or set(additions) - new.keys()):
        raise ValueError('Additions must list distinct current routes')
    by_feed = defaultdict(list)
    for path, row in new.items():
        if key := signature(row):
            by_feed[key].append(path)
    rows, targets = {}, set()
    counts = Counter(dict.fromkeys(DISPOSITIONS, 0))
    for path, row in old.items():
        decision = decisions.get(path, {})
        if not isinstance(decision, dict):
            raise ValueError(f'Invalid decision for {path}')
        disposition = decision.get('disposition', 'unresolved')
        if disposition not in DISPOSITIONS or decision.keys() - {'disposition', 'to', 'method', 'note'}:
            raise ValueError(f'Invalid decision for {path}')
        replacement = disposition in (*REPLACEMENTS, 'retained')
        selected = decision.get('to', [path] if replacement else [])
        if (not isinstance(selected, list) or not all(isinstance(key, str) for key in selected)
                or bool(selected) != replacement or len(set(selected)) != len(selected) or set(selected) - new.keys()):
            raise ValueError(f'Invalid replacement for {path}: {selected}')
        if any(not isinstance(decision[key], str) or not decision[key].strip() for key in ('method', 'note')
               if key in decision):
            raise ValueError(f'Invalid method or review note for {path}')
        if disposition == 'retired' and 'note' not in decision:
            raise ValueError(f'Record the reason for retiring {path}')
        targets.update(selected)
        counts[disposition] += 1
        entry = rows[path] = dict(decision, disposition=disposition, to=selected)
        if selected:
            entry['changes'] = {p: changes(row, new[p]) for p in selected}
        elif disposition == 'unresolved':
            candidates = {path} if path in new else set()
            if row != new.get(path):
                candidates.update(by_feed.get(signature(row), ()))
            entry['candidates'] = {p: changes(row, new[p]) for p in sorted(candidates)}
    if targets.intersection(additions):
        raise ValueError('An addition cannot also replace a baseline route')
    reviewed = len(old) - counts['unresolved']
    replaced = sum(counts[name] for name in REPLACEMENTS)
    summary = dict(total=len(old), counts=counts, reviewed=reviewed, replaced=replaced,
                   reviewProgress=reviewed / len(old) if old else None, coverage=replaced / len(old) if old else None)
    return dict(summary=summary, rows=rows, additions=sorted(additions),
                unassigned=sorted(new.keys() - targets - set(additions)))


def progression(routes, graph, chapters):
    """Find the first tier that can supply each job, including its reusable inputs, host and stations."""
    pending = dict(routes)
    for row in routes.values():
        pending.update(row.get('copies', {}))
    quests = defaultdict(set)
    for chapter in sorted(chapters.glob('*.json5')):
        for quest in read(chapter)['quests']:
            for task in quest.get('tasks', ()):
                if task['type'] == 'item' and 'components' not in task['item']:
                    quests[task['item']['id']].add(quest['id'])
    result = {}
    for path, row in pending.items():
        recipe = graph['requirements'].get(path)
        if (not recipe or dict(recipe, conditions=sorted(recipe['conditions'])) != row['recipe']
                or graph['selectors'].get(path) != row['gates'].get('selector')
                or graph['temperatures'].get(path) != row['gates'].get('temperature')):
            raise ValueError(f'Staged supply data disagrees with {path}. Run verify-pack again.')
        consumers = {q for a in row['recipe']['outputs'] for key in a['choices'] for q in quests[key]}
        result[path] = dict(tier=None, quests=sorted(consumers))
    for tier in TIERS:
        if not pending:
            break
        witnesses = {}
        known, completed = resolve(graph, tier_voltage(tier), external=False, witnesses=witnesses)
        for path in completed.intersection(pending):
            pending.pop(path)
            result[path].update(tier=tier, sources={key: known[key] for key in witnesses[path]})
    return result


def check_reload(diff):
    if any(diff.values()):
        sample = {key: sorted(value)[:5] for key, value in diff.items() if value}
        raise ValueError(f'Production changed across reload: {sample}')


def audit_routes(baseline=None, current=None, machines=(), review=None, output=None, survival=False, check=False):
    folder = staged_run('gameTestServer')
    baseline = baseline or folder / 'routes-before.json'
    current = current or folder / 'routes-after.json'
    if output:
        sources = {path.resolve() for path in (baseline, current, review) if path}
        for folder in (baseline, current):
            if folder.is_dir():
                sources.update((folder / name).resolve() for name in (
                    'supply-graph.json', 'supply-survival.json', 'supply-costs.json', 'routes-context.json'))
        if output.resolve() in sources:
            raise ValueError('Use a separate output file for the comparison')
    before, after = snapshot(baseline, machines), snapshot(current, machines)
    old, new = before['routes'], after['routes']
    if not old and not new:
        raise ValueError(f'No routes for {machines}')
    diff = delta(before, after)
    print(f'GT production: {len(old)} -> {len(new)} routes, {len(diff["changed"])} changed, '
          f'{len(diff["added"])} new IDs, {len(diff["removed"])} missing IDs')
    if output or review or survival:
        decisions = review_routes(old, new, read(review) if review else {})
        summary = decisions['summary']
        print(f'Reviewed {summary["reviewed"]}/{len(old)}, replaced {summary["replaced"]}/{len(old)}, '
              f'{summary["counts"]["retired"]} retired, {summary["counts"]["unresolved"]} unresolved, '
              f'{len(decisions["additions"])} confirmed additions')
        report = dict(machines=sorted(set(machines)), baseline=before, current=after, changes=diff, review=decisions)
        if survival:
            from audit.activities import build
            report['survival'] = progression(new, build(), PACK / 'config/ftbquests/quests/chapters')
            reachable = sum(row['tier'] is not None for row in report['survival'].values())
            print(f'Survival reaches {reachable}/{len(report["survival"])} current recipes including copies')
        if output:
            with replacing(output) as pending, pending.open('w', newline='\n') as stream:
                json.dump(report, stream, sort_keys=True, indent=2)
                stream.write('\n')
    if check:
        check_reload(diff)
