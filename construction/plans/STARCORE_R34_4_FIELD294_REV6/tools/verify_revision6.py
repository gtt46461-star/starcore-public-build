#!/usr/bin/env python3
"""Cross-check the actual batch text, machine cards, scientific roles, source scope and the original diagnostic."""
import argparse
import csv
import gzip
import io
import json
from pathlib import Path
import re
import subprocess
import sys
import zipfile

sys.dont_write_bytecode=True
from verify_plan import verify, require, ROOT, APP, git, data
from hashlib import sha256

def source_rules():
    return {
        'V51RuntimeOrchestrator':['new DecisionGateEngine().decideV51B12(store, compiled)', 'V51CandidateRealGateR915.verifyAuthorized(store, compiled, authorized)'],
        'DecisionGateEngine':['B12_UNIQUE_DECISION_OWNER = "DecisionGateEngine#decideV51B12"'],
        'r952/EvolutionEvidenceR975':['RETIRED_CP12_FORMAL_RESEARCH_OWNER'],
        'r952/ModernFamilyFactoryCP12':['next_family BETWEEN 0 AND 14','variant BETWEEN 0 AND 39'],
        'r952/MutationGraphCP12':['rnd.nextInt(40)'],
        'r952/RollingLearnerR343':['MAX_ACTIVE=4','planOne(DbStore store'],
        'CertificateBundleServiceR929':['CP4_CERTIFIED_FIXED_CAP_0_05_NO_REAL_AUTHORITY'],
        'strategyv2/XiIncumbentSU2':['TRAIN_WINDOW = 2500','RETRAIN = 250','decideNextFull(int[][] history)'],
        'ResearchFeedbackCP12':['commitFinding(db,source,finding)','research_action_result_binding_cp12'],
    }

def check(source, report):
    result=verify(source,report)
    cards=data('repair_cards.json')
    actual={}
    for c in cards:
        sec=(ROOT/'batches'/(c['wave']+'.md')).read_text().split('<a id="'+c['id'].lower()+'"></a>',1)[1].split('<a id=',1)[0]
        for key in ['evidence','modifications','acceptance']:
            require(c[key] in sec,c['id']+' '+key+' differs between instructions and JSON')
        for a in c['anchors']:
            require(f"/{a['path']}#L{a['line']})　{a['fileAction']}" in sec,c['id']+' source action changed')
        page=(ROOT/'batches'/(c['wave']+'.md')).read_text()
        for doc in c['revision6Contracts']:
            require((ROOT/doc).is_file() and f'(../{doc})' in page,c['id']+' missing required contract')
        actual[c['id']]=set(a['selector'] for a in c['anchors'])
    for cid,methods in {'A12':{'drainOne'},'A19':{'planOne'},'A20':{'next_family BETWEEN 0 AND 14','public enum Family'},'A21':{'commitFinding','rnd.nextInt(40)'},'A27':{'evaluateCp4'},'A28':{'decideV51B12','verifyAuthorized'},'A29':{'evaluate','decideNextFull'}}.items():
        require(methods<=actual[cid],'missing active source owner '+cid)
    require(not any(a['path'].endswith('EvolutionEvidenceR975.java') for c in cards for a in c['anchors']),'retired owner in active cards')
    require('decideV50' not in actual['A28'],'wrong real decision owner')
    dirs=data('report_directions.json')
    needed={r['needKey'] for r in dirs['needs']}
    require(len(needed)==8 and all(r['rev6Wave'] and r['owners'] for r in dirs['needs']),'directions')
    stats=data('java_inventory_summary.json')
    with gzip.open(ROOT/'audit/java_inventory_app.tsv.gz','rt') as f:
        java=list(csv.DictReader(f,delimiter='\t'))
    with gzip.open(ROOT/'audit/java_inventory_other.tsv.gz','rt') as f:
        other=list(csv.DictReader(f,delimiter='\t'))
    with (ROOT/'audit/non_java_app.tsv').open() as f:
        non=list(csv.DictReader(f,delimiter='\t'))
    require(len(java)==1409 and len(java)+len(other)==4259 and stats['no_manifest_type_path']==132,'java inventory counts')
    require(len(non)==183 and sum(r['path'].startswith('app/src/main/') for r in non)==165,'non Java scope')
    if source:
        entries={x.split(b'\t',1)[1].decode():x.split(b'\t',1)[0].split()[2].decode() for x in git(source,'ls-tree','-rz',APP).split(b'\x00') if x}
        for rows,expected in [(java+other,{k for k in entries if k.endswith('.java')}),(non,{k for k in entries if k.startswith('app/') and not k.endswith('.java')})]:
            listed={r['path']:r['git_blob'] for r in rows}
            require(len(listed)==len(rows) and set(listed)==expected and all(entries[k]==v for k,v in listed.items()),'inventory/immutable tree mismatch')
        for file,lines in source_rules().items():
            body=git(source,'show',APP+':app/src/main/java/com/ethk3/novaonepro/'+file+'.java').decode()
            require(all(line in body for line in lines),'source behavior changed: '+file)
        require('android:process=":diagnostics"' in git(source,'show',APP+':app/src/main/AndroidManifest.xml').decode(),'process declaration')
    if report:
        with zipfile.ZipFile(report) as z:
            inner=next((name for name in z.namelist() if name.endswith('STARCORE_FULL_REPORT.zip')),None)
            def read_members(a):
                for n,h in dirs['reportMembersSha256'].items():
                    require(sha256(a.read(n)).hexdigest()==h,'raw report member '+n)
                raw=json.loads(a.read('UPGRADE_DIAGNOSIS.json'))['capabilityRepairR32']['capabilityNeedDiagnosticsR335']['needResults']
                require({(r['needKey'],r['classification'],r['ownerInspectionSha256']) for r in raw}==
                        {(r['needKey'],r['classification'],r['ownerInspectionSha256']) for r in dirs['needs']},'report directions mismatch')
            if inner:
                with zipfile.ZipFile(io.BytesIO(z.read(inner))) as a:read_members(a)
            else:read_members(z)
    result.update(javaListed=len(java)+len(other),productionJava=len(java),otherAppPaths=len(non),
                  roleEvidence='PENDING_NEW_BUILD',productEffect='AWAITING_NEW_PHONE_REPORT',
                  cardTextAndJsonMatched=len(cards))
    return result
if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--source',type=Path)
    cli.add_argument('--report',type=Path)
    args=cli.parse_args()
    print(json.dumps(check(args.source,args.report),ensure_ascii=False,indent=2))
