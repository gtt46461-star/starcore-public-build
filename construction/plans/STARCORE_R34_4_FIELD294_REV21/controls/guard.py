"""R31/R33 same-document reconciliation after REV20. No issuing authority."""
import json,math,sys,zipfile
DATA=('qualification certificates','evolution confirmation syntheticControl','writerWindows timeline r31WriterProtocolObservation',
      'taskLiveness tasks runtimeDiagnosticLinks r31RuntimeFaults r31TaskObservations r31TelemetryCounters r31ProcessTelemetry',
      'qualificationConflicts pit','checkpoints neuralTraining calibration modelCalls runtimeCaches',
      'capabilities atoms molecules matrices','certificates decisions revocations','abi legacy','ablation birthRejects',
      'storage exports','snapshotSources runtimeCaches')
TABLES={'qualification':('r27_eprocess',None),'certificates':('r27_certificate',None),
        'evolution':('r27_generation','generations'),'confirmation':('r30_frozen_confirm','confirmationPackets'),
        'ablation':('r27_ablation','ablationRows')}
def need(ok,reason):
    if not ok:raise ValueError('READBACK21 '+reason)
def eq(x,y,reason):
    def freeze(obj):return json.dumps(obj,ensure_ascii=False,sort_keys=True,separators=(',',':'),allow_nan=False)
    need(freeze(x)==freeze(y),reason)
def unique(rows,k):
    out={row[k]:row for row in rows}
    need(len(out)==len(rows),'duplicate '+k)
    return out
def count(n):
    return type(n) is int and 0<=n<2**63
def mirrors(chapters,src):
    need(len(chapters)==12,'chapters')
    for c,keys in zip(chapters,DATA):
        eq(c['data'],{k:src.get(k) for k in keys.split()},'chapter data '+c['sectionId'])
def check_rows(src,f,wm,old):
    meta=unique(src['rowsetIndexes'],'key')
    full={}
    for k,(table,metric) in TABLES.items():
        rows=src.get(k,[]);w=wm['tables'].get(table,{})
        if k not in meta:
            need(not w.get('available') and not rows,'rowset absent '+k)
            continue
        m=meta[k];n=m['total']
        need(m['sourceTable']==table and n==w.get('rows') and count(n) and count(m['shown']) and
             count(m['omitted']) and m['shown']==len(rows) and n==len(rows)+m['omitted'],'rowset '+k)
        full[k]=len(rows)==n and m['inlineByteBudgetExceeded'] is False
        need(m['displayIsFullDenominator'] is full[k],'bounded '+k)
        if metric: eq(f[metric],n,'unfiltered total '+k)
        for r in rows:
            need(r['sourceTable']==table,'source table')
            for name,v in r.items():
                if name.endswith('_json') and isinstance(v,str):
                    need(r[name+'_inline_sha256']==old.digest(v.encode()),'inline '+name)
    for table,k in [('r26_evolution','evolutionAttempts'),('r27_policy','policyObjects'),('r29_qual_receipt','qualificationReceipts')]:
        w=wm['tables'].get(table,{})
        if w.get('available'):eq(f[k],w['rows'],'count '+k)
    if full.get('confirmation'):
        eq(f['confirmedPackets'],sum(r['state']=='DONE' and r['verified']==1 for r in src['confirmation']),'confirmed')
    if full.get('evolution'):
        eq(f['birthRejections'],sum(r['rejected'] for r in src['evolution']),'rejected births')
    if full.get('qualification'):support(src['qualification'],f)
    if full.get('certificates') and f.get('activeCertificates') is not None:
        # No complete status join in this projection. Reject impossible upper bounds only.
        need(f['activeCertificates']<=sum(r['status']=='ACTIVE' and r['gate_version']=='R27_GATE_V1' for r in src['certificates']),'certificate scope')
    return sorted(k for k in full if full[k])
