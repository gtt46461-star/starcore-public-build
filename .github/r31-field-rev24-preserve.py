"""Retain original test outputs from the ephemeral Android service under the
same encrypted custody as W01. No fixture changes or overridden outcomes."""
import hashlib,json,os,shutil,subprocess,sys,time
from pathlib import Path

root=Path(os.environ['RUNNER_TEMP'])
book=root/'proof'
book.mkdir(mode=0o700)
documents=root/'test-documents'
documents.mkdir(mode=0o700,exist_ok=True)
driver=Path(os.environ['GITHUB_WORKSPACE'])/'app-source/tools/r344/vivo294_report_device.py'
def record(key):
    with (book/'progress.jsonl').open('a') as stream:
        print(json.dumps(dict(stage=key,atMs=time.time_ns()//1000000)),file=stream)
record("volume-294-295-297-start")
# Only trace the original instrumented methods in the test's output directory.
rc=1
try:
    rc=subprocess.call([sys.executable,'-B',str(driver),*sys.argv[1:]])
finally:
    inventory={}
    for f in (root/'engineering').glob('*'):
        if not f.is_file() or f.is_symlink() or f.suffix not in ('.log','.json') or f.stat().st_size>8*1024*1024:
            continue
        shutil.copyfile(f,book/f.name)
        inventory[f.name]=hashlib.sha256(f.read_bytes()).hexdigest()
    (book/'roster.json').write_text(json.dumps(dict(inputs=inventory,driver=hashlib.sha256(driver.read_bytes()).hexdigest(),
        outcome=rc,official=False,independentFuture=False,externalBet=False)))
    record("volume-294-295-297-"+("failed" if rc else "exited"))
    # The released fixture is never copied here. Reopen only the disposable,
    # nonce-scoped service database written by the original Android case.
    if (book/'normalServiceFreezesAndSettlesWhileActivityIsStopped.log').is_file():
        import re,sqlite3,tempfile
        app='com.starcore.research.r13'
        dbname='binance_k3_nova_one_pro_v57.db'
        scopes='/data/user/0/'+app+'/no_backup/r30-instrumentation'
        def adb(*args):
            return subprocess.run(['adb',*args],check=True,capture_output=True,timeout=90).stdout
        def sh(*args):
            return adb('shell',*args).decode().strip()
        if sh('getprop','ro.kernel.qemu')!='1' or sh('getprop','ro.build.version.sdk')!='34':
            raise ValueError('EMULATOR_REQUIRED')
        stack=adb('logcat','-d','-v','threadtime','-t','24000','STARCORE_STACK:V','DatabaseCoordinator:W','*:S')
        (book/'service-stacks.log').write_bytes(stack[-4000000:])
        sh('am','force-stop',app)
        observations=[]
        for name in sh('ls','-1',scopes).splitlines():
            if not re.fullmatch(r'R344-field-[a-f0-9]{32}',name):
                continue
            parent=scopes+'/'+name+'/'+app+'/databases/'
            if sh('realpath',scopes+'/'+name)!=scopes+'/'+name:
                raise ValueError('SCOPE_ROOT')
            if subprocess.run(['adb','shell','test','-f',parent+dbname],capture_output=True).returncode:
                continue
            with tempfile.TemporaryDirectory() as temp:
                found={}
                for suffix in ('','-wal'):
                    leaf=dbname+suffix
                    path=parent+leaf
                    if suffix and subprocess.run(['adb','shell','test','-f',path],capture_output=True).returncode:
                        continue
                    if sh('realpath',path)!=path or int(sh('stat','-c','%s',path))>64_000_000:
                        raise ValueError('SCOPE_FILE')
                    raw=adb('exec-out','cat',path)
                    sha=hashlib.sha256(raw).hexdigest()
                    if sha!=sh('sha256sum',path).split()[0]:
                        raise ValueError('SCOPE_DIGEST')
                    (Path(temp)/leaf).write_bytes(raw)
                    found[leaf]=sha
                db=sqlite3.connect((Path(temp)/dbname).as_uri()+'?mode=ro',uri=True)
                try:
                    if not db.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='draws'").fetchone():
                        continue
                    count=db.execute('SELECT count(*) FROM draws').fetchone()[0]
                    if not 240<=count<=252:
                        continue
                    if db.execute('PRAGMA quick_check').fetchall()!=[('ok',)]:
                        raise ValueError('SCOPED_DB_CONSISTENCY')
                    if observations:
                        raise ValueError('AMBIGUOUS_SANDBOX')
                    for leaf,sha in found.items():
                        if hashlib.sha256((Path(temp)/leaf).read_bytes()).hexdigest()!=sha:
                            raise ValueError('SCOPED_DB_CHANGED')
                        shutil.copyfile(Path(temp)/leaf,book/leaf)
                    observations.append(dict(sha=found,draws=count,scope='CONTROLLED_OFFLINE_APP_CASE_ONLY'))
                finally:
                    db.close()
        if len(observations)!=1:
            raise ValueError('CONTROLLED_APP_SCOPE_MISSING')
        (book/'service-observation.json').write_text(json.dumps(observations[0],sort_keys=True))
sys.exit(rc)
