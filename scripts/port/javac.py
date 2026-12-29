# SPDX-License-Identifier: MIT
"""Fits GTOCore's Java files to core: finds the classes they import, compiles them and leaves out what fails.

Each round compiles all files of a converter. An error gets a known fix, or the converter names the statement to leave
out, until the files compile. What is left out waits for content that core has not ported yet: running the converter
again brings back what now compiles.
"""
import os
import re
import subprocess
import zipfile
from collections import Counter, defaultdict
from functools import cache
from pathlib import Path
from typing import NamedTuple

from port.common import CORE_JAVA, HERE
from port.java import Source, add_import, argument, split_args
from workspace import CORE, gradle, use_jdk, write_changed

ERROR = re.compile(r'^(.+?\.java):(\d+): error: (.*)$')


# Classes -------------------------------------------------------------------------------------------------------------

@cache
def classpath():
    """Core's compile classpath, from Gradle."""
    command = gradle('-q', '--init-script', str(HERE / 'classpath.init.gradle'), 'printCompileClasspath')
    output = subprocess.run(command, stdout=subprocess.PIPE, text=True, check=True).stdout
    return [line.removeprefix('CP ').strip() for line in output.splitlines() if line.startswith('CP ')]


@cache
def library_classes():
    """The names of the classes on core's compile classpath."""
    names = set()
    for jar in classpath():
        if jar.endswith('.jar'):
            with zipfile.ZipFile(jar) as archive:
                names.update(archive.namelist())
    # Stellaris is an optional adapter, not a source of replacements for Ad Astra's or GTOLib's classes.
    classes = (name.removesuffix('.class').replace('/', '.').replace('$', '.') for name in names
               if name.endswith('.class') and not name.startswith(('META-INF', 'org/exodusstudio/stellaris/'))
               and 'module-info' not in name and 'package-info' not in name)
    return {name for name in classes if not re.search(r'\.\d', name)}


# Core's own classes in place of GTOLib's, and classes that moved under another name
STAND_INS = {
    'net.minecraft.resources.ResourceLocation': 'net.minecraft.resources.Identifier',
    'com.gtolib.GTOCore': 'dev.gtoceum.core.GtoceumCore',
    'com.gtolib.utils.RegistriesUtils': 'dev.gtoceum.core.utils.RegistriesUtils',
    'com.gtolib.utils.TagUtils': 'dev.gtoceum.core.utils.TagUtils',
    'com.gtolib.utils.RLUtils': 'dev.gtoceum.core.utils.RLUtils',
    'com.gtolib.api.recipe.RecipeBuilder': 'com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder',
    'com.gtolib.api.recipe.RecipeType': 'com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry',
}


class Classes:
    """Finds the class that an import of GTOCore's means for core."""

    def __init__(self, ported, stand_ins=()):
        """`ported` are the names of the classes being ported. `stand_ins` maps more classes to core's own."""
        own = {'.'.join(path.relative_to(CORE_JAVA.parents[2]).with_suffix('').parts)
               for path in CORE_JAVA.rglob('*.java')}
        self.stand_ins = STAND_INS | dict(stand_ins)
        self.known = library_classes() | own | set(ported)
        self.packages = {name[:dot.start()] for name in self.known for dot in re.finditer(r'\.', name)}
        self.by_name = defaultdict(set)
        for name in self.known:
            self.by_name[name.rpartition('.')[2]].add(name)

    def resolve(self, name):
        """The class on core's classpath, found by its simple name when it moved, or None."""
        if name in self.stand_ins:
            return self.stand_ins[name]
        if name.startswith(('java.', 'javax.')):
            return name
        if name.startswith('com.gtocore.api.electrochemistry.'):
            target = 'cc.aoii.chemistry.electrochemistry.' + name.rsplit('.', 1)[1]
            return target if target in self.known else None
        if name.startswith('com.gtocore.'):
            name = name.replace('com.gtocore.', 'dev.gtoceum.core.', 1)
            return name if name in self.known else None
        if name in self.known:
            return name
        if name.startswith('com.gtolib.'):
            return None
        *package, simple = name.split('.')
        candidates = self.by_name[simple]
        if len(candidates) > 1 and package[0] in ('net', 'com', 'org', 'it'):
            # The candidate that shares the most package names, if one does
            best, second = sorted(((len({*package} & {*other.split('.')[:-1]}), other) for other in candidates),
                                  reverse=True)[:2]
            return best[1] if best[0] > second[0] and best[0] >= 2 else None
        return next(iter(candidates)) if len(candidates) == 1 else None

    def port_imports(self, text):
        """Points the imports to core's classes. Imports of missing classes go away."""
        def line(match):
            static, name, wildcard = match.groups()
            if static:
                owner, member = (name, '*') if wildcard else name.rsplit('.', 1)
                target = self.resolve(owner)
                return f'import static {target}.{member};' if target else ''
            if wildcard:
                package = re.sub(r'^com\.gtocore\.', 'dev.gtoceum.core.', name)
                return f'import {package}.*;' if package in self.packages else ''
            target = self.resolve(name)
            return f'import {target};' if target else ''

        return re.sub(r'^import (static )?([\w.$]+?)(\.\*)?;', line, text, flags=re.M)


