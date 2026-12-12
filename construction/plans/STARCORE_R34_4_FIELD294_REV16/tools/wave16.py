#!/usr/bin/env python3
"""Prepare work or validate local W evidence. Never edits the Android tree, signs or publishes."""
import sys,json,hashlib,argparse,subprocess,re,zipfile
from pathlib import Path
sys.dont_write_bytecode=True
from catalog16 import catalog,rev,data,ensure,R
sys.path.insert(0,str(rev(10)/'tools'))
import check_batch_receipt as legacy
load=legacy.read_json
digest=legacy.digest
BASE=legacy.BASELINE
def canon(x):
    return json.dumps(x,allow_nan=False,ensure_ascii=False,sort_keys=True,separators=(',',':')).encode()
def sha(b):return hashlib.sha256(b).hexdigest()
def obj(b):return json.loads(b,object_pairs_hook=legacy.no_duplicates)
def git(repo,*a):return subprocess.check_output(['git','-C',str(repo),*a])
def lines(p):return [obj(b) for b in p.read_bytes().splitlines() if b.strip()]
def previous(w):return 'W%02d'%(int(w[1:])-1)
def specs(w):return next(x for x in catalog() if x['wave']==w)
def folder(root,w):
    p=(root/w).resolve(strict=True)
    ensure(p.parent==root.resolve() and p.name==w and p.is_dir(),'wrong wave folder')
    return p
def frozen(path,b):
    if path.exists():ensure(path.read_bytes()==b,'different content already exists '+str(path))
    else:
        with path.open('xb') as f:f.write(b)
def ref(p,base):
    return {'path':p.relative_to(base).as_posix(),'sha256':digest(p)}
def work(w,src):
    s=specs(w)
    s['status']='WORKLIST_ONLY'
    s['base']=BASE
    s['anchors']=[]
    cards=[c for c in data('repair_cards',10) if c['wave']==w]
    s['actions']={c['id']:c['modifications'] for c in cards}
    if src:s['observedHead']=git(src,'rev-parse','HEAD').decode().strip()
    def add(key,a,revision=BASE):
        row={'key':key,'source':revision,**a}
        if src and revision==BASE:
            p=src/a['path']
            if p.is_file():
                b=p.read_bytes()
                row['currentBlob']=hashlib.sha1(f'blob {len(b)}\0'.encode()+b).hexdigest()
            row['state']='UNCHANGED' if row.get('currentBlob')==a['blob'] else 'REMAP_REQUIRED'
        elif revision!=BASE:row['state']='SIGNING_TREE_SEPARATE'
        s['anchors'].append(row)
    for c in cards:
        for a in c['anchors']:add(c['id'],a)
    for n in range(10,17):
        for x in data('findings'+str(n),n):
            if x['wave']!=w:continue
            if n==10:add(x['id'],x['source'],x['source']['revision'])
            else:
                for a in x['anchors']:add(x['id'],a)
    return s

# Observations come from application/test adapters. No default or generated success fields.
CORE=('identity','id','kind','owner','run','objectKey','entry','outcome','value')
RESULT=dict(producer='ACCEPTED',consumer='READ_BACK',negative='REJECTED')
def build_index(base):
    rows=[]; cards={}
    for b in (base/'observations.jsonl').read_bytes().split(b'\n'):
        if not b.strip():continue
        x=obj(b)
        for k in CORE:ensure(k in x,'missing '+k)
        ensure('raw' not in x and 'valueHash' not in x,'only native observations accepted')
        h=sha(b)
        p=base/'fragments'/h
        p.parent.mkdir(exist_ok=True)
        frozen(p,b)
        y={k:x[k] for k in CORE if k!='value'}
        for k in ('reason','caseKey'):
            if k in x:y[k]=x[k]
        y.update(raw=ref(p,base),valueHash=sha(canon(x['value'])))
        rows.append(y)
        if re.fullmatch('A[0-9]{2}',x['id']):
            card=cards.setdefault(x['id'],{'id':x['id']})
            ensure(x['kind'] in RESULT and x['kind'] not in card,'duplicate or invalid card role')
            q=base/'fragments'/(h+'.json')
            frozen(q,canon(y));card[x['kind']]=ref(q,base)
    frozen(base/'cases.jsonl',b''.join(canon(i)+b'\n' for i in rows))
    frozen(base/'cards.json',canon(list(cards.values())))
    return rows

