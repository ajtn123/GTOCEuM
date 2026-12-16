# SPDX-License-Identifier: MIT
"""Offline report of documented reference pins and local checkout drift."""
import argparse
import json
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "docs/core-port.md"
CHECKOUTS = {
    "GTOCore-Main": "GTOCore-Main",
    "GTOCore": "GTOCore",
    "GregTech Odyssey pack": "GregTech-Odyssey",
    "GregTech Modern GTO": "GregTech-Modern",
    "GTOUtils": "GTOUtils",
    "GTORenders": "GTORenders",
    "DataSyncLib": "DataSyncLib",
    "RecipeSearch": "RecipeSearch",
    "Botania GTO": "Botania-gto",
    "Applied Energistics 2 GTO": "Applied-Energistics-2-gto",
    "ExtendedAE GTO": "ExtendedAE-GTO-Edition",
    "Ars Nouveau GTO": "Ars-Nouveau-gto",
}
PIN = re.compile(r"`([0-9a-f]{7,40})`")


def references():
    refs = {}
    for line in DOC.read_text(encoding="utf-8").splitlines():
        if not line.startswith("| "):
            continue
        columns = [cell.strip() for cell in line.strip("|").split("|")]
        name = columns[0]
        if name not in CHECKOUTS:
            continue
        # The source table has four columns. The dependency table ends with
        # the checkout revision, even if the required version pins an older commit.
        cell = columns[1] if len(columns) == 4 else columns[-1]
        match = PIN.match(cell)
        if match:
            refs[name] = {"name": name, "path": "local/original/" + CHECKOUTS[name], "pin": match[1]}
    missing = CHECKOUTS.keys() - refs.keys()
    if missing:
        raise ValueError(f"Missing checkout revisions in {DOC}: {sorted(missing)}")
    return list(refs.values())


def git(path, *args):
    try:
        p = subprocess.run(["git", "-C", str(path), *args], capture_output=True, text=True, timeout=4)
    except (OSError, subprocess.TimeoutExpired):
        return None
    return p.stdout.strip() if p.returncode == 0 else None


def report():
    result = []
    for ref in references():
        row = dict(ref)
        repo = ROOT / ref["path"]
        if not (repo / ".git").exists():
            row.update(status="missing")
        else:
            head = git(repo, "rev-parse", "--short=12", "HEAD")
            full = git(repo, "rev-parse", "HEAD")
            pin = git(repo, "rev-parse", ref["pin"] + "^{commit}")
            status = git(repo, "status", "--porcelain")
            if head is None or full is None or status is None:
                row.update(status="unavailable")
            else:
                counts = git(repo, "rev-list", "--left-right", "--count", f"{ref['pin']}...HEAD") if pin else None
                ahead = behind = None
                if counts:
                    fields = counts.split()
                    if len(fields) == 2:
                        behind, ahead = map(int, fields)
                row.update(status="present", head=head, dirty=bool(status), pin_resolves=pin is not None,
                           commits_ahead=ahead, commits_behind=behind, at_pin=bool(pin and pin == full))
        result.append(row)
    return result


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--json", action="store_true", help="emit JSON")
    args = ap.parse_args()
    rows = report()
    if args.json:
        print(json.dumps(rows, indent=2))
    else:
        for row in rows:
            if row["status"] == "present":
                if row["pin_resolves"]:
                    drift = "at pin" if row["at_pin"] else f"{row['commits_ahead']} ahead, {row['commits_behind']} behind"
                else:
                    drift = "documented pin unavailable locally"
                tree = "dirty" if row["dirty"] else "clean"
                print(f"{row['name']}: HEAD {row['head']} ({drift}, {tree})")
            else:
                print(f"{row['name']}: {row['status']}")

if __name__ == "__main__":
    main()
