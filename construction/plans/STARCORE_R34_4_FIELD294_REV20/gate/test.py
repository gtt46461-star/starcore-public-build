"""Local controls only. No APK, retained receipts, live win rates or release authorization."""
import argparse,sys,json,tempfile,collections,importlib.util
from pathlib import Path
sys.dont_write_bytecode=True
def load(name,path):
    s=importlib.util.spec_from_file_location(name,path)
    m=importlib.util.module_from_spec(s);s.loader.exec_module(m)
    return m
guard=load('extra20',Path(__file__).with_name('guard.py'))

def reject(f,*args):
    try:f(*args)
    except ValueError as e:
        if str(e).startswith('READBACK20 '):return
        raise
    raise AssertionError('negative accepted')

def controls(t,a):
    gate=t.gate;previous=t.w.report
    names=[p.name for p in a.field.iterdir()]
    read=lambda n:(a.field/n).read_bytes()
    doc='R30_REPORT.json';receipt='R31_SEMANTIC_RECEIPT.json';sem=gate.parse(read(receipt))
    reg=gate.registry(t.v)
    gate.field_projection(names,read,*reg)
    previous.verify_document(read,names,gate)
    baseline=guard.verify_document(read,gate)
    labels=[]
    for label in ['quality','overall','chapter','hits','certificates','facts','frame','production','consumed','effective','matrix','indexRate']:
        d=json.loads(read(doc),parse_float=previous.Raw)
        first=d['chapters'][0];last=d['chapters'][-1];complete=last['completeSnapshotEvidenceR31'];idx=d['objectIndex']
        research=idx['researchCharts']['objects'][0]
        if label=='quality':
            d['evidenceAssessmentR33']['naturalQuality'].update(status='PASS_REPORTED_METRIC_EVIDENCE',verifiedMetricIds=['Q01'],pendingIds=[])
            for x in [d]+d['chapters']:x['naturalQuality']='PASS_REPORTED_METRIC_EVIDENCE'
        elif label=='overall':
            d['overallAcceptance']=d['evidenceAssessmentR33']['overallAcceptance']='PASS_REPORTED_METRIC_EVIDENCE'
        elif label=='chapter':first['commonMetrics']['independentFutureIssues']=1000
        elif label=='hits':first['summary'].update(futureActs=300,futureHits=300,bestFutureHr=1.0)
        elif label=='certificates':first['metrics']['activeCertificates']=30
        elif label=='facts':complete['facts']['futureHits']=10
        elif label=='frame':complete['sources']['researchFrames'][0]['payload_json']='{}'
        elif label=='production':research['produced']=True
        elif label=='consumed':research.update(actualSourceConsumptionReceipts=5,consumed=True)
        elif label=='effective':research['effective']=True
        elif label=='matrix':idx['matrices']['objects'][0]['retainedCount']=999999
        elif label=='indexRate':idx['productPassRate']=1.0
        if label in ['production','consumed','effective','matrix','indexRate']:
            for obj in (last,complete['sources']):obj['objectIndex']['sha256']=previous.h(idx)
        raw=previous.wire(d).encode()
        altered=gate.canonical(dict(sem,reportSha256=gate.sha(raw)))
        def changed(n):return raw if n==doc else altered if n==receipt else read(n)
        gate.field_projection(names,changed,*reg)
        previous.verify_document(changed,names,gate)
        reject(guard.verify_document,changed,gate)
        labels.append(label)
    return dict(baseline=baseline,oldReadbacksAcceptedNewRejected=labels)

def projection(x,stage,prev,token,bad):
    rows=[dict(id=str(i),payload={'v':i}) for i in range(3)]
    p={'stage':stage}
    if stage=='source':
        p.update(rows=rows)
        token=guard.sha([x['id'],x['caseKey'],x['objectKey'],x['run'],rows])
    else:
        p.update(inputHash=token,previousHash=guard.sha(prev))
        if stage in ('frame','query','page'):p.update(points=[dict(id='pt',sources=['0'],value=0)],unit='count')
        elif stage=='icon':p.update(resource='test-icon',visiblePixels=0 if bad=='icon' else 24)
        elif stage=='draw':p.update(marks=[dict(id='pt',value=9 if bad=='draw' else 0,visiblePixels=6)])
        elif stage=='unit':p.update(unit='count')
        elif stage=='drill':p.update(point='pt',value=0,sources=[rows[1 if bad=='drill' else 0]],unit='count')
        elif stage=='action':p.update(actionId='act',point='pt',proposal='controlled ablation')
        elif stage=='consumption':p.update(actionId='act',receiptId='use',consumer='test')
        elif stage=='followup':p.update(actionId='act',receiptId='later',consumptionId='other' if bad=='followup' else 'use',observed=0,unit='count')
        else:
            z=dict(testReadback=1)
            p.update(measure='test',unit='count',observed=1,artifact=z,artifactHash='0'*64 if bad=='artifact' else guard.sha(z))
    return p,token

