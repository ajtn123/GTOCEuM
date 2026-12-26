# SPDX-License-Identifier: MIT
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

from pack import distribution
from pack.staging import Pin


def put(folder, key, value):
    target = folder / key
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(value)


class DistributionTests(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        self.patch(LOCAL=self.folder, ROOT=self.folder, build_mods=lambda: None, logged=lambda *command: '',
                   gradle=lambda *tasks: ['gradlew', *tasks])

    def patch(self, **attributes):
        patched = patch.multiple(distribution, **attributes)
        patched.start()
        self.addCleanup(patched.stop)

    def test_refresh_keeps_what_the_player_changed(self):
        source, profile = self.folder / 'staged', self.folder / 'profile'
        client = profile / 'client'
        for key in ('config/default.toml', 'config/personal.toml', 'options.txt',
                    'config/iris.properties', 'mods/old.jar', 'mods/changed.jar'):
            put(source, key, b'old')
        put(client, 'saves/world/level.dat', b'save')
        put(client, 'mods/extra.jar', b'extra')
        distribution.sync_client(source, profile)
        for key in ('config/personal.toml', 'mods/changed.jar'):
            put(client, key, b'edited')
        for key in ('config/default.toml', 'config/personal.toml', 'options.txt',
                    'config/iris.properties', 'mods/new.jar'):
            put(source, key, b'new')
        for key in ('mods/old.jar', 'mods/changed.jar'):
            (source / key).unlink()
        distribution.sync_client(source, profile)
        self.assertFalse((client / 'mods/old.jar').exists())
        for key, expected in {
            'saves/world/level.dat': b'save', 'mods/extra.jar': b'extra',
            'mods/changed.jar': b'edited', 'mods/new.jar': b'new',
            'config/personal.toml': b'edited', 'config/default.toml': b'new',
            'options.txt': b'old', 'config/iris.properties': b'old',
        }.items():
            self.assertEqual((client / key).read_bytes(), expected, key)

    def test_reject_unsafe_keys(self):
        for key in ('mods/../saves/world', 'saves/world', '/mods/test.jar', 'mods/C:/file'):
            with self.assertRaises(ValueError):
                distribution.managed_path(Path('client'), key)

    def test_launcher_downloads(self):
        pins = [Pin(f'{name}.pw.toml', folder, name, side, f'https://{host}/{name}', 'sha512', 'hash')
                for folder, name, side, host in [
                    ('mods', 'a.jar', 'client', 'cdn.modrinth.com'), ('mods', 'b.jar', 'both', 'edge.forgecdn.net'),
                    ('resourcepacks', 'pastoral.zip', 'client', 'cdn.modrinth.com')]]

        def install(root, runs):
            self.assertEqual(runs, ('client', 'server'))
            put(root, 'client/mods/a.jar', b'client')
            put(root, 'client/mods/b.jar', b'shared')
            put(root, 'server/mods/b.jar', b'shared')
            put(root, 'client/mods/local.jar', b'local')
            put(root, 'client/resourcepacks/pastoral.zip', b'downloaded')
            put(root, 'client/resourcepacks/pastoral-compat.zip', b'local pack')
            put(root, 'server/mods/server.jar', b'server')
            return pins

        put(self.folder, 'core.jar', b'core')
        self.patch(check_core_jar=lambda: None, core_jar=lambda: self.folder / 'core.jar')
        with patch.object(distribution.staging, 'install', install), \
                patch.object(distribution.licenses, 'check') as check, \
                patch.object(distribution.licenses, 'notice', return_value='notice') as notice:
            distribution.pack()
        jars = {'core.jar', 'local.jar', 'server.jar'}
        self.assertEqual({path.name for path in check.call_args.args[0]}, jars)
        self.assertEqual({path.name for path in notice.call_args.args[0]}, jars | {'pastoral-compat.zip'})
        with ZipFile(self.folder / 'pack.mrpack') as archive:
            self.assertEqual(archive.read('overrides/NOTICE.md'), b'notice')
            index = json.loads(archive.read('modrinth.index.json'))
            names = set(archive.namelist())
        downloads = {item['path']: item for item in index['files']}
        self.assertEqual({path: item['downloads'] for path, item in downloads.items()},
                         {f'{pin.folder}/{pin.name}': [pin.url] for pin in pins})
        self.assertEqual({path: item['env']['server'] for path, item in downloads.items()},
                         {'mods/a.jar': 'unsupported', 'mods/b.jar': 'required',
                          'resourcepacks/pastoral.zip': 'unsupported'})
        self.assertEqual(names, {
            'modrinth.index.json', 'overrides/NOTICE.md', 'overrides/mods/core.jar', 'client-overrides/mods/local.jar',
            'client-overrides/resourcepacks/pastoral-compat.zip', 'server-overrides/mods/server.jar'})

    def test_play_profiles(self):
        def install(root, runs):
            self.assertEqual(runs, ['client'])
            put(root / 'client', 'mods/test.jar', b'mod')

        profiles = []
        with patch.object(distribution.staging, 'install', install), \
                patch('subprocess.call', return_value=0) as launch:
            for fresh in (False, False, True, True):
                self.assertEqual(distribution.play(fresh), 0)
                *_, task, run = launch.call_args.args[0]
                self.assertEqual(task, 'runClient')
                profile = Path(run.removeprefix('-Pgame_run_root='))
                self.assertTrue((profile / 'client/mods/test.jar').is_file())
                profiles.append(profile)
        self.assertEqual(profiles[:2], [self.folder / 'play-modern'] * 2)
        self.assertEqual(len(set(profiles)), 3)
