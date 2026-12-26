"""Executable migration and journal contract tests, host Python 3 + sqlite3 only."""
from pathlib import Path
from datetime import date
import os, sqlite3, subprocess, sys, tempfile
HERE=Path(__file__).resolve().parent
SQL=(HERE/'schema.sql').read_text(encoding='utf8')
G,H='SIM','ALT'
I,N='204002291440','204003010001'
T=(date(2040,3,1)-date(1970,1,1)).days*86400000+3000
P=T-60000
E,B='EARLY','BACKGROUND'
A,Z='123456789A','213456789A'
checks=0
def ok(x):
 global checks
 if not x:raise AssertionError('check '+str(checks+1))
 checks+=1
def connect(path):
 c=sqlite3.connect(path,timeout=2,isolation_level=None)
 c.execute('PRAGMA foreign_keys=ON');c.execute('PRAGMA recursive_triggers=ON')
 c.execute('PRAGMA journal_mode=WAL');c.execute('PRAGMA synchronous=FULL')
 return c
def install(c):
 c.executescript('BEGIN IMMEDIATE;\n'+SQL+'\nCOMMIT;')
def get(c,s,args=()):return c.execute(s,args).fetchall()
tables={'plan':2,'frame':3,'end':3,'receipt':2,'learn':2}
def insert(c,t,row,verb='INSERT'):
 if t not in tables or verb not in ['INSERT','INSERT OR REPLACE']:raise ValueError(t)
 c.execute(verb+' INTO s35_'+t+' VALUES('+','.join('?'for _ in row)+')',row)
def emit(c,t,row):
 """Replaying an identical event is a no-op. A conflicting event never overwrites."""
 c.execute('BEGIN IMMEDIATE')
 try:
  n=tables[t];where='game=? AND issue=?'+(' AND lane=?' if n==3 else '')
  existing=get(c,'SELECT * FROM s35_'+t+' WHERE '+where,row[:n])
  if existing:
   if existing!=[row]:raise ValueError('conflict')
  else:insert(c,t,row)
  c.execute('COMMIT')
  return not existing
 except BaseException:
  c.execute('ROLLBACK');raise
def reject(fn):
 try:fn()
 except (sqlite3.IntegrityError,ValueError):ok(True);return
 raise AssertionError('rejected event was accepted')
def recover(c,game,now):
 """Seal expired slots with MISSED at boot time, without retroactive outputs."""
 c.execute('BEGIN IMMEDIATE')
 try:
  count=0
  for lane,margin in [(E,55000),(B,5000)]:
   docs=get(c,'SELECT issue FROM s35_plan p WHERE p.game=? AND p.due-?<? AND NOT EXISTS(SELECT 1 FROM s35_end x WHERE x.game=p.game AND x.issue=p.issue AND x.lane=?) ORDER BY due',(game,margin,now,lane))
   for issue, in docs:
    insert(c,'end',(game,issue,lane,now,'MISSED',0,0,0,0));count+=1
  c.execute('COMMIT');return count
 except BaseException:
  c.execute('ROLLBACK');raise
def pending(c,g,at):
 return get(c,'SELECT issue,lane,state,depth24_review,mode,real_allowed FROM s35_pending WHERE game=? AND received<? AND at<? ORDER BY received,issue',(g,at,at))
def learn(c,at):
 return emit(c,'learn',(G,I,E,at,'seed','v1',b'state1'))
def crash(path,commit):
 # Purposefully terminate only this temporary subprocess, without close()/finally.
 c=connect(path);c.execute('BEGIN IMMEDIATE')
 insert(c,'learn',(G,I,E,T+101,'seed','v1',b'state1'))
 if commit:c.execute('COMMIT')
 os._exit(73)
