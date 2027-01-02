# SPDX-License-Identifier: MIT
"""Runs the converters in the order in which they need each other's results."""
from importlib import import_module

from port import catalogs, machine_models, names, translations
from port.common import GTO_JAVA, GTOCORE
from status import port_diff

# The converters and what they write. meteorites is not here, because it needs the exports of a verify-pack run.
STEPS = {
    'materials': 'the materials and tag prefixes',
    'items': 'the items',
    'blocks': 'the blocks',
    'fluids': 'the fluids',
    'recipe_types': 'the recipe types',
    'space': 'the Stellaris planet record pack',
    'machines': 'the machines and their models',
    'recipes': 'the recipes and research nodes',
    'ae': 'the AE2 recipes and research nodes',
}


def port(steps=()):
    """Runs the steps, saves GTOCore's names of the ported content, converts the texts and shows what changed."""
    if not GTO_JAVA.is_dir():
        raise ValueError(f'No GTOCore checkout in {GTOCORE}. `.\\dev.ps1 refs` shows where it belongs.')
    for step in steps:
        import_module(f'port.{step}').port()
        if step == 'machines':
            machine_models.port()
    names.port()
    translations.port()
    return port_diff()


def port_lang():
    """Converts the texts, after it has written the generated chapters. Mineralogy's comes from the catalog in the submodule."""
    from port import mineralogy
    if (mineralogy.CATALOG / 'minerals.json').exists():
        from port import mineralogy_quests
        mineralogy_quests.port()
    catalogs.port()
    translations.port()
