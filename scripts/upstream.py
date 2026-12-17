"""Import just DeFit, preserving local edits via a per-file three-way merge."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

BASE = Path(".github/defit-upstream")
ROOTS = ("patches/src/main/kotlin/app/danielthemaniel/patches/defit/",
         "patches/src/extension/java/app/danielthemaniel/patches/defit/",
         "patches/src/main/resources/defit/")


def git(*args):
    return subprocess.check_output(["git", *args])


def snapshot(commit):
    if not re.fullmatch("[0-9a-f]{40}", commit):
        raise ValueError("Invalid upstream SHA")
    result = {}
    for entry in git("ls-tree", "-rz", commit, "--", *ROOTS).split(b"\0"):
        if not entry:
            continue
        attrs, name = entry.decode().split("\t", 1)
        mode, kind, sha = attrs.split()
        if mode != "100644" or kind != "blob" or ".." in Path(name).parts or not name.startswith(ROOTS):
            raise ValueError(name)
        data = git("cat-file", "blob", sha)
        if name.endswith((".kt", ".java")):
            data = data.replace(b"danielthemaniel", b"amirgever")
        result[Path(name.replace("/danielthemaniel/", "/amirgever/"))] = data
    if not any(f.name == "DefitAutoStop.java" for f in result):
        raise ValueError("Upstream DeFit structure changed")
    return result


def merge(path, old, local, new):
    if old == new or local == new:
        return local
    if local == old:
        return new
    if None not in (old, local, new) and all(b"\0" not in b for b in (old, local, new)):
        with tempfile.TemporaryDirectory() as tmp:
            files = [Path(tmp)/n for n in ("local", "base", "incoming")]
            for file, data in zip(files, (local, old, new)):
                file.write_bytes(data)
            proc = subprocess.run(["git", "merge-file", "-p", *files], stdout=subprocess.PIPE)
            if not proc.returncode:
                return proc.stdout
    raise ValueError(f"Manual merge required for {path}")


def update(commit):
    base = BASE.read_text().strip()
    if base == commit:
        return False
    old, new = snapshot(base), snapshot(commit)
    changes = {}
    for path in sorted(old.keys() | new.keys()):
        if old.get(path) == new.get(path):
            continue
        local = path.read_bytes() if path.exists() else None
        data = merge(path, old.get(path), local, new.get(path))
        if data != local:
            changes[path] = data
    if not changes:
        return False
    for path, data in changes.items():
        if data is None:
            path.unlink()
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    BASE.write_text(commit + "\n")
    return True


if __name__ == "__main__":
    print("true" if update(sys.argv[1]) else "false")
