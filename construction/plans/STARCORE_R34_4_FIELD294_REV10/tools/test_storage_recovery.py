#!/usr/bin/env python3
"""Small contract model for W02/W05. Optional read-only audit of the original 294 export."""
import argparse
from contextlib import contextmanager
import fcntl
from hashlib import sha256
import io
import json
from pathlib import Path
import sqlite3
import tempfile
import zipfile


def digest(path):
    h=sha256()
    with path.open('rb') as f:
        for data in iter(lambda:f.read(1<<20),b''):h.update(data)
    return h.hexdigest()


def must(ok, reason):
    if not ok:raise ValueError(reason)


def report294(path):
    must(digest(path)=='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264','outer report identity')
    with zipfile.ZipFile(path) as outer:
        body=outer.read(next(x for x in outer.namelist() if x.endswith('STARCORE_FULL_REPORT.zip')))
    must(sha256(body).hexdigest()=='79f7c3f7ee83bfcecc6f042b9a5db02928db4e9692ea405fe2538c933bf67190','inner report identity')
    with zipfile.ZipFile(io.BytesIO(body)) as inner:
        rows=inner.read('STORAGE_CENSUS.txt').decode().splitlines()
        jobs=json.loads(rows[-1])['jobs']
        manifest=json.loads(inner.read('source-manifest.json'))
        file_rows=[json.loads(line) for line in inner.read('FILE_STATE.jsonl').splitlines()]
        files={row['path']:row['bytes'] for row in file_rows if row.get('kind')=='file' and row.get('state')=='FILE_PRESENT'}
        indexes=json.loads(rows[1]);checkpoint=manifest['r26CheckpointAuditR32']
        for j in jobs:
            p='files/r981_reports/jobs/'+j['jobId']+'/snapshot.db'
            must(j['workspaceFileBytes']==j['snapshotBytesDeclared'],'job sizes')
            if j['stage']=='INDEXING':
                must(p+':'+str(j['workspaceFileBytes']) in rows[0],'active snapshot census')
            else:
                must(files.get(p)==j['workspaceFileBytes'],'closed snapshot file inventory vs job')
        failed=[j for j in jobs if j['stage']=='FAILED' and j['failureOrWaitReason']=='REPORT_VERSION_CHANGED'
                and j['profile']=='DIAGNOSTIC' and not j['publishedRecordPresent'] and not j['deliveryIndexPresent']]
        live=[j for j in jobs if j['stage']=='INDEXING' and j['profile']=='DIAGNOSTIC']
        must(len(failed)==4 and len(live)==1,'job classes')
        must(sum(j['workspaceFileBytes'] for j in failed)==19049046016 and live[0]['workspaceFileBytes']==6241431552,'snapshot bytes')
        must(indexes['page_count']==1523787 and indexes['page_size']==4096 and indexes['freelist_count']==0,'snapshot pages')
        must([checkpoint[k] for k in ('observedObjects','verifiedObjects','missingObjects','byteVerificationNotRun','unknownChildSets')]==[678,103,556,19,575],'checkpoint scopes')
        return dict(failedRows=len(failed),failedSnapshotBytes=19049046016,activeBytes=6241431552,
                    totalSnapshotBytes=sum(j['workspaceFileBytes'] for j in jobs),sqliteFreePages=indexes['freelist_count'])


@contextmanager
def immediate(db):
    db.execute('BEGIN IMMEDIATE')
    try:yield
    except BaseException:
        db.rollback()
        raise
    else:db.commit()


class Job:
    """SQL is illustrative. Android production must reuse journal/custody and its actual filesystem locks."""
    def __init__(self,root):
        self.root=root
        self.live=root/'snapshot.db';self.copy=root/'durable-recovery.bin';self.lock=root/'lease'
        self.db=sqlite3.connect(root/'test-journal.db',isolation_level=None)
        self.db.execute('CREATE TABLE IF NOT EXISTS r(job TEXT PRIMARY KEY,state TEXT,sha TEXT,n INT,claim INT)')
        if not self.db.execute('SELECT 1 FROM r').fetchone():
            self.live.write_bytes(b'old immutable snapshot\n'*100)
            self.db.execute('INSERT INTO r VALUES (?,?,?,?,?)',('old','FAILED',digest(self.live),self.live.stat().st_size,0))

    def retire(self,fault=None):
        with self.lock.open('a+b') as guard:
            try:fcntl.flock(guard,fcntl.LOCK_EX|fcntl.LOCK_NB)
            except BlockingIOError:return 'LEASE_BUSY'
            try:
                state,h,n,claim=self.db.execute('SELECT state,sha,n,claim FROM r').fetchone()
                if state=='RETIRED':return state
                if not self.copy.is_file() or self.copy.stat().st_size!=n or digest(self.copy)!=h:return 'WAIT_REPLACEMENT'
                if self.live.exists() and (self.live.stat().st_size!=n or digest(self.live)!=h):return 'PRESERVE_CHANGED_INPUT'
                if state!='RETIRING':
                    if not self.live.exists():return 'WAIT_MISSING_UNCLAIMED_SOURCE'
                    with immediate(self.db):
                        nrows=self.db.execute("UPDATE r SET state='RETIRING',claim=claim+1 WHERE job='old' AND state=? AND claim=? AND sha=?",(state,claim,h)).rowcount
                        must(nrows==1,'job CAS')
                if fault=='AFTER_CLAIM':return 'SIMULATED_INTERRUPTION'
                if self.live.exists():self.live.unlink()
                if fault=='AFTER_UNLINK':return 'SIMULATED_INTERRUPTION'
                with immediate(self.db):
                    must(self.db.execute("UPDATE r SET state='RETIRED' WHERE job='old' AND state='RETIRING' AND sha=?",(h,)).rowcount==1,'retire CAS')
                return 'RETIRED'
            finally:fcntl.flock(guard,fcntl.LOCK_UN)


