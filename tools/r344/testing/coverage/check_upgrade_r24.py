"""Verify disposable 305 -> 306 Android runs and SQL negative controls.
Only engineering evidence. Never consumes or updates the release ledger.
"""
from argparse import ArgumentParser
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile
import json
import re

COUNTS=dict(hot=5000,requests=800,shadow=4080,staging=131072)
DENY=dict(request_hash='REQUEST',late_rebind='REBOUND',same_count_different_stage='REBOUND',
          dropped_index='ORDER_INDEX',foreign_marker='ROOT',missing_tail='TAIL',foreign_shadow='SHADOW')


def check(test,why):
    if not test:
        raise ValueError('A30_UPGRADE_'+why)


def sha(path):
    return sha256(path.read_bytes()).hexdigest()


def installation(path,version):
    apk=path/'inspection.apk'
    with ZipFile(apk) as z:
        meta=json.loads(z.read('assets/diagnostics/build-identity-r334.json'))
        other=json.loads(z.read('assets/diagnostics/build-identity-r31.json'))
    for key in ('source_commit','source_tree','source_dirty'):
        check(meta[key]==other[key] and meta['source_dirty'] is False,'SOURCE')
    check(meta['inspectionOnly']['publishable'] is False,'ISOLATION')
    return dict(versionCode=version,commit=meta['source_commit'],tree=meta['source_tree'],sha256=sha(apk))


def read(p):
    return json.loads(p.read_bytes())


def run(folder,tag='pressure10'):
    paths=folder/'population'
    old=installation(folder.parent/'W09',577311305)
    current=installation(folder/tag,577311306)
    test=sha(folder/tag/'instrument.apk')
    check(current['commit']==(folder/tag/'compile-passed').read_text().strip(),'COMPILE')
    results=[]
    for tail in [13,14]:
        d=paths/('run'+str(tail))
        r=read(paths/('indexed%d.json'%tail))
        f=read(paths/('faults%s.json'%('13b' if tail==13 else '14')))
        check(r['tail']==f['tail']==tail and r['scope']=='R24_A30_OFFLINE_ONLY' and f['scope']=='ISOLATED_SQLITE_ONLY'
              and r['tradeRows']==0 and r['formalSettlement'] is None
              and r['independentFuture'] is f['independentFuture'] is False,'INPUT_ROLE')
        check(r['firstGap']=='202612060304' and r['lastGap']=='202612060313' and
              {k:v['rows'] for k,v in r['counts'].items()}==COUNTS and r['indexCount']==1664
              and 'r31_history_import_order' in ' '.join(r['stagingPlan']),'POPULATION')
        check(f['extendedBytes']==6241619968 and f['rows']==COUNTS['staging'] and
              len(f['rejected'])==len(DENY) and dict(f['rejected'])=={k:'A30_FIXTURE_'+v for k,v in DENY.items()},
              'NEGATIVE')
        incoming=(d/'android.sha').read_text().strip()
        check(re.fullmatch('[0-9a-f]{64}',incoming) and incoming==(d/'input.sha').read_text().strip(),'ADB_COPY')
        user,version,apk=(d/'before.package').read_text().split()
        check(user.isdecimal() and int(version)==old['versionCode'] and old['sha256']==apk,'OLD_BASE')
        record={}
        for key,build in [('before',old),('after',current)]:
            log=d/(key+'-'+tag+'.log')
            line=Path(str(log)+'.package').read_text().split()
            check(line==[user,str(build['versionCode']),build['sha256']],'PACKAGE')
            text=log.read_text()
            check(re.findall(r'^INSTRUMENTATION_STATUS_CODE: (.+)$',text,re.M)==['1','0'] and
                  re.findall(r'^INSTRUMENTATION_CODE: (.+)$',text,re.M)==['-1'] and
                  text.splitlines().count('OK (1 test)')==1 and 'FAILURES!!!' not in text and
                  'OverlayPopulationR24AndroidTest' in text and 'test=reopenOriginalRows' in text,'INSTRUMENT')
            elapsed,=re.findall(r'^Time: ([0-9.]+)$',text,re.M)
            record[key]=dict(verificationDurationSeconds=float(elapsed),logSha256=sha(log),
                             installedSha256=line[2],uid=int(line[0]))
        record.update(tail=tail,streamExpectations=r,databaseSha256=incoming,hostOnlyFaults=f,uidPreserved=True)
        results.append(record)
    check(len({r['databaseSha256'] for r in results})==2 and
          len({r['streamExpectations']['counts']['staging']['sha256'] for r in results})==2,'REUSE')
    return dict(before=old,after=current,runnerSha256=test,android='OFFLINE_AVD_ONLY',variants=results,
                independentFuture=False,handset=False,release=False,formalSettlement=False,
                sameProcessPerformanceMeasurement=False)


if __name__=='__main__':
    a=ArgumentParser()
    a.add_argument('w10',type=Path)
    a.add_argument('--build',default='pressure10')
    o=a.parse_args()
    print(json.dumps(run(o.w10,o.build),ensure_ascii=False,sort_keys=True,indent=2))
