# /// script
# requires-python = ">=3.11"
# dependencies = ["ruamel.yaml==0.18.16"]
# ///
"""Generates GTOCEuM Core's English and Simplified Chinese language files from GTOCore's sources.

Usage: uv run --script gen_lang.py <GTOCore-Main checkout> <GTOCEuM core/ directory>

Merge the adjacent YAML overrides into localization/gtoceum_core/{en_us,zh_cn}.json.

GTOCore keeps its texts in code: the material builder calls carry the Chinese names, and data/lang has addCNEN(key,
cn, en) calls. Item and block names, their summary tooltips and other keys come from GTOCore's generated language
files. The output files hold texts from GTOCore, so they keep GTOCore's license (see core/NOTICE-GTO.md).
English material names follow GregTech Modern's rule (each word of the registry path capitalized) unless the material
names one.
"""
# SPDX-License-Identifier: MIT
import json
import pathlib
import re
import sys

from ruamel.yaml import YAML

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from java_source import write_changed  # noqa: E402

GTO = pathlib.Path(sys.argv[1]) / 'src/main/java/com/gtocore'
CORE = pathlib.Path(sys.argv[2])
JAVA = CORE / 'src/main/java/dev/gtoceum/core'
# All of GTOCEuM's language files live in localization/<namespace>/; core's build packs them into its jar.
OUT = CORE.parent / 'localization/gtoceum_core'
GENERATED_LANG = pathlib.Path(sys.argv[1]) / 'src/generated/resources/assets/gtocore/lang'
NS = 'gtoceum_core'


def english(name):
    return ' '.join(w.capitalize() for w in name.split('_'))


def java_string(literal):
    return json.loads('"' + literal + '"')


def materials(en, zh):
    call = re.compile(r'\b(?:material|magicMaterial)\("([a-z0-9_]+)",\s*"((?:[^"\\]|\\.)*)"(?:,\s*"((?:[^"\\]|\\.)*)")?,')
    for path in sorted((JAVA / 'common/data/material').glob('*.java')):
        for name, second, third in call.findall(path.read_text(encoding='utf-8')):
            key = f'material.{NS}.{name}'
            if third:
                en[key], zh[key] = java_string(second), java_string(third)
            else:
                en[key], zh[key] = english(name), java_string(second)


def gto_lang():
    """addCNEN(key, cn, en) calls in GTOCore's data/lang."""
    call = re.compile(r'addCNEN\("([^"]+)",\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\)')
    texts = {}
    for path in sorted((GTO / 'data/lang').glob('*.java')):
        for key, cn, en in call.findall(path.read_text(encoding='utf-8')):
            texts[key] = (java_string(cn), java_string(en))
    return texts


def generated_lang():
    """GTOCore's generated language files, as {key: (cn, en)}."""
    en = json.loads((GENERATED_LANG / 'en_us.json').read_text(encoding='utf-8'))
    zh = json.loads((GENERATED_LANG / 'zh_cn.json').read_text(encoding='utf-8'))
    return {key: (zh[key], en[key]) for key in en if key in zh}


def items(en, zh, generated):
    """Names and summary tooltips of the items in core's GTOItems."""
    source = (JAVA / 'common/data/GTOItems.java').read_text(encoding='utf-8')
    item_ids = re.findall(r'\b(?:item|builder|battery|drone|rotor|ulvCover|amplifier|upgrade|chargerCover|utilityCover|fieldTool|insulation)\("([a-z0-9_]+)"', source)
    # CoreItems.circuits: <name>_<tier> for each tier between two of GregTech's
    tiers = ['ULV', 'LV', 'MV', 'HV', 'EV', 'IV', 'LuV', 'ZPM', 'UV', 'UHV', 'UEV', 'UIV', 'UXV', 'OpV', 'MAX']
    for name, low, high in re.findall(r'\bcircuits\("([a-z0-9_]+)", GTValues\.(\w+), GTValues\.(\w+)', source):
        item_ids += [f'{name}_{tier.lower()}' for tier in tiers[tiers.index(low):tiers.index(high) + 1]]
    for item_id in item_ids:
        for suffix in ('', '.tooltip'):
            gto_key = f'item.gtocore.{item_id}{suffix}'
            key = f'item.{NS}.{item_id}{suffix}'
            if gto_key in generated:
                zh[key], en[key] = generated[gto_key]
            elif not suffix and key not in en:
                raise KeyError(f'GTOCore names no item {item_id}')


