"""Additional REV19 readback for R31_METRICS_20261108 and CP12. Run after REV18."""
import json, math, hashlib, re, zipfile
from pathlib import Path

DEFINITIONS='a0f23d14a42c8d55483ac60ca9bfc2ab30a7e3864c05db0cbd7dc1accfe16e7d'
CONTRACTS='caf148fea7074f70f9735d52d38c2986160612535795c891dcf5d2678290c67c'
VERSION='R31_METRICS_20261108'
GROUPS=['Q01 Q02 Q03 Q04 Q07','M19 M21 M22 M27 M29 Q06','M03 M04 M05 M06 M07 M10','M11 M12 M13 M14','M08 M09 M18 M19 M27','M20 M24 M26 Q05','M23 M25','M28 M30 M35 Q03 Q07','M01 M02 M20 M34','M21 M22 M31 M36 Q06 Q08','M15 M16 M17','M01 M02 M17 M31 M32 M33 M34 Q01 Q02 Q03 Q04 Q05 Q06 Q07 Q08']
NATIVE=('identity','id','kind','entry','objectKey','run')
FIELDS='id metricId name definitionVersion kind role status value numerator denominator sampleCount unit population missingReason sourceReceiptSha256'.split()
def need(x,why):
    if not x:raise ValueError('REPORT19 '+why)
def digest(b):return hashlib.sha256(b).hexdigest()
class Raw(float):
    def __new__(cls,s):
        v=super().__new__(cls,s)
        need(math.isfinite(v),'invalid floating-point value')
        v.token=s
        return v
def wire(x):
    # JsonR27 sorts by Java string order. Keep native Double tokens for committed row hashes.
    if isinstance(x,dict):return '{'+','.join(wire(k)+':'+wire(x[k]) for k in sorted(x,key=lambda t:t.encode('utf-16-be')))+'}'
    if isinstance(x,list):return '['+','.join(wire(v) for v in x)+']'
    if isinstance(x,Raw):return x.token
    if isinstance(x,str):
        b=json.encoder.encode_basestring(x)
        if '\b' in x or '\f' in x:
            b='"'+''.join(('\\u%04x'%ord(t)) if t in ('\b','\f') else json.encoder.encode_basestring(t)[1:-1] for t in x)+'"'
        return b
    return json.dumps(x,allow_nan=False)
def h(x):return digest(wire(x).encode())
def num(x):return type(x) in (int,float,Raw) and math.isfinite(x)
def counts(a):
    for k in ('value','numerator','denominator','sampleCount'):
        x=a[k]
        need(x is None or num(x),'numeric '+k)
        if k=='sampleCount' and x is not None:need(type(x) is int and 0<=x<2**63,'invalid sampleCount')
        if k=='denominator' and x is not None:need(x>=0,'negative denominator')

def enforce_cases(base,job,spec,v,gate):
    # The old trace validates the envelope, not the content of the capture it points to.
    by={r['key']:r for r in gate.rows(spec)}
    n=0
    for x in v.g.lines(base/'observations.jsonl'):
        if x['id'] not in by:continue
        link=v.g.legacy.read_ref(base,x['trace'],job['identity'])
        path=v.g.legacy.read_ref(base,link['native'],None,json_body=False)
        record=gate.parse(path.read_bytes())
        need(type(record) is dict and record.get('protocol')=='R19_REPORT_CAPTURE_1','capture protocol')
        need(all(gate.same(record[k],x[k]) for k in NATIVE),'foreign capture')
        item=record['record'];key=gate.rootkey(by[x['id']])
        if x['kind']=='negative':
            expected={'rejected':x['id'],'reason':x['reason'],'readback':x['value']['readback']}
            need(gate.same(item,expected),'negative capture '+key)
        else:
            f=x['value']['facts']
            need(f['rawHash']==digest(gate.canonical(item)) and item['id']==key.split('/')[1],'wrong capture '+key)
            if key.startswith('METRIC/'):
                counts(item)
                projected={'denominator':item['denominator'],'measurementStatus':item['status'],'r31EvaluationStatus':item['r31Evaluation']['status']}
                need(gate.same(f['measured'],{k:item[k] for k in ('numerator','value','sampleCount')}),'measured tuple '+key)
                water=item['sourceSnapshot']
                need(water['reportJobId']==f['job'] and water['sourceManifest']['snapshotSha256']==f['snapshot'],'capture job '+key)
            else:
                need(item['kind']=='check_result','wrong row type')
                projected={k:item[k] for k in ('execution_state','health','completes_contract','domain_outcome')}
            need(gate.same(f['projection'],projected),'wrong projection '+key)
        n+=1
    need(n==3*len(by),'native count')
    return n

