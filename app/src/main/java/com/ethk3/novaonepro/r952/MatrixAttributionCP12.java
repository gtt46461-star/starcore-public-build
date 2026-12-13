package com.ethk3.novaonepro.r952;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;import java.util.*;import com.ethk3.novaonepro.*;
/** Independently measured contrasts keyed by immutable freeze/model/manifest/normalizer/binding/node. */
public final class MatrixAttributionCP12 {
 private MatrixAttributionCP12(){}
 public static final class VerifiedStudy {
  public final MatrixProjectionCP12.Spec spec;public final MatrixSnapshotBusR952.CheckpointCP4 checkpoint;public final String nodeQualifiedId,atomSpecHash,bindingIdentity,proof,throughIssue,payloadHash,lastReceipt,schemaHash,sourceFence;public final boolean replayed;public final long version;public final List<MatrixProjectionCP12.Sample> samples;
  private VerifiedStudy(MatrixProjectionCP12.Spec spec,TypedAtomMoleculeGraphR930.NodeSpec node,AtomSpecCP4 atom,String binding,MatrixSnapshotBusR952.CheckpointCP4 checkpoint,MatrixProjectionCP12.State state,String sourceFence,boolean replayed){this.spec=spec;this.checkpoint=checkpoint;this.sourceFence=sourceFence;this.replayed=replayed;nodeQualifiedId=node.qualifiedId();atomSpecHash=atom.specHash;bindingIdentity=binding;throughIssue=checkpoint.throughIssue;payloadHash=checkpoint.payloadHash;lastReceipt=checkpoint.lastReceipt;schemaHash=checkpoint.schemaHash;version=checkpoint.version;samples=state.samplesCopy();proof=MatrixProjectionCP12.hash("CP12_ALL_ATOM_VERIFIED_STUDY|"+spec.matrixId+'|'+version+'|'+payloadHash+'|'+throughIssue+'|'+lastReceipt+'|'+atomSpecHash+'|'+binding+'|'+nodeQualifiedId+'|'+MatrixSourceRouterCP12.ATOM_ALL_STUDY_POLICY_HASH+'|'+sourceFence+'|'+replayed);}
  private VerifiedStudy(VerifiedStudy original){spec=original.spec;checkpoint=null;nodeQualifiedId=original.nodeQualifiedId;atomSpecHash=original.atomSpecHash;bindingIdentity=original.bindingIdentity;proof=original.proof;throughIssue=original.throughIssue;payloadHash=original.payloadHash;lastReceipt=original.lastReceipt;schemaHash=original.schemaHash;sourceFence=original.sourceFence;replayed=original.replayed;version=original.version;samples=Collections.emptyList();}
  /** Prepared certificate retains only fences, never decoded rings or checkpoint byte arrays. */
  public VerifiedStudy fenceOnlyCP12(){return new VerifiedStudy(this);}

 }
 public static VerifiedStudy readStudyCP12(SQLiteDatabase db,String freezeHash,CandidateCompilerR952.Model model,CandidateAstR952 ast,TypedAtomMoleculeGraphR930.NodeSpec node,AtomSpecCP4 atom,String binding,String completedIssue){
  if(db.inTransaction())throw new IllegalStateException("ATOM_STUDY_PREPARE_IN_WRITE");if(model==null||model.isLegacy()||ast==null||ast.formatVersion!=3||!MatrixSourceRouterCP12.consumedAtomsCP12(ast).contains(node))return null;FeatureManifestR952 manifest=FeatureManifestR952.forAst(ast);model.modern().requireManifest(manifest);if(!MatrixSourceRouterCP12.atomBindingIdentityCP12(db,ast,manifest,node,atom).equals(binding))throw new IllegalArgumentException("ATOM_STUDY_BINDING_IDENTITY");MatrixProjectionCP12.Spec spec=MatrixSourceRouterCP12.atomStudySpecCP12(freezeHash,model,manifest,atom,binding,node);
  try(MemoryBudgetCP4.Lease scratch=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(1572864)){
   String fence=MatrixRevisionR24.fence(db,spec.matrixId);
   MatrixSnapshotBusR952.CheckpointCP4 cached=MatrixSnapshotBusR952.readAtCP4(db,spec.matrixId,spec.manifest,TargetIssueResolver.next(completedIssue).targetIssue);
   boolean replayed=cached==null||!completedIssue.equals(cached.throughIssue);
   if(!replayed&&!MatrixProjectionCP12.SCHEMA_HASH.equals(cached.schemaHash))throw new IllegalStateException("ATOM_STUDY_SCHEMA_MISMATCH");
   MatrixSnapshotBusR952.CheckpointCP4 cp=MatrixReceiptReplayR24.verified(db,spec,completedIssue,replayed?null:cached);
   if(cp==null)return null;
   MatrixProjectionCP12.State state=MatrixProjectionCP12.decode(spec,cp.payload());
   if(!fence.equals(MatrixRevisionR24.fence(db,spec.matrixId)))throw new IllegalStateException("ATOM_STUDY_SOURCE_CHANGED_DURING_PREPARE");
   if(state.samples()>300)throw new IllegalStateException("ATOM_STUDY_SAMPLE_BOUND");
   return new VerifiedStudy(spec,node,atom,binding,cp,state,fence,replayed);
  }
 }
 /** Writer-side cheap fence: no binary decode, graph execution or mathematical recomputation. */
 public static boolean fenceStudyCP12(SQLiteDatabase db,VerifiedStudy study){
  if(!db.inTransaction()||study==null)return false;if(!study.sourceFence.equals(MatrixRevisionR24.fence(db,study.spec.matrixId)))return false;if(study.replayed)return true;try(Cursor c=db.rawQuery("SELECT feature_manifest_hash,version,payload_hash,through_issue,last_receipt,schema_hash FROM research_matrix_checkpoint_v2 WHERE matrix_id=?",new String[]{study.spec.matrixId})){return c.moveToFirst()&&study.spec.manifest.equals(c.getString(0))&&study.version==c.getLong(1)&&study.payloadHash.equals(c.getString(2))&&study.throughIssue.equals(c.getString(3))&&study.lastReceipt.equals(c.getString(4))&&study.schemaHash.equals(c.getString(5));}
 }
 public static final class Attribution {
  public final String nodeId,nodeQualifiedId,atomSpecHash,bindingIdentity,proof,throughIssue;public final double mean,se,availability;public final int n;
  private Attribution(String nodeId,VerifiedStudy study,double mean,double se,double availability,int n){this.nodeId=nodeId;nodeQualifiedId=study.nodeQualifiedId;atomSpecHash=study.atomSpecHash;bindingIdentity=study.bindingIdentity;proof=study.proof;throughIssue=study.throughIssue;this.mean=mean;this.se=se;this.availability=availability;this.n=n;}
 }
 public static Map<String,Attribution> readQualifiedCP12(SQLiteDatabase db,String freezeHash,CandidateCompilerR952.Model model,CandidateAstR952 ast,String completedIssue,long deadlineNanos){
  if(db.inTransaction()||model==null||model.isLegacy()||ast==null||ast.formatVersion!=3)return Collections.emptyMap();FeatureManifestR952 manifest=FeatureManifestR952.forAst(ast);model.modern().requireManifest(manifest);Map<String,Attribution> out=new TreeMap<>();int scanned=0;
  for(TypedAtomMoleculeGraphR930.NodeSpec node:MatrixSourceRouterCP12.consumedAtomsCP12(ast)){if(++scanned>64||System.nanoTime()+50000000L>=deadlineNanos)break;AtomSpecCP4 atom;
   try(Cursor c=db.rawQuery("SELECT spec_hash,params_json,output_type,min_history,missing_policy,state FROM research_atom_spec_v2 WHERE atom_id=?",new String[]{node.source})){if(!c.moveToFirst())continue;atom=AtomSpecCP4.fromRegistry(node.source,c.getString(0),c.getString(1),c.getString(2),c.getInt(3),c.getString(4),c.getString(5));}
   String binding=MatrixSourceRouterCP12.atomBindingIdentityCP12(db,ast,manifest,node,atom);VerifiedStudy study=readStudyCP12(db,freezeHash,model,ast,node,atom,binding,completedIssue);if(study==null)continue;long paired=0,observed=0;double sum=0,sumSquares=0;for(MatrixProjectionCP12.Sample sample:study.samples){if(!sample.has(MatrixProjectionCP12.MISSING))observed++;if(sample.has(MatrixProjectionCP12.PAIRED)){paired++;sum+=sample.z;sumSquares+=sample.z*sample.z;}}if(paired<2)continue;double mean=sum/paired,se=MatrixMetricsCP11.pairedSE(paired,sum,sumSquares),availability=(double)observed/study.samples.size();out.put(node.id,new Attribution(node.id,study,mean,se,availability,(int)paired));if(out.size()>=32)break;
  }return Collections.unmodifiableMap(out);
 }
}
