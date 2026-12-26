# SPDX-License-Identifier: MIT
"""Compares the GTO edition of GregTech Modern with our port of it, the 26.1.2-gto branch.

README.md explains how to get the dumps that this reads. Every difference between the GTO edition and the port is
classified against GregTech Modern 1.7.0, where the GTO edition branched:

- gto: the GTO edition changed it and the port still has 1.7.0's. Port it.
- upstream: GregTech Modern changed it after 1.7.0 and the GTO edition did not. Decide whether to keep that.
- both: both changed it, differently.
- new: 1.7.0 does not have it.

What only differs because of Minecraft 26.1 counts as the same: forge: tags are c: tags, molten fluids have lost their
molten_ prefix, and a tag ingredient matches an item ingredient when the port's tag holds the item.
"""
import json
import re
from collections import Counter, defaultdict
from typing import NamedTuple

from workspace import LOCAL, ROOT, write_changed

DUMPS = LOCAL / 'parity'
PORT = ROOT / 'mods/gregtech-modern/build/parity'
REPORT = DUMPS / 'report.md'
CLASSES = ['gto', 'both', 'new', 'upstream']
ENTRIES = ['item_inputs', 'item_outputs', 'fluid_inputs', 'fluid_outputs']
FIELDS = ['duration', 'eut', *ENTRIES, 'data', 'conditions', 'other']
# Words that GregTech Modern changed in IDs after 1.7.0. An old ID stands for the new one if the port has that.
RENAMES = {'uranium': 'uranium_238', 'plutonium': 'plutonium_239', 'granite_red': 'red_granite',
           'oil_heavy': 'heavy_oil', 'oil_light': 'light_oil', 'oil_medium': 'raw_oil',
           'buzz_saw_blade': 'buzzsaw_blade', '1_x_': '1x_'}


class Dumps(NamedTuple):
    """The same part of the three dumps, or a value of it."""
    base: object
    gto: object
    port: object

    def part(self, name):
        return Dumps(*(dump.get(name, {}) for dump in self))


def load(folder):
    if not folder.is_dir():
        raise ValueError(f'No dump in {folder}. scripts/parity/README.md explains how to make it.')
    return {path.stem: json.loads(path.read_text()) for path in folder.glob('*.json')}


def renamed(name):
    for old, new in RENAMES.items():
        name = re.sub(rf'(?<![a-z0-9]){old}(?![a-z0-9])', new, name)
    return name


