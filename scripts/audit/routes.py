# SPDX-License-Identifier: MIT
"""Compare active production, keeping native copies with their parent and review decisions separate from matches."""
import json
from collections import Counter, defaultdict

from audit.graph import GT, TIERS, UNLIMITED, constraints, resolve, tier_voltage
from workspace import PACK, digest, replacing, staged_run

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
    # Older exports did not observe Core charge energy or discharge power. Never infer one from the other.
    for key in ('convertedEnergy', 'outputEUPerTick'):
        if key in row and (type(row[key]) is not int or row[key] <= 0):
            raise ValueError(f'Invalid {key} for {recipe["machine"]}')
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
            or any(tower.get(key) != cut.get(key) for key in ('waitForOutputs', 'convertedEnergy', 'outputEUPerTick'))):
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
                            for k in ('conditions', 'reaction', 'direction', 'special', 'steel', 'waitForOutputs',
                                      'convertedEnergy', 'outputEUPerTick'))):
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
        inactive = {}
        for path, row in list(routes.items()):
            normalize(row)
            indexed = row.pop('indexed', True)
            if not isinstance(indexed, bool):
                raise ValueError(f'Invalid lookup status for {path} in {source}')
            if not indexed:
                inactive[path] = routes.pop(path)
        # If only the small reactor failed insertion, its surviving large sibling is a real parent.
        if inactive:
            data['inactive'] = {key: row for key, row in inactive.items()
                                if not machines or row['recipe']['machine'] in machines}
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
    result = dict(context=context, changed=changed, added=sorted(new.keys() - old), removed=sorted(old.keys() - new))
    if inactive := differences(before.get('inactive', {}), after.get('inactive', {})):
        result['inactive'] = inactive
    return result


def signature(row):
    # Suggestions can survive a renamed ID or a new batch size. They never supply a disposition.
    recipe = row['recipe']
    feeds = sorted(tuple(a['choices']) for a in recipe['inputs'] if a['chance'])
    products = sorted(tuple(a['choices']) for a in recipe['outputs'])
    if feeds and products and all(feeds) and all(products):
        return recipe['machine'], tuple(feeds), tuple(products)


def coverage(rows, keys):
    counts = Counter(dict.fromkeys(DISPOSITIONS, 0))
    counts.update(rows[key]['disposition'] for key in keys)
    total = len(keys)
    reviewed = total - counts['unresolved']
    replaced = sum(counts[name] for name in REPLACEMENTS)
    return dict(total=total, counts=counts, reviewed=reviewed, replaced=replaced,
                reviewProgress=reviewed / total if total else None, coverage=replaced / total if total else None)


def review_routes(old, new, review, groups=None):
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
    summary = coverage(rows, old)
    if groups is not None:
        summary['groups'] = {name: coverage(rows, paths) for name, paths in groups.items()}
    return dict(summary=summary, rows=rows, additions=sorted(additions),
                unassigned=sorted(new.keys() - targets - set(additions)))


def explain_limits(pending, graph, result):
    """Lift only the tier ceiling. Keep the same sources, hosts, research and paired operations."""
    witnesses = {}
    known, completed = resolve(graph, UNLIMITED, external=False, witnesses=witnesses)
    for path in pending:
        if path in completed:
            result[path]['limit'] = dict(aboveMax=True, sources={key: known[key] for key in witnesses[path]})
        else:
            result[path]['limit'] = dict(aboveMax=False)
    # An electrode can be represented solely by paired operations. Its own input list
    # cannot explain a missing partner, so only report unmet groups for direct edges.
    for edge in graph['recipes']:
        path = edge['path']
        if path in pending and path not in completed:
            result[path]['limit']['unmet'] = [group for group in constraints(graph, edge, UNLIMITED)
                                              if not any(key in known for key in group)]


def progression(routes, graph, chapters):
    """Find the first tier that can supply each job, including its reusable inputs, host and stations."""
    pending = dict(routes)
    for row in routes.values():
        pending.update(row.get('copies', {}))
    quests = defaultdict(set)
    for chapter in sorted(chapters.glob('*.json5')):
        if chapter.stem in ('machines', 'circuits'):
            continue  # The catalogs have a page for everything, whether the quest lines need it or not.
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
    if pending:
        explain_limits(pending, graph, result)
    return result


def check_reload(diff):
    if any(diff.values()):
        sample = {key: sorted(value)[:5] for key, value in diff.items() if value}
        raise ValueError(f'Production changed across reload: {sample}')


