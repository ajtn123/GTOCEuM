# SPDX-License-Identifier: MIT
"""The same enabled building forms for localization and the survival report."""
from workspace import CORE


def building_forms():
    """Yield family, form, output path and the blocks a player can use to make it."""
    for line in (CORE / 'src/building/families.tsv').read_text().splitlines():
        if not line or line.startswith('#'):
            continue
        name, sources, enabled, _, _ = line.split('\t')
        stem = name[:-1] if name.endswith('_bricks') else name
        forms = enabled.split(',')
        for form in forms:
            path = name if form in ('block', 'bark') else f'{stem}_{form}'
            inputs = [f'gtoceum_core:{name}'] if 'block' in forms and form != 'block' else sources.split(',')
            yield name, form, path, inputs


def building_recipes():
    recipes = {}
    for _, _, path, inputs in building_forms():
        for index, source in enumerate(inputs):
            suffix = '_from_' + source.replace(':', '_') if index else ''
            recipes['building/' + path + suffix] = source, 'gtoceum_core:' + path
    for line in (CORE / 'src/building/woodcuts.tsv').read_text().splitlines():
        if not line or line.startswith('#'):
            continue
        source, result, _ = line.split('\t')
        path = 'building/woodcutting/' + f'{source}/{result}'.replace(':', '/')
        recipes[path] = source, result
    return recipes
