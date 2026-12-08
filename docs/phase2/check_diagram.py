#!/usr/bin/env python3
"""Check that the compiled code matches the class diagram.

Usage (from the repo root, after `mvn compile`):
    python3 docs/phase2/check_diagram.py [path/to/diagram.drawio] [path/to/target/classes]

For every class in the diagram it checks, against the compiled .class files (via javap):
  * the class exists (by simple name) and has the right kind (interface / abstract class / enum)
  * every listed field and method exists with the same visibility (+ public, - private, # protected),
    the same `static` / `abstract` / `final` markers, and (for methods) the same number of parameters
  * every inheritance arrow (extends / implements) is real
  * every association / aggregation arrow is a field of that type, and every other arrow is at least a
    reference from the source class to the target class
Extra classes, fields and methods in the code are allowed: the diagram only shows the important ones.
Exit code 0 = code matches the diagram, 1 = mismatches (listed).
"""
import html
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
DIAGRAM = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "class-diagram-v2.drawio")
CLASSES = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, "..", "..", "target", "classes")


# ------------------------------------------------------------------ diagram
def parse_diagram(path):
    root = ET.parse(path).getroot()
    cells = list(root.iter("mxCell"))
    classes, edges = {}, []
    for c in cells:
        cid, val = c.get("id"), c.get("value") or ""
        if c.get("vertex") == "1" and "<hr" in val and not cid.startswith("c"):
            classes[cid] = parse_class(cid, val)
    for c in cells:
        if c.get("edge") == "1" and c.get("source") in classes and c.get("target") in classes:
            st = c.get("style") or ""
            if "endArrow=block" in st:
                kind = "implements" if "dashed=1" in st else "extends"
            elif "startArrow=diamond" in st:
                kind = "aggregation"
            elif "dashed=1" in st:
                kind = "dependency"
            else:
                kind = "association"
            edges.append((c.get("source"), c.get("target"), kind, html.unescape(c.get("value") or "")))
    return classes, edges


def parse_class(name, val):
    sections = re.split(r"<hr[^>]*>", val)
    head = sections[0]
    st = re.search(r"&lt;&lt;(\w+)&gt;&gt;", head)
    stereo = st.group(1) if st else None

    def lines(sec):
        out = []
        for raw in re.split(r"<br\s*/?>", sec):
            static = "<u>" in raw
            text = html.unescape(re.sub(r"<[^>]+>", "", raw)).strip()
            if text:
                out.append((text, static))
        return out

    fields = lines(sections[1]) if len(sections) > 1 else []
    methods = lines(sections[2]) if len(sections) > 2 else []
    return dict(name=name, stereo=stereo, fields=fields, methods=methods)


# ------------------------------------------------------------------ code (javap)
def class_files(root):
    found = {}
    for d, _, files in os.walk(root):
        for f in files:
            if f.endswith(".class") and "$" not in f:
                rel = os.path.relpath(os.path.join(d, f), root)[:-6].replace(os.sep, ".")
                found.setdefault(rel.rsplit(".", 1)[-1], []).append(rel)
    return found


def javap(root, fqcns, verbose=False):
    out = {}
    args = ["javap", "-p"] + (["-v"] if verbose else []) + ["-cp", root] + fqcns
    text = subprocess.run(args, capture_output=True, text=True).stdout
    current = None
    for line in text.splitlines():
        m = re.match(r"^(?:Classfile .*|Compiled from .*)$", line)
        if m:
            continue
        # javap prints the header as "... class a.b.C extends X implements Y {" (with -v the "{" comes later)
        hdr = re.match(r"^((?:public |protected |private |abstract |final |static |sealed |non-sealed )*)(class|interface|enum) ([\w.$]+)(.*?)\s*\{?$",
                       line.strip()) if line and not line[0].isspace() else None
        if hdr:
            current = hdr.group(3)
            out[current] = dict(header=line.strip(), members=[], text=[])
            continue
        if current:
            out[current]["text"].append(line)
            s = line.strip()
            if s.endswith(";") and line.startswith("  ") and not line.startswith("   ") and "=" not in s:
                out[current]["members"].append(s[:-1])
    return out


def member_info(sig, simple):
    mods = set()
    tokens = sig.replace(", ", ",").split(" ")
    for t in tokens:
        if t in ("public", "private", "protected", "static", "abstract", "final", "synchronized", "native", "default", "volatile", "transient"):
            mods.add(t)
    if "(" in sig:
        before, params = sig.split("(", 1)
        name = before.split(" ")[-1].rsplit(".", 1)[-1]
        params = params.split(")", 1)[0].strip()
        n = 0 if not params else len(split_params(params))
        return ("method", name, mods, n)
    name = sig.split(" ")[-1]
    ftype = " ".join(t for t in tokens[:-1] if t not in mods)
    return ("field", name, mods, ftype)


def split_params(p):
    depth, cur, out = 0, "", []
    for ch in p:
        if ch == "<": depth += 1
        if ch == ">": depth -= 1
        if ch == "," and depth == 0:
            out.append(cur); cur = ""
        else:
            cur += ch
    out.append(cur)
    return out


VIS = {"+": "public", "-": "private", "#": "protected"}


def diagram_member(text, is_method):
    vis = VIS.get(text[0]) if text[0] in VIS else None
    body = text[1:].strip() if vis else text.strip()
    flags = set(re.findall(r"\{(\w+)\}", body))
    body = re.sub(r"\s*\{\w+\}", "", body).strip()
    if is_method:
        name = body.split("(")[0].strip()
        params = body.split("(", 1)[1].rsplit(")", 1)[0].strip()
        n = None if params == "..." else (0 if not params else len(split_params(params)))
        return name, vis, flags, n
    name = body.split(":")[0].strip()
    return name, vis, flags, None


