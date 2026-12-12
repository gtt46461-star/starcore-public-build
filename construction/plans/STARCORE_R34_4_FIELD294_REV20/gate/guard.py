"""Additional read-only checks for the R31 registry and controlled OBJECT captures.
Call after the unchanged REV19 checks. No business success can be inferred here.
"""
import collections, hashlib, json, math, re, sys, zipfile

COMMON='futurePeriods futureActs futureHits independentFutureIssues qualifiedExperiments activeCertificates evolutionAttempts policyObjects'
FIRST='futurePeriods futureActs futureHits independentFutureIssues maxFuturePeriods bestFutureHr qualifiedExperiments activeCertificates'
OBS=['qualification','realRows activeCertificates','qualification certificates','qualification','calibration','evolution confirmation ablation','certificates']
SCOPE='SOURCE_NOT_YET_MEASURED'
Q1='ACTIVE_EXPERIMENT_FUTURE_ACT_ROWS_NOT_INDEPENDENT_ISSUES'
Q7='CURRENT_R27_GATE_V1_ACTIVE_CERTIFICATES'

def need(flag,tag):
    if not flag:raise ValueError('READBACK20 '+tag)

def count(n):
    return type(n) is int and 0<=n<2**63

def same(a,b,tag):
    wire=lambda x:json.dumps(x,sort_keys=True,separators=(',',':'),allow_nan=False)
    need(wire(a)==wire(b),tag)

def subset(data,wanted,tag):
    same({k:data[k] for k in wanted},wanted,tag)

def nonempty(s):
    return type(s) is str and bool(s.strip())

def quantities(f):
    for k in (COMMON+' realRows maxFuturePeriods').split():
        need(f.get(k) is None or count(f[k]),'count '+k)
    for a,b in [('futureHits','futureActs'),('futureActs','futurePeriods'),('independentFutureIssues','futurePeriods'),('activeCertificates','qualifiedExperiments')]:
        if f.get(a) is not None and f.get(b) is not None:need(f[a]<=f[b],'ordering '+a)
    if f.get('bestFutureHr') is not None:
        x=f['bestFutureHr']
        need((isinstance(x,float) or type(x) is int) and 0<=x<=1,'best rate')

def expected_quality(k,f):
    a,b=f.get('futureHits'),f.get('futureActs')
    n,d=f.get('activeCertificates'),f.get('qualifiedExperiments')
    if k=='Q01' and a is not None and b:
        return ['DESCRIPTIVE_ONLY',a/b,a,b,b,Q1]
    if k=='Q07' and n is not None:
        return ['RECORDED_UNVALIDATED',n,n,d,d,Q7]
    state='NOT_DEPLOYED' if k=='Q02' and n==0 and f.get('realRows')==0 else 'INSUFFICIENT'
    return [state,None,None,None,None,SCOPE]

def check_quality(rows,f,src,errors):
    quantities(f)
    for i,names in enumerate(OBS,1):
        k='Q%02d'%i
        x=rows[k]
        need(x['role']=='FUTURE','role '+k)
        if errors:
            expected=['UNKNOWN_CAPTURE_FAILED',None,None,None,None,SCOPE]
        else:
            same(x['observations'],{n:src.get(n,f.get(n)) for n in names.split()},'observation '+k)
            expected=expected_quality(k,f)
        same([x[n] for n in 'status value numerator denominator sampleCount population'.split()],expected,'quality '+k)
    q=rows['Q08']
    need(q['role']==('FUTURE' if errors else 'SYNTHETIC'),'synthetic role')
    if not errors:
        subset(q,dict(realPermission=False,naturalQualityEligible=False),'synthetic authority')
        originals=src.get('q08FactoryOriginalsR325') or {}
        life=(src.get('lifecycleEvidenceR31') or {}).get('evidenceContractR31') or {}
        subset(q['observations'],dict(factoryCapabilityExperiment=src.get('factoryCapabilityExperiment') or {},
              syntheticControl=src.get('syntheticControl') or {},registeredFactoryValidation=life,
              originalFactoryTrialSet=originals),'factory source')
        if q['status']=='PASS':
            r=life['value']
            need(len(originals['rows'])==120==q['sampleCount'] and r['state']=='ACTIVE' and
                 r['sourceCommit']==q['sourceSnapshot']['sourceCommit'] and
                 q['validatedProducerReceiptSha256']==r['recordSha256'] and
                 0<=r['falseAlarmUpper95']<=.15 and .70<=r['signalPowerLower95']<=1,'synthetic proof')

