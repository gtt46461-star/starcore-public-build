#!/usr/bin/env python3
"""Reproduce L01..06 on the 296 source snapshot. Local Java 21 and Python SQLite only.
Use a clean source checkout. Fixture rows are synthetic. No Android process is started.
"""
import hashlib, json, re, sqlite3, subprocess, sys, tempfile
from pathlib import Path

if not __debug__:
    raise SystemExit("Run without -O")
import argparse, zipfile
arg=argparse.ArgumentParser()
arg.add_argument("root",nargs="?")
arg.add_argument("--source")
arg.add_argument("--report",help="optional exact inner 294 report ZIP, used to verify field scope only")
arg.add_argument("--out")
opts=arg.parse_args()
if opts.report:
    path=Path(opts.report)
    assert hashlib.sha256(path.read_bytes()).hexdigest()=="79f7c3f7ee83bfcecc6f042b9a5db02928db4e9692ea405fe2538c933bf67190"
    with zipfile.ZipFile(path) as z:
        obj=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    counts={row["table"]:row["rows"] for row in obj["tables"]}
    for table in ("research_formal_observation_cp12","research_fixed_pair_r932","research_cp4_window_binding",
                  "research_bound_cohort_r80","research_action_result_binding_cp12","research_result_v2"):
        assert counts[table]==0
    assert counts["research_finding_v2"]==12 and counts["research_projection_ack_v2"]==131
    rows=next(x["rows"] for x in obj["recentEvidence"] if x["table"]=="research_action_v2")
    assert len(rows)==counts["research_action_v2"]==7 and {x["operator"] for x in rows}=={"CREATE"}
    assert sorted(json.loads(x["proposal_json"])["family"] for x in rows if x["state"]=="WAIT_FUTURE")==["FREQUENCY","MARKOV"]
J = Path(opts.source or opts.root or ".").resolve() / "app/src/main/java/com/ethk3/novaonepro"
def original(name, digest):
    b = (J/(name+'.java')).read_bytes()
    if hashlib.sha256(b).hexdigest() != digest:
        raise SystemExit("Source changed: "+name)
    return b.decode()

F = original("ResearchFeedbackCP12","8b21db6e6362a5161b9ebbb9ddf88ded4954640b102e41854a8bea2ef269c449")
D = original("r952/ResearchMigrationRegistryR952","f86676e493d440354841812e2e47a74b1384bce7e5b790a779f03ada1bb179c9")
C = original("r952/StrictCanonicalJson","51cb0f19962a38b381728b3792c2f880b0fdae69cb9f80ebd00c40f457db92f5")
M = original("PairedDiversityMetricsR81","62e0f6c69eab63c8c927e3ae858a4ba62c5e134a1809b550e10c993c3be765b2")
B = original("r952/BoundAtomLifecycleR80","095f8bb62ee0d85bb93d318702d94b01dd70d37b81c2c187c14041eb2d5832d4")
A = original("r952/CandidateAstR952","fc2eb5e00c5bf51db51c7619a0ac9974884cc533c09c1f41d55632513b68a377")
R = original("r952/ResearchDirectorR952","1e330f4184950be9c7f879698c36a43040b708a7c34116c9c97b6fca6458cda4")
assert 'action,finding,now.ast.canonical,evidence,parents' in B and 'String canonical="AST3:"+spec.canonical' in A
assert "SET state='WAIT_FUTURE',child_id=?" in R
def span(start,end=None):
    return '\n'.join(F.splitlines()[start-1:end or start])
def sql(n):
    return span(n).split('rawQuery("')[1].split('",new String')[0].replace('"+DbHelper.TABLE_R36_SETTLEMENT_TASK+"','v57_settlement_task_r36').replace('"+OBS+"','research_formal_observation_cp12')
def ddl(text,table):
    q=re.search(r'CREATE TABLE IF NOT EXISTS '+table+r'\(.*?\);',text).group()
    return q.replace(r'\n','\n')
def digest(v):
    return hashlib.sha256(str(v).encode()).hexdigest()

