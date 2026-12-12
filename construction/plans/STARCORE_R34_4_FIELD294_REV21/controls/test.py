"""Replay only the supplied read-only field report. No altered evidence leaves memory."""
from pathlib import Path
import argparse,copy,importlib.util,json,re,sqlite3,sys
sys.dont_write_bytecode=True
def load(n,p):
    s=importlib.util.spec_from_file_location(n,p)
    m=importlib.util.module_from_spec(s);s.loader.exec_module(m)
    return m
g=load('readback21',Path(__file__).with_name('guard.py'))
def reject(fn,*args):
    try:fn(*args)
    except ValueError as ex:
        if str(ex).startswith('READBACK21 '):return
        raise
    raise AssertionError('unrejected')
def probe(code):
    # Pull joins, predicates, aggregates and the row-count mismatch expression from the actual Java source.
    raw=code.split('static void qualificationMetricsR31(Query q) {',1)[1].split('\n    }',1)[0]
    sql={}
    for k in ('join','rjoin'):sql[k]=re.search('String '+k+'="([^"]+)"',raw)[1]
    mismatch=re.search(r'q.add\("receiptStateMismatches",receipts\?"([^"]+)"\+join\+"([^"]+)"',raw)
    best=re.search(r'q.add\("bestFutureHr",active\?"([^"]+)"\+join\+"([^"]+)"',raw)
    aggregate=re.findall(r'\{"(futurePeriods|futureHits|futureActs|independentFutureIssues)","([^"]+)"\}',raw)
    g.need(len(aggregate)==4,'captured expressions')
    cols=[best[1]+sql['join']+best[2],mismatch[1]+sql['join']+mismatch[2]]
    cols.extend('(SELECT '+op+sql['rjoin']+')' for k,op in aggregate)
    fields=['bestFutureHr','receiptStateMismatches']+[k for k,op in aggregate]
    db=sqlite3.connect(':memory:')
    db.executescript("""
        CREATE TABLE r27_eprocess(policy_hash TEXT PRIMARY KEY,global_index INT,n INT,acts INT,hits INT);
        CREATE TABLE r27_live_shadow(policy_hash TEXT PRIMARY KEY,status TEXT);
        CREATE TABLE r29_qual_receipt(experiment_id TEXT,target_issue TEXT,act INT,hit INT);
        INSERT INTO r27_live_shadow VALUES('long','ACTIVE'),('tiny','ACTIVE_REPAIR1'),('hold','CONTROL_I00');
        INSERT INTO r27_eprocess VALUES('long',1,250,250,75),('tiny',2,1,1,1),('hold',3,1,1,1);
        INSERT INTO r29_qual_receipt VALUES('tiny','250',1,1),('hold','250',1,1);
    """)
    db.executemany("INSERT INTO r29_qual_receipt VALUES('long',?,1,?)",[(str(i+1),int(i<75)) for i in range(250)])
    read=lambda:dict(zip(fields,db.execute('SELECT '+','.join(cols)).fetchone()))
    valid=read()
    db.execute("UPDATE r29_qual_receipt SET hit=0 WHERE experiment_id='tiny'")
    inconsistent=read()
    changed=db.execute("""SELECT count(*) FROM r27_eprocess e JOIN r27_live_shadow s USING(policy_hash)
          JOIN (SELECT experiment_id,count(*) n,sum(act) a,sum(CASE WHEN act=1 AND hit=1 THEN 1 ELSE 0 END) h
                FROM r29_qual_receipt GROUP BY experiment_id) u ON u.experiment_id=e.policy_hash
          WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1') AND e.global_index>0 AND (e.n<>u.n OR e.acts<>u.a OR e.hits<>u.h)""").fetchone()[0]
    db.close()
    g.need(valid==dict(bestFutureHr=1.0,receiptStateMismatches=0,futurePeriods=251,futureActs=251,futureHits=76,independentFutureIssues=250)
        and inconsistent==dict(valid,futureHits=75) and changed==1,'SQL counterexample')
    return dict(projection=valid,oneReceiptChanged=inconsistent,proposedCountMismatch=changed)
