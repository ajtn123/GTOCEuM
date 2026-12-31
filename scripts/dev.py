# SPDX-License-Identifier: MIT
# /// script
# requires-python = ">=3.15"
# dependencies = ["ruamel.yaml==0.18.16"]
# ///
"""The commands of dev.ps1. Anything else is a task for core's Gradle, for example `.\\dev.ps1 runGameTestServer`."""
import argparse
import subprocess
import sys
from importlib import import_module
from pathlib import Path

from port.pipeline import STEPS
from workspace import gradle
lazy from audit.graph import TIERS


def number(text):
    if not text.isdecimal() or int(text) == 0:
        raise argparse.ArgumentTypeError(f'{text} is not a positive whole number')
    return int(text)


def voltage_tier(text):
    for tier in TIERS:
        if tier.lower() == text.lower():
            return tier
    raise argparse.ArgumentTypeError(f'{text} is not one of {", ".join(TIERS)}')


class Commands:
    """The parser. A command names the function that it calls, as module:function, with its options as arguments."""

    def __init__(self):
        self.parser = argparse.ArgumentParser(prog='dev.ps1', description=__doc__, suggest_on_error=True)
        self.group = self.parser.add_subparsers(metavar='command', required=True)

    def add(self, name, function, help, **arguments):
        command = self.group.add_parser(name, help=help, description=help)
        command.set_defaults(function=function, **arguments)
        return command

    @property
    def names(self):
        return self.group.choices.keys()


def with_json(command):
    command.add_argument('--json', dest='as_json', action='store_true', help='print JSON')
    return command


def with_staging(command):
    mode = command.add_mutually_exclusive_group()
    mode.add_argument('--reuse', action='store_true', help='keep the staged pack as it is')
    mode.add_argument('--build-local', action='store_true', help='build the mods in mods/ first')
    return command


def with_timeout(command):
    command.add_argument('--timeout-scale', type=number, default=1, metavar='N',
                         help='multiply the session, phase or test server watchdog timeout by N on slower machines')
    return command


def with_targets(command):
    command.add_argument('targets', nargs='*', metavar='ID', help='show how to get these items or fluids')
    command.add_argument('--tier', type=voltage_tier, help='only use machines up to this one, for example HV')
    command.add_argument('--magic', action='store_true', help='with the magic mods')
    command.add_argument('--bill', dest='count', metavar='COUNT', type=number,
                         help='list the raw materials for this many')
    command.add_argument('--check', action='store_true', help='fail if a route is broken')
    return command


