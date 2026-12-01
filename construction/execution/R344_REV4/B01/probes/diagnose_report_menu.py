"""Read the visible report controls on a fresh, offline 220 emulator installation."""
import json
import os
from pathlib import Path
import subprocess
import time
import xml.etree.ElementTree as ET

out=Path(os.environ['RUNNER_TEMP'])/'report-menu-observations'
out.mkdir()
package='com.starcore.research.r13'
def adb(*args):
    return subprocess.check_output(['adb',*args],text=True,timeout=40).strip()
assert adb('shell','getprop','ro.kernel.qemu')=='1'
adb('root')
adb('wait-for-device')
adb('shell','cmd','connectivity','airplane-mode','enable')
adb('shell','svc','wifi','disable')
adb('shell','wm','size','480x850')
adb('shell','wm','density','195')
adb('shell','settings','put','system','screen_off_timeout','7200000')
adb('shell','svc','power','stayon','true')
adb('shell','pm','grant',package,'android.permission.POST_NOTIFICATIONS')
adb('shell','am','start','-W','-n',package+'/com.ethk3.novaonepro.MainActivity')
import sys
sys.path.insert(0,str(Path(os.environ['RUNNER_TEMP'])/'navigation-source'))
import report_ui_driver as driver
import report_interactions as navigator

driver.commit='fca1560f941925e306a2a621e71edab0c353e1ea'
driver.out={'reportReadbacks':[],'activeProfile':'COMPACT_DIAGNOSTIC'}
driver.OUT=out
original_ui=driver.ui
samples=[]

def recording_ui():
    xml,tree=original_ui()
    index=len(samples)
    (out/f'observed-{index}.xml').write_text(xml)
    samples.append(dict(index=index,report=any(n.get('text','').startswith(driver.REPORT) for n in tree.iter('node')),
                        menu=any(n.get('text')=='完整检测报告' for n in tree.iter('node'))))
    (out/'observed.json').write_text(json.dumps(samples,indent=2))
    return xml,tree

driver.ui=recording_ui
navigator.install_menu_navigator(driver)
navigator.open_report(driver)
pointer=navigator.await_json(driver,navigator.ROOT+'/current-job.json',lambda r:r.get('jobId')==r.get('requestId') and bool(r.get('jobId')),45)
(out/'created-job.json').write_text(json.dumps(pointer,indent=2))
assert any(s['menu'] for s in samples)
print('OBSERVED_PRODUCTION_REPORT_MENU_AND_NEW_JOB',pointer['jobId'],flush=True)