def evaluation(x,m,mb,errors,gate):
    k=x['id'];d=x['r31Definition'];ev=x['r31Evaluation'];scope=x['observationScopeR341']
    counts(x)
    need(x['definitionVersion']==VERSION==d['version'] and all(x[a]==d[a] for a in ('kind','id','name','target')),'definition '+k)
    need(gate.same(m,x['sourceSnapshot']) and gate.same(x['timeRange'],m['factsReadAt']),'source watermark '+k)
    source=m['sourceManifest']
    expected=dict(source['r341SqlObservationScope'],installation=source['verifiedInstallationR341'],snapshotHash=source['snapshotSha256'],
        runtimeObservedAt=source.get('runtimeObservedAt'),processEpoch=source.get('runtimeProcessEpochR341'),snapshotAt=m.get('capturedAt'),
        role=x['role'],population=x['population'],latestIssue=m.get('latestIssue'),windowDefinition=x['population'],sampleCount=x['sampleCount'],
        denominator=x['denominator'],requiredEvidence=d['requiredEvidence'])
    expected['scopeId']=h(expected)
    need(gate.same(scope,expected),'metric observation scope '+k)
    e={p:d[p] for p in ('id','version','denominator','minimumSample')}
    n=x['sampleCount'];val=x['value'];status=x['status']
    receipt=None;role=None;score=None;coverage=None;observed=None
    conclusion='UNKNOWN_SOURCE_MISSING'
    if n is not None and val is not None and not errors:
        older={a:y for a,y in x.items() if a not in ('r31Definition','r31Evaluation','observationScopeR341','sourceReceiptSha256','sourceReceiptKind')}
        older['definitionVersion']='R30_REPAIR_20261101'
        # All rows have the very same watermark. Hash the preimage with the native number tokens.
        pre=wire(dict(older,sourceSnapshot=None))
        left,sep,right=pre.partition('"sourceSnapshot":null')
        need(sep and '"sourceSnapshot":null' not in right,'unexpected nested source snapshot')
        receipt=digest(mb+b'|'+left.encode()+b'"sourceSnapshot":'+mb+right.encode())
        role='ENGINEERING_RUNTIME' if d['kind']=='ENGINEERING' else x['role']
        observed=n
        if k=='Q08' and role!='SYNTHETIC':conclusion='NOT_PROVEN_NOT_SYNTHETIC_ROLE'
        elif k!='Q08' and d['kind']=='QUALITY' and role!='NATURAL_FUTURE':conclusion='NOT_PROVEN_NOT_NATURAL_ROLE'
        elif n<=0:conclusion='INSUFFICIENT_ZERO_SAMPLES';coverage=0.0
        else:
            score=float(val);coverage=min(1.0,n/float(d['minimumSample']))
            if n<d['minimumSample']:conclusion='INSUFFICIENT_BELOW_MINIMUM_SAMPLE'
            elif status=='FAIL' or status.startswith('DATA_CONFLICT'):conclusion='FAIL'
            elif status=='PASS':conclusion='PASS'
            else:conclusion='MEASURED_REQUIRES_VALIDATION'
    e.update(receiptHash=receipt,role=role,diagnosticRoleRevision=d.get('diagnosticRoleRevision'),samples=observed,coverage=coverage,value=score,status=conclusion)
    need(x['sourceReceiptSha256']==receipt and x['sourceReceiptKind']==('SNAPSHOT_PROJECTION_ONLY' if receipt else 'ORIGINAL_EVIDENCE_UNAVAILABLE'),'measurement receipt '+k)
    need(gate.same(e,ev),'R31 evaluation '+k)
    return int(receipt is not None)

