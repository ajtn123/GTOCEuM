"""Generates GTOCEuM Core's English and Simplified Chinese language files from GTOCore's sources.

Usage: python gen_lang.py <GTOCore-Main checkout> <GTOCEuM core/ directory>

Writes localization/gtoceum_core/en_us.json and zh_cn.json, which core's build packs into its jar.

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
    for item_id in re.findall(r'\b(?:item|builder)\("([a-z0-9_]+)"', source):
        for suffix in ('', '.tooltip'):
            gto_key = f'item.gtocore.{item_id}{suffix}'
            if gto_key in generated:
                key = f'item.{NS}.{item_id}{suffix}'
                zh[key], en[key] = generated[gto_key]
            elif not suffix:
                raise KeyError(f'GTOCore names no item {item_id}')


def blocks(en, zh, generated):
    """Names and summary tooltips of the blocks in core's GTOBlocks."""
    source = (JAVA / 'common/data/GTOBlocks.java').read_text(encoding='utf-8')
    block_ids = re.findall(r'\b(?:casing|glass|active|stone|sand|block)\("([a-z0-9_]+)"', source)
    block_ids += [t.lower() + '_hermetic_casing' for t in re.findall(r'\bhermetic\(GTValues\.(\w+)', source)]
    block_ids += [c.lower() + '_coil_block' for c in re.findall(r'\bcoil\(CoilType\.(\w+)', source)]
    for block_id in block_ids:
        for suffix in ('', '.tooltip'):
            gto_key = f'block.gtocore.{block_id}{suffix}'
            if gto_key in generated:
                key = f'block.{NS}.{block_id}{suffix}'
                zh[key], en[key] = generated[gto_key]
            elif not suffix:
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
        if gto_key in generated:
            zh[key], en[key] = generated[gto_key]
        elif name in chinese:
            zh[key], en[key] = java_string(chinese[name]), english(name)
        else:
            raise KeyError(f'GTOCore names no machine {name}')


def tag_prefixes(en, zh, texts):
    source = (JAVA / 'api/data/tag/GTOTagPrefix.java').read_text(encoding='utf-8')
    names = set(re.findall(r'(?:tagPrefix|component|target)\("([a-z_]+)"', source))
    names |= set(re.findall(r'"tag_prefix\.gtoceum_core\.([a-z_]+)"', source))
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
            zh[f'{kind}.{NS}.{key_id}'], en[f'{kind}.{NS}.{key_id}'] = generated[f'{kind}.gtocore.{key_id}']
    source = (JAVA / 'common/data/GTOEffects.java').read_text(encoding='utf-8')
    for name in re.findall(r'\.register\("([a-z0-9_]+)"', source):
        zh[f'effect.{NS}.{name}'], en[f'effect.{NS}.{name}'] = generated[f'effect.gtocore.{name}']


def recipe_types(en, zh, generated):
    """Names of the recipe types in core's GTORecipeTypes, which also name their default recipe categories.
    GTOCore's generated language files have them as gtceu.<name>; GregTech Modern 8 reads recipe_type.<ns>.<name>."""
    source = (JAVA / 'common/data/GTORecipeTypes.java').read_text(encoding='utf-8')
    for name in re.findall(r'\bregister\("([a-z0-9_]+)"', source):
        zh[f'recipe_type.{NS}.{name}'], en[f'recipe_type.{NS}.{name}'] = generated[f'gtceu.{name}']


def fluid_keys(en, zh):
    call = re.compile(r'key\(\(?"([a-z_]+)"\)?,\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\)')
    source = (GTO / 'common/data/GTOFluidStorageKey.java').read_text(encoding='utf-8')
    for name, cn, english_name in call.findall(source):
        key = f'{NS}.fluid.{name}'
        en[key], zh[key] = java_string(english_name), java_string(cn)


def main():
    en, zh = {}, {}
    generated = generated_lang()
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
    en[f'itemGroup.{NS}.block'], zh[f'itemGroup.{NS}.block'] = 'GTOCEuM Core | Blocks', 'GTOCEuM 核心 | 方块'
    en[f'itemGroup.{NS}.item'], zh[f'itemGroup.{NS}.item'] = 'GTOCEuM Core | Items', 'GTOCEuM 核心 | 物品'
    en[f'itemGroup.{NS}.machine'], zh[f'itemGroup.{NS}.machine'] = 'GTOCEuM Core | Machines', 'GTOCEuM 核心 | 机器'
    OUT.mkdir(parents=True, exist_ok=True)
    for name, data in (('en_us', en), ('zh_cn', zh)):
        text = json.dumps(dict(sorted(data.items())), ensure_ascii=False, indent=2) + '\n'
        (OUT / f'{name}.json').write_text(text, encoding='utf-8', newline='\n')
    missing = [k for k in en if k.startswith(NS + '.') and k not in zh]
    print(f'{len(en)} keys; missing Chinese: {missing}')


main()
