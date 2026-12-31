#!/usr/bin/env python3
# Populate only a private, ignored exact-patch compile input folder from developer-owned official files.
# No network access, account access, game launch, or changes to source installations.
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent.parent

def digest(p):
    h = hashlib.sha256()
    with p.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()

def matches(p, row):
    if not p.is_file() or p.stat().st_size != row["bytes"]:
        return False
    raw = digest(p)
    if raw == row["sha256"]:
        return True
    regen = row.get("verified_official_regeneration")
    if (not regen or row.get("source") != "NeoForge official installer output/libraries"
            or not row["file"].startswith("minecraft-client-patched-")
            or raw != regen.get("sha256")):
        return False
    overall = hashlib.sha256()
    with zipfile.ZipFile(p) as z:
        infos = sorted(z.infolist(), key=lambda i: i.filename)
        count = regen["zip_entry_count"]
        if len(infos) != count or len({i.filename for i in infos}) != count:
            return False
        for i in infos:
            h = hashlib.sha256()
            total = 0
            with z.open(i) as f:
                for chunk in iter(lambda: f.read(1024 * 1024), b""):
                    h.update(chunk)
                    total += len(chunk)
            if total != i.file_size:
                return False
            overall.update(i.filename.encode("utf-8") + b"\0" + str(total).encode("ascii")
                           + b"\0" + h.hexdigest().encode("ascii") + b"\n")
    return overall.hexdigest() == regen["canonical_entry_sha256"]

def prepare(manifest, search, archive, destination, apply=False):
    rows = manifest["inputs"]
    names = {r["file"] for r in rows}
    if len(names) != len(rows) or any(Path(s).name != s or not s.endswith(".jar") for s in names):
        raise ValueError("Duplicate or invalid manifest filenames")
    wanted = names | {a for r in rows for a in r.get("aliases", [])}
    candidates = {}
    for root in search:
        if root.is_file():
            files = [root]
        elif root.is_dir():
            files = root.rglob("*.jar")
        else:
            raise FileNotFoundError(root)
        for p in files:
            if p.name in wanted:
                candidates.setdefault(p.name, []).append(p)
    missing = []
    results = []
    z = zipfile.ZipFile(archive) if archive else None
    try:
        for row in rows:
            name = row["file"]
            target = destination / name
            if target.exists():
                if not matches(target, row):
                    raise ValueError("Existing mismatched input; fix it manually: "+name)
                results.append((name,"already verified"))
                continue
            file = next((p for n in [name]+row.get("aliases",[]) for p in candidates.get(n,[]) if matches(p,row)),None)
            member = None
            if file is None and z and row["source"] == "Fabric API official aggregate nested JAR":
                options = [i for i in z.infolist() if i.filename.startswith("META-INF/jars/") and Path(i.filename).name == name and i.file_size == row["bytes"]]
                for i in options:
                    if hashlib.sha256(z.read(i)).hexdigest() == row["sha256"]:
                        member = i
                        break
            if file is None and member is None:
                missing.append(name)
                continue
            if apply:
                destination.mkdir(parents=True,exist_ok=True)
                with tempfile.NamedTemporaryFile(dir=destination,suffix=".tmp",delete=False) as out:
                    tmp = Path(out.name)
                    if file:
                        with file.open("rb") as data:
                            shutil.copyfileobj(data,out)
                    else:
                        with z.open(member) as data:
                            shutil.copyfileobj(data,out)
                try:
                    if not matches(tmp,row):
                        raise ValueError("Input changed while preparing "+name)
                    if target.exists():
                        raise FileExistsError(target)
                    tmp.rename(target)
                finally:
                    if tmp.exists():
                        tmp.unlink()
            results.append((name,"verified and copied" if apply else "matched"))
    finally:
        if z:
            z.close()
    return results, missing

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("node", choices=sorted(x.stem for x in (ROOT/"compile-locks").glob("*.json")))
    p.add_argument("--search", action="append", type=Path, default=[], help="Explicit official dependency file or private install/cache directory; repeat as needed")
    p.add_argument("--fabric-api", type=Path, help="Official matching aggregate Fabric API JAR, if nested inputs have not been extracted")
    p.add_argument("--root", type=Path, default=ROOT/".local-deps/exact", help="Local output root corresponding to Gradle cwExactInputsRoot")
    p.add_argument("--apply", action="store_true", help="Copy verified inputs locally; default is dry-run")
    a = p.parse_args()
    manifest = json.loads((ROOT/"compile-locks"/(a.node+".json")).read_text(encoding="utf-8"))
    if a.fabric_api and manifest["loader"]!="fabric":
        p.error("--fabric-api is for Fabric targets only")
    found, missing = prepare(manifest,a.search,a.fabric_api,a.root/a.node,a.apply)
    print(f"{len(found)}/{len(manifest['inputs'])} checked inputs; {len(missing)} missing or SHA mismatch")
    for name in missing:
        print("MISSING",name)
    raise SystemExit(1 if missing else 0)

if __name__ == "__main__":
    main()
