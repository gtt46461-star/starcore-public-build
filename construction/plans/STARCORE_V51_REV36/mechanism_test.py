"""Offline counterexamples and integer checks, independent of production and permissions."""
import math,sqlite3,random
def net_pass(j,b):
    if type(j)!=int or type(b)!=int or not (j>=1 and 0<=b<=250):raise ValueError()
    return 100*j*(j+1)*sum(math.comb(250,i) for i in range(b,251))<=2**250
def run():
    if not __debug__:raise ValueError("enable assertions")
    # Minimal projection of the two tables in V51Repository. SELECTED has no cohort_id.
    c=sqlite3.connect(':memory:')
    c.executescript("""
      CREATE TABLE v51_issue_prediction(target_issue TEXT PRIMARY KEY, game_code TEXT, cohort_id TEXT);
      CREATE TABLE v51_selected_action(target_issue TEXT PRIMARY KEY,game_code TEXT,decision_action TEXT,settled INTEGER,result TEXT);
      INSERT INTO v51_issue_prediction VALUES('1','A','a'),('2','A','b'),('3','A','a'),('4','B','a');
      INSERT INTO v51_selected_action VALUES('1','A','BET',1,'LOSS'),('2','A','BET',1,'WIN'),('3','A','PASS',1,'WIN'),('4','B','BET',1,'WIN');
    """)
    wrong=c.execute("SELECT COUNT(*) FROM v51_selected_action WHERE settled=1 AND result='WIN'").fetchone()[0]
    stmt="""SELECT COUNT(s.target_issue),
    COALESCE(SUM(s.decision_action='BET'),0),
    COALESCE(SUM(s.decision_action='BET' AND s.settled=1),0),
    COALESCE(SUM(s.decision_action='BET' AND s.settled=1 AND s.result='WIN'),0)
    FROM v51_issue_prediction i LEFT JOIN v51_selected_action s
    ON s.target_issue=i.target_issue AND s.game_code=i.game_code
    WHERE i.game_code=? AND i.cohort_id=?"""
    assert wrong==3
    assert c.execute(stmt,('A','a')).fetchone()==(2,1,1,0)
    assert c.execute(stmt,('A','b')).fetchone()==(1,1,1,1)
    assert c.execute(stmt,('B','a')).fetchone()==(1,1,1,1)
    c.close()
    # Structural availability under a causal four-layer three-tap model.
    sources={31}
    for dilation in (1,2,4,8):
        sources={pos-dilation*k for pos in sources for k in (0,1,2)}
    assert sources==set(range(1,32)) and sources|{0}==set(range(32))
    # One-slot batches and a persisted cursor on restart.
    seen=[];cursor=0
    for batch in range(13):
        if batch==6:cursor=int(str(cursor))
        seen.append(cursor);cursor=(cursor+1)%13
    assert seen==list(range(13)) and cursor==0
    first=[next(i for i in range(251) if net_pass(j,i)) for j in (1,2,100)]
    assert first[0]<first[1]<first[2]
    rng=random.Random(422)
    decisions=sum(net_pass(1,sum(rng.getrandbits(1) for _ in range(250))) for _ in range(1000))
    print('REFERENCE_ONLY mixed scope raw=3 scoped=0 causal=31+1 schedule=13 cutoffs=',first,
          'null binomial only j=1 accepted out of 1000=',decisions)
if __name__=='__main__':run()
