#!/usr/bin/env python3
"""Synthetic lock-only test of the original chain. All fixtures are transient and cannot be shipped."""
import argparse
from contextlib import contextmanager
import copy
import hashlib
import importlib.util
import io
import json
from pathlib import Path
import sys
import tempfile
from unittest.mock import patch
import zipfile
sys.dont_write_bytecode=True

def module(name, path):
    spec=importlib.util.spec_from_file_location(name,path)
    value=importlib.util.module_from_spec(spec)
    sys.modules[name]=value
    spec.loader.exec_module(value)
    return value

guard=module('prefix_guard19',Path(__file__).with_name('guard.py'))

def rejected(f,*a):
    try:f(*a)
    except (ValueError,FileNotFoundError,NotADirectoryError,OSError):
        return True
    raise ValueError('unexpected acceptance')

def interrupted(g,root):
    old=root/'old'
    class broken:
        def exists(self):return False
        def open(self,*args):
            self.writer=old.open(*args)
            return self
        def __enter__(self):return self
        def __exit__(self,*args):self.writer.close()
        def write(self,data):
            self.writer.write(data[:3]);raise OSError('simulated power loss')
    data=b'{"test":1}'
    rejected(g.frozen,broken(),data)
    guard.need(old.read_bytes()==data[:3],'old partial')
    rejected(g.frozen,old,data)
    d=root/'recovery';d.mkdir()
    path=d/'candidate.lock.json'
    with patch.object(guard.os,'link',side_effect=OSError('interrupted before link')):
        rejected(guard.durable_lock,path,data)
    guard.need(not path.exists(),'partial new lock')
    guard.durable_lock(path,data)
    guard.durable_lock(path,data)
    rejected(guard.durable_lock,path,data+b' ')
    guard.need(path.read_bytes()==data,'overwrote immutable lock')
    path.unlink()
    (d/'published.lock.json').write_bytes(b'{}')
    rejected(guard.durable_lock,path,data)
    return dict(oldPartialBytes=3,oldRetryBlocked=True,newPartialBytes=0,newSameRetry=True,conflictingRetryRejected=True,missingCandidateUnderPublicationRejected=True)

def zipbytes(files):
    b=io.BytesIO()
    with zipfile.ZipFile(b,'w') as z:
        for n,v in files.items():
            z.writestr(zipfile.ZipInfo(n,(2026,1,1,0,0,0)),v)
    return b.getvalue()
def fixture(g,root,s,bind):
    w=s['wave']
    def put(p,data):
        (b/p).write_bytes(data)
        return g.ref(b/p,b)
    b=root/w;b.mkdir()
    prev={'source':g.BASE}
    if w!='W01':
        old=root/g.previous(w)/'receipt.json'
        prev=dict(source=g.load(old)['identity']['source'],receiptSha256=g.digest(old))
    source=hashlib.sha1(('TEST ONLY '+w).encode()).hexdigest()
    row=dict(source_commit=source,source_tree=source,source_dirty=False)
    # A ZIP with two metadata fixtures, no Android code and no signing material.
    blob=zipbytes({'assets/diagnostics/build-identity-r31.json':g.canon(row),
                   'assets/diagnostics/build-identity-r334.json':g.canon(dict(row,repairWaveR344=bind))})
    apk=put('fixture.bin',blob)
    ident=dict(wave=w,version=577311296+int(w[1:]),source=source,apk=g.sha(blob),signer=g.legacy.SIGNER)
    job=dict(identity=ident,apk=apk,previous=prev,cards=[dict(id=i) for i in s['cards']],deliveryState='CANDIDATE_ONLY',fieldStatus='AWAITING_NEW_REPORT')
    put('candidate.json',g.canon(job))
    refs={'apk':put('copy.bin',blob),'installZip':put('fixture.zip',zipbytes({'fixture.apk':blob}))}
    # Placeholder locations, never fetched. Only check_delivery's offline byte comparison is under test.
    url='https://github.com/gtt46461-star/starcore-public-build/releases/download/nonexistent-fixture/'
    pub={k:dict(file=v,url=url+w+k,httpStatus=200,fetchedAt=1) for k,v in refs.items()}
    put('changes.json',g.canon({'fixture':w}))
    put('preservation13.json',g.canon({'fixture':w}))
    cases=[g.canon(dict(id=i['key'],kind=role)) for i in s['cases'] for role in g.RESULT]
    put('cases.jsonl',b'\n'.join(cases))
    return g.canon(dict(job,deliveryState='PUBLISHED_READBACK',publishedReadback=pub))

@contextmanager
def replaced(path, data):
    keep=path.read_bytes()
    if data is None:path.unlink()
    else:path.write_bytes(data)
    try:yield
    finally:path.write_bytes(keep)

