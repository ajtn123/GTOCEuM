"""Three-way parity report: upstream GregTech Modern 1.7.0, the GTO edition, and GTOCEuM's 26.1.2-gto port.

Usage: python -I scripts/parity/compare.py <1.7.0 dump> <GTO dump> <port dump> <report.md>

Each dump comes from the ParityDump class (utils/dev) of its build. Every difference between the GTO edition and the
port is classified against 1.7.0, where the GTO edition branched:

- gto: the GTO edition changed it and the port still has 1.7.0's. Port it.
- upstream: upstream changed it after 1.7.0 and the GTO edition did not. Decide whether to keep upstream's.
- both: both changed it, differently.

Differences that only come from the move to Minecraft 26.1 are normalized first: forge: tags are c: tags, molten
fluids lost their molten_ prefix, and a tag ingredient matches an item ingredient when the port's tag holds the item.
"""

import collections
import json
import re
import sys
from pathlib import Path

NAMES = ("registries", "machines", "covers", "recipe_types", "recipes", "materials", "config", "tags")


def load(d):
    out = {}
    for n in NAMES:
        p = Path(d) / f"{n}.json"
        out[n] = json.loads(p.read_text(encoding="utf-8")) if p.exists() else {}
    return out


# Token renames upstream made after 1.7.0. An old ID is mapped when its renamed form exists in the port.
RENAMES = (("uranium", "uranium_238"), ("plutonium", "plutonium_239"), ("granite_red", "red_granite"),
           ("oil_heavy", "heavy_oil"), ("oil_light", "light_oil"), ("oil_medium", "raw_oil"),
           ("buzz_saw_blade", "buzzsaw_blade"), ("1_x_", "1x_"))


def renamed(s):
    for a, b in RENAMES:
        s = re.sub(rf"(?<![a-z0-9]){a}(?![a-z0-9])", b, s)
    return s


class Normalizer:
    def __init__(self, old_reg, port_reg, port_tags):
        port_items = set(port_reg.get("item", [])) | set(port_reg.get("block", []))
        self.items = {}
        for i in set(old_reg.get("item", [])) | set(old_reg.get("block", [])):
            if i not in port_items and renamed(i) in port_items:
                self.items[i] = renamed(i)
        port_fluids = set(port_reg.get("fluid", []))
        self.fluids = {}
        for f in set(old_reg.get("fluid", [])) - port_fluids:
            ns, path = f.split(":", 1)
            for cand in (path.removeprefix("molten_"), renamed(path)):
                if f"{ns}:{cand}" in port_fluids:
                    self.fluids[f] = f"{ns}:{cand}"
        self.tags = {}
        for kind in ("item", "fluid"):
            self.tags.update({k: set(v) for k, v in port_tags.get(kind, {}).items()})

    def entry(self, s):
        """A 1.20.1 entry in 26.1 terms."""
        s = s.replace("#forge:", "#c:")
        m = re.match(r"fluid:([\w.-]+:[\w/.-]+)(.*)", s)
        if m and m.group(1) in self.fluids:
            s = "fluid:" + self.fluids[m.group(1)] + m.group(2)
        m = re.match(r"item:([\w.-]+:[\w/.-]+)(.*)", s)
        if m and m.group(1) in self.items:
            s = "item:" + self.items[m.group(1)] + m.group(2)
        if s.startswith("#"):
            s = renamed(s)
        return s

    def same(self, a, b):
        if a == b:
            return True
        for x, y in ((a, b), (b, a)):
            if y.startswith("#") and x.split(":", 1)[0] in ("item", "fluid"):
                m = re.match(r"[\w.-]+:[\w/.-]+", x.split(":", 1)[1])
                if m and m.group(0) in self.tags.get(y, ()):
                    return True
        return False


