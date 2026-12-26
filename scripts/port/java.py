# SPDX-License-Identifier: MIT
"""Reads and edits Java source: declarations, calls and their arguments, imports, and the statement at a position."""
import json
import re

# A `{` after these opens a list of statements or members, not an array initializer
_BLOCK_AFTER = re.compile(r'(\)|->|\belse|\btry|\bfinally|\bdo|\bstatic|[\w>])\s*$')
# A statement that ends with `}` continues when one of these follows
_CONTINUES = re.compile(r'\s*(else\b|catch\b|finally\b|while\b|[;,.)\]]|\?|:)')


def snake(name):
    return re.sub(r'(?<!^)([A-Z])', r'_\1', name).lower()


def statements(source, entry='ItemEntry'):
    """Yields (type, field, initializer) for each `public static final <entry><...> FIELD = ...;` declaration."""
    start = re.compile(r'public static final ' + entry + (r' +(\w+) = ' if '[' in entry else r'<(.+?)> +(\w+) = '))
    pos = 0
    while m := start.search(source, pos):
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
    opening = re.match(r'(\w+)\(', init)
    arguments = argument(init, opening[0])
    return opening[1], split_args(arguments), init[opening.end() + len(arguments) + 1:].strip()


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


def string(literal):
    return json.loads(literal)


def replace_calls(text, opening, convert):
    """Replaces each `opening(...)` call, whose argument text convert maps to the replacement."""
    out, pos = [], 0
    while (i := text.find(opening, pos)) >= 0:
        if opening[0].isalpha() and i > 0 and (text[i - 1].isalnum() or text[i - 1] in '_.'):
            out.append(text[pos:i + len(opening)])
            pos = i + len(opening)
            continue
        arg = argument(text[i:], opening)
        end = i + len(opening) + len(arg) + 1
        replacement, end = convert(arg, text, end)
        out.append(text[pos:i] + replacement)
        pos = end
    out.append(text[pos:])
    return ''.join(out)


def replace(text, replacements):
    """Makes {old: new} replacements in turn. One that finds nothing is an error: GTOCore's file has changed."""
    for old, new in replacements.items():
        if old not in text:
            raise ValueError(f'GTOCore changed this text. Review its rewrite: {old}')
        text = text.replace(old, new)
    return text


def sub(pattern, replacement, text, count=0):
    """re.sub for a pattern that has to match, exactly `count` times if that is given."""
    text, found = re.subn(pattern, replacement, text)
    if not found or count and found != count:
        raise ValueError(f'GTOCore changed this text. Review its rewrite: {pattern}')
    return text


def add_import(text, name, static=False):
    line = f'import {"static " if static else ""}{name};'
    if line in text:
        return text
    return re.sub(r'^(package [^;]+;\n)', lambda m: m.group(1) + '\n' + line + '\n', text, count=1, flags=re.M)


def tidy_imports(text):
    """Sorts the imports, static ones last, and leaves out classes that the file does not name."""
    imports = set(re.findall(r'^import [^;]+;$', text, re.M))
    text = re.sub(r'^import [^;]+;\n', '', text, flags=re.M)
    names = set(re.findall(r'\w+', text))
    used = sorted(line for line in imports if line.endswith('*;') or re.search(r'(\w+);$', line)[1] in names)
    blocks = [[line for line in used if line.startswith('import static ') == static] for static in (False, True)]
    head = ''.join('\n' + '\n'.join(block) + '\n' for block in blocks if block)
    return re.sub(r'^(package [^;]+;\n)\n*', lambda m: m[1] + head + '\n', text, count=1, flags=re.M)


def mask(text):
    """The text with comments, strings and character literals blanked out (same length, newlines kept)."""
    out, i, n = list(text), 0, len(text)

    def blank(a, b):
        for k in range(a, b):
            if out[k] != '\n':
                out[k] = ' '

    while i < n:
        c = text[i]
        if c == '/' and text.startswith('//', i):
            j = text.find('\n', i)
            j = n if j < 0 else j
            blank(i, j)
            i = j
        elif c == '/' and text.startswith('/*', i):
            j = text.find('*/', i + 2) + 2
            blank(i, j)
            i = j
        elif c == '"' and text.startswith('"""', i):
            j = text.find('"""', i + 3) + 3
            blank(i + 1, j - 1)
            i = j
        elif c in '"\'':
            j = i + 1
            while text[j] != c:
                j += 2 if text[j] == '\\' else 1
            blank(i + 1, j)
            i = j + 1
        else:
            i += 1
    return ''.join(out)


class Source:
    """Masked Java source with its bracket pairs, for finding statements."""

    def __init__(self, text):
        self.masked = mask(text)
        self.close = {}
        stack = []
        for i, c in enumerate(self.masked):
            if c in '([{':
                stack.append(i)
            elif c in ')]}':
                if stack:
                    self.close[stack.pop()] = i

    def statements(self, start, end):
        """(start, end) of each statement or member between start and end, one level deep."""
        masked, result, i = self.masked, [], start
        while i < end:
            while i < end and masked[i].isspace():
                i += 1
            if i >= end:
                break
            s, j = i, i
            while j < end:
                c = masked[j]
                if c in '([':
                    j = self.close[j] + 1
                elif c == '{':
                    opening, j = j, self.close[j] + 1
                    # A bare scope is a complete statement, even when followed by another scope or a while loop.
                    if opening == s:
                        break
                    if _BLOCK_AFTER.search(masked[max(s, opening - 40):opening]) and not _CONTINUES.match(masked, j):
                        break
                elif c == ';':
                    j += 1
                    if not re.match(r'\s*else\b', masked[j:j + 20]):
                        break
                elif c == '}':
                    break  # end of the enclosing block
                else:
                    j += 1
            result.append((s, j))
            i = j if j > s else j + 1
        return result

    def blocks(self, start, end):
        """(open, close) of each statement block directly inside a statement: bodies of methods, classes, loops and
        lambdas, but not array initializers."""
        result, j = [], start
        while j < end:
            if self.masked[j] == '{':
                close = self.close[j]
                if j == start or _BLOCK_AFTER.search(self.masked[max(start, j - 40):j]):
                    result.append((j + 1, close))
                else:
                    result.extend(self.blocks(j + 1, close))
                j = close + 1
            else:
                j += 1
        return result

    def chain(self, pos, start=0, end=None):
        """[(statement, (block start, block end))] for the statements that contain pos, outermost first."""
        end = len(self.masked) if end is None else end
        for s, e in self.statements(start, end):
            if s <= pos < e:
                for bs, be in self.blocks(s, e):
                    if bs <= pos < be:
                        inner = self.chain(pos, bs, be)
                        if inner:
                            return [((s, e), (start, end))] + inner
                return [((s, e), (start, end))]
        return []

    def innermost(self, pos, start=0, end=None):
        """(start, end) of the innermost statement or member that contains pos."""
        end = len(self.masked) if end is None else end
        for s, e in self.statements(start, end):
            if s <= pos < e:
                for bs, be in self.blocks(s, e):
                    if bs <= pos < be:
                        inner = self.innermost(pos, bs, be)
                        if inner:
                            return inner
                return s, e
        return None