def class_names(text):
    """Renames the classes that have another name in core or its libraries, and GTOCore's namespace."""
    text = re.sub(r'\bResourceLocation\b', 'Identifier', text)
    text = re.sub(r'new Identifier\(([^,()]+),', r'Identifier.fromNamespaceAndPath(\1,', text)
    text = text.replace('new Identifier(', 'Identifier.parse(')
    text = re.sub(r'\bGTOCore\.', 'GtoceumCore.', text)
    if 'import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;' in text:
        text = re.sub(r'(?<![\w.])RecipeBuilder\b', 'GTRecipeBuilder', text)
    if 'import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;' in text:
        text = re.sub(r'(?<![\w.])RecipeType\b(?!<)', 'GTRecipeTypeEntry', text)
    return text.replace('"gtocore:', '"gtoceum_core:')


# Leaving out ---------------------------------------------------------------------------------------------------------

class Omission(NamedTuple):
    reason: str
    description: str
    kind: str


def outer_spans(spans):
    """The spans that are not inside another."""
    result = []
    for span in sorted(set(spans), key=lambda span: (span[0], -span[1])):
        if not result or span[0] >= result[-1][1]:
            result.append(span)
    return result


class Ported:
    """A file being ported, and what was left out of it."""

    def __init__(self, source, path, text):
        self.source, self.path, self.text = source, path, text
        self.omissions = []

    def edit(self, edits):
        """Applies {(start, end): replacement}, except inside a larger edit.

        An Omission as the replacement leaves the text out and None does so without mentioning it, both together with
        the lines that the text has to itself."""
        for start, end in reversed(outer_spans(edits)):
            replacement = edits[start, end]
            if not isinstance(replacement, str):
                if replacement:
                    self.omissions.append(replacement)
                line_start = self.text.rfind('\n', 0, start) + 1
                line_end = self.text.find('\n', end)
                line_end = len(self.text) if line_end < 0 else line_end
                if not self.text[line_start:start].strip() and not self.text[end:line_end].strip():
                    start, end = line_start, min(line_end + 1, len(self.text))
                replacement = ''
            self.text = self.text[:start] + replacement + self.text[end:]

    def left_out(self, kinds):
        """What was left out, in words, from {kind: name}."""
        counts = Counter(omission.kind for omission in self.omissions)
        parts = [f'{counts[kind]} {name}{"s" if counts[kind] != 1 else ""}'
                 for kind, name in kinds.items() if counts[kind]]
        return ' and '.join([*[', '.join(parts[:-1])] * (len(parts) > 1), *parts[-1:]])


def by_reason(omissions):
    """[(reason, {source: descriptions})] of (source, omission) pairs, starting with the most frequent reason."""
    reasons = defaultdict(lambda: defaultdict(list))
    for source, omission in omissions:
        reasons[omission.reason][source].append(omission.description)
    return sorted(((reason, dict(sorted(sources.items()))) for reason, sources in reasons.items()),
                  key=lambda entry: (-sum(map(len, entry[1].values())), entry[0]))


# Fixes ---------------------------------------------------------------------------------------------------------------
# A fix gets the text, the position of an error and the match of its message. It returns (start, end, replacement).

