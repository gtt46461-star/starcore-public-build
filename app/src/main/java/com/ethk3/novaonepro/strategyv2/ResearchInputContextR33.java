package com.ethk3.novaonepro.strategyv2;
import java.util.*;


/** Immutable pinned inputs; only a bounded student page is read. A bad student never blocks source-only work. */
public final class ResearchInputContextR33 implements AutoCloseable {
 public final EvalContextR27 context;public final long revision;public final List<PolicySpecR27> policies;public final int generation;
 public final List<Map<String,Object>> rejectedPolicies;
 private final FeatureCacheR27 cache;
 private final ResearchRotationR24 rotation;
 private ResearchInputContextR33(EvalContextR27 c,FeatureCacheR27 cache,long revision,ResearchRotationR24 rotation){
  context=c;this.cache=cache;this.revision=revision;this.rotation=rotation;
  policies=rotation==null?Collections.emptyList():Collections.unmodifiableList(new ArrayList<>(rotation.policies));
  generation=rotation==null?0:rotation.generation;
  rejectedPolicies=rotation==null?Collections.emptyList():Collections.unmodifiableList(new ArrayList<>(rotation.rejected));
 }
 static ResearchInputContextR33 acquire(RuntimeR27 rt,ResearchPoolR27.Worker w){return acquire(rt,w,"SHARED",true);}
 static ResearchInputContextR33 acquire(RuntimeR27 rt,ResearchPoolR27.Worker w,String scope,boolean needStudents) {
  ReplayDatasetR27 active=rt.evoData, pending=rt.pendingData;
  ReplayDatasetR27 data=!needStudents&&pending!=null?pending:active;
  if(data==null)throw new IllegalStateException("R33_RESEARCH_WAITING_IMMUTABLE_REPLAY_DATASET");
  long revision;
  try {
   revision=ResearchInputPinR30R1.admittedRevisionR341(w.ro,data.datasetHash);
  } catch(ResearchStoreR30R1.StaleResearch stale) {
   if(needStudents||active==null||data==active||active.datasetHash.equals(data.datasetHash))throw stale;
   data=active;
   revision=ResearchInputPinR30R1.admittedRevisionR341(w.ro,data.datasetHash);
  }
  ResearchRotationR24 page=needStudents?ResearchRotationR24.read(w.ro,data.datasetHash,revision,scope):null;
  SplitR27 split=SplitR27.of(data,Collections.<Long>emptySet());if(split.selectFrom>=split.selectTo)throw new IllegalStateException("R33_RESEARCH_SELECT_EMPTY");
  FeatureCacheR27 privateCache=new FeatureCacheR27(data,8);
  try {String abi=rt.operatorAbiHash;if(abi!=null)privateCache.bindSharedFeaturesR31(abi);EvalContextR27 context=new EvalContextR27(privateCache,split,null);
   if(context.labels!=data.draws)throw new IllegalStateException("R33_RESEARCH_LABEL_ROLE");
   return new ResearchInputContextR33(context,privateCache,revision,page);
  }catch(RuntimeException|Error failure){privateCache.close();throw failure;}
 }
 /** A scheduling hint only. It never serves as a numerical source or an authorization receipt. */
 void appendScan(ResearchWriteQueueR27.Batch batch,long now){if(rotation!=null)rotation.append(batch,now);}
 @Override public void close(){try{context.close();}finally{cache.close();}}
}
