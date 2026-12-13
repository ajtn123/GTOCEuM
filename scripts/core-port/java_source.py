"""Reads registration declarations out of GTOCore's Java sources, for the port scripts."""
# SPDX-License-Identifier: MIT
import json
import pathlib
import re


def statements(source, entry='ItemEntry'):
    """Yields (type, field, initializer) for each `public static final <entry><...> FIELD = ...;` declaration."""
    start = re.compile(r'public static final ' + entry + (r' +(\w+) = ' if '[' in entry else r'<(.+?)> +(\w+) = '))
    pos = 0
    while (m := start.search(source, pos)):
        i, depth, quote = m.end(), 0, None
        while True:
            c = source[i]
            if quote:
                if c == '\\':
                    i += 1
                elif c == quote:
                    quote = None
            elif c in '"\'':
                quote = c
            elif c in '([{':
                depth += 1
            elif c in ')]}':
                depth -= 1
            elif c == ';' and depth == 0:
                break
            i += 1
        if m.lastindex == 1:
            yield m.group(0).split()[3], m.group(1), source[m.end():i].strip()
        else:
            yield m.group(1).strip(), m.group(2), source[m.end():i].strip()
        pos = i


def split_args(text):
    """Splits a call's top-level arguments."""
    args, depth, quote, cur = [], 0, None, ''
    for c in text:
        if quote:
            cur += c
            if c == quote and not cur.endswith('\\' + quote):
                quote = None
            continue
        if c in '"\'':
            quote = c
        elif c in '([{':
            depth += 1
        elif c in ')]}':
            depth -= 1
        elif c == ',' and depth == 0:
            args.append(cur.strip())
            cur = ''
            continue
        cur += c
    if cur.strip():
        args.append(cur.strip())
    return args


def call(init):
    """Returns (helper, args, chained calls text) for `helper(args)...`."""
    m = re.match(r'(\w+)\(', init)
    depth, i = 0, m.end() - 1
    for i in range(m.end() - 1, len(init)):
        if init[i] == '(':
            depth += 1
        elif init[i] == ')':
            depth -= 1
            if depth == 0:
                break
    return m.group(1), split_args(init[m.end():i]), init[i + 1:].strip()


def argument(text, opening):
    """The text inside the balanced parentheses of the first `opening` call in text, or None."""
    start = text.find(opening)
    if start < 0:
        return None
    depth = 0
    for i in range(start + len(opening) - 1, len(text)):
        depth += {'(': 1, ')': -1}.get(text[i], 0)
        if depth == 0:
            return text[start + len(opening):i]
    raise ValueError(f'Unbalanced {opening} in {text}')


def chained_calls(chain):
    """The method names called in a builder chain, at its top level."""
    names, depth = [], 0
    for m in re.finditer(r'[()]|\.(\w+)\(', chain):
        if m.group(0) == ')':
            depth -= 1
        elif m.group(0) == '(':
            depth += 1
        else:
            if depth == 0:
                names.append(m.group(1))
            depth += 1
    return names


def string(arg):
    return json.loads(arg)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8', newline='\n')


class Outputs:
    """The resource files a port script writes. Each run removes the files its last run wrote, so scripts that write
    into the same directories leave each other's files alone. The list is kept in outputs/<script>.txt."""

    def __init__(self, root, name):
        self.root = root
        self.record = pathlib.Path(__file__).parent / 'outputs' / f'{name}.txt'
        if self.record.exists():
            for line in self.record.read_text(encoding='utf-8').splitlines():
                (root / line).unlink(missing_ok=True)
        self.written = set()

    def json(self, path, data):
        write_json(path, data)
        self.written.add(path.relative_to(self.root).as_posix())

    def close(self):
        self.record.parent.mkdir(exist_ok=True)
        self.record.write_text(''.join(f'{p}\n' for p in sorted(self.written)), encoding='utf-8', newline='\n')
