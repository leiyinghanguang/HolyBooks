#!/usr/bin/env python3
"""Materialize the shared Android library for the native iOS target.

The compressed database is committed once. The uncompressed iOS copy is a build
artifact and must not be committed or copied into the app bundle as a duplicate.
"""
import gzip
from pathlib import Path
import shutil
import sys


def prepare(root: Path) -> Path:
    source = root / "app/src/main/assets/library.db.bin"
    output = root / "ios/HolyBooks/Resources/library.db"
    output.parent.mkdir(parents=True, exist_ok=True)
    with gzip.open(source, "rb") as compressed, output.open("wb") as raw:
        shutil.copyfileobj(compressed, raw)
    print(f"Prepared shared iOS library: {output}")
    return output


if __name__ == "__main__":
    repository = Path(sys.argv[1] if len(sys.argv) > 1 else __file__).resolve()
    if repository.name == "prepare_ios_library.py":
        repository = repository.parent.parent
    prepare(repository)
