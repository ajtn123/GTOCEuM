# SPDX-License-Identifier: MIT
"""Condenses the logs of builds and test runs. Each problem names the first line that has it."""
import json
import re

FAILURE = re.compile(r"(?i)BUILD FAILED|Execution failed for task|Compilation failed|FAILURE:|"
                     r"^\S.*\.java:(?:\d+:)? (?:error|错误)|^error:|^e: |^错误|编译失败|测试失败|"
                     r"^\w+Error:|^Caused by: .*Exception:|^Traceback \(most recent call last\):|"
                     r"couldn't parse data file|names a missing (?:item|block|fluid)|/ERROR\]")
PASS = re.compile(r'All (\d+) required tests? passed|(\d+) passed\b', re.I)
FAIL = re.compile(r'(\d+) (?:required )?tests? failed|tests? (\d+) failed|failed:\s*(\d+)', re.I)
RECIPE = re.compile(r'Added (\d+) recipes ported from GTOCore')
CONFLICT = re.compile(
    r'(?:failed to add recipe from staging into lookup DB|Attempted to add GTRecipe): ([^\s,]+)')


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
        if m := CONFLICT.search(line):
            conflicts.add(m[1])
        failed = FAIL.search(line)
        if failed:
            tests["failed"] = int(next(x for x in failed.groups() if x))
        if (failed and tests["failed"]) or FAILURE.search(line) or re.search(
                r'Recipe gtoceum_core:\S+ is trying to add more (inputs|outputs)', line):
            message = line.split(']: ', 1)[-1].strip()
            label = None
            if 'Invalid REFMAP JSON in :' in line and 'Expected BEGIN_OBJECT but was STRING' in line:
                label = 'Unnamed mixin refmap'
            elif previous == 'update-check' and line.startswith('Caused by:'):
                label = 'Mod update check'  # Other mods look for updates and catch their own errors.
            group = known if label else problems
            key = label or message[:280]
            entry = group.setdefault(key, {"line": number, "text": key, "count": 0})
            entry["count"] += 1
        if 'Failed to process update information' in line:
            previous = 'update-check'
        elif line.startswith('['):
            previous = ''
    status = 'failed' if exit_code or problems or conflicts else 'passed' if complete else 'incomplete'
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


def diagnose(log, as_json=False, exit_code=None):
    report = analyze(log.read_text(encoding='utf-8-sig', errors='replace'), exit_code)
    if as_json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        display(report)
    return exit_code or int(report['status'] != 'passed')
