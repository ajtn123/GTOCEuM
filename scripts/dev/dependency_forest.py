# SPDX-License-Identifier: MIT
"""Generate a Markdown dependency forest from the staged pack and verify-logins logs."""
import hashlib
import io
import re
import tomllib
from collections import defaultdict
from contextlib import ExitStack
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
INDEX = hashlib.sha256((ROOT / "pack/index.toml").read_bytes()).hexdigest()
PROFILE = ROOT / "local/pack-runs" / INDEX
MANIFEST = "META-INF/neoforge.mods.toml"
PLATFORM = {"minecraft", "neoforge"}


def manifest(folder, path):
    if path == "core":
        return tomllib.loads((ROOT / "core/src/main/resources" / MANIFEST).read_text("utf-8"))
    outer, *nested = path.split(" > ")
    with ExitStack() as stack:
        jar = stack.enter_context(ZipFile(folder / outer))
        for name in nested:
            jar = stack.enter_context(ZipFile(io.BytesIO(jar.read("META-INF/jarjar/" + name))))
        if MANIFEST not in jar.namelist():
            return {}  # NeoForge also logs Java libraries without mod metadata.
        return tomllib.loads(jar.read(MANIFEST).decode("utf-8-sig"))


def section(side, log):
    folder = PROFILE / side / "mods"
    text = (ROOT / f"local/dev/login-{log}.log").read_text("utf-8", errors="replace")
    # Use NeoForge's selected provider for duplicate bundled APIs.
    sources = dict(re.findall(r"^ - ([\w.-]+) \(jar\(mods/(.+?)\)\)$", text, re.M))
    jars = {src.split(" > ")[0] for src in sources.values()}
    mismatch = jars ^ {p.name for p in folder.glob("*.jar")}
    if mismatch or " - gtoceum_core (composite(" not in text:
        raise ValueError(f"Stage the stable pack and rerun verify-logins for {side}: {sorted(mismatch)}")

    sources["gtoceum_core"] = "core"
    names, metadata = {}, {}
    for key, src in sorted(sources.items()):
        data = manifest(folder, src)
        for mod in data.get("mods", []):
            if mod["modId"] == key:
                names[key] = mod.get("displayName", key)
                metadata[key] = data.get("dependencies", {}).get(key, [])
    required, optional, bundled = (defaultdict(set) for _ in range(3))
    parents = defaultdict(set)
    direct = {src: k for k, src in sources.items() if " > " not in src and k in names}
    for key, entries in metadata.items():
        for entry in entries:
            dep = entry["modId"]
            if dep in PLATFORM or entry.get("side", "BOTH").lower() not in ("both", side):
                continue
            kind = entry.get("type", "required").lower()
            if kind == "required":
                if dep not in names:
                    raise ValueError(f"{side}: {key} requires missing {dep}")
                required[key].add(dep)
                parents[dep].add(key)
            elif kind == "optional" and dep in names:
                optional[key].add(dep)
        owner = direct.get(sources[key].split(" > ")[0])
        if owner and owner != key:
            bundled[owner].add(key)

    children = {k: required[k] | bundled[k] for k in names}
    roots = set(names).difference(*children.values())
    visited = set()
    lines = []

    def branch(key, prefix, edge="", marker=""):
        seen = key in visited and children[key]
        lines.append(prefix + edge + marker + key + (" ↗" if seen else ""))
        if key in visited:
            return
        visited.add(key)
        if edge:
            prefix += "    " if edge == "└── " else "│   "
        links = sorted(children[key])
        for i, child in enumerate(links):
            branch(child, prefix, "└── " if i == len(links) - 1 else "├── ",
                   "+ " if child in bundled[key] else "")

    for node in sorted(roots) + sorted(set(names) - roots):
        if node not in visited:
            branch(node, "")

    count = sum(map(len, required.values()))
    result = [f"## {side.title()} forest", "",
              f"{len(jars)} staged JARs · {len(names)} mod IDs including core · {count} required links",
              "", "```text", *lines, "```", "", f"## {side.title()} lookup", "",
              "| Mod | ID | Required by | Optional integrations | Loaded from |",
              "| --- | --- | --- | --- | --- |"]

    def ids(values):
        return ", ".join(f"`{v}`" for v in sorted(values)) or "—"

    for k in sorted(names, key=lambda n: names[n].casefold()):
        name = names[k].replace("|", r"\|")
        result.append(f"| {name} | `{k}` | {ids(parents[k])} | {ids(optional[k])} | `{sources[k]}` |")
    return result + [""]


def main():
    lines = [
        "# Mod dependency forest", "",
        "[Client](#client-forest) · [Client lookup](#client-lookup) · "
        "[Server](#server-forest) · [Server lookup](#server-lookup)", "",
        "Read from a mod down to its required dependencies. `+` marks a bundled mod supplied by the parent JAR. "
        "`↗` means the branch was expanded earlier. Shared dependencies may appear under several parents.", "",
        "Use **Required by** to check direct dependents before removal. **Optional integrations** lists installed "
        "mods that the row declares optional. Empty columns do not rule out recipe, quest or code dependencies. "
        "Minecraft, NeoForge and non-mod Java libraries are omitted.", "",
        f"Pack index `{INDEX[:12]}`. Regenerate with `python scripts/dev/dependency_forest.py` after "
        "`./dev.ps1 verify-pack` and `./dev.ps1 verify-logins`.", "",
    ]
    for side, log in (("client", "GridEast"), ("server", "server")):
        lines.extend(section(side, log))
    (ROOT / "docs/dependency-forest.md").write_text("\n".join(lines), encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
