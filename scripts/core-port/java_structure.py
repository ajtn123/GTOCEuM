"""Finds statements in Java source, so a port script can remove the statement a compile error points into."""
# SPDX-License-Identifier: MIT
import re

# A `{` after these opens a list of statements or members, not an array initializer
_BLOCK_AFTER = re.compile(r'(\)|->|\belse|\btry|\bfinally|\bdo|\bstatic|[\w>])\s*$')
# A statement that ends with `}` continues when one of these follows
_CONTINUES = re.compile(r'\s*(else\b|catch\b|finally\b|while\b|[;,.)\]]|\?|:)')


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


def innermost(masked_or_text, pos):
    """(start, end) of the innermost statement that contains pos, for one-off lookups."""
    return Source(masked_or_text).innermost(pos)
