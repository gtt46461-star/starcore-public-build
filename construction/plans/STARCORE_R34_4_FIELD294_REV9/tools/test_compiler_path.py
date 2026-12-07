#!/usr/bin/env python3
"""Run the Rev8 graph on unmodified 296 product code. Requires git, JDK 21 and Android API 36."""
import argparse
from collections import defaultdict
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tarfile
import tempfile

REV = "3d1743718be7905fd700856f6a336e26afe9f7c9"
PKG = Path("com/ethk3/novaonepro")
APP = Path("app/src/main/java")
ATOMS = Path("app/src/main/assets/cp4_atom_registry.jsonl")
SEMANTICS = Path("app/build/generated/source/r967") / PKG / "ResearchSemanticsGeneratedR967.java"
ADAPTERS = Path("verification/canonical/adapters/android")
JSON = Path("verification/r932/android-json")
IDS = {"ATOM2-210090b5cacd13c49eaa6e8f", "ATOM2-4fda83990ad00687da3720a1",
       "ATOM2-fe7785e94105374c1102718e"}
JAVAC = ["java", "-Xmx1550m", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-proc:none",
         "-nowarn", "-encoding", "UTF-8"]


def generated_build_names(work, product):
    """Resolve build-only Android symbols, excluded from candidate math and evidence identity."""
    pkg = "package com.ethk3.novaonepro; "
    out = work / "generated" / PKG
    out.mkdir(parents=True)
    ids = defaultdict(set)
    for source in product:
        for owner, key in re.findall(r"(?<![.\w])R\.(\w+)\.(\w+)", source.read_text()):
            ids[owner].add(key)
    inner = []
    for owner, keys in sorted(ids.items()):
        fields = [f"public static final int {key}={i};" for i, key in enumerate(sorted(keys), 1)]
        inner.append(f"public static final class {owner} {{" + "\n".join(fields) + "}")
    (out / "R.java").write_text(pkg + " public final class R {" + "\n".join(inner) + "}")
    fields = {"APPLICATION_ID": ('String', '"com.ethk3.novaonepro"'), "VERSION_NAME": ('String', '"296-host"'),
              "VERSION_CODE": ('int', '296'), "DEBUG": ('boolean', 'false')}
    gradle = (work / "app/build.gradle").read_text()
    defaults = {"String": '""', "int": "0", "boolean": "false"}
    for kind, name in re.findall(r"buildConfigField '(\w+)', '(\w+)'", gradle):
        fields[name] = (kind, defaults[kind])
    decl = [f"public static final {kind} {name}={val};" for name, (kind, val) in fields.items()]
    (out / "BuildConfig.java").write_text(pkg + " public final class BuildConfig {" + "\n".join(decl) + "}")
    prov = ("SOURCE_TREE_SHA256", "RESOURCE_MANIFEST_SHA256", "TOOLCHAIN_SHA256", "GENERATED_AT_UTC")
    (out / "BuildSourceIdentityCP12.java").write_text(pkg + "final class BuildSourceIdentityCP12 {"
        + "\n".join(f'static final String {name}="";' for name in prov) + "}")
    annotations = work / "generated/androidx/annotation"
    annotations.mkdir(parents=True)
    for name, field in (("RequiresApi", "value"), ("ChecksSdkIntAtLeast", "api")):
        (annotations / f"{name}.java").write_text(
            f"package androidx.annotation; public @interface {name} {{ int {field}(); }}")
    return sorted((work / "generated").rglob("*.java"))


def javac(files, classpath, classes, work):
    # Relative arguments keep paths with spaces and search order unambiguous.
    listing = work / "sources"
    listing.write_text("\n".join(f'"{p.relative_to(work)}"' for p in files))
    subprocess.run([*JAVAC, "-cp", classpath, "-d", str(classes), "@sources"], cwd=work, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True, help="Git clone containing the 296 revision")
    parser.add_argument("--android-jar", type=Path, help="platforms/android-36/android.jar")
    parser.add_argument("--runtime-device-evidence", type=Path, help="run the B05 Java probe using the same compiled product")
    opts = parser.parse_args()
    sdk = opts.android_jar
    if sdk is None:
        root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
        sdk = Path(root) / "platforms/android-36/android.jar" if root else None
    if sdk is None or not sdk.is_file():
        parser.error("supply --android-jar from Android SDK Platform 36 or configure ANDROID_HOME")
    sdk = sdk.resolve()
    fixture = Path(__file__).with_name("CompilerPathProbe.java").read_bytes()
    items = [APP, ATOMS, SEMANTICS, Path("app/build.gradle"), JSON, ADAPTERS / "util/Base64.java",
             ADAPTERS / "os/Debug.java", ADAPTERS / "os/Process.java", ADAPTERS / "os/SystemClock.java"]
    with tempfile.TemporaryDirectory(prefix="rev9-compiler-") as temp:
        work = Path(temp)
        archive = subprocess.check_output(["git", "-C", str(opts.source), "archive", REV, *map(str, items)])
        with tarfile.open(fileobj=io.BytesIO(archive), mode="r:") as tar:
            tar.extractall(work, filter="data")
        product = sorted((work / APP).rglob("*.java"))
        classes = work / "classes"
        classes.mkdir()
        java = work / "CompilerPathProbe.java"
        java.write_bytes(fixture)
        print(f"source={REV} productJava={len(product)} sdkSha256={hashlib.sha256(sdk.read_bytes()).hexdigest()}", flush=True)
        javac([*product, work / SEMANTICS, *generated_build_names(work, product)], str(sdk), classes, work)
        # Android SDK implementation bodies are stubs. The repository supplies these host adapters.
        product_classpath = os.pathsep.join((str(classes), str(sdk)))
        test_classes = work / "test-classes"
        test_classes.mkdir()
        javac([work / ADAPTERS / "util/Base64.java", work / ADAPTERS / "os/Debug.java",
               work / ADAPTERS / "os/Process.java", work / ADAPTERS / "os/SystemClock.java",
               *sorted((work / JSON).rglob("*.java")), java], product_classpath, test_classes, work)
        classpath = os.pathsep.join((str(test_classes), product_classpath))
        rows = {}
        for line in (work / ATOMS).read_text().splitlines():
            key = json.loads(line)["atomId"]
            if key in IDS:
                if key in rows:
                    raise ValueError("duplicate atom " + key)
                rows[key] = line
        if rows.keys() != IDS:
            raise ValueError(f"catalog missing {sorted(IDS - rows.keys())}")
        atoms = work / "atoms.jsonl"
        atoms.write_text("\n".join(rows[k] for k in sorted(rows)))
        subprocess.run(["java", "-Xmx600m", "-cp", classpath, "com.ethk3.novaonepro.r952.CompilerPathProbe",
                        str(atoms), str(work / "cas")], check=True)
        if opts.runtime_device_evidence:
            runtime = Path(__file__).with_name("test_runtime_causal.py")
            subprocess.run([sys.executable, str(runtime), str(opts.source.resolve()),
                            str(opts.runtime_device_evidence.resolve()), "--java-classpath", product_classpath], check=True)


if __name__ == "__main__":
    main()
