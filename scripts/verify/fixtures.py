# SPDX-License-Identifier: MIT
"""Test content for the login check. Only the server and clients that are thrown away get it."""
import json

DATA = 'gtoceum_globalpacks_test'
DISABLED = 'gtoceum_fixture_disabled'
ADVANCEMENTS = (DISABLED, DISABLED + '_extra', 'gtoceum_fixture_allowed')  # Only the first one is turned off.


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(value if isinstance(value, str) else json.dumps(value))


def pack_metadata(description, version):
    return {'pack': {'description': description, 'min_format': version, 'max_format': version}}


def add_resource_pack(client):
    """A global resource pack that the client must load."""
    pack = client / 'global_packs/required_resources/gtoceum-compat-resource'
    write(pack / 'pack.mcmeta', pack_metadata('GTOCEuM resource fixture', [84, 0]))
    write(pack / f'assets/{DATA}/textures/compat_probe.txt', 'global resource pack loaded\n')


def add_data_pack(server):
    """A global data pack that the server must load, with advancements for Advancement Disable."""
    pack = server / 'global_packs/required_data/gtoceum-compat-data'
    write(pack / 'pack.mcmeta', pack_metadata('GTOCEuM data fixture', [101, 1]))
    write(pack / f'data/{DATA}/tags/item/compat_probe.json', {'replace': False, 'values': ['minecraft:stone']})
    for namespace in ADVANCEMENTS:
        write(pack / f'data/{namespace}/advancement/compat_probe.json',
              {'criteria': {'probe': {'trigger': 'minecraft:impossible'}}})
    write(server / 'config/advancementdisable.toml', f'disabledMods = ["{DISABLED}"]\n')


def add_detector_chapter(server):
    """Quests with each kind of ME detector task, and a gated trade that JEI must also show."""
    tasks = [
        {'count': 16}, {'count': 6, 'consume_items': True}, {'count': 3, 'consume_items': True},
        {'count': 40, 'consume_items': True}, {'only_from_crafting': True}, {'task_screen_only': True},
        {'type': 'fluid', 'fluid': {'fluid': 'minecraft:water', 'amount': 2000}},
    ]
    quests = []
    for index, task in enumerate(tasks, 1):
        if 'type' not in task:
            task = {'type': 'item', 'item': {'id': 'minecraft:emerald', 'count': 1}, 'consume_items': False, **task}
        quests.append({'id': f'480000000000010{index}', 'x': index * 1.5, 'y': 0.0, 'can_repeat': index == 3,
                       'repeat_cooldown': 300, 'tasks': [{'id': f'480000000000020{index}', **task}]})
    quests += [
        {'id': '4800000000000108', 'x': 0.0, 'y': 2.0, 'tasks': [
            {'id': '4800000000000208', 'type': 'gtoceum_core:mod', 'mod_id': 'gtceu'},
            {'id': '4800000000000209', 'type': 'gtoceum_core:difficulty', 'preset': 'normal'},
            {'id': '480000000000020A', 'type': 'gtoceum_core:scheduled', 'interval_seconds': 3600,
             'in_game_time': True},
        ]},
        {'id': '4800000000000109', 'x': 2.0, 'y': 2.0, 'dependencies': ['4800000000000108'],
         'progression_mode': 'linear', 'disable_recipe_mod': False,
         'tasks': [{'id': '480000000000020B', 'type': 'item', 'consume_items': True, 'count': 3,
                    'item': {'id': 'minecraft:prismarine_shard', 'count': 1}}],
         'rewards': [{'id': '4800000000000301', 'type': 'item', 'auto': 'disabled', 'count': 67,
                      'item': {'id': 'minecraft:prismarine_crystals', 'count': 1}}]},
    ]
    write(server / 'config/ftbquests/quests/chapters/detector.json5',
          {'id': '4800000000000001', 'group': '', 'filename': 'detector', 'order_index': 1, 'quests': quests})