out={}
db=sqlite3.connect(':memory:')
db.executescript("""
CREATE TABLE research_fixed_pair_r932(window_id,target_issue,candidate_hit,settled_at,candidate_hash);
CREATE TABLE research_cp4_window_binding(window_id,lifetime_id);
CREATE TABLE research_fixed_window_r932(window_id);
CREATE TABLE v57_settlement_task_r36(target_issue,status);
CREATE TABLE fixture_draw(issue);
""")
for name in ['research_projection_ack_v2','research_finding_v2','research_finding_evidence_v2','research_action_v2']:
    db.execute(ddl(D,name))
for name in ['research_formal_observation_cp12','research_feedback_rejection_cp12','research_action_input_boundary_cp12']:
    db.execute(ddl(F,name))

# L01. The fixture models the getDrawByIssue availability bit only, not the full draw proof.
for n in range(1,6):
    issue='20261101%04d'%n
    db.execute("INSERT INTO research_fixed_pair_r932 VALUES(?,?,0,10,?)",('w'+str(n),issue,digest(n)))
    db.execute("INSERT INTO research_cp4_window_binding VALUES(?,?)",('w'+str(n),'life'+str(n)))
    db.execute("INSERT INTO research_fixed_window_r932 VALUES(?)",('w'+str(n),))
    db.execute("INSERT INTO v57_settlement_task_r36 VALUES(?,'COMPLETED')",(issue,))
db.execute("INSERT INTO fixture_draw VALUES('202611010005')")
q=sql(91)
assert 'RESEARCH_DRAW_SOURCE_NOT_READY' in span(99) and 'RESEARCH_DRAW_SOURCE_NOT_READY' in span(123)
def picked(query):
    return [window for window,i in db.execute(query,('RESEARCH_FEEDBACK_CP12',)) if db.execute('SELECT 1 FROM fixture_draw WHERE issue=?',(i,)).fetchone()]
assert [picked(q) for _ in range(3)]==[[],[],[]] and picked(q.replace('LIMIT 4','LIMIT 5'))==['w5']
out['L01']={'page_3_times':[x[0] for x in db.execute(q,('RESEARCH_FEEDBACK_CP12',))], 'ready_in_page':picked(q),'ready_in_5':picked(q.replace('LIMIT 4','LIMIT 5'))}

# L03. Raw query and pairing with two disjoint K3s, alternating actual digits 1 and 4.
for n in range(18):
    life='P%02d'%n
    for k in range(100 if n in (0,17) else 1):
        pos=1
        issue='20261101%04d'%(k+1)
        source=digest((n,k)); settle=digest('s'+issue); actual=1 if k%2==0 else 4
        mask=56 if n==17 else 7
        label=digest('R958_EVAL_LABEL|%s|%s|%d'%(source,settle,actual))
        db.execute("INSERT INTO research_formal_observation_cp12 VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
          (source,'window'+life,life,'algorithm:'+life,life,issue,pos,actual,mask,.5,int(bool(mask & (1<<(actual-1)))),label,settle,1,digest('r'+source),2))
q=sql(178)
def peers(query):
    return [(a,len(db.execute(sql(185),('P00',a,'202611010100')).fetchall())) for a,b in db.execute(query,('1','P00','202611010100'))]
p=peers(q); more=peers(q.replace('LIMIT 16','LIMIT 17'))
assert len(p)==16 and max(n for a,n in p)==1 and more[-1]==('P17',100)
out['L03']={'peers':len(p),'max_n':max(n for a,n in p),'next':more[-1]}
pairs=db.execute(sql(185),('P00','P17','202611010100')).fetchall()
for pair in pairs:
    assert [digest('R958_EVAL_LABEL|%s|%s|%d'%(h,pair[11],pair[12])) for h in pair[7:9]]==list(pair[9:11])
db.execute('DELETE FROM research_formal_observation_cp12')
db.commit()