def canon(norm, recipe, old):
    """A recipe with its entries in 26.1 terms and its data reduced to numbers."""
    r = dict(recipe)
    for f in ("item_inputs", "item_outputs", "fluid_inputs", "fluid_outputs"):
        r[f] = [dict(e, i=norm.entry(e["i"]) if old else e["i"]) for e in recipe[f]]
    r["data"] = dict((k, int(v)) for k, v in re.findall(r"(\w+)\W{1,3}(-?\d+)", recipe.get("data") or ""))
    r["conditions"] = len(recipe.get("conditions", []))
    r["other"] = sorted(recipe.get("other", {}))
    return r


def field_eq(norm, f, a, b):
    if f in ("item_inputs", "item_outputs", "fluid_inputs", "fluid_outputs"):
        if len(a) != len(b):
            return False
        unused = list(b)
        for x in a:  # as multisets: GTO reorders some outputs
            for y in unused:
                if norm.same(x["i"], y["i"]) and x["n"] == y["n"] and x.get("chance") == y.get("chance"):
                    unused.remove(y)
                    break
            else:
                return False
        return True
    return a == b


FIELDS = ("duration", "eut", "item_inputs", "item_outputs", "fluid_inputs", "fluid_outputs", "data", "conditions",
          "other")


def show(f, v):
    if f in ("item_inputs", "item_outputs", "fluid_inputs", "fluid_outputs"):
        return ", ".join(f"{e['n']}×{e['i'][:70]}" + (f" @{e['chance']}" if "chance" in e else "") for e in v) or "∅"
    return json.dumps(v)[:120]


def classify(eq_bg, eq_bp):
    if eq_bg and not eq_bp:
        return "upstream"
    if eq_bp and not eq_bg:
        return "gto"
    return "both"


def flatten(o, prefix="", out=None):
    out = {} if out is None else out
    if isinstance(o, dict):
        for k, v in o.items():
            if k != "$class":
                flatten(v, f"{prefix}.{k}" if prefix else k, out)
    elif isinstance(o, list) and o and all(isinstance(x, (dict, list)) for x in o):
        for i, v in enumerate(o):
            flatten(v, f"{prefix}[{i}]", out)
    else:
        out[prefix] = json.dumps(o, sort_keys=True) if isinstance(o, (list, dict)) else o
    return out