def support(rows,f):
    # Not every positive-index row is active. These are necessary bounds, not membership proof.
    unique(rows,'policy_hash')
    eligible=[r for r in rows if type(r['global_index']) is int and r['global_index']>0]
    for r in eligible:
        need(all(count(r[k]) for k in ('n','acts','hits')) and r['hits']<=r['acts']<=r['n'],'qualification counts')
    maximum=f.get('maxFuturePeriods')
    if maximum is not None:
        need(count(maximum) and maximum in {0,*[r['n'] for r in eligible]},'max period support')
        eligible=[r for r in eligible if r['n']<=maximum]
    qualified=f.get('qualifiedExperiments')
    if qualified is not None:
        need(count(qualified) and qualified<=sum(r['state']=='EVIDENCE_ABOVE_RANDOM' for r in eligible),'qualified scope')
    rate=f.get('bestFutureHr')
    rates=[r['hits']/r['acts'] for r in eligible if r['acts']]
    if rate is not None:
        need(not isinstance(rate,bool) and isinstance(rate,(int,float)) and 0<=rate<=1 and
             any(math.isclose(rate,p,rel_tol=0,abs_tol=1e-12) for p in rates),'best rate support')
    if f.get('receiptStateMismatches')==0 and f.get('futurePeriods') is not None:
        need((maximum or 0)<=f['futurePeriods']<=sum(r['n'] for r in eligible),'eligible periods')
def capabilities(src,f,wm,index,old):
    captured=src['capabilityRuntimeEvidenceR33']
    eq(index['runtimeEvidenceR33'],captured,'runtime copy')
    identity={k:wm.get(k) for k in ['schemaVersion','sourceCommit','reportJobId','factsReadAt','latestIssue']}
    identity['snapshotSha256']=(wm.get('sourceManifest') or {}).get('snapshotSha256')
    eq(captured['sourceSnapshot'],dict(identity,identitySha256=old.h(identity),reference='R30_REPORT.json#/snapshotWatermark',
       scope='IDENTITY_PROJECTION_FULL_WATERMARK_RETAINED_AT_REFERENCE'),'capture identity')
    runtime=unique(captured['objects'],'id')
    original=unique(src['capabilities'],'id')
    listed=unique(index['capabilities']['objects'],'id')
    matrices=unique(index['matrices']['objects'],'id')
    labels={s+'%02d'%i for s,lo,hi in [('F',1,24),('E',1,16),('I',0,20)] for i in range(lo,hi+1)}
    need(set(runtime)==labels and set(original)==set(listed)==labels|{'ATOMNET'}|{'MATRIX:'+k for k in matrices},'capability catalog')
    for k,row in listed.items():
        o=original[k];life=row['lifecycleR31'];st=row['capabilityStagesR344']
        eq({n:row[n] for n in o},o,'capability definition '+k)
        eq(st,life['capabilityStagesR344'],'stages mirror')
        eq(life['sourceSnapshot'],captured['sourceSnapshot'],'lifecycle watermark')
        training=counts=None
        inputs=born=used=None
        ev=row['runtimeEvidenceR33']
        if k in labels:
            eq(ev,runtime[k],'runtime evidence '+k)
            counts=ev['counters']
            need(old.h(counts)==ev['counterReceiptSha256'] and all(x is None or count(x) for x in counts.values()),'counter digest')
            need(ev['artifactBytesVerified'] is None and ev['numericalEffectValidated'] is None,'counter authority')
            if k.startswith('F'):
                for field in ('progressedCandidateRows','developmentScoredRows','checkpointReferenceRows','blockedCandidateRows','readyCandidateRows'):
                    a,b=counts[field],counts['candidateRows']
                    if a is not None and b is not None:need(a<=b,'family denominator')
                if all(counts[z] is not None for z in ('candidateRows','readyCandidateRows','blockedCandidateRows')):
                    need(counts['readyCandidateRows']+counts['blockedCandidateRows']<=counts['candidateRows'],'family states')
            if k.startswith('E'):
                a,b=counts['proposalWithChildRows'],counts['proposalRows']
                if a is not None and b is not None:need(a<=b,'child denominator')
            if k=='F23':
                reg=f['teacherRegistryState'];at=f['teacherRegistryLastProgress']
                eq([o['runtimeRegistrationState'],o['runtimeRegistrationLastProgress']],[reg,at],'teacher registration')
                eq([st['runtimeRegistrationState'],st['runtimeRegistrationLastProgress']],[reg,at],'teacher stages')
                if reg=='TRAINED' and count(at) and at>0:training=True
        elif k=='ATOMNET':
            payload=((src.get('neuralTraining') or {}).get('payload') or {})
            counts={n:f.get(n) for n in ('atomnetPublishedModels','atomnetConsumedPublishedModels','atomnetConsumedModels')}
            counts.update({n:payload.get(n) for n in ('materializedSamples','trainingSamplesProcessed','onlineSamples','publicationReady','consumable')})
            eq(ev['counters'],counts,'AtomNet counters')
            for n in ('trainingSamplesProcessed','atomnetPublishedModels','atomnetConsumedPublishedModels'):
                need(counts[n] is None or count(counts[n]),'AtomNet count')
            training,born,used=[None if counts[n] is None else counts[n]>0 for n in ('trainingSamplesProcessed','atomnetPublishedModels','atomnetConsumedPublishedModels')]
        else:
            base=matrices[k[7:]];counts={}
            inputs,born,used=[base[n] for n in ('inputAvailable','produced','consumed')]
            ref=ev['canonicalReference']
            need(ev['canonicalObjectReference']==ref['reference']=='R30_REPORT.json#/objectIndex/matrices/objects[objectId='+k[7:]+']'
                 and ref['sha256']==old.h(base) and ev['retainedCount']==base['retainedCount'],'matrix alias')
        eq([row[n] for n in ('callable','inputAvailable','produced','consumed','effective')],[o['executable'],inputs,born,used,None],'capability use '+k)
        expectation=dict(defined=True,callable=o['executable'],inputReady=inputs,trained=training,artifact=None,
            consumed=used,effectiveness=None,trainingEvidence=counts,attribution=ev.get('attribution'),counterReceiptSha256=ev.get('counterReceiptSha256'))
        eq({n:st[n] for n in expectation},expectation,'training evidence '+k)
        eq([life[n] for n in ('deployment','inputAvailable','ran','produced','consumed','effective')],
           [o['executable'],inputs,'UNKNOWN','UNKNOWN','UNKNOWN' if used is None else 'YES' if used else 'NO',
             'NOT_CONSUMED' if used is False else 'UNKNOWN'],'lifecycle '+k)
    return len(listed)