def group(rows,ids,errors,kind):
    # Under the pinned R31 evaluation every measured receipt is SNAPSHOT_PROJECTION_ONLY.
    failed=[];states=collections.Counter();observed=0
    for k in ids:
        x=rows[k];s=x['status'];states[s]+=1
        need(x['sourceReceiptKind'] in ('SNAPSHOT_PROJECTION_ONLY','ORIGINAL_EVIDENCE_UNAVAILABLE'),'receipt kind')
        bad=s in ('FAIL','DATA_CONFLICT','BLOCKED') or s.startswith('INVALID') or s.endswith('_VIOLATION')
        if bad:failed.append(k)
        if bad or x['value'] is not None or s=='DESCRIPTIVE_ONLY':observed+=1
    status=('FAIL' if failed else 'INCOMPLETE_SOURCE_OR_METRIC_CONFLICT' if errors else
            'NOT_RUN_OR_RECEIPT_UNAVAILABLE' if kind=='physicalDevice' and not observed else
            'NOT_PROVEN' if kind=='naturalQuality' else 'PARTIAL' if observed else 'INSUFFICIENT')
    return dict(status=status,expected=len(ids),stateCounts=dict(states),missingIds=[],failedIds=failed,
                verifiedMetricIds=[],pendingIds=[i for i in ids if i not in failed])

def assessment(d,rows,errors):
    a=d['evidenceAssessmentR33']
    roles=dict(engineering=['M%02d'%i for i in range(1,37)],naturalQuality=['Q%02d'%i for i in range(1,8)],
               physicalDevice=['M13','M14','M28','M33','M34'],syntheticValidation=['Q08'])
    states={}
    for role,ids in roles.items():
        view=group(rows,ids,errors,role)
        subset(a[role],view,'assessment '+role)
        states[role]=view['status']
    overall='FAIL_RECORDED_METRICS' if 'FAIL' in states.values() else 'INCOMPLETE_SOURCE_OR_METRIC_CONFLICT' if errors else 'INCOMPLETE'
    subset(a,dict(expectedDistinctMetrics=44,duplicateMetricIds=[],sourceErrors=errors,errorCollectionAvailable=True,overallAcceptance=overall),'assessment')
    need(d['overallAcceptance']==overall,'overall')
    for chapter in [d]+d['chapters']:
        subset(chapter,{k:states[k] for k in ('naturalQuality','physicalDevice')},'quality projection')

def by(items,k):
    out={x[k]:x for x in items}
    need(len(out)==len(items),'duplicate '+k)
    return out

def consumption(src,key,old):
    receipt=src.get('lifecycleEvidenceR31',{}).get('researchConsumptionR343',{})
    value=receipt.get('value')
    if not isinstance(value,dict):return {},None
    digest=receipt.get('originalProjectionSha256')
    need(old.h(value)==digest,'consumption receipt digest')
    result=dict(sourceScope=receipt.get('sourceScope'),readStartedAt=receipt.get('readStartedAt'),projectionSha256=digest)
    for kind in ('born','nonBorn'):
        v=value.get(kind)
        if not isinstance(v,dict):continue
        for title,col in [('Exact','exactValidatedReceiptsByView'),('LowerBound','validatedReceiptLowerBoundsByView')]:
            z=(v.get(col) or {}).get(key)
            need(z is None or count(z),'consumption count')
            result[kind+title]=z
        result[kind+'Complete']=v.get('complete')
        result[kind+'Status']=v.get('status')
    state=False if all(result.get(t+'Complete') is True for t in ('born','nonBorn')) else None
    if any(result.get(t+'LowerBound') for t in ('born','nonBorn')):state=True
    return result,state