class Normalizer:
    """Writes the ingredients of the 1.20.1 builds as Minecraft 26.1 names them."""

    def __init__(self, dumps):
        registries = dumps.part('registries')
        old, port = registries.gto, registries.port
        objects = {*port.get('item', []), *port.get('block', [])}
        self.items = {name: renamed(name) for name in [*old.get('item', []), *old.get('block', [])]
                      if name not in objects and renamed(name) in objects}
        # The fluids of 1.7.0 come second, and also those that still exist under a name with molten_ in the port.
        self.fluids = self.new_fluids(set(old.get('fluid', [])) - set(port.get('fluid', [])), port)
        self.fluids |= self.new_fluids(set(registries.base.get('fluid', [])) - self.fluids.keys(), port)
        tags = dumps.port.get('tags', {})
        self.tags = {name: set(values) for kind in ('item', 'fluid') for name, values in tags.get(kind, {}).items()}

    @staticmethod
    def new_fluids(names, port):
        fluids = set(port.get('fluid', []))
        found = {}
        for name in names:
            namespace, path = name.split(':', 1)
            for candidate in (path.removeprefix('molten_'), renamed(path)):
                if f'{namespace}:{candidate}' in fluids:
                    found[name] = f'{namespace}:{candidate}'
        return found

    def entry(self, text):
        text = text.replace('#forge:', '#c:')
        for kind, names in ('fluid', self.fluids), ('item', self.items):
            match = re.match(rf'{kind}:([\w.-]+:[\w/.-]+)(.*)', text)
            if match and match[1] in names:
                text = f'{kind}:{names[match[1]]}{match[2]}'
        return renamed(text) if text.startswith('#') else text

    def recipe(self, recipe, old):
        """A recipe with its data reduced to numbers, from one of the old builds or the port."""
        return recipe | {
            field: [entry | {'i': self.entry(entry['i']) if old else entry['i']} for entry in recipe[field]]
            for field in ENTRIES
        } | {
            'data': {key: int(value) for key, value in re.findall(r'(\w+)\W{1,3}(-?\d+)', recipe.get('data') or '')},
            'conditions': len(recipe.get('conditions', [])),
            'other': sorted(recipe.get('other', {})),
        }

    def same_entry(self, first, second):
        if first == second:
            return True
        for item, tag in (first, second), (second, first):
            if tag.startswith('#') and item.split(':', 1)[0] in ('item', 'fluid'):
                name = re.match(r'[\w.-]+:[\w/.-]+', item.split(':', 1)[1])
                if name and name[0] in self.tags.get(tag, ()):
                    return True
        return False

    def same(self, field, first, second):
        """Whether two values of a recipe's field mean the same. GTO has reordered some outputs."""
        if field not in ENTRIES:
            return first == second
        rest = list(second)
        for entry in first:
            match = next((other for other in rest if self.same_entry(entry['i'], other['i'])
                          and entry['n'] == other['n'] and entry.get('chance') == other.get('chance')), None)
            if match is None:
                return False
            rest.remove(match)
        return not rest


# The report ----------------------------------------------------------------------------------------------------------

def classify(gto_same, port_same):
    """The class of a difference, from whether each side still has the value of 1.7.0."""
    return 'both' if gto_same == port_same else 'upstream' if gto_same else 'gto'


def listed(names):
    return ', '.join(f'`{name}`' for name in sorted(names)) or 'none'


def added_and_removed(title, dumps):
    base, gto, port = map(set, dumps)
    lines = ['', f'### {title}', '']
    for name, meaning, names in [
            ('gto added', 'in GTO, not in 1.7.0 or the port', gto - base - port),
            ('gto removed', 'in 1.7.0 and the port, not in GTO', (base & port) - gto),
            ('upstream added', 'only in the port', port - base - gto),
            ('upstream removed', 'in 1.7.0 and GTO, not in the port', (base & gto) - port)]:
        lines.append(f'- **{name}** ({meaning}; {len(names)}): {listed(names)}')
    if both := (gto & port) - base:
        lines.append(f'- in GTO and the port but not 1.7.0 ({len(both)}): {listed(both)}')
    return lines


def table(*columns):
    return ['', f'| {" | ".join(columns)} |', '| --- ' * len(columns) + '|']


def registries(dumps, normalizer):
    lines = ['## Registries']
    parts = dumps.part('registries')
    for name in sorted(parts.gto.keys() | parts.port.keys()):
        entries = Dumps(*(part.get(name, []) for part in parts))
        if name == 'fluid':
            entries = Dumps(*({normalizer.fluids.get(fluid, fluid) for fluid in part} for part in entries))
        lines += added_and_removed(name, entries)
    return lines


def machines(dumps):
    parts = dumps.part('machines')
    lines = ['', '## Machines', *added_and_removed('Machine definitions', parts), '',
             'Common machines that differ:', '']
    for name in sorted(parts.gto.keys() & parts.port.keys()):
        base, gto, port = (part.get(name) for part in parts)
        if gto != port:
            kind = classify(base == gto, base == port) if base else 'new'
            lines.append(f'- `{name}` ({kind}): GTO {json.dumps(gto)}, port {json.dumps(port)}')
    return lines


def by_name(left, right):
    """{left: right} of the recipes with the same or a renamed ID."""
    pairs = {name: name for name in left.keys() & right.keys()}
    for name in left.keys() - right.keys():
        if renamed(name) in right and renamed(name) not in left:
            pairs[name] = renamed(name)
    return pairs