def checks(w,a):
    read=lambda n:(a.field/n).read_bytes()
    gate=w.gate;old=w.prev.report
    doc='R30_REPORT.json';receipt='R31_SEMANTIC_RECEIPT.json'
    base=read(doc);names=[p.name for p in a.field.iterdir()]
    sem=gate.parse(read(receipt));reg=gate.registry(w.v)
    positive=g.verify_document(read,gate)
    accepted=[]
    for label in ['chapterQualified','chapterIssued','chapterGeneration','chapterConfirmation','chapterAblation','familyTrained','modelConsumed','matrixAlias','expertChild']:
        d=json.loads(base,parse_float=old.Raw)
        ix=d['objectIndex'];chap=d['chapters'];last=chap[-1];src=last['completeSnapshotEvidenceR31']['sources']
        if label=='chapterQualified':chap[0]['data']['qualification']=[dict(acts=250,hits=230,state='EVIDENCE_ABOVE_RANDOM')]
        elif label=='chapterIssued':chap[7]['data']['certificates']=[dict(status='ACTIVE',gate_version='R27_GATE_V1')]
        elif label=='chapterGeneration':chap[1]['data']['evolution']=[dict(generation=99,verified=1,paired_lcb=0.50)]
        elif label=='chapterConfirmation':chap[1]['data']['confirmation']=[dict(state='DONE',verified=1)]
        elif label=='chapterAblation':chap[9]['data']['ablation']=[dict(delta_u=1)]
        else:
            k=dict(familyTrained='F01',modelConsumed='ATOMNET',matrixAlias='MATRIX:R930:EVIDENCE_TEACHER',expertChild='E01')[label]
            obj=g.unique(ix['capabilities']['objects'],'id')[k]
            entry=g.unique(ix['lifecycleEntriesR31'],'id')[k]
            if label=='familyTrained':obj['capabilityStagesR344'].update(trained=True,artifact=True,effectiveness=True)
            if label=='modelConsumed':obj['consumed']=True;obj['capabilityStagesR344']['consumed']=True
            if label=='matrixAlias':obj['runtimeEvidenceR33']['canonicalReference']['sha256']='0'*64
            if label=='expertChild':
                rt=g.unique(src['capabilityRuntimeEvidenceR33']['objects'],'id')[k]
                rt['counters']['proposalWithChildRows']=rt['counters']['proposalRows']+1
                rt['counterReceiptSha256']=old.h(rt['counters'])
                ix['runtimeEvidenceR33']=src['capabilityRuntimeEvidenceR33'];obj['runtimeEvidenceR33']=rt
                obj['capabilityStagesR344'].update(trainingEvidence=rt['counters'],counterReceiptSha256=rt['counterReceiptSha256'])
            obj['lifecycleR31']['capabilityStagesR344']=entry['capabilityStagesR344']=obj['capabilityStagesR344']
            for part in (src,last):part['objectIndex']['sha256']=old.h(ix)
        raw=old.wire(d).encode()
        altered=gate.canonical(dict(sem,reportSha256=gate.sha(raw)))
        def changed(n):return raw if n==doc else altered if n==receipt else read(n)
        gate.field_projection(names,changed,*reg)
        old.verify_document(changed,names,gate)
        w.proof.verify_document(changed,gate)
        reject(g.verify_document,changed,gate)
        accepted.append(label)
    return dict(positive=positive,priorLocalReadbacksAcceptedNewRejected=accepted)
def run(a):
    w=load('wave20_review',a.plan/'tools/wave20.py')
    j=Path('app/src/main/java/com/ethk3/novaonepro/strategyv2')
    names='ReportR27 ReportR29 ReportObjectIndexR30 ReportSnapshotR30 CapabilityRuntimeEvidenceR33 ReportEvidenceProjectionR33 SequentialQualificationR27'.split()
    for name in names:
        p=j/(name+'.java')
        left,right=[(base/p).read_text() for base in (a.source,a.candidate)]
        if name=='ReportSnapshotR30':
            g.need(probe(left)==probe(right),'projection SQL drift')
            left,right=['\n'.join(x for x in part.splitlines() if 'query.rows("evolution"' not in x) for part in (left,right)]
        if name=='CapabilityRuntimeEvidenceR33':
            left,right=[part.split('private static void count(',1)[1].split('row.put("attribution",attribution);')[0]+part.split('row.put("artifactBytesVerified",null);')[1] for part in (left,right)]
            g.need('counterReceiptSha256' in right,'counter fields')
        g.need(left==right,'producer drift '+name)
    sql=probe((a.source/j/'ReportSnapshotR30.java').read_text())
    f=dict(maxFuturePeriods=250,bestFutureHr=.36,qualifiedExperiments=1,receiptStateMismatches=0,futurePeriods=250)
    rows=[dict(policy_hash='test',global_index=1,n=250,acts=250,hits=90,state='EVIDENCE_ABOVE_RANDOM')]
    g.support(rows,f)
    for k,v in [('maxFuturePeriods',251),('bestFutureHr',1.0),('qualifiedExperiments',2),('futurePeriods',251)]:
        reject(g.support,rows,dict(f,**{k:v}))
    return dict(scope='HOST_SQL_AND_PROJECTION_ONLY_NOT_SNAPSHOT_OR_CERTIFICATE_VALIDATION',
        matchedProducerSections=names,queryProbe=sql,impossibleFullSupportRejected=4,report=checks(w,a))
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('source','candidate','field','plan'):p.add_argument('--'+k,required=True,type=Path)
    print(json.dumps(run(p.parse_args()),sort_keys=True,indent=2,allow_nan=False))
