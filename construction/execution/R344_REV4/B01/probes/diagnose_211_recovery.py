"""Observe 211 startup/export and independent recovery cases on the original signed candidate."""
import json
import os
from pathlib import Path
import subprocess
import sys
import time

temp=Path(os.environ['RUNNER_TEMP'])
app=temp/'navigation-source'
for root in ['tools/r33','tools/r342','tools/r343','tools/r344']:
    sys.path.insert(0,str(app/root))

import report_ui_driver as ui
import report_interactions as nav

out=temp/'report-menu-observations'
out.mkdir(exist_ok=True)
ui.OUT=temp/'test-documents'
package=ui.PACKAGE
adb=ui.adb
assert adb('shell','getprop','ro.kernel.qemu').strip()=='1'
adb('root')
adb('wait-for-device')
adb('shell','cmd','connectivity','airplane-mode','enable')
adb('shell','svc','wifi','disable')
adb('shell','wm','size','480x850')
adb('shell','wm','density','195')
adb('shell','settings','put','system','screen_off_timeout','7200000')
adb('shell','svc','power','stayon','true')
nav.install_menu_navigator(ui)
def get(path):
    raw=adb('shell','cat',path,check=False)
    return json.loads(raw) if raw.strip() else {}
def latest():
    pointer=get(nav.ROOT+'/current-job.json')
    if pointer.get('jobId'):
        return get(nav.ROOT+'/jobs/'+pointer['jobId']+'/job.json')
    return {}
def excerpt(state):
    return {k:state.get(k) for k in ('stage','lastReason','jobId','attempt','revision','snapshotBytes','mode','resumeStage')}
def store(name,value):
    (out/name).write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n')
def install(path):
    assert 'Success' in adb('install',str(path))
    adb('shell','pm','grant',package,'android.permission.POST_NOTIFICATIONS')
def old_reports():
    install(temp/'211.apk')
    ui.commit='5c7f1b36eaee6036df280e85835bb0fb4ce0b40d'
    ui.out={'reportReadbacks':[],'activeProfile':'COMPACT_DIAGNOSTIC'}
    snapshots=[]
    for attempt in range(3):
        try:
            nav.open_report(ui)
            ready=ui.wait_for_report('original-211-attempt-'+str(attempt))
            saved=ui.save_report(ready,'original-211-attempt-'+str(attempt))
            snapshots.append(dict(result='READY',job=excerpt(latest()),status=saved['status'],sha256=saved['sha256']))
            store('211-observations.json',snapshots)
            return
        except Exception as error:
            snapshots.append(dict(result='FAILED',error=str(error),job=excerpt(latest())))
            store('211-observations.json',snapshots)
            time.sleep(5)
    raise RuntimeError('211_REPORT_RECOVERY_EXHAUSTED')
failed={}
try:
    old_reports()
except Exception as error:
    failed['legacy211']=str(error)
finally:
    if adb('shell','pm','path',package,check=False).strip():
        adb('uninstall',package)
signed=temp/'signed227'
apk,=signed.rglob('*.apk')
receipt,=signed.rglob('CI_BUILD_RECEIPT.json')
build=json.loads(receipt.read_bytes())
assert build['sourceCommit']==os.environ['SOURCE'] and build['apkSha256']=='c760044aa57e8b018b9aebe211a3dd998920ca58d5061287f3b5e5baa85b8b84'
install(apk)
for case,argv in [
    ('budget',[app/'tools/r344/run_report_check_budget_probe.py','--apk',apk,'--build-receipt',receipt,'--output',out/'budget']),
    ('zip',[app/'tools/r343/run_report_resume_probe.py','--build-receipt',receipt,'--originals',out/'zip','--during-zip'])]:
    adb('shell','am','force-stop',package)
    if case=='zip':(out/'zip').mkdir()
    with (out/(case+'.log')).open('wb') as stream:
        res=subprocess.run([sys.executable,'-B',*argv],cwd=app,stdout=stream,stderr=subprocess.STDOUT)
    store(case+'-state.json',dict(exitCode=res.returncode,job=excerpt(latest())))
    if res.returncode:
        failed[case]=res.returncode
    for extra in ['budget-pause-observed.json','report-navigation-steps.json']:
        f=ui.OUT/extra
        if f.is_file():
            (out/(case+'-'+extra)).write_bytes(f.read_bytes())
store('diagnostic-outcome.json',failed)
if failed: raise RuntimeError(str(failed))
