#!/usr/bin/env python3
"""Rebuild product and run the isolated method/SQLite reproductions on Linux with JDK 21."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from scan_source import BASE
sys.path.insert(0,str(BASE/"tools"))
import test_compiler_path as old
from method_routes import build

TOOLS=Path(__file__).resolve().parent
def run(source,sdk,jdbc,out,with_graph):
    source,sdk,jdbc,out=[p.resolve() for p in (source,sdk,jdbc,out)]
    out.mkdir(exist_ok=True,parents=True)
    for path,wanted in ((sdk,"d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a"),(jdbc,"4a4832720a65eaf7f4d6fd7ede52087b994dc5633c076f9e994dc0c8b4b0b4fa")):
        if hashlib.sha256(path.read_bytes()).hexdigest()!=wanted:raise ValueError("unexpected dependency "+path.name)
    with tempfile.TemporaryDirectory(prefix="starcore-r11-") as tmp:
        w=Path(tmp);(w/"app").symlink_to(source/"app",target_is_directory=True)
        classes=w/"classes";classes.mkdir();product=sorted((w/old.APP).rglob("*.java"))
        if len(product)!=1408:raise ValueError("product source set")
        old.javac([*product,w/old.SEMANTICS,*old.generated_build_names(w,product)],str(sdk),classes,w)
        if with_graph:
            for visitor,name in ((BASE/"tools/MethodCallAudit.java","calls"),(TOOLS/"ClassDetails.java","details")):
                subprocess.run(["java","--add-exports","java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED",str(visitor),str(classes),str(w/(name+".tsv"))],check=True)
            build(w/"calls.tsv",w/"details.tsv",out)
        shim=w/"shim";shim.mkdir(); probes=w/"probes";probes.mkdir()
        adapters=source/"verification/canonical/adapters/android"
        stubs=sorted((source/"tools/r29/qual_host/shim").rglob("*.java"))+sorted((adapters/"os").glob("*.java"))+[adapters/"util/Base64.java"]+sorted((source/"verification/r932/android-json").rglob("*.java"))
        cp=os.pathsep.join(map(str,(classes,sdk,jdbc)))
        subprocess.run([*old.JAVAC,"-cp",cp,"-d",str(shim),*map(str,stubs)],check=True)
        runtime=os.pathsep.join(map(str,(probes,shim,classes,sdk,jdbc)))
        subprocess.run([*old.JAVAC,"-cp",runtime,"-d",str(probes),str(TOOLS/"BusinessCases11.java"),str(TOOLS/"StrategyCases11.java")],check=True)
        result=subprocess.check_output(["java","-cp",runtime,"com.ethk3.novaonepro.strategyv2.StrategyCases11"],text=True)
        (out/"jvm_cases.json").write_text(json.dumps(json.loads(result),indent=4)+"\n")
if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    for arg in ("source","android-jar","jdbc","out"):p.add_argument("--"+arg,type=Path,required=True)
    p.add_argument("--graph",action="store_true");a=p.parse_args();run(a.source,a.android_jar,a.jdbc,a.out,a.graph)
