"""REV18. Bind report-layer observations to the normal repeated export after the REV17 gates.
No customer content is stored by this module. A valid projection alone is not business acceptance.
"""
from pathlib import Path
import argparse, hashlib, json, collections, re, sys, zipfile, tempfile, importlib.util, copy

def require(ok,message):
    if not ok:raise ValueError('REPORT18 '+message)
def nopairs(rows):
    v={}
    for k,x in rows:
        require(k not in v,'duplicate field')
        v[k]=x
    return v
def parse(b):return json.loads(b,object_pairs_hook=nopairs,parse_constant=lambda x:require(False,'nonfinite'))
def canonical(x):return json.dumps(x,sort_keys=True,separators=(',',':'),allow_nan=False,ensure_ascii=False).encode()
def sha(b):return hashlib.sha256(b).hexdigest()
def same(a,b):return canonical(a)==canonical(b)
def unique(items,key):
    index={x[key]:x for x in items}
    require(len(index)==len(items),'duplicate '+key)
    return index
def rootkey(x):return x['key'].removeprefix('FINAL/')
def rows(spec):
    return [x for x in spec['cases'] if rootkey(x).startswith(('CHECK/','METRIC/'))]
def registry(v):
    checks=unique(v.g.load(v.g.legacy.PLAN/'audit/report_coverage.json')['checks'],'id')
    metrics={x['key'][7:]:x['requirement'] for w in v.g.catalog() for x in w['cases'] if x['kind']=='metric'}
    require(len(checks)==96 and len(metrics)==44,'contract registry')
    return checks,metrics
