#!/usr/bin/env python3
"""Bundle the pinned 141-version remote catalog; playback/download uses no GitHub API."""

import json
from pathlib import Path
import urllib.request


ROOT = Path(__file__).resolve().parents[1]
REPO = "leiyinghanguang/bible"
COMMIT = "4df01c77a3d91e261db756e9230a77ad0f0bb582"


def content(path: str) -> str:
    request = urllib.request.Request(
        f"https://raw.githubusercontent.com/{REPO}/{COMMIT}/{path}",
        headers={"User-Agent": "HolyBooks-build"},
    )
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read().decode("utf-8")


def main() -> None:
    index = json.loads(content("json/index.json"))
    readme = content("README.md")
    notes = {}
    for line in readme.splitlines():
        if not line.startswith("|") or "`" not in line:
            continue
        parts = [part.strip() for part in line.strip().strip("|").split("|")]
        if len(parts) == 4 and parts[2].startswith("`"):
            notes[parts[2].strip("`")] = parts[3]

    versions = []
    for group in index:
        for item in group["versions"]:
            code = item["abbreviation"]
            note = notes.get(code, "")
            if "New Testament only" in note:
                scope = "nt"
            elif "Old Testament only" in note:
                scope = "ot"
            elif "Incomplete" in note or "only" in note:
                scope = "partial"
            else:
                scope = "bible"
            versions.append(
                {
                    "code": code,
                    "name": item["name"],
                    "language": group["language"],
                    "languageTag": code.split("_", 1)[0],
                    "scope": scope,
                    "notes": note,
                    "url": f"https://raw.githubusercontent.com/{REPO}/{COMMIT}/json/{code}.json",
                }
            )
    if len(versions) != 141:
        raise RuntimeError(f"Expected 141 versions, got {len(versions)}")
    output = ROOT / "app/src/main/assets/remote_bible_catalog.json"
    output.write_text(
        json.dumps(
            {"formatVersion": 1, "repository": REPO, "commit": COMMIT, "versions": versions},
            ensure_ascii=False,
            separators=(",", ":"),
        )
        + "\n",
        encoding="utf-8",
    )
    print(f"Wrote {len(versions)} pinned versions to {output}")


if __name__ == "__main__":
    main()