def verify_document(read,gate):
    old=sys.modules['report19']
    d=json.loads(read('R30_REPORT.json'),parse_float=old.Raw,object_pairs_hook=gate.nopairs,parse_constant=lambda _:need(False,'constant'))
    complete=d['chapters'][-1]['completeSnapshotEvidenceR31'];f=complete['facts'];src=complete['sources'];wm=d['snapshotWatermark']
    mirrors(d['chapters'],src)
    summary={'chapterFields':sum(len(y.split()) for y in DATA),'verifiedQualification':False}
    if complete['sourceErrors']:
        need(all(r['status']!='PASS' for r in d['metricResults'] if r['id'].startswith('Q')),'failed capture')
        summary['state']='CAPTURE_INCOMPLETE_NO_PROMOTION'
        return summary
    summary['fullTables']=check_rows(src,f,wm,old)
    summary['capabilities']=capabilities(src,f,wm,d['objectIndex'],old)
    return summary
def enforce_reports(base,job,spec,v,gate):
    refs=[v.g.legacy.read_ref(base,job['preservation'][key],job['identity'])['archive'] for key in ('after_export','repeat_export')]
    refs.extend(v.g.load(base/'preservation13.json')['fiveJobs'])
    for ref in refs:
        path=v.g.legacy.read_ref(base,ref,None,json_body=False)
        with zipfile.ZipFile(path) as z:verify_document(z.read,gate)
    return len(refs)
