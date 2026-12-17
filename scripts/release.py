import datetime
import json
import re
import sys
from pathlib import Path

props = Path("gradle.properties")
old = re.search(r"^version = ([0-9.]+)$", props.read_text(), re.M)[1]
version = old
if "--bump" in sys.argv:
    major, minor, patch = old.split(".")
    version = f"{major}.{minor}.{int(patch)+1}"
    props.write_text(props.read_text().replace(f"version = {old}", f"version = {version}"))
    log = Path("CHANGELOG.md")
    log.write_text(log.read_text().replace("\n## ", f"\n## {version}\n\nImported DeFit changes from [upstream](https://github.com/Dan1elTheMan1el/Morphe-Patches/commit/{Path('.github/defit-upstream').read_text().strip()}).\n\n## ", 1))
meta = dict(created_at=datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%S"),
            description="amirgever - DeFit only. Daily, weekly and custom schedules with time or distance goals.",
            download_url=f"https://github.com/amirgever/Morphe-Patches/releases/download/v{version}/defit.mpp",
            signature_download_url="", version=version)
Path("patches-bundle.json").write_text(json.dumps(meta,indent=2)+"\n")
print(version)
