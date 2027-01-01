"""Reference only. No network or phone required."""
from pathlib import Path
import sqlite3,tempfile,itertools
SQL=Path(__file__).with_name('ledger.sql').read_text(encoding='utf-8')
def run():
    if not __debug__: raise SystemExit('run without -O')
    with tempfile.TemporaryDirectory() as td:
        f=Path(td)/'fixture.sqlite'
        con=sqlite3.connect(f)
        con.executescript(SQL)
        con.executescript(SQL)
        c=con.execute
        def reject(stmt,args=()):
            try: c(stmt,args)
            except sqlite3.IntegrityError: return
            raise AssertionError(stmt)
        create="INSERT INTO v51r36_scope VALUES('S','G','P','src',1,'h',?)"
        reject(create,('FORMAL',))
        c(create,('FIXTURE',))
        insert="INSERT INTO v51r36_form VALUES(?,'S','A','B',?,?,?,'seed',?)"
        c(insert,('p',0,None,None,'P'))
        reject(insert,('bad',1,'missing',None,'BAD'))
        c(insert,('c',1,'p',None,'C'))
        reject(insert,('bad',2,'p','p','BAD'))
        c(insert,('d',2,'p','c','D'))
        choice="INSERT INTO v51r36_choice VALUES('S',?,'old','p','fp',?,?,?,?, 'ISSUE',?,?, 'valid')"
        def row(mask=7,latest=9):return (1,8,latest,10,10,1,mask)
        reject(choice,row(7,10))
        reject(choice,row(3))
        reject(choice,row(None))
        c(choice,row())
        reject(choice,row())
        reject("UPDATE v51r36_choice SET mask=14")
        masks=[sum(1<<v for v in a) for a in itertools.combinations(range(10),3)]
        codes=set()
        for p in range(10):
            for j,m in enumerate(masks):
                idx=120*p+j
                c(choice,(2+idx,8,9,10,10,p+1,m))
                raw=p*1024+m
                original=raw+1024
                assert (raw>>10,raw&1023)==(p,m)
                assert ((original>>10)-1,original&1023)==(p,m)
                card=idx+1
                assert ((card-1)//120,masks[(card-1)%120])==(p,m)
                codes.add((idx,card,original,raw))
        assert len(codes)==1200 and all(len({r[idx] for r in codes})==1200 for idx in range(4))
        reject("UPDATE v51r36_form SET generation=2 WHERE id='p'")
        reject("INSERT OR REPLACE INTO v51r36_choice SELECT * FROM v51r36_choice WHERE seq=1")
        reject("DELETE FROM v51r36_choice WHERE seq=1")
        reject(insert,('z',3,'p',None,'Z'))
        c("INSERT INTO v51r36_pointer VALUES('S','m','old',0)")
        con.commit()
        log="INSERT INTO v51r36_delta VALUES('S',1,'old',0,'m','ONE','id','h',?,12,'old','new')"
        reject(log,(10,))
        update="UPDATE v51r36_pointer SET version='new',generation=1 WHERE scope='S' AND consumer='m' AND version='old'"
        c(log,(11,))
        assert c(update).rowcount==1
        con.close()  # no commit
        con=sqlite3.connect(f)
        c=con.execute
        c("PRAGMA foreign_keys=ON")
        assert c('SELECT count(*) FROM v51r36_delta').fetchone()==(0,)
        assert c('SELECT version FROM v51r36_pointer').fetchone()==('old',)
        with con:
            c(log,(11,))
            assert c(update).rowcount==1
        reject(log,(11,))
        assert c(update).rowcount==0
        reject("UPDATE v51r36_delta SET outcome_hash='changed'")
        reject("DELETE FROM v51r36_delta")
        assert c('PRAGMA foreign_key_check').fetchall()==[]
        assert c('PRAGMA quick_check').fetchone()==('ok',)
        con.close()
    print('OK SQL references, 1200 distinct tickets, lineage, cutoff, stale replay, rollback')
if __name__=='__main__':run()