# ------------------------------------------------------------------ check
def main():
    classes, edges = parse_diagram(DIAGRAM)
    files = class_files(CLASSES)
    problems = {}

    def bad(cls, msg):
        problems.setdefault(cls, []).append(msg)

    fq = {}
    for name in classes:
        cands = files.get(name, [])
        if not cands:
            bad(name, "class is missing from the code")
        elif len(cands) > 1:
            bad(name, f"ambiguous: {len(cands)} classes with this name ({', '.join(cands)})")
        else:
            fq[name] = cands[0]
    info = javap(CLASSES, list(fq.values()))
    verbose = javap(CLASSES, list(fq.values()), verbose=True)

    for name, d in classes.items():
        if name not in fq:
            continue
        j = info.get(fq[name])
        if not j:
            bad(name, "javap could not read the class"); continue
        h = j["header"]
        kind = "enum" if " enum " in f" {h}" or "java.lang.Enum" in h else "interface" if " interface " in f" {h}" else "class"
        if d["stereo"] == "interface" and kind != "interface":
            bad(name, "should be an interface")
        if d["stereo"] == "abstract" and not (kind == "class" and "abstract " in h):
            bad(name, "should be an abstract class")
        if d["stereo"] == "enumeration" and kind != "enum":
            bad(name, "should be an enum")
        if d["stereo"] not in ("interface", "enumeration") and kind == "interface":
            bad(name, "is an interface in code but a class in the diagram")

        members = [member_info(m, name) for m in j["members"]]
        fields = [m for m in members if m[0] == "field"]
        methods = [m for m in members if m[0] == "method"]

        for text, static in d["fields"]:
            if d["stereo"] == "enumeration":
                if not any(f[1] == text for f in fields):
                    bad(name, f"enum value {text} is missing")
                continue
            fname, vis, flags, _ = diagram_member(text, False)
            hit = [f for f in fields if f[1] == fname]
            if not hit:
                bad(name, f"field '{text}' is missing"); continue
            f = hit[0]
            if vis and vis not in f[2]:
                bad(name, f"field {fname} should be {vis}")
            if (static or "static" in flags) and "static" not in f[2]:
                bad(name, f"field {fname} should be static")

        for text, static in d["methods"]:
            mname, vis, flags, n = diagram_member(text, True)
            hit = [m for m in methods if m[1] == mname]
            if not hit:
                bad(name, f"method '{text}' is missing"); continue
            if n is not None:
                same_n = [m for m in hit if m[3] == n]
                if not same_n:
                    bad(name, f"method {mname} should take {n} parameter(s), code has {sorted({m[3] for m in hit})}")
                    continue
                hit = same_n
            m = hit[0]
            if vis and vis not in m[2] and not (vis == "public" and kind == "interface"):
                bad(name, f"method {mname} should be {vis}")
            if (static or "static" in flags) and "static" not in m[2]:
                bad(name, f"method {mname} should be static")
            if "abstract" in flags and "abstract" not in m[2]:
                bad(name, f"method {mname} should be abstract")
            if "final" in flags and "final" not in m[2]:
                bad(name, f"method {mname} should be final")

    for src, tgt, kind, label in edges:
        if src not in fq or tgt not in fq:
            continue
        s = info.get(fq[src]); v = verbose.get(fq[src])
        if not s:
            continue
        tfq = fq[tgt]
        what = f"{kind} arrow to {tgt}" + (f" ('{label}')" if label else "")
        if kind in ("extends", "implements"):
            if not re.search(r"\b" + re.escape(tfq) + r"\b", s["header"]):
                bad(src, f"{what}: code does not {kind[:-1] if kind.endswith('s') else kind} {tgt}")
            continue
        field_hit = any(m[0] == "field" and re.search(r"\b" + re.escape(tfq) + r"\b", m[3])
                        for m in (member_info(x, src) for x in s["members"]))
        if kind in ("aggregation", "association"):
            # legend: "Fields ending in Id are database keys; the important ones are also drawn as associations"
            id_hit = kind == "association" and (has_field(info.get(fq[src]), src, lc(tgt) + "Id")
                                                 or has_field(info.get(tfq), tgt, lc(src) + "Id"))
            if not field_hit and not id_hit and not (kind == "association" and refers(v, tfq)):
                bad(src, f"{what}: no field or reference of type {tgt}")
            if kind == "aggregation" and not field_hit:
                bad(src, f"{what}: aggregation needs a field of type {tgt}")
        else:
            if not refers(v, tfq):
                bad(src, f"{what}: {src} never references {tgt}")

    total = sum(len(v) for v in problems.values())
    print(f"Diagram: {len(classes)} classes, {len(edges)} relationships  |  code classes found: {len(fq)}")
    if not total:
        print("OK: the code matches the class diagram.")
        return 0
    for cls in sorted(problems):
        print(f"\n{cls}")
        for p in problems[cls]:
            print(f"  - {p}")
    print(f"\n{total} mismatch(es) in {len(problems)} class(es).")
    return 1


def lc(name):
    return name[0].lower() + name[1:]


def has_field(entry, simple, fname):
    return bool(entry) and any(member_info(m, simple)[:2] == ("field", fname) for m in entry["members"])


def refers(verbose_entry, tfq):
    if not verbose_entry:
        return False
    text = "\n".join(verbose_entry["text"])
    slashed = tfq.replace(".", "/")
    return slashed in text or tfq in text


if __name__ == "__main__":
    sys.exit(main())
