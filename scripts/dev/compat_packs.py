# SPDX-License-Identifier: MIT
"""Prepare disposable Global Packs and Advancement Disable login probes."""
import json
from pathlib import Path


DATA_FORMAT = [101, 1]
RESOURCE_FORMAT = [84, 0]
DATA_NS = "gtoceum_globalpacks_test"
DISABLED_NS = "gtoceum_fixture_disabled"
ALLOWED_PREFIX_NS = "gtoceum_fixture_disabled_extra"
ALLOWED_NS = "gtoceum_fixture_allowed"


def _write(path: Path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def _metadata(description: str, version):
    return {"pack": {"description": description, "min_format": version, "max_format": version}}


def prepare(work: Path, kind: str):
    """Create side-local probes beneath a disposable run instance, never the source pack."""
    if kind not in {"server", "client"}:
        raise ValueError("kind must be 'server' or 'client'")
    work = Path(work)
    if kind == "client":
        pack = work / "global_packs/required_resources/gtoceum-compat-resource"
        _write(pack / "pack.mcmeta", _metadata("GTOCEuM resource fixture", RESOURCE_FORMAT))
        marker = pack / "assets" / DATA_NS / "textures/compat_probe.txt"
        marker.parent.mkdir(parents=True, exist_ok=True)
        marker.write_text("global resource pack loaded\n", encoding="utf-8")
        return

    pack = work / "global_packs/required_data/gtoceum-compat-data"
    _write(pack / "pack.mcmeta", _metadata("GTOCEuM data fixture", DATA_FORMAT))
    _write(pack / "data" / DATA_NS / "tags/item/compat_probe.json",
           {"replace": False, "values": ["minecraft:stone"]})
    advancement = {"criteria": {"probe": {"trigger": "minecraft:impossible"}}}
    for namespace in (DISABLED_NS, ALLOWED_PREFIX_NS, ALLOWED_NS):
        _write(pack / "data" / namespace / "advancement/compat_probe.json", advancement)

    # This is the isolated run's config. The source pack and user config are untouched.
    (work / "config/advancementdisable.toml").parent.mkdir(parents=True, exist_ok=True)
    (work / "config/advancementdisable.toml").write_text(
        f'disabledMods = ["{DISABLED_NS}"]\n', encoding="utf-8")
