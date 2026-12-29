# SPDX-License-Identifier: MIT
"""Attribute live parent IDs to the chemistry loaders in each installation, including the pre-catalog pack."""
import re
from collections import Counter, defaultdict
from functools import cache
from subprocess import CalledProcessError

from audit.graph import CORE, GT
from workspace import ROOT, git

ADDON = 'gregtech_chemistry:'
MODERN = ROOT / 'mods/gregtech-modern'
CHEMISTRY = ROOT / 'mods/gregtech-chemistry'
GT_SOURCES = 'src/main/java/com/gregtechceu/gtceu/'
LOADERS = 'src/main/java/cc/aoii/chemistry/recipe/'
CORE_LOADERS = 'core/src/main/java/dev/gtoceum/core/data/recipe/'
COMPACT = {'retort', 'evaporator', 'filter_press', 'compact_gas_compressor'}
# A few named chemistry jobs use ordinary equipment. Other uses are outside the automatic scope.
SHARED = {'assembler', 'macerator', 'wiremill', 'fluid_solidifier', 'arc_furnace'}
# These supplies were Core jobs before standalone Chemistry acquired the same production paths.
SUPPLIES = {'arc_furnace/anthracene', 'arc_furnace/titaniumdioxide_nanotube', 'assembler/catalyst_base'}

# Exact generated families in GT8's DecompositionRecipeHandler, MaterialRecipeHandler and OreRecipeHandler.
GENERATED = re.compile(
    r'electrolyzer/decomposition_electrolyzing_.+|centrifuge/decomposition_centrifuging_.+|'
    r'autoclave/autoclave_.+_(?:water|distilled)|vacuum_freezer/cool_hot_.+_ingot|'
    r'thermal_centrifuge/centrifuge_.+_(?:crushed|purified)_ore_to_refined_ore|'
    r'chemical_bath/bathe_.+_crushed_ore_to_purified_ore|centrifuge/centrifuge_.+_(?:dirty|pure)_dust_to_dust|'
    r'electromagnetic_separator/separate_.+_pure_dust_to_dust|sifter/sift_.+_purified_ore_to_gems')
RESIN = re.compile(r'(?:large_chemical_reactor|laser_engraver|dimensional_focus_engraving_array)/'
                   r'make_extraction_nano_resin_\d+')
BUILDER = re.compile(r'(\w+_RECIPES)\.recipeBuilder\("([a-z0-9_./-]+)"(\)|\s*\+)')
BOOK = re.compile(r'book\.recipe\((\w+_RECIPES), "([a-z0-9_./-]+)"(\)|\s*\+)')
CORE_BUILDER = re.compile(r'(\w+_RECIPES)\.recipeBuilder\(CoreRecipes\.id\("([a-z0-9_./-]+)"(\))')


def source(project, revision, path):
    if revision:
        return git('show', revision + ':' + path, project=project)
    return (project / path).read_text()


def calls(project, revision, *paths):
    if revision:
        lines = git('grep', '-E', r'\.recipeBuilder\(|book\.recipe\(', revision, '--', *paths,
                    project=project).splitlines()
    else:
        files = []
        for path in paths:
            target = project / path
            if target.is_dir():
                files.extend(sorted(target.rglob('*.java')))
            elif target.exists():
                files.append(target)
        lines = (f'{file.name}:{line}' for file in files for line in file.read_text().splitlines()
                 if '.recipeBuilder(' in line or 'book.recipe(' in line)
    # SeparationRecipes, for example, keeps a disabled seed oil recipe in its comments.
    return '\n'.join(line for line in lines if not line.partition('.java:')[2].lstrip().startswith(('//', '/*', '*')))


class Ids:
    """Only exact machine/path pairs and the literal prefixes of actual loader loops."""
    def __init__(self, text, pattern, types):
        self.paths, prefixes = set(), set()
        for field, name, end in pattern.findall(text):
            key = types[field] + '/' + name
            (self.paths if end == ')' else prefixes).add(key)
        self.prefixes = tuple(sorted(prefixes))

    def __contains__(self, key):
        return key in self.paths or key.startswith(self.prefixes)


@cache
def inventory(revision):
    """Read Git objects without checking out an old tree. Include edits in working-tree exports."""
    gt = addon = None
    try:
        if revision:
            pins = git('ls-tree', revision, '--', 'mods/gregtech-modern', 'mods/gregtech-chemistry')
            refs = {path: commit for _, kind, commit, path in (line.split() for line in pins.splitlines())
                    if kind == 'commit'}
            gt, addon = refs['mods/gregtech-modern'], refs['mods/gregtech-chemistry']
        types = dict(re.findall(r'GTRecipeTypeEntry\s+(\w+)\s*=\s*REGISTRATE\s*\.recipeType\("(\w+)"',
                                source(MODERN, gt, GT_SOURCES + 'common/data/GTRecipeTypes.java')))
        processes = dict(re.findall(r'(?m)^    (\w+)\("(\w+)"',
                                    source(CHEMISTRY, addon, LOADERS + 'ChemicalProcess.java')))
        types.update((field + '_RECIPES', path) for field, path in processes.items())
        core_types = source(ROOT, revision, 'core/src/main/java/dev/gtoceum/core/common/data/GTORecipeTypes.java')
        types.update(re.findall(r'GTRecipeTypeEntry\s+(\w+)\s*=\s*register\("(\w+)"', core_types))
        native = calls(MODERN, gt, GT_SOURCES + 'data/recipe/serialized/chemistry')
        chemistry = calls(CHEMISTRY, addon, LOADERS)
        industrial = '\n'.join(line for line in chemistry.splitlines() if 'StandaloneProcessing.java:' not in line)
        # Include the residual pack-only portions of the mixed process loaders, including those since retired.
        converter = source(ROOT, revision, 'scripts/port/chemistry.py')
        processes_block = converter.partition('PROCESSES = {')[2].partition('}')[0]
        loaders = set(re.findall(r"(?m)^    '([\w/]+\.java)': '\w+',", processes_block))
        if not loaders or not processes:
            raise ValueError('Missing Chemistry process or loader definitions')
        # These were Core-only at the memo revision, before they joined the shared converter.
        loaders.update(('classified/Vacuum.java', 'classified/VacuumDrying.java',
                        'classified/FlotatingBeneficiation.java'))
        core = calls(ROOT, revision, *(CORE_LOADERS + path for path in sorted(loaders)))
        ids = dict(gt8=Ids(native, BUILDER, types), base=Ids(chemistry, BUILDER, types),
                   industrial=Ids(industrial, BOOK, types), core=Ids(core, CORE_BUILDER, types))
    except (KeyError, CalledProcessError, FileNotFoundError) as error:
        raise ValueError(f'Check the pack and submodule sources for {revision or "the working tree"}: {error}') from error
    machines = {key.split('/')[0] for group in ids.values() for key in group.paths} - SHARED
    refs = dict(pack=revision, gt8=gt, chemistry=addon) if revision else dict(pack='working tree')
    return ids, set(processes.values()), machines, refs


