"""R17 W07. Execute production transfer and SQL against a temporary catalog on the host."""
from pathlib import Path
import argparse, subprocess, tempfile, json, sqlite3, re

pkg="com.ethk3.novaonepro.strategyv2"
head="package "+pkg+";\nimport java.util.*;\nimport android.database.Cursor;\nimport android.database.sqlite.SQLiteDatabase;\n"
def check(ok,what):
    if not ok: raise AssertionError(what)
def cut(s,a,b):
    return s[s.index(a):s.index(b,s.index(a))]
def run(root,work):
    src=root/'app/src/main/java/com/ethk3/novaonepro/strategyv2'
    def read(name):return (src/(name+'.java')).read_text()
    def write(name,body):(work/(name+'.java')).write_text(body)
    store=read("AtomPublicationStoreR31")
    ctx=read("ResearchContextR30R1")
    updated="TypedRulePageR17 readRulesR342" in store
    for name in "PolicySpecR27 StatsR27 HashingSU1 PolicyContractR30 ResearchContractR30R1 TypedGenerationRuleR342 JsonR27".split():
        write(name,read(name))
    if updated:write("TypedRulePageR17",read("TypedRulePageR17"))
    ast=read("PolicyAstR27")
    write("PolicyAstR27",ast[:ast.index('\n', ast.index('    public static final List<Integer> FAMILY_LEAVES'))]+'\n'+ast[ast.index("    public static List<Node> nodes"):])
    f=read("FormulaIdentityR341")
    write("FormulaIdentityR341",head+cut(f,'public final class FormulaIdentityR341','    public static final class Abi')+
          cut(f,'    private static PolicyAstR27.Node normalize','    static String structure(ModelGenomeSU2')+'}')
    feature='\n'.join(x for x in read('FeatureCacheR27').splitlines() if 'int[] WINDOWS =' in x or 'int[] HALF_LIVES =' in x)
    gate=cut(read("BirthGateR27"),'    public static Verdict candidateContract','    public Verdict checkCandidate')
    write("Types",head+'''
class ResearchStoreR30R1 { static class StaleResearch extends IllegalStateException{} }
class ResearchInputPinR30R1 {
 static String stale="";
 static boolean invalid(SQLiteDatabase db,String key){return key.equals(stale);}
 static long admittedRevisionR341(SQLiteDatabase db,String key){if(invalid(db,key))throw new ResearchStoreR30R1.StaleResearch();return 1L;}
}
class FrozenConfirmationR30 { static String abi="A";static String currentSemantics(){return abi;} }
class FeatureCacheR27 {'''+feature+'''}
class SetIntersectionPolicyR30 {'''+next(x for x in read("SetIntersectionPolicyR30").splitlines() if 'boolean exact(PolicySpecR27' in x)+'''}
class BirthGateR27 {
 enum Reason{TYPE}
 static class Verdict { boolean ok; Verdict(boolean ok,Reason r,String x,Object a){this.ok=ok;} }
 static void propagateRuntimeDependencyR31(RuntimeException e){throw e;}
 static Verdict reject(Reason r,String reason){return new Verdict(false,r,reason,null);}
 '''+gate+'''}
class EvalContextR27 {
 static class Data{long[] ordinals={101,201};}
 static class Split{int trainFrom=0,selectTo=2;}
 Data data=new Data();Split split=new Split();
}
''')
    write("BuildConfig",'package com.ethk3.novaonepro; public class BuildConfig {public static final String SOURCE_COMMIT_R26="test";}')
    write("Log",'package android.util; public class Log {public static void w(String tag,String s){}}')
    write("Cursor",'''package android.database;
import java.util.List;
public class Cursor implements AutoCloseable{
 private int at=-1;
 private final List<List<Object>> rows;
 public Cursor(List<List<Object>> rows){this.rows=rows;}
 public boolean moveToNext(){return ++at<rows.size();}
 public boolean moveToFirst(){at=-1;return moveToNext();}
 public String getString(int i){return (String)rows.get(at).get(i);}
 public long getLong(int i){return ((Number)rows.get(at).get(i)).longValue();}
 public void close(){}
}
''')
    write("SQLiteDatabase",'''package android.database.sqlite;
import android.database.Cursor;
import java.util.*;
import java.io.*;
import com.ethk3.novaonepro.strategyv2.JsonR27;
public class SQLiteDatabase {
 private final BufferedReader in=new BufferedReader(new InputStreamReader(System.in));
 @SuppressWarnings("unchecked")
 public Cursor rawQuery(String sql,String[] args) {
  System.out.println(JsonR27.write(Arrays.asList("query",sql,args==null?Collections.emptyList():Arrays.asList(args))));
  try{return new Cursor((List<List<Object>>) JsonR27.parse(in.readLine()));}
  catch(IOException e){throw new RuntimeException(e);}
 }
 public void execSQL(String sql,Object[] args){System.out.println(JsonR27.write(Arrays.asList("exec",sql,Arrays.asList(args))));}
}
''')
    signature='    static TypedRulePageR17 readRulesR342(' if updated else '    static List<TypedGenerationRuleR342> readRulesR342('
    write("AtomPublicationStoreR31",head+'''
class AtomPublicationStoreR31 {
 static final String RULES_R342="r342_typed_generation_rule", RULE_USES_R342="r342_typed_generation_rule_use";
 static boolean ruleSchemaReadyR342(SQLiteDatabase db,String[] d){return true;}
 static String[] catalogDdlR342(){return null;}
 static String[] ruleDdlR342(){return null;}
'''+cut(store,signature,'    private AtomPublicationStoreR31()')+'}')
    propose=cut(ctx,' List<PolicySpecR27> proposeRuleR342',' private String stageRuleTransferR342')
    consumption=cut(read('ResearchConsumptionStoreR31'),'    private static void completeRuleUseWithinR342','    /** Reads the staged immutable action')
    fields=('TypedRulePageR17 typedPageR17;'+cut(ctx,' String nextTypedScanR17',' Map<String,String> typedAttemptsR17')) if updated else 'List<TypedGenerationRuleR342> typedRulesR342;'
    load=('typedPageR17=AtomPublicationStoreR31.readRulesR342(db,datasetHash,1,101,201,saved);' if updated else 'typedRulesR342=AtomPublicationStoreR31.readRulesR342(db,datasetHash,101);')
    after=('String next=nextTypedScanR17(generation); if(next!=null)saved=next; if(capacity>=2&&typedPageR17!=null){turn=typedPageR17.turn(); checked=typedPageR17.attempts.size();}' if updated else 'checked=typedRulesR342.size();')
    write("Probe",head+'''class Probe {
 String datasetHash=StatsR27.sha256("target"); String saved;
 Map<String,TypedGenerationRuleR342> ruleByChildR342=new LinkedHashMap<>();
 List<PolicySpecR27> generatedVariantsR344=Collections.emptyList(); int generatedAtR344;
 SQLiteDatabase db=new SQLiteDatabase();
 int generation=0,checked=0; long turn=0; List<PolicySpecR27> last;
 '''+fields+propose+consumption+'''
 PolicySpecR27 policy(String ast) {
  return new PolicySpecR27(PolicyAstR27.parse(ast),1,PolicySpecR27.Rule.QUANTILE,0,.15,1,true,.01,.01,
   new PolicySpecR27.Meta("I09","TEST",Collections.emptyList(),1,42,"test"));
 }
 TypedGenerationRuleR342 rule(int id) {
  return TypedGenerationRuleR342.induct(policy("(sub (zscore (freq 1 8)) (sub (zscore (trans1)) (zscore (gap 1))))"),StatsR27.sha256("a"),
    policy("(sub (zscore (freqnb 1 32)) (sub (zscore (trans2)) (zscore (gaprank 1))))"),StatsR27.sha256("b"),
    StatsR27.sha256("source"+id),1,1,100,"A");
 }
 void add(int id,long time,boolean bad) {
  TypedGenerationRuleR342 r=rule(id);
  db.execSQL("INSERT INTO r342_typed_generation_rule VALUES (?,?,?,?,?,?,?,?,?)",new Object[]{
   r.ruleId,r.shapeHash,r.dataset,1,"A",1,100,bad?"{}":r.encodeCanonical(),time});
 }
 void init() {saved=null;db.execSQL("DELETE FROM r342_typed_generation_rule",new Object[]{});}
 String read(int capacity) {
  '''+load+'''
  generation++;
  last=proposeRuleR342(new EvalContextR27(),generation,capacity);
  checked=0;
  '''+after+'''
  if(checked>4)throw new AssertionError("page budget");
  if(last.isEmpty())return "-";
  if(last.size()!=2)throw new AssertionError("child budget");
  saved=(String)JsonR27.parse(JsonR27.write(saved));
  return ruleByChildR342.get(last.get(0).policyHash()).ruleId;
 }
 void consume(String ruleId,boolean legacy,boolean tamper){
  PolicySpecR27 c=last.get(0); Map<String,Object> body=new HashMap<>();
  body.put("typedRule",ruleId);body.put("ruleTransferDataset",datasetHash);body.put("candidate",c.fullJson());
  if(!legacy)body.put("typedRuleTurnR17",tamper?-1L:turn);
  completeRuleUseWithinR342(db,"run","p"+generation,c.policyHash(),generation,(Map<?,?>)JsonR27.parse(JsonR27.write(body)),new HashMap<>());
 }
 void test(){
  Map<String,Object> out=new LinkedHashMap<>();
  db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,1,101,201,'run')",new Object[]{datasetHash});
  init();for(int i=0;i<8;i++)add(i,1,false);
  List<String> trace=new ArrayList<>();for(int i=0;i<8;i++)trace.add(read(2));
  out.put("sameTimestamp",new HashSet<>(trace).size());out.put("sorted",trace.equals(new ArrayList<>(new TreeSet<>(trace))));
  init();for(int i=0;i<8;i++)add(i,i,i>=4);
  out.put("badPageSkipped",read(2).equals("-")&&read(2).equals(rule(3).ruleId));
  init();for(int i=0;i<8;i++)add(i,10*i,false);
  String first=read(2), before=saved;
  read(0);out.put("capacityPause",Objects.equals(saved,before)&&last.isEmpty());
  add(100,1000,false);add(101,55,false);
  String second=read(2); saved=before;
  out.put("retry",second.equals(read(2)));
  boolean order=second.equals(rule(6).ruleId);for(int i=5;i>=0;i--)order&=read(2).equals(rule(i).ruleId);
  out.put("originalBeforeInserts",order&&read(2).equals(rule(100).ruleId));
  FrozenConfirmationR30.abi="B";out.put("abi",read(2).equals("-"));FrozenConfirmationR30.abi="A";
  init();add(1,1,false);add(2,2,false);ResearchInputPinR30R1.stale=rule(2).dataset;
  out.put("stale",read(2).equals(rule(1).ruleId));ResearchInputPinR30R1.stale="";
  init();add(3,3,false);Set<String> hashes=new HashSet<>();
  for(int i=0;i<3;i++){
   String id=read(2);for(PolicySpecR27 c:last)hashes.add(c.policyHash());
   if(i==0||turn>0)consume(id,i==0,false);
  }
  out.put("uniqueChildren",hashes.size());
  if(turn>0){
   boolean denied=false;
   try {consume(rule(3).ruleId,false,true);}catch(IllegalStateException expected){denied=true;}
   out.put("badTurnRejected",denied);
  }
  init();add(4,1,false);add(5,2,false);
  db.execSQL("UPDATE r342_typed_generation_rule SET canonical='{' WHERE created_at=2",new Object[]{});
  try{out.put("truncatedSkipped",read(2).equals(rule(4).ruleId));}
  catch(IndexOutOfBoundsException malformed){out.put("truncatedSkipped",false);}
  init();add(6,1,false);add(7,2,false);
  db.execSQL("UPDATE r342_typed_generation_rule SET source_revision=2 WHERE created_at=2",new Object[]{});
  out.put("revisionMismatchSkipped",read(2).equals(rule(6).ruleId));
  System.out.println(JsonR27.write(Arrays.asList("result",out)));
 }
 public static void main(String[] args){new Probe().test();}
}
''')
    db=sqlite3.connect(':memory:')
    for table in ('r342_typed_generation_rule','r342_typed_generation_rule_use'):
        ddl=re.search(r'"(CREATE TABLE IF NOT EXISTS '+table+r'\([^"]+)"',store).group(1)
        db.execute(ddl)
    db.execute('CREATE TABLE r30r1_analysis_run(dataset_hash TEXT,source_revision INTEGER,from_ordinal INTEGER,through_ordinal INTEGER,run_id TEXT)')
    files=list(map(str,work.glob('*.java')))
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',str(work),*files],check=True)
    result={}
    with subprocess.Popen(['java','-cp',str(work),pkg+'.Probe'],text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE) as proc:
        try:
            for line in proc.stdout:
                msg=json.loads(line)
                if msg[0]=='result':result=msg[1];continue
                rows=db.execute(msg[1],msg[2])
                if msg[0]=='query':
                    proc.stdin.write(json.dumps(rows.fetchall())+'\n')
                    proc.stdin.flush()
        finally:
            proc.stdin.close()
        check(proc.wait()==0,"Java probe failed")
    result["useReceipts"]=db.execute('select count(*) from r342_typed_generation_rule_use').fetchone()[0]
    db.close()
    print(json.dumps(result,sort_keys=True),flush=True)
    check(result==dict(sameTimestamp=8,truncatedSkipped=True,revisionMismatchSkipped=True,sorted=True,badPageSkipped=True,capacityPause=True,retry=True,
          originalBeforeInserts=True,abi=True,stale=True,uniqueChildren=6,badTurnRejected=True,useReceipts=3),"MX01 traversal/identity failed")
    check("loop.typedRuleScanR17" in read("RuntimeR27") and 's.put("typedRuleScanR17"' in read("EvolutionLoopR27") and
          'l.typedRuleScanR17=' in read("EvolutionLoopR27") and 'typedPageR17.selected;' in ctx and 'product.put("typedRuleTurnR17"' in ctx,
          'missing production wiring')
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=Path,required=True)
    with tempfile.TemporaryDirectory() as tmp:run(p.parse_args().source,Path(tmp))
