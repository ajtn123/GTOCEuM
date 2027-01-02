# SPDX-License-Identifier: MIT
"""Ports GTOCore's machine definitions into core/src/main/java/dev/gtoceum/core/common/data/.

left_out.py has the machines to leave out. machine_rewrites.py adapts the other definitions and tooltips.py their
tooltips. javac.py then compiles them. At an error, the innermost builder call that only adds to a machine goes (a
tooltip, a renderer, a part option), or else the whole definition. docs/generated/left-out-machines.md lists them all.
"""
import re
from pathlib import PurePosixPath

from port import left_out, mbs, platforms, tooltips, translations
from port.common import CORE_JAVA, GTO_RESOURCES, RESOURCES, header
from port.java import Source, tidy_imports
from port.javac import Classes, Omission, Ported, compile_and_leave_out, other_statement
from port.machine_rewrites import DEFINITION, DEFINITIONS, FIELD, STRUCTURE_API, convert, member
from workspace import ROOT, write_changed

OUT = CORE_JAVA / 'common/data'
REPORT = ROOT / 'docs/generated/left-out-machines.md'

# GTOCore's machine definitions. left_out.py says why the other files are not ported.
SOURCES = ['GTOMachines.java', *(f'machines/{name}.java' for name in (
    *(f'MultiBlock{letter}' for letter in 'ABCDEFGHI'), 'GeneratorMultiblock', 'GeneratorMultiblockRegisters',
    'ExResearchMachines', 'ManaMachine', 'GCYMMachines'))]
# A class that would share its simple name with one of GregTech Modern 8's
RENAMED = {'machines/GCYMMachines.java': 'machines/LargeMachines.java'}

GT = 'com.gregtechceu.gtceu'
LIB = 'com.gtolib.api'
CORE = 'dev.gtoceum.core'
STAND_INS = {
    # What GTOCore's GregTech fork has elsewhere or in its own way
    f'{GT}.api.pattern.Predicates': f'{GT}.api.multiblock.Predicates',
    f'{GT}.api.machine.multiblockpro.constraint.StructureCellPredicate': f'{GT}.api.multiblock.MultiPredicate',
    f'{GT}.api.pattern.util.RelativeDirection': f'{GT}.api.multiblock.util.RelativeDirection',
    f'{GT}.api.machine.multiblock.PartAbility': f'{GT}.api.machine.multiblock.PartAbility',
    **{f'{GT}.api.machine.multiblockpro.{path}': f'{CORE}.api.pattern.{name}'
       for path, name in STRUCTURE_API.items()},
    **{f'{GT}.client.renderer.machine.{name}': f'{CORE}.api.registry.model.{name}' for name in (
        'OverlayTieredMachineRenderer', 'OverlayTieredActiveMachineRenderer', 'MaintenanceHatchPartRenderer',
        'OverlaySteamMachineRenderer', 'SimpleGeneratorMachineRenderer', 'WorkableSteamMachineRenderer',
        'MachineRenderer')},
    # GTOLib's classes
    'com.gtolib.utils.MultiBlockFileReader': f'{CORE}.api.pattern.MultiBlockFileReader',
    'com.gtolib.utils.register.BlockRegisterUtils': f'{CORE}.api.registry.BlockRegisterUtils',
    'com.gtocore.utils.register.MachineRegisterUtils': f'{CORE}.api.registry.MachineRegisterUtils',
    **{f'{LIB}.registries.{name}': f'{CORE}.api.registry.{name}'
       for name in ('MultiblockBuilder', 'GTOMachineBuilder', 'GTORegistration')},
    f'{LIB}.GTOValues': f'{CORE}.api.GTOValues',
    f'{LIB}.machine.feature.multiblock.ITierCasingMachine': f'{CORE}.api.machine.multiblock.ITierCasingMachine',
    f'{LIB}.machine.part.ItemPartMachine': f'{CORE}.api.machine.part.ItemPartMachine',
    f'{LIB}.machine.impl.CraftingStationMachine': f'{CORE}.common.machine.noenergy.CraftingStationMachine',
    **{f'{LIB}.machine.impl.{name}': f'{CORE}.api.machine.multiblock.{name}' for name in (
        'ProcessingEncapsulatorMachine', 'EncapsulatorExecutionModuleMachine', 'DrillingControlCenterMachine',
        'DroneControlCenterMachine')},
    **{f'{LIB}.machine.multiblock.{path.stem}': f'{CORE}.api.machine.multiblock.{path.stem}'
       for path in (CORE_JAVA / 'api/machine/multiblock').glob('*.java')},
    **{f'{LIB}.machine.multiblock.{name}': f'{CORE}.common.machine.multiblock.generator.{name}'
       for name in ('ThermalReactorMachine', 'ThermalReactorSpec')},
    **tooltips.STAND_INS}
