# SPDX-License-Identifier: MIT
"""Build the complete field guide. Mineralogy produces the sample tags alongside its catalog."""
import json
import re
from collections import Counter

from audit.vein_origins import feature_materials, materials
from port import mineralogy
from workspace import PACK, write_changed

CHAPTER = PACK / 'config/ftbquests/quests/chapters/mineralogy.json5'
MOD = mineralogy.MOD_ID

# Append within a case to keep existing IDs stable. The high bit of the slot distinguishes
# the second set of displays, so previous E11c01..18 entries and E11F01..03 pockets keep their IDs.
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
FIELD_CASES = (
    "diamond graphite sulfur copper tin lead iron nickel gold silver platinum palladium aluminium",
    ("pyrite chalcopyrite bornite chalcocite tetrahedrite galena sphalerite cinnabar realgar stibnite "
     "molybdenite cobaltite pentlandite cooperite"),
    ("hematite magnetite vanadium_magnetite goethite chromite ilmenite rutile cassiterite zincite "
     "pyrolusite uraninite pitchblende pyrochlore tantalite ruby sapphire green_sapphire"),
    ("calcite magnesite malachite trona bastnasite salt rock_salt fluorite borax saltpeter gypsum barite "
     "celestine alunite apatite monazite powellite scheelite wulfenite wolframite"),
    ("amethyst jasper opal emerald topaz blue_topaz kyanite zircon olivine grossular pyrope almandine "
     "spessartine red_garnet yellow_garnet"),
    ("spodumene talc mica lepidolite asbestos sodalite lazurite lapis pollucite zeolite quartzite "
     "soapstone"),
    ("basaltic_mineral_sand granitic_mineral_sand cassiterite_sand garnet_sand glauconite_sand bentonite "
     "diatomite fullers_earth bauxite garnierite yellow_limonite phosphorite coal oilsands"),
    ("beryllium lithium cobalt molybdenum neodymium titanium tungsten thorium plutonium_239 electrotine "
     "enderium mithril orichalcum force trinium_compound naquadah tartarite"),
    ("gnome_crystal sylph_crystal undine_crystal salamander_crystal perditio_crystal nether_ember "
     "sourcegem mana_diamond dragonstone manasteel elementium infused_gold thaumium gaia_core"),
    ("nether_quartz redstone certus_quartz remnant_spirit_stone origin_core_crystal soul_jade_crystal "
     "star_blood_crystal desh ostrum calorite cheese"),
)
# No deposit in the built-in pools. These have their own optional checklist, even when
# they can be found in ordinary terrain, processed in a machine or supplied by other mods.
REFERENCE_CASES = (
    "antimony arsenic bismuth zinc selenium tellurium mercury iridium osmium electrum osmiridium",
    ("bloodstone prasiolite andradite uvarovite red_zircon thorite biotite ferrosilite potassium_feldspar "
     "massicot mirabilite cryolite hydroxyapatite_ceramic"),
    ("andesite granite diorite red_granite basalt tuff marble obsidian perlite clay fireclay quartz_sand "
     "flint ice"),
    ("indium rubidium rare_earth_metal adamantine_compounds enriched_naquadah uruium vibranium starmetal "
     "alien_algae"),
)
# Display numbers 1..14 are bundles. The other 14 use shulker boxes. The guide opens in the centre.
BAYS = (
    1, 15, 3, 16, 4, 17,
    5, 6, 7, 18, 8, 21,
    2, 19, None, None, 22, 24,
    9, 10, 11, 12, 13, 14,
    20, 23, 25, 26, 27, 28,
)
CASE_COLORS = ('gray', 'pink', 'yellow', 'red', 'brown', 'white', 'light_blue',
               'cyan', 'lime', 'purple', 'magenta', 'blue', 'green', 'orange')
POCKETS = ('red_beryl', 'taaffeite', 'grandidierite')
# These items have their own tags and never enter the GT mineral catalog.
NATIVE = ('ancient_debris', 'resonant_quarz', 'sculk_ore', 'silence_ore', 'novite', 'astrum_vitreus', 'sky_stone')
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


def sample_task(tag):
    item = stack('ftbfiltersystem:smart_filter')
    item['components'] = {'ftbfiltersystem:filter': f'item_tag({MOD}:{tag})'}
    return item_task(item)


def specimen(number, x, y, name, icons, *, rare=False, reference=False):
    # A fixed icon avoids hundreds of cycling stacks on the map.
    options = {}
    if rare:
        options.update(shape='diamond', size=1.3, optional=True)
    elif reference:
        options.update(shape='rsquare', optional=True)
    return entry(number, x, y, icons[name], sample_task(f'specimens/{name}'),
                 tags=['specimen', f'specimen_{name}'], disable_recipe_mod=True, **options)


