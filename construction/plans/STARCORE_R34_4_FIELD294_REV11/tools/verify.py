#!/usr/bin/env python3
"""Offline package validation; optionally reopen pinned real source and the original field report."""
import argparse
import csv
import gzip
import hashlib
import json
from pathlib import Path
import re
import sys
sys.dont_write_bytecode=True
from scan_source import BASE, REV
from opportunity_cases import cases

ROOT=Path(__file__).resolve().parents[1]
def need(v,msg):
    if not v:raise ValueError(msg)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(root):
    expected={}
    for line in (root/'SHA256SUMS').read_text().splitlines():
        h,p=line.split('  ',1)
        need(re.fullmatch('[0-9a-f]{64}',h) and not Path(p).is_absolute() and '..' not in Path(p).parts and p not in expected,'malformed manifest')
        expected[p]=h
    for p,h in expected.items():need(sha(root/p)==h,'payload '+p)
    files={p.relative_to(root).as_posix() for p in root.rglob('*') if p.is_file() and '__pycache__' not in p.parts}
    need(files==set(expected)|{'SHA256SUMS'},'manifest file set '+str(files.symmetric_difference(set(expected)|{'SHA256SUMS'})))
    return len(expected)
def tab(name):
    with gzip.open(ROOT/'audit'/(name+'.tsv.gz'),'rt',encoding='utf-8') as f:yield from csv.DictReader(f,delimiter='\t')