def blocks(en, zh, generated):
    """Names and summary tooltips of the blocks in core's GTOBlocks."""
    source = (JAVA / 'common/data/GTOBlocks.java').read_text(encoding='utf-8')
    block_ids = re.findall(r'\b(?:casing|glass|active|stone|sand|block|cleanroomFilter|wirelessUnit)\("([a-z0-9_]+)"', source)
    block_ids += [t.lower() + '_hermetic_casing' for t in re.findall(r'\bhermetic\(GTValues\.(\w+)', source)]
    block_ids += [c.lower() + '_coil_block' for c in re.findall(r'\bcoil\(CoilType\.(\w+)', source)]
    for block_id in block_ids:
        for suffix in ('', '.tooltip'):
            gto_key = f'block.gtocore.{block_id}{suffix}'
            key = f'block.{NS}.{block_id}{suffix}'
            if gto_key in generated:
                zh[key], en[key] = generated[gto_key]
            elif not suffix and key not in en:
                raise KeyError(f'GTOCore names no block {block_id}')


def machines(en, zh, generated):
    """Names of the machines the core's ported definitions register, from GTOCore's generated language files, or
    from the Chinese name the definition carries and the registry name. The machines are those
    copy_machine_models.py copied models for."""
    call = re.compile(r'\b(?:multiblock|machine)\("([a-z0-9_]+)",\s*"((?:[^"\\]|\\.)*)"')
    chinese = {}
    for path in sorted((JAVA / 'common/data').rglob('*.java')):
        chinese.update(call.findall(path.read_text(encoding='utf-8')))
    outputs = CORE.parent / 'scripts/core-port/outputs/copy_machine_models.txt'
    model = re.compile(r'^src/main/resources/assets/gtoceum_core/models/block/machine/([a-z0-9_]+)\.json$')
    names = [m[1] for m in map(model.match, outputs.read_text(encoding='utf-8').splitlines()) if m]
    for name in names:
        key, gto_key = f'block.{NS}.{name}', f'block.gtocore.{name}'
        if key in en:
            continue
        elif gto_key in generated:
            zh[key], en[key] = generated[gto_key]
        elif name in chinese:
            zh[key], en[key] = java_string(chinese[name]), english(name)
        elif source_hatch := re.fullmatch(r'(lv|mv|hv|ev|iv|luv|zpm|uv|uhv|uev|uiv|uxv|opv)_source_(input|output)_hatch', name):
            # Pack-specific Source variants share the mana abilities but are not named in GTOCore.
            tier, direction = source_hatch.groups()
            tier = {'luv': 'LuV', 'opv': 'OpV'}.get(tier, tier.upper())
            en[key] = f'{tier} Source {direction.title()} Hatch'
            zh[key] = f'{tier} 魔源{"输入" if direction == "input" else "输出"}仓'
        else:
            raise KeyError(f'GTOCore names no machine {name}')


def tag_prefixes(en, zh, texts):
    source = (JAVA / 'api/data/tag/GTOTagPrefix.java').read_text(encoding='utf-8')
    names = set(re.findall(r'(?:tagPrefix|component|target)\("([a-z_]+)"', source))
    names |= set(re.findall(r'"tag_prefix\.gtoceum_core\.([a-z_]+)"', source))
    hosts = (JAVA / 'api/space/PlanetaryMaterials.java').read_text(encoding='utf-8')
    names.update(body.lower() + '_stone' for body in re.findall(r'case (\w+) -> Set.of', hosts))
    names.add('living_rock')
    for name in sorted(names):
        cn, english_name = texts[f'tagprefix.{name}']
        key = f'tag_prefix.{NS}.{name}'
        en[key], zh[key] = english_name, cn


def keys_used_in_core(en, zh, texts):
    """GTOCore keys that core code uses under its own namespace, such as tooltips."""
    used = set()
    for path in JAVA.rglob('*.java'):
        used |= set(re.findall(r'"(gtoceum_core\.[a-z0-9_.]+)"', path.read_text(encoding='utf-8')))
    for key in sorted(used):
        gto_key = 'gtocore.' + key[len(NS) + 1:]
        if gto_key in texts:
            zh[key], en[key] = texts[gto_key]
    # Death messages that keep GTOCore's names, because the damage types' message IDs name them
    for path in JAVA.rglob('*.java'):
        for key in re.findall(r'"(death\.attack\.[a-z0-9_.]+)"', path.read_text(encoding='utf-8')):
            zh[key], en[key] = texts[key]


def fluids(en, zh, generated):
    """Names of the fluids in core's GTOFluids, with their blocks and buckets, and of the effects in GTOEffects."""
    source = (JAVA / 'common/data/GTOFluids.java').read_text(encoding='utf-8')
    for name in re.findall(r'\bfluid\("([a-z0-9_]+)"', source):
        for kind, key_id in (('block', name), ('fluid', name), ('item', name + '_bucket')):
            key = f'{kind}.{NS}.{key_id}'
            if key not in en:
                zh[key], en[key] = generated[f'{kind}.gtocore.{key_id}']
    source = (JAVA / 'common/data/GTOEffects.java').read_text(encoding='utf-8')
    for name in re.findall(r'\.register\("([a-z0-9_]+)"', source):
        zh[f'effect.{NS}.{name}'], en[f'effect.{NS}.{name}'] = generated[f'effect.gtocore.{name}']


