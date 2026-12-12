"""REV19 host controls only. Never use generated objects as production proof."""
from pathlib import Path
import sys, argparse, importlib.util, tempfile, json, copy, re

def fixture_capture(obs,originals):
    """Disposable test helper. No claim of independent capture or positive business result."""
    b={k:obs[k] for k in ('identity','id','kind','entry','objectKey','run')}
    if obs['kind']=='negative':
        row={'rejected':obs['id'],'reason':obs['reason'],'readback':obs['value']['readback']}
    else:row=originals[obs['objectKey']]
    return dict(b,protocol='R19_REPORT_CAPTURE_1',record=row)

def module(k,f):
    s=importlib.util.spec_from_file_location(k,f)
    out=importlib.util.module_from_spec(s);s.loader.exec_module(out)
    return out

guard=module('report_guard19',Path(__file__).resolve().with_name('guard.py'))
def rejection(fn,*a):
    try:fn(*a)
    except ValueError as e:
        if 'REPORT19 ' in str(e) or 'invalid' in str(e):return
        raise
    raise AssertionError('negative accepted')
def test_capture(z,raw,facts):
    from selftest16 import fixture_events, f, attach, object_fixture
    v=z.v;g=v.g;gate=z.gate
    evidence=[]
    def batch(spec,b,mode):
        ident={'source':'1'*40,'wave':spec['wave']}
        events=list(fixture_events(spec,ident))
        by={r['key']:r for r in gate.rows(spec)}
        if mode is None:
            _,extra=v.final_objects(spec);table=v.objects.registry();table.update(extra)
            try:
                for j,x in enumerate(events):
                    if x['id'] in by:continue
                    if x['id']=='XR04' and x['kind']!='negative':
                        attach(b,x);continue
                    if x['id'] in table:
                        object_fixture(b,x)
                        if x['kind']!='negative':continue
                    x['trace']=f.write(b,'unrelated-'+str(j),g.canon(['test',j]))
            finally:
                for k in extra:del table[k]
        for j,x in enumerate(events):
            if x['id'] not in by:continue
            row=by[x['id']];x['objectKey']=gate.rootkey(row)
            if x['kind']=='negative':
                x['value']['readback']=dict(origin=x['objectKey'],unauthorizedWrites=0,invalidAccepted=False,fault='WRONG_ITEM')
            else:
                x['value']=gate.proof(row,facts,'a'*64)
                x['run']=x['value']['facts']['job']
            cap=fixture_capture(x,raw)
            if mode=='empty_record' and j==0:cap={'unrelated':'Counter'}
            if mode=='other_run' and j==0:cap['run']='other'
            if mode=='wrong_value' and j==1:cap['record']=dict(cap['record'],value=1024)
            if mode=='false_negative' and j==2:cap['record']=dict(cap['record'],reason='invalid')
            link={k:x[k] for k in guard.NATIVE}
            ref=f.write(b,'raw-'+str(j),g.canon(cap))
            link.update(native=ref,valueHash=g.sha(g.canon(x['value'])))
            x['trace']=f.write(b,'trace-'+str(j),g.canon(link))
        (b/'observations.jsonl').write_bytes(b'\n'.join(g.canon(x) for x in events))
        g.build_index(b);job=dict(identity=ident,cards=g.load(b/'cards.json'))
        z.cases(b,job,spec)
        gate.bind_repeat(b,spec,v,facts,'a'*64)
        if mode:rejection(guard.enforce_cases,b,job,spec,v,gate)
        else:return guard.enforce_cases(b,job,spec,v,gate)
    total=0
    with tempfile.TemporaryDirectory() as d:
        for old in g.catalog():
            spec=old
            base=Path(d)/spec['wave'];base.mkdir()
            total+=batch(spec,base,None)
        spec={'wave':'W01','cases':[next(row for row in gate.rows(g.specs('W01')) if row['key'].startswith('METRIC/'))]}
        for mode in ('empty_record','other_run','wrong_value','false_negative'):
            b=Path(d)/mode;b.mkdir();batch(spec,b,mode);evidence.append(mode)
    guard.need(total==825,'unexpected total')
    return dict(cases=total,legacyAcceptedNewRejected=evidence)