CHANGES = [
    'Moved from com.gtocore to dev.gtoceum.core. Imports point to NeoForge 26.1, GregTech Modern 8 and GTOCEuM Core. '
    "Core's stand-ins replace the structure API and the renderers of GTOCore's GregTech fork, and GTOLib's machine "
    'builders and generic machine classes.',
    "Definitions hold GregTech Modern 8's MachineEntry.",
    'The stories are in the machine catalog of the quest book.']

# Builder calls that only add to a machine or a structure: an error inside one leaves out the call, not the machine.
DROPPABLE = set('''
tips tip tooltips tooltipsText tooltipsKey tooltipsComponent tooltipsSupplier addTooltipsFromClass combinedTooltips
disabledCombined ruleTooltips moduleTooltips tooltipBuilder attribute genLang
renderer hasTESR effect recipeFluid fusionRing assemblyLineBeams modelRenderer sidedWorkableCasingRenderer
partAppearance shape blockProp itemProp editableUI additionalDisplay
mountedOn onWorking beforeWorking recipeModifier recipeModifiers slots upgradable maxTier recoveryStacks
recoveryStaticItems
atPort port portBefore portAfter or addTooltips setPreviewCount
'''.split())
# The machines whose priority only orders structure checks
WITHOUT_PRIORITY = ('WirelessEnergySubstationMachine::structure', 'WirelessDimensionRepeaterMachine::new',
                    'WirelessChargerMachine::new')


# Leaving out ---------------------------------------------------------------------------------------------------------

def leave_out_decided(file):
    """Leaves out the machines and statements that left_out.py has decided on."""
    source, edits = Source(file.text), {}
    for match in DEFINITION.finditer(source.masked):
        if reason := left_out.decided(left_out.MACHINES, file.source, match[1]):
            edits[member(source, match.start())[0]] = [Omission(reason.title, match[1], 'machine')]
    for position, reason in left_out.statements(left_out.MACHINES, file.source, file.text):
        span = source.innermost(position)
        edits[span] = other_statement(reason.title, file.text[slice(*span)])
    file.edit(edits)


def droppable_call(source, span, position):
    """((start, end), name) of the call to leave out for an error inside a statement: the innermost call around the
    position that only adds to the machine, such as the `.or(...)` with a missing block."""
    calls = []
    for match in re.compile(r'\s*\.\s*(\w+)\s*\(').finditer(source.masked, *span):
        close = source.close.get(match.end() - 1, -1)
        if source.masked.index('.', match.start()) <= position <= close:
            calls.append((close - match.start(), (match.start(), close + 1), match[1]))
    for _, (start, end), name in sorted(calls):
        priority = name == 'checkPriority' and any(name in source.masked[span[0]:start] for name in WITHOUT_PRIORITY)
        if name in DROPPABLE or name.endswith('Tooltips') or priority:
            return (start, end), name
    return None


def blame(file, source, position, reason):
    """{span: what to record} for what to leave out at a position. left_out.py knows most machines and builder calls."""
    span, is_field = member(source, position)
    if span is None:
        return {}

    def omission(name, kind):
        known = left_out.find(left_out.MACHINES, file.source, name)
        return [Omission(known.title if known else reason, name, kind)]

    inner = source.innermost(position)
    if file.source not in tooltips.SOURCES:
        # In a helper, the builder that it returns loses the call, and everything else the statement.
        builder = span if is_field else inner if source.masked.startswith('return', inner[0]) else None
        if builder and (call := droppable_call(source, builder, position)):
            owner = FIELD.match(source.masked, *span) if is_field else re.search(r'(\w+)\(', source.masked[slice(*span)])
            return {call[0]: omission(f'{owner[1]}.{call[1]}', 'builder call')}
        if is_field:
            return {span: omission(FIELD.match(source.masked, *span)[1], 'machine')}
    return {inner: other_statement(reason, file.text[slice(*inner)])}


