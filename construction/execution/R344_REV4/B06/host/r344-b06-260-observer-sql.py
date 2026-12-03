import tempfile,sqlite3,json,hashlib,re,sys
from pathlib import Path
app=Path('/workspace/r344-b06-cases')
p=app/'app/src/androidTest/java/com/ethk3/novaonepro/R344B06TrainingNativeTest.java'
code=p.read_text()
method=code.split('private static void observeProductionClaims',1)[1].split('private static void reportOwnerState',1)[0]
prefix=re.search(r'FIRST_CLAIM_KEY = "([^"]+)"',code)[1]
key="'"+prefix+"' || json_extract(NEW.state_value,'$.task')"
expr=method.split('tx.execSQL(',1)[1].split(');\n',1)[0]
tokens=re.findall(r'"(?:[^"\\]|\\.)*"|\bkey\b',expr)
sql=''.join(key if t=='key' else json.loads(t) for t in tokens)
assert sql.startswith('CREATE TEMP TRIGGER') and sql.endswith(' END')
primary='INSERT OR REPLACE INTO app_state(state_key,state_value,updated_at) VALUES (?,?,?)'
def fp(db):
    return hashlib.sha256(json.dumps(db.execute("SELECT type,name,tbl_name,sql FROM main.sqlite_master WHERE tbl_name='app_state' ORDER BY type,name").fetchall()).encode()).hexdigest()
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/'test.db';w=sqlite3.connect(path);r=sqlite3.connect(path)
    w.execute('PRAGMA journal_mode=WAL')
    w.execute('CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT NOT NULL,updated_at INTEGER NOT NULL)')
    w.commit()
    pre=fp(w);rev=w.execute('PRAGMA main.schema_version').fetchone()[0]
    with w:w.execute("CREATE TRIGGER previous_observer AFTER INSERT ON app_state BEGIN SELECT 1; END")
    assert fp(w)!=pre
    with w:w.execute('DROP TRIGGER previous_observer')
    assert fp(w)==pre
    rev=w.execute('PRAGMA main.schema_version').fetchone()[0]
    with w:w.execute(sql)
    assert w.execute('PRAGMA main.schema_version').fetchone()[0]==rev and fp(w)==fp(r)==pre
    assert w.execute("SELECT COUNT(*) FROM sqlite_temp_master WHERE type='trigger'").fetchone()[0]==1
    assert r.execute("SELECT COUNT(*) FROM sqlite_temp_master WHERE type='trigger'").fetchone()[0]==0
    def publish(task,fence):
        w.execute(primary,('r344_development_claim',json.dumps(dict(task=task,fence=fence)),1))
    def get(task):
        raw=r.execute('SELECT state_value FROM app_state WHERE state_key=?',(prefix+task,)).fetchone()
        return json.loads(raw[0]) if raw else None
    publish('alpha',1);assert get('alpha') is None;w.rollback();assert get('alpha') is None
    with w:publish('alpha',1)
    assert get('alpha')['fence']==1
    with w:publish('alpha',2);publish('beta',1)
    assert get('alpha')['fence']==get('beta')['fence']==1
    w.close();r.close();r=sqlite3.connect(path)
    assert fp(r)==pre and get('alpha')['fence']==1 and get('beta')['fence']==1 and not r.execute('SELECT * FROM sqlite_temp_master').fetchall()
    r.close()
print(json.dumps(dict(scope='HOST_SQLITE_OBSERVER_REGRESSION',sqlite=sqlite3.sqlite_version,sourceFileSha256=hashlib.sha256(p.read_bytes()).hexdigest(),sql=sql,fingerprintBefore=pre,fingerprintAfterReopen=pre,mainRevisionPreserved=rev,oldMainTriggerChangedFingerprint=True,readerNeverSawTempTrigger=True,rolledBackClaimRead=None,durableFirstFences={'alpha':1,'beta':1},reopenTempObjects=0),indent=2))
