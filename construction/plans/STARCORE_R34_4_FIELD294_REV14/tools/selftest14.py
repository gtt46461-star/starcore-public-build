"""Offline attacks on acceptance bookkeeping. All positive inputs here are synthetic."""
from pathlib import Path
import copy,sys,tempfile,json,zipfile,io
sys.dont_write_bytecode=True
import wave14 as g
import test_batch_receipt as f
from catalog14 import ensure,catalog
def reject(fn,*a):
    try:fn(*a)
    except (ValueError,KeyError,FileNotFoundError,TypeError):return
    raise RuntimeError('invalid evidence accepted: '+fn.__name__)
def legacy_gaps(root):
    one=f.generate(root,'W01')
    job=g.load(one); b=one.parent
    first,second=job['cards'][:2]
    x=g.load(b/first['producer']['path'])
    y=g.load(b/second['producer']['path'])
    y['raw']=x['raw']
    second['producer']=f.write(b,'A02-producer.json',g.canon(y))
    one.write_bytes(g.canon(job))
    status=g.legacy.check(one)
    ensure(status['androidApkVerification']=='NOT_RUN','should be synthetic only')
    two=f.generate(root,'W02',one)
    middle=g.load(two);middle['previous']['receiptSha256']='0'*64
    two.write_bytes(g.canon(middle))
    f.IDS['W03']=['A07','A08','A09','A10']
    three=f.generate(root,'W03',two)
    ensure(g.legacy.check(three,two)['deliveryState']=='PUBLISHED_READBACK','one hop reproduction')
    reject(g.legacy.check,two,one)
    return dict(legacyCrossCardReuse='NOT_CHECKED',legacyMissingSpecials='NOT_CHECKED',legacyW03plusW02='ACCEPTED',W02plusW01='REJECTED',sdk=status['androidApkVerification'])
def suite_fixture(base,job):
    def item(name,body):return f.write(base,name,g.canon(body))
    def event(k,**kw):return item(k+'.json',dict(identity=job['identity'],operation=k,result='PASS',original=item(k+'.raw',['synthetic',k]),**kw))
    extra=dict(fullRequired=True,scopeReason='controlled synthetic',fiveJobs=[])
    for name,blob in [('oldExternal','before_export'),('savedB','repeat_export'),('sharedB','repeat_export')]:
        extra[name]=f.write(base,name+'.zip',(base/(blob+'.zip')).read_bytes())
    h=g.sha(b'W01repeat_export')
    extra.update(cancel=event('cancel',jobId='a'*64),restartB=event('restartB',jobId=h),independentUid=event('independentUid',jobId=h,sender=1,reader=2),fullSuite=event('fullSuite'))
    for i in range(5):
        payload=f.make_report(job['identity'],'job'+str(i))
        buf=io.BytesIO()
        with zipfile.ZipFile(io.BytesIO(payload)) as z,zipfile.ZipFile(buf,'w') as dest:
            rows=[g.obj(x) for x in z.read('ARCHIVE_MANIFEST.jsonl').splitlines()]
            for row in rows:
                if row['kind']!='member':continue
                v=z.read(row['name'])
                if row['name']=='R31_SEMANTIC_RECEIPT.json':
                    body=g.obj(v);body['rawPayloadCoverageR341']['snapshotCapturedAt']=400+i
                    v=g.canon(body);row.update(raw_sha256=g.sha(v),raw_bytes=len(v))
                dest.writestr(row['name'],v)
            dest.writestr('ARCHIVE_MANIFEST.jsonl',b'\n'.join(map(g.canon,rows)))
        extra['fiveJobs'].append(f.write(base,'j%d.zip'%i,buf.getvalue()))
    item('preservation13.json',extra)
    g.verify_reports(base,job,{'wave':'W01'})
    extra['fiveJobs'][4]=extra['fiveJobs'][0]
    item('preservation13.json',extra)
    reject(g.verify_reports,base,job,{'wave':'W01'})
