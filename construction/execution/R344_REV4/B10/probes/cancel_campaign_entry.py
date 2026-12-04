"""Exercise CI's real report-campaign entry up to its Android UI boundary."""
import builtins
import dis
import json
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
from types import CodeType, ModuleType
from unittest.mock import patch

repo, receipt = map(Path,sys.argv[1:3])
version=sys.argv[3] if len(sys.argv)>3 else None
relative="tools/r342/ci_candidate_tests.py"
path=repo/relative
for folder in ("tools/r344","tools/r342"):
    sys.path.insert(0,str(repo/folder))
code = subprocess.check_output(["git","-C",str(repo),"show",version+":"+relative]) if version else path.read_bytes()
owner=ModuleType("ci_candidate_tests")
owner.__file__=str(path)
exec(compile(code,str(path),"exec"),owner.__dict__)
build=json.loads(receipt.read_bytes())
binding=json.loads((repo/"release/field211_execution_policy.json").read_bytes())
batch=binding["repairBatch"]
assert os.environ["R344_BATCH"] == batch, "R344_ACTIVE_BATCH_MISMATCH"
assert build["fieldRepair211"]["repairBatch"]==batch and build["fieldExecutionR344"]==binding
assert build["sourceCommit"]==subprocess.check_output(["git","-C",str(repo),"rev-parse","HEAD"],text=True).strip()
def unknown_globals(compiled, scope):
    missing=set()
    for line in dis.get_instructions(compiled):
        if line.opname=="LOAD_GLOBAL" and line.argval not in scope and not hasattr(builtins,line.argval):
            missing.add(line.argval)
    for item in compiled.co_consts:
        if isinstance(item,CodeType):
            missing.update(unknown_globals(item,scope))
    return missing
import b02_storage_cases, report_interactions
class AndroidBoundary(Exception):
    pass
with TemporaryDirectory() as temp:
    driver=ModuleType("report_ui_driver")
    driver.DEVICE="emulator-5554"
    driver.OUT=Path(temp)
    driver.CREATE="生成当前完整报告"
    driver.adb=lambda *args, **kw: "1" if "ro.kernel.qemu" in args else ""
    def setup_command(serial,*args):
        assert serial==driver.DEVICE
        return "1" if "ro.kernel.qemu" in args or "airplane_mode_on" in args else ""
    def at_menu(actual_driver,*,launch):
        assert actual_driver is driver and launch
        raise AndroidBoundary
    observed=[]
    real_cancel=b02_storage_cases.cancel_with_release_readback
    def observe(driver_arg,entry,received,originals):
        assert received==build and entry.func is report_interactions.open_report
        observed.append(received["sourceCommit"])
        return real_cancel(driver_arg,entry,received,originals)
    with patch.dict(sys.modules,report_ui_driver=driver), patch.object(owner,"adb",setup_command), \
         patch.object(report_interactions,"open_report",at_menu), patch.object(b02_storage_cases,"cancel_with_release_readback",observe):
        capture=owner.signed_report_campaign(driver.DEVICE,Path(temp),build)
        try:
            capture("candidate-cancel","COMPACT_DIAGNOSTIC",build["sourceCommit"])
        except AndroidBoundary:
            pass
        else:
            raise RuntimeError("real UI entry not called")
    assert observed==[build["sourceCommit"]]
    for module in (owner,b02_storage_cases,report_interactions):
        for name,value in vars(module).items():
            if getattr(value,"__module__",None)==module.__name__ and hasattr(value,"__code__"):
                assert not (missing:=unknown_globals(value.__code__,vars(module))),(module.__name__,name,sorted(missing))
print(json.dumps(dict(scope="HOST_ENTRY_ONLY",actualSignatureSource=build["sourceCommit"],receiptApkSha256=build["apkSha256"],uiBoundaryReached=True,deviceExecuted=False)))