def chapter(icons):
    quests = [checkmark(1, 0, -2, 'minecraft:book', shape='hexagon', size=1.5, tags=['field_guide'])]
    for index, (icon, needs_item) in enumerate(METHODS):
        task = item_task(stack(icon)) if needs_item else dict(type='checkmark')
        quests.append(entry(index + 2, (index % 5 - 2) * 2.5, index // 5 * 1.75, icon, task,
                            shape='gear' if needs_item else 'rsquare', tags=['field_method']))
    seals = []
    for index, names in enumerate(CASES + FIELD_CASES + REFERENCE_CASES):
        members = names.split()
        if len(members) > 24:
            raise ValueError(f'Case {index + 1} needs more space')
        bay = BAYS.index(index + 1)
        x, y = (bay % 6 - 2.5) * 10.5, (bay // 6 - 2) * 8.5
        reference = index >= len(CASES) + len(FIELD_CASES)
        row, slot = divmod(index, len(CASE_COLORS))
        base = (slot + 1) * 0x100 + row * 0x80
        numbers = range(base + 1, base + 1 + len(members))
        if not reference:
            seals.append(code(base))
        container = 'shulker_box' if row else 'bundle'
        icon = f'minecraft:{CASE_COLORS[slot]}_{container}'
        quests.append(checkmark(base, x, y - 2, icon, shape='octagon' if reference else 'hexagon', size=1.35,
                                tags=['reference_collection' if reference else 'collection'],
                                dependencies=[code(n) for n in numbers], hide_dependency_lines=True, optional=True))
        for pos, (number, name) in enumerate(zip(numbers, members, strict=True)):
            line, col = divmod(pos, 6)
            width = min(6, len(members) - 6 * line)
            quests.append(specimen(number, x + (col - (width - 1) / 2) * 1.5, y + line * 1.5,
                                   name, icons, reference=reference))
    for i, name in enumerate(POCKETS):
        quests.append(specimen(0xF01 + i, -7.75 + i * 2, 4, name, icons, rare=True))
    quests.append(checkmark(0xF80, -1.5, 4, 'minecraft:ender_chest', shape='octagon', size=1.35,
                            tags=['native_collection'], optional=True, hide_dependency_lines=True,
                            dependencies=[code(0xF81 + i) for i in range(len(NATIVE))]))
    for i, name in enumerate(NATIVE):
        path = mineralogy.RESOURCES / 'native_finds' / f'{name}.json'
        icon = json.loads(path.read_text())['values'][0]['id']
        quests.append(entry(0xF81 + i, 0.5 + i * 1.5, 4, icon, sample_task(f'native_finds/{name}'),
                            tags=['native_find', f'native_find_{name}'], shape='rsquare',
                            optional=True, disable_recipe_mod=True))
    quests.append(checkmark(12, 6, -2, 'minecraft:golden_helmet', shape='octagon', size=1.4,
                            tags=['curator'], dependencies=seals, hide_dependency_lines=True, optional=True))
    return dict(id=code(0, 0), group='0000000000E00000', filename='mineralogy', order_index=0,
                icon=stack('minecraft:amethyst_shard'), autofocus_id=code(1), consume_items=False,
                hide_quest_until_deps_visible=False, hide_quest_until_deps_complete=False,
                hide_quest_details_until_startable=False, quests=quests)


def catalog():
    data = json.loads((mineralogy.CATALOG / 'minerals.json').read_text())
    entries = [material for section in data.values() for kind, rows in section.items()
               if kind != 'groups' for material in rows]
    ids = {material.split(':')[1]: material for material in entries}
    if len(ids) != len(entries):
        raise ValueError('Specimen tag names must be unique across catalog namespaces')
    return ids


def generate():
    ids = catalog()
    layout = [name for case in CASES + FIELD_CASES + REFERENCE_CASES for name in case.split()] + list(POCKETS)
    repeated = [name for name, count in Counter(layout).items() if count > 1]
    if repeated or ids.keys() != set(layout):
        raise ValueError(f'Review duplicate slots {repeated} and missing or obsolete entries {sorted(ids.keys() ^ set(layout))}')
    deposits = {m for path in (mineralogy.RESOURCES / 'veins').glob('*/*.json')
                for m in materials(json.loads(path.read_text()))}
    deposits.update(m for deposit in feature_materials().values() for m in deposit)
    reference = {ids[name] for case in REFERENCE_CASES for name in case.split()}
    changed = (set(ids.values()) - deposits) ^ reference
    if changed:
        raise ValueError(f'Review field and reference placement for {sorted(changed)}')

    source = (mineralogy.JAVA.parent / 'Specimens.java').read_text(encoding='utf-8')
    gems = set(re.findall(r'\bgem\("(\w+)"', source))
    aliases = json.loads((mineralogy.CATALOG / 'sample_items.json').read_text())
    icons = {}
    for name, material in ids.items():
        owner = material.split(':')[0]
        if material in aliases and not aliases[material][0].endswith('_ore'):
            icon = aliases[material][0]
        elif name in gems:
            icon = f'{owner}:{name}_gem'
        elif material in reference:
            icon = f'{owner}:{name}_dust'
        else:
            icon = f'{owner}:raw_{name}'
        icons[name] = icon
    return chapter(icons)


def port():
    book = generate()
    write_changed(CHAPTER, json.dumps(book, indent=2) + '\n')
    count = sum('specimen' in quest['tags'] for quest in book['quests'])
    print(f'{count} catalog specimens and {len(NATIVE)} optional native finds in Mineralogy')