def commands():
    cli = Commands()
    with_json(cli.add('status', 'status:status', 'count what is ported and what is left out'))
    command = with_json(cli.add('port-diff', 'status:port_diff', 'compare these counts with those of a commit'))
    command.add_argument('base', nargs='?', default='HEAD', help='HEAD without it')
    with_json(cli.add('refs', 'refs:refs', 'compare the clones in local/original with references.toml'))
    cli.add('check-tools', 'checks:check_tools', 'run the unit tests and check texts, licenses, links and manifests')
    command = with_json(cli.add('diagnose', 'diagnose:diagnose', 'condense the log of a build or a run'))
    command.add_argument('log', type=Path)
    command.add_argument('--exit-code', type=int, help='the exit code of the logged command')

    cli.add('build', 'build:build', 'build and test core and all mods')
    cli.add('build-runtime', 'build:build_mods', 'build only the JARs of the mods in mods/')
    command = cli.add('play', 'pack.distribution:play', 'start the pack from this workspace')
    command.add_argument('--fresh', action='store_true', help='in a new profile, which keeps the usual one')
    command = cli.add('pack', 'pack.distribution:pack', 'write pack.mrpack for Prism Launcher', target='launcher')
    target = command.add_mutually_exclusive_group()
    target.add_argument('--full', dest='target', action='store_const', const='client',
                        help='write pack-full.zip, which has all files of the client')
    target.add_argument('--server', dest='target', action='store_const', const='server',
                        help='write pack-server.zip with the dedicated server')
    command = cli.add('stage', 'pack.staging:stage', "install the pack for core's runs and print the folder")
    command.add_argument('--build-local', action='store_true', help='build the mods in mods/ first')
    command.add_argument('--published', dest='forks', action='store_false',
                         help='use the published mods instead of those in mods/')
    command = cli.add('pastoral-compat', 'pack.pastoral:pastoral_compat', 'write local/dev/pastoral-compat.zip')
    command.add_argument('--gallery', action='store_true', help='also verify and preview mineral and item art offline')

    command = cli.add('verify-core', 'verify.gametests:verify_core', "build core and run its GameTests")
    command.add_argument('test', nargs='?', help='run only this GameTest, without a build')
    command = cli.add('verify-chemistry', 'verify.chemistry:verify_chemistry', 'reload GT8 alone and with Chemistry')
    command.add_argument('--profile', choices=('gt8', 'chemistry'), help='run just this installation')
    command.add_argument('--client', action='store_true', help='check client models on load and reload in place of server recipes')
    command = with_staging(cli.add('verify-pack', 'verify.gametests:verify_pack', 'run the GameTests in the pack'))
    command.add_argument('test', nargs='?', help='run only this GameTest')
    command = with_staging(cli.add('verify-space', 'verify.space:verify_space',
                                   'check a new world, all dimensions, a restart and a backup on a server'))
    with_timeout(command)
    command.add_argument('--seed', type=int, default=271828, help='of the world, 271828 without it')
    scope = command.add_mutually_exclusive_group()
    scope.add_argument('--start-only', action='store_true', help='only check the start in the Overworld')
    scope.add_argument('--restore-backup', action='store_true', help='restore a backup of a factory on another server')
    command = with_staging(cli.add('verify-flight', 'verify.flight:verify_flight', 'fly and land a rocket in a client'))
    with_timeout(command)
    command.add_argument('--shaders', choices=('staged', 'off'), default='staged',
                         help='use the staged shader settings or turn them off in the flight client')
    command = with_staging(cli.add('verify-effects', 'verify.effects:verify_effects', 'capture the visual effects'))
    with_timeout(command)
    command.add_argument('--only', metavar='NAMES', help='of these effects in EffectGallery, separated by commas')
    command.add_argument('--shaders', choices=('photon', 'off', 'both'), default='photon')
    command = cli.add('verify-logins', 'verify.logins:verify_logins', 'log two clients in on a server')
    command.add_argument('--1080p', dest='full_hd', action='store_true', help='with Full HD windows')
    command.add_argument('--shader', type=Path, metavar='ZIP', help='with this shader pack')
    with_timeout(command)

    port = 'port.pipeline:port'
    cli.add('port-lang', 'port.pipeline:port_lang', 'convert the texts in localization/, also for the mods in mods/')
    cli.add('port-names', port, 'save the names that core takes from GTOCore in localization/gto/')
    command = cli.add('port-mineralogy', 'port.mineralogy:port', 'regenerate the LGPL ore catalog in Mineralogy')
    command.add_argument('--check', action='store_true', help='compare the catalog without changing any files')
    cli.add('port-all', port, 'convert Core except meteorites, leaving the separate Mineralogy catalog alone', steps=STEPS)
    for step, content in STEPS.items():
        cli.add(f'port-{step.replace("_", "-")}', port, f'convert {content}', steps=[step])
    cli.add('port-meteorites', port, 'convert the meteorites, after verify-pack', steps=['meteorites'])

    with_json(with_targets(cli.add('audit-survival', 'audit.survival:audit_survival',
                                   'find out what a player can make, starting with nothing')))
    command = with_targets(cli.add('audit-progression', 'audit.progression:audit_progression',
                                   'find out what the machines of each tier can make'))
    command.add_argument('--gaia', action='store_true', help='with the drops of the Gaia Guardian')
    command.add_argument('--expected', action='store_true', help='count chanced outputs by their average')
    command.add_argument('--exclude-machine', dest='excluded', action='append', metavar='ID', default=[],
                         help='without this machine')
    command = cli.add('audit-supply', 'audit.supply:audit_supply', 'list the sources of raw materials')
    command.add_argument('targets', nargs='*', metavar='ID')
    command.add_argument('--baseline', action='store_true', help='only of a world without machines')
    command.add_argument('--sources', action='store_true', help='also the kinds of sources')
    command = cli.add('audit-routes', 'audit.routes:audit_routes', 'compare active GT production before and after reload')
    command.add_argument('--baseline', type=Path, help='old routes file or folder of supply exports')
    command.add_argument('--baseline-pack', type=Path,
                         help='also trace survival access with the staged exports and quests of this old checkout')
    command.add_argument('--current', type=Path, help='new routes file or folder of supply exports')
    command.add_argument('--machine', dest='machines', action='append', metavar='ID', default=[],
                         help='limit the audit to this recipe type, repeat for more')
    command.add_argument('--chemistry', action='store_true', help='identify active chemistry routes at each revision')
    command.add_argument('--review', type=Path, help='JSON with manual dispositions and additions')
    command.add_argument('--output', type=Path, help='write both inventories and the review as JSON')
    command.add_argument('--survival', action='store_true', help='trace first sources in the staged pack')
    command.add_argument('--check', action='store_true', help='fail if the export changed across reload')
    cli.add('audit-cycles', 'audit.cycles:audit_cycles', 'look for recipes that multiply materials')
    command = cli.add('audit-balance', 'audit.balance:audit_balance', 'check the rules of docs/progression/balance.md')
    command.add_argument('--replay', action='store_true', help='also play the reference factory again')
    command.add_argument('--output', type=Path, metavar='FILE', help='defaults to local/dev/balance.json')
    command.add_argument('--compare-loops', type=Path, metavar='FILE',
                         help='fail if material cycles, surpluses or exchanges differ from an earlier balance report')
    command = cli.add('audit-factory', 'audit.factory:audit_factory', 'plan a factory from the start to the end')
    command.add_argument('--output', type=Path, metavar='FILE',
                         help='defaults to local/dev/factory.json or factory-alternative.json with exclusions')
    command.add_argument('--exclude-recipe', dest='excluded', action='append', metavar='ID',
                         help='replay without this production route, repeat for more')
    command.add_argument('--eu-per-tick', dest='supply', type=number, metavar='EU', help='limit its power')
    cli.add('audit-research', 'audit.research:audit_research', "compare the tech tree with GTOCore's")
    cli.add('audit-discoveries', 'audit.discoveries:audit_discoveries', 'look for research that needs its own results')
    cli.add('audit-meteorites', 'audit.meteorites:audit_meteorites', 'check what meteorites give')
    command = with_json(cli.add('audit-ores', 'audit.ores:audit_ores', 'check Mineralogy without starting Minecraft'))
    command.add_argument('--built', action='store_true', help='read GregTech, Mineralogy and Far Orbits from built JARs')
    command.add_argument('--origins', action='store_true', help='verify GTOCore port provenance and ore block ownership')
    command = cli.add('audit-harmony', 'audit.harmony:audit_harmony', 'plan the supply of the Eye of Harmony')
    command.add_argument('--batches', type=number, default=128)
    cli.add('audit-dependencies', 'audit.dependencies:audit_dependencies', 'write the dependency forest of the mods')
    cli.add('audit-parity', 'parity.compare:compare', 'compare our GregTech Modern with the GTO edition')
    return cli


def main(argv):
    cli = commands()
    first = argv[0] if argv else 'build'
    # Gradle's tasks have no hyphens, so a word with one is a command, perhaps misspelled.
    ours = first in {*cli.names, '-h', '--help'} or first[0].isalpha() and '-' in first
    if not ours or first == 'build' and len(argv) != 1:
        return subprocess.call(gradle(*(argv or ['build'])))
    arguments = {name: value for name, value in vars(cli.parser.parse_args(argv)).items() if value is not None}
    module, function = arguments.pop('function').split(':')
    result = getattr(import_module(module), function)(**arguments)
    # Commands such as stage also return their output path to Python callers. Passing that path
    # to sys.exit prints it a second time on stderr and reports an otherwise successful run as failed.
    return None if isinstance(result, Path) else result


if __name__ == '__main__':
    sys.stdout.reconfigure(line_buffering=True)  # So that its lines keep their place among those of other programs.
    try:
        sys.exit(main(sys.argv[1:]))
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        sys.exit(f'{error}')