def wrapped(t,b,x,j,bad):
    facts=x['value']['facts']
    h=t.o.sha([x['id'],x['caseKey'],x['objectKey'],x['run'],3])
    prev=token=None;records=[];links=[]
    for stage in t.o.STAGES[facts['type']].split():
        p,token=projection(x,stage,prev,token,bad)
        prev=p
        raw=dict(stage=stage,parent=h,business=dict(projection20=p))
        links.append(dict(stage=stage,parent=h,businessHash=t.o.sha(raw['business'])))
        h=t.o.sha(links[-1])
        key='role-%d'%j
        meta=dict(t.guard.meta(x),caseKey=x['caseKey'])
        ext=t.f.write(b,key+'-'+stage,t.g.canon(dict(meta,protocol='R19_STAGE_1',**raw)))
        records.append(dict(raw,extract=ext))
    facts['links']=links
    x['trace']=t.f.write(b,key,t.g.canon(dict(meta,records=records)))

def stages(t,a):
    raw,facts=t.data(a.field)
    total=collections.Counter();negatives=[]
    for spec in t.g.catalog():
        if spec['wave'] not in ('W07','W08'):continue
        with tempfile.TemporaryDirectory() as root:
            b=Path(root)
            ident=dict(wave=spec['wave'],source='1'*40,fixture=True)
            events=list(t.sample.fixture_events(spec,ident))
            put=lambda:(b/'observations.jsonl').write_bytes(b'\n'.join(map(t.g.canon,events)))
            t.build(b,events,spec,raw,facts,collections.Counter())
            put()
            t.guard.preflight(t.g,b,spec,t.w.cases)
            job=dict(identity=ident)
            reject(guard.enforce_cases,b,job,spec,t.v,t.gate)
            tested=set()
            for j,x in enumerate(events):
                if x['kind']=='negative' or not x['id'].startswith('OBJECT/'):continue
                typ=x['value']['facts']['type']
                total[typ]+=1
                if typ not in tested:
                    tested.add(typ)
                    for bad in ['icon','draw','drill','followup'] if typ=='RESEARCH_ACT' else ['artifact'] if typ=='MODEL' else []:
                        prev=token=None;records=[]
                        for stage in t.o.STAGES[typ].split():
                            prev,token=projection(x,stage,prev,token,bad)
                            records.append(dict(stage=stage,business=dict(projection20=prev)))
                        reject(guard.stage_readback,x,dict(records=records))
                        negatives.append(bad)
                wrapped(t,b,x,j,None)
            put()
            def combo(base,job,spec):
                digest=t.w.cases(base,job,spec)
                guard.enforce_cases(base,job,spec,t.v,t.gate)
                return digest
            t.guard.preflight(t.g,b,spec,combo)
    guard.need(sum(total.values())==330 and len(negatives)==5,'role count')
    return dict(acceptedControlledRoles=total,legacyShapeOnlyRejected=['W07','W08'],rejectedStageMutations=negatives)

def run(a):
    t=load('legacyTest',a.plan/'sim/test.py')
    root=Path('app/src/main/java/com/ethk3/novaonepro/strategyv2')
    names='ReportR27 ReportR29 ReportAssessmentR33 ReportObjectIndexR30 ReportResearchConsumptionR343 MetricEvaluatorR29 Q08ReportProjectionR325'.split()
    for name in names:
        path=root/(name+'.java')
        guard.need((a.source/path).read_bytes()==(a.candidate/path).read_bytes(),'changed producer '+name)
    f=dict(futureHits=111,futureActs=300,futurePeriods=500,independentFutureIssues=250,activeCertificates=1,qualifiedExperiments=2)
    guard.quantities(f)
    guard.same(guard.expected_quality('Q01',f),['DESCRIPTIVE_ONLY',0.37,111,300,300,guard.Q1],'descriptive')
    guard.same(guard.expected_quality('Q07',f),['RECORDED_UNVALIDATED',1,1,2,2,guard.Q7],'certs')
    for k,v in [('futureHits',301),('futureHits',True),('futureActs',501),('activeCertificates',3),('futurePeriods',-1)]:
        reject(guard.quantities,dict(f,**{k:v}))
    return dict(scope='HOST_CONTROLS_ONLY_NO_RELEASE_NO_REAL',comparedProducers=names,
                validNonzeroCountsDescriptiveOnly=True,invalidCountControls=5,stages=stages(t,a),reports=controls(t,a))
if __name__=='__main__':
    ap=argparse.ArgumentParser()
    for key in ('source','candidate','plan','field'):ap.add_argument('--'+key,type=Path,required=True)
    print(json.dumps(run(ap.parse_args()),sort_keys=True,indent=2))