def source_definitions(j):
    # Compile the production definition factory. Only its immutable map wrapper is extracted from ReportR27.
    import subprocess
    names=['MetricDefinitionsR29','CheckMetricCrosswalkR31','JsonR27']
    with tempfile.TemporaryDirectory() as tmp:
        p=Path(tmp)
        for name in names:(p/(name+'.java')).write_bytes((j/(name+'.java')).read_bytes())
        source=(j/'ReportR27.java').read_text()
        frozen=source[source.index('@SuppressWarnings("unchecked") static Object freezeR30'):source.index('static long nonnegativeR30')]
        program='package com.ethk3.novaonepro.strategyv2; import java.util.*; class ReportR27 {'+frozen+' public static void main(String[] args){System.out.print(JsonR27.write(MetricDefinitionsR29.r31Definitions()));}}'
        (p/'ReportR27.java').write_text(program)
        subprocess.run(['javac','-proc:none','-encoding','UTF-8','-d',tmp,*map(str,p.glob('*.java'))],check=True)
        result=json.loads(subprocess.check_output(['java','-Dfile.encoding=UTF-8','-cp',tmp,'com.ethk3.novaonepro.strategyv2.ReportR27']))
    guard.need(guard.h(sorted(result,key=lambda x:x['id']))==guard.DEFINITIONS,'definition drift')
    fields=['id','section','source_path','source_method','query_contract','evidence_member','required']
    registry=(j.parent/'ReportCheckRegistryCP12.java').read_text()
    contracts=[]
    for props,kind in re.findall(r'out.add\(new ReportCatalogCP4.CheckSpec\((.*?),ReportCatalogCP4.CheckKind\.(\w+),input->run',registry):
        values=json.loads('['+props+']')
        item=dict(zip(fields,values,strict=True))
        item.update(kind='check_contract',evidence_member='DIAGNOSTIC_SCOPE.json',check_kind=kind)
        contracts.append(item)
    guard.need('context.compactDiagnosticR64()?"DIAGNOSTIC_SCOPE.json":check.evidenceMember' in (j.parent/'ReportCatalogCP4.java').read_text(),'normal diagnostic export')
    guard.need(guard.h(sorted(contracts,key=lambda x:x['id']))==guard.CONTRACTS,'compact check drift')
    return {'compiledDefinitions':len(result),'normalDiagnosticContracts':len(contracts)}

def changed_measurement(original,gate):
    # In-memory controlled revision of one elapsed time only. Not a release or a new natural observation.
    import collections
    r=copy.deepcopy(original)
    m=next(x for x in r['metricResults'] if x['id']=='M04')
    last=r['chapters'][-1]
    timeline=last['completeSnapshotEvidenceR31']['sources']['timeline']
    sample=next(x for x in timeline if x.get('mono_settled') and x.get('mono_first_observed'))
    sample['mono_settled']=sample['mono_first_observed']+500
    m['observations']['observe_to_settled'].update({'max':500,'p50':500,'p95':500,'pass':True})
    m.update(status='RECORDED_UNVALIDATED',value=500.0)
    older={k:v for k,v in m.items() if k not in ('r31Definition','r31Evaluation','observationScopeR341','sourceReceiptSha256','sourceReceiptKind')}
    older.update(definitionVersion='R30_REPAIR_20261101')
    digest=guard.digest(gate.canonical(r['snapshotWatermark'])+b'|'+gate.canonical(older))
    m['sourceReceiptSha256']=digest
    m['r31Evaluation'].update(status='MEASURED_REQUIRES_VALIDATION',receiptHash=digest,value=500.0)
    layer=r['metricStatusLayersR344']
    layer['perMetric']['M04'].update(measurementStatus=m['status'],r31EvaluationStatus=m['r31Evaluation']['status'])
    for key in ['measurementStatus','r31EvaluationStatus']:
        layer[key+'Counts']=dict(collections.Counter(row[key] for row in layer['perMetric'].values()))
    last['metricStatusLayersR344']=copy.deepcopy(layer)
    last['allMetricResults']['sha256']=guard.h(r['metricResults'])
    view=next(x for x in r['chapters'][2]['metricResults'] if x['id']=='M04')
    view.update(status=m['status'],value=m['value'],sourceReceiptSha256=digest,evidenceSha256=guard.h(m))
    return gate.canonical(r)

