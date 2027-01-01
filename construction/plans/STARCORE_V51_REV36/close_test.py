"""Synthetic records, no approval or production artifacts."""
from close_check import *
import tempfile
def main():
    if not __debug__:raise RuntimeError('enable assertions')
    c,t,a='1'*40,'2'*40,'3'*40
    with tempfile.TemporaryDirectory()as tmp:
        root=Path(tmp)
        header='ticket status appCommit test exitCode producer consumer artifactSha256 reason next'.split()
        rows=[]
        def save():
            with (root/'orders.csv').open('w',newline='')as f:
                w=csv.writer(f);w.writerow(header);w.writerows(rows)
        def test():save();return audit(root,c,t,a)
        def reject():
            try:test()
            except Invalid:return
            raise AssertionError('inconsistent record accepted')
        for k,f in order().items():
            log=root/(k+'.fixture')
            log.write_text('fixture '+k)
            e=dict(ticket=k,planCommit=a,appCommit=c,appTree=t,producer='p',consumer='c',command='test',tests=1,
                   skipped=0,exitCode=0,counterexample='bad',readback='fixture',rollback='fixture',
                   sourceLocation='fixture',files={log.name:checksum(log)})
            path=root/f;path.write_text(json.dumps(dict(_execution=e)))
            rows.append([k,'VERIFIED',c,'test',0,'p','c',checksum(path),'',''])
        assert test()['receipts']==28
        rows[0][1]='OPEN';reject();rows[0][1]='VERIFIED'
        rows[-1][1]='EXTERNAL_PENDING';reject()
        rows[-1][-2:]=['missing','resume']
        assert test()['receipts']==27
        rows[-1][1]='VERIFIED'
        e['tests']=0;path.write_text(json.dumps(dict(_execution=e)))
        rows[-1][7]=checksum(path);reject()
        e['tests']=1;path.write_text(json.dumps(dict(_execution=e)))
        rows[-1][7]=checksum(path);log.write_text('changed');reject()
        print('WORK RECORD FIXTURES OK, including zero tests and changed files')
if __name__=='__main__':main()
