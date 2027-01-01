"""Validate local work records and the bytes they cite. Never issues build or quality approval."""
import csv,hashlib,json,re,argparse,sys
from pathlib import Path
from report_check import need,parse,digest,word,count,Invalid
D=Path(__file__).resolve().parent
OK={'VERIFIED','REUSED_VERIFIED'}
STATES=OK|{'OPEN','FAILED','EXTERNAL_PENDING','IMPLEMENTED'}
def order():
    with (D/'orders.tsv').open(encoding='utf8',newline='') as f:
        return {r['id']:r['accept'].split()[0]for r in csv.DictReader(f,delimiter='\t')}
def checksum(p):
    with p.open('rb') as h:return hashlib.file_digest(h,'sha256').hexdigest()
def audit(folder,commit,tree,plan):
    folder=Path(folder).resolve()
    need(all(re.fullmatch('[0-9a-f]{40}',k) for k in (commit,tree,plan)),'BAD_PIN')
    with (folder/'orders.csv').open(encoding='utf8',newline='')as f:
        records=list(csv.DictReader(f))
    spec=order()
    need(list(spec)==[r['ticket']for r in records],'MISSING_OR_REORDERED')
    remaining={};validated=0
    for r in records:
        t,s=r['ticket'],r['status']
        need(s in STATES,t+' STATE')
        if s not in OK:
            if s in {'FAILED','EXTERNAL_PENDING'}:need(word(r['reason']) and word(r['next']),t+' REASON')
            remaining[t]=s
            continue
        need(not remaining,t+' DEPENDENCY_PENDING')
        need(r['appCommit']==commit and r['exitCode']=='0' and all(word(r[k]) for k in ('producer','consumer','test')),t+' HEADER')
        p=folder/spec[t]
        need(p.is_file() and not p.is_symlink() and checksum(p)==r['artifactSha256'],t+' RECEIPT_HASH')
        d=parse(p.read_bytes())
        need(isinstance(d,dict) and isinstance(d.get('_execution'),dict),t+' SCHEMA')
        e=d['_execution']
        for k,v in dict(ticket=t,planCommit=plan,appCommit=commit,appTree=tree,producer=r['producer'],consumer=r['consumer'],command=r['test']).items():
            need(e.get(k)==v,t+' '+k)
        need(count(e['tests']) and e['tests']>0 and count(e['exitCode']) and e['exitCode']==0 and count(e['skipped']) and e['skipped']==0,t+' TEST_COUNTS')
        need(all(word(e[k]) for k in ('counterexample','readback','rollback','sourceLocation')),t+' MISSING_DETAIL')
        artifacts=e['files']
        need(isinstance(artifacts,dict) and artifacts,t+' NO_FILES')
        for name,h in artifacts.items():
            file=(folder/name).resolve()
            need(digest(h) and folder in file.parents and not Path(name).is_absolute()
                 and file.is_file() and file!=p and file.stat().st_size>0 and checksum(file)==h,t+' EVIDENCE')
        validated+=1
    return dict(receipts=validated,outstanding=remaining,engineeringRecordsThroughS07=validated>=26,
                deliveryRecordsThroughS08=validated==28,authorizationVerified=False)
def main():
    ap=argparse.ArgumentParser()
    for k in ('folder','commit','tree','plan'):ap.add_argument(k)
    x=ap.parse_args()
    try:
        data=audit(x.folder,x.commit,x.tree,x.plan)
        print('RECORDS_ONLY',json.dumps(data))
        return 4 if data['outstanding'] else 0
    except (OSError,KeyError,TypeError,ValueError)as e:
        print('INVALID',str(e) if isinstance(e,Invalid) else type(e).__name__,file=sys.stderr)
        return 1
if __name__=='__main__':sys.exit(main())
