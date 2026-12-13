package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.RuntimeMemoryGuardR811;
import java.util.*;
import java.util.regex.*;

/** One strict prefix-only Draw-Matrix algorithm shared by SCDEV training and live PIT binding.
 * No current checkpoint or target draw label is read. Non-draw evidence still requires old receipts. */
public final class MatrixHistoricalDrawCP12 {
 private MatrixHistoricalDrawCP12(){}
 private static final Pattern PART=Pattern.compile("position:([1-9]|10)(?:\\|sourcePosition:([1-9]|10))?(?:\\|lag:([1-9][0-9]{0,3}))?(?:\\|regime:([0-4])\\|regimePolicy:([0-9a-f]{64}))?");
 interface Prefix {int size();String target();String issue(int i);long time(int i);int digit(int i,int p);}
 static final class Partition {
  final int position,source,lag,regime;
  Partition(MatrixBindingsCP12.Ref ref,int p){
   this(ref.type,ref.partition(p));
   if(regime>=0)need(ref.metric.startsWith("row"+regime+"_")||ref.metric.startsWith("rowCounts"+regime+"_"),"DRAW_MATRIX_REGIME_AXIS");
  }
  Partition(MatrixProjectionCP12.Type type,String partition){
   Matcher m=PART.matcher(partition);need(m.matches(),"DRAW_MATRIX_PARTITION");
   position=Integer.parseInt(m.group(1));source=m.group(2)==null?position:Integer.parseInt(m.group(2));
   lag=m.group(3)==null?0:Integer.parseInt(m.group(3));regime=m.group(4)==null?-1:Integer.parseInt(m.group(4));
   if(type==MatrixProjectionCP12.Type.TransitionMatrix||type==MatrixProjectionCP12.Type.ConditionalTransitionMatrix)
    need(lag>0,"DRAW_MATRIX_LAG_REQUIRED");
   if(type==MatrixProjectionCP12.Type.ConditionalTransitionMatrix)
    need(regime>=0&&AtomRegimePolicyCP12.POLICY_HASH.equals(m.group(5)),"DRAW_MATRIX_REGIME_POLICY");
   else need(regime<0,"DRAW_MATRIX_REGIME_UNEXPECTED");
  }
  int required(MatrixProjectionCP12.Type type,int window){
   int width=type==MatrixProjectionCP12.Type.DriftMatrix?2*window:window;
   int total=width+Math.max(lag,regime>=0?100:0);
   need(total<=5000,"MATRIX_WINDOW_PLUS_WARMUP_OR_LAG_EXCEEDS_5000");
   return total;
  }
 }
 static boolean drawable(MatrixProjectionCP12.Type t){
  switch(t){
   case FrequencyMatrix:case OmissionMatrix:case TransitionMatrix:case ConditionalTransitionMatrix:case DriftMatrix:return true;
   default:return false;
  }
 }
 public static boolean isDrawRefCP12(MatrixBindingsCP12.Ref ref){return drawable(ref.type)&&PART.matcher(ref.partition(1)).matches();}
 public static int minimumHistoryCP12(MatrixBindingsCP12.Ref ref){
  return isDrawRefCP12(ref)?new Partition(ref,1).required(ref.type,ref.window):0;
 }
 public static int requiredHistoryCP12(Object canonicalMatrixRefs){int maximum=0;for(Object raw:CandidateAstR952.array(canonicalMatrixRefs)){MatrixBindingsCP12.Ref ref=new MatrixBindingsCP12.Ref(new FeatureManifestR952.MatrixRef(CandidateAstR952.object(raw)));maximum=Math.max(maximum,minimumHistoryCP12(ref));}return maximum;}
 public static int requiredHistoryCP12(FeatureManifestR952 manifest){int maximum=0;for(FeatureManifestR952.MatrixRef raw:manifest.matrixSpecRefs)maximum=Math.max(maximum,minimumHistoryCP12(new MatrixBindingsCP12.Ref(raw)));return maximum;}
 public static boolean requiresStoredReceiptsCP12(CandidateCompilerR952.Program program){return requiresStoredReceiptsCP12(program.ast,program.manifest);}
 public static boolean requiresStoredReceiptsCP12(CandidateAstR952 ast,FeatureManifestR952 manifest){for(MatrixBindingsCP12.Ref ref:MatrixBindingsCP12.validate(ast,manifest))if(!isDrawRefCP12(ref))return true;return false;}
 public static Map<String,TypedAtomMoleculeGraphR930.Value> evaluateCP12(CandidateCompilerR952.Program program,final DevelopmentInputCP9.Input input,final int targetIndex){
  need(input!=null&&targetIndex>0&&targetIndex<input.rowCount(),"DRAW_MATRIX_TRAIN_TARGET");
  Prefix prefix=new Prefix(){public int size(){return targetIndex;}public String target(){return input.issue(targetIndex);}public String issue(int i){need(i>=0&&i<targetIndex,"DRAW_MATRIX_TARGET_LABEL_FORBIDDEN");return input.issue(i);}public long time(int i){need(i>=0&&i<targetIndex,"DRAW_MATRIX_TARGET_LABEL_FORBIDDEN");return input.openTime(i);}public int digit(int i,int p){need(i>=0&&i<targetIndex,"DRAW_MATRIX_TARGET_LABEL_FORBIDDEN");return input.actual(i,p)-1;}};
  Map<String,TypedAtomMoleculeGraphR930.Value> result=new TreeMap<>();for(MatrixBindingsCP12.Ref ref:MatrixBindingsCP12.validate(program.ast,program.manifest))if(isDrawRefCP12(ref)){MatrixSnapshotBusR952.CheckpointCP4 cp=project(ref,program.ast.position,prefix);Selected s=select(ref,program.ast.position,prefix,cp);result.put(ref.node(),new MatrixBindingsCP12.Frozen(ref,ref.partition(program.ast.position),cp,s.value,s.present).atomValue(prefix.time(prefix.size()-1)));}return Collections.unmodifiableMap(result);
 }
 static MatrixSnapshotBusR952.CheckpointCP4 checkpointFromPitCP12(
          MatrixBindingsCP12.Ref ref,int position,final PITSnapshotContractR952 pit){
  new Partition(ref,position); // Also enforce the requested metric axis on every cache hit.
  MatrixProjectionCP12.Spec spec=new MatrixProjectionCP12.Spec(ref.type,ref.partition(position),ref.window,ref.manifest);
  return MatrixWarmR24.capture(spec,pit,Long.MAX_VALUE,RuntimeMemoryGuardR811.algorithmAtomMatrixBudget());
 }
 static MatrixSnapshotBusR952.CheckpointCP4 replayR24(MatrixProjectionCP12.Spec spec,
          final PITSnapshotContractR952 pit,long deadline){
  return project(spec,new Prefix(){
   public int size(){return pit.history.size();}
   public String target(){return pit.targetIssue;}
   private int index(int i){
    need(i>=0&&i<size(),"DRAW_MATRIX_TARGET_LABEL_FORBIDDEN");
    return size()-1-i;
   }
   public String issue(int i){return pit.issueAtR24(index(i));}
   public long time(int i){return pit.openAtR24(index(i));}
   public int digit(int i,int p){return pit.numberAtR24(index(i),p)-1;}
  },deadline);
 }
 private static final class Selected {final double value;final boolean present;Selected(double v,boolean p){value=v;present=p;}}
 private static Selected select(MatrixBindingsCP12.Ref ref,int position,Prefix prefix,MatrixSnapshotBusR952.CheckpointCP4 cp){MatrixProjectionCP12.Spec spec=new MatrixProjectionCP12.Spec(ref.type,ref.partition(position),ref.window,ref.manifest);Map<String,double[]> metrics=MatrixProjectionCP12.metrics(MatrixProjectionCP12.decode(spec,cp.payload()));int[] source=ref.metricSourceCP13(position);String metric=MatrixBindingsCP12.resolveMetricCP12(ref.metric,prefix.digit(prefix.size()-source[1],source[0]));String[] pieces=metric.split("~",-1);double[] values=metrics.get(pieces[0]);int index=pieces.length==2?Integer.parseInt(pieces[1]):0;boolean present=values!=null&&index<values.length;return new Selected(present?values[index]:0,present);}
 private static MatrixSnapshotBusR952.CheckpointCP4 project(MatrixBindingsCP12.Ref ref,int position,Prefix prefix){
  need(isDrawRefCP12(ref),"DRAW_MATRIX_TYPE");
  new Partition(ref,position);
  return project(new MatrixProjectionCP12.Spec(ref.type,ref.partition(position),ref.window,ref.manifest),
                 prefix,Long.MAX_VALUE);
 }
 private static MatrixSnapshotBusR952.CheckpointCP4 project(MatrixProjectionCP12.Spec spec,Prefix prefix,long end){
  MatrixStepsR24.Page page=MatrixStepsR24.advance(spec,prefix,null,5000,end,false);
  return MatrixStepsR24.finish(spec,prefix,page,end);
 }
 private static void need(boolean value,String code){if(!value)throw new IllegalArgumentException(code);}
}