MATERIAL = r'(?:MaterialRegistryEntry|Material)'
ITEM = r'(?:Item|Block|ItemEntry<[^,()]*>|BlockEntry<[^,()]*>|ItemLike|RegistryEntry<[^,()]*>)'
NUMBER = r'(?:int|long)'


def call_at(text, position, names):
    """(start, end, name, arguments) of the call to one of the names that starts near the position."""
    match = re.compile(rf'\.?\s*({"|".join(names)})\(').search(text, max(0, position - 1), position + 60)
    if not match or match.start() > position + 2:
        return None
    arguments = argument(text[match.start():], match[0].lstrip())
    return match.start(1), match.end() + len(arguments) + 1, match[1], split_args(arguments)


def fluid_amount(text, position, _):
    """outputFluids(material, [key,] amount): GregTech Modern 8 takes the material's fluid stack."""
    match call_at(text, position, ['outputFluids', 'inputFluids', 'notConsumableFluid']):
        case start, end, name, [material, *amount] if len(amount) in (1, 2):
            return start, end, f'{name}({material}.getFluid({", ".join(amount)}))'


def fluid_stack(text, position, _):
    """inputFluids(fluid, amount): GregTech Modern 8 takes a fluid stack."""
    match call_at(text, position, ['outputFluids', 'inputFluids']):
        case start, end, name, [fluid, amount]:
            return start, end, f'{name}(new FluidStack({fluid}, (int) ({amount})))'


def item_stack(text, position, _):
    """chancedOutput(item, [count,] chance) and notConsumable(item, count): GregTech Modern 8 takes an item stack."""
    match call_at(text, position, ['chancedOutput', 'chancedInput', 'notConsumable']):
        case start, end, 'notConsumable', [item, count]:
            return start, end, f'notConsumable(new ItemStack({item}, {count}))'
        case start, end, name, [item, *count, chance] if len(count) < 2:
            return start, end, f'{name}(new ItemStack({", ".join([item, *count])}), {chance})'


def item_id(text, position, _):
    """notConsumable("id"): GTOLib looked the item up."""
    match call_at(text, position, ['notConsumable', 'inputItems', 'outputItems']):
        case start, end, name, [item, *rest] if item.startswith('"'):
            return start, end, f'{name}({", ".join([f"RegistriesUtils.getItem({item})", *rest])})'


def crafting_result(text, position, message):
    """GregTech Modern 8's crafting helpers take an item stack as the result."""
    call, types = call_at(text, position, [message[1]]), split_args(message[2])
    result = next((i + 1 for i, name in enumerate(types) if name in ('Identifier', 'String')), None)
    if not call or not result or result >= len(call[3]) or not re.fullmatch(ITEM, types[result]):
        return None
    start, end, name, arguments = call
    arguments[result] = f'new ItemStack({arguments[result]})'
    return start, end, f'{name}({", ".join(arguments)})'


def entry_value(text, position, _):
    """A registry entry where GregTech Modern 8 takes the registered object."""
    match = re.compile(r'[\w.]+').match(text, position)
    if match and not text.startswith('(', match.end()):
        return match.end(), match.end(), '.get()'


FIXES = [(re.compile(pattern), fix) for pattern, fix in {
    rf'no suitable method found for (?:outputFluids|inputFluids|notConsumableFluid)\({MATERIAL},(?:FluidStorageKey,)?'
    rf'{NUMBER}\)': fluid_amount,
    rf'no suitable method found for (?:outputFluids|inputFluids)\(Fluid,{NUMBER}\)': fluid_stack,
    rf'no suitable method found for (?:chancedOutput|chancedInput|notConsumable)\({ITEM},int(?:,int)?\)': item_stack,
    r'no suitable method found for (?:notConsumable|inputItems|outputItems)\(String(?:,int)?\)': item_id,
    r'no suitable method found for (add\w+Recipe)\(([^)]*)\)': crafting_result,
    r'incompatible types: (?:MaterialRegistryEntry cannot be converted to Material|TagPrefixEntry cannot be converted '
    r'to TagPrefix|GTRecipeTypeEntry cannot be converted to GTRecipeType)$': entry_value,
    r'incompatible types: MachineEntry<MultiblockMachineDefinition> cannot be converted to '
    r'(?:Multiblock)?MachineDefinition': entry_value,
}.items()]
FIX_IMPORTS = {'new ItemStack(': 'net.minecraft.world.item.ItemStack',
               'new FluidStack(': 'net.neoforged.neoforge.fluids.FluidStack',
               'RegistriesUtils.': 'dev.gtoceum.core.utils.RegistriesUtils'}