def access_changes(previous, current, review):
    """Compare each reviewed successor separately. Do not guess a match from a similar name or feed."""
    changes = {}
    for path, row in review['rows'].items():
        old = previous[path]['tier']
        for key in row['to']:
            new = current[key]['tier']
            if old == new:
                continue
            if old is None or new is None:
                reason = 'lost' if new is None else 'gained'
            else:
                reason = 'earlier' if TIERS.index(new) < TIERS.index(old) else 'later'
            changes.setdefault(path, {})[key] = dict(before=old, after=new, change=reason)
    return changes


def audit_routes(baseline=None, current=None, machines=(), review=None, output=None, survival=False, check=False,
                 chemistry=False, baseline_pack=None):
    folder = staged_run('gameTestServer')
    chapters = 'config/ftbquests/quests/chapters'
    previous = folder
    if baseline_pack:
        index = baseline_pack / 'pack/index.toml'
        if not index.is_file() or not (index.parent / chapters).is_dir():
            raise ValueError(f'Expected a pack checkout with an index and quest chapters at {baseline_pack}')
        previous = baseline_pack / 'local/pack-runs' / digest(index) / 'gameTestServer'
        survival = True
    baseline = baseline or previous / 'routes-before.json'
    current = current or folder / 'routes-after.json'
    if output:
        sources = {path.resolve() for path in (baseline, current, review) if path}
        folders = [path for path in (baseline, current) if path.is_dir()]
        if survival:
            folders.extend((folder, previous))
        for export in folders:
            sources.update((export / name).resolve() for name in (
                'supply-graph.json', 'supply-survival.json', 'supply-costs.json', 'supply-scans.json', 'routes-context.json'))
        if output.resolve() in sources:
            raise ValueError('Use a separate output file for the comparison')
    before, after = snapshot(baseline, machines), snapshot(current, machines)
    if not before['routes'] and not after['routes']:
        raise ValueError(f'No routes for {machines}')
    choices = read(review) if review else {}
    if chemistry:
        from audit.chemistry import scope
        if not isinstance(choices, dict):
            raise ValueError('Expected a review object')
        manual = choices.pop('scope', {})
        if not isinstance(manual, dict) or manual.keys() - {'baseline', 'current'}:
            raise ValueError('Scope decisions must be keyed by baseline or current')
        for side, data in (('baseline', before), ('current', after)):
            scope(data, manual.get(side, {}))
            counts = data['scope']['counts']
            print(f'Chemistry {side}: {counts["included"]}/{counts["total"]} parents in scope, '
                  f'{counts["pending"]} unclassified, {counts["excluded"]} excluded, {counts["outside"]} outside')
    old, new = before['routes'], after['routes']
    diff = delta(before, after)
    print(f'GT production: {len(old)} -> {len(new)} routes, {len(diff["changed"])} changed, '
          f'{len(diff["added"])} new IDs, {len(diff["removed"])} missing IDs')
    if output or review or survival or chemistry:
        decisions = review_routes(old, new, choices, before['scope']['groups'] if chemistry else None)
        summary = decisions['summary']
        print(f'Reviewed {summary["reviewed"]}/{len(old)}, replaced {summary["replaced"]}/{len(old)}, '
              f'{summary["counts"]["retired"]} retired, {summary["counts"]["unresolved"]} unresolved, '
              f'{len(decisions["additions"])} confirmed additions')
        for name, group in sorted(summary.get('groups', {}).items()):
            print(f'  {name}: {group["reviewed"]}/{group["total"]} reviewed, {group["replaced"]} replaced')
        report = dict(machines=sorted(set(machines)), baseline=before, current=after, changes=diff, review=decisions)
        if survival:
            from audit.activities import build
            report['survival'] = progression(new, build(), PACK / chapters)
            reachable = sum(row['tier'] is not None for row in report['survival'].values())
            print(f'Survival reaches {reachable}/{len(report["survival"])} current recipes including copies')
            limits = [row['limit'] for row in report['survival'].values() if row['tier'] is None]
            if limits:
                above = sum(limit['aboveMax'] for limit in limits)
                print(f'Above MAX: {above}. Still blocked without a voltage ceiling: {len(limits) - above}')
            if baseline_pack:
                evidence = progression(old, build(previous), baseline_pack / 'pack' / chapters)
                report['baselineSurvival'] = evidence
                report['accessChanges'] = access_changes(evidence, report['survival'], decisions)
                moves = Counter(change['change'] for targets in report['accessChanges'].values()
                                for change in targets.values())
                print(f'Historical survival reaches {sum(row["tier"] is not None for row in evidence.values())}'
                      f'/{len(evidence)} recipes including copies. Reviewed access changes: {dict(sorted(moves.items()))}')
        if output:
            with replacing(output) as pending, pending.open('w', newline='\n') as stream:
                json.dump(report, stream, sort_keys=True, indent=2)
                stream.write('\n')
    if check:
        check_reload(diff)
