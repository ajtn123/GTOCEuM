# SPDX-License-Identifier: MIT
"""Use the checkout actually read by the converter for source attribution."""
from pathlib import Path
import subprocess


def revision(root):
    root = Path(root)
    if not (root / '.git').exists():
        return 'unversioned source'
    return subprocess.check_output(
        ['git', '-C', str(root), 'rev-parse', '--short=8', 'HEAD'], text=True
    ).strip()