def recipe_types(en, zh, generated):
    """Names of the recipe types in core's GTORecipeTypes, which also name their default recipe categories.
    GTOCore's generated language files have them as gtceu.<name>; GregTech Modern 8 reads recipe_type.<ns>.<name>."""
    source = (JAVA / 'common/data/GTORecipeTypes.java').read_text(encoding='utf-8')
    for name in re.findall(r'\bregister\("([a-z0-9_]+)"', source):
        key = f'recipe_type.{NS}.{name}'
        if key not in en:
            zh[key], en[key] = generated[f'gtceu.{name}']


def fluid_keys(en, zh):
    call = re.compile(r'key\(\(?"([a-z_]+)"\)?,\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\)')
    source = (GTO / 'common/data/GTOFluidStorageKey.java').read_text(encoding='utf-8')
    for name, cn, english_name in call.findall(source):
        key = f'{NS}.fluid.{name}'
        en[key], zh[key] = java_string(english_name), java_string(cn)


def read_locale(locale):
    path = OUT / f'{locale}.yaml'
    data = YAML(typ='safe', pure=True).load(path)
    if not isinstance(data, dict) or not isinstance(data.get('_templates'), dict):
        raise ValueError(f'{path}: expected a mapping with _templates')
    templates = data.pop('_templates')
    if set(templates) != {'research_requirement', 'wireless_replacements'}:
        raise ValueError(f'{path}: expected research_requirement and wireless_replacements in _templates')
    requirement = templates['research_requirement']
    if not isinstance(requirement, str) or '{name}' not in requirement:
        raise ValueError(f'{path}: research_requirement must include {{name}}')
    replacements = templates['wireless_replacements']
    if not isinstance(replacements, dict) or not all(
            isinstance(k, str) and k and isinstance(v, str) for k, v in replacements.items()):
        raise ValueError(f'{path}: wireless_replacements must map nonempty string keys to strings')

    translations = {}

    def flatten(branch, prefix=''):
        for part, value in branch.items():
            if not isinstance(part, str) or not all(part.split('.')):
                raise ValueError(f'{path}: invalid segment {part!r} under {prefix!r}. Quote numeric keys.')
            key = f'{prefix}.{part}' if prefix else part
            if part == '_value':
                if not prefix or not isinstance(value, str):
                    raise ValueError(f'{path}: _value must name a branch with a string')
                key = prefix
            if isinstance(value, dict) and value:
                flatten(value, key)
            elif not isinstance(value, str):
                raise ValueError(f'{path}: expected a string or nonempty mapping at {key}')
            elif key in translations:
                raise ValueError(f'{path}: duplicate translation {key}')
            else:
                translations[key] = value

    flatten(data)
    return templates, translations


def main():
    locales, overrides = {}, {}
    for name in ('en_us', 'zh_cn'):
        locales[name], overrides[name] = read_locale(name)
    different = overrides['en_us'].keys() ^ overrides['zh_cn'].keys()
    if different:
        raise ValueError(f'Unpaired YAML translations: {sorted(different)}')
    # Explicit names also satisfy registry checks for entries unique to this pack.
    en, zh = overrides['en_us'].copy(), overrides['zh_cn'].copy()
    generated = generated_lang()
    branches = (JAVA / 'api/research/ResearchBranches.java').read_text(encoding='utf-8')
    nodes = set(re.findall(r'ResearchNode\.register\("(\w+)"', branches))
    for source, (cn, english_name) in generated.items():
        if source.startswith('gtocore.research.tag.'):
            key = source.replace('gtocore.', NS + '.', 1)
            zh[key], en[key] = cn, english_name
        elif source.startswith('gtocore.technode.') and source.split('.')[-1] in nodes:
            key = f"{NS}.research.{source.split('.')[-1]}"
            en[key] = locales['en_us']['research_requirement'].format(name=english_name)
            zh[key] = locales['zh_cn']['research_requirement'].format(name=cn)
            title = f"{NS}.technology.{source.split('.')[-1]}"
            zh[title], en[title] = cn, english_name
    texts = generated | gto_lang()
    materials(en, zh)
    tag_prefixes(en, zh, texts)
    fluid_keys(en, zh)
    keys_used_in_core(en, zh, texts)
    items(en, zh, generated)
    blocks(en, zh, generated)
    machines(en, zh, generated)
    fluids(en, zh, generated)
    recipe_types(en, zh, generated)
    for name, data in (('en_us', en), ('zh_cn', zh)):
        for key in data:
            if 'wireless_' in key:
                for old, new in locales[name]['wireless_replacements'].items():
                    data[key] = data[key].replace(old, new)
        data.update(overrides[name])
        text = json.dumps(dict(sorted(data.items())), ensure_ascii=False, indent=2) + '\n'
        write_changed(OUT / f'{name}.json', text)
    missing = [k for k in en if k.startswith(NS + '.') and k not in zh]
    print(f'{len(en)} keys; missing Chinese: {missing}')


main()
