package com.ethk3.novaonepro.r952;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;import java.util.*;import com.ethk3.novaonepro.*;
/** Exact immutable Matrix endpoint for staged certificate external gates; never rewinds the producer checkpoint. */
public final class MatrixEvidenceReadCP12 {
 private MatrixEvidenceReadCP12(){}
 public static final class View {public final MatrixProjectionCP12.Spec spec;public final MatrixSnapshotBusR952.CheckpointCP4 checkpoint;public final List<MatrixProjectionCP12.Sample> samples;public final String sourceFence,proof;public final boolean replayed;private View(MatrixProjectionCP12.Spec spec,MatrixSnapshotBusR952.CheckpointCP4 cp,MatrixProjectionCP12.State state,String fence,boolean replayed){this.spec=spec;checkpoint=cp;samples=state.samplesCopy();sourceFence=fence;this.replayed=replayed;proof=MatrixProjectionCP12.hash("CP12_MATRIX_EVIDENCE_VIEW|"+spec.matrixId+'|'+cp.payloadHash+'|'+cp.version+'|'+cp.throughIssue+'|'+cp.lastReceipt+'|'+fence+'|'+replayed);}}
 public static View readAtCP12(SQLiteDatabase db,MatrixProjectionCP12.Spec spec,String through){
  if(db.inTransaction())throw new IllegalStateException("MATRIX_EVIDENCE_PREPARE_IN_WRITER");if(spec.window!=300||!TargetIssueResolver.isValid(through))throw new IllegalArgumentException("MATRIX_EVIDENCE_SCOPE");String before=MatrixRevisionR24.fence(db,spec.matrixId);MatrixSnapshotBusR952.CheckpointCP4 cp=MatrixSnapshotBusR952.readAtCP4(db,spec.matrixId,spec.manifest,TargetIssueResolver.next(through).targetIssue);MatrixProjectionCP12.State state;boolean replayed;
  replayed=cp==null||!cp.throughIssue.equals(through);
  cp=MatrixReceiptReplayR24.verified(db,spec,through,replayed?null:cp);
  if(cp==null)return null;
  state=MatrixProjectionCP12.decode(spec,cp.payload());
  if(!before.equals(MatrixRevisionR24.fence(db,spec.matrixId)))throw new IllegalStateException("MATRIX_EVIDENCE_CHANGED_DURING_PREPARE");return new View(spec,cp,state,before,replayed);
 }
 public static String revisionFenceCP12(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT COUNT(*),COALESCE(MAX(generation),0) FROM research_row_revision_v2 WHERE source_table IN('research_matrix_input_cp12','research_projection_ack_v2')",null)){if(!c.moveToFirst())throw new IllegalStateException("MATRIX_EVIDENCE_REVISION");return MatrixProjectionCP12.hash("CP12_MATRIX_EVIDENCE_REVISION|"+c.getLong(0)+'|'+c.getLong(1));}}
 public static boolean fenceIdentityCP12(SQLiteDatabase db,String id,String manifest,long version,String payloadHash,String through,String receipt,String schema,String sourceFence,boolean replayed){if(!db.inTransaction())throw new IllegalStateException("MATRIX_EVIDENCE_FENCE_TX");if(!sourceFence.equals(MatrixRevisionR24.fence(db,id)))return false;if(replayed)return true;try(Cursor c=db.rawQuery("SELECT feature_manifest_hash,version,payload_hash,through_issue,last_receipt,schema_hash FROM research_matrix_checkpoint_v2 WHERE matrix_id=?",new String[]{id})){return c.moveToFirst()&&manifest.equals(c.getString(0))&&version==c.getLong(1)&&payloadHash.equals(c.getString(2))&&through.equals(c.getString(3))&&receipt.equals(c.getString(4))&&schema.equals(c.getString(5));}}
}
