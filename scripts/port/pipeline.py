# SPDX-License-Identifier: MIT
"""Runs the converters in the order in which they need each other's results."""
from importlib import import_module

from port import language, machine_models, translations
from port.common import GTO_JAVA, GTOCORE
from status import port_diff

# The converters and what they write. meteorites is not here, because it needs the exports of a verify-pack run.
STEPS = {
    'materials': 'the materials and tag prefixes',
    'items': 'the items',
    'blocks': 'the blocks',
    'fluids': 'the fluids',
    'recipe_types': 'the recipe types',
    'space': 'the bedrock fluid fields of space',
    'machines': 'the machines and their models',
    'recipes': 'the recipes and research nodes',
    'ae': 'the AE2 recipes and research nodes',
}


def port(steps=()):
    """Runs the steps and then the language files, and shows what changed in the ported content."""
    if not GTO_JAVA.is_dir():
        raise ValueError(f'No GTOCore checkout in {GTOCORE}. `.\\dev.ps1 refs` shows where it belongs.')
    if not steps:  # port-lang also refreshes the Mineralogy chapter from the installed catalog.
        from port import mineralogy
        if (mineralogy.CATALOG / 'minerals.json').exists():
            from port import mineralogy_quests
            mineralogy_quests.port()
    translations.port()
    for step in steps:
        import_module(f'port.{step}').port()
        if step == 'machines':
            machine_models.port()
    language.port()
    return port_diff()
