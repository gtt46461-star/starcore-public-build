"""Small fixture. This is not a new Android writer or an app migration."""
from pathlib import Path
import json,sqlite3
def replay():
    stmt=Path(__file__).with_suffix('.sql').read_text()
    db=sqlite3.connect(':memory:')
    db.executescript('''
    CREATE TABLE changes(seq INTEGER PRIMARY KEY AUTOINCREMENT,scope TEXT,kind TEXT,subject TEXT,
       family TEXT,source_issue INTEGER,available_issue INTEGER,state TEXT,
       CHECK (source_issue<=available_issue));
    CREATE INDEX by_subject ON changes(scope,kind,subject,seq);
    ''')
    def add(k,id,src,vis,state,scope='A'):
        db.execute('INSERT INTO changes(scope,kind,subject,family,source_issue,available_issue,state) VALUES(?,?,?,?,?,?,?)',
                   (scope,k,id,'F',src,vis,state))
    def counts(upper,cut):
        return [db.execute(stmt,dict(kind=k,scope='A',lower=100,upper=upper,cut=cut,family='F')).fetchone()[0] for k in ('ACTION','CANDIDATE')]
    for i in (1,2,3):add('ACTION',i,100+i,100+i,'NO_OP')
    add('CANDIDATE',1,104,104,'AVAILABLE')
    original=counts(104,4)
    add('ACTION',1,101,105,'CONFIRMED')
    add('CANDIDATE',1,104,105,'RETIRED')
    add('ACTION',9,101,104,'NO_OP','B')
    late=counts(104,7)
    add('ACTION',4,104,104,'NO_OP')
    pinned=counts(104,4)
    refreshed=counts(104,8)
    nextwindow=counts(105,8)
    db.close()
    if not (original==late==pinned==[3,1] and refreshed==[4,1] and nextwindow==[3,0]):raise ValueError('as-of drift')
    return dict(original=original,afterLaterVerdict=late,backfillAtPinnedCut=pinned,refreshed=refreshed,nextWindow=nextwindow)
if __name__=='__main__':print(json.dumps(replay(),sort_keys=True))
