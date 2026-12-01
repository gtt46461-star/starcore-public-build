"""Replay the eight inherited selectors and content-check the unmodified original signed B01 run."""
import json
import os
from pathlib import Path
import subprocess
import sys

temp=Path(os.environ['RUNNER_TEMP'])
app=temp/'navigation-source'
for rel in ['tools/r344','tools/r33','tools/r342']:
    sys.path.insert(0,str(app/rel))
import b01_report_cases as b01
from ci_candidate_tests import run_android_case, installed
out=temp/'report-menu-observations'
out.mkdir()
run='46706851407'
package='com.starcore.research.r13'
source=os.environ['SOURCE']
apk,=(temp/'signed229').rglob('*.apk')
test_apk,=(temp/'tests229').rglob('*.apk')
receipt,=(temp/'signed229').rglob('CI_BUILD_RECEIPT.json')
build=json.loads(receipt.read_bytes())
assert build['sourceCommit']==source and str(build['ciRun'])==run
engineering=temp/'engineering229/engineering'
reports=json.loads((engineering/'signed-report-readbacks.json').read_bytes())
failures={}
try:
    b01.verify(build['fieldRepair211'],lambda n:(engineering/n).read_bytes(),build['apkSha256'],run,reports['reports'])
    (out/'content-readback.json').write_text(json.dumps(dict(source=source,ci=run,apkSha256=build['apkSha256'],reports=len(reports['reports']),caseIds=list(b01.REFS))))
except Exception as error:
    import traceback
    (out/'content-error.log').write_text(traceback.format_exc())
    failures['content']=str(error)
def adb(*args):
    return subprocess.check_output(['adb',*map(str,args)],text=True).strip()
serial=adb('get-serialno')
assert adb('shell','getprop','ro.kernel.qemu')=='1'
adb('root');adb('wait-for-device')
adb('shell','cmd','connectivity','airplane-mode','enable')
adb('shell','svc','wifi','disable')
assert 'Success' in adb('install',apk) and 'Success' in adb('install','-t',test_apk)
identity=installed(serial,out/'installed.log')
assert identity['apkSha256']==build['apkSha256']
plan=Path(os.environ['STARCORE_R341_PLAN_ROOT'])
records=json.loads((plan/'ACCEPTANCE_MATRIX.json').read_bytes())['cases']
cases=[c['id'] for c in records if c['id'].startswith(('R341-B02-','A-B02-')) and c['level']=='ENGINEERING' and c['test_contract'].get('android_scope_contract')]
assert len(cases)==8
for case in cases:
    try:
        cmd=json.loads(subprocess.check_output([sys.executable,'-B',plan/'tools/dispatch5.py','--plan',plan,'--case',case],cwd=app,text=True))
        sel=next(x.split('=',1)[1] for x in cmd if x.startswith('-Pandroid.testInstrumentationRunnerArguments.class='))
        scope=next(x.split('=',1)[1] for x in cmd if x.startswith('-Pandroid.testInstrumentationRunnerArguments.r30Sandbox='))
        run_android_case(serial,source,out,case_id=case,selector=sel,scope=scope)
    except Exception as error:
        failures[case]=str(error)
(out/'inherited-result.json').write_text(json.dumps(dict(actual=identity,source=source,cases=cases,failures=failures),indent=2))
if failures:raise RuntimeError(failures)