def matched(left, right):
    """{left: right} of the recipes that are the same one: by ID, and the others by type and outputs if only one
    recipe on each side has them."""
    def rest(recipes, taken):
        signatures = defaultdict(list)
        for name in recipes.keys() - taken:
            recipe = recipes[name]
            outputs = sorted(re.sub('^#.*', '#', entry['i'])
                             for entry in recipe['item_outputs'] + recipe['fluid_outputs'])
            signatures[recipe['type'], tuple(outputs)].append(name)
        return {signature: names[0] for signature, names in signatures.items() if len(names) == 1}

    pairs = by_name(left, right)
    ours, theirs = rest(left, pairs.keys()), rest(right, set(pairs.values()))
    return pairs | {ours[signature]: theirs[signature] for signature in ours.keys() & theirs.keys()}


def only_in(title, names, recipes, origin):
    counts = Counter((recipes[name]['type'], origin(name)) for name in names)
    lines = ['', f'### {title}', *table('Type', 'Class', 'Count', 'Examples')]
    for (kind, group), count in sorted(counts.items(), key=lambda entry: (-entry[1], entry[0])):
        examples = sorted(name for name in names if recipes[name]['type'] == kind and origin(name) == group)[:3]
        lines.append(f'| `{kind}` | {group} | {count} | {listed(examples)} |')
    return lines


def shown(field, value):
    if field not in ENTRIES:
        return json.dumps(value)[:120]
    return ', '.join(f'{entry["n"]}×{entry["i"][:70]}{f" @{entry["chance"]}" if "chance" in entry else ""}'
                     for entry in value) or '∅'


def by_class(differences):
    """The entries of {(…, class): list} in the order of the classes, the longest lists first."""
    return sorted(differences.items(), key=lambda entry: (CLASSES.index(entry[0][-1]), -len(entry[1]), entry[0]))


def recipes(dumps, normalizer):
    base, gto, port = (
        {name: normalizer.recipe(recipe, old) for name, recipe in part.items()}
        for part, old in zip(dumps.part('recipes'), (True, True, False)))
    pairs = matched(gto, port)
    from_base = {ours: name for name, ours in matched(base, gto).items()}
    kept = set(matched(base, port).values())
    only_gto, only_port = gto.keys() - pairs.keys(), port.keys() - set(pairs.values())
    lines = ['', '## Recipes', '',
             f'1.7.0 {len(base)}, GTO {len(gto)}, port {len(port)}. GTO and port matched: {len(pairs)} '
             f'({len(pairs) - len(gto.keys() & port.keys())} by renamed ID or by type and outputs). Renamed items: '
             f'{len(normalizer.items)}, molten fluids: {len(normalizer.fluids)}.',
             *only_in('Only in GTO', only_gto, gto,
                      lambda name: 'upstream removed' if name in from_base else 'gto added'),
             *only_in('Only in the port', only_port, port,
                      lambda name: 'gto removed' if name in kept else 'upstream added')]

    differences = defaultdict(list)
    for name, other in sorted(pairs.items()):
        ours, theirs, old = gto[name], port[other], base.get(from_base.get(name))
        if ours['type'] != theirs['type']:
            continue
        for field in FIELDS:
            if not normalizer.same(field, ours[field], theirs[field]):
                kind = classify(normalizer.same(field, old[field], ours[field]),
                                normalizer.same(field, old[field], theirs[field])) if old else 'new'
                differences[ours['type'], field, kind].append(
                    f'`{name}` {shown(field, ours[field])} → {shown(field, theirs[field])}')
    lines += ['', '### Differences in matched recipes',
              *table('Class', 'Type', 'Field', 'Count', 'Examples (GTO → port)')]
    for (kind, field, group), examples in by_class(differences):
        lines.append(f'| {group} | `{kind}` | {field} | {len(examples)} '
                     f'| {"; ".join(examples[:2]).replace("|", "/")} |')
    counts = Counter()
    for (_, _, group), examples in differences.items():
        counts[group] += len(examples)
    print(f'Recipes only in GTO: {len(only_gto)}. Only in the port: {len(only_port)}. Fields that differ: '
          + ', '.join(f'{counts[group]} {group}' for group in CLASSES))
    return lines


