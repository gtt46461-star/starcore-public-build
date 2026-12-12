"""Host-only counterexamples using unmodified Java metrics and SQLite query results."""
from pathlib import Path as P
import argparse,hashlib,json,re,shutil,sqlite3,subprocess,tempfile
D=P(__file__).resolve().parent
J=P('app/src/main/java/com/ethk3/novaonepro')
V=J/'strategyv2'
def need(test,msg):
 if not test:raise AssertionError(msg)
def load(tree,k):return (tree/V/(k+'.java')).read_text()
def original(tree):
 x=load(tree,'LiveShadowsR27')
 return x[x.index('    static double[] blocks('):x.index('    // ---------------------------------------------------------------- semantic ABI')]
def setup(root,tree):
 java=shutil.which('java')
 need(java,'JDK required')
 for name in ('StatsR27','SequentialQualificationR27','CertificateGateR27','JsonR27'):
  (root/(name+'.java')).write_text(load(tree,name))
 config=(tree/J/'AppConfig.java').read_text()
 (root/'AppConfig.java').write_text('package com.ethk3.novaonepro; public class AppConfig {\n'+''.join(re.search('public static final double '+k+' = [^;]+;',config)[0] for k in ('WIN_NET_PROFIT','MISS_LOSS'))+'}\n')
 (root/'Probe.java').write_text((D/'Probe.java.in').read_text().replace('@ORIGINAL@',original(tree)))
 subprocess.run([java,'-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-proc:none','-d','.',*sorted(f.name for f in root.glob('*.java'))],cwd=root,check=True)
def fixture(tree,name):
 db=sqlite3.connect(':memory:')
 for k,table in [('SchemaR27','r27_live_frozen'),('QualificationInboxR29','r29_qual_receipt'),('QualificationInboxR29','r29_qual_calendar')]:
  db.execute(re.search(r'CREATE TABLE IF NOT EXISTS '+table+r'\([^"]+\)',load(tree,k))[0])
 db.execute('CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)')
 for policy in 'pab':
  db.execute('INSERT INTO r29_qual_calendar VALUES(?,?,?,?)',(policy,700,1,'REGISTERED_BEFORE_FUTURE'))
 for o in range(700,950):
  issue='20200101%04d'%o
  db.execute('INSERT INTO draws(issue,dirty,n1) VALUES(?,0,1)',(issue,))
  for policy in 'pab':
   hit=int(o%2==0) if policy=='p' else int(o%(5 if policy=='a' else 6)==1)
   if policy=='p' and name in ('pre','weak') and o<720:hit=int(o%4==0)
   if policy=='p' and name in ('post','run7') and o>=943:hit=0
   if policy=='p' and name=='run6' and o>=943:hit=0 if o>=944 else 1
   if name=='sparse' and policy=='a' and o not in (700,702):continue
   nums=(1+3*(1-hit),2+3*(1-hit),3+3*(1-hit))
   predraw=o*60000
   digest=hashlib.sha256(('R29_QUAL|%s|%d|%s|ACT|%d,%d,%d|1|%d'%(policy,o,issue,*nums,hit)).encode()).hexdigest()
   db.execute("INSERT INTO r27_live_frozen VALUES(?,?,?,1,zeroblob(80),?,?,?,1,'FROZEN',?,?,?,?)",(policy,o,issue,*nums,predraw-5000,predraw,hit,predraw+1))
   db.execute("INSERT INTO r29_qual_receipt VALUES(?,?,?,1,?,?,?,'FIXTURE',?)",(policy,o,issue,hit,hit-.3,digest,predraw+1))
 if name in ('pre','post'):
  o=699 if name=='pre' else 1670
  db.execute("INSERT INTO r27_live_frozen VALUES('p',?,?,1,zeroblob(80),1,2,3,1,'FROZEN',1,5001,1,5002)",(o,'20200101%04d'%o))
 changes={
 'late':"UPDATE r27_live_frozen SET frozen_at=deadline_at-4999 WHERE policy_hash='a' AND target_ordinal=702",
 'wrongIssue':"UPDATE r27_live_frozen SET target_issue='202001010708' WHERE policy_hash='b' AND target_ordinal=702",
 'gap':"DELETE FROM r29_qual_receipt WHERE experiment_id='p' AND target_ordinal=708",
 'ctrlGap':"DELETE FROM r29_qual_receipt WHERE experiment_id='b' AND target_ordinal=708",
 'old':"UPDATE r29_qual_calendar SET origin='LEGACY_FIRST_FREEZE_LOWER_BOUND' WHERE experiment_id='a'",
 'missed':"UPDATE r27_live_frozen SET status='DEADLINE_MISSED',act=0,hit=0 WHERE policy_hash='b' AND target_ordinal=701",
 'flip':"UPDATE r27_live_frozen SET hit=1-hit WHERE policy_hash='p' AND target_ordinal IN (734,735)",
 'digest':"UPDATE r29_qual_receipt SET digest='changed' WHERE experiment_id='p' AND target_ordinal=722",
 'lateStart':"UPDATE r29_qual_calendar SET first_ordinal=707 WHERE experiment_id='b'",
 'hold':"UPDATE r27_live_frozen SET status='ABSTAIN_SET_SUPPORT',act=0,hit=0 WHERE policy_hash='b' AND target_ordinal=702"}
 if name in changes:db.execute(changes[name])
 if name=='hold':
  digest=hashlib.sha256(b'R29_QUAL|b|702|202001010702|NO_ACT').hexdigest()
  db.execute("UPDATE r29_qual_receipt SET act=0,hit=-1,u=0,digest=? WHERE experiment_id='b' AND target_ordinal=702",(digest,))
 return db