def classify(path, row, installed, ids, processes, machines):
    namespace, _, key = path.rpartition(':')
    namespace = namespace + ':' if namespace else CORE
    machine = row['recipe']['machine'].split(':')[-1]
    if key.partition('/')[0] != machine:
        return 'pending'
    if machine == 'electrochemical_deposition':
        return 'halfCell'
    if row.get('reaction'):
        return 'base' if namespace == GT or machine in COMPACT else 'industrial'
    if namespace in (ADDON, CORE):
        # Both parts handlers name each supported dust at runtime. Avoid picking up unrelated catalyst crafts.
        # Core's item binding resolves to the addon base even for a Core recipe ID.
        catalyst = machine == 'assembler' and key.endswith('_catalyst') and any(
            ADDON + 'catalyst_base' in entry['choices'] for entry in row['recipe']['inputs'])
        if key in SUPPLIES or catalyst:
            return 'industrial' if namespace == ADDON else 'core'
    if namespace == ADDON and machine == 'assembler' and key not in ids['industrial']:
        return 'equipment'
    if namespace == GT:
        owner = 'base' if installed else 'gt8'
        if key in ids[owner]:
            return owner
        if GENERATED.fullmatch(key):
            return 'material'
        # The recycling loader uses extract_<input item path>. Leave mismatched IDs for inspection.
        inputs = row['recipe']['inputs']
        if key.startswith('extractor/extract_') and len(inputs) == 1 and any(
                key == 'extractor/extract_' + item.split(':')[-1] for item in inputs[0]['choices']):
            return 'recycling'
    elif namespace in (ADDON, CORE):
        if key in ids['industrial'] or RESIN.fullmatch(key):
            return 'industrial'
        if namespace == CORE and key in ids['base']:
            return 'override'
        if namespace == CORE and key in ids['core']:
            return 'core'
        if machine in processes:
            return 'process'
    if machine in machines or machine in processes or namespace == ADDON:
        return 'pending'
    return 'outside'


def scope(data, decisions):
    routes, context = data['routes'], data['context']
    mods = context.get('mods', {})
    if not isinstance(mods, dict) or 'gtceu' not in mods:
        raise ValueError('Chemistry scoping needs the loaded mods in the snapshot context')
    revision = context.get('revision', '')
    # The historical harness is a test-only overlay on the memo revision.
    if re.fullmatch('ae752d34[0-9a-f]*(?:-dirty)?', revision):
        revision = 'ae752d34'
    elif not re.fullmatch('[0-9a-f]{8,40}', revision):
        if not re.fullmatch('[0-9a-f]{8,40}-dirty', revision):
            raise ValueError('Chemistry scoping needs the pack Git revision in the snapshot context')
        revision = None
    if not isinstance(decisions, dict) or decisions.keys() - routes.keys():
        raise ValueError('Scope decisions must refer to active parent routes on this side')
    ids, processes, machines, refs = inventory(revision)
    groups, pending, excluded, outside = defaultdict(list), defaultdict(list), defaultdict(list), Counter()
    aliases = defaultdict(list)
    included = {}
    for path, row in sorted(routes.items()):
        group = classify(path, row, 'gregtech_chemistry' in mods, ids, processes, machines)
        if path in decisions:
            choice = decisions[path]
            if (not isinstance(choice, dict) or choice.keys() != {'include', 'note'}
                    or not isinstance(choice['include'], bool) or not isinstance(choice['note'], str)
                    or not choice['note'].strip()):
                raise ValueError(f'Give a boolean include and a review note for {path}')
            group = 'manual' if choice['include'] else 'reviewed'
        if group == 'pending':
            pending[row['recipe']['machine']].append(path)
        elif group in ('halfCell', 'equipment', 'recycling', 'reviewed'):
            excluded[group].append(path)
        elif group == 'outside':
            outside[row['recipe']['machine']] += 1
        else:
            included[path] = row
            groups[group].append(path)
            aliases[path.rpartition(':')[2]].append(path)
    counts = dict(total=len(routes), included=len(included), pending=sum(map(len, pending.values())),
                  excluded=sum(map(len, excluded.values())), outside=outside.total())
    data['scope'] = dict(counts=counts, sources=refs, groups=groups, pending=pending, excluded=excluded,
                         overlaps={name: ids for name, ids in aliases.items() if len(ids) > 1},
                         outside=outside, decisions=decisions)
    data['routes'] = included
