from pathlib import Path
import tempfile
import os
import subprocess
from upstream import merge, snapshot, update, BASE, ROOTS

def commit(message):
    subprocess.run(["git", "add", "."], check=True)
    subprocess.run(["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid",
                    "commit", "-qm", message], check=True)
    return subprocess.check_output(["git","rev-parse","HEAD"]).decode().strip()

with tempfile.TemporaryDirectory() as tmp:
    os.chdir(tmp)
    subprocess.run(["git","init","-q"], check=True)
    path = Path(ROOTS[1])/"extension/DefitAutoStop.java"
    path.parent.mkdir(parents=True)
    path.write_text("old\n2\n3\n4\n5\n")
    initial = commit("base")
    Path("other-app").write_text("unrelated")
    unrelated = commit("unrelated")
    path.write_text("new\n2\n3\n4\n5\n")
    changed = commit("change")
    BASE.parent.mkdir()
    BASE.write_text(initial)
    local = next(iter(snapshot(initial)))
    local.parent.mkdir(parents=True)
    local.write_text("old\n2\n3\n4\nscheduler\n")
    assert not update(unrelated)
    assert update(changed)
    assert local.read_text()=="new\n2\n3\n4\nscheduler\n"
    assert not update(changed)
    try:
        merge(path,b"old",b"mine",b"theirs")
    except ValueError:
        pass
    else:
        raise AssertionError("Conflict was silently accepted")
print("Upstream filtering, local edits, repeat runs and conflicts passed")
