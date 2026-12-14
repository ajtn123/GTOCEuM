# SPDX-License-Identifier: MIT
"""Condense build, converter and NeoForge logs. Keep diagnostics tied to their first log line."""
import argparse
import json
import re
import sys
from pathlib import Path

# Keep the allowlist narrow. A missing tag on a different recipe is a new problem.
BASELINE = {
    "steam_bath": "c:screws/rubber",
    "steam_separator": "c:gears/rubber",
    "steam_ore_washer": "c:screws/rubber",
}
FAILURE = re.compile(r"(?i)BUILD FAILED|Execution failed for task|Compilation failed|FAILURE:|"
                     r"^\S.*\.java:(?:\d+:)? (?:error|错误)|^error:|^e: |^错误|编译失败|测试失败|"
                     r"^\w+Error:|^Caused by: .*Exception:|^Traceback \(most recent call last\):|"
                     r"couldn't parse data file|names a missing (?:item|block|fluid)|/ERROR\]")
PASS = re.compile(r'All (\d+) required tests? passed|(\d+) passed\b', re.I)
FAIL = re.compile(r'(\d+) (?:required )?tests? failed|tests? (\d+) failed|failed:\s*(\d+)', re.I)
RECIPE = re.compile(r'Added (\d+) recipes ported from GTOCore')


def baseline(line):
    for name, tag in BASELINE.items():
        if f"gtoceum_core:shaped/{name}'" in line and f"Missing tag: '{tag}'" in line:
            return f"{name} missing {tag}"
    if m := re.search(r'names a missing item gtoceum_core:(algae_access_hatch|pigment_mixer)\s*$', line):
        return 'Missing item ' + m[1]
    if m := re.search(r'names a missing block (ad_astra:steel_block|farmersdelight:rich_soil|'
                      r'ars_nouveau:smooth_sourcestone|botania:mana_glass)\s*$', line):
        return 'Missing optional block ' + m[1]
    if "Couldn't load advancements: [dungeons_arise:find_thornborn_towers, dungeons_arise:find_fishing_hut]" in line:
        return 'Dungeons Arise advancement links'
    if 'Invalid REFMAP JSON in :' in line and 'Expected BEGIN_OBJECT but was STRING' in line:
        return 'Unnamed mixin refmap'
    return None


def analyze(text, exit_code=None):
    known, problems, conflicts = {}, {}, set()
    tests = {"passed": None, "failed": None}
    recipes = []
    complete = exit_code is not None
    previous = ''
    for number, raw in enumerate(text.splitlines(), 1):
        line = raw.strip()
        if m := RECIPE.search(line):
            recipes.append(int(m[1]))
        if m := PASS.search(line):
            tests["passed"] = int(m[1] or m[2])
            complete = True
        if 'BUILD SUCCESSFUL' in line:
            complete = True
        if m := re.search(r'failed to add recipe from staging into lookup DB: (gtoceum_core:\S+)', line):
            conflicts.add(m[1])
        failed = FAIL.search(line)
        if failed:
            tests["failed"] = int(next(x for x in failed.groups() if x))
        if (failed and tests["failed"]) or FAILURE.search(line):
            message = line.split(']: ', 1)[-1].strip()
            label = baseline(line)
            # Third-party network update checks have their own caught exceptions.
            if previous == 'update-check' and line.startswith('Caused by:'):
                label = 'Mod update check'
            group = known if label else problems
            key = label or message[:280]
            entry = group.setdefault(key, {"line": number, "text": key, "count": 0})
            entry["count"] += 1
        if 'Failed to process update information' in line:
            previous = 'update-check'
        elif line.startswith('['):
            previous = ''
    status = 'failed' if exit_code or problems else 'passed' if complete else 'incomplete'
    return dict(status=status, exit_code=exit_code, tests=tests, recipe_ids=recipes,
                known=list(known.values()), problems=list(problems.values()), conflicts=sorted(conflicts))


def display(report):
    print(report['status'].upper(), end='  ')
    fields = [f"{n} tests {k}" for k, n in report['tests'].items() if n is not None]
    if ids := report['recipe_ids']:
        fields.append('recipe IDs ' + ' -> '.join(map(str, ids)))
    for key in ('problems', 'known', 'conflicts'):
        if report[key]:
            fields.append(f"{len(report[key])} {key}")
    print(' | '.join(fields))
    for entry in report['problems'][:8]:
        print(f"  L{entry['line']}  {entry['text']}")
    if report['status'] == 'failed' and not report['problems']:
        print(f"  Process exited with code {report['exit_code']}. Check the end of the log.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", type=Path)
    parser.add_argument("--json", action="store_true")
    parser.add_argument("--exit-code", type=int)
    args = parser.parse_args()
    try:
        report = analyze(args.log.read_text(encoding="utf-8-sig", errors="replace"), args.exit_code)
    except OSError as exc:
        print(exc, file=sys.stderr)
        return args.exit_code or 2
    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        display(report)
    return args.exit_code or int(report['status'] != 'passed')


if __name__ == "__main__":
    sys.exit(main())