def exact(expected,rows):
    need={(x['key'],k) for x in expected for k in RESULT}
    got={(x['id'],x['kind']) for x in rows}
    ensure(need==got and len(got)==len(rows),'missing, duplicate or unexpected case '+str(sorted(need^got)[:4]))
def projection(row,value):
    key=row["id"]
    ensure(type(value)==dict and value,key+" structured projection required")
    if row["kind"]=="negative":
        ensure(value.get("rejected") and value.get("reason")==row["reason"] and value.get("noUnauthorizedEffect") is True,key+" negative effect")
        ensure(type(value.get("readback"))==dict and value["readback"],key+" independent negative readback")
    else:
        ensure(type(value.get("facts"))==dict and value["facts"] and type(value.get("scope"))==str and value["scope"].strip(),key+" missing evidence")
        ensure(any(k.lower() not in {"pass","success","ok","result","state","status","id","key","verdict","outcome"} for k in value["facts"]),key+" status only")
        if key=="XR04":
            from integration15 import verify
            ensure(value["facts"]["runId"]==row["run"] and value["scope"]=="ENGINEERING_ONLY","projection scope")
            verify(value["facts"])

def cases(base,job,s):
    rows=lines(base/'cases.jsonl')
    expected=s['cases']
    exact(expected,rows)
    wanted={x['key']:x for x in expected}
    seen=set();pairs={}; ident=job['identity']
    native=set()
    source_rows=(base/'observations.jsonl').read_bytes().split(b'\n')
    hashes=[sha(line) for line in source_rows if line.strip()]
    ensure(len(hashes)==len(rows) and set(hashes)=={x['raw']['sha256'] for x in rows},'detached observations')
    mothers={x['id']:x for x in job['cards']}
    for x in rows:
        i,k=x['id'],x['kind']
        target=wanted[i]
        ensure(x['identity']==ident and x['owner']==target['owner'] and x['outcome']==RESULT[k],i+' owner/build/result')
        ensure(all(isinstance(x[z],str) and x[z].strip() for z in ['objectKey','run','entry']),i+' missing join data')
        if k=='negative':ensure(isinstance(x.get('reason'),str) and x['reason'].strip(),i+' refusal reason')
        if 'caseKey' in target:ensure(x['caseKey']==target['caseKey'],i+' foreign object')
        raw=x['raw']
        ensure(raw['sha256'] not in seen,i+' reused raw')
        seen.add(raw['sha256'])
        original=legacy.read_ref(base,raw,ident)
        for z in (*CORE,'reason','caseKey'):
            if z!='value':ensure(canon(original.get(z))==canon(x.get(z)),i+' changed '+z)
        # One immutable, independently collected extract per adapter observation.
        trace=original['trace']
        path=legacy.read_ref(base,trace,ident,json_body=False)
        ensure(trace['sha256'] not in native and trace['sha256']!=raw['sha256'],i+' reused native extract')
        native.add(trace['sha256'])
        value=original['value']
        projection(x,value)
        if i=='XR04' and k!='negative':
            from integration15 import bind
            bind(base,original,legacy.read_ref,native)
        ensure(value is not None and value!='' and value!=[] and value!={} and sha(canon(value))==x['valueHash'],i+' value')
        if target['kind']=='object':
            from objectgate16 import bind
            bind(base,original,legacy.read_ref,native)
        if target['kind']=='card':
            old=legacy.read_ref(base,mothers[i][k],ident)
            ensure(canon(old)==canon(x),i+' detached original card')
        pairs.setdefault(i,{})[k]=x
    for i,r in pairs.items():
        a,b=r['producer'],r['consumer']
        ensure(a['entry'].strip()!=b['entry'].strip() and all(a[k]==b[k] for k in ('valueHash','objectKey','run')),i+' join')
    return sha(canon(sorted(rows,key=lambda x:(x['id'],x['kind']))))