def field_projection(names,read,checks,metrics):
    """Read only unmodified report bytes. Always pair with the original archive and installation gate."""
    sem=parse(read('R31_SEMANTIC_RECEIPT.json'))
    source=parse(read('source-manifest.json'))
    raw=read('R30_REPORT.json')
    require(sem['reportSha256']==sha(raw),'reportSha256')
    doc=parse(raw)
    marker=doc['snapshotWatermark']
    require(sem['format']=='R31_REPORT_SEMANTICS_V1' and sem['chapters']==doc['expectedChapters']==doc['exportedChapters']==12
            and sem['metrics']==44 and sem['checkAssessmentR342']['registeredCheckDenominator']==96,'denominator')
    require(sem['jobId']==marker['reportJobId'] and sem['snapshotSha256']==source['snapshotSha256']
            and sem['sourceCommit']==marker['sourceCommit']==source['sourceCommit'],'report job/source')
    chapters=unique(doc['chapters'],'sectionId')
    require(set(chapters)=={'R30_%02d'%n for n in range(1,13)} and all(same(d['snapshotWatermark'],marker) for d in chapters.values()),'chapter scope')
    overview=sem['sourceHealthR341'];body=doc['sourceHealthR341']
    require(all(same(body[t],overview[t]) for t in ('empty','unavailable','ok','health','sourceCount')) and
            len(body['sources'])==body['sourceCount']==sum(body[t] for t in ('ok','empty','unavailable')),'source health counts')
    require(sha(canonical(body))==overview['observationsSha256'],'source observation hash')
    counts=collections.Counter(x['state'] for x in body['sources'])
    require((counts['SOURCE_OK'],counts['SOURCE_EMPTY'])==(body['ok'],body['empty']),'source state totals')
    require(body['health']==('UNKNOWN_SOURCE_UNAVAILABLE' if body['unavailable'] else 'READABLE' if body['sources'] else 'UNKNOWN_NOT_SAMPLED'),'source availability')
    last=chapters['R30_12']
    manifest=last['snapshotWatermark']['sourceManifest']
    src=list(last.get('fieldFollowupR34',{}).get('sources',[]))
    src.extend(t['sourceObservationR341'] for t in last.get('researchTables',[]) if isinstance(t.get('sourceObservationR341'),dict))
    src.extend(manifest.get('catalogSourceFailuresR341',[]))
    faults=manifest.get('runtimeFaultHotColdR335',{}).get('sourceObservationR341')
    if isinstance(faults,dict):src.append(faults)
    allowed='sourceId scope scopeId state sourceQueryStatus reasonCode reason errorRef rowsReturned totalRowsKnown totalRows'.split()
    projected=[{k:x[k] for k in allowed if k in x}for x in src]
    require(same(projected,body['sources'][:len(src)]),'source projection')
    require(len(body['sources'])==len(src)+len(last.get('sourceErrors',[])),'source omissions')
    for i,x in enumerate(body['sources'][len(src):],1):
        require(x['sourceId']=='CAPTURE:'+str(i) and x['state']=='SOURCE_UNAVAILABLE','capture errors')
    pages=sorted(x for x in names if re.fullmatch(r'catalog-[0-9]{4,}\.jsonl',x))
    require(sem['catalogPages']==len(pages)>0,'catalog pages')
    combined=0;contracts={};result={};at={};external=0
    for filename in pages:
        data=read(filename)
        combined^=int(sha((filename+'\0'+sha(data)).encode()),16)
        for num,line in enumerate(data.split(b'\n'),start=1):
            if not line.strip():continue
            x=parse(line)
            kind=x['kind']
            if kind not in ('check_contract','check_result'):continue
            bag=contracts if kind=='check_contract' else result
            check=x['id']
            require(check in checks and check not in bag,'duplicate/foreign check')
            bag[check]=x
            if kind=='check_result':at[check]=[filename,num]
    require(sem['catalogHashXor']=='%064x'%combined,'catalogHashXor')
    require(set(contracts)==set(result)==set(sem['checks'])==set(checks),'catalog coverage')
    assessment=sem['checkAssessmentR342']
    unresolved=assessment['affectedMetricIdsByCheck']
    require(assessment['businessAcceptance']=='INDEPENDENT_METRIC_AND_FIELD_RECEIPTS_REQUIRED','business scope')
    expected=set();facts={}
    common=dict(job=sem['jobId'],snapshot=sem['snapshotSha256'],report=sem['reportSha256'],catalog=sem['catalogHashXor'])
    for k,a in result.items():
        c=contracts[k];reg=checks[k]
        require((c['section'],c['source_path'],c['source_method'])==(reg['name'],reg['measurementSource'],reg['method']),'registered caller '+k)
        require(same({t:a[t] for t in ('completes_contract','domain_outcome','execution_state','health')},sem['checks'][k]),'receipt and page differ '+k)
        require(isinstance(a['health'],str) and a['health'] and a['state']==a['domain_outcome'],'health or state '+k)
        ref=a.get('evidence')
        kind=c['check_kind']
        require(kind in ('REFERENCE','DIAGNOSTIC','ASSERTION'),'check kind')
        complete=a['execution_state']=='EXECUTED' and (
            (kind=='REFERENCE' and a['domain_outcome']=='N/A' and a['health']=='NOT_APPLICABLE')
            or (kind=='ASSERTION' and a['domain_outcome'] in ('PASS','FAIL'))
            or (kind=='DIAGNOSTIC' and bool(a['domain_outcome']) and ref is not None))
        require(a['completes_contract'] is complete,'check completeness '+k)
        if isinstance(ref,str) and 'STARCORE_REPORT_REF_CP12|' in ref:
            match=re.fullmatch(r'\x1eSTARCORE_REPORT_REF_CP12\|(report-text-([0-9a-f]{64})\.txt)\|([0-9a-f]{64})\|(\d+)\x1e',ref)
            require(match and match[2]==match[3],'report text reference '+k)
            data=read(match[1]);external+=1
            require(len(data)==int(match[4]) and sha(data)==match[3],'report text bytes '+k)
        if (a['execution_state']!='EXECUTED' or a['health'] not in ('PASS','OBSERVED','NOT_APPLICABLE')
                or a['domain_outcome']=='OBSERVED_EMPTY'):
            expected.add(k)
            require(k in unresolved and sorted(unresolved[k])==sorted(reg['contractMetrics']),'affected metrics '+k)
        q='CHECK/'+k
        facts[q]=dict(common,origin=q,location=at[k],rawHash=sha(canonical(a)),
            contractHash=sha(canonical(c)),projection=sem['checks'][k],affected=sorted(unresolved.get(k,[])))
    require(set(unresolved)==expected,'affected check set')
    for label,field in [('execution','execution_state'),('evidenceConclusion','domain_outcome')]:
        require(same(assessment[label],dict(collections.Counter(x[field] for x in result.values()))),'check count')
    layer=doc['metricStatusLayersR344']
    reported=unique(doc['metricResults'],'id')
    require(set(reported)==set(metrics)==set(layer['perMetric']) and layer['expectedMetricIds']==layer['observedMetricIds']==44
            and layer['errors']==[],'metric registry')
    for n,m in enumerate(doc['metricResults']):
        k=m['id'];ev=m['r31Evaluation'];sc=m['observationScopeR341']
        require(k==m['metricId']==ev['id'] and m['name']==metrics[k],'metric identity '+k)
        require(sc['sourceCommit']==source['sourceCommit'] and sc['databaseIdentity']==source['r341SqlObservationScope']['databaseIdentity']
                and sc['installation']==source['verifiedInstallationR341'] and sc['sqlWatermark']==sc['snapshotHash']==source['snapshotSha256'],'metric scope '+k)
        projected=dict(denominator=m['denominator'],measurementStatus=m['status'],r31EvaluationStatus=ev['status'])
        require(same(layer['perMetric'][k],projected),'metric readback '+k)
        q='METRIC/'+k
        facts[q]=dict(common,origin=q,location=['R30_REPORT.json',n],rawHash=sha(canonical(m)),projection=projected,
                      measured=dict(value=m['value'],numerator=m['numerator'],sampleCount=m['sampleCount']))
    for label,field in [('measurementStatusCounts','measurementStatus'),('r31EvaluationStatusCounts','r31EvaluationStatus')]:
        require(same(layer[label],dict(collections.Counter(x[field] for x in layer['perMetric'].values()))),'metric counts')
    return facts,dict(contracts=len(contracts),checks=len(result),metrics=len(reported),affected=len(expected),
                      externallyReferencedTexts=external,chapters=len(chapters),pages=len(pages))

