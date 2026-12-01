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
seen=[]
def view(label):
    for _ in range(4):
        if 'dumped to' in adb('shell','uiautomator','dump','/sdcard/starcore-menu.xml'):
            break
    xml=adb('shell','cat','/sdcard/starcore-menu.xml')
    (out/(label+'.xml')).write_text(xml)
    nodes=list(ET.fromstring(xml).iter('node'))
    rows=[dict(label=(n.get('text') or n.get('content-desc') or '')[:75],bounds=n.get('bounds'),kind=n.get('class'),
               id=n.get('resource-id')) for n in nodes if n.get('text') or n.get('clickable')=='true' or n.get('scrollable')=='true']
    seen.append(dict(label=label,nodes=rows))
    (out/'observed.json').write_text(json.dumps(seen,ensure_ascii=False,indent=2))
    return [n for n in nodes if n.get('text','').startswith('导出完整报告')]
def click_report(items,tag):
    if not items:return False
    import re
    n=items[0]
    l,t,r,b=map(int,re.findall(r'-?\d+',n.get('bounds','')))
    if r<=l or b<=t:return False
    adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
    view(tag+'-tap')
    return '生成当前完整报告' in (out/(tag+'-tap.xml')).read_text()
time.sleep(6)
for phase in ['startup','move-end','bottom-fling','continue-forward','upwards','focus']:
    if phase=='move-end':
        adb('shell','input','keyevent','KEYCODE_MOVE_END')
    if phase=='bottom-fling':
        adb('shell','for i in $(seq 1 24); do input swipe 230 750 230 90 70; done')
    for i in range(17 if phase in {'upwards','focus','continue-forward'} else 1):
        if phase=='continue-forward':
            adb('shell','input','swipe','230','620','230','210','540')
        elif phase=='upwards':
            adb('shell','input','swipe','230','210','230','620','540')
        elif phase=='focus':
            adb('shell','input','keyevent','KEYCODE_TAB')
        tag=f'{phase}-{i}'
        if click_report(view(tag),tag):
            print('OBSERVED_PRODUCTION_REPORT_MENU',tag,flush=True)
            raise SystemExit(0)
raise RuntimeError('ACTUAL_220_MENU_NOT_REACHED')