def plan(repo,commit):
    ensure(re.fullmatch('[0-9a-f]{40}',commit),'full plan commit')
    ensure(canon(data('contracts16'))==canon(catalog()),'local contract mismatch')
    for n in range(10,17):
        d=rev(n); m=d/'SHA256SUMS'
        ensure(git(repo,'show',commit+':construction/plans/'+d.name+'/SHA256SUMS')==m.read_bytes(),'plan mismatch '+str(n))
        repo_files={}
        prefix='construction/plans/'+d.name+'/'
        for row in git(repo,'ls-tree','-rz',commit,'--',prefix).split(b'\0'):
            if row:
                attr,p=row.split(b'\t',1)
                repo_files[p.decode()[len(prefix):]]=attr.split()[-1].decode()
        for line in m.read_text().splitlines():
            h,name=line.split('  ',1)
            ensure(digest(d/name)==h,'plan member '+name)
            buf=(d/name).read_bytes()
            ensure(repo_files.get(name)==hashlib.sha1(f'blob {len(buf)}\0'.encode()+buf).hexdigest(),'uncommitted member '+name)
    return dict(planCommit=commit,planSha256=digest(R/'SHA256SUMS'),contractSha256=digest(R/'audit/contracts16.json'))

def check_files(changed,w,records,required,files):
    ensure(set(records)==set(required),'change inventory')
    impl=set();tests=set()
    for card,row in records.items():
        for role,group in [('implementation',impl),('tests',tests)]:
            ensure(type(row[role]) is list and row[role],card+' '+role)
            for p in row[role]:
                ensure(p in files and p.endswith(('.java','.kt','.cpp','.c','.h','.py','.sh','.sql','.gradle','.xml','.kts','.yml','.yaml','.cc','.hpp')),card+' invalid source/test '+p)
                group.add(p)
        ensure((set(row['implementation'])|set(row['tests']))&changed or row.get('alreadyImplementedEvidence'),card+' no change or existing proof')
        ensure(row['methods'] and row['command'] and row['before'] and row['after'],card+' missing implementation record')
    ensure(not impl&tests,'test is its own production witness')
    ensure(changed & (impl|tests),'version or bookkeeping only')
    for card,row in records.items():
        if w!='W10':
            ensure(any(p.startswith('app/src/main/') and p in changed for p in row['implementation']) or
                   (card=='A01' and any(p.startswith(('tools/','app/','scripts/','.github/')) and p in changed for p in row['implementation'])) or
                   (row.get('alreadyImplementedEvidence') and bool(set(row['tests']) & changed)),card+' no app or verified regression')
    if w!='W10':
        ensure(any(p.startswith('app/src/main/') for p in impl & changed) or
               (bool(changed&tests) and all(x.get('alreadyImplementedEvidence') for x in records.values())),'no production change or independently tested existing repair')
def source(repo,job,base,s):
    old=job['previous']['source'];c=job['identity']['source']
    ensure(re.fullmatch('[0-9a-f]{40}',c) and re.fullmatch('[0-9a-f]{40}',old),'source commit')
    git(repo,'merge-base','--is-ancestor',old,c)
    tree=git(repo,'rev-parse',c+'^{tree}').decode().strip()
    diff=set(git(repo,'diff','--no-renames','--diff-filter=AM','--name-only','-z',old,c,'--').decode().split('\0'))-{''}
    files=set(git(repo,'ls-tree','--name-only','-rz',c).decode().split('\0'))-{''}
    records=load(base/'changes.json')
    check_files(diff,s['wave'],records,s['cards'],files)
    for row in records.values():
        if row.get('alreadyImplementedEvidence'):
            legacy.read_ref(base,row['alreadyImplementedEvidence'],job['identity'],json_body=False)
    ensure(obj(git(repo,'show',c+':release/release_manifest.json'))['versionCode']==job['identity']['version'],'git version')
    return tree
