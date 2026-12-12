"""Generate the isolated R926 projection. The digest always binds the raw release input."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "app/build/generated/source/inspectionR24/com/ethk3/novaonepro/ReleaseManifestR926.java"
sys.path.insert(0, str(ROOT / "scripts"))
import r926_release_manifest as r926


def identity(base):
    if base["applicationId"] != "com.starcore.research.r13" or base["versionName"].endswith("-inspection"):
        raise ValueError("R24_INSPECTION_INVALID_PARENT")
    return dict(applicationId=base["applicationId"] + ".inspection",
                versionName=base["versionName"] + "-inspection")


if __name__ == "__main__":
    r926.check()
    manifest, digest, *_ = r926.expected()
    variant = dict(manifest, **identity(manifest))
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text("// Inspection build only. SHA-256 refers to the unmodified release input.\n"
                      + r926.java_text(variant, digest), encoding="utf-8")
