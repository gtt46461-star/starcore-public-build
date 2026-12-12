"""R31 observer route audit. Production SQL and math, controlled fixtures, no database writes outside RAM."""
from pathlib import Path
import argparse,json,hashlib,sqlite3,tempfile,subprocess,re
D=Path(__file__).resolve().parent
J=Path('app/src/main/java/com/ethk3/novaonepro/strategyv2')
S,L,R,V='ImprovementStoreR31','LiveShadowsR27','RuntimeR27','VerifiedImprovementR31'
def need(t,why):
    if not t:raise ValueError(why)
def read(p,n):return (p/J/(n+'.java')).read_text()
def sha(x):return hashlib.sha256(x).hexdigest()
def part(s,a,b):return s[s.index(a):s.index(b,s.index(a))]
def expr(s,k):
    q=part(s,'static final String '+k+'=', ';')
    return ''.join(re.findall('"([^"]*)"',q))
def db_test(pre,post,live,ddl):
    def select_sql(src):
        sub=part(src,'static boolean routePair','Map<String,Object> reg=json')
        return re.search('rawQuery\\("([^"]+)"',sub)[1]
    with sqlite3.connect(':memory:') as db:
        for table in ('r31_improvement_registration','r31_improvement_claim','r27_live_shadow','r27_live_frozen'):
            db.execute(re.search('"(CREATE TABLE IF NOT EXISTS '+table+'\\([^"]+)"',ddl+pre)[1])
        insert='INSERT OR IGNORE INTO r31_improvement_registration VALUES(?,?,?,?,?,?,?,?,?,?)'
        for i in (1,2):
            key='R31_NATURAL_CALENDAR_BLOCK:'+str(i)
            db.execute(insert,(key,'e'+str(i),'original','A','B',720*i,720*i+719,10,'reg'+str(i),'h'))
            db.execute(insert,(key,'new'+str(i),'rename','X','Y',720*i,720*i+719,10,'clone','h'))
        need(db.execute('SELECT count(*) FROM r31_improvement_registration').fetchone()[0]==2,'segment')
        boundary=[db.execute(select_sql(s),('1439',)).fetchone()[0] for s in (pre,post)]
        need(boundary==['reg1','reg2'],'target seam')
        arms=expr(post,'PAIR_ARMS_SQL');active=expr(post,'PAIR_ACTIVE_SQL')
        def arms_now(t):return len(db.execute(arms,(key,str(t),str(t))).fetchall())
        need([arms_now(n) for n in [1439,1440,2159,2160]]==[0,1,1,0],'off-by-one')
        status=re.search(r'PAIR_STATUS="([^"]+)"',post)[1]
        for seq,id in enumerate(('A','B')):
            db.execute('INSERT INTO r27_live_shadow VALUES(?,?,?,zeroblob(80),0,?,"",1,1,-1,?,"v")',(id,id+'spec',1.25,status,id+'base'))
        sets=[re.search(s+r' = "([^"]+)"',live)[1] for s in ('LIVE_STATES','OBSERVE_STATES')]
        def visible(states):return db.execute('SELECT count(*) FROM r27_live_shadow WHERE status IN '+states).fetchone()[0]
        need([visible(x) for x in sets]==[0,0] and visible("('"+status+"')")==2,'reader')
        def admitted(id='A',h='h',tau='1.25',abi='v',s=status):
            return bool(db.execute(active,(key,h,id,s,id+'spec',tau,abi,'1440')).fetchone())
        need(admitted() and admitted('B'),'two valid')
        need(not any([admitted('X'),admitted(h='x'),admitted(tau='1'),admitted(abi='old'),admitted(s='ACTIVE')]),'bindings')
        db.execute("UPDATE r27_live_shadow SET global_index=1 WHERE policy_hash='A'")
        need(not admitted(),'not experiment')
        db.execute("UPDATE r27_live_shadow SET global_index=0")
        db.execute("INSERT INTO r27_live_frozen VALUES('A',1440,'x',1,zeroblob(80),1,2,3,1,'FROZEN',1,9000,-1,0)")
        need(not admitted() and admitted('B'),'existing arm cannot be rewritten')
        db.execute("INSERT INTO r31_improvement_claim VALUES(?, 'j','h','e',1,2,3)",(key,))
        need(not admitted('B') and not arms_now(1440),'claim closes pair')
    return dict(oldLaneRows=[0,0],pairRoster=2,predecessorAtBoundary=boundary[0],candidateAtBoundary=boundary[1],
                duplicateSegmentIgnored=True,windowCases=4,negativeArmBindings=8)
