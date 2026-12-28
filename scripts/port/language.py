# SPDX-License-Identifier: MIT
"""Writes core's language files, localization/gtoceum_core/{en_us,zh_cn}.json.

GTOCore keeps its texts in code: the calls that register materials carry the Chinese names, and data/lang has
addCNEN(key, Chinese, English) calls. The names of items, blocks, machines and recipe types come from GTOCore's
generated language files. The YAML texts that translations.py reads win over all of them. An English material name
follows GregTech Modern's rule (each word of the ID capitalized) unless GTOCore gives one.

The files hold texts of GTOCore, so they keep its license (see localization/README.md).
"""
import json
import re

from port import translations
from port.common import CORE_JAVA, GTO_GENERATED, GTO_JAVA, HERE, NAMESPACE
from port.java import string
from workspace import ROOT, write_changed

OUT = ROOT / 'localization/gtoceum_core'  # Core's build packs the JSON files into its JAR.
TEXT = r'("(?:[^"\\]|\\.)*")'
TIERS = ['ULV', 'LV', 'MV', 'HV', 'EV', 'IV', 'LuV', 'ZPM', 'UV', 'UHV', 'UEV', 'UIV', 'UXV', 'OpV', 'MAX']


# GTOCore's texts -----------------------------------------------------------------------------------------------------

def generated_texts():
    """{key: (English, Chinese)} of GTOCore's generated language files."""
    english, chinese = (json.loads((GTO_GENERATED / f'assets/gtocore/lang/{language}.json').read_text())
                        for language in translations.LANGUAGES)
    return {key: (text, chinese[key]) for key, text in english.items() if key in chinese}


def written_texts():
    """{key: (English, Chinese)} of the addCNEN calls in GTOCore's data/lang."""
    call = re.compile(rf'addCNEN\("([^"]+)",\s*{TEXT},\s*{TEXT}\)')
    return {key: (string(english), string(chinese)) for path in sorted((GTO_JAVA / 'data/lang').glob('*.java'))
            for key, chinese, english in call.findall(path.read_text())}


# Core's names --------------------------------------------------------------------------------------------------------
# Each function yields (key, (English, Chinese)), or None in place of the texts if GTOCore has none.

def core(path):
    return (CORE_JAVA / path).read_text()


def spoken(name):
    return ' '.join(word.capitalize() for word in name.split('_'))


def research(generated, templates):
    nodes = set(re.findall(r'ResearchNode\.register\("(\w+)"', core('api/research/ResearchBranches.java')))
    for key, texts in generated.items():
        name = key.rpartition('.')[2]
        if key.startswith('gtocore.research.tag.'):
            yield key.replace('gtocore.', f'{NAMESPACE}.', 1), texts
        elif key.startswith('gtocore.technode.') and name in nodes:
            yield f'{NAMESPACE}.technology.{name}', texts
            yield f'{NAMESPACE}.research.{name}', tuple(
                template['research_requirement'].format(name=text) for template, text in zip(templates, texts))


def materials():
    call = re.compile(rf'\b(?:material|magicMaterial)\("([a-z0-9_]+)",\s*{TEXT}(?:,\s*{TEXT})?,')
    ore = re.compile(rf'\boreMaterial\(OreMaterial\.([A-Z0-9_]+),\s*{TEXT}\)')
    files = sorted((CORE_JAVA / 'common/data/material').glob('*.java'))
    for path in [*files, CORE_JAVA / 'ae/AEMaterials.java']:
        source = path.read_text()
        for name, first, second in call.findall(source):
            texts = (string(first), string(second)) if second else (spoken(name), string(first))
            yield f'material.{NAMESPACE}.{name}', texts
        for identifier, chinese in ore.findall(source):
            name = identifier.lower()
            yield f'material.{NAMESPACE}.{name}', (spoken(name), string(chinese))


def tag_prefixes(texts):
    from port.mineralogy import CATALOG
    source = core('api/data/tag/GTOTagPrefix.java')
    hosts = json.loads((CATALOG / 'hosts.json').read_text(encoding='utf-8'))['managed']
    names = {*re.findall(r'(?:tagPrefix|component|target)\("([a-z_]+)"', source),
             *re.findall(r'"tag_prefix\.gtoceum_core\.([a-z_]+)"', source), 'living_rock',
             *(host for host in hosts if host.endswith('_stone'))}
    for name in sorted(names):
        yield f'tag_prefix.{NAMESPACE}.{name}', texts[f'tagprefix.{name}']


def fluid_keys():
    call = re.compile(rf'key\(\(?"([a-z_]+)"\)?,\s*{TEXT},\s*{TEXT}\)')
    for name, chinese, english in call.findall((GTO_JAVA / 'common/data/GTOFluidStorageKey.java').read_text()):
        yield f'{NAMESPACE}.fluid.{name}', (string(english), string(chinese))


def keys_in_code(texts):
    """GTOCore's keys that core's code uses with its own namespace, such as tooltips, and the death messages, which
    keep GTOCore's names because the message IDs of the damage types name them."""
    code = '\n'.join(path.read_text() for path in sorted(CORE_JAVA.rglob('*.java')))
    for key in sorted(set(re.findall(r'"gtoceum_core\.([a-z0-9_.]+)"', code))):
        if f'gtocore.{key}' in texts:
            yield f'{NAMESPACE}.{key}', texts[f'gtocore.{key}']
    for key in sorted(set(re.findall(r'"(death\.attack\.[a-z0-9_.]+)"', code))):
        yield key, texts[key]


