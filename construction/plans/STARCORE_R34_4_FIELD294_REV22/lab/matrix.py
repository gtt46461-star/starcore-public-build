"""Exercise the real prefix projector, matrix codec and old/new capture choice.
SQLite, PIT container, budget provider and checkpoint container are host doubles.
"""
from host import *
def run(src,edited):
    with tempfile.TemporaryDirectory() as d:
        tmp=P(d)
        for k in 'TargetIssueResolver V50Enums strategyv2/StatsR27 strategyv2/JsonR27 r952/MatrixMetricsCP11 r952/MatrixProjectionCP12 r952/AtomWindowCP4 r952/AtomEvaluatorCP4 r952/MemoryBudgetCP4'.split():
            shutil.copy(src/J/(k+'.java'),tmp)
        def read(k,tree=src):return (tree/J/'r952'/(k+'.java')).read_text()
        s=read('MatrixHistoricalDrawCP12')
        methods=s[s.index(' private static final Pattern PART'):s.index(' public static int requiredHistoryCP12')]+part(s,'static MatrixSnapshotBusR952.CheckpointCP4 checkpointFromPitCP12(')+part(s,'private static MatrixSnapshotBusR952.CheckpointCP4 project(')+part(s,'private static void need(')
        old=read('MatrixBindingsCP12')
        a=old.index('   MatrixSnapshotBusR952.CheckpointCP4 cp=MatrixSnapshotBusR952.readAtCP4')
        before=old[a:old.index('   Map<String,double[]> metrics=',a)].replace('program.ast.position','position')
        after=part(read('MatrixBindingsCP12',edited),'static MatrixSnapshotBusR952.CheckpointCP4 inputR22(')
        policies='\n'.join(x for x in read('AtomRegimePolicyCP12').splitlines() if 'public static final String POLICY=' in x or 'public static final String[] LABELS=' in x)
        ordinal=part(read('MatrixSourceRouterCP12'),'public static long issueOrdinal(')
        (tmp/'Types.java').write_text('package '+PKG+'; class Models{static class Draw{String issue;long openTime;boolean isValid(){throw new AssertionError();}}} class AppConfig{static String LOTTERY_CODE;} class DatabaseCoordinator{static String GAME_CODE;}')
        code='package '+PKG+'.r952;\nimport java.util.*;import java.util.regex.*;import '+PKG+'.TargetIssueResolver;import static '+PKG+'.r952.MatrixProjectionCP12.*;\n'
        code+='class MatrixHistoricalDrawCP12{'+methods+'} class AtomRegimePolicyCP12{'+policies+'} class MatrixSourceRouterCP12{'+ordinal+'}\n'
        code+=r'''
class SQLiteDatabase {}
class RuntimeMemoryGuardR811 { static MemoryBudgetCP4 algorithmAtomMatrixBudget(){return new MemoryBudgetCP4(16L<<20);} }
class PitRow{String issue; long openTime; int i; PitRow(int k){i=k;issue="20261102"+(10000+k+"").substring(1);openTime=60000L*i;} int getNumberAtPosition(int p){return (i+p-1)%10+1;}}
class PITSnapshotContractR952 {
 String targetIssue="202611020151",lastIssue="202611020150"; List<PitRow> history=new ArrayList<>();
 PITSnapshotContractR952(){for(int i=150;i>0;i--)history.add(new PitRow(i));}
 void requireConsecutive(){} // project separately uses the real TargetIssueResolver on every pair
}
class MatrixSnapshotBusR952 {
 static class CheckpointCP4 {
  String throughIssue,schemaHash,matrixId; byte[] bytes;
  CheckpointCP4(String ty,String part,int n,String m,String schema,long v,String last,String r,long count,byte[] b){
   this.schemaHash=schema;this.throughIssue=last;this.matrixId=new Spec(Type.valueOf(ty),part,n,m).matrixId;bytes=b;}
 }
 static CheckpointCP4 stored;
 static CheckpointCP4 readAtCP4(SQLiteDatabase db,String id,String manifest,String target){return stored;}
}
class MatrixBindingsCP12 {
 static class Ref {
  Type type=Type.ConditionalTransitionMatrix; int window=50; String manifest=hash("test");
  String partition(int pos){return "position:"+pos+"|lag:1|regime:1|regimePolicy:"+AtomRegimePolicyCP12.POLICY_HASH;}
 }
 static void need(boolean v,String why){if(!v)throw new IllegalArgumentException(why);}
 static MatrixSnapshotBusR952.CheckpointCP4 replayAt(SQLiteDatabase db,Spec spec,PITSnapshotContractR952 pit){throw new IllegalArgumentException("REQUIRE_STORED_RECEIPT");}
 static MatrixSnapshotBusR952.CheckpointCP4 initial(SQLiteDatabase db,Ref ref,int position,Spec spec,PITSnapshotContractR952 pit){
 '''+before+'return cp;\n}\n'+after+r'''
 static String measure(Spec spec,MatrixSnapshotBusR952.CheckpointCP4 cp){
  State s=decode(spec,cp.bytes);Map<String,double[]> m=metrics(s);
  return "["+s.throughOrdinal()+","+s.samples()+","+m.get("rowSupport1_9")[0]+","+m.get("row1_9")[0]+"]";
 }
 public static void main(String[] args){
  PITSnapshotContractR952 pit=new PITSnapshotContractR952();Ref ref=new Ref();
  Spec spec=new Spec(ref.type,ref.partition(1),ref.window,ref.manifest);
  MatrixSnapshotBusR952.CheckpointCP4 full=MatrixHistoricalDrawCP12.checkpointFromPitCP12(ref,1,pit);
  State partial=empty(spec);
  for(int i=141;i<=150;i++){
    long k=MatrixSourceRouterCP12.issueOrdinal(new PitRow(i).issue);
    apply(partial,k,new Sample(k,0,(i-1)%10,i%10,1,0,0,0,0,0),null);
  }
  MatrixSnapshotBusR952.stored=new MatrixSnapshotBusR952.CheckpointCP4(ref.type.name(),spec.partition,50,ref.manifest,SCHEMA_HASH,1,pit.lastIssue,hash("partial"),partial.samples(),encode(partial));
  System.out.println(measure(spec,full));
  System.out.println(measure(spec,initial(null,ref,1,spec,pit)));
  System.out.println(measure(spec,inputR22(null,ref,1,spec,pit)));
  for(int t=0;t<4;t++){
    PITSnapshotContractR952 p=new PITSnapshotContractR952();Ref r=new Ref();
    if(t==0)p.history.remove(149);
    if(t==1)p.history.get(38).issue=p.history.get(37).issue;
    if(t==2)p.targetIssue="202611020152";
    if(t==3){r.type=Type.FailureMatrix;MatrixSnapshotBusR952.stored=null;}
    try{inputR22(null,r,1,t==3?new Spec(r.type,"proof",50,r.manifest):spec,p);throw new AssertionError();}
    catch(IllegalArgumentException expected){System.out.println(expected.getMessage());}
  }
 }
}'''
        (tmp/'Probe.java').write_text(code)
        compile_java(tmp)
        rows=sp.check_output(['java','-cp',d,PKG+'.r952.MatrixBindingsCP12']).decode().splitlines()
    train,before,after=map(json.loads,rows[:3])
    need(train==after and before[0]==train[0] and before[1:]==[10,1,.25] and train[1:]==[50,5,.55],'projection')
    need(rows[3:]==['WAIT_MATRIX_HISTORY','DRAW_MATRIX_PIT_SEQUENCE','DRAW_MATRIX_TARGET_GAP','REQUIRE_STORED_RECEIPT'],'negative controls')
    return dict(scope='HOST_SYNTHETIC_PARTIAL_WINDOW',columns=['ordinal','samples','rowSupport1_9','row1_9'],projected=train,before=before,after=after,rejected=rows[3:])
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1]),P(sys.argv[2])),sort_keys=True,indent=2))