def audit(db):
 # Narrow audit of paired support, never a certificate. Fixtures use position one and a single day.
 problems=set()
 for policy in 'pab':
  first,at,origin=db.execute('SELECT first_ordinal,registered_at,origin FROM r29_qual_calendar WHERE experiment_id=?',(policy,)).fetchone()
  if origin!='REGISTERED_BEFORE_FUTURE' or first>700:problems.add('CALENDAR')
  if db.execute('SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND hit>=0 AND target_ordinal NOT BETWEEN 700 AND 949',(policy,)).fetchone() and policy=='p':problems.add('OUTSIDE_PREFIX')
  rows=db.execute("""SELECT f.target_ordinal,f.target_issue,f.status,f.frozen_at,f.deadline_at,
    f.act,f.hit,f.n1,f.n2,f.n3,r.act,r.hit,r.u,r.target_issue,r.digest,d.n1
    FROM r27_live_frozen f LEFT JOIN r29_qual_receipt r ON f.policy_hash=r.experiment_id AND f.target_ordinal=r.target_ordinal
    LEFT JOIN draws d ON f.target_issue=d.issue AND d.dirty=0 AND f.position=1
    WHERE f.policy_hash=? AND f.target_ordinal BETWEEN 700 AND 949 ORDER BY f.target_ordinal""",(policy,)).fetchall()
  if [x[0] for x in rows]!=list(range(700,950)):problems.add('INCOMPLETE_FREEZE')
  for o,issue,status,frozen,deadline,act,hit,a,b,c,ra,rh,u,ri,digest,actual in rows:
   if ri is None:problems.add('MISSING_RECEIPT');continue
   if ri!=issue or issue!='20200101%04d'%o:problems.add('ISSUE');continue
   if not (at<frozen<=deadline-5000):problems.add('LATE')
   if (status,act) not in [('FROZEN',0),('FROZEN',1),('ABSTAIN_SET_SUPPORT',0)]:problems.add('INVALID_FREEZE');continue
   if act and (actual is None or len({a,b,c})!=3 or not 1<=min(a,b,c)<=max(a,b,c)<=10 or hit!=int(actual in (a,b,c))):problems.add('DRAW_CONFLICT')
   if ra!=act or rh!=(hit if act else -1) or u!=(hit-.3 if act else 0):problems.add('RECEIPT_CONFLICT')
   score='ACT|%d,%d,%d|%d|%d'%(a,b,c,actual,hit) if act else 'NO_ACT'
   expected=hashlib.sha256(('R29_QUAL|%s|%d|%s|%s'%(policy,o,issue,score)).encode()).hexdigest()
   if expected!=digest:problems.add('DIGEST')
 return sorted(problems)
def main(a):
 trees=[a.source.resolve(),a.candidate.resolve()]
 need(original(trees[0])==original(trees[1]),'blocks or paired changed')
 for tree in trees:
  live=load(tree,'LiveShadowsR27')
  need('double[] blocks = blocks(w.ro, s.id)' in live and 'paired(w.ro, s.id, i00)' in live and 'paired(w.ro, s.id, nul)' in live,'source metrics')
  need('CertificateGateR27.evaluate(evidence)' in load(tree,'MainlineFreezeProofR31'),'reader')
  need('committed.size()' in live and 'committed.add(e)' in live,'cache')
 counts={x['table']:x['rows'] for x in json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_bytes())['tables'] if x['table'] in ['r27_live_frozen','r27_certificate','r29_qual_receipt','r31_mainline_freeze','r31_mainline_choice','trades']}
 need(len(counts)==6 and counts.pop('r31_mainline_choice')==1028 and not any(counts.values()),'field scope')
 need((a.plan/'quality'/'quality.patch').exists(),'plan')
 tree=trees[1]
 cases='ok sparse late wrongIssue missed gap ctrlGap old lateStart digest flip weak pre run6 run7 post hold'.split()
 rawSQL=re.findall(r'db.rawQuery\("([^"]+)"',original(tree))
 need(len(rawSQL)==2,'SQL')
 tests={}
 with tempfile.TemporaryDirectory() as tmp:
  root=P(tmp);setup(root,tree)
  for name in cases:
   db=fixture(tree,name);folder=root/name;folder.mkdir()
   item=tests[name]={'supportProblems':audit(db)}
   for key in ('blocks','a','b'):
    rows=db.execute(rawSQL[0],('p',)) if key=='blocks' else db.execute(rawSQL[1],(key,'p'))
    data=list(rows)
    (folder/key).write_text(''.join('\t'.join(map(str,row))+'\n' for row in data))
    item[key+'Rows']=len(data)
   db.close()
  data=json.loads(subprocess.check_output(['java','-cp','.','com.ethk3.novaonepro.strategyv2.Probe',*cases],cwd=root))
  for key in cases:
   need(bool(tests[key]['supportProblems'])==(key not in ('ok','weak','run6','run7','hold')),key)
   tests[key]['v1Local']=data[key]
  need(tests['sparse']['aRows']==2 and data['sparse']['betterThanI00']==[1.0,'PASS'],'two pairs')
  for bad,altered,k in [('weak','pre','worst720Block>=0.26'),('run7','post','losingStreak<=6')]:
   need(data[bad][k][1]=='FAIL' and data[altered][k][1]=='PASS',k)
  need(data['run6']['losingStreak<=6']==[6,'PASS'],'loss edge')
  for key in set(cases)-{'weak','run7'}:need(all(row[1]=='PASS' for row in data[key].values()),key)
  more=patchtest(a,root,cases,tests)
 return dict(scope='HOST_SQLITE_ORIGINAL_JAVA_SUBGATES_ONLY',fieldRows={**counts,'r31_mainline_choice':1028},caseCount=len(cases),results=tests,**more)