def items(generated):
    source = core('common/data/GTOItems.java')
    names = re.findall(r'\b(?:item|builder|battery|drone|rotor|ulvCover|amplifier|upgrade|chargerCover|utilityCover|'
                       r'fieldTool|insulation)\("([a-z0-9_]+)"', source)
    # CoreItems.circuits registers <name>_<tier> for each tier between two of GregTech's.
    for name, low, high in re.findall(r'\bcircuits\("([a-z0-9_]+)", GTValues\.(\w+), GTValues\.(\w+)', source):
        names += [f'{name}_{tier.lower()}' for tier in TIERS[TIERS.index(low):TIERS.index(high) + 1]]
    yield from with_tooltips('item', names, generated)


def blocks(generated):
    source = core('common/data/GTOBlocks.java')
    names = re.findall(r'\b(?:casing|glass|active|stone|sand|block|cleanroomFilter|wirelessUnit)\("([a-z0-9_]+)"',
                       source)
    names += [f'{tier.lower()}_hermetic_casing' for tier in re.findall(r'\bhermetic\(GTValues\.(\w+)', source)]
    names += [f'{coil.lower()}_coil_block' for coil in re.findall(r'\bcoil\(CoilType\.(\w+)', source)]
    yield from with_tooltips('block', names, generated)


def with_tooltips(kind, names, generated):
    """The names, and the tooltips of those that have one."""
    for name in names:
        yield f'{kind}.{NAMESPACE}.{name}', generated.get(f'{kind}.gtocore.{name}')
        if tooltip := generated.get(f'{kind}.gtocore.{name}.tooltip'):
            yield f'{kind}.{NAMESPACE}.{name}.tooltip', tooltip


def machines(generated):
    """The ported machines, which are those that machine_models.py has copied models for. A machine without a text has
    its Chinese name in the definition."""
    call = re.compile(rf'\b(?:multiblock|machine)\("([a-z0-9_]+)",\s*{TEXT}')
    chinese = dict(entry for path in sorted((CORE_JAVA / 'common/data').rglob('*.java'))
                   for entry in call.findall(path.read_text()))
    models = (HERE / 'outputs/machine_models.txt').read_text()
    for name in re.findall(r'(?m)/models/block/machine/([a-z0-9_]+)\.json$', models):
        texts = (spoken(name), string(chinese[name])) if name in chinese else None
        yield f'block.{NAMESPACE}.{name}', generated.get(f'block.gtocore.{name}', texts)


def fluids(generated):
    """The fluids with their blocks and buckets, and the effects."""
    for name in re.findall(r'\bfluid\("([a-z0-9_]+)"', core('common/data/GTOFluids.java')):
        for kind, name in (('block', name), ('fluid', name), ('item', f'{name}_bucket')):
            yield f'{kind}.{NAMESPACE}.{name}', generated.get(f'{kind}.gtocore.{name}')
    for name in re.findall(r'\.register\("([a-z0-9_]+)"', core('common/data/GTOEffects.java')):
        yield f'effect.{NAMESPACE}.{name}', generated[f'effect.gtocore.{name}']


def recipe_types(generated):
    """The recipe types, which also name their default recipe categories. GTOCore's keys are gtceu.<name>."""
    for name in re.findall(r'\bregister\("([a-z0-9_]+)"', core('common/data/GTORecipeTypes.java')):
        yield f'recipe_type.{NAMESPACE}.{name}', generated.get(f'gtceu.{name}')


def port():
    templates, own = ([data[language] for language in translations.LANGUAGES] for data in translations.load())
    if any('{name}' not in template['research_requirement'] for template in templates):
        raise ValueError('research_requirement needs {name}')
    english, chinese = map(translations.core_texts, own)
    own = {key: (text, chinese[key]) for key, text in english.items()}
    generated = generated_texts()
    texts = generated | written_texts()
    names = {}
    for entries in (research(generated, templates), materials(), tag_prefixes(texts), fluid_keys(),
                    keys_in_code(texts), items(generated), blocks(generated), machines(generated), fluids(generated),
                    recipe_types(generated)):
        for key, pair in entries:
            if pair:
                names.setdefault(key, pair)
            elif key not in own and key not in names:
                raise ValueError(f'GTOCore has no name for {key}. Write one in localization/mit/.')
    # GTOCEuM calls the wireless power of GTOCore its grid.
    for index, template in enumerate(templates):
        for key in (key for key in names if 'wireless_' in key):
            pair = list(names[key])
            for old, new in template['wireless_replacements'].items():
                pair[index] = pair[index].replace(old, new)
            names[key] = tuple(pair)
    names = dict(sorted((names | own).items()))
    for index, language in enumerate(translations.LANGUAGES):
        data = {key: pair[index] for key, pair in names.items()}
        write_changed(OUT / f'{language}.json', json.dumps(data, ensure_ascii=False, indent=2) + '\n')
    print(f'{len(names)} names and texts of core in each language')
