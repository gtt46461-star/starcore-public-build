"""Exercise the current recovery owner's admission SQL against isolated historical rows."""
from pathlib import Path
import hashlib
import json
import re
import sqlite3
import subprocess
import sys

app = Path('/workspace/r344-b06-cases')
sys.path.insert(0, str(app/'tools/r344'))
import b06_training_cases as archive

sha = subprocess.check_output(['git', '-C', str(app), 'rev-parse', 'HEAD'], text=True).strip()
assert sha == '4df2d269f794f9c53a98852cf75c3d4f57fe1b10'
path = 'app/src/main/java/com/ethk3/novaonepro/r952/TrainingRecoveryR343.java'
java = subprocess.check_output(['git','-C',str(app),'show',sha+':'+path], text=True)
method = java.split('private static String[] read(', 1)[1].split('/**', 1)[0]
sql = method.split('db.rawQuery("',1)[1].split('",new String[]{id}',1)[0]
table = re.search(r'String TABLE="([^"]+)"', java)[1]
sql = sql.replace('"+TABLE+"', table)
assert '"' not in sql and sql.count('?') == 1
new, report, _ = archive.diagnostic(Path('/tmp/r344-b06-report220-original.zip'), archive.REPORT_220)
task_table = 'v57_research_task_r967'
task = archive.exact_row(new, task_table, 'task_id', archive.RULE_TASK)
candidate = task['candidate_id']
db = sqlite3.connect(':memory:')
for name, row in [(task_table, task), ('r952_candidate',archive.exact_row(new,'r952_candidate','candidate_id', candidate)),
                  ('research_action_v2',archive.exact_row(new,'research_action_v2','action_id', task['authority_ref'])),
                  ('research_training_protocol_v2',archive.exact_row(new,'research_training_protocol_v2','protocol_hash', task['stream_seq'])),
                  ('research_training_input_v2',archive.exact_row(new,'research_training_input_v2','input_hash', task['input_hash']))]:
    assert all(re.fullmatch('[a-zA-Z0-9_]+',c) for c in row)
    db.execute('CREATE TABLE '+name+' ('+', '.join('"'+c+'" TEXT' for c in row)+')')
    db.execute('INSERT INTO '+name+' VALUES ('+','.join('?' for c in row)+')',tuple(row.values()))
for name,col in [(table,'failed_task_id'),('r952_artifact','candidate_id'),('r952_learning_cursor','consumer_id')]:
    db.execute('CREATE TABLE '+name+' ('+col+' TEXT)')
db.commit()
def eligible():
    return db.execute(sql,(archive.RULE_TASK,)).fetchall()
original = eligible()
assert len(original)==1 and len(original[0])==22 and original[0][8]==task['cursor']
mutations = [
    ('existingArtifact','INSERT INTO r952_artifact VALUES (?)',(candidate,)),
    ('existingLearningCursor','INSERT INTO r952_learning_cursor VALUES (?)',('R952:'+candidate,)),
    ('priorFuture','UPDATE r952_candidate SET future_n=1 WHERE candidate_id=?',(candidate,)),
    ('priorRealAuthority','UPDATE r952_candidate SET may_create_real=1 WHERE candidate_id=?',(candidate,)),
    ('existingRecovery','INSERT INTO '+table+' VALUES (?)',(archive.RULE_TASK,)),
    ('anotherTrainingTask','INSERT INTO '+task_table+'(task_id,candidate_id,kind) VALUES(?,?,?)',('scoped-other-training',candidate,'TRAIN_CANDIDATE')),
    ('anotherFreezeTask','INSERT INTO '+task_table+'(task_id,candidate_id,kind) VALUES(?,?,?)',('scoped-other-freeze',candidate,'FREEZE_CANDIDATE'))
]
outcomes = []
for name, statement, args in mutations:
    db.execute('SAVEPOINT challenged')
    changed = db.execute(statement, args).rowcount
    found = eligible()
    assert changed==1 and not found
    db.execute('ROLLBACK TO challenged')
    db.execute('RELEASE challenged')
    assert eligible()==original
    outcomes.append(dict(challenge=name, affected=changed, admittedAfterChange=len(found), admittedAfterRollback=len(original)))
print(json.dumps(dict(sourceCommit=sha, file=path, method='read', execution='Host SQLite admission query from the exact source; isolated historical projection', sqlSha256=hashlib.sha256(sql.encode()).hexdigest(), sqlite=sqlite3.sqlite_version, report220=report['archive'], task=archive.RULE_TASK, observed=outcomes), indent=2))
