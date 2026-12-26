# SPDX-License-Identifier: MIT
"""Port the 36 ore material declarations from the LGPL revision. Mineralogy owns its deposit data."""
import json
import re
from functools import cache
from subprocess import CalledProcessError

from port.common import GTOCORE, Outputs
from port.java import snake
from port.materials import DECLARATION, port_common, port_materials
from workspace import ROOT, git

# Never read the working tree or the pack's current reference here. That revision has different license terms.
REVISION = '4c4e354d2287be04f1f9ebe92234f104ac60ba3c'
ADDON = ROOT / 'mods/gregtech-mineralogy'
MOD_ID = 'gregtech_mineralogy'
JAVA = ADDON / 'src/main/java/cc/aoii/mineralogy/gto'
RESOURCES = ADDON / 'src/main/resources'
CATALOG = ADDON / 'src/main/catalog'
PROFILES = ('overworld', 'stellaris', 'alfheim', 'ancient_world')


@cache
def resource_paths():
    return json.loads((ADDON / 'gradle/resource-paths.json').read_text(encoding='utf-8'))


def packaged_path(path):
    """Resolve a server JSON file just as Mineralogy's processResources does."""
    key = path.relative_to(RESOURCES).with_suffix('').as_posix()
    routes = resource_paths()
    packs = [name for name, roots in routes['packs'].items()
             if any(key == root or key.startswith(root + '/') for root in roots)]
    if len(packs) > 1:
        raise ValueError(f'Conflicting packs for {key}: {packs}')
    prefix = f'gtoceum/{packs[0]}/' if packs else ''
    for pattern, target in routes['paths'].items():
        if match := re.fullmatch(pattern, key):
            # The build uses Java's $1, $2 syntax for captured path components.
            return prefix + 'data/' + match.expand(target.replace('$', '\\')) + '.json'
    raise ValueError(f'No Mineralogy resource path for {key}')


def server_data():
    """Index Mineralogy's authored server files by the paths Gradle gives them in the JAR."""
    files = {}
    for source in RESOURCES.rglob('*.json'):
        if source.is_relative_to(RESOURCES / 'assets'):
            continue
        target = packaged_path(source)
        if target in files:
            raise ValueError(f'{source} and {files[target]} both provide {target}')
        files[target] = source
    return files


@cache
def original(file):
    try:
        return git('show', f'{REVISION}:src/main/java/com/gtocore/{file}', project=GTOCORE)
    except (CalledProcessError, FileNotFoundError) as error:
        raise ValueError(f'Mineralogy needs GTOCore-Main history through {REVISION} in {GTOCORE}') from error


def outputs():
    return Outputs('gtoceum', root=ADDON, records=ADDON / 'scripts')


# Ore identities only. Mining machines and meteorites use the same substitutions as natural deposits.
ORE_REPLACEMENTS = {'Tungstate': 'wolframite', 'TricalciumPhosphate': 'phosphorite'}
VEIN_NAMES = {'sheldonite': 'cooperite', 'saltpeter': 'niter'}


def rename_vein_essences(text):
    """Keep the item ID, Java field, recipes and tags in sync with the deposit name."""
    for source, target in VEIN_NAMES.items():
        text = text.replace(source + '_vein', target + '_vein')
        text = text.replace(source.upper() + '_VEIN', target.upper() + '_VEIN')
    return text


def definition(name, magic, body):
    """Convert the ore builder to GT8 without linking the addon to Core or its translated names."""
    rarity = re.search(r'\.rarity\((Rarity\.\w+)\)', body)
    temp = re.search(r'\.temp\((\d+)\)', body)
    options = ''
    if rarity or temp:
        options = f'{rarity[1] if rarity else "null"}, {temp[1] if temp else "0"}, '
        body = re.sub(r'\n +\.(?:rarity|temp)\([^)]+\)', '', body)
    if magic:
        body = '\n                .flags(MAGICAL)' + body
    body = body.replace('.addOreByproducts(', '.oreByproducts(')
    body = body.replace('.fluidPipeProperties(100000, 100000, true, true, true)',
                        '.fluidPipeProperties(100000, 100000, true, true, true, true)')
    body = re.sub(r'\bGTOElements\.(\w+)', lambda m: f'inputs.element("{m[1].lower()}")', body)
    body = re.sub(r'\b(Adamantine|Etrium|PerditioCrystal|InfusedGold)\b',
                  lambda m: f'inputs.material("{snake(m[0])}")', body)
    body = body.replace('.iconSet(ENDERITE)', '.iconSet(inputs.enderite())')
    for flag, key in [('GENERATE_NANITES', 'nanites'), ('GENERATE_CURVED_PLATE', 'curvedPlate'),
                      ('GENERATE_COMPONENT', 'component'), ('DISABLE_GEM_RECIPES', 'disableGemRecipes')]:
        body = re.sub(rf'\b(?:GTOMaterialFlags\.)?{flag}\b', f'inputs.{key}()', body)
    if 'GTOElements' in body or 'GTOMaterial' in body:
        raise ValueError(f'Review unbound pack reference in {name}')
    return f'    {name.upper()}({options}(b, inputs) -> b{body})'


def ore_definitions():
    definitions = {}
    for file in ('MagicMaterial', 'MaterialA'):
        text = port_materials(port_common(original(f'common/data/material/{file}.java')))
        for match in DECLARATION.finditer(text):
            _, field, method, name, _, body = match.groups()
            if '.ore(' in body:
                if name in definitions:
                    raise ValueError(f'Duplicate ore material {name}')
                definitions[name] = field, definition(name, method == 'magicMaterial', body)
    if len(definitions) != 36:
        raise ValueError(f'Expected 36 ore materials, found {len(definitions)}')
    return definitions


def generated_section(path, content, indent):
    prefix, rest = path.read_text().split('// BEGIN port-mineralogy\n')
    _, suffix = rest.split('// END port-mineralogy')
    return prefix + '// BEGIN port-mineralogy\n' + content + '\n' + ' ' * indent + '// END port-mineralogy' + suffix


def catalog():
    out = outputs()
    definitions = ore_definitions()
    constants = ',\n\n'.join(value for _, value in definitions.values()) + ';'
    path = JAVA / 'OreMaterial.java'
    out.pending[path.relative_to(ADDON).as_posix()] = generated_section(path, constants, 4)
    return out, definitions


def check_catalog(out):
    if out.previous != out.written:
        changed = sorted(out.previous ^ out.written)
        raise ValueError(f'Mineralogy manifest differs by {len(changed)} files, starting with {changed[0]}')
    for name, content in out.pending.items():
        if (ADDON / name).read_text() != content:
            raise ValueError(f'{name} differs from port-mineralogy')


def port(check=False):
    out, definitions = catalog()
    if check:
        check_catalog(out)
    else:
        out.close()
    print(f'{len(definitions)} ore material declarations in OreMaterial.java')
