"""Generates CoreMaterialBuilder's delegates from GregTech Modern's MaterialBuilder.

Usage: python gen_material_builder.py <MaterialBuilder.java> <output .java>
Each public MaterialBuilder method becomes a CoreMaterialBuilder method that records the call.
"""
# SPDX-License-Identifier: MIT
import re
import sys

def split_params(params):
    depth, cur, out = 0, '', []
    for ch in params:
        if ch == '<':
            depth += 1
        elif ch == '>':
            depth -= 1
        if ch == ',' and depth == 0:
            out.append(cur.strip())
            cur = ''
        else:
            cur += ch
    if cur.strip():
        out.append(cur.strip())
    return out


src = open(sys.argv[1], encoding='utf-8').read()
pattern = re.compile(r'((?:@SafeVarargs\s+)?)public (final )?MaterialBuilder (\w+)\(([^)]*)\)\s*\{', re.S)
seen = set()
methods = []
for m in pattern.finditer(src):
    safe, final, name, params = m.group(1), m.group(2), m.group(3), ' '.join(m.group(4).split())
    params = re.sub(r'@\w+(\([^)]*\))?\s+', '', params)
    if (name, params) in seen:
        continue
    seen.add((name, params))
    methods.append((bool(safe) or ('...' in params and '<' in params), name, params))


lines = []
for safe, name, params in methods:
    names = [p.split()[-1] for p in split_params(params)]
    ann = '    @SafeVarargs\n' if safe else ''
    mod = 'public final' if safe else 'public'
    lines.append(f'{ann}    {mod} CoreMaterialBuilder {name}({params}) {{\n'
                 f'        return step(gt -> gt.{name}({", ".join(names)}));\n    }}\n')

out = open(sys.argv[2], encoding='utf-8').read()
begin, end = '    // BEGIN GENERATED DELEGATES\n', '    // END GENERATED DELEGATES\n'
head, rest = out.split(begin)
_, tail = rest.split(end)
open(sys.argv[2], 'w', encoding='utf-8', newline='\n').write(head + begin + '\n'.join(lines) + end + tail)
print(f'{len(lines)} delegates')