def fix(text, position, message):
    for pattern, repair in FIXES:
        if match := pattern.search(message):
            return repair(text, position, match)
    return None


# Rounds --------------------------------------------------------------------------------------------------------------

def compile_errors(ported):
    """{file: [(position, message)]} of the errors that javac finds."""
    # Intermediate rounds often do not compile, so they stay out of the source tree.
    work = CORE / 'build/port'
    files = {}
    for file in ported:
        path = work / 'src' / file.path.relative_to(CORE_JAVA)
        files[path] = file
        write_changed(path, file.text)
    arguments = ['-d', work / 'classes', '-cp', os.pathsep.join(classpath()), '-sourcepath', CORE_JAVA.parents[2],
                 '-implicit:none', '-proc:none', '-encoding', 'UTF-8', '-nowarn', '-Xmaxerrs', '1000000',
                 '--release', '25', *files]
    write_changed(work / 'args.txt', '\n'.join(f'"{str(text).replace("\\", "\\\\")}"' for text in arguments))
    # The messages are read in English, whatever language the computer has.
    result = subprocess.run([use_jdk() / 'bin/javac', '-J-Duser.language=en', f'@{work / "args.txt"}'],
                            stderr=subprocess.PIPE, text=True, errors='replace')
    errors, lines = defaultdict(list), result.stderr.splitlines()
    for number, line in enumerate(lines):
        if not (match := ERROR.match(line)):
            continue
        path, message = Path(match[1]).resolve(), match[3]
        if path not in files:
            raise ValueError(f'Error outside the ported files: {line}')
        caret = next((line.index('^') for line in lines[number + 1:number + 4] if line.strip() == '^'), 0)
        symbol = next((line.strip() for line in lines[number + 1:number + 6] if line.strip().startswith('symbol:')), '')
        text = files[path].text
        start = 0
        for _ in range(int(match[2]) - 1):
            start = text.index('\n', start) + 1
        errors[files[path]].append((start + caret, f'{message} {symbol}'.strip()))
    if result.returncode and not errors:
        raise ValueError(result.stderr)
    return errors


def reason(message):
    if message == 'package CustomItems does not exist':
        # Its covers, virtual providers and terminal are left out with it.
        return 'mod gtmthings, not in the pack'
    if match := re.search(r'symbol:\s+(\w+) (\w+)(\S*)', message):
        kind, name, arguments = match.groups()
        return f'{name}{arguments if re.fullmatch(r"[\w(),.<>\[\]]*", arguments) else "(...)"} ({kind})'
    return message


def rank(message):
    """Of the errors in a statement, a missing class tells the most, and a missing method the least."""
    kinds = ['symbol:   class ', 'package ', 'symbol:   variable ', '']
    return next(index for index, kind in enumerate(kinds) if kind in message)


def compile_and_leave_out(ported, blame):
    """Compiles the files until no error is left. `blame(file, source, position, reason)` returns {span: Omission}."""
    for number in range(1, 200):
        errors = compile_errors(ported)
        print(f'round {number}: {sum(map(len, errors.values()))} errors')
        if not errors:
            return
        for file, found in errors.items():
            source, edits = Source(file.text), {}
            for position, message in sorted(found, key=lambda error: rank(error[1])):
                repair = fix(file.text, position, message)
                if repair and repair[2] != file.text[repair[0]:repair[1]]:
                    edits[repair[:2]] = repair[2]
                elif omissions := blame(file, source, position, reason(message)):
                    edits = omissions | edits
                else:
                    raise ValueError(f'No statement to leave out in {file.source}: {message}')
            file.edit(edits)
            for name, imported in FIX_IMPORTS.items():
                if name in file.text:
                    file.text = add_import(file.text, imported)
    raise ValueError('The files still have errors after 200 rounds.')