def embedded(base,job,tree,binding):
    with zipfile.ZipFile(legacy.read_ref(base,job['apk'],None,json_body=False)) as archive:
        for name in ('r31','r334'):
            asset='assets/diagnostics/build-identity-'+name+'.json'
            ensure(archive.namelist().count(asset)==1,'identity asset')
            row=obj(archive.read(asset))
            ensure(row['source_commit']==job['identity']['source'] and row['source_tree']==tree and row['source_dirty'] is False,'embedded source')
        ensure(row['repairWaveR344']==binding,'embedded plan/wave/parent')
def verify_reports(base,job,s):
    current=legacy.release(job['identity'])
    keep=job['preservation']
    def archive(name):return legacy.read_ref(base,keep[name],job['identity'])['archive']
    refs=[archive(k) for k in ['before_export','after_export','repeat_export']]
    extra=load(base/'preservation13.json')
    hist=[legacy.report_profile(base,r) for r in refs]
    for name,pos in [('oldExternal',0),('savedB',2),('sharedB',2)]:
        p=legacy.read_ref(base,extra[name],None,json_body=False)
        ensure(extra[name]['sha256']==refs[pos]['sha256'] and not p.samefile(base/refs[pos]['path']),name)
    ensure(not (base/extra['savedB']['path']).samefile(base/extra['sharedB']['path']),'same save/share file')
    ensure(type(extra['fullRequired']) is bool and (extra['fullRequired'] or s['wave'] not in ['W01','W02','W10']),'full suite required')
    ensure(isinstance(extra['scopeReason'],str) and extra['scopeReason'].strip(),'preservation scope')
    for k in ['cancel','restartB','independentUid']+(['fullSuite'] if extra['fullRequired'] else []):
        event=legacy.read_ref(base,extra[k],job['identity'])
        ensure(event['operation']==k and event['result']=='PASS',k)
        legacy.read_ref(base,event['original'],None,json_body=False)
        if k=='cancel':ensure(event['jobId'] not in {p['job'] for p in hist} and event['jobId'],'cancelled job')
        if k in ('restartB','independentUid'):ensure(event['jobId']==hist[-1]['job'],k+' wrong B')
        if k=='independentUid':ensure(type(event['sender']) is int and type(event['reader']) is int and event['reader']!=event['sender'],'share UID')
    more=extra['fiveJobs']
    ensure(len(more)==(5 if extra['fullRequired'] else 0),'five independent new jobs')
    for ref1 in more:
        rec=legacy.report_profile(base,ref1)
        ensure(rec['release']==current and rec['mode']=='DIAGNOSTIC' and rec['database']==hist[-1]['database'] and rec['captured']>hist[-1]['captured'],'new job release or order')
        hist.append(rec)
    ensure(len(set(x['job'] for x in hist))==len(hist) and
           legacy.read_ref(base,extra['cancel'],job['identity'])['jobId'] not in {x['job'] for x in hist},'reused report')
    if job['fieldStatus']=='SEPARATE_FIELD_EVIDENCE':
        ensure(legacy.report_profile(base,job['fieldEvidence']['archive'])['job'] not in {x['job'] for x in hist},'field reuses engineering job')
    # Only controlled positive runs here. Keep fault injection and natural field reports separate.
    for r in refs[1:]+more:
        with zipfile.ZipFile(base/r['path']) as z:
            checks=obj(z.read('R31_SEMANTIC_RECEIPT.json'))['checks']
            ensure(all(x['execution_state']=='EXECUTED' for x in checks.values()),'positive diagnostic read failed')
    return digest(base/'preservation13.json')

def phase_match(before,after):
    ensure(before['deliveryState']=='CANDIDATE_ONLY' and after['deliveryState']=='PUBLISHED_READBACK','delivery phases')
    expected={**before,'deliveryState':'PUBLISHED_READBACK','publishedReadback':after['publishedReadback']}
    ensure(canon(expected)==canon(after),'published evidence differs from tested candidate')
