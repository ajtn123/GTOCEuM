# SPDX-License-Identifier: MIT
import json
from pathlib import Path
from zipfile import ZipFile
import tempfile
import unittest
from unittest.mock import patch

import distribution
import workflow


def put(folder, key, value):
    target = folder / key
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(value)


class DistributionTests(unittest.TestCase):
    def test_refresh(self):
        with tempfile.TemporaryDirectory() as tmp:
            source = Path(tmp) / 'staged'
            profile = Path(tmp) / 'profile'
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
        pins = [dict(Folder='mods', Name=name, Url=f'https://{host}/{name}')
                for name, host in [('a.jar', 'cdn.modrinth.com'), ('b.jar', 'edge.forgecdn.net')]]
        pins.append(dict(Folder='resourcepacks', Name='pastoral.zip', Url='https://cdn.modrinth.com/pastoral.zip'))

        def stage(root, package):
            self.assertTrue(package)
            put(root, 'downloads.json', json.dumps(pins).encode())
            put(root, 'client/mods/a.jar', b'client')
            put(root, 'client/mods/b.jar', b'shared')
            put(root, 'server/mods/b.jar', b'shared')
            put(root, 'client/mods/local.jar', b'local')
            put(root, 'client/resourcepacks/pastoral.zip', b'downloaded')
            put(root, 'client/resourcepacks/pastoral-compat.zip', b'local pack')
            put(root, 'server/mods/server.jar', b'server')

        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            output = root / 'pack.mrpack'
            with patch.object(distribution, 'ROOT', root), patch.object(distribution, 'LOCAL', root), \
                    patch.object(distribution, 'stage', stage), patch('sys.argv', ['dev.ps1', 'pack']), \
                    patch.object(distribution.licenses, 'check') as check, \
                    patch.object(distribution.licenses, 'notice', return_value='notice') as notice:
                workflow.main()
            self.assertEqual({src.name for src in check.call_args.args[0]}, {'local.jar', 'server.jar'})
            self.assertEqual({src.name for src in notice.call_args.args[0]},
                             {'local.jar', 'server.jar', 'pastoral-compat.zip'})
            with ZipFile(output) as archive:
                self.assertEqual(archive.read('overrides/NOTICE.md'), b'notice')
                index = json.loads(archive.read('modrinth.index.json'))
                downloads = {item['path']: item for item in index['files']}
                self.assertEqual(set(downloads), {'mods/a.jar', 'mods/b.jar', 'resourcepacks/pastoral.zip'})
                for pin in pins:
                    self.assertEqual(downloads[pin['Folder'] + '/' + pin['Name']]['downloads'], [pin['Url']])
                self.assertEqual(downloads['resourcepacks/pastoral.zip']['env']['server'], 'unsupported')
                self.assertEqual(downloads['mods/a.jar']['env']['server'], 'unsupported')
                self.assertEqual(downloads['mods/b.jar']['env']['server'], 'required')
                self.assertEqual(set(archive.namelist()), {'modrinth.index.json', 'overrides/NOTICE.md',
                                 'client-overrides/resourcepacks/pastoral-compat.zip',
                                 'client-overrides/mods/local.jar', 'server-overrides/mods/server.jar'})

    def test_play_profiles(self):
        def stage(root, package):
            self.assertFalse(package)
            put(root / 'client', 'mods/test.jar', b'mod')

        with tempfile.TemporaryDirectory() as tmp, patch.object(distribution, 'LOCAL', Path(tmp)), \
                patch.object(distribution, 'stage', stage), patch('subprocess.call', return_value=0) as launch:
            profiles = []
            for args in ([], [], ['--fresh'], ['--fresh']):
                with patch('sys.argv', ['dev.ps1', 'play', *args]):
                    self.assertEqual(workflow.main(), 0)
                command = launch.call_args.args[0]
                self.assertEqual(command[-2], 'runClient')
                profile = Path(command[-1].removeprefix('-Pgame_run_root='))
                self.assertTrue((profile / 'client/mods/test.jar').is_file())
                profiles.append(profile)
            self.assertEqual(profiles[:2], [Path(tmp) / 'play-modern'] * 2)
            self.assertEqual(len(set(profiles)), 3)