def timeline(raw,k,r,gate):
    seen=set();live=[];excluded=duplicates=conflicts=0
    for x in raw.get('timeline',[]):
        if x.get('event_role')!='LIVE':excluded+=1;continue
        if x.get('event_kind') not in (None,'DRAW' if k=='M04' else 'PREDICTION'):continue
        if x.get('outcome')=='EVENT_IDENTITY_CONFLICT':conflicts+=1;continue
        e=x.get('event_id')
        if isinstance(e,str):
            if e in seen:duplicates+=1;continue
            seen.add(e)
        live.append(x)
    need(gate.same([excluded,duplicates,conflicts],[r['legacyOrNonLiveRowsExcluded'],r['duplicateEventInstancesExcluded'],r['eventIdentityConflicts']]),'event inclusion '+k)
    segments=[('request_to_frozen','next_requested','next_frozen',5000),('settled_to_frozen','settled','next_frozen',5000)] if k=='M03' else [('observe_to_settled','first_observed','settled',1000)]
    for name,a,b,limit in segments:
        valid=[];missing=cross=negative=0
        for x in live:
            start=x.get('mono_'+a);end=x.get('mono_'+b)
            boot=x.get('boot_'+a);other=x.get('boot_'+b)
            if not num(start) or not num(end):missing+=1
            elif boot is None or boot!=other:cross+=1
            elif int(start)>int(end):negative+=1
            else:valid.append(int(end)-int(start))
        valid.sort()
        def pct(q):return valid[math.ceil(q*len(valid))-1] if valid else None
        expected=dict(n=len(valid),p50=pct(.5),p95=pct(.95),max=max(valid,default=None),missing=missing,crossBoot=cross,
                      targetP95=limit,metric=k,negativeMonotonicDifference=negative)
        expected['pass']=pct(.95)<=limit if valid else None
        need(gate.same(expected,r['observations'][name]),'raw event segment '+name)

def check_sources(rows,complete,last,gate):
    facts=complete['facts'];raw=complete['sources']
    if complete['sourceErrors']:return 0
    tested=0
    def result(k,v,n,d,s,state):
        nonlocal tested
        r=rows[k]
        need(gate.same([r[a] for a in ('value','numerator','denominator','sampleCount','status')],[v,n,d,s,state]),'source result '+k)
        tested+=1
    for k,v,d in [('M06','duplicateRealIssues','realRows'),('M22','behaviorDuplicates','behaviorDuplicates'),('M27','openQualificationConflicts','qualificationReceipts'),('Q07','activeCertificates','qualifiedExperiments')]:
        a=facts.get(v);den=facts.get(d)
        if a is not None:
            need(num(a) and (den is None or num(den)),'counter '+k)
            result(k,a,a,den,None if den is None else int(den),'FAIL' if k in ('M06','M27') and a>0 else 'RECORDED_UNVALIDATED')
        else:need(rows[k]['value'] is None,'no facts '+k)
    caps=raw.get('capabilities')
    if caps:
        need(gate.same(caps,rows['M23']['observations']['capabilities']),'M23 handler source')
        n=sum(c.get('executable') is True for c in caps)
        result('M23',n,n,len(caps),len(caps),'BLOCKED' if n!=len(caps) else 'RECORDED_UNVALIDATED')
    else:need(rows['M23']['value'] is None,'unavailable handlers')
    a=last['diagnosis']['actionableRules'];den=last['diagnosis']['expectedRules']
    if num(a) and num(den) and den>0:result('M31',a/den,a,den,int(den),'RECORDED_UNVALIDATED')
    for k,stage,budget in [('M03','request_to_frozen',5000),('M04','observe_to_settled',1000)]:
        r=rows[k];timeline(raw,k,r,gate);obs=r.get('observations',{});seg=obs.get(stage,{})
        if seg.get('p95') is None:
            need(r['value'] is None,'P95 missing '+k);continue
        p=float(seg['p95']);n=seg['n'];other=obs.get('settled_to_frozen',{}).get('p95')
        if k=='M03' and other is not None:p=max(p,float(other))
        status='FAIL' if p>budget else 'DATA_CONFLICT' if r['eventIdentityConflicts']>0 else 'RECORDED_UNVALIDATED'
        result(k,p,None,n,n,status)
    return tested