def main():
    p=argparse.ArgumentParser()
    for key in ('plan','source','candidate','field'):p.add_argument('--'+key,type=Path,required=True)
    a=p.parse_args()
    z=module('audit_rev18',a.plan/'tools/wave18.py')
    gate=z.gate;v=z.v
    j=Path('app/src/main/java/com/ethk3/novaonepro/strategyv2')
    pinned={}
    for file in ['MetricEvaluatorR29','MetricDefinitionsR29','ReportEvidenceProjectionR33','ReportR29','IssueTimelineR30','JsonR27','CheckMetricCrosswalkR31']:
        rel=j/(file+'.java')
        raw=(a.source/rel).read_bytes()
        guard.need(raw==(a.candidate/rel).read_bytes(),'review protocol '+file)
        pinned[file]=guard.digest(raw)
    definitions=source_definitions(a.source/j)
    groups=next(s for s in (a.source/j/'ReportR29.java').read_text().splitlines() if 'String[] chapterMetrics=' in s)
    guard.need(re.findall('"([^"]+)"',groups)==guard.GROUPS,'chapter groups')
    names=[x.name for x in a.field.iterdir()]
    def read(n):return (a.field/n).read_bytes()
    registry=gate.registry(v)
    facts,counts=gate.field_projection(names,read,*registry)
    baseline=guard.verify_document(read,names,gate)
    doc='R30_REPORT.json';receipt='R31_SEMANTIC_RECEIPT.json'
    r=gate.parse(read(doc));sem=gate.parse(read(receipt))
    originals={'METRIC/'+m['id']:m for m in r['metricResults']}
    for n in names:
        if re.fullmatch(r'catalog-\d{4,}\.jsonl',n):
            for line in read(n).split(b'\n'):
                if not line.strip():continue
                x=gate.parse(line)
                if x['kind']=='check_result':originals['CHECK/'+x['id']]=x
    proofs=test_capture(z,originals,facts)
    fresh=changed_measurement(r,gate)
    synthetic=gate.canonical(dict(sem,reportSha256=guard.digest(fresh)))
    def changed_read(n):return fresh if n==doc else synthetic if n==receipt else read(n)
    gate.field_projection(names,changed_read,*registry)
    guard.need(guard.verify_document(changed_read,names,gate)==baseline,'fresh measurement')
    refused=[]
    for label in ['detachedValue','booleanSample','misboundSource','loweredMinimum','differentScope','wrongEvaluation','staleChapter','wrongSummary','staleSourceReceipt','eventTiming']:
        # Only change a disposable copy and the detached sem.reportSha256. Keep archives immutable.
        patched=copy.deepcopy(r)
        rows={x['metricId']:x for x in patched['metricResults']}
        m=rows['M04']
        if label=='detachedValue':m['value']=47.0
        if label=='booleanSample':m['sampleCount']=True
        if label=='misboundSource':m['sourceSnapshot']['reportJobId']='f'*64
        if label=='loweredMinimum':rows['Q05']['r31Definition']['minimumSample']=1
        if label=='differentScope':m['observationScopeR341']['denominator']=4
        if label=='wrongEvaluation':m['r31Evaluation']['value']=4.0
        if label=='staleChapter':patched['chapters'][2]['metricResults'][1]['value']=0
        if label=='wrongSummary':patched['chapters'][2]['m05OpportunityTimingR344']['status']='PASS'
        if label=='staleSourceReceipt':m['sourceReceiptSha256']='f'*64
        if label=='eventTiming':
            slots=patched['chapters'][-1]['completeSnapshotEvidenceR31']['sources']['timeline']
            hit=next(x for x in slots if x.get('mono_settled') and x.get('mono_first_observed'))
            hit['mono_settled']+=20
        raw=gate.canonical(patched)
        newsem=gate.canonical(dict(sem,reportSha256=guard.digest(raw)))
        def change(n):return raw if n==doc else newsem if n==receipt else read(n)
        gate.field_projection(names,change,*registry)
        rejection(guard.verify_document,change,names,gate)
        refused.append(label)
    print(json.dumps(dict(scope='HOST_REPLAY_NO_DEVICE_NO_RELEASE',sourceContract=definitions,changedM04Accepted=True,verifiedOriginal=baseline,metricReadback=proofs,
                          unchanged=pinned,oldProjectionAcceptedNewProjectionRejected=refused),sort_keys=True,indent=2))
if __name__=='__main__':main()