def fixture_events(spec,ident):
    for case in spec['cases']:
        for k,r in g.RESULT.items():
            e=dict(identity=ident,owner=case['owner'],id=case['key'],kind=k,run='suite',objectKey=case['key'],entry='test.'+k,outcome=r,value={'scope':'fixture','facts':{'observed':case['key'],'n':0}})
            if case['key']=='XR04':e['value']={'scope':'ENGINEERING_ONLY','facts':sample()}
            if k=='negative':e.update(reason='wrong target',value={'rejected':case['key'],'reason':'wrong target','readback':{'count':0},'noUnauthorizedEffect':True})
            if 'caseKey' in case:e['caseKey']=case['caseKey']
            yield e
def sample():
    example=dict(game='toy',role='ENGINEERING_ONLY',runId='suite',
        draw=dict(issue='001',drawHash='h1',settlement='s1',priorFreeze='f1',committedAt=10),
        training=dict(issue='001',drawHash='h1',settlement='s1',input='i1',versionBefore='v1',versionAfter='v2',steps=1,committedAt=11),
        child=dict(parent='v2',child='c1',lineage='l',program='pg',experiment='exp',frozenModel='model',registeredAt=12),
        independent=dict(experiment='exp',frozenModel='model',calendar='cal',n=300,closedAt=20,onlyPreRegistered=True,hasDevelopmentRows=False),
        proof=dict(experiment='exp',frozenModel='model',cert='cert',validAt=21,expiresAt=28),
        decision=dict(issue='401',cert='cert',frozenModel='model',decisionId='d',freeze='f2',userEnabled=True,gateAllowed=True,selectedAt=22,
            frozenAt=23,deadline=24,position=1,numbers=[1,2,3],realCommits=1),
        settlement=dict(issue='401',decisionId='d',freeze='f2',position=1,numbers=[1,2,3],settlement='s2',drawHash='h2',openedAt=25,settledAt=26,actual=7,hit=False,settledCount=1),
        consumption=dict(settlement='s2',delivery='delivery',input='i2',consumedAt=27,appliedCount=1))
    for k,v in example.items():
        if type(v)==dict:v.update(game='toy',runId='suite',receipt=g.sha(k.encode()))
    return example
