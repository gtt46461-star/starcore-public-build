#!/usr/bin/env python3
"""Preprocess, syntax check and link the complete production CMake source set with host JNI."""
import argparse
import hashlib
import json
import os
import shutil
import subprocess
import tempfile
from pathlib import Path

def run(source,jni_include=None):
    cpp=source.resolve()/"app/src/main/cpp"
    jni=jni_include or (Path(os.environ["JAVA_HOME"]) if "JAVA_HOME" in os.environ else Path(shutil.which("java")).resolve().parents[1])/"include"
    libs = [p for sub in ("common","compress","decompress") for p in sorted((cpp/"vendor/zstd/lib"/sub).glob("*.c"))]
    units=[cpp/"report_native_cp4.c",cpp/"vendor/sqlite3.c",*libs]
    assert set(units)==set(cpp.rglob("*.c"))
    flags=["-std=gnu11","-DSQLITE_THREADSAFE=1","-DSQLITE_TEMP_STORE=1","-DSQLITE_DEFAULT_MEMSTATUS=1","-DSQLITE_OMIT_LOAD_EXTENSION=1","-DZSTD_DISABLE_ASM=1","-I"+str(jni),"-I"+str(jni/"linux"),"-I"+str(cpp/"vendor"),"-I"+str(cpp/"vendor/zstd/lib")]
    subprocess.run(["cc","-fsyntax-only",*flags,*map(str,units)],check=True)
    with tempfile.TemporaryDirectory() as d:
        so=Path(d)/"libstarcore_report_cp4.so"
        subprocess.run(["cc","-O0","-fPIC","-shared",*flags,*map(str,units),"-lm","-ldl","-lpthread","-o",str(so)],check=True)
        symbols=subprocess.check_output(["nm","-D","--defined-only",str(so)],text=True)
        entrypoints=sorted(line.split()[-1] for line in symbols.splitlines() if "Java_com_ethk3_novaonepro_" in line)
        if not entrypoints:raise ValueError("no JNI exports")
    return {"units":len(units),"files":[p.relative_to(cpp).as_posix() for p in units],"checked":"host JNI preprocessing, syntax, shared link","jniExports":entrypoints,
            "compiler":subprocess.check_output(["cc","--version"],text=True).splitlines()[0],"androidAbiExecuted":False}

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("source",type=Path);p.add_argument("--jni-include",type=Path);p.add_argument("--out",type=Path,required=True)
    a=p.parse_args();a.out.write_text(json.dumps(run(a.source,a.jni_include),indent=2,sort_keys=True)+"\n")