def charts(index,src,f,old,gate):
    same([index['productPassRate'],index['detectionExecutionRate']],[None,None],'metadata rates')
    same(index['boundedPayloads'],by(src.get('rowsetIndexes',[]),'key'),'bounded index')
    for key in ('researchFrames','researchMeasures','certificates','qualification','chartObjectIndex','repairFrameIndex','matrixObjectIndex'):
        a=index['boundedPayloads'].get(key)
        if a is None:continue
        need(all(count(a[k]) for k in ('total','shown','omitted')) and a['shown']==len(src[key]) and
             a['total']==a['shown']+a['omitted'] and a['displayIsFullDenominator'] is (a['omitted']==0),'rowset '+key)
    for k,col in [('certificates','activeCertificates'),('qualification','qualifiedExperiments')]:
        meta=index['boundedPayloads'].get(k)
        if meta is not None and f.get(col) is not None:need(f[col]<=meta['total'],'inventory '+k)
    cache={a['panel_id']:a for a in src.get('chartObjectIndex',[])}
    frames={a['view_id']:a for a in src.get('repairFrameIndex',[])}
    matrices={'R930:'+a['kind']:a for a in src.get('matrixObjectIndex',[])}
    entries=by(index['lifecycleEntriesR31'],'id')
    for key,n in [('legacyCharts',29),('researchCharts',18),('matrices',20),('capabilities',82)]:
        group=index[key];items=by(group['objects'],'id')
        subset(group,dict(expected=n,total=len(items),shown=len(items),omitted=max(0,n-len(items))),'category '+key)
        if key=='researchCharts':need(set(items)=={'R%02d'%i for i in range(1,19)},'research catalog')
        if key!='capabilities':need(len(items)==n,'coverage '+key)
        for name,row in items.items():
            need(name==row['objectId'] and row['effective'] is None,'object identity or efficacy')
            life=row['lifecycleR31']
            same(life,entries[name],'life copy')
            need(life['id']==name and life['status']=='NOT_PASS' and life['produced']!='VALUES' and life['effective']!='YES','lifecycle')
            if key=='capabilities':continue
            if key=='legacyCharts':
                ref=cache.get(name);produced=True if ref is not None else None
                consumed=None
            elif key=='matrices':
                ref=matrices.get(name)
                z=f.get('su2MatrixRows') if name=='SU2:LEARNED_FACTOR_TEACHER_CHECKPOINT' else (ref or {}).get('retainedCount')
                need(z is None or count(z),'retained count')
                same(row['retainedCount'],z,'matrix count')
                produced=None if z is None else z>0
                consumed=None
            else:
                ref=frames.get(name)
                z=f.get('researchProduced:'+name)
                need(z is None or count(z),'research count')
                produced=None if z is None else z>0
                evidence,consumed=consumption(src,name,old)
                subset(row,dict(currentSourceProducedFrames=z,currentSourceNonBornActionRows=f.get('researchConsumed:'+name),
                      consumptionEvidenceR343=evidence,actualSourceConsumptionReceipts=evidence.get('bornExact'),
                      actualSourceNonBornActionReceipts=evidence.get('nonBornExact')),'research receipt')
            subset(row,dict(runtimeReference=ref,produced=produced,consumed=consumed),'runtime '+key)
            same(life['originalReference'],ref or {},'original ref')
            applies=key!='legacyCharts' and name not in ('R11','R14','R18')
            committed=produced if key=='researchCharts' else None
            subset(life,dict(ran='COMMITTED' if committed else 'UNKNOWN',
                produced='NO' if committed is False else 'UNKNOWN',
                consumed='NOT_APPLICABLE' if not applies else 'UNKNOWN' if consumed is None else 'YES' if consumed else 'NO',
                effective='NOT_APPLICABLE' if not applies else 'NOT_CONSUMED' if consumed is False else 'UNKNOWN'),'object layers')
    visible=0;shown=0
    for row in src.get('researchFrames',[]):
        body=row.get('payload_json')
        if not isinstance(body,str):continue
        digest=hashlib.sha256(body.encode()).hexdigest()
        need(digest==row['payload_json_inline_sha256']==row['payload_hash']==row['frame_id'],'frame digest')
        payload=gate.parse(body)
        subset(payload,dict(viewId=row['view_id'],runId=row['run_id']),'frame identity')
        pts=payload['points'];total=payload['displayOriginalPoints'];omitted=payload['displayOmittedPoints']
        need(type(pts) is list and count(total) and count(omitted) and total==len(pts)+omitted,'frame points')
        visible+=len(pts);shown+=1
    return dict(inlineFrames=shown,inlinePoints=visible,metadataRows=len(entries))

def verify_document(read,gate,old=None):
    old=old or sys.modules['report19']
    d=json.loads(read('R30_REPORT.json'),parse_float=old.Raw,object_pairs_hook=gate.nopairs,parse_constant=lambda _:need(False,'constant'))
    full=d['chapters'][-1]['completeSnapshotEvidenceR31']
    f=full['facts'];src=full['sources'];errors=full['sourceErrors'];m=d['snapshotWatermark']
    if 'factsSha256' in m or not errors:
        base={k:v for k,v in m.items() if k not in ('digestScope','factsSha256')}
        need(m['factsSha256']==old.digest((old.wire(f)+'|'+old.wire(base)).encode()),'facts digest')
    rows=by(d['metricResults'],'id')
    check_quality(rows,f,src,errors)
    assessment(d,rows,errors)
    for ch in d['chapters']:
        same(ch['commonMetrics'],{k:f.get(k) for k in COMMON.split()},'common metrics')
        same(ch['metrics'],{k:f.get(k) for k in ch['metrics']},'chapter metrics')
    first=d['chapters'][0]
    same(first['metrics'],{k:f.get(k) for k in FIRST.split()},'first metrics')
    summary={k:f.get(k) for k in 'maxFuturePeriods bestFutureHr qualifiedExperiments futureActs futureHits independentFutureIssues'.split()}
    same(first['summary'],dict(summary,qualified=f.get('qualifiedExperiments'),snapshotWatermark=m),'first summary')
    return charts(d['objectIndex'],src,f,old,gate)

