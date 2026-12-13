package com.ethk3.novaonepro.r952;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;import java.util.*;
/** Certificate/Research reads exactly four master300 rings; later checkpoints require an isolated immutable-input PIT replay. */
public final class MatrixPolicyViewsCP12 {
 private MatrixPolicyViewsCP12(){}
 public static final class View {
  public final String matrixId,payloadHash,viewHash,throughIssue,policyHash,sourceFence;public final long version;public final int window;public final boolean replayed;
  public final Map<String,double[]> metrics;
  private View(MatrixSnapshotBusR952.CheckpointCP4 cp,MatrixProjectionCP12.State state,int window,String sourceFence,boolean replayed){matrixId=cp.matrixId;payloadHash=cp.payloadHash;throughIssue=cp.throughIssue;version=cp.version;this.window=window;this.sourceFence=sourceFence;this.replayed=replayed;policyHash=MatrixProjectionCP12.POLICY_VIEWS_HASH;viewHash=MatrixProjectionCP12.hash("CP12_POLICY_VIEW|"+sourceFence+'|'+MatrixProjectionCP12.viewHash(cp.matrixId,cp.payloadHash,cp.version,window));Map<String,double[]> m=new LinkedHashMap<>();for(Map.Entry<String,double[]> entry:MatrixProjectionCP12.metricsWindow(state,window).entrySet())m.put(entry.getKey(),entry.getValue().clone());metrics=Collections.unmodifiableMap(m);}
  public double scalar(String key){double[] value=metrics.get(key);if(value==null||value.length!=1||!Double.isFinite(value[0]))throw new IllegalStateException("MATRIX_METRIC_UNAVAILABLE/"+key);return value[0];}
 }
 public static Map<String,View> readAtCP12(SQLiteDatabase db,String freezeHash,String throughIssue){
  if(db.inTransaction()||!com.ethk3.novaonepro.TargetIssueResolver.isValid(throughIssue))throw new IllegalArgumentException("MATRIX_POLICY_READ_SCOPE");
  String target=com.ethk3.novaonepro.TargetIssueResolver.next(throughIssue).targetIssue;Map<String,View> out=new LinkedHashMap<>();
  try(MemoryBudgetCP4.Lease scratch=com.ethk3.novaonepro.RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(1572864)){
   for(MatrixProjectionCP12.Type type:types()){
    MatrixProjectionCP12.Spec spec=MatrixSourceRouterCP12.frozenPolicySpecCP12(type,freezeHash,300);MatrixSnapshotBusR952.CheckpointCP4 cp=MatrixSnapshotBusR952.readAtCP4(db,spec.matrixId,spec.manifest,target);MatrixProjectionCP12.State state;String fence;boolean replayed;
    replayed=cp==null||!cp.throughIssue.equals(throughIssue);
    String before=MatrixRevisionR24.fence(db,spec.matrixId);
    cp=MatrixReceiptReplayR24.verified(db,spec,throughIssue,replayed?null:cp);
    if(cp==null)throw new IllegalStateException("WAIT_MATRIX_CHECKPOINT/"+type.name()+"/"+throughIssue);
    state=MatrixProjectionCP12.decode(spec,cp.payload());
    if(!before.equals(MatrixRevisionR24.fence(db,spec.matrixId)))
     throw new IllegalStateException("MATRIX_EVIDENCE_CHANGED_DURING_PREPARE");
    fence=sourceFenceR24(spec,throughIssue,before,replayed?"REPLAY":storedFence(cp));
    for(int window:new int[]{20,50,100,300}){View view=new View(cp,state,window,fence,replayed);out.put(type.name()+"/"+window,view);}
   }
  }return Collections.unmodifiableMap(out);
 }
 /** Writer fence hashes source identities only. Numerical ring decoding is exclusively outside the write transaction. */
 public static boolean fenceCP12(SQLiteDatabase db,String freezeHash,String throughIssue,Map<String,View> views){
  if(!db.inTransaction()||views==null||views.size()!=16)throw new IllegalStateException("MATRIX_POLICY_FENCE_SCOPE");
  for(MatrixProjectionCP12.Type type:types()){View view=views.get(type.name()+"/300");if(view==null||!view.throughIssue.equals(throughIssue))return false;MatrixProjectionCP12.Spec spec=MatrixSourceRouterCP12.frozenPolicySpecCP12(type,freezeHash,300);String fence;
   if(!view.replayed){try(Cursor c=db.rawQuery("SELECT version,through_issue,last_receipt,payload_hash,schema_hash FROM research_matrix_checkpoint_v2 WHERE matrix_id=?",new String[]{spec.matrixId})){if(!c.moveToFirst())return false;fence=MatrixProjectionCP12.hash("CP12_POLICY_STORED|"+spec.matrixId+'|'+c.getLong(0)+'|'+c.getString(1)+'|'+c.getString(2)+'|'+c.getString(3)+'|'+c.getString(4));}}
   else fence="REPLAY";
   fence=sourceFenceR24(spec,throughIssue,MatrixRevisionR24.fence(db,spec.matrixId),fence);
   if(!view.sourceFence.equals(fence))return false;
  }return true;
 }
 private static String storedFence(MatrixSnapshotBusR952.CheckpointCP4 cp){return MatrixProjectionCP12.hash("CP12_POLICY_STORED|"+cp.matrixId+'|'+cp.version+'|'+cp.throughIssue+'|'+cp.lastReceipt+'|'+cp.payloadHash+'|'+cp.schemaHash);}
 private static MatrixProjectionCP12.Type[] types(){return new MatrixProjectionCP12.Type[]{MatrixProjectionCP12.Type.CandidateWindowMatrix,MatrixProjectionCP12.Type.CandidateErrorMatrix,MatrixProjectionCP12.Type.ConfidenceMatrix,MatrixProjectionCP12.Type.ResidualMatrix};}
 private static String sourceFenceR24(MatrixProjectionCP12.Spec spec,String through,String revision,String input){
  return MatrixProjectionCP12.hash("R24_POLICY_SOURCE|"+spec.matrixId+'|'+through+'|'+revision+'|'+input);
 }
}
