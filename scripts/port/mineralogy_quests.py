# SPDX-License-Identifier: MIT
"""Build the Mineralogy chapter and its per-specimen FTB Smart Filter tags."""
import json
import re
from collections import defaultdict

from audit.vein_origins import feature_materials, ore_id, pairs
from port import mineralogy
from port.common import NAMESPACE, RESOURCES, Outputs
from workspace import PACK, write_changed

CHAPTER = PACK / 'config/ftbquests/quests/chapters/mineralogy.json5'
TAGS = RESOURCES / f'data/{NAMESPACE}/tags/item/specimens'
MOD = mineralogy.MOD_ID

# E11css is case c, slot ss. Append to a case to keep established slots stable.
# Display order follows related minerals, independently of the order of registration.
CASES = (
    "kamacite taenite schreibersite troilite moissanite carbonado amber chert",
    ("quartz milky_quartz rose_quartz citrine ametrine tigers_eye chalcedony carnelian chrysoprase "
     "agate moss_agate onyx sardonyx coesite stishovite cristobalite tridymite"),
    ("acanthite argentite proustite pyrargyrite calaverite sylvanite covellite digenite cubanite "
     "enargite bournonite stannite pyrrhotite marcasite arsenopyrite orpiment nickeline millerite "
     "alabandite bismuthinite greenockite wurtzite"),
    ("corundum chrysoberyl alexandrite cats_eye spinel cobalt_bearing_spinel franklinite hausmannite "
     "cuprite tenorite litharge lepidocrocite anatase brookite perovskite baddeleyite columbite_fe "
     "painite diaspore boehmite gibbsite brucite periclase bunsenite"),
    ("aragonite strontianite witherite cerussite smithsonite hydrozincite siderite rhodochrosite "
     "dolomite ankerite azurite"),
    "carnallite sal_ammoniac chlorargyrite atacamite nitratine colemanite kernite ulexite",
    ("selenite desert_rose anhydrite hokutolite anglesite crocoite kieserite epsomite thenardite "
     "polyhalite brochantite chalcanthite melanterite jarosite"),
    ("chlorapatite fluorapatite pyromorphite mimetite vanadinite adamite erythrite scorodite turquoise "
     "variscite vivianite wavellite amblygonite autunite carnotite monazite_ce xenotime_y ferberite "
     "hubnerite stolzite"),
    ("forsterite fayalite peridot demantoid tsavorite titanite andalusite sillimanite staurolite "
     "dumortierite willemite"),
    "zoisite tanzanite epidote allanite_ce danburite vesuvianite hemimorphite",
    ("beryl aquamarine heliodor morganite benitoite cordierite elbaite rubellite watermelon_tourmaline "
     "dravite schorl dioptase sugilite"),
    ("augite pigeonite diopside hedenbergite enstatite bronzite jadeite aegirine hiddenite kunzite "
     "pectolite larimar tremolite nephrite actinolite magnesio_hornblende anthophyllite glaucophane "
     "riebeckite rhodonite wollastonite"),
    ("muscovite annite phlogopite clinochlore vermiculite glauconite lizardite antigorite chrysotile "
     "kaolinite halloysite montmorillonite palygorskite sepiolite pyrophyllite prehnite petalite "
     "cavansite chrysocolla"),
    ("albite anorthite labradorite sunstone orthoclase moonstone adularia microcline amazonite "
     "sanidine leucite nepheline analcime natrolite mordenite"),
)
CASE_COLORS = ('gray', 'pink', 'yellow', 'red', 'brown', 'white', 'light_blue',
               'cyan', 'lime', 'purple', 'magenta', 'blue', 'green', 'orange')
POCKETS = ('red_beryl', 'taaffeite', 'grandidierite')
# The field guide is always readable. Practical entries check tools, reading entries use a checkmark.
METHODS = (
    ('minecraft:spyglass', False), ('minecraft:stone_pickaxe', False),
    ('gtceu:prospector.lv', True), ('gtceu:blacklight', True), ('gtceu:lv_ore_washer', True),
    ('gtceu:lp_steam_miner', True), ('minecraft:compass', True),
    ('gtoceum_core:mv_digital_miner', True), ('gtceu:hv_miner', True),
    ('gtoceum_core:satellite_control_center', True),
)


def code(number, kind=1):
    return f'0000000000E1{kind}{number:03X}'


def stack(item):
    return dict(id=item, count=1)


def entry(number, x, y, icon, task, **options):
    return dict(id=code(number), x=x, y=y, icon=stack(icon), **options,
                tasks=[dict(id=code(number, 2), **task)])


def checkmark(number, x, y, icon, **options):
    return entry(number, x, y, icon, dict(type='checkmark'), **options)


def item_task(item):
    return dict(type='item', item=item, consume_items=False)


def specimen(number, x, y, name, forms, *, rare=False):
    # Show a fixed mineral on the map. Only the task needs the filter's cycling display.
    icon = f'{MOD}:{name}_gem' if forms[name] == 'gem' else f'{MOD}:raw_{name}'
    item = stack('ftbfiltersystem:smart_filter')
    item['components'] = {'ftbfiltersystem:filter': f'item_tag({NAMESPACE}:specimens/{name})'}
    options = dict(shape='diamond', size=1.3, optional=True) if rare else {}
    return entry(number, x, y, icon, item_task(item), tags=['specimen', f'specimen_{name}'],
                 disable_recipe_mod=True, **options)


