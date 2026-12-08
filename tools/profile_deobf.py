"""Turn a device's runtime profile into app/src/main/baseline-prof.txt (T12.1).

1. Install the benchmark build, use Seek for a while (cold opens, searches).
2. adb shell cmd package dump-profiles --dump-classes-and-methods org.aykq.quicksearch
3. adb exec-out cat /data/misc/profman/org.aykq.quicksearch-primary.prof.txt > primary.prof.txt
4. python tools/profile_deobf.py app/build/outputs/mapping/benchmark/mapping.txt primary.prof.txt out.txt
5. baseline-prof.txt = the two org/aykq wildcard lines + out.txt

The mapping must belong to the exact build that produced the profile. Lines that do not map
unambiguously (R8-merged or moved methods) are dropped.
"""
import re
import sys

PRIM = {"void": "V", "boolean": "Z", "byte": "B", "char": "C", "short": "S",
        "int": "I", "long": "J", "float": "F", "double": "D"}


def parse_mapping(path):
    cls_o2b = {}          # original class -> obf class
    members = []          # (obf_class, obf_name, ret, orig_owner, orig_name, args)
    cur_orig = cur_obf = None
    seen_first = set()    # inline groups: keep first line per (obf_class, obf_name, range-start)
    class_re = re.compile(r"^(\S+) -> (\S+):$")
    meth_re = re.compile(r"^\s+(?:(\d+):(\d+):)?(\S+) (\S+)\((.*?)\)(?::\d+(?::\d+)?)? -> (\S+)$")
    with open(path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("#"):
                continue
            m = class_re.match(line)
            if m:
                cur_orig, cur_obf = m.group(1), m.group(2)
                cls_o2b[cur_orig] = cur_obf
                continue
            if cur_obf is None or line.lstrip().startswith("#"):
                continue
            m = meth_re.match(line)
            if not m:
                continue
            start, ret, name, args, obf_name = m.group(1), m.group(3), m.group(4), m.group(5), m.group(6)
            key = (cur_obf, obf_name, start)
            if start is not None:
                if key in seen_first:
                    continue  # inlined frame of the same obf method
                seen_first.add(key)
            if "." in name:
                owner, name = name.rsplit(".", 1)
            else:
                owner = cur_orig
            members.append((cur_obf, obf_name, ret, owner, name, args))
    return cls_o2b, members


def to_desc(t, cmap):
    dims = 0
    while t.endswith("[]"):
        dims += 1
        t = t[:-2]
    base = PRIM.get(t)
    if base is None:
        base = "L" + (cmap(t) if cmap else t).replace(".", "/") + ";"
    return "[" * dims + base


def main(mapping_path, prof_path, out_path):
    cls_o2b, members = parse_mapping(mapping_path)
    cls_b2o = {}
    for o, b in cls_o2b.items():
        cls_b2o.setdefault(b, o)
    obf = lambda t: cls_o2b.get(t, t)
    index = {}
    for ocls, oname, ret, owner, name, args in members:
        arglist = [a for a in args.split(",") if a]
        obf_desc = "(" + "".join(to_desc(a, obf) for a in arglist) + ")" + to_desc(ret, obf)
        orig_desc = "(" + "".join(to_desc(a, None) for a in arglist) + ")" + to_desc(ret, None)
        index.setdefault((ocls, oname, obf_desc), set()).add((owner, name, orig_desc))

    out, total, kept = [], 0, 0
    line_re = re.compile(r"^([HSP]*)L([^;]+);->([^(]+)(\(.*)$")
    for line in open(prof_path, encoding="utf-8"):
        line = line.rstrip("\n")
        if not line:
            continue
        total += 1
        m = line_re.match(line)
        if m:
            flags, ocls, oname, desc = m.groups()
            ocls = ocls.replace("/", ".")
            if oname in ("<init>", "<clinit>"):
                orig_cls = cls_b2o.get(ocls)
                if orig_cls is None:
                    continue
                cands = index.get((ocls, oname, desc))
                if cands and len(cands) == 1:
                    owner, name, odesc = next(iter(cands))
                    out.append(f"{flags}L{owner.replace('.', '/')};->{name}{odesc}")
                    kept += 1
                continue
            cands = index.get((ocls, oname, desc))
            if cands and len(cands) == 1:
                owner, name, odesc = next(iter(cands))
                out.append(f"{flags}L{owner.replace('.', '/')};->{name}{odesc}")
                kept += 1
            continue
        cm = re.match(r"^L([^;]+);$", line)
        if cm:
            orig = cls_b2o.get(cm.group(1).replace("/", "."))
            if orig and not orig.startswith("R8$$"):
                out.append("L" + orig.replace(".", "/") + ";")
                kept += 1
    out = sorted(set(out))
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out) + "\n")
    print(f"lines {total}, mapped {kept}, unique out {len(out)}")


if __name__ == "__main__":
    main(*sys.argv[1:4])