# L02. Execute original methods with a tiny stdin/out adapter backed by Python SQLite.
# Source rows, V3 within-day adjacency, action metadata, queue and matrix endpoints are fixtures.
# L04. Test the original CREATE read boundary; AST3:{} is only a prefix probe.
java_src=r'''
import java.util.*;
import java.io.*;
import java.security.*;
import com.ethk3.novaonepro.r952.StrictCanonicalJson;
import com.ethk3.novaonepro.PairedDiversityMetricsR81;
public class LearningProbe {
 static class Source {
   String hash,fingerprint,issue,window="window",life="life",key="algorithm:V3",parent="X",
      parentHash="x",alpha="a",label="l".repeat(64),settlement="s".repeat(64); int position=1,hit,mask=7,actual; double p=.30; long frozenAt=1;
 }
 static class Cursor implements AutoCloseable {
   String value;
   Cursor(String value){this.value=value;}
   boolean moveToFirst(){return value!=null;}
   int getInt(int i){return Integer.parseInt(value);}
   String getString(int i){return value.split("\\t",-1)[i];}
   public void close(){}
 }
 static class SQLiteDatabase {
   Scanner stdin=new Scanner(System.in);
   boolean inTransaction(){return true;}
   Cursor rawQuery(String q,Object[] args) {
      for(int i=0;i<args.length;i++)if(args[i] instanceof Double)args[i]=args[i].toString();
      System.out.println("SQL "+StrictCanonicalJson.writeContext(Arrays.asList(q,Arrays.asList(args))));
      String a=stdin.nextLine();return new Cursor(a.equals("nil")?null:a);
   }
   void execSQL(String q,Object[] args){rawQuery(q,args);}
 }
 static class ResearchEvaluationRunR967 { static String nextEvaluation(String key,String i){return Long.toString(Long.parseLong(i)+1);} }
 static class ReleaseManifestR926 {static String GAME_CODE="PK10";}
 static class MatrixSourceRouterCP12 {static void enqueueFailureCP12(Object... o){}static int issueOrdinal(String i){return 1;}}
 static class MatrixProjectionCP12 {static String hash(String t){return t;}}
 static class KnowledgeLedgerR952 {static void put(Object... o){}}
 static class ResearchTaskQueueR967 {static void enqueue(Object... o){}}
 static class TargetIssueResolver {
   String targetIssue;
   static TargetIssueResolver next(String i){TargetIssueResolver x=new TargetIssueResolver();x.targetIssue=ResearchEvaluationRunR967.nextEvaluation("",i);return x;}
 }
 static class V51ChecksumEngine {
   static String sha256(String s){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception e){throw new RuntimeException(e);}}
 }
 static class CalibrationRepairR75 {static String OPERATOR="CALIBRATION_REPAIR";}
 static class DevelopmentFeatureRepairR78 {static String OPERATOR="DEV_FEATURE_REPAIR_R78";}
'''+'\n'.join([span(60),span(84,88),span(130),span(132,136),span(161,170),span(221,222)])+r'''
 static Finding fact(Source s,Metrics m,String kind,String episode){
    Finding f=new Finding(); f.id=kind+episode; f.episode=episode; f.kind=kind; f.action=true;
    f.type=m.n<20?"HOLD":"MUTATE"; f.operator=m.n<20?"NONE":"SUBTREE_MUTATION";
    f.evidence=V51ChecksumEngine.sha256(f.id+s.hash); f.json="{}";f.protocol=f.actionId=f.evidence;
    f.proposal="{\"secondary_hash\":\"\"}";return f;
 }
 static boolean parse(String proposal,String operator) {
 '''+span(231)+r'''
    return independentComparator;
 }
 public static void main(String[] args){
   SQLiteDatabase db=new SQLiteDatabase();
   List<Observation> history=new ArrayList<>();
   for(int i=1;i<=120;i++){
      Source s=new Source();s.issue=String.format(Locale.ROOT,"20261102%04d",i);
      s.hash=V51ChecksumEngine.sha256("h"+i);s.fingerprint=V51ChecksumEngine.sha256("f"+i);
      s.hit=(i<=12 ? i%3==0 : i%2==0)?1:0; s.actual=s.hit==1?1:4;
      history.add(new Observation(s.issue,s.hash,s.fingerprint,s.mask,1,s.actual,s.hit,s.p));
      Metrics m=Metrics.of(history,s.key); List<Finding> fs=new ArrayList<>();
      if(m.missStreak>=2)fs.add(fact(s,m,"LOSS_STREAK",m.episodeStart));
      if(m.n>=50&&Math.abs(m.residualMean)>.08)fs.add(fact(s,m,"RESIDUAL","202611020001"));
      if(m.n>=120&&m.ece>.04)fs.add(fact(s,m,"CALIBRATION_ERROR","202611020001"));
      String proof=V51ChecksumEngine.sha256("result"+i);
      commitProjectionRowsCP12(db,s,fs,proof);
      commitProjectionRowsCP12(db,s,fs,proof);
      if(i==120)System.out.println("DATA metrics "+m.residualMean+","+m.ece+","+fs.size());
   }
   List<PairedDiversityMetricsR81.Pair> pairs=new ArrayList<>();
 '''+''.join('pairs.add(new PairedDiversityMetricsR81.Pair(%s,%s,%s,%s,%s,%s,"",false));\n'%(v[1],v[3],v[0],v[2],v[4],v[5]) for v in pairs)+r'''
   var t=PairedDiversityMetricsR81.compute(pairs,Set.of("A"),Set.of("B"));
   System.out.println("DATA peer "+t.n+","+t.jointMiss+","+t.residualCorrelation+","+t.featureOverlap);
   System.out.println("DATA control "+parse("{\"family\":\"FREQUENCY\"}","CREATE"));
   try {parse("AST3:{}","CREATE");throw new AssertionError();}
   catch(IllegalArgumentException x){System.out.println("DATA prefix "+x.getMessage());}
 }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    files={"LearningProbe.java":java_src, "PairedDiversityMetricsR81.java":M,"StrictCanonicalJson.java":C}
    for name,t in files.items():
        Path(tmp,name).write_text(t)
    subprocess.run(['java','-XX:-UsePerfData','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-d','.',*files],cwd=tmp,check=True)
    data={}
    with subprocess.Popen(['java','-XX:-UsePerfData','-cp','.','LearningProbe'],cwd=tmp,text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE) as proc:
        for line in proc.stdout:
            if line.startswith("DATA "):
                _,k,v=line.rstrip().split(' ',2)
                data[k]=v
                continue
            assert line.startswith('SQL ')
            stmt,args=json.loads(line[4:])
            row=db.execute(stmt,args).fetchone()
            print('nil' if not row else '\t'.join(map(str,row)),file=proc.stdin,flush=True)
        assert proc.wait()==0
assert data['peer']=='100,0.0,-1.0,0.0'
out['L03']['n_jointMiss_residualCorr_featureOverlap']=data['peer']
assert data['control']=='true' and data['prefix']=='JSON_NUMBER'
out['L04']={'CREATE_json':data['control'],'CREATE_ast_prefix_error':data['prefix']}
n=lambda q: db.execute("SELECT count(*) FROM "+q).fetchone()[0]
result=[n('research_formal_observation_cp12'),n('research_projection_ack_v2'),n('research_finding_v2'),
        n("research_action_v2 WHERE action_type='HOLD'"),n("research_action_v2 WHERE action_type='MUTATE'"),
        n("research_finding_evidence_v2 WHERE source_issue>='202611020050'")]
assert result==[120,120,4,4,0,0] and data['metrics'].endswith(',2')
out['L02']={'obs_ack_findings_hold_mutate_lateEvidence':result,'residual_ece_triggers120':data['metrics']}
# L06. Test the original eligibility predicates, not archive IO or deletions on a phone.
evo=original('r952/EvolutionControllerR952','a9fde03623ead3e743dc130eb3724cdc8fd57aae7f7f61bfe3b043b929b7010e')
rules=original('RetentionTableRegistryCP12','c0917c0cf2af25a1e65265bf5d6dbb2a24c5378a41578bcf86115bb45a0f6152')
assert 'terminal(store,lease,action,"WAIT_FUTURE",null,action.reason)' in evo
u,v=re.findall(r'db.execSQL\("([^"]+)"',evo.splitlines()[121])
for a,fi,h in db.execute("SELECT action_id,finding_id,evidence_hash FROM research_action_v2").fetchall():
    db.execute(u,('WAIT_FUTURE',None,'WAIT_SUPPORT',a,h))
    db.execute(v,('HOLD',100,fi))
db.executescript("""
ALTER TABLE research_fixed_window_r932 ADD COLUMN state;
INSERT INTO research_cp4_window_binding VALUES('window','life');
INSERT INTO research_fixed_window_r932 VALUES('window','CLOSED');
CREATE TABLE research_action_proposal_cp12(parent_lifetime_id,action_id);
CREATE TABLE research_action_result_binding_cp12(parent_lifetime_id,child_lifetime_id,action_id);
CREATE TABLE v57_research_input_pin_r967(source_table,source_issue,task_id);
CREATE TABLE v57_research_task_r967(task_id,status);
CREATE TABLE r952_candidate_predraw(target_issue,settled);
CREATE TABLE r958_frozen_predraw(target_issue,settled);
CREATE TABLE r952_research_outbox(target_issue,state);
""")
def eligible(line):
    info=json.loads('['+rules.splitlines()[line-1].split('new Rule(')[1].split('));')[0]+']')
    return db.execute("SELECT COUNT(*) FROM "+info[0]+" WHERE "+info[-1],('202611150001',)).fetchone()[0]
db.execute("SAVEPOINT synthetic_control")
assert not db.execute(sql(229),('',)).fetchall()
pinned,ackReady=eligible(418),eligible(206)
# Counterfactual with no remaining open findings and then no live ACK.
db.execute("UPDATE research_finding_v2 SET state='REJECTED'")
free=eligible(418)
db.execute("DELETE FROM research_projection_ack_v2")
orphan=eligible(418)
db.execute("ROLLBACK TO synthetic_control")
assert (pinned,ackReady,free,orphan)==(0,120,120,0)
out['L06']={'obs_with_HOLD':pinned,'eligible_ack':ackReady,'obs_when_closed':free,'obs_without_hot_ack':orphan}
# L05. Project only the columns used by the family count. The input records are synthetic.
db=sqlite3.connect(':memory:')
db.executescript("""
CREATE TABLE research_action_v2(action_id,finding_id,state);
CREATE TABLE research_finding_v2(finding_id,candidate_version);
CREATE TABLE research_action_input_boundary_cp12(action_id,source_issue);
CREATE TABLE research_cp4_frozen_lifetime(lifetime_id,candidate_key);
CREATE TABLE r967_frozen_candidate_all(candidate_id,learner_id);
CREATE TABLE r952_candidate(candidate_id,ast);
CREATE TABLE research_result_v2(action_id,verdict);
INSERT INTO research_cp4_frozen_lifetime VALUES('other','algorithm:X');
INSERT INTO r967_frozen_candidate_all VALUES('X','Y');
INSERT INTO r952_candidate VALUES('Y','AST3:{"family":"FREQUENCY"}');
""")
q=span(215).split('rawQuery("')[2].split('",new String')[0]
args=('AST3:%"family":"FREQUENCY"%','202611020001')
def count():
    return db.execute(q,args).fetchone()[0]
before=count()
for i in range(1,4):
    db.execute("INSERT INTO research_action_v2 VALUES(?,?,'NO_OP')",(i,i))
    db.execute("INSERT INTO research_finding_v2 VALUES(?,'other')",(i,))
    db.execute("INSERT INTO research_action_input_boundary_cp12 VALUES(?,?)",(i,'2026110201%02d'%i))
after=count()
bounded=db.execute(q+" AND b.source_issue<=?",(*args,'202611020100')).fetchone()[0]
assert (before,after,bounded)==(0,3,0)
out['L05']={'before':before,'after_three_later_sources':after,'bounded_source_only':bounded}
result=json.dumps(out,indent=2,sort_keys=True)
if opts.out: Path(opts.out).write_text(result+'\n',encoding='utf8')
else: print(result)