PROBE=r'''
package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.VerifiedImprovementR31.*;
class ReplayEvaluatorR27 { static class Trace {boolean[] skipped,act;int[] hit;double[] pHit;} }
class Probe21 {
 static final int WINDOW=720;
 static final String VERSION="current", PAIR_STATUS="OBSERVE_PAIR_R31";
 static final class BuildConfig { static final String SOURCE_COMMIT_R26="source"; }
 static final class FrozenConfirmationR30 { static String currentSemantics(){return "abi";} }
 static class LiveShadowsR27 {static class Shadow{String id,status=PAIR_STATUS,semanticAbi="abi"; Spec spec;double tau=1.25;}}
 static class Spec {int modelPositions; Spec ast=this; String base; String policyHash(){return base;} String fullJson(){return base+"spec";}}
 static class Cursor implements AutoCloseable { String[] data;boolean moveToFirst(){return true;} public void close(){} String getString(int i){return data[i];} }
 static class SQLiteDatabase {Cursor c=new Cursor();Cursor rawQuery(String q,String[] a){return c;}}
 static boolean permitsPairFreeze(SQLiteDatabase db,String id,long target){return permitted;}
 static boolean permitted=true;
 static final String PAIR_ARMS_SQL="checked_separately";
 @PAIRMETHODS@
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static void pairTests(){
  SQLiteDatabase db=new SQLiteDatabase();
  List<LiveShadowsR27.Shadow> arms=new ArrayList<>();
  Map<String,Object> r=new LinkedHashMap<>();
  r.put("version",VERSION);r.put("windowFrom",1440L);r.put("windowTo",2159L);
  r.put("sourceCommit","source");r.put("semanticAbi","abi");
  for(String name:new String[]{"parent","child"}){
    LiveShadowsR27.Shadow x=new LiveShadowsR27.Shadow(); x.spec=new Spec();x.spec.base=name;
    x.id=pairId(segment(1440),name.equals("parent")?"P":"C",name);
    r.put(name+"Hash",name);r.put(name+"RuntimeId",x.id);r.put(name+"Policy",x.spec.fullJson());r.put(name+"Tau",x.tau);arms.add(x);
  }
  String text=JsonR27.write(r);String hash=StatsR27.sha256(text);
  db.c.data=new String[]{text,hash,arms.get(0).id,arms.get(1).id};
  check(hash.equals(pairSnapshot(db,arms,1440)));Collections.reverse(arms);
  check(hash.equals(pairSnapshot(db,arms,2159)));
  check(pairSnapshot(db,arms,1439)==null&&pairSnapshot(db,arms,2160)==null);
  LiveShadowsR27.Shadow x=arms.get(0);
  x.semanticAbi="old";check(pairSnapshot(db,arms,1440)==null);x.semanticAbi="abi";
  x.tau=.5;check(pairSnapshot(db,arms,1440)==null);x.tau=1.25;
  x.status="ACTIVE";check(pairSnapshot(db,arms,1440)==null);x.status=PAIR_STATUS;
  x.spec.modelPositions=1;check(pairSnapshot(db,arms,1440)==null);x.spec.modelPositions=0;
  permitted=false;check(pairSnapshot(db,arms,1440)==null);permitted=true;
  db.c.data[1]="bad";check(pairSnapshot(db,arms,1440)==null);db.c.data[1]=hash;
  check(pairSnapshot(db,Collections.singletonList(x),1440)==null);
  check(pairSnapshot(db,Arrays.asList(x,x),1440)==null);
  check(measuredPairCpu(20,80)==60&&measuredPairCpu(-1,1)==-1&&measuredPairCpu(20,10)==-1);
 }
 static Claim measured(Ledger l,int ph,int ch,int acts,String name){
   List<Opportunity> rows=new ArrayList<>();
   for(int i=0;i<720;i++){
    if(name.equals("gap")&&i==359)continue;
    rows.add(new Opportunity(1440+i,name.equals("late")?9:5,9,i<acts,i<ph,.30,true,i<ch,.30));
   }
   Evidence e=new Evidence(name,"parent","child",1440,2159,"seg","selection","freeze","outcomes",.05,12,0,rows);
   return record(l,e,z(.05));
 }
 public static void main(String[] z){
    pairTests();Ledger l=new Ledger();
    Claim thin=measured(l,216,219,720,"sparse"),renamed=measured(l,216,219,720,"renamed");
    Claim first=measured(new Ledger(),216,310,720,"a"),second=measured(new Ledger(),420,310,720,"b");
    Claim reverse=measured(new Ledger(),5,290,5,"differentAct");
    check(thin.status==Status.VERIFIED && renamed.status==Status.PROVISIONAL);
    check(measured(new Ledger(),216,310,720,"gap").status==Status.REJECTED && measured(new Ledger(),216,310,720,"late").status==Status.REJECTED);
    check(first.status==Status.VERIFIED&&second.status==Status.NOT_IMPROVED);
    check(reverse.status==Status.VERIFIED&&reverse.parentHitRate>reverse.childHitRate);
    System.out.println(thin.lowerBound+" "+first.lowerBound+" "+second.lowerBound+" "+reverse.lowerBound);
 }
}
'''
def java_test(work,src,store,live):
    keys=['private static Map<String,Object> parse(','private static long number(','private static String segment(','static String pairId(','private static boolean currentRegistration(','static long measuredPairCpu(']
    lines=(store+live).splitlines()
    methods='\n'.join(next(l.strip() for l in lines if k in l) for k in keys)
    methods+='\n'+part(store,'static String pairSnapshot(','static final String PAIR_ACTIVE_SQL')
    out=work/'Probe21.java';out.write_text(PROBE.replace('@PAIRMETHODS@',methods))
    files=[src/J/(s+'.java') for s in [V,'StatsR27','JsonR27']]
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8','-d',work,*files,out],check=True)
    numbers=[float(x) for x in subprocess.check_output(['java','-cp',work,'com.ethk3.novaonepro.strategyv2.Probe21'],text=True).split()]
    return dict(normalLcb=list(map(lambda x:round(x,9),numbers)),calendar=720,onlyChild=3,onlyParent=0,exactConditionalTail=1/8,
       challengerVsTwoBaselines=['VERIFIED','NOT_IMPROVED'],lowerActHitRateCanWinUtility=True,metricScope='OBSERVER_ONLY',
       remappedSegment='PROVISIONAL',gapOrLate='REJECTED',pairBindingPositive=2,pairBindingNegative=10,cpuDifferences=3)
