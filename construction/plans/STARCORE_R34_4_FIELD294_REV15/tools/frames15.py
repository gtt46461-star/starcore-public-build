#!/usr/bin/env python3
"""Reopen 294 field readings and replay 296 chart selection SQL in a private SQLite fixture."""
import argparse
import hashlib
import json
import re
import sqlite3
import subprocess
import tempfile
from pathlib import Path

SHA = {'EvolutionLoopR27.java': '29902f5db814e350e8030d059bd381f23f909718043a7bf819de1b6fb2b77316',
 'R26_REPORT.json': '22f824a874330bc31d1013ee9c18d4fe3cb082ad9bc4421f7b78c97e68900557',
 'R30_REPORT.json': 'ce3b606c6fa7c5d42f419c1d2f1d84532d1c28ec65d2b7dbe96095ada3d9e47e',
 'ReportObjectIndexR30.java': 'ad8d2847a3e28fc8666a10adb0819f10517e61493b1d70591596c3290c037a79',
 'ReportResearchConsumptionR343.java': 'b45bcd6ad91d7b7221d23d1e3af38121f4498e65268a57fe1e092df113856177',
 'ReportSnapshotR30.java': '7619de53525da6508890383d785feab5c1638fab15f3183272da34f577640751',
 'ResearchActionSchemaR33.java': 'feea759404e3a5e871a9584db467b973f5eb956148f16d3648aa358cc8dea32e',
 'ResearchActionStoreR33.java': '150553e90941929fd27dd262cb856ce4b1518a94eba8c19227eef27ceac7b38c',
 'ResearchConsumptionStoreR31.java': 'a0ebb32dff584578a4d1ffa876cc583c12aeddbed6bfa28f8589da5c0e8449c8',
 'ResearchContextR30R1.java': '1cf4bd9da2fecc72e955774dfb39ec8f57c817bea1e8f3b882572fbd4030bc12',
 'ResearchGraphSpecsR30R1.java': 'f9bd370079e2db2257e92f06eaeb218d31a642747b412ff99a64c9946ab6e828',
 'ResearchInputPinR30R1.java': '67ad6b9c53f5aa0b66cad36b0bd1a8e0191732f89468fcdacb7c377ee8751cf3',
 'ResearchObservatoryR30R1.java': '25a98a6ea92e3bc248ac035039540f53fdbb11e1473ecf65dcafd0caaf2a7ff5',
 'ResearchPoolR27.java': '693d89b066d03b743555ffe60d13d9b88ea78c81bbb21a753b5ee288f10252ff',
 'ResearchSchemaR30R1.java': 'cd76115e79a012c650ae2fae5f1e1364e279c6822e7c5e7c304cf50a4f73ebd7',
 'ResearchSourceJournalR31.java': 'e5eb629c35ed5c3ddf3eea0d2b0403a568480ae077d233ffc8e366ddcc3cd574',
 'ResearchStoreR30R1.java': '2d5695a42013c3a8478f7fa71c73c7312cced8074ef4edc7351f83c9b1247dd4',
 'ResearchWorkbenchRepositoryR30R1.java': '177e87510c21eb328cfbf60c270cfb9d2007b36f273077a9f7dba81ca3198117',
 'SchemaR27.java': '6030534c81198cf0bf61af19f7ff323c98ebc30e15eb2a94517daf26c907537c',
 'UPGRADE_DIAGNOSIS.json': '7c219fabc413647106b609aa0460a244a399aa8ba88e219981efcb8acbe6ff89'}
COMMIT = "3d1743718be7905fd700856f6a336e26afe9f7c9"

def check(cond, msg):
    if not cond:
        raise ValueError(msg)

def sha(x):
    return hashlib.sha256(x.encode()).hexdigest()

def encode(x):
    return json.dumps(x,sort_keys=True,separators=(',',':'))

def load(path):
    b=path.read_bytes()
    check(hashlib.sha256(b).hexdigest()==SHA[path.name],path.name+" source not pinned")
    return b.decode("utf8")