def main(base_dir, gto_dir, port_dir, report):
    base, gto, port = load(base_dir), load(gto_dir), load(port_dir)
    norm = Normalizer(gto["registries"], port["registries"], port["tags"])
    for f in set(base["registries"].get("fluid", [])) - set(norm.fluids):
        ns, path = f.split(":", 1)
        for cand in (path.removeprefix("molten_"), renamed(path)):
            if f"{ns}:{cand}" in set(port["registries"].get("fluid", [])):
                norm.fluids[f] = f"{ns}:{cand}"
    L = ["# GTO edition parity report", "",
         f"1.7.0: `{base_dir}`. GTO: `{gto_dir}`. Port: `{port_dir}`.", "",
         "Classes: **gto**, the GTO edition changed it (port it); **upstream**, upstream changed it after 1.7.0 "
         "(decide); **both**, both changed it.", ""]

    def ids(xs, limit=None):
        xs = sorted(xs)
        more = f" and {len(xs) - limit} more" if limit and len(xs) > limit else ""
        return (", ".join(f"`{x}`" for x in xs[:limit]) + more) if xs else "none"

    def sets(title, b, g, p, mapper=lambda x: x):
        b, g, p = {mapper(x) for x in b}, {mapper(x) for x in g}, {mapper(x) for x in p}
        L.extend(["", f"### {title}", "",
                  f"- **gto added** (in GTO, not in 1.7.0 or the port; {len(g - b - p)}): {ids(g - b - p)}",
                  f"- **gto removed** (in 1.7.0 and the port, not in GTO; {len((b & p) - g)}): {ids((b & p) - g)}",
                  f"- **upstream added** (only in the port; {len(p - b - g)}): {ids(p - b - g)}",
                  f"- **upstream removed** (in 1.7.0 and GTO, not in the port; {len((b & g) - p)}): {ids((b & g) - p)}"])
        both = (g & p) - b
        if both:
            L.append(f"- in GTO and the port but not 1.7.0 ({len(both)}): {ids(both)}")

    L += ["## Registries"]
    fluid_map = lambda x: norm.fluids.get(x, x)
    for reg in sorted(set(gto["registries"]) | set(port["registries"])):
        sets(reg, base["registries"].get(reg, []), gto["registries"].get(reg, []), port["registries"].get(reg, []),
             fluid_map if reg == "fluid" else (lambda x: x))
    L += ["", "## Machines"]
    sets("Machine definitions", base["machines"], gto["machines"], port["machines"])
    L += ["", "Common machines that differ:", ""]
    for k in sorted(set(gto["machines"]) & set(port["machines"])):
        g, p, b = gto["machines"][k], port["machines"][k], base["machines"].get(k)
        if g != p:
            L.append(f"- `{k}` ({classify(b == g, b == p) if b else 'new'}): GTO {json.dumps(g)}, port {json.dumps(p)}")
    L += ["", "## Covers and recipe types"]
    sets("Covers", base["covers"], gto["covers"], port["covers"])
    sets("Recipe types", base["recipe_types"], gto["recipe_types"], port["recipe_types"])

    # recipes
    rb = {k: canon(norm, v, True) for k, v in base["recipes"].items()}
    rg = {k: canon(norm, v, True) for k, v in gto["recipes"].items()}
    rp = {k: canon(norm, v, False) for k, v in port["recipes"].items()}

    def sig(r):
        outs = sorted(re.sub(r"^#.*", "#", e["i"]) for e in r["item_outputs"] + r["fluid_outputs"])
        return r["type"], tuple(outs)

    def pair(left, right, taken):
        """Unique renames from unmatched left recipes to unmatched right ones, by type and outputs."""
        sl, sr = collections.defaultdict(list), collections.defaultdict(list)
        for k in set(left) - set(taken):
            sl[sig(left[k])].append(k)
        for k in set(right) - set(taken.values()):
            sr[sig(right[k])].append(k)
        return {v[0]: sr[s][0] for s, v in sl.items() if len(v) == 1 and len(sr.get(s, [])) == 1}

    def by_id(left, right):
        out = {k: k for k in set(left) & set(right)}
        for k in set(left) - set(right):
            if renamed(k) in right and renamed(k) not in left:
                out[k] = renamed(k)
        return out

    gp = by_id(rg, rp)
    gp.update(pair(rg, rp, dict(gp)))
    bg = by_id(rb, rg)
    bg.update(pair(rb, rg, dict(bg)))
    gb = {v: k for k, v in bg.items()}
    bp = by_id(rb, rp)
    bp.update(pair(rb, rp, dict(bp)))
    only_g = set(rg) - set(gp)
    only_p = set(rp) - set(gp.values())

    L += ["", "## Recipes", "",
          f"1.7.0 {len(rb)}, GTO {len(rg)}, port {len(rp)}. GTO and port matched: {len(gp)} "
          f"({len(gp) - len(set(rg) & set(rp))} by renamed ID or by type and outputs). Renamed items: "
          f"{len(norm.items)}, molten fluids: {len(norm.fluids)}."]

    def type_table(title, keys, recipes, origin):
        c = collections.Counter((recipes[k]["type"], origin(k)) for k in keys)
        L.extend(["", f"### {title}", "", "| Type | Class | Count | Examples |", "| --- | --- | --- | --- |"])
        for (t, o), n in sorted(c.items(), key=lambda kv: -kv[1]):
            ex = sorted(k for k in keys if recipes[k]["type"] == t and origin(k) == o)[:3]
            L.append(f"| `{t}` | {o} | {n} | {', '.join(f'`{e}`' for e in ex)} |")

    pb = {v: k for k, v in bp.items()}
    type_table("Only in GTO", only_g, rg, lambda k: "upstream removed" if k in gb else "gto added")
    type_table("Only in the port", only_p, rp, lambda k: "gto removed" if k in pb else "upstream added")

    diffs = collections.defaultdict(list)
    for kg, kp in gp.items():
        g, p = rg[kg], rp[kp]
        kb = gb.get(kg)
        b = rb.get(kb) if kb else None
        if g["type"] != p["type"]:
            continue
        for f in FIELDS:
            if field_eq(norm, f, g[f], p[f]):
                continue
            cls = classify(field_eq(norm, f, b[f], g[f]), field_eq(norm, f, b[f], p[f])) if b else "new"
            diffs[(g["type"], f, cls)].append((kg, show(f, g[f]), show(f, p[f])))

    L += ["", "### Differences in matched recipes", "",
          "| Class | Type | Field | Count | Examples (GTO → port) |", "| --- | --- | --- | --- | --- |"]
    order = {"gto": 0, "both": 1, "new": 2, "upstream": 3}
    for (t, f, cls), items in sorted(diffs.items(), key=lambda kv: (order[kv[0][2]], -len(kv[1]))):
        ex = "; ".join(f"`{k}` {a} → {b}" for k, a, b in sorted(items)[:2])
        L.append(f"| {cls} | `{t}` | {f} | {len(items)} | {ex.replace('|', '/')} |")

    # materials
    L += ["", "## Materials"]
    sets("Materials", base["materials"], gto["materials"], port["materials"])
    paths = collections.defaultdict(list)
    for k in sorted(set(gto["materials"]) & set(port["materials"])):
        fg, fp = flatten(gto["materials"][k]), flatten(port["materials"][k])
        fb = flatten(base["materials"].get(k, {}))
        for p in set(fg) & set(fp):
            vg, vp = fg[p], fp[p]
            vg = norm.entry(vg) if isinstance(vg, str) else vg
            if vg == vp:
                continue
            vb = fb.get(p)
            vb = norm.entry(vb) if isinstance(vb, str) else vb
            cls = classify(vb == vg, vb == vp) if p in fb else "new"
            paths[(re.sub(r"\[\d+\]", "[]", p), cls)].append((k, vg, vp))
    L += ["", "Values that differ at paths present in both GTO and the port:", "",
          "| Class | Path | Materials | Examples (GTO → port) |", "| --- | --- | --- | --- |"]
    for (p, cls), items in sorted(paths.items(), key=lambda kv: (order[kv[0][1]], -len(kv[1]))):
        ex = "; ".join(f"`{k}` {json.dumps(a)[:50]} → {json.dumps(b)[:50]}" for k, a, b in items[:3])
        L.append(f"| {cls} | `{p}` | {len(items)} | {ex.replace('|', '/')} |")

    # config
    L += ["", "## Config"]
    fb, fg, fp = flatten(base["config"]), flatten(gto["config"]), flatten(port["config"])
    sets("Options", fb, fg, fp)
    L += ["", "| Class | Option | 1.7.0 | GTO | Port |", "| --- | --- | --- | --- | --- |"]
    for p in sorted(set(fg) & set(fp)):
        if fg[p] != fp[p]:
            cls = classify(fb.get(p) == fg[p], fb.get(p) == fp[p]) if p in fb else "new"
            L.append(f"| {cls} | `{p}` | `{fb.get(p)}` | `{fg[p]}` | `{fp[p]}` |")

    Path(report).write_text("\n".join(L) + "\n", encoding="utf-8")
    count = collections.Counter()
    for (t, f, cls), items in diffs.items():
        count[cls] += len(items)
    print(f"wrote {report}: recipes only in GTO {len(only_g)}, only in the port {len(only_p)}; "
          f"field differences by class {dict(count)}")


if __name__ == "__main__":
    main(*sys.argv[1:5])
