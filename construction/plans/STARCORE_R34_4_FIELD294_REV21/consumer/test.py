"""PIT cold-bootstrap and direct shadow minimum. Host fixtures only, no permission."""
from pathlib import Path as P
import argparse,hashlib,json,re,sqlite3,subprocess,tempfile
D=P(__file__).resolve().parent
J=P('app/src/main/java/com/ethk3/novaonepro')
S=J/'strategyv2'
def check(t,msg):
 if not t:raise ValueError(msg)
def part(t,marker,end):
 i=t.index(marker);return t[i:t.index(end,i)]
def sql_test(j):
 db=sqlite3.connect(':memory:')
 ddl=re.findall(r'"(CREATE (?:TABLE|TRIGGER) IF NOT EXISTS r34_cold_rebirth[^"]+)"',j['ColdRebirthSchemaR34'])
 check(len(ddl)==5,'DDL')
 for cmd in ddl:db.execute(cmd)
 insert=re.search('INSERT_RECEIPT = "([^"]+)"',j['ColdRebirthContractR34'])[1]
 done=re.search('scalar\\(db,"(SELECT count\\(\\*\\) FROM r34_cold_rebirth WHERE source_kind=[^"]+)"',j['ColdRebirthR34'])[1]
 key=('CANDIDATE','old','original','b'*64)
 def put(n):db.execute(insert,(*key[:3],'c'*64,'d'*64,'e'*64,120,'a'*64,key[3],'new'+str(n),'child'+str(n),'f'*64,1,n,'R34_COLD_RETRAIN_ONLY_1',1))
 check(not db.execute(done,key).fetchone()[0],'fresh')
 put(127);check(db.execute(done,key).fetchone()[0]==1,'old receipt')
 bad=0
 for action in [lambda:put(128),lambda:db.execute('UPDATE r34_cold_rebirth SET source_through=128'),lambda:db.execute('DELETE FROM r34_cold_rebirth')]:
  try:action()
  except sqlite3.IntegrityError:bad+=1
 check(bad==3 and db.execute('SELECT source_through FROM r34_cold_rebirth').fetchall()==[(127,)],'immutability')
 db.close()
 return {'sameParentAndAbiDone':True,'lateExpansionBlocked':bad}
