"""Run the existing R31 transaction protocol and independently reopen the R344 empty-original regression."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import urllib.request

parse=argparse.ArgumentParser()
parse.add_argument("--repo",type=Path,required=True)
parse.add_argument("--output",type=Path,required=True)
args=parse.parse_args()
repo=args.repo.resolve()
source=subprocess.check_output(["git","rev-parse","HEAD"],cwd=repo,text=True).strip()
def sha(data):return hashlib.sha256(data).hexdigest()
records=[]
def run(argv,expected=0):
    proc=subprocess.run(list(map(str,argv)),cwd=repo,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=240)
    raw=proc.stdout
    observations=[v for v in raw.decode(errors="replace").splitlines() if v.startswith(("R31_","R344_","source="))]
    records.append(dict(argv=list(map(str,argv)),exitCode=proc.returncode,sha256=sha(raw),observations=observations))
    if proc.returncode!=expected:raise RuntimeError(raw[-2200:].decode(errors="replace"))
    return observations

probes=Path(__file__).resolve().parent
with tempfile.TemporaryDirectory(prefix="b03-scheduler-jdbc-") as temp:
    scratch=Path(temp)
    jar=Path(os.environ.get("SQLITE_JDBC","/tmp/r31-baseline-deps/sqlite-jdbc.jar"))
    if not jar.is_file():
        jar=scratch/"sqlite-jdbc.jar"
        with urllib.request.urlopen("https://repo.maven.apache.org/maven2/org/xerial/sqlite-jdbc/3.46.1.3/sqlite-jdbc-3.46.1.3.jar",timeout=90) as response:
            jar.write_bytes(response.read())
    assert sha(jar.read_bytes())=="4a4832720a65eaf7f4d6fd7ede52087b994dc5633c076f9e994dc0c8b4b0b4fa"
    os.environ["SQLITE_JDBC"]=str(jar)
    original=(repo/"tools/r31/run_write_protocol_host.py").read_text()
    runner=original.replace("ROOT = pathlib.Path(__file__).resolve().parents[2]","ROOT = pathlib.Path.cwd()")
    runner=runner.replace("    adapters = {",'    adapters = {\n        "android/os/Process.java":"package android.os;public final class Process{public static int myPid(){return Math.toIntExact(ProcessHandle.current().pid());}}",')
    original_driver=(repo/"tools/r31/host/R31WriteProtocolHost.java").read_text()
    strict='need("LOCK_BUSY".equals(expected.category),"actual sole lock wait classified busy")'
    assert original_driver.count(strict)==1
    typed='need("TEMP_TIMEOUT".equals(expected.category) && "WAIT".equals(expected.phase) && expected.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK && expected.getCause()!=null && "CP3_DB_BUSY_DEADLINE".equals(expected.getCause().getMessage()),"current sole-writer deadline, phase, original cause and rolled-back outcome")'
    native_source=scratch/"R31WriteProtocolHost.java"
    native_source.write_text(original_driver.replace(strict,typed))
    harness=scratch/"host.py"
    harness.write_text(runner.replace('ROOT / "tools/r31/host/R31WriteProtocolHost.java"',repr(str(native_source))))
    native=scratch/"native"
    run([sys.executable,"-B",harness,"--prepare-contention",native])
    cp=os.pathsep.join(str(native/n) for n in ("platform","production","test","support-classes","sqlite-jdbc.jar","android.jar"))
    driver=["java","-Xmx512m","-cp",cp,"com.ethk3.novaonepro.R31WriteProtocolHost"]
    txn=run(driver+[scratch/"transaction.db"])
    run(driver+[scratch/"halt.db","halt-after-commit"],73)
    reopened=run(driver+[scratch/"halt.db","reopen-after-halt"])
    assert any(v.startswith("R31_WRITE_PROTOCOL_HOST_PASS") for v in txn)
    assert any(v.startswith("R31_REAL_HOST_JVM_HALT_RECOVERY_PASS") for v in reopened)
    run(["javac","-cp",cp,"-d",scratch,probes/"PlaceholderReadback.java"])
    negative=run(["java","-cp",str(scratch)+os.pathsep+cp,"com.ethk3.novaonepro.strategyv2.PlaceholderReadback"])
    assert len(negative)==2
    for case,row in zip(("empty","truncated"),negative):
        assert ("source="+source+" prepared=true case="+case+" data=") in row
        assert "artifactCommitted=0" in row and "unverified=1" in row
    result=dict(scope="HOST_NATIVE_SQLITE_JDBC",sourceCommit=source,baseDriverSha256=sha(original_driver.encode()),
                adapterSha256=sha(harness.read_bytes()),typedContractDriverSha256=sha(native_source.read_bytes()),
                sqliteJarSha256=sha(jar.read_bytes()),placeholderSha256=sha((probes/"PlaceholderReadback.java").read_bytes()),
                cases=records,originalExpectation="LOCK_BUSY",productionDeadline="TEMP_TIMEOUT/WAIT/ROLLED_BACK/CP3_DB_BUSY_DEADLINE")
    args.output.write_text(json.dumps(result,indent=2)+"\n")
    print(source,"all native JDBC checks reopened")