def proof(row,facts,archive_hash):
    """Canonical positive projection. The job, snapshot, document and catalog are distinct bindings."""
    payload=facts[rootkey(row)]
    return dict(scope='REPEAT_EXPORT_READBACK',facts=dict(payload,archive=archive_hash))
def shape(row,obs,rev):
    k=rootkey(row)
    require(obs['id']==row['key'] and obs['objectKey']==k,'object key '+k)
    value=obs['value']
    if obs['kind']=='negative':
        rb=value['readback']
        require(value['rejected']==row['key'] and rb['origin']==k and rb.get('unauthorizedWrites')==0
                and type(rb['unauthorizedWrites']) is int and rb.get('invalidAccepted') is False,'negative '+k)
        require(rb['fault'] in ('FOREIGN_JOB','STALE_SNAPSHOT','WRONG_ITEM','MISSING_BODY','WRONG_VALUE','REUSED_RECEIPT','SOURCE_READ_ERROR'),'negative fault')
        return
    f=value['facts']
    require(value['scope']=='REPEAT_EXPORT_READBACK' and f['origin']==k and obs['run']==f['job'],'job or origin '+k)
    for field in ('report','catalog','archive','job','snapshot','rawHash'):
        require(re.fullmatch('[0-9a-f]{64}',f[field]),field)
    loc=f['location'];p=f['projection']
    require(type(loc) is list and len(loc)==2 and type(loc[1]) is int and type(p) is dict,'location')
    if k.startswith('CHECK/'):
        require(re.fullmatch(r'catalog-[0-9]{4,}\.jsonl',loc[0]) and loc[1]>0 and re.fullmatch('[0-9a-f]{64}',f['contractHash'])
             and type(f['affected']) is list and {'execution_state','health','completes_contract','domain_outcome'}<=set(p),'check projection')
    else:
        require(loc[0]=='R30_REPORT.json' and 0<=loc[1]<44 and {'measurementStatus','r31EvaluationStatus','denominator'}<=set(p)
             and {'numerator','value','sampleCount'}<=set(f['measured']),'metric projection')

