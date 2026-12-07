#!/usr/bin/env python3
"""Offline regression with disposable Git commits, mock APKs and synthetic observations."""
import argparse
from copy import deepcopy
import csv
import gzip
from hashlib import sha256
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile
sys.dont_write_bytecode=True

def load(path,name):
    spec=importlib.util.spec_from_file_location(name,path)
    module=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module

def write(path,value):
    path.write_text(json.dumps(value,ensure_ascii=False),encoding='utf-8')

def run(previous=None):
    tool=load(Path(__file__).with_name('verify_role_evidence.py'),'role_tool')
    with tempfile.TemporaryDirectory() as tmp:
        d=Path(tmp); repo=d/'src'; repo.mkdir()
        def git(*cmd):
            return subprocess.check_output(['git','-C',str(repo),*cmd],stderr=subprocess.DEVNULL).decode().strip()
        git('init','-q');git('config','user.name','Test');git('config','user.email','test@example.invalid')
        java='app/src/main/java/'
        tracked_gen='app/build/generated/source/r967/Generated.java'
        names=[java+'S'+str(i)+'.java' for i in range(1408)]+[tracked_gen]
        for i,n in enumerate(names):
            path=repo/n;path.parent.mkdir(parents=True,exist_ok=True);path.write_text('class X'+str(i)+' {}\n')
        git('add','app');git('commit','-qm','baseline')
        base=git('rev-parse','HEAD'); old=tool.source_tree(repo,base)
        plan=d/'plan'; (plan/'audit').mkdir(parents=True)
        with gzip.open(plan/'audit/java_inventory_app.tsv.gz','wt') as f:
            w=csv.writer(f,delimiter='\t');w.writerow(['path','git_blob']);w.writerows(sorted(old.items()))
        (repo/names[0]).unlink()
        (repo/names[1]).write_text('class Updated {}\n')
        (repo/(java+'New.java')).write_text('class New {}\n');git('add','app');git('commit','-qm','candidate')
        head=git('rev-parse','HEAD');new=tool.source_tree(repo,head)
        tool.BASE=base;tool.PLAN=plan
        ev=d/'evidence';ev.mkdir()
        def ref(p):
            return {'path':p.relative_to(ev).as_posix(),'sha256':sha256(p.read_bytes()).hexdigest()}
        def apk(name,commit):
            path=ev/name
            with zipfile.ZipFile(path,'w') as z:
                z.writestr('AndroidManifest.xml',b'fixture')
                z.writestr('classes.dex',b'dex\nfixture')
                z.writestr('assets/diagnostics/build-identity-r31.json',json.dumps(dict(
                    format='R31_BUILD_IDENTITY_V1',source_dirty=False,source_commit=commit,
                    source_tree=git('rev-parse',commit+'^{tree}'))))
            return ref(path)
        prior=apk('old.apk',base); current=apk('new.apk',head)
        files=[]
        for p,b in sorted(new.items()):
            row=dict(path=p,kind='TRACKED',blob=b)
            if p==tracked_gen:row.update(kind='GENERATED',generator='generate')
            if p!=names[2]:files.append(row)
        ng='app/build/generated/release/Untracked.java'
        gn=repo/ng;gn.parent.mkdir(parents=True);gn.write_text('class GeneratedAtBuild {}')
        files.append(dict(path=ng,kind='GENERATED',generator='generate',blob=tool.file_blob(gn)))
        manifest=dict(source=head,base=base,apk=current,priorBuilds=[dict(source=base,apk=prior)])
        def compile_inputs(entries,apk_hash=None):
            raw=ev/'compiler.json';inp=ev/'inputs.json'
            write(raw,dict(source=head,task=':app:compileReleaseJavaWithJavac',buildRun='build001',sources=entries))
            write(inp,dict(source=head,apk=apk_hash or current['sha256'],variant='release',buildRun='build001',raw=ref(raw),sources=entries))
            manifest['compilerInputs']=ref(inp)
        rawlog=ev/'native-event-capture.jsonl'; index=ev/'observations.jsonl'; receipt=ev/'roles.json'
        compile_inputs(files);write(receipt,manifest)
        inv=tool.verify(repo,receipt,head,True)
        roles=[];records=[];refs=[]
        for i,x in enumerate(inv['rows']):
            p=x['path']; change=x['change']
            role=('RETIRED' if change in ('REMOVED','EXCLUDED') else
                  'GENERATED' if 'build/generated/' in p else 'READ_ONLY' if p==names[3] else 'SUPPORT')
            r=dict(x,role=role)
            v={'count':0,'nullable':None}
            if role=='RETIRED':
                transition='REJECTED' if p==names[0] else 'PRESERVED'
                r.update(transition=transition,successorOrGuard='compatible.entry',reason='synthetic legacy path')
                contract=ev/('contract'+str(i)+'.json')
                write(contract,dict(subject=p,transition=transition,successorOrGuard=r['successorOrGuard'],
                     inputHash=tool.canonical_hash({'query':p}),expectedValue={'status':'REJECTED','reason':'retired'}))
                r['retirementContract']=ref(contract)
            for pos,(leg,kind) in enumerate(zip(('produced','observed'),tool.PAIRS[role])):
                previous_leg=role=='RETIRED' and pos==0
                ri=dict(source=base if previous_leg else head,apk=prior['sha256'] if previous_leg else current['sha256'],
                        id='event-'+str(i)+'-'+str(pos),subject=p,kind=kind,run='old-run' if previous_leg else 'new-run',
                        key='object/'+str(i),entry=('entry.'+leg),value=v,domain='ENGINEERING')
                if role=='RETIRED':
                    ri.update(caseId='C-'+str(i),input={'query':p},inputHash=tool.canonical_hash({'query':p}),
                              contractSha256=r['retirementContract']['sha256'],transition=r['transition'],successorOrGuard=r['successorOrGuard'])
                    if pos and r['transition']=='REJECTED':ri['value']={'status':'REJECTED','reason':'retired'}
                if role=='GENERATED':
                    ri['buildRun']='build001'
                    if not pos:
                        ri.pop('apk');ri.update(run='compiler-run',compiledBlob=x['compiledBlob'])
                packaged=ri.get('apk',current['sha256'])
                summary={k:ri[k] for k in ('source','subject','kind','run','key','entry')}
                summary.update(apk=packaged,eventId=ri['id'],valueHash=tool.canonical_hash(ri['value']))
                records.append(ri);refs.append(summary);r[leg]=ri['id']
            roles.append(r)
        ids={(r['path'],f):r[f] for r in roles for f in ('produced','observed')}
        def save():
            with rawlog.open('wb') as f:
                for record,s in zip(records,refs):
                    line=json.dumps(record,sort_keys=True).encode()+b'\n';s.update(offset=f.tell(),length=len(line),sliceSha256=sha256(line).hexdigest());f.write(line)
            raw=ref(rawlog)
            with index.open('w') as f:
                for s in refs:f.write(json.dumps({**s,'raw':raw})+'\n')
            ir=ref(index)
            for r in roles:
                for f in ('produced','observed'):r[f]={**ir,'eventId':ids[r['path'],f]}
            write(receipt,{**manifest,'roles':roles})
        def rejected(name,fn):
            try:fn()
            except (KeyError,ValueError,TypeError,OSError):print('PASS rejected',name);return
            raise AssertionError(name+' unexpectedly passed')
        def verify():return tool.verify(repo,receipt,head)
        save();result=verify()
        assert result['base']==1409 and result['scope']==1411 and result['roleCounts']['RETIRED']==2
        print('PASS complete integration fixture',result['disposition'])
        # Two subjects may share a real UI/SQL capture. Their independent
        # collector records still bind disjoint method observations to its bytes.
        binary=ev/'shared.bin';binary.write_bytes(b'actual sampled original')
        cap={**ref(binary),'offset':0,'length':binary.stat().st_size,'sliceSha256':ref(binary)['sha256']}
        updates=[i for i,e in enumerate(records) if e['kind'] in ('CALLER_USED_RESULT','READ_RESULT_OBSERVED')][:2]
        metadata=ev/'detached.jsonl'
        detached=[]
        with metadata.open('wb') as stream:
            for i in updates:
                value=deepcopy(records[i]);value['capture']={k:cap[k] for k in ('sha256','offset','length','sliceSha256')}
                b=json.dumps(value).encode()+b'\n';detached.append(dict(offset=stream.tell(),length=len(b),sliceSha256=sha256(b).hexdigest()));stream.write(b)
        with index.open('r') as log: ix=[json.loads(l) for l in log]
        for i,obs in zip(updates,detached):
            ix[i].update(raw=ref(binary),offset=0,length=cap['length'],sliceSha256=cap['sliceSha256'],observation={**ref(metadata),**obs})
        def save_detached():
            with index.open('w') as log:log.writelines(json.dumps(row)+'\n' for row in ix)
            indexref=ref(index)
            for r in roles:
                for f in ('produced','observed'):r[f]={**indexref,'eventId':ids[r['path'],f]}
            write(receipt,{**manifest,'roles':roles})
        save_detached();assert verify()['scope']==1411;print('PASS shared detached capture with independent original observations')
        bin2=ev/'wrong.bin';bin2.write_bytes(b'replaced proof')
        ix[updates[0]].update(raw=ref(bin2),length=bin2.stat().st_size,sliceSha256=ref(bin2)['sha256'])
        save_detached();rejected('detached proof from wrong capture',verify)
        save()
        before=refs[-1]['valueHash'];refs[-1]['valueHash']='0'*64;save();rejected('invented projected hash',verify);refs[-1]['valueHash']=before
        orig=deepcopy(records[-1]);records[-1]['key']='other';save();rejected('index copied across object key',verify);records[-1].update(orig)
        records[-1]['domain']='NATURAL_FIELD';save();rejected('natural field signs engineering',verify);records[-1].update(orig)
        retire_idx=next(i for i,e in enumerate(records) if e['kind']=='SUCCESSOR_OR_REJECTION_OBSERVED' and e['transition']=='REJECTED')
        origret=deepcopy(records[retire_idx]);records[retire_idx]['input']={'query':'unrelated'}
        save();rejected('old/new mismatched input',verify);records[retire_idx].update(origret)
        genidx=next(i for i,e in enumerate(records) if e['kind']=='GENERATED_BYTES');records[genidx]['buildRun']='other'
        save();rejected('wrong compiler run',verify);records[genidx]['buildRun']='build001'
        prevtool=load(previous,'previous_role') if previous else None
        if prevtool:prevtool.BASE=base;prevtool.PLAN=plan
        manifest['apk']=prior;compile_inputs(files,prior['sha256']);write(receipt,manifest)
        rejected('wrong APK despite relabeled compiler index',lambda:tool.verify(repo,receipt,head,True))
        if prevtool:assert prevtool.verify(repo,receipt,head,True)['result']=='INVENTORY_ONLY';print('REPRODUCED prior inventory accepted wrong APK')
        manifest['apk']=current
        bad=deepcopy(files); row=next(r for r in bad if r['path']==names[3]);row.update(kind='GENERATED',blob='f'*40,generator='fixture')
        compile_inputs(bad);write(receipt,manifest);rejected('tracked source relabeled generated',lambda:tool.verify(repo,receipt,head,True))
        if prevtool:assert prevtool.verify(repo,receipt,head,True)['result']=='INVENTORY_ONLY';print('REPRODUCED prior inventory accepted mismatched tracked source')
        compile_inputs(files);write(receipt,manifest);gn.write_text('class Different {}')
        rejected('generated bytes mismatch',lambda:tool.verify(repo,receipt,head,True))
    print('All tests use synthetic data, no APK execution or natural result.')


if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--previous-tool',type=Path);run(p.parse_args().previous_tool)