def scores(j,root):
 for name in ('ModelStoreSU2','LivePoolR26'):(root/S/(name+'.java')).write_text(j[name])
 p=D/'score.patch'
 subprocess.run(['git','apply','--whitespace=error',p],cwd=root,check=True)
 st=(root/S/'ModelStoreSU2.java').read_text();live=(root/S/'LivePoolR26.java').read_text()
 check('ModelStoreSU2.saveGenome(db,ranked,birthCampaign,sourceThrough,0,0,"RESEARCH",now)' in j['LivePoolR26'] and 'recordShadowGenomeR21(db,g,birthCampaign,sourceThrough,now)' in live,'owner')
 check("g.origin_op<>'R26_LIVE'" in j['ModelLiveLoopSU2'],'legacy exclusion')
 def take(src,prefix):return next(s for s in re.findall(r'"([^"\n]*)"',src) if s.startswith(prefix))
 original=j['ModelStoreSU2'];new=part(st,'static boolean shadowIdentityAvailableR21','public static void saveGenome(')
 ddl=take(j['StrategySchemaSU2'],'CREATE TABLE IF NOT EXISTS su2_model_genome(')
 save=take(original,'UPDATE su2_model_genome SET dev_fitness=?')
 origin=take(j['LivePoolR26'],"UPDATE su2_model_genome SET origin_op=")
 admission=take(original,"UPDATE su2_model_genome SET state='LEAGUE'")
 rank=take(j['FoundryCampaignR26'],'SELECT genome_key,canonical_text FROM su2_model_genome')
 before=take(new,'SELECT 1 FROM su2_model_genome WHERE genome_key=? AND (')
 insert=take(new,'INSERT OR IGNORE INTO su2_model_genome')
 after=take(new,'UPDATE su2_model_genome SET origin_op=')
 proof=take(new,'SELECT 1 FROM su2_model_genome WHERE genome_key=? AND canonical_text=')
 prepared=re.search('db.execSQL\\("(UPDATE su2_model_genome SET dev_fitness=CASE [^\\n]+)"\\);',original)[1].replace('"+pick+"',' FROM (SELECT * FROM items) prepared WHERE prepared.c0=su2_model_genome.genome_key').replace('"+rows+"','SELECT * FROM items')
 db=sqlite3.connect(':memory:');db.execute(ddl)
 db.execute('CREATE TABLE items('+','.join('c'+str(i) for i in range(15))+')')
 key='f'*64;text='SU2|ID=R26|POOL=STATIC|SINK=1|GATE=MASS:0.2|COV=0.15|M=R26F01{abi=1}*1.0'
 db.execute('INSERT INTO items VALUES('+','.join(['?']*15)+')',[key]+[None]*8+[.38,.42,'RESEARCH',0,1,0])
 args=(key,text,'A','88')
 def add(k,rate):
  db.execute('INSERT INTO su2_model_genome VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)',(k,text,'formula','F15','R26_RESEARCH_SELECTION',None,'','A',88,None,rate,'RESEARCH' if k==key else 'LEAGUE',1))
 for i in range(16):add('%064x'%i,.31+i*.001)
 def read():return db.execute('SELECT dev_fitness,val_fitness FROM su2_model_genome WHERE genome_key=?',(key,)).fetchone()
 def publish(new):
  if new:
   check(not db.execute(before,args).fetchone(),'pre')
   db.execute(insert,(key,text,'formula','F15','A',88,1));db.execute(after,args)
   check(db.execute(proof,args).fetchone(),'proof')
  else:
   db.execute(save,(0,0,'RESEARCH',key));db.execute(origin,(key,))
  db.execute(admission,(key,))
 runs=[]
 for patched in (False,True):
  for later in (False,True):
   add(key,None)
   if not later:db.execute(prepared)
   publish(patched)
   if later:db.execute(prepared)
   runs.append((read(),key in [k[0] for k in db.execute(rank)]))
   db.execute('DELETE FROM su2_model_genome WHERE genome_key=?',(key,))
 check(runs==[((.0,.0),False),((.38,.42),True),((.38,.42),True),((.38,.42),True)],'order')
 publish(True);check(read()==(None,None),'unmeasured')
 db.execute(save,(0,0,'RESEARCH',key));publish(True);check(read()==(0,0),'genuine zero')
 for change in ("state='RETIRED'","origin_op='INCUMBENT'","born_campaign='B'","born_sequence=87","canonical_text=canonical_text||'x'"):
  db.execute('SAVEPOINT trial')
  db.execute('UPDATE su2_model_genome SET '+change+' WHERE genome_key=?',(key,))
  check(db.execute(before,args).fetchone() and db.execute(after,args).rowcount==0 and not db.execute(proof,args).fetchone(),'conflict')
  db.execute('ROLLBACK TO trial');db.execute('RELEASE trial')
 db.close()
 return dict(patchSha256=hashlib.sha256(p.read_bytes()).hexdigest(),syntheticOrderTests=runs,identityConflicts=5,unmeasuredNull=True,realZeroPreserved=True)