def chapter(forms):
    # The two central bays hold the guide and rare finds. The other bays each fit six columns by four rows.
    quests = [checkmark(1, 0, -2, 'minecraft:book', shape='hexagon', size=1.5, tags=['field_guide'])]
    for index, (icon, needs_item) in enumerate(METHODS):
        task = item_task(stack(icon)) if needs_item else dict(type='checkmark')
        quests.append(entry(index + 2, (index % 5 - 2) * 2.5, index // 5 * 1.75, icon, task,
                            shape='gear' if needs_item else 'rsquare', tags=['field_method']))
    seals = []
    for case, (names, color) in enumerate(zip(CASES, CASE_COLORS, strict=True), 1):
        members = names.split()
        if len(members) > 24:
            raise ValueError(f'Case {case:X} needs more space')
        bay = 0 if case == 1 else case + 1
        x, y = (bay % 4 - 1.5) * 10.5, (bay // 4) * 8.5
        numbers = range(case * 256 + 1, case * 256 + 1 + len(members))
        seals.append(code(case * 256))
        bundle = f'minecraft:{color}_bundle'
        quests.append(checkmark(case * 256, x, y - 2, bundle, shape='hexagon', size=1.35,
                                tags=['collection'], dependencies=[code(n) for n in numbers],
                                hide_dependency_lines=True, optional=True))
        for index, (number, name) in enumerate(zip(numbers, members, strict=True)):
            row, col = divmod(index, 6)
            width = min(6, len(members) - 6 * row)
            quests.append(specimen(number, x + (col - (width - 1) / 2) * 1.5, y + row * 1.5, name, forms))
    for i, name in enumerate(POCKETS):
        quests.append(specimen(0xF01 + i, (i - 1) * 2.5, 4, name, forms, rare=True))
    quests.append(checkmark(12, 6, -2, 'minecraft:golden_helmet', shape='octagon', size=1.4,
                            tags=['curator'], dependencies=seals, hide_dependency_lines=True, optional=True))
    return dict(id=code(0, 0), group='0000000000E00000', filename='mineralogy', order_index=0,
                icon=stack('minecraft:amethyst_shard'), autofocus_id=code(1), consume_items=False,
                hide_quest_until_deps_visible=False, hide_quest_until_deps_complete=False,
                hide_quest_details_until_startable=False, quests=quests)


def ore_items():
    hosts = defaultdict(set)
    for path in sorted((mineralogy.RESOURCES / 'veins').glob('*/*.json')):
        for host, material in pairs(json.loads(path.read_text())):
            hosts[material].add(ore_id(host, material))
    for deposit in feature_materials().values():
        for material in deposit:
            hosts[material].add(ore_id('stone', material))
    return hosts


def forms_for(name, kind, variety, ores):
    # Exact item IDs keep another mod's similarly named gems and family-wide tags out of a collection.
    items = [f'raw_{name}', f'raw_{name}_block', f'crushed_{name}_ore', f'purified_{name}_ore',
             f'refined_{name}_ore', f'impure_{name}_dust', f'pure_{name}_dust', f'{name}_block']
    if not variety:
        items.extend([f'{name}_dust', f'small_{name}_dust', f'tiny_{name}_dust'])
    if kind == 'gem':
        items.extend(f'{grade}{name}_gem' for grade in ('', 'chipped_', 'flawed_', 'flawless_', 'exquisite_'))
    # Ore hosts depend on the dimensions installed. Core alone can also run without the addon.
    ids = [f'{MOD}:{item}' for item in items] + sorted(ores)
    return {'values': [dict(id=item, required=False) for item in ids]}


def generate():
    source = (mineralogy.JAVA.parent / 'Specimens.java').read_text(encoding='utf-8')
    forms = {name: kind for kind, name in re.findall(r'\b(gem|dust)\("(\w+)"', source)}
    layout = [name for case in CASES for name in case.split()] + list(POCKETS)
    if len(set(layout)) != len(layout) or forms.keys() != set(layout):
        raise ValueError(f'Assign each specimen to one slot. Review {sorted(forms.keys() ^ set(layout))}')
    catalog = json.loads((mineralogy.CATALOG / 'minerals.json').read_text())
    varieties = {name for section in catalog.values() for name in section.get('varieties', {})}
    ores = ore_items()
    tags = {}
    for name, kind in sorted(forms.items()):
        material = f'{MOD}:{name}'
        if not ores[material]:
            raise ValueError(f'No deposit for {material}')
        tags[name] = forms_for(name, kind, material in varieties, ores[material])
    return chapter(forms), tags


def port():
    book, tags = generate()
    out = Outputs('specimen_tags')
    for name, data in tags.items():
        out.json(TAGS / f'{name}.json', data)
    out.close()
    write_changed(CHAPTER, json.dumps(book, indent=2) + '\n')
    print(f'{len(tags)} specimen quests in {len(CASES)} collections and the optional pockets')