def patchtest(a,root,cases,tests):
 work=root/'trial'
 (work/V).mkdir(parents=True)
 for k in ['LiveShadowsR27','MainlineFreezeProofR31']:
  (work/V/(k+'.java')).write_text(load(a.candidate,k))
 subprocess.run(['git','apply','--whitespace=error',str(D/'quality.patch')],cwd=work,check=True)
 live=load(work,'LiveShadowsR27');proof=load(work,'MainlineFreezeProofR31')
 need('if(reason!=null){issued=false;' in live and 'PairedSupportR27.check(w.ro' in live and 'PairedSupportR27.current(db,choice.policyHash' in proof,'wiring')
 need('distinctExecutablePolicyTexts' in live and 'executableByExperiment.put(s.id,s.spec.policyHash())' in live,'distinct')
 src=load(work,'PairedSupportR27')
 sql=''.join(re.findall('"([^"]+)"',src.split('String SQL=')[1].split(';')[0]))
 (root/'PairedSupportR27.java').write_text(re.sub(r'^import (android\.|com\.ethk3\.).*$', '',src,flags=re.M))
 qual=load(a.candidate,'QualificationInboxR29')
 row=qual[qual.index('public static final class Row {'):qual.index('public static final class Consumed')]
 digest=qual[qual.index('public static String digest(String experiment'):qual.index('/** Pure decision: applies rows')]
 distinct=live.split('Map<String,Object> saved=new LinkedHashMap<>(m);')[1].split('db.execSQL("INSERT OR REPLACE INTO r27_chart_cache')[0]
 distinct=distinct[distinct.index('java.util.Set<String> distinct='):]
 r=(a.candidate/J/'TargetIssueResolver.java').read_text()
 resolver='public static final int ISSUES_PER_DAY = 1440;'+r[r.index('private static final java.util.LinkedHashMap'):r.index('public static Resolution next(')]+r[r.index('public static boolean isValid(String issue)'):r.index('public static long firstFutureOrdinalSU1(')]+r[r.index('public static String fromSequenceOrdinalSU1('):r.rindex('}')]
 (root/'SupportProbe.java').write_text((D/'SupportProbe.java.in').read_text().replace('@ROW@',row).replace('@DIGEST@',digest).replace('@DISTINCT@',distinct).replace('@RESOLVER@',resolver))
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-proc:none','-d','.','SupportProbe.java','PairedSupportR27.java'],cwd=root,check=True)
 for key in cases:
  db=fixture(a.candidate,key)
  for name,limit in [('BEFORE','700'),('AFTER','949')]:
   query=src.split('String '+name+'="')[1].split('"')[0]
   (root/key/('outside'+limit)).write_text(''.join('1\n' for _ in db.execute(query,('p',limit))))
  for role in 'pab':
   rows=db.execute(sql,(role,'700','949'))
   (root/key/('new'+role)).write_text(''.join('\t'.join(map(str,row))+'\n' for row in rows))
  (root/key/'hits').write_text(str(db.execute("SELECT sum(hit) FROM r29_qual_receipt WHERE experiment_id='p'").fetchone()[0]))
  db.close()
 data=json.loads(subprocess.check_output(['java','-cp','.','com.ethk3.novaonepro.strategyv2.SupportProbe',*cases],cwd=root))
 for key in cases:
  tests[key]['newSupportVeto']=data[key]
  need(bool(data[key])==bool(tests[key]['supportProblems']),key)
 return dict(patchSha256=hashlib.sha256((D/'quality.patch').read_bytes()).hexdigest(),newSupportVetoCount=sum(bool(v) for v in data.values()),identityAndCountsChecks=8,calendarBoundaryChecks=7,nullColumnChecks=19)

if __name__=='__main__':
 p=argparse.ArgumentParser()
 for k in ('source','candidate','field','plan'):p.add_argument('--'+k,required=True,type=P)
 print(json.dumps(main(p.parse_args()),sort_keys=True,indent=2))