def java_test(j,patch,rows,root):
 genome=j['ModelGenomeSU2'];f=j['FoundryCampaignR26'];app=j['AppConfig'];reg=j['FamilyRegistryR26']
 old=j['ColdRebirthR34']
 strict=part(patch,'    static void requireDirectShadowWindowR21','    private static Prepared prepare')
 check('requireDirectShadowWindowR21(next,source.draws.length)' in part(patch,'if(parent.kind.equals("CANDIDATE"))','} else {') and 'catch(IOException|IllegalArgumentException failure){retry(' in patch,'retry')
 check('requireDirectShadowWindowR21' not in old and 'if(source==null)return null' in old,'baseline')
 check('if(state.samples()<128)continue;' in j['LivePoolR26'] and 'if(state.samples()!=source.draws.length' in j['LivePoolR26'],'consumer')
 check('public long samples(){return hub.t;}' in j['LiveStateR26'],'count')
 check('getRecentDraws(4096)' in f and 'WHERE dirty=0 ORDER BY issue DESC, open_time DESC, _id DESC LIMIT' in j['DbStore'] and 'd.fetchTime = getLong(c, "fetch_time");' in j['DbStore'],'input')
 check('new ModelGenomeSU2.Member("R26"+id' in reg and 'parent.exposure' in old,'code')
 # Only the signatures of unrelated owners are substituted. The relevant Java bodies are extracted verbatim.
 code='import java.util.*;import java.io.*;import java.text.*;\n'
 code+=j['TargetIssueResolver'][j['TargetIssueResolver'].index('public final class TargetIssueResolver'):].replace('public final class TargetIssueResolver','final class TargetIssueResolver')
 code+="""
class V50Enums{enum FailureCode {NONE,UNKNOWN,TARGET_ISSUE_MISMATCH}}
class DatabaseCoordinator {static final String GAME_CODE="Binance1-PK10";}
class AppConfig {
  static final String LOTTERY_CODE="Binance1-PK10";
"""+''.join(re.findall(r'public static final int (?:MIN_NUMBER|MAX_NUMBER|NUMBER_COUNT) = \d+;',app))+part(app,'public static boolean isValidNumber(int number)','public static boolean isValidK(')+"""
}
class Models { static class Draw {
 String issue;long openTime,fetchTime;int dirty;int[] numbers;
"""+part(j['Models'].split('public static final class Draw {',1)[1],'public boolean isValid()','public void normalizeDirty()')+"""
}}
class ExecutionBudgetR26{static void poll(){}}
class FamilyRegistryR26 {
"""+part(reg,'private static final java.util.concurrent.CopyOnWriteArrayList','private static final class Teacher')+"""
}
class TeacherPoolSU2 { static boolean isTeacher(String x){return false;}static void stateOf(String s){throw new IllegalArgumentException();}}
class ModelGenomeSU2 {
"""+part(genome,'public static final String[] KINDS','public String key()').replace('private volatile PolicyIdentityR26.Policy cachedPolicy;','')+'}\n'
 code+='class StructuralProposalR26 {\n'+next(line for line in j['StructuralProposalR26'].splitlines() if 'public static boolean control(' in line)+part(j['StructuralProposalR26'],'private static boolean symbolic(','private static List<Proposal> symbolicChildren')+'}\n'
 code+='class ShadowAdmissionR26 {\n'+next(line for line in j['ShadowAdmissionR26'].splitlines() if 'public static String family(' in line)+'}\n'
 code+="""
public class Probe {
 static class Snapshot {long[] ordinal,issues,opened,available;int[][] draws;long through;}
"""+part(f,'static Snapshot retainedTrainingTail','static final class RejectedSource')+strict+"""
 static void need(boolean t){if(!t)throw new AssertionError();}
 static ModelGenomeSU2 make(String kind,boolean sink,Map<String,String> args){
  return new ModelGenomeSU2(Collections.singletonList(new ModelGenomeSU2.Member(kind,args,1)),"STATIC",sink,"MASS",.15,.2,false).bindBirth("f".repeat(64),200);
 }
 static int rejected(ModelGenomeSU2 g,int n)throws Exception {
  try{requireDirectShadowWindowR21(g,n);return 0;}
  catch(IOException e){need("R34_COLD_WAIT_128_DIRECT_SHADOW_BOOTSTRAP".equals(e.getMessage()));return 1;}
 }
 public static void main(String[] a)throws Exception{
  List<Models.Draw> data=new ArrayList<>();int tail=0,hot=0,gaps=0;
  try(Scanner input=new Scanner(System.in)){
   while(input.hasNext()){Models.Draw r=new Models.Draw();r.issue=input.next();r.openTime=input.nextLong();r.fetchTime=input.nextLong();r.numbers=new int[10];for(int q=0;q<10;q++)r.numbers[q]=input.nextInt();need(r.isValid());data.add(r);}
  }
  long last=0,cut=TargetIssueResolver.sequenceOrdinalSU1(data.get(data.size()-1).issue);
  for(Models.Draw r:data){long z=TargetIssueResolver.sequenceOrdinalSU1(r.issue);if(z!=last+1){if(last>0)gaps++;tail=0;}last=z;tail++;if(cut-z<5000)hot++;}
  long captured=data.stream().mapToLong(r->r.fetchTime).max().getAsLong();
  need(retainedTrainingTail(data.subList(data.size()-4096,data.size()),captured)==null);
  int negatives=0,passes=0;
  for(int n:new int[]{63,64,127,128,129,4096}){
   List<Models.Draw> ds=new ArrayList<>();for(int i=0;i<n;i++){
    Models.Draw x=new Models.Draw();x.issue=TargetIssueResolver.fromSequenceOrdinalSU1(1300+i);x.openTime=(1L+i)*60000;x.fetchTime=x.openTime+10;x.numbers=data.get(i).numbers;ds.add(x);
   }
   Snapshot snap=retainedTrainingTail(ds,Long.MAX_VALUE);
   if(n<64){need(snap==null);continue;}
   need(snap!=null&&snap.draws.length==n);
   ColdRebirthContractR34.requireSnapshot(n,8+42*n,snap.ordinal[0],snap.through,1200);
   for(String kind:FamilyRegistryR26.EXECUTABLE) {
    ModelGenomeSU2 g=make("R26"+kind,true,Map.of("abi","1"));
    int blocked=rejected(g,n);need(blocked==(n<128?1:0));negatives+=blocked;passes+=1-blocked;
   }
   need(rejected(make("HMM",true,Map.of()),n)==0);
   need(rejected(make("R26F01",true,Map.of("cross","false")),n)==0);
   need(rejected(make("R26F01",false,Map.of()),n)==0);
  }
  Map<String,String> old=Map.of("_warm_kernel","w","_legal_head","old","_birth_snapshot","b","_cold_parent","p","lr","0.1");
  Map<String,String> fresh=ColdRebirthContractR34.coldParameters(old,"a".repeat(64),"b".repeat(64));
  need(ColdRebirthContractR34.stripColdParameters(fresh).equals(Map.of("lr","0.1")));
  System.out.println(gaps+" "+hot+" "+tail+" "+negatives+" "+passes);
 }
}
"""
 (root/'Probe.java').write_text(code)
 (root/'ColdRebirthContractR34.java').write_text(j['ColdRebirthContractR34'].split('\n',1)[1])
 subprocess.run(['java','-XX:-UsePerfData','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8','Probe.java','ColdRebirthContractR34.java'],cwd=root,check=True)
 cols=['issue','open_time','fetch_time']+['n'+str(i) for i in range(1,11)]
 data=''.join(' '.join(r[c] for c in cols)+'\n' for r in rows)
 vals=list(map(int,subprocess.check_output(['java','-XX:-UsePerfData','-cp','.','Probe'],cwd=root,input=data,text=True).splitlines()[-1].split()))
 check(vals==[14,52,14,46,69],'replay')
 return dict(gaps=vals[0],within5000Ordinals=vals[1],consecutiveTail=vals[2],rollupSnapshot=False,shortColdDeferrals=vals[3],sufficientWindowNoNewDeferral=vals[4],unchangedControls=15,coldNumericalParameterPreserved=True)