def run(a,root):
    m=module('wave18_prefix_probe',a.plan.resolve()/'tools/wave18.py')
    g=m.g
    recovery=interrupted(g,root)
    pin=dict(planCommit='1'*40,planSha256='2'*64,contractSha256='3'*64)
    wave_specs=g.catalog()
    need=guard.need
    # Substitute only inputs outside the lock test. Keep the real chain, phase matching,
    # embedded identity readback, local artifact comparison and actual hash algorithms.
    def check(entry,prev,tools,field):
        job=g.load(entry)
        g.legacy.check_delivery(entry.parent,job)
        if prev:
            need(g.digest(prev)==job['previous']['receiptSha256'],'bad prior job')
        return dict(wave=job['identity']['wave'],androidApkVerification='VERIFIED')
    def cases(base,job,s):
        rows=g.lines(base/'cases.jsonl')
        g.exact(s['cases'],rows)
        return g.sha(g.canon(sorted(rows,key=lambda x:(x['id'],x['kind']))))
    g.plan=lambda repo,commit:{**pin,'planCommit':commit}
    g.legacy.check=check
    g.source=lambda src,job,b,s:job['identity']['source']
    g.cases=cases
    g.verify_reports=lambda b,job,s:g.digest(b/'preservation13.json')
    g.catalog=lambda:copy.deepcopy(wave_specs)
    tools=root/'testtools';tools.mkdir()
    for n in ('aapt','apksigner'):(tools/n).touch()
    old=g.main
    guard.install(g)
    def call(mode,w,new=True,full=False,commit=None):
        argv=['test',mode,w,'--plan-repo',str(root),'--plan-commit',commit or pin['planCommit'],'--evidence',str(root)]
        if mode!='binding' or full:argv.extend(['--source',str(root),'--build-tools',str(tools)])
        with patch.object(sys,'argv',argv):
            return (g.main if new else old)()
    binds=[]
    for s in wave_specs:
        w=s['wave']
        bind=call('binding',w)
        need(bind==call('binding',w,False),'valid binding changed')
        need((bind['parentReceipt'] is None)==(w=='W01'),'wrong first predecessor')
        binds.append(bind)
        receipt=fixture(g,root,s,bind)
        step=call('candidate',w)
        need(step['results'][-1]['publishedLock'] is None,'premature publication')
        need(not (root/w/'published.lock.json').exists(),'unexpected seal')
        if w!='W10':
            rejected(call,'binding','W%02d'%(int(w[1:])+1))
        (root/w/'receipt.json').write_bytes(receipt)
        published=call('published',w)
        need(len(published['results'])==int(w[1:]),'bad prefix length')
    need(call('binding','W10',True,True)==binds[-1],'read-only replay')
    need(call('published','W10')==published,'retry differed')
    count=0
    def fault(path,value,w='W10'):
        nonlocal count
        with replaced(path,value):
            call('binding',w,False)
            rejected(call,'binding',w)
            count+=1
    fault(root/'W01'/'published.lock.json',b'bad','W02')
    fault(root/'W09'/'published.lock.json',b'{')
    for w in ('W01','W04','W08'):
        for name in ('candidate.lock.json','published.lock.json','receipt.json','candidate.json','changes.json','cases.jsonl','preservation13.json','copy.bin','fixture.zip'):
            p=root/w/name
            fault(p,None if name=='published.lock.json' else p.read_bytes()+b'!' if name.endswith(('.bin','.zip','jsonl')) else p.read_bytes()+b' ')
    call('binding','W10',False,False,'4'*40)
    rejected(call,'binding','W10',True,False,'4'*40)
    count+=1
    # Lost latest lock cannot be reconstructed by the read-only binding replay.
    args=argparse.Namespace(wave='W10',plan_commit=pin['planCommit'],plan_repo=root,evidence=root,
                            source=root,build_tools=tools,field_dir=None)
    with replaced(root/'W09'/'published.lock.json',None):
        rejected(guard.read_only_replay,g,args,binds[-1])
        need(not (root/'W09'/'published.lock.json').exists(),'replay wrote a predecessor')
    with replaced(root/'W02'/'changes.json',b'{}'):
        rejected(call,'published','W10')
    # The phase matcher must still reject a change to identity after the candidate.
    receipt=root/'W10'/'receipt.json'
    job=g.load(receipt)
    job['identity']['version']+=1
    with replaced(receipt,g.canon(job)):
        rejected(call,'published','W10')
    need(call('binding','W10')==binds[-1],'recovery')
    return dict(scope='ISOLATED_LOCK_STATE_MACHINE_ONLY',signedApk=False,githubRequest=False,
                externalChecksStubbed=['plan','source','legacy.check','cases','verify_reports'],
                originalBindingAcceptedDamagedPrefix=count,updatedBindingRejectedDamagedPrefix=count,
                compatibleBindings=len(binds),candidateTransitions=10,publishedTransitions=10,
                unfinishedBlocked=9,replayToW09ReadOnly=True,publishW10RetryIdentical=True,
                originalFinalChainStillRejects=['ancestor changes','changed receipt version'],atomic=recovery)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for n in ('plan','source','candidate','field'):p.add_argument('--'+n,type=Path,required=True)
    a=p.parse_args()
    with tempfile.TemporaryDirectory() as d:
        print(json.dumps(run(a,Path(d)),sort_keys=True,indent=2))
