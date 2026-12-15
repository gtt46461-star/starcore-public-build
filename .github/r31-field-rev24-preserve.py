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
sys.exit(rc)