def flatten(value, path=''):
    """{path: value} of nested objects and lists."""
    if isinstance(value, dict):
        entries = ((f'{path}.{key}' if path else key, child) for key, child in value.items() if key != '$class')
    elif isinstance(value, list) and value and all(isinstance(child, (dict, list)) for child in value):
        entries = ((f'{path}[{index}]', child) for index, child in enumerate(value))
    else:
        return {path: json.dumps(value, sort_keys=True) if isinstance(value, (list, dict)) else value}
    return {key: leaf for path, child in entries for key, leaf in flatten(child, path).items()}


def materials(dumps, normalizer):
    parts = dumps.part('materials')
    differences = defaultdict(list)
    for name in sorted(parts.gto.keys() & parts.port.keys()):
        base, gto, port = (flatten(part.get(name, {})) for part in parts)
        for path in gto.keys() & port.keys():
            old, ours = (normalizer.entry(value) if isinstance(value, str) else value
                         for value in (base.get(path), gto[path]))
            if ours != port[path]:
                kind = classify(old == ours, old == port[path]) if path in base else 'new'
                differences[re.sub(r'\[\d+\]', '[]', path), kind].append(
                    (name, f'`{name}` {json.dumps(ours)[:50]} → {json.dumps(port[path])[:50]}'))
    lines = ['', '## Materials', *added_and_removed('Materials', parts), '',
             'Values that differ at paths present in both GTO and the port:',
             *table('Class', 'Path', 'Materials', 'Examples (GTO → port)')]
    for (path, group), examples in by_class(differences):
        text = '; '.join(example for _, example in sorted(examples)[:3])
        lines.append(f'| {group} | `{path}` | {len(examples)} | {text.replace("|", "/")} |')
    return lines


def config(dumps):
    base, gto, port = map(flatten, dumps.part('config'))
    lines = ['', '## Config', *added_and_removed('Options', (base, gto, port)),
             *table('Class', 'Option', '1.7.0', 'GTO', 'Port')]
    for path in sorted(gto.keys() & port.keys()):
        if gto[path] != port[path]:
            old = base.get(path)
            kind = classify(old == gto[path], old == port[path]) if path in base else 'new'
            lines.append(f'| {kind} | `{path}` | `{old}` | `{gto[path]}` | `{port[path]}` |')
    return lines


def compare():
    editions = sorted(DUMPS.glob('gto-*'))
    folders = Dumps(DUMPS / 'gtm-1.7.0', editions[-1] if editions else DUMPS / 'gto-<version>', PORT)
    dumps = Dumps(*map(load, folders))
    normalizer = Normalizer(dumps)
    names = [folder.relative_to(ROOT).as_posix() for folder in folders]
    write_changed(REPORT, '\n'.join([
        '# GTO edition parity report', '', '1.7.0: `{}`. GTO: `{}`. Port: `{}`.'.format(*names), '',
        'Classes: **gto**, the GTO edition changed it (port it); **upstream**, upstream changed it after 1.7.0 '
        '(decide); **both**, both changed it.', '',
        *registries(dumps, normalizer), *machines(dumps),
        '', '## Covers and recipe types', *added_and_removed('Covers', dumps.part('covers')),
        *added_and_removed('Recipe types', dumps.part('recipe_types')),
        *recipes(dumps, normalizer), *materials(dumps, normalizer), *config(dumps)]) + '\n')
    print(REPORT.relative_to(ROOT))