def run_models():
    for cut in ('AFTER_CLAIM','AFTER_UNLINK'):
        with tempfile.TemporaryDirectory() as path:
            root=Path(path);j=Job(root);original=j.live.read_bytes()
            j.copy.write_bytes(b'not the same original'.ljust(len(original),b'!'))
            must(j.retire()=='WAIT_REPLACEMENT' and j.live.exists(),'same size/different digest')
            j.copy.write_bytes(original)
            with j.lock.open('a+b') as reader:
                fcntl.flock(reader,fcntl.LOCK_SH)
                must(j.retire()=='LEASE_BUSY' and j.live.exists(),'active reader')
            j.live.write_bytes(b'changed')
            must(j.retire()=='PRESERVE_CHANGED_INPUT' and j.live.exists(),'wrong current bytes')
            j.live.write_bytes(original)
            must(j.retire(cut)=='SIMULATED_INTERRUPTION','inject interruption')
            j.db.close();j=Job(root)
            must(j.retire()=='RETIRED' and j.retire()=='RETIRED' and not j.live.exists() and j.copy.read_bytes()==original,'process reopen')
            must(j.db.execute('SELECT claim FROM r').fetchone()[0]==1,'only one claim')
            j.db.close()
    # Clean hot draw bound and reference preservation in the same SQLite transaction.
    db=sqlite3.connect(':memory:',isolation_level=None)
    db.executescript('CREATE TABLE draws(issue INTEGER PRIMARY KEY,value TEXT);CREATE TABLE pinned(issue INTEGER PRIMARY KEY);CREATE TABLE held(issue INTEGER PRIMARY KEY,value TEXT);')
    with immediate(db):
        db.executemany('INSERT INTO draws VALUES(?,?)',((i,str(i)) for i in range(1,5001)))
        db.execute('INSERT INTO pinned VALUES(1)')
    def append(rollback):
        with immediate(db):
            db.execute('INSERT OR IGNORE INTO held SELECT d.* FROM draws d JOIN pinned p USING(issue) WHERE d.issue=1')
            db.execute('DELETE FROM draws WHERE issue=1')
            if rollback:raise RuntimeError('injected')
            db.execute("INSERT INTO draws VALUES(5001,'5001')")
    try:append(True)
    except RuntimeError:pass
    must(db.execute('SELECT min(issue),max(issue),count(*) FROM draws').fetchone()==(1,5000,5000)
         and db.execute('SELECT count(*) FROM held').fetchone()[0]==0,'hot eviction rolled back')
    append(False)
    must(db.execute('SELECT min(issue),max(issue),count(*) FROM draws').fetchone()==(2,5001,5000)
         and db.execute('SELECT * FROM held').fetchone()==(1,'1'),'preserve effective pinned draw on commit')
    db.close()
    # A valid external source is usable even when a same-name hot object is damaged.
    # A root hash does not prove completeness of referenced child bytes.
    good=b'exact checkpoint';expected=sha256(good).hexdigest()
    candidates=[('HOT',b'corrupt local'),('INTAKE',good)]
    verified=[name for name,blob in candidates if sha256(blob).hexdigest()==expected]
    must(verified==['INTAKE'],'fallback to verified bytes')
    must(candidates[0][1]==b'corrupt local','never overwrite prior without quarantined custody')
    children=[sha256(b'child-1').hexdigest(),sha256(b'child-2').hexdigest()]
    available={children[0]:b'child-1'}
    complete=lambda:all(h in available and sha256(available[h]).hexdigest()==h for h in children)
    must(not complete(),'missing child prevents closure')
    available[children[1]]=b'child-2';must(complete(),'verified children')
    del available[children[0]];must(not complete(),'stale continuation may not certify a lost child')
    return ['lease_busy','same_length_wrong_hash','changed_source','after_claim_restart','after_unlink_restart',
            'idempotent_retire','tail_rollback','tail_commit_with_pin','alternate_exact_source','child_closure_recheck']


if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__);cli.add_argument('--report',type=Path)
    args=cli.parse_args()
    print(json.dumps(dict(modelChecks=run_models(),source294=report294(args.report) if args.report else None,
                          scope='SQLITE_AND_FILESYSTEM_CONTRACT_MODEL_NOT_ANDROID_EXECUTION'),ensure_ascii=False,indent=2))
