"""Run original per-batch Android entry points against the exact published field APK."""
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import uuid
import xml.etree.ElementTree as ET

app = Path("app-source").resolve()
sys.path.insert(0, str(app / "tools/r344"))
sys.path.insert(0, str(app / "tools/r342"))
import ci_candidate_tests
import b11_delivery_cases as final
import b01_report_cases as report
import b03_scheduler_cases as scheduler
import b04_realtime_cases as realtime
import b05_checkpoint_cases as checkpoint
import b06_training_cases as training
import b07_evolution_cases as evolution
import b08_matrix_cases as matrix
import b09_qualification_cases as qualification
import b10_coverage_cases as coverage

tmp = Path(os.environ["RUNNER_TEMP"])
out = tmp / "engineering"
build = json.loads((tmp / "released-build.json").read_text())
package = "com.starcore.research.r13"
def run(*args):
    return subprocess.check_output(args, stderr=subprocess.STDOUT, timeout=600).decode().strip()

serial = run("adb","get-serialno")
if not serial.startswith("emulator-") or run("adb","shell","getprop","ro.build.version.sdk") != "34":
    raise RuntimeError("API34 emulator required")
run("adb","root")
run("adb","wait-for-device")
run("adb","install",str(tmp / "released.apk"))
run("adb","install","-t",str(tmp / "tests.apk"))
installed = run("adb","shell","pm","path",package).removeprefix("package:")
digest = run("adb","shell","sha256sum",installed).split()[0]
assert digest == build["apkSha256"]
assert build["sourceCommit"] == os.environ["SOURCE"]
methods = {
    "B01": [report.NATIVE[k] for k in ("closure","memo-budget","scope-history","cursor-rejections")],
    "B02": ["R344B02StorageNativeTest#preservesPinnedInputWhileAdvancingPastFiveThousand"],
    "B03": [scheduler.METHODS[k] for k in ("startup","retry","consumer")],
    "B04": [realtime.NATIVE[k] for k in ("current","business-scope","rank-after-reveal")],
    "B05": [checkpoint.METHODS[k] for k in ("checkpoint","pin-refused")],
    "B06": [training.TEST_CLASS + training.METHODS[k] for k in ("kernels","lineage-refusals")],
    "B07": [evolution.METHODS[k] for k in ("transfer","graph-refusal")],
    "B08": [matrix.METHODS[k] for k in ("matrices","chart-kinds")],
    "B09": [qualification.METHODS[k] for k in ("modern-mainline","registry")],
    "B10": [coverage.METHOD],
    "B11": [final.CASES["installed-identity"]],
}
rows = []
for batch, tests in methods.items():
    for index, method in enumerate(tests):
        name = f"{batch}-{index+1}"
        identity = dict(sourceCommit=build["sourceCommit"],sourceTree=build["sourceTree"],apkSha256=digest,
                        case=name,batch=batch,run=os.environ["GITHUB_RUN_ID"])
        if method==qualification.METHODS["modern-mainline"]:
            identity.update(case="modern-mainline",executionId=uuid.uuid4().hex,caseId="B09-modern-mainline")
        context = base64.urlsafe_b64encode(json.dumps(identity).encode()).decode()
        args = report.instrument_command(serial, method, "field295-"+name)
        args[-1:-1] = ["-e","field173Context",context]
        result = {"batch":batch,"method":method}
        try:
            proc=subprocess.run(args,capture_output=True,timeout=3300 if method==qualification.METHODS["modern-mainline"] else 600)
            output=proc.stdout+proc.stderr
            (out/(name+".log")).write_bytes(output)
            proc.check_returncode()
            report.verify_native_log(output)
            match = re.search(rb"field173Readback=(\{[^\n]+\})",output)
            if match:
                readback = json.loads(match[1])
                assert readback["apkSha256"] == digest and readback["readback"]
            result.update(accepted=True, logSha256=hashlib.sha256(output).hexdigest())
        except Exception as exc:
            result.update(accepted=False, reason=type(exc).__name__ + " " + str(exc)[:160])
            if (out/(name+".log")).exists():
                for line in (out/(name+".log")).read_text(errors="replace").splitlines():
                    if "AssertionError" in line or "Exception:" in line:
                        print(name,line[:400],flush=True)
        rows.append(result)
        print(name,method,result["accepted"],flush=True)
        (out/"cross-batch.json").write_text(json.dumps(dict(apkSha256=digest, cases=rows),indent=2))

assert all(row["accepted"] for row in rows)
