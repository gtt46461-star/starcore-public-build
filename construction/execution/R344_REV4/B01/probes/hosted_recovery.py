"""B01 native publication fault drills. Run against the exact checked signed candidate."""
import concurrent.futures
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import threading
import urllib.request

repo = Path.cwd()
temp = Path(os.environ['RUNNER_TEMP'])
state = temp / 'rev4-state'
source = os.environ['SOURCE']
build = os.environ['R344_ORIGINAL_BUILD_RUN']
channel = os.environ['GITHUB_RUN_ID']
relative = Path('construction/execution/R344_REV4')
checkpoint = relative / 'B01/runs' / build
out = state / checkpoint / 'hosted'
out.mkdir(exist_ok=True,parents=True)
read = lambda path: json.loads(path.read_bytes())
sha = lambda data: hashlib.sha256(data).hexdigest()


def run(args, cwd=repo, env=None):
    return subprocess.run(list(map(str,args)),cwd=cwd,env=env,text=True,capture_output=True,timeout=1800)


def git(*args, cwd=state):
    result=run(['git',*args],cwd=cwd)
    result.check_returncode()
    return result.stdout.strip()


def save(name,document):
    (out/name).write_text(json.dumps(document,ensure_ascii=False,indent=2)+'\n')


def negative(candidate):
    plan=Path(os.environ['R344_PLAN'])
    sdk=Path(os.environ['ANDROID_HOME'])/'build-tools/36.0.0'
    with tempfile.TemporaryDirectory(dir=temp) as directory:
        ledger=Path(directory)/'checked-ledger.json'
        shutil.copyfile(os.environ['R344_LEDGER'],ledger)
        original_ledger=ledger.read_bytes()
        before=read(ledger)['batches']['B01']['checkedCandidateSha256']
        assert len(before)==64
        env=dict(os.environ,R344_LEDGER=str(ledger),GITHUB_RUN_ID=build)
        guard=[sys.executable,'-B',plan/'tools/batch_guard.py','check','--plan',plan,'--ledger',ledger,
               '--repo',repo,'--batch','B01','--evidence',candidate,'--apksigner',sdk/'apksigner','--aapt',sdk/'aapt']
        for name,leaf,field,reason in [
                ('review-byte','batch-review.json',None,'CHECKED_CANDIDATE_CHANGED_BLOCK_AND_RESUME'),
                ('wrong-source','DELIVERY.json','sourceCommit','SOURCE_IDENTITY_MISMATCH'),
                ('wrong-tree','DELIVERY.json','sourceTree','SOURCE_IDENTITY_MISMATCH'),
                ('wrong-run','CI_BUILD_RECEIPT.json','ciRun','BUILD_APK_RUN_MISMATCH')]:
            path=candidate/leaf
            original=path.read_bytes()
            try:
                if field:
                    data=json.loads(original)
                    data[field]=str(int(build)+1) if field=='ciRun' else '0'*40
                    path.write_text(json.dumps(data)+'\n')
                else:
                    path.write_bytes(original+b' ')
                result=run(guard,env=env)
                output=result.stdout+'\n'+result.stderr
                (out/(name+'.log')).write_text(output)
                assert result.returncode and reason in output,(name,output[-900:])
                assert ledger.read_bytes()==original_ledger
                save(name+'.json',dict(command=list(map(str,guard)),exitCode=result.returncode,
                     original=sha(original),altered=sha(path.read_bytes()),expectedReason=reason,checkedCandidateSha256=before))
            finally:
                path.write_bytes(original)


def disconnect(index):
    data=read(index)
    assert data['buildRun']==build and data['sourceCommit']==source
    apk,=[a for a in data['artifacts'] if a['filename'].endswith('.apk')]
    with urllib.request.urlopen(apk['url'],timeout=60) as connection:
        prefix=connection.read(16384)
    assert 0<len(prefix)<apk['bytes'] and sha(prefix)!=apk['sha256']
    save('disconnected-read.json',dict(publicationRun=channel,originalBuildRun=build,url=apk['url'],
         received=len(prefix),expected=apk['bytes'],prefixSha256=sha(prefix),apkSha256=apk['sha256']))
    sys.exit(75)


def race(parent, state_ref):
    path=relative/'EXECUTION_LEDGER.json'
    checked=json.loads(git('show',parent+':'+str(path)))['batches']['B01']
    actual=read(state/path)['batches']['B01']
    assert checked['status']=='ACTIVE' and checked['checkedCandidateSha256']
    assert actual['status']=='SIGNED_ENGINEERING_ACCEPTED' and actual['acceptance']['ciRun']==build
    assert actual['acceptance']['sourceCommit']==source and actual['acceptanceSha256']
    assert git('ls-remote','--exit-code','origin',state_ref).split()[0]==parent
    # Assemble both candidates from the identical genuine accept and readback, with distinct writer IDs.
    workers=[]
    for name in ('one','two'):
        work=temp/('b01-cas-'+name)
        git('worktree','add','--quiet','--detach',str(work),parent)
        shutil.copyfile(state/path,work/path)
        shutil.copytree(state/checkpoint,work/checkpoint,dirs_exist_ok=True)
        (work/checkpoint/'hosted'/'accepted-writer.json').write_text(json.dumps(dict(
            writer=name,checkedLedgerCommit=parent,buildRun=build,publicationRun=channel,
            acceptanceSha256=actual['acceptanceSha256']))+'\n')
        git('add',str(path),str(checkpoint),cwd=work)
        git('commit','-qm','ACCEPT B01 '+source+' after hosted download, writer '+name,cwd=work)
        workers.append((name,work,git('rev-parse','HEAD',cwd=work)))
    gate=threading.Barrier(2)
    def publish(worker):
        name,work,commit=worker
        gate.wait(timeout=60)
        result=run(['git','push','origin',commit+':'+state_ref],cwd=work)
        return dict(writer=name,commit=commit,exitCode=result.returncode,log=result.stdout+'\n'+result.stderr)
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        results=list(pool.map(publish,workers))
    assert sum(row['exitCode']==0 for row in results)==1,results
    winner=next(row['commit'] for row in results if row['exitCode']==0)
    assert git('ls-remote','--exit-code','origin',state_ref).split()[0]==winner
    assert git('rev-parse',winner+'^')==parent
    assert git('show',winner+':'+str(path))==(state/path).read_text().strip()
    # Persist both actual push results on the winning state as ancillary audit evidence.
    work=next(work for _,work,commit in workers if commit==winner)
    record=dict(checked=parent,accepted=winner,buildRun=build,publicationRun=channel,contenders=results)
    proof=checkpoint/'hosted'/'cas-readback.json'
    (work/proof).write_text(json.dumps(record,indent=2)+'\n')
    git('add',str(proof),cwd=work)
    git('commit','-qm','Preserve both real B01 post-download CAS outcomes',cwd=work)
    git('push','origin','HEAD:'+state_ref,cwd=work)
    assert git('rev-parse','HEAD:'+str(path),cwd=work)==git('rev-parse',winner+':'+str(path))
    save('cas-readback.json',record)


if __name__=='__main__':
    assert os.environ['GITHUB_REF']=='refs/heads/construction/r27-20261028'
    assert os.environ['GITHUB_REPOSITORY']=='gtt46461-star/starcore-public-build'
    assert git('rev-parse','HEAD',cwd=repo)==source
    phase,*args=sys.argv[1:]
    if phase=='negative':negative(Path(args[0]))
    elif phase=='disconnect':disconnect(Path(args[0]))
    elif phase=='race':race(*args)
    else:raise ValueError(phase)