def get(name,root=ROOT):return json.loads((root/'audit'/(name+'.json')).read_text())
def validate(source=None,report=None):
    nbase=manifest(BASE);nnew=manifest(ROOT)
    for p in ROOT.rglob('*.md'):
        for link in re.findall(r'\[[^\]\n]*\]\(([^)\s]+)\)',p.read_text()):
            if link.startswith(('https://','http://','#')):continue
            need((p.parent/link.split('#')[0]).is_file(),'missing link '+str(p.name)+' -> '+link)
    old=get('repair_cards',BASE);news=get('findings11');batch=get('batches11')
    need([c['id'] for c in news]==[f'N{i:02}' for i in range(1,11)],'finding ids')
    need([c['wave'] for c in batch]==[f'W{i:02}' for i in range(1,11)],'batch ids')
    need([a for b in batch for a in b['cards']]==[c['id'] for c in old]==[f'A{i:02}' for i in range(1,32)],'31 card order')
    need(sorted(a for b in batch for a in b['rev10'])==sorted(c['id'] for c in get('findings10',BASE)),'inherited findings')
    owners={a:b['wave'] for b in batch for a in b['cards']}
    for c in news:
        need(c['wave']==owners[c['owner']] and all(v in owners for v in c['readback']),'owner '+c['id'])
        need(sum(c['id'] in b['primary'] for b in batch)==1 and c['id'] in next(b['primary'] for b in batch if b['wave']==c['wave']),'unique problem owner')
    totals=get('source_totals');files={r['path']:r for r in tab('all_paths')}
    need(len(files)==27704 and totals['revision']==REV and sum(int(r['bytes']) for r in files.values())==1179292874,'source census')
    need(sum(int(r['physical_lines'] or 0) for r in files.values())==7521362 and sum(int(r['unicode_codepoints'] or 0) for r in files.values())==820044120,'text census')
    for c in news:
        for a in c['anchors']:
            need(files[a['path']]['git_blob']==a['blob'],'finding blob')
            if source:
                raw=(source/a['path']).read_bytes()
                need(hashlib.sha256(raw).hexdigest()==files[a['path']]['sha256'],'physical source '+a['path'])
                line=raw.decode().splitlines()[a['line']-1]
                need(a['selector'] in line and hashlib.sha256(line.encode()).hexdigest()==a['line_sha256'],'source anchor '+c['id'])
    m=get('method_totals');need(m['methods']==34081 and m['compiled_product_classes']==4967,'declared methods')
    for name,num in [('methods',34081),('call_sites',138788),('field_sites',179415),('java_roles',1409),('file_review',1409),('sql_call_sites',8644),('source_declarations',32188+6081),('syntax_files',1787+70)]:
        need(sum(1 for _ in tab(name))==num,'table count '+name)
    grades={}
    for r in tab('file_review'):
        need(files[r['path']]['git_blob']==r['git_blob'],'role blob');k=r['static_evidence'];grades[k]=grades.get(k,0)+1
    need(sorted(grades.values())==[61,161,573,614],'reachability')
    n=get('native_compile');need(n['units']==28 and len(n['jniExports'])==15,'native units')
    f=get('field_window');need(f['version']==577311294 and f['verifiedMembers']==90,'field identity')
    need(f['groups']['cohortDrawn']['distribution']=={'POSITIVE':2,'ALREADY_LATE':18,'NO_CLEAN_PAIR':2},'field denominator 22')
    need(f['groups']['last30Clean']['distribution']=={'POSITIVE':2,'ALREADY_LATE':26,'NO_CLEAN_PAIR':2},'field denominator 30')
    need({r['target']:r['remainingMs'] for r in f['groups']['cohortDrawn']['rows'] if r['state']=='POSITIVE'}=={'202612060326':48249,'202612060327':35373},'field target pairs')
    j=get('jvm_cases');s=get('opportunity_cases')
    need(j['s0ActualOpenBeforeReturn']=='SETTLED/1' and j['s0ReturnBeforeActualOpen']=='SETTLED/1' and j['s0ReturnAfterFirstSeen']=='UNVERIFIED_PIT/null','N01')
    need(j['contradictoryReplayHit0Accepted'] and j['originalReplayHit1Accepted'],'N02')
    need(s['beforeLateAdditionalPolicy']==[2,2,2,2,0] and s['afterLateAdditionalPolicy']==[1,0,0,0,1] and s['previousFrozenRowsStillPresent']==2,'N03')
    need(s['oneScheduledPlusTwoObservationRows']==[1,1,1,3,0],'N04')
    need(j['calibrationRows']==600 and j['calibrationJsonBytes']==217112 and j['calibrationAdmittedAsSubmitted'] and not j['samePayloadAdmittedWithBoundedFlag'],'N05')
    need(j['pruneParentAndChildLegal'] and j['reportedPruneLossWithoutChampionTrace']==0 and abs(j['parentRelativeLoss']-2.327525036)<1e-8,'N06')
    need(j['ifProgramLegal'] and set(j['ifPruneCompared'])=={'(c 0.1)','(regime 128)'} and set(j['ifValueArms'])=={'(freq 1 32)','(freq 1 128)'},'N07')
    need(j['twoOriginalHoldoutBudgets']==[1,1] and j['durableDistinctHoldoutAfterBoth']==65,'N08')
    need(j['decodedDoublesFor80Through88Bytes']==[10]*8+[11],'N09')
    need(j['olderPolicyExactInPage80']==0 and j['olderPolicyExactInPage81']==1,'N10')
    if source:
        replay=cases(source);replay.pop('sqliteVersion'); saved=dict(s);saved.pop('sqliteVersion');need(replay==saved,'SQLite originals')
    if report:
        from field_window import run
        need(run(report)==f,'field original and reconstructed windows')
    charts=get('research_294',BASE)['charts']; coverage=get('report_coverage',BASE)
    need(len(charts)==18 and len(coverage['checks'])==96 and len(coverage['metrics'])==44 and len(get('object_actions',BASE))==165,'coverage')
    return dict(verified=True,base_payloads=nbase,revision_payloads=nnew,waves=10,cards=31,rev10_items=26,new_items=10,source_anchors=sum(len(c['anchors']) for c in news),physical_source_reopened=bool(source),phone_original_reopened=bool(report),tracked=27704)
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--source',type=Path);p.add_argument('--report',type=Path)
    a=p.parse_args();print(json.dumps(validate(a.source,a.report),ensure_ascii=False,indent=2))