# Generated files -----------------------------------------------------------------------------------------------------

def prune_tooltips(files):
    """Keeps the tooltips that a ported definition or one of core's own classes uses."""
    classes = [file for file in files if file.source in tooltips.SOURCES]
    generated = {file.path for file in files}
    own = [text for path in CORE_JAVA.rglob('*.java') if path not in generated
           and 'data.translation.' in (text := path.read_text())]
    texts = tooltips.prune({PurePosixPath(file.source).stem: file.text for file in classes},
                           '\n'.join([file.text for file in files if file not in classes] + own))
    for file in classes:
        file.text = texts[PurePosixPath(file.source).stem]


def finish(file):
    """The final text of a file, with its license header."""
    # Conditions whose statements were all left out, and the rest of lines whose only call was
    text = re.sub(r'\n[ \t]*if \([^{};]*\) \{\s*\}[ \t]*(?=\n)', '', file.text)
    text = re.sub(r'\n{3,}', '\n\n', re.sub(r'\n[ \t]+(?=\n)', '', text))
    changes = list(tooltips.CHANGES if file.source in tooltips.SOURCES else CHANGES)
    if what := file.left_out():
        changes.append(f'Left out: {what}. docs/generated/left-out-machines.md has the reasons.')
    return header(f'common/data/{file.source}', 'port-machines', changes) + tidy_imports(text)


# Conversion ----------------------------------------------------------------------------------------------------------

def converted(wording):
    """GTOCore's definitions and tooltip classes before the first compilation."""
    paths = {source: RENAMED.get(source, source) for source in SOURCES + tooltips.SOURCES}
    names = [f'{CORE}.common.data.' + path.removesuffix('.java').replace('/', '.') for path in paths.values()]
    classes = Classes(names, STAND_INS)
    files = []
    for source in SOURCES:
        file = Ported(source, OUT / paths[source], (DEFINITIONS / source).read_text())
        # Before the imports are resolved, so that a new helper cannot register a second machine
        leave_out_decided(file)
        file.text = convert(source, file.text, classes, wording)
        files.append(file)
    for source in tooltips.SOURCES:
        text = tooltips.translation((DEFINITIONS / source).read_text(), wording)
        text = classes.port_imports(text).replace('package com.gtocore.', 'package dev.gtoceum.core.')
        file = Ported(source, OUT / paths[source], text.replace('"gtocore.', '"gtoceum_core.'))
        leave_out_decided(file)
        files.append(file)
    prune_tooltips(files)
    return files


def port():
    platforms.port()
    for name in ('main', 'module'):
        path = f'pattern/bio_oscillation_generator/{name}.mbs'
        mbs.copy(GTO_RESOURCES / path, RESOURCES / 'gtoceum_core' / path)
    wording = tooltips.Wording(ROOT / 'localization' / tooltips.NAMESPACE,
                               translations.tooltip_changes(translations.load()[1][translations.CORE]))
    files = converted(wording)
    compile_and_leave_out(files, blame)
    prune_tooltips(files)
    wording.write(set(re.findall(rf'"({tooltips.NAMESPACE}\.[a-z0-9_.]+)"', '\n'.join(file.text for file in files))))
    for file in files:
        write_changed(file.path, finish(file))
    counts = left_out.write(REPORT, 'GTOCore machines left out', 'port-machines', left_out.MACHINES,
                            [(file.source, omission) for file in files for omission in file.omissions])
    kept = sum(len(re.findall(r'MachineEntry<MultiblockMachineDefinition> \w+ =', file.text)) for file in files)
    print(f'{len(files)} files; {kept} multiblocks kept; left out: {counts}')
