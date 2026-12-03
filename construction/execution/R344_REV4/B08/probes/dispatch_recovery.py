"""Execute the production publish shell with local Git and file-backed gh test doubles."""
import argparse
import concurrent.futures
import hashlib
import json
import os
import shlex
import subprocess
import tempfile
from pathlib import Path

import yaml

GH = """#!/usr/bin/env python3
import json,os,shutil,sys
from pathlib import Path
cmd=sys.argv[2]; args=sys.argv[3:]; remote=Path(os.environ['FIXTURE_RELEASE'])
meta=remote/'meta.json'; assets=remote/'assets'
if cmd=='view':
    if not meta.exists(): sys.exit(1)
    data=json.loads(meta.read_text())
    data['assets']=[{'name':f.name} for f in sorted(assets.iterdir())]
    print(json.dumps(data))
elif cmd=='create':
    assets.mkdir(parents=True,exist_ok=False)
    meta.write_text(json.dumps({'isDraft':True,'targetCommitish':args[args.index('--target')+1]}))
elif cmd=='upload':
    f=Path(args[1])
    if (assets/f.name).exists(): sys.exit(11)
    if os.environ.get('INTERRUPT_AFTER_ONE') and list(assets.iterdir()): sys.exit(12)
    shutil.copyfile(f,assets/f.name)
elif cmd=='download':
    name=args[args.index('--pattern')+1]; out=Path(args[args.index('--dir')+1])
    shutil.copyfile(assets/name,out/name)
elif cmd=='edit':
    d=json.loads(meta.read_text()); d['isDraft']=False; meta.write_text(json.dumps(d))
else: sys.exit(13)
"""


def invoke(argv, **kwargs):
    return subprocess.run(argv,capture_output=True,text=True,**kwargs)


def git(*args, cwd=None):
    return invoke(['git',*args],cwd=cwd,check=True).stdout.strip()


def run(dispatch):
    workflow=Path(dispatch)/'.github/workflows/build-apk.yml'
    job=yaml.safe_load(workflow.read_text())['jobs']['r342-publish']
    command=next(step['run'] for step in job['steps'] if step.get('name')=='Validate same-run package and publish original bytes')
    persist=command[command.index('  persist() {'):command.index('  mkdir -p "$state_repo/$checkpoint"')]
    publish=command[command.index('tag="r34.2-'):command.index('python3 -B tools/r342/release_delivery.py',command.index('tag="r34.2-'))]
    result={'scope':'HOST_ONLY_REAL_DISPATCH_SHELL_SYNTHETIC_GITHUB','workflowSha256':hashlib.sha256(workflow.read_bytes()).hexdigest()}
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp);(root/'gh').write_text(GH);(root/'gh').chmod(0o755)
        candidate=root/'candidate';candidate.mkdir()
        for name in ['one','two']:(candidate/name).write_bytes(name.encode())
        (root/'r342-index.json').write_text(json.dumps({'versionCode':1,'artifacts':[{'filename':name} for name in ['one','two']]}))
        env=dict(os.environ,PATH=str(root)+':'+os.environ['PATH'],RUNNER_TEMP=tmp,candidate=str(candidate),SOURCE='1'*40,STAGE='B02',GITHUB_REPOSITORY='fixture/project',GITHUB_RUN_ID='1',FIXTURE_RELEASE=str(root/'draft'))
        run_pub=lambda **extra:invoke(['bash','-ec','set -u -o pipefail\n'+publish],env={**env,**extra})
        interrupted=run_pub(INTERRUPT_AFTER_ONE='yes')
        first=(root/'draft/assets/one').read_bytes()
        assert interrupted.returncode==12 and first==b'one'
        (root/'draft/assets/one').write_bytes(b'wrong')
        collision=run_pub()
        assert collision.returncode and not (root/'draft/assets/two').exists()
        (root/'draft/assets/one').write_bytes(first)
        resumed=run_pub()
        assert resumed.returncode==0,resumed.stderr
        assert not json.loads((root/'draft/meta.json').read_text())['isDraft']
        assert [(root/'draft/assets'/name).read_bytes() for name in ['one','two']]==[b'one',b'two']
        repeated=run_pub()
        assert repeated.returncode==0
        result['partialUpload']={'exitCode':interrupted.returncode,'existingAssetCount':1,'changedBytesExitCode':collision.returncode,
                                 'resumeExitCode':resumed.returncode,'publicRetryExitCode':repeated.returncode}
        remote=root/'ledger.git';git('init','--bare',str(remote))
        seed=root/'seed';git('init','-b','state',str(seed));git('config','user.name','fixture',cwd=seed);git('config','user.email','fixture@example.invalid',cwd=seed)
        (seed/'d').mkdir();(seed/'d/EXECUTION_LEDGER.json').write_text('{}')
        git('add','.',cwd=seed);git('commit','-m','base',cwd=seed);git('push',str(remote),'HEAD:refs/heads/state',cwd=seed)
        base=git('rev-parse','HEAD',cwd=seed)
        def writer(name):
            checkout=root/name;git('clone','-q','--branch','state',str(remote),str(checkout))
            git('config','user.name','fixture',cwd=checkout);git('config','user.email','fixture@example.invalid',cwd=checkout)
            (checkout/'d/EXECUTION_LEDGER.json').write_text(json.dumps({'checked':name}))
            (checkout/'d/checkpoint').write_text(name)
            return invoke(['bash','-ec','set -u -o pipefail\n'+persist+'\npersist candidate'],env=dict(env,
                          state_repo=str(checkout),state_ref='state',recorded=base,d='d',checkpoint='d/checkpoint'))
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            jobs=list(pool.map(writer,['left','right']))
        assert sum(j.returncode==0 for j in jobs)==1
        tip=git('--git-dir',str(remote),'rev-parse','refs/heads/state')
        assert git('--git-dir',str(remote),'rev-parse',tip+'^')==base
        result['ledgerRace']={'base':base,'tip':tip,'writers':[{'exitCode':j.returncode,'stdout':j.stdout,'stderr':j.stderr} for j in jobs],
                              'readback':json.loads(git('--git-dir',str(remote),'show',tip+':d/EXECUTION_LEDGER.json'))}
    return result


if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('dispatch',type=Path);args=parser.parse_args()
    print(json.dumps(run(args.dispatch),indent=2))