def enforce_cases(base,job,spec,v):
    """Call after v.cases on the unmodified spec, in index and candidate/published modes."""
    by={x['key']:x for x in rows(spec)}
    obs=v.g.lines(base/'observations.jsonl')
    used={e['trace']['sha256'] for e in obs}
    jobs=set()
    for x in obs:
        if x['id'] not in by:continue
        row=by[x['id']]
        shape(row,x,v)
        if x['kind']!='negative':
            f=x['value']['facts']
            jobs.add((f['archive'],f['job'],f['report'],f['catalog'],f['snapshot']))
        link=v.g.legacy.read_ref(base,x['trace'],job['identity'])
        require(all(same(link[k],x[k]) for k in ('id','kind','entry','objectKey','run')) and
                link['valueHash']==sha(canonical(x['value'])),'trace binding '+x['id'])
        native=link['native']
        require(native['sha256'] not in used,'native reused')
        v.g.legacy.read_ref(base,native,None,json_body=False)
        used.add(native['sha256'])
    require(len(jobs)==int(bool(by)),'mixed exports')
    return len(by)

def bind_repeat(base,spec,v,expected,digest):
    by={x['key']:x for x in rows(spec)}
    for x in v.g.lines(base/'observations.jsonl'):
        if x['id'] in by and x['kind']!='negative':
            require(same(x['value'],proof(by[x['id']],expected,digest)),'mismatch to repeat export '+x['id'])
def enforce_reports(base,job,spec,v):
    """Call only after the original preservation gate, on the same inputs."""
    legacy=v.g.legacy
    refs=[legacy.read_ref(base,job['preservation'][k],job['identity'])['archive'] for k in ('after_export','repeat_export')]
    refs.extend(v.g.load(base/'preservation13.json')['fiveJobs'])
    checks,metrics=registry(v)
    expected=None
    for i,ref in enumerate(refs):
        with zipfile.ZipFile(base/ref['path']) as z:
            require(len(z.namelist())==len(set(z.namelist())),'duplicate member')
            result,_=field_projection(z.namelist(),z.read,checks,metrics)
            require(all(x['projection']['execution_state']=='EXECUTED' and x['projection']['completes_contract'] is True
                        for k,x in result.items() if k.startswith('CHECK/')),'incomplete positive export')
            if i==1:expected=result
    bind_repeat(base,spec,v,expected,refs[1]['sha256'])
    return len(refs)

def load_plan(plan):
    old=sys.argv[:];sys.argv=['wave17.py']
    try:
        spec=importlib.util.spec_from_file_location('report18_wave17',plan.resolve()/'audit/wave17.py')
        v=importlib.util.module_from_spec(spec);sys.modules[spec.name]=v;spec.loader.exec_module(v)
        return v
    finally:sys.argv=old

