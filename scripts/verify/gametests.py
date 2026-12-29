# SPDX-License-Identifier: MIT
"""Runs core's GameTests, alone or in the staged pack, and checks the log and the report."""
import re
import xml.etree.ElementTree as ET
from contextlib import redirect_stdout

import diagnose
from audit import routes, survival
from build import check_core_jar
from verify.instances import staged_pack
from workspace import CORE, LOGS, ROOT, git, gradle, logged

TESTS = CORE / 'src/gameTest/resources/data/gtoceum_core/test_instance'
METEORITES = CORE / 'src/main/resources/data/gtoceum_core/meteorite_recipes'
RELOAD = 'datapack_reload'  # The test that reloads the whole pack.


def run_tests(name, run, test, *tasks, reload=False):
    if test and not (TESTS / f'{test}.json').is_file():
        raise ValueError(f'No GameTest {test}. The names are those of the files in {TESTS.relative_to(ROOT)}.')
    results = run / 'gameTestServer/gametest-report.xml'
    results.unlink(missing_ok=True)
    selection = [f'-Pgame_tests=gtoceum_core:{test}'] if test else []
    text = logged(gradle(*tasks, 'runGameTestServer', *selection), f'{name}-focused' if test else name)
    report = diagnose.analyze(text, 0)
    if report['problems']:
        diagnose.display(report)
    if not results.exists():
        raise ValueError(f'The run wrote no {results}')
    check_results(report, results, test, reload)
    return text, report


def check_results(report, results, test=None, reload=False, namespace='gtoceum_core'):
    """All requested tests, and no others, must pass without new problems in the log."""
    try:
        cases = list(ET.parse(results).iter('testcase'))
    except ET.ParseError as error:
        raise ValueError(f'{results} is not complete: {error}') from error
    tests = [test] if test else [path.stem for path in TESTS.glob('*.json')]
    expected = {f'{namespace}:{name}' for name in tests}
    names = {case.get('name') for case in cases}
    failed = [case.get('name') for case in cases
              if any(case.find(kind) is not None for kind in ('failure', 'error', 'skipped'))]
    if names != expected or failed:
        raise ValueError(f'Unexpected results in {results}. Missing {sorted(expected - names)[:5]}, failed {failed[:5]}')
    if report['status'] != 'passed':
        raise ValueError('The log has new problems.')
    counts = report['recipe_ids']
    if reload and (len(counts) < 2 or len(set(counts)) != 1):
        raise ValueError(f'The number of recipes changed when the pack reloaded: {counts}')


def verify_core(test=None):
    text, report = run_tests('verify-core', CORE / 'run', test, *([] if test else ['build']))
    if not test:
        check_core_jar()
    diagnose.display(report)


def checkout_revision():
    revision = git('rev-parse', 'HEAD').strip()
    return revision + ('-dirty' if git('status', '--porcelain') else '')


def verify_pack(test=None, reuse=False, build_local=False):
    run = staged_pack(reuse, build_local)
    reload = test in (None, RELOAD)
    options = [f'-Pgame_run_root={run}', '-Ppack_smoke_reload=true']
    if reload:
        options.append(f'-Ppack_smoke_revision={checkout_revision()}')
    text, report = run_tests('verify-pack', run, test, *options, reload=reload)
    if reload:
        counts = [int(count) for count in re.findall(r'Ars Meteorites/\]: Loaded (\d+) meteorite recipes', text)]
        expected = len(list(METEORITES.glob('*.json'))) + 1  # Ars Meteorites brings one.
        if len(counts) < 2 or set(counts) != {expected}:
            raise ValueError(f'Expected {expected} meteorites before and after the reload, got {counts}')
        folder = run / 'gameTestServer'
        routes.audit_routes(folder / 'routes-before.json', folder / 'routes-after.json', check=True)
    if not test:
        log = LOGS / 'survival.log'
        with log.open('w') as out, redirect_stdout(out):
            survival.audit_survival(check=True)
        print(*log.read_text().splitlines()[-2:], sep='\n')
    diagnose.display(report)
