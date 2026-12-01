#!/usr/bin/env python3
"""Restore the exact uploaded 220 report, never reconstruct missing DB/model bytes."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import tempfile


def digest(path):
    with Path(path).open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def restore(root, output):
    root, output = Path(root).resolve(), Path(output).absolute()
    meta = json.loads((root / "manifest.json").read_text())
    if output.is_symlink() or output.resolve().is_relative_to(root.parent.parent.resolve()):
        raise ValueError("OUTPUT_MUST_BE_OUTSIDE_FROZEN_PLAN_AND_NOT_SYMLINK")
    if output.exists():
        if output.stat().st_size != meta["bytes"] or digest(output) != meta["sha256"]:
            raise ValueError("EXISTING_DIFFERENT_FILE_NOT_OVERWRITTEN")
        return {"status": "ALREADY_VERIFIED", "sha256": meta["sha256"], "bytes": meta["bytes"]}
    output.parent.mkdir(parents=True, exist_ok=True)
    fd, temporary = tempfile.mkstemp(prefix=".report220-", dir=output.parent)
    try:
        with os.fdopen(fd, "wb") as writer:
            for row in meta["parts"]:
                relative = Path(row["path"])
                if relative.is_absolute() or ".." in relative.parts:
                    raise ValueError("UNSAFE_PART_PATH")
                part = root / relative
                if part.is_symlink() or not part.resolve().is_relative_to(root):
                    raise ValueError("UNSAFE_PART")
                data = part.read_bytes()
                if len(data) != row["bytes"] or hashlib.sha256(data).hexdigest() != row["sha256"]:
                    raise ValueError("PART_CHANGED:" + row["path"])
                writer.write(data)
            writer.flush()
            os.fsync(writer.fileno())
        if Path(temporary).stat().st_size != meta["bytes"] or digest(temporary) != meta["sha256"]:
            raise ValueError("RESTORED_REPORT_IDENTITY_MISMATCH")
        # Atomic, refusing to replace a file created concurrently.
        os.link(temporary, output)
    finally:
        Path(temporary).unlink(missing_ok=True)
    return {"status": "RESTORED_EXACT_ORIGINAL", "sha256": meta["sha256"], "bytes": meta["bytes"]}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--parts", type=Path, default=Path(__file__).resolve().parents[1] / "evidence/report220")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    print(json.dumps(restore(args.parts, args.output), ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