def test_gate(v,facts):
    import selftest16 as sample
    import sys
    sys.path.insert(0,str(v.ROOT/'audit'))
    groups=collections.Counter()
    refused=0
    with tempfile.TemporaryDirectory() as d:
        for spec in v.g.catalog():
            by={x['key']:x for x in rows(spec)}
            require(all(row.get('origin',key)==rootkey(row) for key,row in by.items()),'wrong origin')
            groups.update(('final' if k.startswith('FINAL/') else 'primary')+rootkey(r).split('/')[0] for k,r in by.items())
            b=Path(d)/spec['wave'];b.mkdir()
            ident=dict(wave=spec['wave'],source='1'*40)
            events=list(sample.fixture_events(spec,ident))
            _,extra=v.final_objects(spec)
            table=v.objects.registry();table.update(extra)
            try:
                for j,x in enumerate(events):
                    if x['id']=='XR04' and x['kind']!='negative':
                        sample.attach(b,x);continue
                    if x['id'] in table:
                        sample.object_fixture(b,x)
                        if x['kind']!='negative':continue
                    x['trace']=sample.f.write(b,'original-'+str(j),v.g.canon(['synthetic',j]))
            finally:
                for k in extra:del table[k]
            (b/'observations.jsonl').write_bytes(b'\n'.join(v.g.canon(x) for x in events))
            v.g.build_index(b)
            job=dict(identity=ident,cards=v.g.load(b/'cards.json'))
            v.cases(b,job,spec)
            sample.reject(enforce_cases,b,job,spec,v)
            for n,x in enumerate(events):
                if x['id'] in by:
                    row=by[x['id']]
                    sample.reject(shape,row,x,v)
                    refused+=1
                    z=copy.deepcopy(x);z['objectKey']=rootkey(row)
                    if z['kind']=='negative':
                        z['value']['readback']=dict(origin=rootkey(row),unauthorizedWrites=0,invalidAccepted=False,fault='FOREIGN_JOB')
                    else:
                        z['value']=proof(row,facts,'a'*64)
                        z['run']=z['value']['facts']['job']
                    shape(row,z,v)
                    link={k:z[k] for k in ('identity','id','kind','entry','objectKey','run')}
                    link.update(native=z['trace'],valueHash=sha(canonical(z['value'])))
                    z['trace']=sample.f.write(b,'bound-'+str(n),v.g.canon(link))
                    events[n]=copy.deepcopy(z)
                    z['objectKey']='METRIC/invalid'
                    sample.reject(shape,row,z,v)
            (b/'observations.jsonl').write_bytes(b'\n'.join(v.g.canon(x) for x in events))
            # Only the disposable fixture below is re-indexed. Never edit a production evidence lock.
            for fixture in ('cases.jsonl','cards.json'):(b/fixture).unlink()
            v.g.build_index(b)
            job=dict(identity=ident,cards=v.g.load(b/'cards.json'))
            v.cases(b,job,spec)
            require(enforce_cases(b,job,spec,v)==len(by),'typed count')
            bind_repeat(b,spec,v,facts,'a'*64)
            sample.reject(bind_repeat,b,spec,v,facts,'b'*64)
    require(refused==825 and groups==dict(primaryCHECK=96,primaryMETRIC=44,finalCHECK=93,finalMETRIC=42),'coverage')
    return dict(weakGenericAcceptedByOldBatches=10,typedBatches=10,wrongRepeatRejected=10,keys=dict(groups),genericRolesRejected=refused,
                mismatchedOriginRolesRejected=refused,positiveShapeOnly=refused)

def main():
    p=argparse.ArgumentParser()
    for k in ['field','source','candidate','plan']:p.add_argument('--'+k,type=Path,required=True)
    a=p.parse_args()
    v=load_plan(a.plan)
    folder=Path('app/src/main/java/com/ethk3/novaonepro')
    checked=[]
    for name in ('ReportSemanticVerifierR31.java','ReportCatalogCP4.java','strategyv2/CheckMetricCrosswalkR31.java'):
        p=folder/name
        require((a.source/p).read_bytes()==(a.candidate/p).read_bytes(),'review changed contract '+name)
        checked.append(name)
    read=lambda n:(a.field/n).read_bytes()
    names=[f.name for f in a.field.iterdir()]
    checks,metrics=registry(v)
    facts,counts=field_projection(names,read,checks,metrics)
    sem=parse(read('R31_SEMANTIC_RECEIPT.json'))
    v.g.legacy.verify_catalog(sem)
    # Old catalog verifier accepts these receipt-side substitutions. The source pages have not changed.
    attacks=[]
    for label in ('denominator','hash','affected','health','catalog','business','sourceObservations'):
        q=copy.deepcopy(sem)
        assess=q['checkAssessmentR342']
        if label=='denominator':assess['registeredCheckDenominator']=0
        elif label=='hash':q['reportSha256']='f'*64
        elif label=='catalog':q['catalogHashXor']='0'*64
        elif label=='affected':assess['affectedMetricIdsByCheck']={}
        elif label=='sourceObservations':q['sourceHealthR341']['observationsSha256']='e'*64
        elif label=='business':assess['businessAcceptance']='PASS'
        else:q['checks']['RSEC-001']['health']='PASS'
        v.g.legacy.verify_catalog(q)
        def changed(n):return canonical(q) if n=='R31_SEMANTIC_RECEIPT.json' else read(n)
        try:field_projection(names,changed,checks,metrics)
        except ValueError:attacks.append(label)
        else:raise ValueError('substitution accepted')
    require(len(attacks)==7,'substitution control')
    print(json.dumps(dict(scope='HOST_REPORT_AUDIT_NOT_BUSINESS_ACCEPTANCE',unchangedSources=checked,
        field=counts,oldCatalogAcceptedNewProjectionRejected=attacks,regression=test_gate(v,facts)),indent=2,sort_keys=True))
if __name__=='__main__':main()