def inspect(field):
    def read(key):
        return json.loads(load(field/(key+'.json')))
    r=read('R30_REPORT')['objectIndex']
    rows=r['researchCharts']['objects']
    diag=[x for x in read('UPGRADE_DIAGNOSIS')['capabilityRepairR32']['rows'] if x['group']=='researchCharts']
    check(len(rows)==len(diag)==18 and all(i['currentSourceProducedFrames']==0 and i['shown'] is None for i in diag),'field chart facts')
    ages={i['id']:r['sourceSnapshot']-i['runtimeReference']['updated_at'] for i in rows if i['runtimeReference']}
    check(len(ages)==17 and 'R06' not in ages,'field references')
    check(all(i['notProducedReason'] is None and i['produced'] is False for i in rows if i['id'] in ages),'field reasons')
    receipts=[i['consumptionEvidenceR343'] for i in rows]
    check(all(i['bornExact']==i['nonBornExact']==0 and i['bornComplete'] and i['nonBornComplete'] for i in receipts),'field receipts')
    times={i['readStartedAt']-r['sourceSnapshot'] for i in receipts}
    check(times=={13343},'field clocks')
    tasks={i['task_id']:i for i in read('R26_REPORT')['sections'][26]['metrics']}
    deps={'r27-observatory-r1':'IMMUTABLE_REPLAY_DATASET','r27-matrices-r1':'IMMUTABLE_REPLAY_DATASET','r27-study-r1':'r27-evolution','r27-evolution':'r27-replay-dataset'}
    for t,d in deps.items():
        check(d in tasks[t]['blocked_reason'],t)
    return dict(currentZero=len(rows),referenceAgeMs=[min(ages.values()),max(ages.values())],
        missingCurrentReason=len(ages),receiptStartDeltaMs=times.pop(),consumptionBothZero=len(receipts),
        tasks={k:[tasks[k]['status'],tasks[k]['cursor'],v] for k,v in deps.items()})

def query_fragments(files):
    # Exactly the 296 Java SQL builders. No Android environment or production database.
    def lines(name,a,b):
        return '\n'.join(files[name].splitlines()[a-1:b])
    program='''import java.util.*;
class FrameProbe {
 static class ResearchSourceJournalR31 {
 '''+lines('ResearchSourceJournalR31',113,117)+'''
 }
 static class ResearchInputPinR30R1 {
 '''+lines('ResearchInputPinR30R1',32,32)+'''
 }
 '''+lines('ReportResearchConsumptionR343',13,13)+lines('ReportResearchConsumptionR343',30,36)+lines('ReportResearchConsumptionR343',40,63)+'''
 static String select(){
 '''+lines('ResearchContextR30R1',46,46)+'''
 return sql;
 }
 static String pin(){
 String values="(?)";
 '''+lines('ResearchWorkbenchRepositoryR30R1',38,41)+'''
 return sql;
 }
 static String r06(Map<?,?> proposalPayload){
 Map<String,Object> link=new LinkedHashMap<>();
 '''+lines('ResearchConsumptionStoreR31',98,99).replace('return;', 'return link.toString();')+'''
 return "HAS_PLAN";
 }
 public static void main(String[] args){
 for(String s:List.of(select(),BORN_SQL,ACTION_SQL,pin(),r06(Map.of("candidateHash","child","componentPath","root/0"))))
   System.out.println(s);
 }
}'''
    with tempfile.TemporaryDirectory() as d:
        file=Path(d)/'FrameProbe.java'
        file.write_text(program,encoding='utf8')
        linesout=subprocess.check_output(['java',str(file)],text=True,cwd=d).splitlines()
    check(len(linesout)==5 and 'LEGACY_UNVALIDATED_ACTION_PRESERVED' in linesout[4],'R06 legacy')
    return linesout

