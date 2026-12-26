# SPDX-License-Identifier: MIT
"""Resolve Pastoral Compat examples using the same scope order and permitted hosts as Mineralogy."""
import json
import re
from zipfile import ZipFile

from audit.vein_origins import ore_categories, retained_stone_ores
from build import jar
from port import mineralogy
from port.common import GREGTECH_JAVA, NAMESPACE
from workspace import MODS

ADDON = mineralogy.MOD_ID
CATALOG = 'META-INF/mineralogy/catalog.json'
GENERATED = mineralogy.ADDON / 'build/generated/mineralogy' / CATALOG


def read_catalog():
    if GENERATED.is_file():
        return json.loads(GENERATED.read_text(encoding='utf-8'))
    mod = next(mod for mod in MODS if mod.path == 'mods/gregtech-mineralogy')
    with ZipFile(jar(mod)) as archive:
        return json.loads(archive.read(CATALOG))


def material_colors():
    """Read the RGB arguments of the source declarations without invoking the game or converters."""
    colors = {}
    base = mineralogy.JAVA.parent
    specimens = (base / 'Specimens.java').read_text(encoding='utf-8')
    for name, primary, rim in re.findall(
            r'(?:gem|dust)\("(\w+)", 0x(\w+), [A-Z_]+(?:, 0x(\w+))?\);', specimens):
        colors[f'{ADDON}:{name}'] = [primary, rim] if rim else [primary]

    def collect(namespace, source, declaration):
        for name, body in re.findall(declaration, source.read_text(encoding='utf-8'), re.S):
            values = dict(re.findall(r'\.(color|secondaryColor)\(0x([a-fA-F0-9]{6})\b', body))
            if 'color' in values:
                colors[f'{namespace}:{name.lower()}'] = [values[key].lower() for key in ('color', 'secondaryColor')
                                                        if key in values]

    collect(ADDON, base / 'Minerals.java', r'OWNER\.material\("(\w+)",([^;]+);')
    collect(ADDON, base / 'MoonCheese.java', r'owner\.material\("(\w+)",([^;]+);')
    collect(NAMESPACE, mineralogy.JAVA / 'OreMaterial.java',
            r'\n    ([A-Z_0-9]+)\([^\n]*\(b, inputs\) -> b(.*?)(?=\n    [A-Z_0-9]+\(|\n    // END port)')
    for source in (GREGTECH_JAVA / 'common/data/materials').glob('*.java'):
        collect('gtceu', source, r'REGISTRATE\.material\("(\w+)",(.*?);')
    return colors


def resolve(scopes, host, drawings):
    for scope in scopes:
        specific = f'{scope}/hosts/{host}'
        if specific in drawings:
            return specific
        if scope in drawings:
            return scope
    return None


def registered_pairs(catalog, categories):
    pairs = {(material, host) for profile in catalog['hosts'].values() for host, members in profile.items()
             for material in members}
    pairs.update((material, 'stone') for material in retained_stone_ores(categories))
    if {material for material, _ in pairs} != categories.keys():
        raise ValueError('Ore identities differ from Mineralogy. Rebuild the mineral catalog.')
    return pairs


def examples(source):
    """Cover every registered pair with authored artwork, even the stone forms kept for recipes."""
    catalog = read_catalog()
    folder = source / 'assets' / ADDON / 'textures/block/minerals'
    drawings = {p.parent.relative_to(folder).as_posix() for p in folder.rglob('ore.png')}
    categories = ore_categories()
    pairs = registered_pairs(catalog, categories)
    colors = material_colors()
    labels = json.loads((mineralogy.RESOURCES / 'assets' / ADDON / 'lang/en_us.json').read_text(encoding='utf-8'))
    rows = []
    for material, host in sorted(pairs, key=lambda pair: (pair[0].split(':')[1], pair[1])):
        entry = catalog['minerals'][material]
        if 'artwork' not in entry:
            raise ValueError('Rebuild Mineralogy with resource pack support before generating the gallery.')
        scope = resolve(entry['artwork'], host, drawings)
        if not scope:
            if categories[material] == 'Mineralogy specimen':
                raise ValueError(f'No Pastoral ore pattern for {material} on {host}')
            continue
        if material not in colors:
            raise ValueError(f'Unknown preview color for {material}')
        key = 'material.' + material.replace(':', '.')
        relatives = [s.split('/')[1] for s in entry['artwork'] if s.startswith(('families/', 'groups/', 'sections/'))]
        rows.append(dict(id=material.split(':')[1], host=host, scope=scope, colors=colors[material],
                         name=labels.get(key + '.ore', labels.get(key)), relatives=relatives))
    unused = drawings - {row['scope'] for row in rows}
    if unused:
        raise ValueError(f'Unmatched Pastoral patterns: {sorted(unused)}')
    return rows