def enforce_reports(base,job,spec,v,gate):
    refs=[v.g.legacy.read_ref(base,job['preservation'][key],job['identity'])['archive'] for key in ('after_export','repeat_export')]
    refs.extend(v.g.load(base/'preservation13.json')['fiveJobs'])
    for ref in refs:
        path=v.g.legacy.read_ref(base,ref,None,json_body=False)
        with zipfile.ZipFile(path) as z:verify_document(z.read,gate)
    return len(refs)

def finite(x):
    return type(x) in (int,float) and math.isfinite(x)

def sha(x):
    return hashlib.sha256(json.dumps(x,ensure_ascii=False,sort_keys=True,separators=(',',':'),allow_nan=False).encode()).hexdigest()

def stage_readback(x,trace):
    """Recompute the controlled input and selected point projections. REV19 binds extracts."""
    facts=x['value']['facts'];typ=facts['type']
    chart=typ in ('TABLE','PANEL','RESEARCH_READ','RESEARCH_ACT')
    previous=None;points=None;action=None
    for st in trace['records']:
        key=st['stage']
        p=st['business'].get('projection20')
        need(type(p) is dict and p.get('stage')==key,'typed projection '+key)
        if key=='source':
            rows=p['rows']
            need(type(rows) is list and len(rows)==facts['sourceCount']>0,'controlled population')
            source=by(rows,'id')
            for name,r in source.items():
                need(nonempty(name) and type(r['payload']) is dict and r['payload'],'controlled row')
            token=sha([x['id'],x['caseKey'],x['objectKey'],x['run'],rows])
        else:
            need(p['inputHash']==token and p['previousHash']==sha(previous),'detached stage')
            if chart and key in ('frame','page','query'):
                points=by(p['points'],'id')
                need(points and nonempty(p['unit']),'empty chart')
                unit=p['unit']
                for ident,r in points.items():
                    keys=r['sources']
                    need(nonempty(ident) and finite(r['value']) and type(keys) is list and keys and
                         len(set(keys))==len(keys) and set(keys)<=set(source),'chart source')
            elif chart and key=='icon':
                need(nonempty(p['resource']) and count(p['visiblePixels']) and p['visiblePixels']>0,'empty icon')
            elif chart and key=='draw':
                marks=by(p['marks'],'id')
                need(points and set(marks)==set(points),'missing marks')
                for name,r in marks.items():
                    same(r['value'],points[name]['value'],'draw value')
                    need(count(r['visiblePixels']) and r['visiblePixels']>0,'invisible point')
            elif chart and key=='unit':
                need(p['unit']==unit,'unit mismatch')
            elif chart and key=='drill':
                target=points[p['point']]
                same(p['sources'],[source[i] for i in target['sources']],'drill sources')
                same(p['value'],target['value'],'drill value')
                need(p['unit']==unit,'drill unit')
            elif chart and key=='action':
                action=p['actionId']
                need(nonempty(action) and p['point'] in points and nonempty(p['proposal']),'proposal')
            elif chart and key in ('consumption','followup'):
                need(p['actionId']==action and nonempty(p['receiptId']),'action receipt')
                if key=='consumption':
                    need(nonempty(p['consumer']),'consumer')
                    receipt=p['receiptId']
                else:
                    need(p['consumptionId']==receipt and p['receiptId']!=receipt and finite(p['observed'])
                         and nonempty(p['unit']),'followup')
            else:
                need(nonempty(p['measure']) and nonempty(p['unit']) and finite(p['observed']) and
                     type(p['artifact']) is dict and p['artifact'] and p['artifactHash']==sha(p['artifact']),'artifact '+key)
        previous=p
    return sha(previous)

def enforce_cases(base,job,spec,v,gate):
    # REV19 already verifies specification coverage, roles, independent extracts and equality.
    # Do not skip synthetic identities here. This same contract applies to a valid positive test.
    n=0
    for x in v.g.lines(base/'observations.jsonl'):
        if x['kind']=='negative' or not x['id'].removeprefix('FINAL/').startswith('OBJECT/'):continue
        trace=v.g.legacy.read_ref(base,x['trace'],job['identity'])
        stage_readback(x,trace)
        n+=1
    return n