def replay(source):
    root=source/'app/src/main/java/com/ethk3/novaonepro'
    files={Path(k).stem:load((root if k.startswith('ResearchWorkbench') else root/'strategyv2')/k)
           for k in SHA if k.endswith('.java')}
    select,born,actions,pin,legacy=query_fragments(files)
    db=sqlite3.connect(':memory:')
    db.row_factory=sqlite3.Row
    db.execute("PRAGMA foreign_keys=ON")
    for owner, tables in {
        'ResearchSchemaR30R1':['r30r1_analysis_run','r30r1_research_measure','r30r1_proposal','r30r1_consume','r30r1_chart_cache'],
        'ResearchSourceJournalR31':['r31_source_event','r31_source_member','r31_pin_source_fence'],
        'SchemaR27':['r27_policy'],'ResearchActionSchemaR33':['r33_research_applied']}.items():
        for t in tables:
            raw=re.search(r'("CREATE TABLE IF NOT EXISTS '+t+r' ?\([^"]+?")',files[owner])
            check(raw,'DDL '+t)
            db.execute(json.loads(raw[1]))
    for s in re.findall(r'"(CREATE INDEX IF NOT EXISTS r30r1_[^"]+)"',files['ResearchSchemaR30R1']):
        if 'task_progress' not in s: db.execute(s)
    dataset=sha('fixture')
    def run(name,when=1,role='SELECT',commit=COMMIT,view=None):
        frame={'datasetHash':dataset,'role':role,'usableResearchProduct':True}
        summary=encode({'sourceContract':{'abi':'probe'},'viewId':view or name,'frame':frame})
        db.execute("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                   (name,dataset,sha('parent'),role,commit,1,1,9,sha(encode(frame)),'COMMITTED',summary,when))
        return summary
    def measure(name,key,kind,data):
        db.execute("INSERT INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                   (name,key,kind,sha('parent'),'fixture',1,9,0,None,None,None,data))
    def cache(view,name,when):
        p=encode({'viewId':view,'runId':name})
        db.execute("INSERT INTO r30r1_chart_cache VALUES(?,?,?,?,?,?)",(view,sha(p),name,p,sha(p),when))
        return sha(p)
    specs=re.findall(r's\("(R\d\d)","[^"]+","[^"]+",\d,"([^"]+)"',files['ResearchGraphSpecsR30R1'])
    check(len(specs)==18,'graph registry')
    wanted={v:k for v,k in specs if v not in ('R06','R11','R14','R18')}
    wanted['MATRIX:CROSS_POSITION_FLOW']='MATRIX_CROSS_POSITION_FLOW'
    for v,k in wanted.items():
        summary=run(v,when=99 if v=='R10' else 1,role='TRAIN' if v=='R08' else 'SELECT')
        measure(v,v,k,summary)
    def hits(q):
        return [r[0] for r in db.execute(q,(dataset,1,COMMIT))]
    check(set(hits(select))==set(wanted),'FR01 baseline')
    for i in range(64):
        measure('R10',f'BUDGET_APPLIED_GENERATION:{i}','RESEARCH_BUDGET',encode({'sourceRun':'R10','beforeWeights':[1,2],'afterWeights':[2,1]}))
    old=hits(select)
    check(len(old)==64 and not (set(wanted)-{'R10'})&set(old),'FR01 interference')
    db.execute('CREATE TEMP TABLE requested(view_id TEXT,kind TEXT,role TEXT,PRIMARY KEY(view_id,kind,role))')
    db.executemany('INSERT INTO requested VALUES(?,?,?)',[(v,k,'TRAIN' if v=='R08' else 'SELECT') for v,k in wanted.items()])
    # Isolate the new prefilter, retain all original version and invalidation predicates.
    predicate='EXISTS(SELECT 1 FROM requested w WHERE w.view_id=m.measure_key AND w.kind=m.kind AND w.role=r.role) AND '
    fixed=select.replace("WHERE (r.role='SELECT'", "WHERE "+predicate+"(r.role='SELECT'",1)
    check(set(hits(fixed))==set(wanted),'FR01 filter')
    measure('R01','invalidate','INPUT_INVALIDATION','{}')
    check(set(hits(fixed))==set(wanted)-{'R01'},'FR01 invalidation')
    result={'FR01':dict(originalProducts=len(wanted),limitedRows=len(old),olderProductsLost=14,
                        withRegisteredKeys=len(wanted),afterInvalidatingOne=len(hits(fixed)))}
    # Original path is a component path, not a view key. Verify both distinct joins.
    run('prune',view='R06');measure('prune','root/0','ATOM_PAIRED_GAIN','{}');cache('R06','prune',101)
    measure('prune','CONSUMED_BY:prop','RESEARCH_SOURCE_CONSUMPTION',legacy)
    check('run,advice.componentPath,"ATOM_PAIRED_GAIN"' in files['ResearchStoreR30R1'],'FR02 source')
    check('if(p.researchProposal==null)' in files['EvolutionLoopR27'],'FR02 existing proposal')
    lookup=re.search(r'"(SELECT 1 FROM r30r1_research_measure WHERE run_id=\? AND measure_key=\? LIMIT 1)"',files['ResearchConsumptionStoreR31'])[1]
    def count06():
        found=db.execute(lookup,('prune','R06')).fetchone() is not None
        rows=list(db.execute(born,(COMMIT,)))
        check(len(rows)==1,'FR02 source rows')
        return [found,rows[0]['original_views']]
    before=count06()
    # Auxiliary typed link only tests discovery; it does not establish a real BORN receipt.
    measure('prune','R06','COMPONENT_VIEW_LINK',encode({'path':'root/0'}))
    after=count06()
    check(before==[False,None] and after==[True,'R06'],'FR02 view')
    result['FR02']=dict(oldProposalUnvalidated='LEGACY_UNVALIDATED_ACTION_PRESERVED' in legacy,
                        oldLookupAndViews=before,linkedLookupAndViews=after)
    # Confirm the quantum evidence is intentionally absent from both report scans.
    check('"RESOURCE_QUANTUM_APPLICATION"' in files['ResearchPoolR27'],'FR03 quantum')
    measure('R16','QUANTUM_APPLIED:session:task:100','RESOURCE_QUANTUM_APPLICATION','{}')
    count=lambda:len(list(db.execute(actions,(COMMIT,))))
    first=count()
    check(first==0 and not any(r['run']=='R16' for r in db.execute(born,(COMMIT,))),'FR03 routes')
    def insert(after):
        data=encode({'task':'task','quantum':after})
        db.execute('INSERT INTO r33_research_applied VALUES('+','.join(['?']*19)+')',
                   (sha('key'),'R16','R16','BUDGET_APPLIED','SELECT',dataset,1,COMMIT,'probe',
                    sha('input'),sha('product'),sha(encode({'task':'task','quantum':200})),sha(data),
                    'session:task',1,10,9,data,102))
    try: insert(200)
    except sqlite3.IntegrityError as e: check('CHECK constraint' in str(e),'FR03 no change')
    else: raise ValueError('FR03 no change accepted')
    insert(100)
    check(count()==1,'FR03 action visible')
    result['FR03']=dict(quantumRows=1,actionsFromQuantumAlone=first,afterSeparateActionRow=count(),unchangedRejected=True)
    clause=re.search(r'\bq.rows\("repairFrameIndex".*?18,"([^"]+)"',files['ReportSnapshotR30'])[1]
    report='SELECT frame_id FROM r30r1_chart_cache WHERE view_id=? AND '+clause+' ORDER BY view_id LIMIT 18'
    candidate=cache('R02','R02',103)
    run('past',commit='a'*40,view='R02')
    past=cache('R02','past',104)
    ui=db.execute(pin,('R02',COMMIT)).fetchone()[1]
    exported=db.execute(report,('R02',)).fetchone()[0]
    check(ui==candidate and exported==past and past!=candidate,'FR04 mismatched frame')
    bykey='''SELECT c.frame_id FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON r.run_id=c.run_id
             WHERE c.view_id=? AND r.source_commit=? AND r.dataset_hash=? AND r.source_revision=? AND
             r.role=? AND r.status='COMMITTED' AND c.run_id=? AND c.payload_hash=?'''
    check(db.execute(bykey,('R02',COMMIT,dataset,1,'SELECT','R02',candidate)).fetchone()[0]==candidate,'FR04 fixed')
    check(db.execute(bykey,('R02',COMMIT,dataset,1,'SELECT','R02',past)).fetchone() is None,'FR04 stale')
    result['FR04']=dict(ui='current',report='historical',exactKey='current',wrongHashRejected=True)
    db.close()
    return result

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--source',required=True,type=Path)
    parser.add_argument('--field',required=True,type=Path)
    args=parser.parse_args()
    print(encode(dict(scope='host SQL visibility and selected Java branches only',checkedJava=len(SHA)-3,
                      observations294=inspect(args.field),fixture296=replay(args.source))))
if __name__=='__main__':main()