def run():
    result={'scope':'SYNTHETIC_INDEX_AND_REGRESSION_ONLY'}
    total=removed=corrupt=0
    with tempfile.TemporaryDirectory() as t:
        d=Path(t)
        result['legacy']=legacy_gaps(d)
        base=d/'W01';job=g.load(base/'receipt.json')
        suite_fixture(base,job)
        before=copy.deepcopy(job)
        before.pop('publishedReadback');before['deliveryState']='CANDIDATE_ONLY'
        g.phase_match(before,job)
        bad=copy.deepcopy(job);bad['identity']['source']='f'*40
        reject(g.phase_match,before,bad)
        reject(g.phase_match,before,before)
        target=g.binding(dict(planCommit='1'*40,planSha256='2'*64,contractSha256='3'*64),'W01',None)
        buf=io.BytesIO();tree='a'*40
        with zipfile.ZipFile(buf,'w') as z:
            auth=dict(source_commit=job['identity']['source'],source_tree=tree,source_dirty=False)
            for m in ['r31','r334']:
                if m=='r334':auth['repairWaveR344']=target
                z.writestr('assets/diagnostics/build-identity-'+m+'.json',g.canon(auth))
        job['apk']=f.write(base,'mock-identity.zip',buf.getvalue())
        g.embedded(base,job,tree,target)
        reject(g.embedded,base,job,'b'*40,target)
        reject(g.embedded,base,job,tree,{**target,'repairWave':'W02'})
        rec={'A01':dict(implementation=['app/src/main/F.java'],tests=['tools/test.py'],methods=['test'],command='synthetic',before='bad',after='good')}
        files={'app/src/main/F.java','tools/test.py','release/release_identity.properties'}
        g.check_files(files,'W01',rec,['A01'],files)
        reject(g.check_files,{'release/release_identity.properties'},'W01',rec,['A01'],files)
        for s in catalog():
            b=d/('index'+s['wave']);b.mkdir()
            ident={**job['identity'],'wave':s['wave']}
            observed=list(fixture_events(s,ident))
            for j,x in enumerate(observed):
                x['trace']=f.write(b,'original-'+str(j),g.canon(['synthetic original',x['id'],x['kind'],x['value']]))
            (b/'observations.jsonl').write_bytes(b'\n'.join(map(g.canon,observed)))
            rows=g.build_index(b)
            current=dict(identity=ident,cards=g.load(b/'cards.json'))
            g.cases(b,current,s)
            total+=len(rows)
            for x in s['cases']:
                reject(g.exact,s['cases'],[y for y in rows if y['id']!=x['key']])
                removed+=1
            reject(g.exact,s['cases'],rows+rows[:1])
            reject(g.exact,s['cases'],rows[1:])
            for key,val in [('owner','A00'),('identity',{}),('valueHash','0'*64),('raw',rows[0]['raw']),('entry',rows[0]['entry']),('outcome','REJECTED')]:
                broken=[rows[0],{**rows[1],key:val},*rows[2:]]
                (b/'cases.jsonl').write_bytes(b'\n'.join(map(g.canon,broken)))
                reject(g.cases,b,current,s);corrupt+=1
            # Change an actual consumer value, then regenerate every fragment and digest.
            q=d/('bad'+s['wave']);q.mkdir()
            observed[1]['value']['facts']['n']=7
            for j,x in enumerate(observed):
                x['trace']=f.write(q,'original-'+str(j),g.canon(['synthetic original',x['id'],x['kind'],x['value']]))
            (q/'observations.jsonl').write_bytes(b'\n'.join(map(g.canon,observed)))
            g.build_index(q)
            reject(g.cases,q,dict(identity=ident,cards=g.load(q/'cards.json')),s)
            t2=d/('reuse'+s['wave']);t2.mkdir()
            observed[1]['value']['facts']['n']=0
            for j,x in enumerate(observed):
                x['trace']=f.write(t2,'original-'+str(j),g.canon(['synthetic',j if j!=3 else 0]))
            (t2/'observations.jsonl').write_bytes(b'\n'.join(map(g.canon,observed)))
            g.build_index(t2)
            reject(g.cases,t2,dict(identity=ident,cards=g.load(t2/'cards.json')),s)
        result.update(observations=total,eachCaseOmissionRejected=removed,changedIndexRejected=corrupt,
                      rehashedConsumerMismatchRejected=10,nativeReuseRejected=10,duplicateAndMissingRoleRejected=20,versionOnlyRejected=True,
                      wrongEmbeddedTreeOrWaveRejected=True,changedPublicationOrCandidateAsFinalRejected=True,duplicateFiveJobRejected=True)
    from integration14 import verify
    verify(sample())
    attacks=[('draw','runId','other'),('training','drawHash','other'),('training','steps',0),('training','versionAfter','v1'),
       ('child','parent','other'),('independent','hasDevelopmentRows',True),('proof','experiment','other'),('proof','validAt',23),
       ('proof','expiresAt',23),('decision','userEnabled',False),('decision','gateAllowed',False),('decision','realCommits',2),
       ('decision','frozenAt',24),('settlement','actual',1),('settlement','settledCount',2),('settlement','numbers',[1,2,3,4]),
       ('settlement','freeze','wrong'),('consumption','settlement','s1'),('consumption','appliedCount',2)]
    for section,k,v in attacks:
        x=sample();x[section][k]=v
        reject(verify,x)
    for bad in ['PASS',True,{"scope":"actual","facts":{"ok":True}},{"facts":{"n":0}}]:
        reject(g.projection,dict(kind='producer',id='A01'),bad)
    reject(g.projection,dict(kind='negative',id='A01',reason='r'),dict(rejected='x'))
    # A single re-labeled scalar for all cases passes the previous generic comparator.
    import wave13
    with tempfile.TemporaryDirectory() as t:
        base=Path(t);s=wave13.specs('W01')
        ident={**ident,'wave':'W01'};obs=list(fixture_events(s,ident))
        for j,x in enumerate(obs):
            x['value']='PASS'
            x['trace']=f.write(base,'scalar-'+str(j),g.canon(['synthetic',j]))
        (base/'observations.jsonl').write_bytes(b'\n'.join(map(g.canon,obs)))
        wave13.build_index(base)
        job=dict(identity=ident,cards=g.load(base/'cards.json'))
        wave13.cases(base,job,s)
        reject(g.cases,base,job,s)
    result.update(typedProjectionRejections=5,oldScalarComparator='ACCEPTED',newScalarComparator='REJECTED',integrationAttacksRejected=len(attacks))
    return result
if __name__=='__main__':print(json.dumps(run(),indent=2))