def verify_document(read,names,gate):
    """Validate original bytes and same-document concordance even when a summary has been rehashed."""
    def parse(data):return json.loads(data,parse_float=Raw,object_pairs_hook=gate.nopairs,parse_constant=lambda _:need(False,'nonfinite'))
    raw=parse(read('R30_REPORT.json'));m=raw['snapshotWatermark'];man=m['sourceManifest']
    src=parse(read('source-manifest.json'))
    need(all(k in man and gate.same(man[k],z) for k,z in src.items()),'detached source manifest')
    need(raw['metricRegistryVersion']==VERSION and raw['referenceFormat']=='R33_SHARED_EVIDENCE_REFERENCE_1','registered schema')
    chapters=raw['chapters'];last=chapters[-1];complete=last['completeSnapshotEvidenceR31']
    need(complete['format']=='R31_COMPLETE_CAPTURED_EVIDENCE_V1' and gate.same(complete['snapshotWatermark'],m),'complete evidence')
    need(gate.same(last['diagnosis'],raw['diagnosis']) and gate.same(last['metricStatusLayersR344'],raw['metricStatusLayersR344']),'chapter 12 rollup')
    rows=raw['metricResults'];by=gate.unique(rows,'id')
    need(h([by[k]['r31Definition'] for k in sorted(by)])==DEFINITIONS,'metric policy')
    contracts=[]
    for name in names:
        if re.fullmatch(r'catalog-[0-9]{4,}\.jsonl',name):
            for line in read(name).split(b'\n'):
                if line.strip():
                    rec=gate.parse(line)
                    if rec['kind']=='check_contract':contracts.append(rec)
    need(h(sorted(contracts,key=lambda r:r['id']))==CONTRACTS,'catalog definition')
    mb=wire(m).encode();receipt_count=sum(evaluation(x,m,mb,complete['sourceErrors'],gate) for x in rows)
    metric_h={k:h(y) for k,y in by.items()}
    identity={k:m.get(k) for k in ('schemaVersion','sourceCommit','reportJobId','factsReadAt','latestIssue')}
    identity['snapshotSha256']=man['snapshotSha256']
    marker=dict(identity,identitySha256=h(identity),reference='R30_REPORT.json#/snapshotWatermark',scope='IDENTITY_PROJECTION_FULL_WATERMARK_RETAINED_AT_REFERENCE')
    for row,k,data in [(last,'metricResults',rows),(last,'objectIndex',raw['objectIndex']),(complete['sources'],'objectIndex',raw['objectIndex'])]:
        ref=row['allMetricResults'] if k=='metricResults' else row[k]
        need(ref['format']=='R33_EXACT_IN_DOCUMENT_REFERENCE_1' and ref['reference']=='R30_REPORT.json#/'+k and ref['sha256']==h(data),'R33 exact reference '+k)
    projections=0
    for i,ch in enumerate(chapters):
        group=GROUPS[i].split()
        need(ch['sectionId']=='R30_%02d'%(i+1) and ch['metricRegistryVersion']==VERSION and gate.same(ch['sourceErrors'],complete['sourceErrors']),'chapter binding')
        need(sorted(y['metricId'] for y in ch['metricResults'])==sorted(group),'chapter metrics '+ch['sectionId'])
        for y in ch['metricResults']:
            k=y['metricId'];x=by[k]
            projected={name:x[name] for name in FIELDS if name in x}
            projected.update(sourceSnapshot=marker,evidenceRef='R30_REPORT.json#/metricResults[metricId='+k+']',evidenceSha256=metric_h[k],payloadScope='VALUE_PROJECTION_FULL_DEFINITION_AND_EVIDENCE_AT_REFERENCE')
            need(gate.same(projected,y),'chapter projection '+k)
            projections+=1
    timing=chapters[2]['m05OpportunityTimingR344']
    keys='status numerator observedClosedDeadlineDenominator verifiedFullCalendarDenominator fullCalendarDenominatorStatus coverageLowerBound coverageUpperBound predictionAttempts independentTargetIssues pendingTargetsExcluded missingDurableObservationTargets futureDurableObservationTargets conflictingDeadlineTargets conflictingIdentityTargets timelineSourceCoverage timelineRowsInSourceWindow timelineRowsCaptured timelineRowsOmitted'.split()
    need(gate.same(timing,dict({k:by['M05'].get(k) for k in keys},evidenceRef='R30_REPORT.json#/metricResults[metricId=M05]')),'M05 timing')
    tested=check_sources(by,complete,last,gate)
    return dict(metrics=len(rows),measurementHashes=receipt_count,projections=projections,contracts=len(contracts),sourceResults=tested)

def enforce_reports(base,job,spec,v,gate):
    refs=[v.g.legacy.read_ref(base,job['preservation'][key],job['identity'])['archive'] for key in ('after_export','repeat_export')]
    refs.extend(v.g.load(base/'preservation13.json')['fiveJobs'])
    for ref in refs:
        path=v.g.legacy.read_ref(base,ref,None,json_body=False)
        with zipfile.ZipFile(path) as z:verify_document(z.read,z.namelist(),gate)
    return len(refs)