def main(a):
    scope=json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_bytes())
    tables={x['table']:x['rows'] for x in scope['tables'] if x['table'].startswith('r31_improvement') or x['table'] in ('r27_lineage','r27_live_shadow','r27_live_frozen','r27_ablation','r27_policy')}
    need(len(tables)==9 and tables['r31_improvement_quota']==sum(tables.values())==1,'field')
    need((a.plan/'patch/candidate20.patch').is_file(),'predecessor')
    for root in [a.source,a.candidate]:
        src=lambda n:read(root,n)
        all_text='\n'.join(x.read_text() for x in (root/'app/src/main/java').rglob('*.java'))
        for key in ['permitsPairFreeze','appendFreezeCost','isEligibleForChampionReplacement']:
            need(len(re.findall(r'\b'+key+r'\s*\(',all_text))==1,key)
        need('case "Q06":source(in,r,"evolution","confirmation","ablation")' in src('MetricEvaluatorR29'),'q06')
        need('loop.previousChampion == null ? null : new Policy(loop.previousChampion' in src('FrozenConfirmationR30'),'previous')
        need('m.put("parentPolicy",task.previous.spec().fullJson())' in src(S),'parent')
        need('LiveShadowsR27.OBSERVE_STATES, false' in src(R) and 'OBSERVE_PAIR_R31' not in src(L),'lane')
        need('previousChampion = champion;' in src('EvolutionLoopR27') and 'meta.parents.size() == 1' in src('EvolutionLoopR27'),'parents')
        need('BLOCK = 720;' in src('SplitR27'),'block')
        need('.appendFreezeCost(' in (root/'tools/r31/unified_host/ImprovementStoreR31Host.java').read_text(),'controlled')
    for n in (V,S,'StatsR27','JsonR27','SchemaR27'):need(read(a.source,n)==read(a.candidate,n),'remap '+n)
    patch=D/'gen.patch'
    with tempfile.TemporaryDirectory() as tmp:
        d=Path(tmp);(d/J).mkdir(parents=True)
        for n in [S,L,R]:(d/J/(n+'.java')).write_text(read(a.candidate,n))
        subprocess.run(['git','apply','--whitespace=error',patch],cwd=d,check=True)
        s,l,r=[read(d,n) for n in [S,L,R]]
        need(r.index('ensureControls(w);')<r.index('LiveShadowsR27.PAIR_STATES,false'),'ordering')
        need(l.index('b.after = b.before')<l.index('ImprovementStoreR31.appendFreezeCost(')<l.index('b.guardAfter(sourceGuard)'),'guard ordering')
        need('typedChoice=!pair&&' in l and 'out.put("eligibleForQ06",false)' in s and 'if(pair&&frozen!=2)' in l,'observer')
        sql=db_test(read(a.candidate,S),s,l,read(a.candidate,'SchemaR27'))
        java=java_test(d,a.candidate,s,l)
    return dict(scope='CONTROLLED_SQL_AND_JAVA_METHODS_ONLY',field=tables,prePatchProductionCalls=dict(permitsPairFreeze=0,appendFreezeCost=0,isEligibleForChampionReplacement=0),patch=sha(patch.read_bytes()),sql=sql,java=java)
if __name__=='__main__':
    cli=argparse.ArgumentParser()
    for name in ['candidate','source','field','plan']:cli.add_argument('--'+name,type=Path,required=True)
    print(json.dumps(main(cli.parse_args()),sort_keys=True,indent=2,allow_nan=False))
