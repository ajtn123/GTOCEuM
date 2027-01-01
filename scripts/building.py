# SPDX-License-Identifier: MIT
"""The same enabled building forms for localization and the survival report."""
from workspace import CORE


def building_forms():
    """Yield family, form, output path and the source block."""
    for line in (CORE / 'src/building/families.tsv').read_text().splitlines():
        if not line or line.startswith('#'):
            continue
        name, source, enabled, _, _ = line.split('\t')
        stem = name[:-1] if name.endswith('_bricks') else name
        forms = enabled.split(',')
        for form in forms:
            path = name if form in ('block', 'bark') else f'{stem}_{form}'
            ingredient = f'gtoceum_core:{name}' if 'block' in forms and form != 'block' else source
            yield name, form, path, ingredient


def building_recipes():
    recipes = {}
    for _, _, path, source in building_forms():
        recipes['building/' + path] = source, 'gtoceum_core:' + path
    for line in (CORE / 'src/building/woodcuts.tsv').read_text().splitlines():
        if not line or line.startswith('#'):
            continue
        source, result, _ = line.split('\t')
        path = 'building/woodcutting/' + f'{source}/{result}'.replace(':', '/')
        recipes[path] = source, result
    return recipes
