# SPDX-License-Identifier: MIT
"""Compares the clones in local/original/ with the commits in references.toml. Needs no network."""
import json
import subprocess
import tomllib

from workspace import LOCAL, SCRIPTS, git


def state(name, commit):
    clone = LOCAL / 'original' / name
    if not (clone / '.git').exists():
        return dict(name=name, commit=commit, status='missing')
    row = dict(name=name, commit=commit, status='present', ahead=None, behind=None,
               head=git('rev-parse', '--short=12', 'HEAD', project=clone).strip(),
               dirty=bool(git('status', '--porcelain', project=clone)))
    try:
        counts = git('rev-list', '--left-right', '--count', f'{commit}...HEAD', project=clone).split()
        row['behind'], row['ahead'] = map(int, counts)
    except subprocess.CalledProcessError:
        row['status'] = 'commit not fetched'
    return row


def refs(as_json=False):
    references = tomllib.loads((SCRIPTS / 'references.toml').read_text())
    rows = [state(name, reference['commit']) for name, reference in references.items()]
    if as_json:
        print(json.dumps(rows, indent=2))
        return
    for row in rows:
        if row['status'] != 'present':
            print(f'{row["name"]}: {row["status"]}')
            continue
        moved = f'{row["ahead"]} ahead, {row["behind"]} behind' if row['ahead'] or row['behind'] else 'at its commit'
        print(f'{row["name"]}: {row["head"]} ({moved}{", changed files" if row["dirty"] else ""})')