def binding(pin,w,parent):
    return dict(**pin,repairWave=w,transportStage='B12',parentReceipt=parent)
def chain(a):
    pin=plan(a.plan_repo,a.plan_commit)
    ensure(a.build_tools.is_dir() and all((a.build_tools/k).is_file() for k in ('apksigner','aapt')),'Android Build Tools required')
    prev=None;parent=None;results=[]
    for s in catalog():
        w=s['wave']
        b=folder(a.evidence,w)
        last=w==a.wave
        publish=not last or a.mode=='published'
        current=b/'candidate.json'
        receipt=b/'receipt.json' if publish else current
        field=a.field_dir/(w+'.zip') if a.field_dir else None
        if field and not field.is_file():field=None
        original=load(current);job=load(receipt)
        ensure(original['deliveryState']=='CANDIDATE_ONLY' and 'publishedReadback' not in original,'expected candidate')
        ensure(job['identity']['wave']==w,'folder wave mismatch')
        if publish:phase_match(original,job)
        result=legacy.check(receipt,prev,a.build_tools,field)
        ensure(result['androidApkVerification']=='VERIFIED','APK not verified')
        tree=source(a.source,job,b,s)
        bind=binding(pin,w,parent)
        embedded(b,job,tree,bind)
        stamp=dict(binding=bind,sourceTree=tree,identity=job['identity'],candidate=digest(current),
                   changes=digest(b/'changes.json'),cases=cases(b,job,s),preservation=verify_reports(b,job,s))
        candidate=b/'candidate.lock.json'
        if last and not publish:frozen(candidate,canon(stamp))
        ensure(candidate.read_bytes()==canon(stamp),'candidate changed '+w)
        if publish:
            published=b/'published.lock.json'
            seal=canon(dict(candidateLock=digest(candidate),receipt=digest(receipt),wave=w,parentReceipt=parent))
            if last:frozen(published,seal)
            ensure(published.read_bytes()==seal,'published lock differs '+w)
            parent=digest(published)
        results.append(dict(**result,caseCount=len(s['cases']),publishedLock=parent if publish else None))
        if last:break
        prev=receipt
    return dict(scope='LOCAL_EVIDENCE_RECHECK_ONLY',results=results,remoteLedger='NOT_EVALUATED',deviceSuccess='NOT_INFERRED')
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('mode',choices=('work','index','binding','candidate','published'))
    p.add_argument('wave',choices=[x['wave'] for x in catalog()])
    for n in ['source','evidence','build-tools','plan-repo','field-dir']:p.add_argument('--'+n,type=Path)
    p.add_argument('--plan-commit')
    a=p.parse_args()
    def need(*names):
        for name in names:
            if not getattr(a,name):p.error('provide --'+name.replace('_','-'))
    ensure(canon(data('contracts16'))==canon(catalog()),'contract changed')
    if a.mode=='work':return work(a.wave,a.source)
    need('evidence')
    if a.mode=='index':
        b=folder(a.evidence,a.wave)
        rows=build_index(b)
        exact(specs(a.wave)['cases'],rows)
        h=cases(b,dict(identity=rows[0]['identity'],cards=load(b/'cards.json')),specs(a.wave))
        ensure(rows[0]['identity']['wave']==a.wave,'wrong folder')
        return dict(scope='INDEX_ONLY',rows=len(rows),hash=h)
    need('plan_repo','plan_commit')
    if a.mode=='binding':
        parent=None if a.wave=='W01' else digest(folder(a.evidence,previous(a.wave))/'published.lock.json')
        return binding(plan(a.plan_repo,a.plan_commit),a.wave,parent)
    need('source','build_tools')
    return chain(a)
if __name__=='__main__':
    try:print(json.dumps(main(),ensure_ascii=False,indent=2))
    except Exception as e:sys.exit('NOT_VERIFIED: '+type(e).__name__+' '+str(e))