def main(a):
 check((a.plan/'patch/identity.json').is_file(),'plan')
 d=json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_bytes())
 tables={r['table']:r for r in d['tables']}
 counts={key:tables[key]['rows'] for key in 'r26_candidate r26_checkpoint_artifact r26_foundry r26_expert_experiment r26_live_model r26_cohort r26_warm_initialization r34_cold_rebirth r34_cold_rebirth_retry r26_shadow_admission su2_model_genome'.split()}
 for name,state,n in [('r26_candidate','BLOCKED_WARM_NUMERICAL_ABI_PRESERVED',50),('r26_expert_experiment','BLOCKED_EXPERT_ABI_PRESERVED',12),('r26_foundry','EXPIRED_RETENTION',1)]:
  check(counts[name]==n and dict(column='status',value=state,rows=n) in tables[name]['states'],name)
 table=next(r for r in d['recentEvidence'] if r['table']=='draws')
 rows=sorted(table['rows'],key=lambda r:(r['issue'],int(r['open_time']),int(r['_id'])))
 check(table['complete'] and len(rows)==len({r['issue'] for r in rows})==5000 and all(r['dirty']=='0' for r in rows),'history')
 j={}
 for name in 'AppConfig DbStore TargetIssueResolver Models ColdRebirthContractR34 ColdRebirthR34 ColdRebirthSchemaR34 LivePoolR26 LiveStateR26 FamilyRegistryR26 StructuralProposalR26 ModelGenomeSU2 ShadowAdmissionR26 FoundryCampaignR26 ModelStoreSU2 ModelLiveLoopSU2 StrategySchemaSU2'.split():
  path=(J if name in ('AppConfig','DbStore','TargetIssueResolver','Models') else S)/(name+'.java')
  j[name]=(a.candidate/path).read_text()
  original=(a.source/path).read_text()
  if name=='Models':
   compare=lambda s:part(s.split('public static final class Draw {',1)[1],'public boolean isValid()','public void normalizeDirty()')
   check(compare(j[name])==compare(original),'draw drift')
  elif name=='DbStore':
   marker='public List<Models.Draw> getRecentDraws(int limit)'
   check(part(j[name],marker,'return ordered;')==part(original,marker,'return ordered;'),'source draw drift')
  else:check(original==j[name],name+' drift')
 with tempfile.TemporaryDirectory() as folder:
  root=P(folder)
  path=root/S/'ColdRebirthR34.java';path.parent.mkdir(parents=True);path.write_text(j['ColdRebirthR34'])
  f=D/'consumer.patch'
  subprocess.run(['git','apply','--whitespace=error',f],cwd=root,check=True)
  return dict(scope='HOST_PARTIAL_JAVA_SQLITE_HISTORICAL_EXPORT_NOT_DEVICE',patchSha256=hashlib.sha256(f.read_bytes()).hexdigest(),tables=counts,scores=scores(j,root),sql=sql_test(j),java=java_test(j,path.read_text(),rows,root))
if __name__=='__main__':
 ap=argparse.ArgumentParser()
 for key in ('source','candidate','field','plan'):ap.add_argument('--'+key,type=P,required=True)
 print(json.dumps(main(ap.parse_args()),sort_keys=True,indent=2))