def run(path):
 c=connect(path)
 c.executescript("PRAGMA user_version=36; CREATE TABLE old_report(id INTEGER PRIMARY KEY, body TEXT);INSERT INTO old_report VALUES(1,'original');")
 old=get(c,"SELECT sql FROM sqlite_master WHERE name='old_report'")
 install(c);install(c)
 ok(get(c,"SELECT sql FROM sqlite_master WHERE name='old_report'")==old)
 ok(get(c,'PRAGMA user_version')==[(36,)])
 plan=(G,I,T,P,'SHADOW_ONLY')
 bad=lambda tab,row:reject(lambda:insert(c,tab,row))
 bad('plan',(G,I,T,P,'BET'))
 bad('plan',(G,I,T+1,P,'SHADOW_ONLY'))
 bad('plan',(G,I,T,P+4001,'SHADOW_ONLY'))
 bad('plan',(G,'204002301440',T,P,'SHADOW_ONLY'))
 ok(emit(c,'plan',plan));ok(not emit(c,'plan',plan))
 ok(emit(c,'plan',(H,I,T,P,'SHADOW_ONLY')))
 a=(G,I,E,P+5000,'SHADOW',1,1,2,3)
 bad('end',a)
 fr=(G,I,E,P+4000,P+100,P+3999,P,P,24,'in1','seed')
 for j,val in [(3,P+4001),(4,P-1),(5,P+4000),(6,P+1),(7,P+4000),(8,11),(8,5001),(10,'other')]:
  bad('frame',fr[:j]+(val,)+fr[j+1:])
 ok(emit(c,'frame',fr));ok(not emit(c,'frame',fr))
 c.close();c=connect(path)
 ok(recover(c,G,P+5000)==0)
 bad('end',a[:3]+(P+5001,)+a[4:])
 bad('end',a[:4]+('BET',)+a[5:])
 bad('end',a[:4]+('MISSED',0,0,0,0))
 bad('end',a[:-1]+(2,))
 ok(emit(c,'end',a));ok(not emit(c,'end',a))
 reject(lambda:insert(c,'end',a[:-1]+(4,),'INSERT OR REPLACE'))
 reject(lambda:emit(c,'end',a[:-1]+(4,)))
 bg=(G,I,B,T-5000,P+100,T-5001,P,P,240,'in2','seed')
 bad('frame',bg[:4]+(P+101,)+bg[5:])
 bad('frame',bg[:5]+(T-5000,)+bg[6:])
 ok(emit(c,'frame',bg));bad('end',(G,I,B,T-4999,'PASS',0,0,0,0))
 ok(emit(c,'end',(G,I,B,T-5000,'SHADOW',4,2,5,6)))
 ok(get(c,'SELECT lane,depth24_review,real_allowed FROM s35_selected')==[(E,1,0)])
 ok(emit(c,'plan',(G,N,T+60000,T,'SHADOW_ONLY')))
 for at,first,res in [(T,T-1,A),(T,T+1,A),(T,T,'123456781A'),(T,T,'1234567890')]:
  bad('receipt',(G,I,at,first,res))
 label=(G,I,T+100,T+30,A)
 ok(emit(c,'receipt',label));ok(not emit(c,'receipt',label))
 reject(lambda:emit(c,'receipt',label[:-1]+(Z,)))
 reject(lambda:insert(c,'receipt',label[:-1]+(Z,),'INSERT OR REPLACE'))
 ok(not pending(c,G,T+100));ok(not pending(c,H,T+101))
 one=[(I,E,'SHADOW',1,'SHADOW_ONLY',0)]
 ok(pending(c,G,T+101)==one)
 bad('learn',(G,I,B,T+101,'seed','v1',b'x'))
 bad('learn',(G,I,E,T+101,'old','v1',b'x'))
 bad('learn',(G,I,E,T+101,'seed','v1',b''))
 reject(lambda:learn(c,T+100))
 c.close()
 for code in ('rollback','commit'):
  rc=subprocess.run([sys.executable,'-B',str(Path(__file__).resolve()),code,str(path)]).returncode
  ok(rc==73);c=connect(path)
  ok(pending(c,G,T+101)==(one if code=='rollback' else []))
  ok(get(c,'SELECT version,checkpoint FROM s35_learn')==([]if code=='rollback'else [('v1',b'state1')]))
  c.close()
 c=connect(path);ok(not learn(c,T+101));bad('learn',(G,I,E,T+102,'v1','v2',b'x'))
 for t in tables:
  reject(lambda:c.execute('UPDATE s35_'+t+' SET at=at+1'))
  reject(lambda:c.execute('DELETE FROM s35_'+t))
 ok(recover(c,G,T+5001)==1);ok(recover(c,G,T+5001)==0)
 bad('end',(G,N,E,T+5000,'SHADOW',4,1,2,3))
 fn=(G,N,B,T+53000,T+30,T+31,T+100,T+101,12,'in3','v1')
 for j,v in [(4,T+20),(6,T+99),(7,T+100),(10,'seed')]:
  bad('frame',fn[:j]+(v,)+fn[j+1:])
 ok(emit(c,'frame',fn));ok(emit(c,'end',(G,N,B,T+54000,'PASS',0,0,0,0)))
 ok(emit(c,'receipt',(G,N,T+60100,T+60090,A)))
 ok(pending(c,G,T+60101)==[(N,B,'PASS',0,'SHADOW_ONLY',0)])
 ok(emit(c,'learn',(G,N,B,T+60101,'v1','v2',b'state2')))
 ok(emit(c,'frame',(H,)+fr[1:8]+(23,)+fr[9:]))
 ok(emit(c,'end',(H,)+a[1:]));ok(recover(c,H,T)==1)
 ok(emit(c,'receipt',(H,I,T+100,T+30,Z)))
 ok(pending(c,H,T+101)==[(I,E,'SHADOW',0,'SHADOW_ONLY',0)])
 ok(emit(c,'learn',(H,I,E,T+101,'seed','v1',b'other')))
 ok(get(c,'SELECT count(*),sum(real_allowed),sum(depth24_review) FROM s35_selected')==[(3,0,1)])
 ok(get(c,'SELECT count(*) FROM s35_learn')==[(3,)])
 ok(get(c,'SELECT * FROM old_report')==[(1,'original')])
 ok(get(c,'PRAGMA foreign_key_check')==[]);ok(get(c,'PRAGMA integrity_check')==[('ok',)])
 c.close()
 print('s35 SHADOW_ONLY | SQLite '+sqlite3.sqlite_version+' | '+str(checks)+' checks | WAL crash before/after commit OK')
if __name__=='__main__':
 if len(sys.argv)==1:
  with tempfile.TemporaryDirectory() as tmp:run(Path(tmp)/'temporary.sqlite')
 elif len(sys.argv)==3 and sys.argv[1] in ('rollback','commit'):crash(sys.argv[2],sys.argv[1]=='commit')
 else:raise ValueError('run without arguments')
