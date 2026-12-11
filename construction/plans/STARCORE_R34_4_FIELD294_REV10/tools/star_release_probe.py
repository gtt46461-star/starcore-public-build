"""Exercise actual report and provider readback code on small deterministic local fixtures."""
import argparse
import ast
import hashlib
from types import ModuleType
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET
from unittest.mock import patch
import zipfile

APP='3d1743718be7905fd700856f6a336e26afe9f7c9'
SIGN='34a22825b42d84c842495313d0a7985f1c6f70f1'

def pinned(repo, commit, path):
    return subprocess.check_output(['git','-C',str(repo),'show',commit+':'+path],text=True)

def checksum(blob):
    return hashlib.sha256(blob).hexdigest()

def encode(value):
    return json.dumps(value, ensure_ascii=False, separators=(',', ':')).encode()

def report_cases(app, plan, root):
    source = 'tools/r342/report_ui_driver.py'
    report_code = pinned(app, APP, source)
    driver = ModuleType('starcore_field_driver')
    with patch.dict(os.environ, {'RUNNER_TEMP':str(root)}), patch.object(subprocess, 'check_output', return_value='emulator-fixture'):
        exec(compile(report_code,source,'exec'),driver.__dict__)
    driver.commit='0'*40
    driver.out={'reportReadbacks':[], 'activeProfile':'COMPACT_DIAGNOSTIC'}
    real_ids = [row['id'] for row in json.loads((plan/'audit/report_coverage.json').read_text())['checks']]
    assert len(set(real_ids)) == len(real_ids) == 96
    matrix_ids = tuple(row['id'].removeprefix('MATRIX:') for row in json.loads((plan/'audit/object_actions.json').read_text()) if row['id'].startswith('MATRIX:R930:'))
    assert len(set(matrix_ids)) == len(matrix_ids) == 19
    result = {}
    for name, keys, kinds in [('complete-identity',real_ids,matrix_ids),('replaced-check-id',real_ids[1:]+['RSEC-FIXTURE-UNKNOWN'],matrix_ids),('duplicate-matrix-kind',real_ids, (matrix_ids[0],)*19),('missing-check',real_ids[1:],matrix_ids)]:
        summary={'chapters':[{}]*11+[{'fieldFollowupR34':{'sourceCommit':driver.commit}}]}
        mission={'rawEvidence':False,'checks':{k:{'completes_contract':True} for k in keys},'sourceCommit':driver.commit,'chapters':12,'metrics':44,'reportSha256':checksum(encode(summary)),'jobId':'fixture','snapshotSha256':'1'*64}
        members={'R30_REPORT.json':encode(summary), 'STRATEGY_MATRICES.json':encode({'r930TypedSnapshotsR34':[{'id':k,'state':'OBSERVED_EMPTY'} for k in kinds]}),'R31_SEMANTIC_RECEIPT.json':encode(mission),'source-manifest.json':encode({'rawEvidenceIncluded':False})}
        log=[encode({'kind':'header','report_id':'fixture'})]
        log.extend(encode({'kind':'member','name':key,'raw_bytes':len(data),'raw_sha256':checksum(data)}) for key,data in members.items())
        prefix=b''.join(line+b'\n' for line in log)
        members['ARCHIVE_MANIFEST.jsonl']=prefix+encode({'kind':'footer','evidence_complete':True,'manifest_body_sha256':checksum(prefix),'members':len(members)})+b'\n'
        path=root/(name+'.zip')
        with zipfile.ZipFile(path,'w') as z:
            for key,data in members.items(): z.writestr(key,data)
        try: result[name]=driver.verify_report(path,'VERIFIED_ANDROID_SAF_ZIP')['status']
        except AssertionError as exc: result[name]=str(exc)
    return result

def provider_case(sign, root):
    path=sign/'.github/vivo-295-regression.py'
    src=pinned(sign,SIGN,'.github/vivo-295-regression.py')
    parsed=ast.parse(src)
    start=next(s.lineno for s in parsed.body if isinstance(s,ast.For) and 'range(18)' in ast.unparse(s.iter))
    exec_nodes=[s for s in parsed.body if s.lineno>=start]
    out=root/'provider';out.mkdir()
    env={'os':os,'out':out,'package':'fixture','json':json,'ET':ET,'subprocess':subprocess,'rows':[{'accepted':True}],'time':time,'run':lambda *args:'<map/>'}
    with patch.object(time,'sleep',return_value=None): exec(compile(ast.Module(body=exec_nodes,type_ignores=[]),str(path),'exec'),env)
    w=pinned(sign,SIGN,'.github/workflows/field-296.yml').split('  publish:',1)[1]
    return {'emptyParsedPrefs':json.loads((out/'live-provider.json').read_text()),'publishNeeds':re.search(r'^    needs: (.+)$',w,re.M)[1]}

def matrix_cases(app):
    base='app/src/main/java/com/ethk3/novaonepro/strategyv2/'
    def source(name):
        return pinned(app,APP,base+name+'.java')
    writer=source('ResearchContextR30R1')
    reader=source('MatrixRegistryStoreR30')
    assert 'payload.put("sourceRuns",refs)' in writer and 'id,refs.get(0)' in writer
    query=re.search(r'rawQuery\("(SELECT m.kind,count\(DISTINCT m.matrix_hash\)[^"]+)"',reader)[1]
    with sqlite3.connect(':memory:') as db:
        db.executescript("""
          CREATE TABLE research_matrix_snapshot_r930(matrix_hash TEXT,kind TEXT,analysis_run_id TEXT);
          CREATE TABLE r30r1_proposal(proposal_id TEXT,run_id TEXT,payload_json TEXT);
          CREATE TABLE r30r1_consume(proposal_id TEXT,consumed_at INTEGER);
          INSERT INTO research_matrix_snapshot_r930 VALUES('h1','STUDENT_ERROR','runA'),('h2','FEEDBACK','runB'),('h3','INVARIANCE','runA');
        """)
        db.execute('INSERT INTO r30r1_proposal VALUES(?,?,?)',('p','runA',json.dumps({'sourceRuns':['runA','runB']})))
        db.execute('INSERT INTO r30r1_consume VALUES(?,?)',('p',100))
        observed=sorted(row[0] for row in db.execute(query))
    return {'fixtureReferencedRuns':['runA','runB'],'observedAsConsumed':observed,'secondRunOmitted':'FEEDBACK' not in observed,'twoKindsAttributedFromFirstRun':len(observed)==2}
 
def main():
    p=argparse.ArgumentParser()
    for arg in ('app','plan'): p.add_argument('--'+arg,required=True,type=Path)
    p.add_argument('--sign',type=Path,help='Git clone holding signing history; defaults to --app')
    a=p.parse_args()
    with tempfile.TemporaryDirectory() as d:
        result={'reportFixture':report_cases(a.app,a.plan,Path(d)),'signingFixture':provider_case(a.sign or a.app,Path(d)),'matrixAttributionFixture':matrix_cases(a.app)}
    print(json.dumps(result,ensure_ascii=False,indent=2))
if __name__=='__main__':main()
