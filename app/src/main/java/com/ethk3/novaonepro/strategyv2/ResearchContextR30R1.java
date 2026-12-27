package com.ethk3.novaonepro.strategyv2;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;import com.ethk3.novaonepro.BuildConfig;import java.util.*;

/** Generation-private research input. Reads original measures, never chart caches or formal outcomes. */
public final class ResearchContextR30R1 {
 public static final String MARK=";R1REF[";public final String datasetHash;public final long revision;
 private final Map<String,Map<String,Object>> frames=new LinkedHashMap<>();private final Map<String,String> runs=new LinkedHashMap<>();private final LinkedHashSet<String> used=new LinkedHashSet<>();
 private final Map<String,String> sourceHashesR31=new LinkedHashMap<>();
 private final Map<String,Map<String,Object>> sourceContractsR31=new LinkedHashMap<>();
 private final Map<String,String> sourceInputsR31=new LinkedHashMap<>();
 private final Map<String,Map<String,Object>> temperatureActionsR24=new LinkedHashMap<>();
 private final Map<String,Map<String,Object>> ablationRecipesR31=new LinkedHashMap<>();
 private final Map<String,TypedGenerationRuleR342> ruleByChildR342=new LinkedHashMap<>();
 private List<PolicySpecR27> generatedVariantsR344 = Collections.emptyList();
 private TypedRulePageR17 typedPageR17;
 private TypedFrontierR24 frontierR24;
 List<PolicySpecR27> freshTransfersR24(List<PolicySpecR27> proposals){
  return frontierR24==null?proposals:frontierR24.available(proposals);
 }
 boolean durableScanR24(){return frontierR24!=null;}
 String stageTransfersR24(ResearchWriteQueueR27.Batch b,int generation,List<EvolutionLoopR27.Pending> pending){
  if(frontierR24==null||generation!=generatedAtR344)return "";
  return frontierR24.stage(b,generation,generatedVariantsR344,pending);
 }
 private int generatedAtR344 = -1;
 String nextTypedScanR17(int generation) {
  return typedPageR17 != null && generatedAtR344 == generation ? typedPageR17.next() : null;
 }
 Map<String,String> typedAttemptsR17() {
  return Collections.unmodifiableMap(typedPageR17.attempts);
 }
 private long actionOrdinalR335;private ResearchContextR30R1(String dataset,long revision){datasetHash=dataset;this.revision=revision;}
 /** Bounded real generator counterfactual. Its private RNG never changes the original birth stream. */
 PolicySpecR27 proposeFamilyR31(IdeaFamilyR27 family,StatsR27.SplitMix rng,IdeaFamilyR27.Context ctx){
  long seed=rng.state;PolicySpecR27 child=family.propose(rng,ctx);List<String> sources=references(child);
  if(!sources.isEmpty()&&ablationRecipesR31.size()<2&&!ablationRecipesR31.containsKey(child.policyHash())){
   String source=sources.get(0);ResearchContextR30R1 removed=withoutSourceRunR31(source);
   IdeaFamilyR27.Context control=new IdeaFamilyR27.Context();control.generation=ctx.generation;control.maxDepth=ctx.maxDepth;control.championActRate=ctx.championActRate;control.champion=ctx.champion;control.failureCluster=ctx.failureCluster;control.archive=ctx.archive;control.legacySeeds=ctx.legacySeeds;control.leafWeight=ctx.leafWeight;control.derivedLeaves=ctx.derivedLeaves;control.evaluation=ctx.evaluation;control.research=removed;
   Map<String,Object> recipe=new LinkedHashMap<>();recipe.put("sourceRun",source);recipe.put("seed",seed);recipe.put("family",family.id());
   try{PolicySpecR27 without=family.propose(new StatsR27.SplitMix(seed),control);if(without!=null&&!references(without).contains(source))recipe.put("withoutSpec",without.fullJson());}
   catch(UnsupportedOperationException unavailable){recipe.put("state","COUNTERFACTUAL_GENERATOR_UNSUPPORTED");}
   ablationRecipesR31.put(child.policyHash(),recipe);
  }
  return child;
 }
 String stageBoundR31(ResearchWriteQueueR27.Batch batch,PolicySpecR27 child,EvalContextR27 ctx,long budget,long now){
  if(child!=null&&generatedVariantsR344.contains(child)&&ruleByChildR342.containsKey(child.policyHash()))return stageRuleTransferR342(batch,child,ctx,now);
  List<String> refs=references(child);if(refs.isEmpty())return null;
  Map<String,Object> action=new LinkedHashMap<>(),views=new LinkedHashMap<>(),hashes=new LinkedHashMap<>(),contracts=new LinkedHashMap<>(),inputs=new LinkedHashMap<>();
  for(String run:refs){String view=null;for(Map.Entry<String,String> entry:runs.entrySet())if(run.equals(entry.getValue())){view=entry.getKey();break;}if(view==null||!sourceHashesR31.containsKey(run)||!sourceContractsR31.containsKey(run))return stage(batch,child,datasetHash,revision,now);views.put(run,view);hashes.put(run,sourceHashesR31.get(run));contracts.put(run,sourceContractsR31.get(run));inputs.put(run,sourceInputsR31.get(run));}
  action.put("version",ResearchConsumptionStoreR31.VERSION);action.put("datasetHash",datasetHash);action.put("sourceRevision",revision);action.put("sourceViews",views);action.put("sourceHashes",hashes);action.put("sourceContracts",contracts);action.put("sourceInputs",inputs);action.put("target","POSITION:"+child.position);action.put("decisionOrdinal",Math.addExact(ctx.data.ordinals[ctx.data.size()-1],1));action.put("budget",budget);action.put("preparedAt",now);
  Map<String,Object> domains=new LinkedHashMap<>();
  for(Object view:views.values())if(selectionR24.containsKey(view))domains.put(String.valueOf(view),selectionR24.get(view));
  if(!domains.isEmpty())action.put("candidateSourcesR24",domains);
  if(child.meta!=null&&child.meta.parents.isEmpty())action.put(FirstBirthR24.KEY,FirstBirthR24.VERSION);
  action.put("beforeHash",child.meta!=null&&!child.meta.parents.isEmpty()?child.meta.parents.get(0):StatsR27.sha256("R31_ABSENT_CANDIDATE_BEFORE_BIRTH|"+child.policyHash()));
  List<Object> usages=new ArrayList<>();for(Map<String,Object> usage:usagesR31())if(child.policyHash().equals(usage.get("childHash")))usages.add(new LinkedHashMap<>(usage));action.put("usages",usages);
  List<Object> ablations=new ArrayList<>();Map<String,Object> recipe=ablationRecipesR31.get(child.policyHash());if(recipe!=null)ablations.add(ResearchConsumptionStoreR31.ablation(child,recipe,ctx,budget));action.put("ablations",ablations);action.put("ablationState",recipe==null?"UNSUPPORTED_SOURCE_REPLAY_ADAPTER_OR_ROUND_BUDGET":"RECORDED_SELECT_COUNTERFACTUAL");
  for(String run:refs){
   String view=(String)views.get(run);
   if("R05".equals(view))
    action.put(FailureReceiptR24.KEY,FailureReceiptR24.bind(child,frames.get(view)));
   if("R07".equals(view))
    action.put(MoleculeProofR24.KEY,MoleculeProofR24.bind(child,frames.get(view)));
   if("R17".equals(view))
    action.put(MemoryProofR24.KEY,MemoryProofR24.selected(child,frames.get(view)).get(MemoryProofR24.KEY));
   if("R03".equals(view)||LagResearchR24.MATRIX.equals(view)){
    if(action.containsKey("crossSelectionR24"))throw new IllegalStateException("R03_AMBIGUOUS_PROVENANCE");
    action.put("crossSelectionR24",LagResearchR24.selected(child,view,run,frames.get(view)));
   }
  }
  if(views.containsValue("R13")||child.meta!=null&&ActChangeR24.OP.equals(child.meta.operator)){
   Map<String,Object> change=temperatureActionsR24.get(child.policyHash());
   if(change==null)throw new IllegalArgumentException("R13_UNBOUND_TEMPERATURE");
   action.put(ActChangeR24.KEY,change);
  }
  MatrixUseR24.prepare(action,child,refs);
  return stage(batch,child,datasetHash,revision,now,action);
 }
 public static ResearchContextR30R1 read(SQLiteDatabase db,EvalContextR27 context){
  return read(db,context,null);
 }
 @SuppressWarnings("unchecked") static ResearchContextR30R1 read(SQLiteDatabase db,EvalContextR27 context,String scanR17){
  return readForCandidates(db,context,scanR17,null,System.currentTimeMillis());
 }
 static Cursor readHeadsR24(SQLiteDatabase db,String dataset,long revision,ActionScopeR24 scope,long preparedAtR24,boolean moleculeOnly){
  List<String> args=new ArrayList<>(Arrays.asList(dataset,Long.toString(revision),BuildConfig.SOURCE_COMMIT_R26,
      Long.toString(preparedAtR24)));
  // Find a head once for each (measure, role), never once per
  // historic version. Keep all eligibility checks AFTER choosing the
  // head. A corrupt latest record must not revive an older result.
  // One bounded-date aggregate over index columns. Previously every
  // (view, role) restarted its search at the newest run, crossing all
  // intervening runs from unrelated views. Probe just the winning time
  // for that key and break ties by the original SQLite insertion order.
  String newest="SELECT nr.run_id FROM r30r1_analysis_run nr "+
      "CROSS JOIN r30r1_research_measure nm ON nm.run_id=nr.run_id AND nm.measure_key=m.measure_key "+
      "WHERE nr.dataset_hash=?1 AND nr.source_revision=?2 AND nr.source_commit=?3 AND nr.role=m.role "+
      "AND nr.status='COMMITTED' AND nr.recorded_at=m.latest ORDER BY nr.rowid DESC,nr.run_id DESC LIMIT 1";
  String sql="WITH keys AS (SELECT a.measure_key,s.role,MAX(s.recorded_at) AS latest FROM r30r1_analysis_run s "+
      "CROSS JOIN r30r1_research_measure a ON a.run_id=s.run_id "+
      "WHERE s.dataset_hash=?1 AND s.source_revision=?2 AND s.source_commit=?3 AND s.status='COMMITTED' AND s.recorded_at<=?4 AND s.role IN ('SELECT','TRAIN') "+
      (moleculeOnly?"AND a.measure_key='R07' ":"")+
      "AND (s.role='SELECT' OR (s.role='TRAIN' AND a.measure_key='R08')) GROUP BY a.measure_key,s.role), "+
      "heads AS (SELECT m.measure_key,m.role,("+scope.selection(args,newest)+") AS chosen "+
      "FROM keys m LIMIT -1 OFFSET 0) "+
      // A single CursorWindow fill must never cast all original documents.
      // Preserve offsets and read the two lengths only for consumed rows.
      "SELECT m.measure_key,NULL AS deferred_measure,r.run_id,NULL AS deferred_summary,r.contract_hash,r.recorded_at,r.from_ordinal,r.through_ordinal,r.policy_hash,m.kind,m.from_ordinal,m.to_ordinal,m.parent_hash,m.rowid,m.evaluated_calendar_issues "+
      "FROM heads h CROSS JOIN r30r1_analysis_run r ON r.run_id=h.chosen "+
      "CROSS JOIN r30r1_research_measure m ON m.run_id=h.chosen AND m.measure_key=h.measure_key "+
      "WHERE r.role=h.role AND (r.role='SELECT' OR (r.role='TRAIN' AND m.measure_key='R08' AND m.kind='BEHAVIOR_DIVERSITY')) "+
      "AND r.status='COMMITTED' AND r.dataset_hash=?1 AND r.source_revision=?2 AND r.source_commit=?3 "+
      "AND ("+ResearchInputPinR30R1.validRunSql("r")+")"+
      " AND (m.kind IN ('STRUCTURE_STATE','STRUCTURE_FORECAST_ERROR','POSITION_COMPATIBILITY','MOLECULE_SYNERGY','DRIFT_REPLAY_VALUE','OPERATOR_GAIN_COST','SET_INTERSECTION_SUPPORT','FAILURE_PRESCRIPTION','FUSION_COMPLEMENTARITY','CALIBRATION_SUPPORT','EXPERT_EXECUTABLE_CREDIT','RESEARCH_BUDGET','FAILED_MECHANISM_MEMORY','BEHAVIOR_DIVERSITY') OR m.kind LIKE 'MATRIX_%') ORDER BY r.recorded_at DESC,r.run_id LIMIT 64";
  if(!db.inTransaction())CooperativeContinuationR26.poll();
  return db.rawQuery(sql,args.toArray(new String[0]));
 }
 private final Map<String,Object> selectionR24=new LinkedHashMap<>();
 static ResearchContextR30R1 readForCandidates(SQLiteDatabase db,EvalContextR27 context,String scanR17,List<PolicySpecR27> parents,long preparedAtR24){
  return readForCandidates(db,context,scanR17,parents,preparedAtR24,false);
 }
 @SuppressWarnings("unchecked") static ResearchContextR30R1 readForCandidates(SQLiteDatabase db,EvalContextR27 context,String scanR17,
       List<PolicySpecR27> parents,long preparedAtR24,boolean moleculeOnly){
  long revision=ResearchInputPinR30R1.revision(db,context.data.datasetHash);
  ResearchContextR30R1 result=new ResearchContextR30R1(context.data.datasetHash,revision);
  result.actionOrdinalR335=Math.addExact(context.data.ordinals[context.data.size()-1],1);
  ActionScopeR24 scope=new ActionScopeR24(db,context.data,revision,parents,preparedAtR24);
  result.isolatedSourcesR341.putAll(scope.rejected);result.selectionR24.putAll(scope.audit);
  MatrixForecastR35 forecasts=new MatrixForecastR35(context);
  try(Cursor rows=readHeadsR24(db,context.data.datasetHash,revision,scope,preparedAtR24,moleculeOnly)){
   while(rows.moveToNext()){
    if(!db.inTransaction())CooperativeContinuationR26.poll();
    String view=rows.getString(0),run=rows.getString(2);
    if(result.frames.containsKey(view)||ResearchActionPolicyR33.READ_ONLY.contains(view))continue;
    try{
     String original=ResearchBytesR24.original(db,rows);
     if(!ResearchStoreR30R1.currentSource(BuildConfig.SOURCE_COMMIT_R26,original))throw new IllegalArgumentException("ABI_OR_COMMIT_MISMATCH");
     Object parsed=JsonR27.parse(original);
     if(!(parsed instanceof Map))throw new IllegalArgumentException("ORIGINAL_RESEARCH_MEASURE_TYPE");
     Map<String,Object> source=(Map<String,Object>)parsed;
     Object body=source.get("frame"),contract=source.get("sourceContract");
     if(!(body instanceof Map)||!(contract instanceof Map)
        ||!StatsR27.sha256(JsonR27.write(body)).equals(rows.getString(4)))
      throw new IllegalArgumentException("ORIGINAL_RESEARCH_MEASURE_HASH");
     Map<String,Object> frame=(Map<String,Object>)body;
     if(!("R08".equals(view)?"TRAIN":"SELECT").equals(frame.get("role"))||!context.data.datasetHash.equals(frame.get("datasetHash")))continue;
     scope.require(view,run,rows.getString(4),rows.getLong(5),frame);
     if(view.matches("R[0-9]{2}")&&!"R06".equals(view)&&ResearchDenominatorR24.required(frame)!=rows.getLong(14))
      throw new IllegalArgumentException("MEASURE_DENOMINATOR");
     if(Boolean.FALSE.equals(frame.get("usableResearchProduct")))continue;
     if("R04".equals(view)){
      IntersectionRowsR24 rowsR04=new IntersectionRowsR24(frame,(String)frame.get(IntersectionRowsR24.DIGEST),run);
      rowsR04.validate(frame,context);
     }
     if("R03".equals(view)){
      if(!"POSITION_COMPATIBILITY".equals(rows.getString(9))
          ||rows.getLong(6)!=context.data.ordinals[context.split.selectFrom]||rows.getLong(7)!=context.data.ordinals[context.split.selectTo-1]
          ||rows.getLong(6)!=rows.getLong(10)||rows.getLong(7)!=rows.getLong(11)||!rows.getString(8).equals(rows.getString(12)))
       throw new IllegalArgumentException("LAG_OWNER");
      MatrixContractR24.equal(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|R03|"+revision+'|'+rows.getString(4)+'|'+BuildConfig.SOURCE_COMMIT_R26),
          run,"LAG_RUN");
      LagResearchR24.validate(frame,context,revision);
     }
     if("R09".equals(view)){
      if(!"EXPERT_EXECUTABLE_CREDIT".equals(rows.getString(9))||rows.getLong(6)!=context.data.ordinals[context.split.selectFrom]
          ||rows.getLong(7)!=context.data.ordinals[context.split.selectTo-1]||rows.getLong(6)!=rows.getLong(10)
          ||rows.getLong(7)!=rows.getLong(11)||!rows.getString(8).equals(rows.getString(12))
          ||rows.getLong(5)<=0||rows.getLong(5)>preparedAtR24)
       throw new IllegalArgumentException("R09_OWNER");
      MatrixContractR24.equal(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|R09|"+revision+'|'+rows.getString(4)+'|'+BuildConfig.SOURCE_COMMIT_R26),
              run,"R09_ORIGINAL_RUN");
      ExpertPageR24.validate(db,context,frame);
     }
     if("R08".equals(view)||"R12".equals(view)){
      List<PolicySpecR27> originals=MechanismStudyR24.validate(db,context,view,revision,frame,rows,preparedAtR24);
      if("R08".equals(view))result.probeProgramsR24=originals;
     }
     if("R07".equals(view)){
      if(!"MOLECULE_SYNERGY".equals(rows.getString(9))||rows.getLong(6)!=context.data.ordinals[context.split.selectFrom]
          ||rows.getLong(7)!=context.data.ordinals[context.split.selectTo-1]||rows.getLong(6)!=rows.getLong(10)
          ||rows.getLong(7)!=rows.getLong(11)||!rows.getString(8).equals(rows.getString(12))
          ||rows.getLong(5)<=0||rows.getLong(5)>preparedAtR24)
       throw new IllegalArgumentException("R07_OWNER");
      MatrixContractR24.equal(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|R07|"+revision+'|'+rows.getString(4)+'|'+BuildConfig.SOURCE_COMMIT_R26),
              run,"R07_ORIGINAL_RUN");
      MoleculeProofR24.validate(db,context,frame);
     }
     if("R17".equals(view)){
      if(!MemoryProofR24.KIND.equals(rows.getString(9))||rows.getLong(6)!=context.data.ordinals[context.split.selectFrom]
          ||rows.getLong(7)!=context.data.ordinals[context.split.selectTo-1]||rows.getLong(6)!=rows.getLong(10)
          ||rows.getLong(7)!=rows.getLong(11)||!rows.getString(8).equals(rows.getString(12))
          ||rows.getLong(5)<=0||rows.getLong(5)>preparedAtR24)
       throw new IllegalArgumentException("R17_OWNER");
      MatrixContractR24.equal(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|R17|"+revision+'|'+rows.getString(4)+'|'+BuildConfig.SOURCE_COMMIT_R26),
              run,"R17_ORIGINAL_RUN");
      MemoryProofR24.validate(db,context,revision,rows.getLong(5),frame);
     }
     if("R13".equals(view)){
      if(!"CALIBRATION_SUPPORT".equals(rows.getString(9))||rows.getLong(6)!=context.data.ordinals[context.split.selectFrom]
          ||rows.getLong(7)!=context.data.ordinals[context.split.selectTo-1]||rows.getLong(6)!=rows.getLong(10)
          ||rows.getLong(7)!=rows.getLong(11)||!rows.getString(8).equals(rows.getString(12))
          ||rows.getLong(5)<=0||rows.getLong(5)>preparedAtR24)
       throw new IllegalArgumentException("ACT_WRONG_WINDOW");
      ActLedgerR24.requireChart(frame,context,revision,BuildConfig.SOURCE_COMMIT_R26);
      FrozenActR24.reopen(frame,context,revision);
      MatrixContractR24.equal(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|R13|"+revision+'|'+rows.getString(4)+'|'+BuildConfig.SOURCE_COMMIT_R26),
              run,"ACT_ORIGINAL_RUN");
     }
     if("R10".equals(view)){
      if(rows.getLong(6)!=context.data.ordinals[context.split.selectFrom]||rows.getLong(7)!=context.data.ordinals[context.split.selectTo-1]
          ||rows.getLong(6)!=rows.getLong(10)||rows.getLong(7)!=rows.getLong(11)||!rows.getString(8).equals(rows.getString(12))
          ||!"OPERATOR_GAIN_COST".equals(rows.getString(9))||rows.getLong(5)>preparedAtR24)
       throw new IllegalArgumentException("CREDIT_OWNER");
      MatrixCreditR24.checkSource(db,context.data.datasetHash,revision,BuildConfig.SOURCE_COMMIT_R26,run,
          rows.getString(4),rows.getLong(6),rows.getLong(7),rows.getLong(5),frame);
     }
     if(view.startsWith("MATRIX:")){
      MatrixAuthorityR24.action(db,context,view,run,original,rows.getString(4),revision,rows.getLong(5),preparedAtR24,forecasts);
     }
     if("R01".equals(view)||"R02".equals(view)){
      if(rows.getLong(6)!=rows.getLong(10)||rows.getLong(7)!=rows.getLong(11)||!rows.getString(8).equals(rows.getString(12)))
       throw new IllegalArgumentException("WINDOW_MEASURE_OWNER");
      WindowAuthorityR24.check(context,view,run,source,frame,rows.getString(4),revision,rows.getLong(5),
         rows.getLong(6),rows.getLong(7),rows.getString(8),rows.getString(9),preparedAtR24);
     }
     result.isolatedSourcesR341.remove(view);
     result.frames.put(view,frame);result.runs.put(view,run);
     result.sourceHashesR31.put(run,StatsR27.sha256(original));
     result.sourceContractsR31.put(run,new LinkedHashMap<>((Map<String,Object>)contract));
     result.sourceInputsR31.put(run,String.valueOf(source.get("inputHash")));
    }catch(IllegalArgumentException invalid){
     result.isolatedSourcesR341.put(view,run+":"+invalid.getMessage());
    }
   }
  }
  if(moleculeOnly)return result;
  result.mechanismsR24=MechanismStudyR24.join(result.frames,result.runs,result.sourceHashesR31,result.probeProgramsR24);
  result.probeProgramsR24=null;
  if(context.split.selectTo>context.split.trainFrom){
   long start=context.data.ordinals[context.split.trainFrom];
   long end=context.data.ordinals[context.split.selectTo-1];
   if(TypedFrontierR24.installed(db)){
    result.frontierR24=TypedFrontierR24.read(db,context.data.datasetHash,revision,start,end,scanR17,preparedAtR24);
    result.typedPageR17=result.frontierR24==null?null:result.frontierR24.page;
   }else if(!com.ethk3.novaonepro.SchemaDomainCoordinatorR926.hasDomainRegistryR35(db))
    result.typedPageR17=AtomPublicationStoreR31.readRulesR342(db,context.data.datasetHash,revision,start,end,scanR17);
  }
  return result;
 }

 List<PolicySpecR27> proposeRuleR342(EvalContextR27 context,int generation,int capacity){
  generatedVariantsR344 = Collections.emptyList();
  generatedAtR344 = -1;
  ruleByChildR342.clear();
  if(capacity<2||typedPageR17==null||context.split.selectTo<=context.split.trainFrom)return Collections.emptyList();
  generatedAtR344 = generation;
  TypedGenerationRuleR342 rule=typedPageR17.selected;
  if(rule==null)return Collections.emptyList(); // the four rejected sources still advance this page
  long from=context.data.ordinals[context.split.trainFrom], through=context.data.ordinals[context.split.selectTo-1];
  List<PolicySpecR27> variants=rule.instantiate(datasetHash,from,through,generation,typedPageR17.turn());
  for(PolicySpecR27 variant:variants)ruleByChildR342.put(variant.policyHash(),rule);
  generatedVariantsR344 = variants;
  return variants;
 }

 private String stageRuleTransferR342(ResearchWriteQueueR27.Batch batch,PolicySpecR27 child,EvalContextR27 ctx,long now){
  TypedGenerationRuleR342 rule=ruleByChildR342.get(child.policyHash());
  long from=ctx.data.ordinals[ctx.split.trainFrom], through=ctx.data.ordinals[ctx.split.selectTo-1];
  String original=rule.encodeCanonical();
  String run=TypedFrontierR24.transfer(rule.ruleId,datasetHash,revision,from,through);
  String proposal=HashingSU1.fields("R342_RULE_PROPOSAL",run,child.policyHash());
  Map<String,Object> source=new LinkedHashMap<>();
  source.put("sourceContract",Collections.singletonMap("abi",rule.abi));
  source.put("ruleId",rule.ruleId);source.put("discoveryDataset",rule.dataset);source.put("transferDataset",datasetHash);
  source.put("discoveryThrough",rule.through);source.put("transferFrom",from);source.put("transferThrough",through);
  String summary=JsonR27.write(source);
  Map<String,Object> product=new LinkedHashMap<>();
  product.put("candidate",child.fullJson());product.put("candidateHash",child.policyHash());
  product.put("typedRuleTurnR17",typedPageR17.turn());
  product.put("typedRule",rule.ruleId);product.put("ruleTransferDataset",datasetHash);
  String payload=JsonR27.write(product);
  batch.guardBefore(db->{
   if(ResearchInputPinR30R1.admittedRevisionR341(db,rule.dataset)!=rule.revision
      ||ResearchInputPinR30R1.admittedRevisionR341(db,datasetHash)!=revision)throw new ResearchStoreR30R1.StaleResearch();
   try(Cursor saved=db.rawQuery("SELECT canonical FROM "+AtomPublicationStoreR31.RULES_R342+" WHERE rule_id=?",new String[]{rule.ruleId})){
    if(!saved.moveToFirst()||!original.equals(saved.getString(0)))throw new ResearchStoreR30R1.StaleResearch();
   }
   return 0;
  });
  batch.add(EvolutionPublicationSqlR31.TYPED_TRANSFER_SOURCE,
          run,datasetHash,rule.parents().get(0),BuildConfig.SOURCE_COMMIT_R26,revision,from,through,
          StatsR27.sha256(summary),summary,now);
  batch.add("INSERT OR IGNORE INTO r30r1_proposal VALUES(?,?,?,?,?,?,?,?,?)",
          proposal,run,rule.parents().get(0),"TYPED_GENERATION_RULE",payload,StatsR27.sha256(payload),"READY",
          "Original typed rule applied to later independent development input",now);
  return proposal;
 }
 private final Map<String,String> isolatedSourcesR341=new LinkedHashMap<>();
 Map<String,String> isolatedSourcesR341(){return Collections.unmodifiableMap(isolatedSourcesR341);}

 public void begin(){used.clear();}void use(String view){String run=runs.get(view);if(run!=null)used.add(run);}
 // Retain provenance from other interventions. A read without an edit earns no window credit.
 PolicyAstR27.Node applyWindowR23(StatsR27.SplitMix r,PolicyAstR27.Node original,int target){
  if(target<1||target>10)return original;
  LinkedHashSet<String> prior=new LinkedHashSet<>(used);
  boolean changed=false;
  try {
   // Independent draw for the hint. A missing research context consumes no caller RNG either.
   StatsR27.SplitMix hint=new StatsR27.SplitMix(r.state ^ 0x571FE2C230035A09L);
   int w=windowForR23(hint,0,target);
   PolicyAstR27.Node next=w>0?StructureGeneratorRegistryR30.researchWindow(original,w):original;
   changed=!next.equals(original);
   return next;
  } finally {
   if(!changed){used.clear();used.addAll(prior);}
  }
 }
 static int wholeR23(Object x){
  if(!(x instanceof Number))return -1;
  double d=((Number)x).doubleValue();
  return Double.isFinite(d)&&d>=0&&d<=Integer.MAX_VALUE&&Math.rint(d)==d?(int)d:-1;
 }
 public int window(StatsR27.SplitMix r,int fallback){
  // Legacy callers have no position. Only a verified cross-position study may apply.
  return applyWindowR24(r,fallback,0);
 }
 int applyWindowR24(StatsR27.SplitMix r,int fallback,int target){
  LinkedHashSet<String> prior=new LinkedHashSet<>(used);
  int result=fallback;
  try {
   result=windowForR23(new StatsR27.SplitMix(r.state^0x571FE2C230035A09L),fallback,target);
   return result;
  } finally {
   if(result==fallback){used.clear();used.addAll(prior);}
  }
 }
 int windowForR23(StatsR27.SplitMix r,int fallback,int target){
  if(r.chance(.25))return fallback;
  Set<Integer> allowed=new HashSet<>();for(int w:StructureStudyR30R1.WINDOWS)if(PolicyAstR27.window(w))allowed.add(w);
  Map<String,Object> errors=frames.get("R02");List<Integer> supported=new ArrayList<>();
  if(errors!=null&&errors.get("cells") instanceof List)for(Object o:(List<?>)errors.get("cells"))if(o instanceof Map){
   Map<?,?> row=(Map<?,?>)o;
   int w=wholeR23(row.get("window")),n=wholeR23(row.get("calendarIssues")),blocks=wholeR23(row.get("completeBlocks"));
   Object lo=row.get("lower95"),hi=row.get("upper95");
   if(!allowed.contains(w)||n<200||blocks<4||blocks*64L>n||!(lo instanceof Number)||!(hi instanceof Number)
       ||!"DESCRIPTIVE_RESEARCH_ONLY".equals(row.get("status"))||!"BINARY_BRIER".equals(row.get("lossTarget"))
       ||!Arrays.asList(StructureStudyR30R1.TARGETS).contains(row.get("target")))continue;
   double l=((Number)lo).doubleValue(),u=((Number)hi).doubleValue();
   if(Double.isFinite(l)&&Double.isFinite(u)&&l>0&&u>=l&&!supported.contains(w))supported.add(w);
  }
  if(!supported.isEmpty()){Collections.sort(supported);use("R02");return supported.get(r.nextInt(supported.size()));}
  Map<String,Object> structure=frames.get("R01");if(structure==null||!(structure.get("cells") instanceof List))return fallback;
  List<ResearchActionPolicyR33.Window> rows=new ArrayList<>();
  for(Object o:(List<?>)structure.get("cells"))if(o instanceof Map){
   Map<?,?> row=(Map<?,?>)o;
   int pos=wholeR23(row.get("position")),w=wholeR23(row.get("window")),n=wholeR23(row.get("eligibleSelectIssueCount"));
   Object value=row.get("value");
   if(pos>=1&&pos<=10&&pos==target&&allowed.contains(w)&&wholeR23(row.get("lookbackRows"))==w
      &&n==wholeR23(row.get("supportCalendarIssues"))&&WindowExposureR24.TEST.equals(row.get("test"))
      &&"RESEARCH_HYPOTHESIS".equals(row.get("status"))&&row.get("baselineProbability") instanceof Number
      &&Arrays.asList(StructureStudyR30R1.TARGETS).contains(row.get("target"))&&value instanceof Number){
    double v=((Number)value).doubleValue();
    if(v>=0&&v<=1)rows.add(new ResearchActionPolicyR33.Window(pos,w,n,v,(String)row.get("target"),
               ((Number)row.get("baselineProbability")).doubleValue()));
   }
  }
  ResearchActionPolicyR33.Window chosen=ResearchActionPolicyR33.structuralWindow(rows,allowed,200,r.nextDouble());
  if(chosen==null)return fallback;use("R01");return chosen.size;
 }
 /** Exact K3 source-window hypothesis. Coverage is support, never proof of predictive advantage. */
 public int[] intersectionHintR335(StatsR27.SplitMix r,int target,int priorShort,int priorLong){
  Map<String,Object> f=frames.get("R04");
  if(f==null||!runs.containsKey("R04")||!(f.get("points") instanceof List))return null;
  StatsR27.SplitMix branch=new StatsR27.SplitMix(r.state);
  if(branch.chance(.25))return null;
  List<int[]> choices=new ArrayList<>();
  for(Object o:(List<?>)f.get("points"))if(o instanceof Map){Map<?,?> row=(Map<?,?>)o;Object p=row.get("position"),a=row.get("shortWindow"),b=row.get("longWindow"),n=row.get("n"),acts=row.get("intersectionActs");if(p instanceof Number&&((Number)p).intValue()==target&&a instanceof Number&&b instanceof Number&&n instanceof Number&&((Number)n).longValue()>=200&&acts instanceof Number&&((Number)acts).longValue()>0){int sw=((Number)a).intValue(),lw=((Number)b).intValue();if(sw>0&&sw<lw&&lw<=2048&&(sw!=priorShort||lw!=priorLong))choices.add(new int[]{sw,lw});}}
  if(choices.isEmpty())return null;
  int[] pair=choices.get(branch.nextInt(choices.size()));
  r.state=branch.state;use("R04");return pair;
 }
 PolicySpecR27 directedFlowR35(EvalContextR27 ctx,int generation,int depth,CreationBudgetR31 budget){
  if(ctx.labels!=ctx.data.draws||!datasetHash.equals(ctx.data.datasetHash)
          ||ctx.split.selectSize()<200||ablationRecipesR31.size()>=2)return null;
  String view=frames.containsKey(LagResearchR24.MATRIX)?LagResearchR24.MATRIX:"R03";
  String run=runs.get(view);
  Map<String,Object> frame=frames.get(view);
  if(frame==null||run==null||!sourceContractsR31.containsKey(run))return null;
  Object original="R03".equals(view)?frame.get("directedLag"):frame;
  if(!(original instanceof Map))return null;
  int[] coordinate=DirectedFlowR35.edge((Map<?,?>)original,DirectedFlowR35.target(generation));
  if(coordinate==null)return null;
  PolicySpecR27 child=DirectedFlowR35.program(generation,coordinate),without=DirectedFlowR35.program(generation,null);
  if(child.ast.depth()>depth||!BirthGateR27.candidateContract(child).ok
          ||!BirthGateR27.candidateContract(without).ok||ablationRecipesR31.containsKey(child.policyHash())
          ||!DirectedFlowR35.fund(ctx,budget,child,without))return null;
  Map<String,Object> recipe=new LinkedHashMap<>();
  recipe.put("sourceRun",run);recipe.put("seed",child.meta.seed);recipe.put("family","I04");
  recipe.put("withoutSpec",without.fullJson());
  ablationRecipesR31.put(child.policyHash(),recipe);
  begin();
  try{use(view);return annotate(child);}finally{begin();}
 }
 public int[] cross(StatsR27.SplitMix r,int target){
  String view=frames.containsKey(LagResearchR24.MATRIX)?LagResearchR24.MATRIX:"R03";
  Map<String,Object> frame=frames.get(view);
  if(frame==null||!runs.containsKey(view))return null;
  Object raw="R03".equals(view)?frame.get("directedLag"):frame;
  if(!(raw instanceof Map))return null;
  List<int[]> candidates=LagResearchR24.choices((Map<?,?>)raw,target);
  if(candidates.isEmpty())return null;
  StatsR27.SplitMix branch=new StatsR27.SplitMix(r.state);
  if(branch.chance(.25))return null;
  int[] chosen=candidates.get(branch.nextInt(candidates.size()));
  r.state=branch.state;
  use(view);
  return new int[]{chosen[0],chosen[1]};
 }
 private MoleculeProofR24 measuredMoleculeR24(int position){
  Map<String,Object> frame=frames.get(MoleculeProofR24.VIEW);
  if(frame==null)return null;
  Map<?,?> point=MoleculeProofR24.point(frame);
  if(!MoleculeProofR24.supported(point))return null;
  MoleculeProofR24 measured=MoleculeProofR24.reopen(point);
  return position==0||position==measured.combined.position?measured:null;
 }
 String moleculeOwnerR24(){return runs.getOrDefault("R07","");}
 int moleculeTargetR24(String[] legal){
  MoleculeProofR24 measured=measuredMoleculeR24(0);
  if(measured==null||measured.combined.position==0)return 0;
  List<String> allowed=Arrays.asList(legal);
  for(PolicyAstR27.Node node:PolicyAstR27.nodes(measured.combined.ast))
   if(node.leaf()&&!"c".equals(node.op)&&!allowed.contains(node.op))return 0;
  return measured.combined.position;
 }
 boolean moleculeUsedR24(){return used.contains(moleculeOwnerR24());}
 public PolicyAstR27.Node molecule(StatsR27.SplitMix r){return molecule(0,r);}
 PolicyAstR27.Node molecule(int position,StatsR27.SplitMix r){
  MoleculeProofR24 measured=measuredMoleculeR24(position);
  if(measured==null||measured.combined.position==0||r.chance(.25))return null;
  use(MoleculeProofR24.VIEW);return measured.combined.ast;
 }
 PolicySpecR27 moleculeHypothesisR24(IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
  if(ctx.evaluation==null||!datasetHash.equals(ctx.evaluation.data.datasetHash))return null;
  MoleculeProofR24 measured=measuredMoleculeR24(0);
  if(measured==null||r.chance(.5))return null;
  PolicySpecR27 child=measured.propose(ctx,r);
  if(child!=null)use(MoleculeProofR24.VIEW);
  return child;
 }
 private Map<String,Object> budgetReceipt;
 @SuppressWarnings("unchecked") private Map<String,Object> budgetFrame(){Map<String,Object> matrix=frames.get("MATRIX:EVOLUTION_CREDIT");if(matrix!=null&&matrix.get("details") instanceof Map){Object rows=((Map<?,?>)matrix.get("details")).get("pairedChildren");if(rows instanceof List){Map<String,Object> f=new LinkedHashMap<>();f.put("points",rows);return f;}}Map<String,Object> raw=frames.get("R10");if(raw==null)return null;
  Map<String,Object> derived=new LinkedHashMap<>();
  derived.put("points",MatrixCreditR24.select(MatrixContractR24.list(raw.get("points"))));
  return derived;
 }
 private String budgetRun(){return runs.containsKey("MATRIX:EVOLUTION_CREDIT")?runs.get("MATRIX:EVOLUTION_CREDIT"):runs.get("R10");}
 public double[] weights(double[] prior){
  double[] relative=operatorEvidenceR24(prior,.25);
  return relative==null?prior:relative;
 }
 void releaseOperatorR35(){budgetReceipt=null;}
 String operatorRunR24(){return budgetRun();}
 void operatorAllocationR24(Map<String,Object> allocation){
  if(budgetReceipt==null)throw new IllegalStateException("R24_NO_OPERATOR_EVIDENCE");
  budgetReceipt.put("afterWeights",allocation.get("actual"));
  budgetReceipt.put(OperatorBudgetR24.KEY,allocation);
 }
 double[] relativeOperatorsR24(double[] prior){return operatorEvidenceR24(prior,0);}
 private double[] operatorEvidenceR24(double[] prior,double exploration){
  return operatorEvidenceR35(prior,exploration,null,null);
 }
 double[] relativeOperatorsR35(double[] prior,CreationBudgetR31 local,String dataset,List<String> skipped){
  if(!datasetHash.equals(dataset)){
   budgetReceipt=null;
   return null;
  }
  return operatorEvidenceR35(prior,0,local,skipped);
 }
 @SuppressWarnings("unchecked") private double[] operatorEvidenceR35(double[] prior,double exploration,
          CreationBudgetR31 local,List<String> skipped){
  budgetReceipt=null;
  Map<String,Object> f;
  try{f=budgetFrame();}
  catch(IllegalArgumentException invalid){
   if(invalid.getMessage()==null||!invalid.getMessage().startsWith("MATRIX_CONTRACT_"))throw invalid;
   return null;
  }
  if(f==null||!(f.get("points") instanceof List))return null;
  Map<String,Double> priors=new LinkedHashMap<>();double[] fixed=MutationOpsR27.defaultWeights();for(int i=0;i<MutationOpsR27.OPS.length;i++)priors.put(MutationOpsR27.OPS[i],fixed[i]);
  List<ResearchActionPolicyR33.Credit> credits=new ArrayList<>();List<Object> evidence=new ArrayList<>();
  for(Object o:(List<?>)f.get("points"))if(o instanceof Map){Map<String,Object> row=(Map<String,Object>)o;Object lo=row.get("lower"),hi=row.get("upper"),n=row.get("n"),a=row.get("parentHash"),b=row.get("childHash");if(priors.containsKey(row.get("operator"))&&lo instanceof Number&&hi instanceof Number&&((Number)lo).doubleValue()<=((Number)hi).doubleValue()&&n instanceof Number&&((Number)n).longValue()>=200&&Double.isFinite(((Number)lo).doubleValue())&&Double.isFinite(((Number)hi).doubleValue())&&(((Number)lo).doubleValue()>0||((Number)hi).doubleValue()<0)&&a instanceof String&&b instanceof String&&((String)a).matches("[0-9a-f]{64}")&&((String)b).matches("[0-9a-f]{64}")){
   if(local!=null){
    if(!(row.get("parentsR24") instanceof List))continue;
    var ids=new TreeSet<String>();
    boolean valid=true;
    for(Object id:(List<?>)row.get("parentsR24")){
     if(!(id instanceof String)||!((String)id).matches("[0-9a-f]{64}")||!ids.add((String)id))valid=false;
    }
    if(!valid||ids.isEmpty()||!ids.contains((String)a)||ids.contains((String)b))continue;
    // Never assign a fusion to a scalar mutation. The multiparent
    // allocator owns complete crossed or fused trials separately.
    String arm=DevelopmentPairsR35.operator((String)row.get("operator"),ids.size());
    String fingerprint=local.credit.key(arm,DevelopmentPairsR35.parentKey(ids),
             (String)b,DevelopmentPairsR35.WINDOW);
    if(local.credit.contains(fingerprint)){
     skipped.add(fingerprint);continue;
    }
    if(ids.size()>1)continue;
   }
   credits.add(new ResearchActionPolicyR33.Credit(String.valueOf(row.get("operator")),a+"|"+b+"|"+datasetHash+"|"+revision,datasetHash,((Number)n).longValue(),((Number)lo).doubleValue(),((Number)hi).doubleValue()));evidence.add(row);}}
  if(credits.isEmpty())return null;Map<String,Double> weights=ResearchActionPolicyR33.relativeR24(priors,credits,datasetHash,200,exploration);double[] result=new double[fixed.length];for(int i=0;i<result.length;i++)result[i]=weights.get(MutationOpsR27.OPS[i]);
  budgetReceipt=new LinkedHashMap<>();budgetReceipt.put("version","RESEARCH_PAIRED_BUDGET2_R335");budgetReceipt.put("role","SELECT");budgetReceipt.put("sourceRun",budgetRun());budgetReceipt.put("beforeWeights",prior.clone());budgetReceipt.put("afterWeights",result.clone());budgetReceipt.put("fixedPriors",fixed);budgetReceipt.put("explorationMass",.25);budgetReceipt.put("evidence",evidence);budgetReceipt.put("permanentFamilyDeletion",false);return result;
 }
 @SuppressWarnings("unchecked") public int familyCredit(String family){Map<String,Object> f=budgetFrame();if(f==null)return 0;Set<String> identities=new HashSet<>();for(Object o:(List<?>)f.get("points")){Map<String,Object> p=(Map<String,Object>)o;if(family.equals(p.get("family"))&&p.get("lower") instanceof Number&&((Number)p.get("lower")).doubleValue()>0)identities.add(String.valueOf(p.get("childHash")));}return identities.size();}
 private Map<String,Object> familyBudgetR335,expertBudgetR335;
 private Map<String,Double> expertWeightsR335;
 String expertSourceR24(){return runs.get("R09");}
 public Map<String,Double> expertWeightsR335(){return expertWeightsR335==null?Collections.<String,Double>emptyMap():expertWeightsR335;}
 private ResearchActionPolicyR33.Source actionSourceR335(String view){String run=runs.get(view);if(run==null)return null;Map<String,Object> c=sourceContractsR31.get(run);if(c==null)return null;return new ResearchActionPolicyR33.Source(view,run,datasetHash,String.valueOf(c.get("abi")),String.valueOf(c.get("source")),String.valueOf(c.get("role")),sourceInputsR31.get(run),sourceHashesR31.get(run),revision,((Number)c.get("through")).longValue(),((Number)c.get("available")).longValue());}
 private List<PolicySpecR27> probeProgramsR24;
 MechanismStudyR24 mechanismsR24=new MechanismStudyR24();
 /** The maximum number of pending exploration tickets, before capacity and structural checks. */
 public int mechanismCreditR335(String family){
  return MechanismStudyR24.GENERATOR.equals(family)?mechanismsR24.eligible.size():0;
 }
 public void familyBudgetR335(Map<String,Integer> before,Map<String,Integer> after){if(!frames.containsKey("R08"))return;familyBudgetR335=new LinkedHashMap<>();familyBudgetR335.put("before",new TreeMap<>(before));familyBudgetR335.put("after",new TreeMap<>(after));}
 @SuppressWarnings("unchecked") public String expertR335(StatsR27.SplitMix rng){Map<String,Object> f=frames.get("R09");if(f==null||!(f.get("points") instanceof List))return ExpertProposalsR27.EXPERTS[rng.nextInt(16)][0];
  if(expertWeightsR335==null){Map<String,Double> prior=new LinkedHashMap<>();for(String[] e:ExpertProposalsR27.EXPERTS)prior.put(e[0],1.0);List<ResearchActionPolicyR33.Credit> credits=new ArrayList<>();for(Object o:(List<?>)f.get("points"))if(o instanceof Map){Map<?,?> row=(Map<?,?>)o;Object n=row.get("n"),lo=row.get("lower"),hi=row.get("upper"),a=row.get("parentHash"),b=row.get("childHash");if(Boolean.TRUE.equals(row.get("gateVerifiedR24"))&&n instanceof Number&&((Number)n).longValue()>=200&&lo instanceof Number&&hi instanceof Number&&Double.isFinite(((Number)lo).doubleValue())&&Double.isFinite(((Number)hi).doubleValue())&&(((Number)lo).doubleValue()>0||((Number)hi).doubleValue()<0)&&a instanceof String&&b instanceof String)credits.add(new ResearchActionPolicyR33.Credit(String.valueOf(row.get("expert")),a+"|"+b+"|"+datasetHash+"|"+revision,datasetHash,((Number)n).longValue(),((Number)lo).doubleValue(),((Number)hi).doubleValue()));}
   if(credits.isEmpty())return ExpertProposalsR27.EXPERTS[rng.nextInt(16)][0];expertWeightsR335=ResearchActionPolicyR33.weights(prior,credits,datasetHash,200,.25);expertBudgetR335=new LinkedHashMap<>();expertBudgetR335.put("before",Collections.emptyMap());expertBudgetR335.put("after",expertWeightsR335);
  }
  double pick=rng.nextDouble(),sum=0;for(Map.Entry<String,Double> e:expertWeightsR335.entrySet()){sum+=e.getValue();if(pick<sum)return e.getKey();}return expertWeightsR335.keySet().iterator().next();
 }
 String appliedSourceR35(String object){
  if(BudgetUseR35.OP.equals(object))return budgetReceipt==null?null:operatorRunR24();
  if(BudgetUseR35.FAMILY.equals(object))return familyBudgetR335==null?null:runs.get("R08");
  if(BudgetUseR35.EXPERT.equals(object))return expertBudgetR335==null?null:runs.get("R09");
  throw new IllegalArgumentException("R35_BUDGET_KIND");
 }
 public void appendBudgetReceipt(ResearchWriteQueueR27.Batch b,int generation,long from,long through){
  appendBudgetReceipt(b,generation,from,through,null);
 }
 void appendBudgetReceipt(ResearchWriteQueueR27.Batch b,int generation,long from,long through,Map<String,Object> stats){
  if (typedPageR17 != null && generation == generatedAtR344 && !generatedVariantsR344.isEmpty()) {
   TypedGenerationRuleR342 rule = typedPageR17.selected;
   b.guardBefore(db -> {
    if (ResearchInputPinR30R1.admittedRevisionR341(db, datasetHash) != revision
        || ResearchInputPinR30R1.admittedRevisionR341(db, rule.dataset) != rule.revision)
     throw new ResearchStoreR30R1.StaleResearch();
    return 0;
   });
   for (PolicySpecR27 child : generatedVariantsR344) {
    b.add("INSERT OR IGNORE INTO r344_typed_raw_child(source_commit,abi,rule_id,dataset_hash,revision,generation,child_hash,structure_hash) VALUES(?,?,?,?,?,?,?,?)",
      BuildConfig.SOURCE_COMMIT_R26, rule.abi, rule.ruleId, datasetHash, revision, generation,
      child.policyHash(), FormulaIdentityR341.structure(child));
   }
  }
  if(budgetReceipt!=null&&budgetReceipt.get("sourceRun")!=null){
   String run=(String)budgetReceipt.get("sourceRun");
   appendNextUseR344(b,generation,viewForRunR335(run),"OP_WEIGHTS","operatorCallsR24");
   b.guardBefore(db->{ResearchInputPinR30R1.require(db,datasetHash,revision);return 0;});b.add("INSERT OR IGNORE INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",run,"BUDGET_APPLIED_GENERATION:"+generation,"RESEARCH_BUDGET",StatsR27.sha256("ORIGINAL_EVOLUTION_BUDGET"),"ORIGINAL_EVOLUTION_CURSOR_SAME_TRANSACTION",from,through,0,null,null,null,JsonR27.write(budgetReceipt));appendAppliedR335(b,stats,generation,through,viewForRunR335(run),"OP_WEIGHTS",budgetReceipt.get("beforeWeights"),budgetReceipt.get("afterWeights"));}
  mechanismsR24.protect(b,datasetHash,revision);
  if(familyBudgetR335!=null) appendNextUseR344(b,generation,"R08","FAMILY_ALLOCATION","generatedByFamilyR344");
  if(expertBudgetR335!=null) appendNextUseR344(b,generation,"R09","EXPERT_WEIGHTS","selectedExpertsR344");
  if(familyBudgetR335!=null)appendAppliedR335(b,stats,generation,through,"R08","FAMILY_ALLOCATION",familyBudgetR335.get("before"),familyBudgetR335.get("after"));
  if(expertBudgetR335!=null)appendAppliedR335(b,stats,generation,through,"R09","EXPERT_WEIGHTS",expertBudgetR335.get("before"),expertBudgetR335.get("after"));
 }
 private String viewForRunR335(String run){for(Map.Entry<String,String> e:runs.entrySet())if(e.getValue().equals(run))return e.getKey();throw new IllegalStateException("R335_BUDGET_SOURCE_RUN_MISSING");}
 private void appendAppliedR335(ResearchWriteQueueR27.Batch batch,Map<String,Object> stats,int generation,long through,String view,String object,Object before,Object after){
  String a=JsonR27.write(before),z=JsonR27.write(after);if(a.equals(z))return;
  if(view.equals("R10")&&!runs.containsKey("R10")&&runs.containsKey("MATRIX:EVOLUTION_CREDIT"))view="MATRIX:EVOLUTION_CREDIT";
  ResearchActionPolicyR33.Source source=actionSourceR335(view);if(source==null)return;
  ResearchActionStoreR33.Plan plan=new ResearchActionStoreR33.Plan(source,"BUDGET_APPLIED",RuntimeR27.LOOP+"|GEN:"+generation+"|"+object,a,z,1,actionOrdinalR335,System.currentTimeMillis(),datasetHash,revision);
  ResearchActionStoreR33.append(batch,plan,db->allocationReadbackR335(db,object));
  BudgetUseR35.retain(stats,object,plan,generation);
 }
 /** A next-use observation refers to an earlier action only when this generation used
  * its exact source and persisted allocation. A changed allocation remains a separate action. */
 private void appendNextUseR344(ResearchWriteQueueR27.Batch batch,int generation,String view,String object,String countField){
  ResearchActionPolicyR33.Source source=actionSourceR335(view);
  if(source==null||generation<1)return;
  String previous=RuntimeR27.LOOP+"|GEN:"+(generation-1)+"|"+object;
  batch.guardAfter(db->{
   try(Cursor action=db.rawQuery("SELECT consume_key,before_hash,after_hash,applied_json FROM r33_research_applied WHERE source_run=? AND view_id=? AND object_key=? AND action_kind='BUDGET_APPLIED' AND source_commit=? AND source_revision=? AND dataset_hash=? AND role=? AND input_hash=? AND product_hash=? AND source_abi=?",
           new String[]{source.run,view,previous,source.commit,Long.toString(source.revision),source.dataset,source.role,source.inputHash,source.productHash,source.abi})){
    if(!action.moveToFirst())return 0;
    String key=action.getString(0),before=action.getString(1),after=action.getString(2),applied=action.getString(3);
    if(action.moveToNext()||before.equals(after)||!after.equals(StatsR27.sha256(applied)))return 0;
    if(!ResearchInputPinR30R1.runValid(db,source.run))return 0;
    try(Cursor q=db.rawQuery("SELECT snapshot FROM r27_evolution_cursor WHERE loop=?",new String[]{RuntimeR27.LOOP})){
     if(!q.moveToFirst())return 0;
     Map<?,?> cursor=(Map<?,?>)JsonR27.parse(EvolutionPublicationStoreR31.resolveSnapshot(db,q.getString(0)));
     if(!(cursor.get("generation") instanceof Number)||((Number)cursor.get("generation")).longValue()!=generation)return 0;
     if(!(cursor.get("genStats") instanceof Map))return 0;
     Map<?,?> stats=(Map<?,?>)cursor.get("genStats");
     Object counts=stats.get(countField);
     if(!(counts instanceof Map)||((Map<?,?>)counts).isEmpty())return 0;
     String actual=allocationJsonR344(cursor,object);
     if(!after.equals(StatsR27.sha256(actual)))return 0;
     if(view.equals("R08")&&!actual.equals(JsonR27.write(counts)))return 0;
     if(object.equals("OP_WEIGHTS")&&!OperatorBudgetR24.readback(stats,source.run,generation,actual))return 0;
     Map<String,Object> observation=new LinkedHashMap<>();
     observation.put("sourceRun",source.run);observation.put("inputHash",source.inputHash);
     observation.put("productHash",source.productHash);observation.put("actionReceipt",key);
     observation.put("view",view);observation.put("generation",generation);observation.put("role",source.role);
     observation.put("beforeHash",before);observation.put("afterHash",after);
     observation.put("actualAllocation",JsonR27.parse(actual));observation.put("actualInvocations",counts);
     db.execSQL("INSERT OR IGNORE INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
             new Object[]{source.run,"NEXT_USE:"+key+":"+generation,"NEXT_GENERATION_ALLOCATION",key,
                     "ORIGINAL_EVOLUTION_CURSOR",source.throughOrdinal,source.throughOrdinal,0,null,null,null,JsonR27.write(observation)});
    }
   }
   return 0;
  });
 }
 private static String allocationReadbackR335(SQLiteDatabase db,String object){
  try(Cursor q=db.rawQuery("SELECT snapshot FROM r27_evolution_cursor WHERE loop IN (?,?) ORDER BY CASE loop WHEN ? THEN 0 ELSE 1 END LIMIT 1",new String[]{RuntimeR27.LOOP,"MAIN",RuntimeR27.LOOP})){
   if(!q.moveToFirst())return JsonR27.write("OP_WEIGHTS".equals(object)?MutationOpsR27.defaultWeights():Collections.emptyMap());
   Map<?,?> snapshot=(Map<?,?>)JsonR27.parse(EvolutionPublicationStoreR31.resolveSnapshot(db,q.getString(0)));
   return allocationJsonR344(snapshot,object);
  }
 }
 static String allocationJsonR344(Map<?,?> snapshot,String object){
   Object value;
   if("OP_WEIGHTS".equals(object))value=snapshot.get("opWeights");
   else if("FAMILY_ALLOCATION".equals(object)){Object creation=snapshot.get("creationBudgetR31");value=creation instanceof Map?((Map<?,?>)creation).get("lastAllocation"):Collections.emptyMap();}
   else {Object stats=snapshot.get("genStats");value=stats instanceof Map?((Map<?,?>)stats).get("expertWeightsR335"):Collections.emptyMap();}
   return JsonR27.write(value==null?Collections.emptyMap():value);
 }
 @SuppressWarnings("unchecked") public PolicySpecR27 measuredPrune(PolicySpecR27 parent,int generation){Map<String,Object> matrix=frames.get("MATRIX:COUNTER_EVIDENCE");if(matrix==null||!(matrix.get("details") instanceof Map))return pruneNegativeMemoryR335(parent,generation);Object receipts=((Map<?,?>)matrix.get("details")).get("sourceReceipts");if(!(receipts instanceof List))return pruneNegativeMemoryR335(parent,generation);for(Object o:(List<?>)receipts){Map<String,Object> p=(Map<String,Object>)o;if(!(p.get("parent") instanceof String)||!(p.get("upper95") instanceof Number)||((Number)p.get("upper95")).doubleValue()>=0)continue;PolicySpecR27 measuredParent=PolicySpecR27.parse((String)p.get("parent"));if(!parent.policyHash().equals(measuredParent.policyHash()))continue;PolicySpecR27 child=DirectedResearchPolicyR30R1.counterfactualR31(parent,(String)p.get("componentPath"),generation);if(!child.policyHash().equals(p.get("counterfactualHash")))throw new IllegalStateException("COUNTER_MATRIX_CHILD_SUBSTITUTION");Map<String,Object> causal=frames.get("MATRIX:CAUSAL_SUPPORT");if(causal!=null){int row=axis(causal,"rows").indexOf(parent.policyHash()+":"+p.get("componentPath"));if(row>=0){if(cell(causal,row,0)!=1||cell(causal,row,1)!=1||cell(causal,row,2)<4)return null;use("MATRIX:CAUSAL_SUPPORT");}}use("MATRIX:COUNTER_EVIDENCE");if(p.get("sourceRun") instanceof String)used.add(ResearchContractR30R1.sha((String)p.get("sourceRun")));return annotate(child);}return pruneNegativeMemoryR335(parent,generation);}
 /** R17 reuses only the exact measured parent/component/input. The negative sign refers to the
  * WITH component arm, so the real mutation is its verified removal; the better removal arm is never skipped. */
 private PolicySpecR27 pruneNegativeMemoryR335(PolicySpecR27 parent,int generation){Map<String,Object> frame=frames.get("R17");if(frame==null||!(frame.get("points") instanceof List))return null;
  for(Object raw:(List<?>)frame.get("points"))if(raw instanceof Map){Map<?,?> row=(Map<?,?>)raw;if(!parent.policyHash().equals(row.get("parentHash"))||!(row.get("negativeContribution") instanceof Map))continue;Map<?,?> negative=(Map<?,?>)row.get("negativeContribution");Object source=negative.get("sourceContract");if(!(source instanceof Map))continue;Map<?,?> c=(Map<?,?>)source;Object n=row.get("n"),upper=row.get("upper");
   if(!datasetHash.equals(c.get("dataset"))||!(c.get("revision") instanceof Number)||((Number)c.get("revision")).longValue()!=revision||!FrozenConfirmationR30.currentSemantics().equals(c.get("abi"))||!BuildConfig.SOURCE_COMMIT_R26.equals(c.get("source"))||!"SELECT".equals(c.get("role"))||!parent.policyHash().equals(c.get("policy"))||!(n instanceof Number)||((Number)n).longValue()<200||!(upper instanceof Number)||!Double.isFinite(((Number)upper).doubleValue())||((Number)upper).doubleValue()>=0||!(negative.get("completeBlocks") instanceof Number)||((Number)negative.get("completeBlocks")).longValue()<4||!(negative.get("missingIssues") instanceof Number)||((Number)negative.get("missingIssues")).longValue()!=0||!(negative.get("incompleteFullBlocks") instanceof Number)||((Number)negative.get("incompleteFullBlocks")).longValue()!=0)continue;
   Object path=negative.get("componentPath");if(!(path instanceof String)||!ResearchContractR30R1.hash(parent.policyHash()+"|"+path).equals(negative.get("mechanismHash")))continue;
   PolicySpecR27 child=DirectedResearchPolicyR30R1.counterfactualR31(parent,(String)path,generation);if(!child.policyHash().equals(negative.get("counterfactualHash"))||child.policyHash().equals(parent.policyHash())||child.position!=parent.position||!FailureProfileR30.legal(child))throw new IllegalStateException("R335_NEGATIVE_MEMORY_COUNTERFACTUAL_CHANGED");
   use("R17");return annotate(child);
  }return null;
 }

 @SuppressWarnings("unchecked") private List<?> axis(Map<String,Object> m,String key){Object x=m.get(key);return x instanceof List?(List<?>)x:Collections.emptyList();}
 @SuppressWarnings("unchecked") private Map<String,Object> details(Map<String,Object> m){Object x=m.get("details");return x instanceof Map?(Map<String,Object>)x:Collections.emptyMap();}
 private double cell(Map<String,Object> m,int row,int column){List<?> rows=axis(m,"values");if(row<0||row>=rows.size())return Double.NaN;List<?> values=(List<?>)rows.get(row);if(column<0||column>=values.size()||!(values.get(column) instanceof Number))return Double.NaN;return ((Number)values.get(column)).doubleValue();}
 private long support(Map<String,Object> m,int row,int column){List<?> rows=axis(m,"support");if(row<0||row>=rows.size())return 0;List<?> values=(List<?>)rows.get(row);return column>=0&&column<values.size()&&values.get(column) instanceof Number?((Number)values.get(column)).longValue():0;}
 public int position(StatsR27.SplitMix r,int fallback){Map<String,Object> m=frames.get("MATRIX:NUMBER_POSITION_COMPATIBILITY");if(m==null||r.chance(.25))return fallback;double best=-1;List<Integer> positions=new ArrayList<>();for(int p=0;p<10;p++){double deviation=0;boolean known=true;for(int k=0;k<10;k++){double value=cell(m,k,p);if(!Double.isFinite(value)||support(m,k,p)<200){known=false;break;}deviation+=(value-.1)*(value-.1);}if(known){if(deviation>best+1e-12){positions.clear();best=deviation;}if(Math.abs(deviation-best)<1e-12)positions.add(p+1);}}if(positions.isEmpty()||best<=1e-12)return fallback;/* R31-B08-C04: a flat (no-signal) frame is no product, not a random consumption */use("MATRIX:NUMBER_POSITION_COMPATIBILITY");return positions.get(r.nextInt(positions.size()));}
 public List<PolicySpecR27> fusionParents(List<PolicySpecR27> archive,StatsR27.SplitMix r){String kind=frames.containsKey("MATRIX:ALGORITHM_COMPLEMENTARITY")&&(!frames.containsKey("MATRIX:TEACHER_DIVERSITY")||r.chance(.5))?"MATRIX:ALGORITHM_COMPLEMENTARITY":"MATRIX:TEACHER_DIVERSITY";Map<String,Object> m=frames.get(kind);if(r.chance(.25))return archive;if(m==null)return fusionFrameParentsR335(archive,r);Map<String,PolicySpecR27> policies=new HashMap<>();for(PolicySpecR27 p:archive)policies.put(p.policyHash(),p);List<?> rows=axis(m,"rows"),cols=axis(m,"columns");List<List<PolicySpecR27>> eligible=new ArrayList<>();for(int i=0;i<rows.size();i++)for(int j=0;j<cols.size();j++){if(i==j)continue;double correlation=cell(m,i,j);PolicySpecR27 a=policies.get(String.valueOf(rows.get(i))),b=policies.get(String.valueOf(cols.get(j)));if(a!=null&&b!=null&&a.position==b.position&&support(m,i,j)>=200&&Double.isFinite(correlation)&&(kind.equals("MATRIX:TEACHER_DIVERSITY")?correlation>.01:correlation>.2))eligible.add(Arrays.asList(a,b));}if(eligible.isEmpty())return fusionFrameParentsR335(archive,r);use(kind);return eligible.get(r.nextInt(eligible.size()));}
 private List<PolicySpecR27> fusionFrameParentsR335(List<PolicySpecR27> archive,StatsR27.SplitMix r){Map<String,Object> f=frames.get("R12");if(f==null||!(f.get("points") instanceof List))return archive;Map<String,PolicySpecR27> byHash=new HashMap<>();for(PolicySpecR27 p:archive)byHash.put(p.policyHash(),p);List<List<PolicySpecR27>> eligible=new ArrayList<>();for(Object o:(List<?>)f.get("points"))if(o instanceof Map){Map<?,?> row=(Map<?,?>)o;PolicySpecR27 a=byHash.get(row.get("parentA")),b=byHash.get(row.get("parentB"));Object n=row.get("n"),corr=row.get("residualCorrelation");if(Boolean.TRUE.equals(row.get("complementaryResearchOnly"))&&a!=null&&b!=null&&!a.policyHash().equals(b.policyHash())&&a.position==b.position&&n instanceof Number&&((Number)n).longValue()>=200&&corr instanceof Number&&Double.isFinite(((Number)corr).doubleValue())&&Math.abs(((Number)corr).doubleValue())<=1&&Math.abs(((Number)corr).doubleValue())<FusionOpsR27.MAX_CORRELATION)eligible.add(Arrays.asList(a,b));}if(eligible.isEmpty())return archive;use("R12");return eligible.get(r.nextInt(eligible.size()));}
 private String traceR35(Map<String,Object> matrix,int index){
  List<?> traces=axis(details(matrix),"selectTraceR35");
  return index>=0&&index<traces.size()&&traces.get(index) instanceof String?(String)traces.get(index):"";
 }
 // A teacher supplies an executable prior, never a quality estimate. Shrink
 // its weight for missing probes or concentrated marginal predictions.
 private double teacherWeightR35(Map<String,Object> matrix,int index){
  long n=support(matrix,index,0);
  long total=MatrixContractR24.number(details(matrix).get("calendarIssues"));
  if(n<=0||n>total)return Double.NaN;
  double entropy=0;
  for(int k=0;k<10;k++){
   double p=cell(matrix,index,k);
   if(support(matrix,index,k)!=n||!Double.isFinite(p)||p<0||p>1)return Double.NaN;
   if(p>0)entropy-=p*Math.log(p);
  }
  return .5*n/total*Math.min(1,entropy/Math.log(10));
 }
 public PolicySpecR27 premiseHypothesis(IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
  if(r.chance(.25)||isolatedSourcesR341.containsKey("MATRIX:CONTRADICTION"))return null;
  Map<String,Object> contradiction=frames.get("MATRIX:CONTRADICTION"),
          invariance=frames.get("MATRIX:INVARIANCE"),reverse=frames.get("MATRIX:REVERSE_REASONING");
  boolean forward=frames.containsKey("MATRIX:FORWARD_REASONING")&&contradiction!=null
          &&(!frames.containsKey("MATRIX:EVIDENCE_TEACHER")||r.chance(.5));
  String source=forward?"MATRIX:FORWARD_REASONING":"MATRIX:EVIDENCE_TEACHER";
  Map<String,Object> m=frames.get(source);
  if(m==null)return null;
  List<?> programs=axis(details(m),forward?"programsAndPremises":"teacherPrograms");
  if(programs.isEmpty())return null;
  int index=r.nextInt(programs.size());
  PolicySpecR27 base=PolicySpecR27.parse((String)programs.get(index));
  if(ctx.champion!=null&&base.position!=ctx.champion.position)return null;
  String trace=traceR35(m,index);
  if(trace.isEmpty())return null;
  double weight=forward?.5:teacherWeightR35(m,index);
  if(!(weight>0))return null;
  int at=contradiction==null?-1:axis(contradiction,"rows").indexOf(base.policyHash());
  if(at>=0){
   if(!trace.equals(traceR35(contradiction,at))||cell(contradiction,at,0)!=0
           ||cell(contradiction,at,1)>.2||cell(contradiction,at,2)!=0)return null;
   if(!forward&&support(m,index,0)!=support(contradiction,at,2))return null;
  }
  if(forward){
   if(at<0||cell(m,index,0)!=1||cell(m,index,1)<.8||!(cell(m,index,2)>=.9))return null;
   for(int k=0;k<3;k++){
    long n=support(m,index,k);
    if(n<=0||n!=support(contradiction,at,k)
            ||Math.abs(cell(m,index,k)+cell(contradiction,at,k)-1)>1e-10)return null;
   }
  }
  int transform=invariance==null?-1:axis(invariance,"rows").indexOf(base.policyHash());
  // An eligible program needs its exact pair. A dropped or stale
  // invariance row must not silently become a successful experiment.
  if(transform<0&&InvarianceStudyR24.exchange(base)!=null)return null;
  if(transform>=0&&!InvarianceStudyR24.stable(details(invariance),transform,base.policyHash(),
          support(invariance,transform,0),cell(invariance,transform,0),cell(invariance,transform,1),
          cell(invariance,transform,2)))return null;
  if(reverse==null||!Integer.valueOf(base.position).equals(details(reverse).get("targetPosition") instanceof Number?((Number)details(reverse).get("targetPosition")).intValue():null))return null;int src=((Number)details(reverse).get("sourcePosition")).intValue();double nonuniform=0;for(int y=0;y<10;y++)for(int x=0;x<10;x++)if(support(reverse,y,x)>=20){double value=cell(reverse,y,x);if(Double.isFinite(value))nonuniform+=Math.abs(value-.1);}if(nonuniform<=.1)return null;
  PolicyAstR27.Node ast=PolicyAstR27.op("mix",weight,PolicyAstR27.op("zscore",base.ast),
          PolicyAstR27.op("zscore",PolicyAstR27.leaf("crosscond",src)));
  PolicySpecR27 child=new PolicySpecR27(ast,base.position,base.rule,base.program,base.threshold,
          base.rate,1,true,base.lr,base.forget,IdeaFamilyR27.meta("I10","RESEARCH_PREMISE_HYPOTHESIS",
          ctx.generation,r.state,"Executable premise/reverse-association hypothesis; research screening only, independent confirmation required",base.policyHash()));
  if(!FailureProfileR30.legal(child)||ast.depth()>ctx.maxDepth)return null;
  use(source);use("MATRIX:REVERSE_REASONING");
  if(at>=0)use("MATRIX:CONTRADICTION");
  if(transform>=0)use("MATRIX:INVARIANCE");
  return annotate(child);
 }
 public PolicySpecR27 calibrationHypothesis(PolicySpecR27 base,IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
  if(ctx==null||ctx.evaluation==null||!datasetHash.equals(ctx.evaluation.data.datasetHash))return null;
  ActLedgerR24.Decision choice=ActLedgerR24.choose(base,frames.get("R13"),frames.get("MATRIX:FEEDBACK"),
                                                  frames.get("MATRIX:STUDENT_ERROR"));
  if(choice==null||r.chance(.25))return null;
  if(Double.compare(choice.fitted,ctx.evaluation.temperature(base))!=0)return null;
  PolicySpecR27 child=new PolicySpecR27(base.ast,base.position,base.rule,base.program,base.threshold,base.rate,
       choice.next,false,base.lr,base.forget,IdeaFamilyR27.meta("I13","RESEARCH_TEMPERATURE",
       ctx.generation,r.state,choice.description(),base.policyHash()));
  if(child.policyHash().equals(base.policyHash()))return null;
  for(String source:choice.sources)use(source);
  Map<?,?> original=frames.get(choice.sources[0]);
  if(choice.sources.length==2)original=MatrixContractR24.map(original.get("details"));
  temperatureActionsR24.put(child.policyHash(),ActChangeR24.record(base,child,
      MatrixContractR24.map(original.get(ActLedgerR24.KEY))));
  return annotate(child);
 }

 public PolicySpecR27 failurePrescriptionR335(PolicySpecR27 parent,IdeaFamilyR27.Context ctx,StatsR27.SplitMix rng){
  Map<String,Object> f=frames.get("R05");
  if(f==null||ctx.evaluation==null||!datasetHash.equals(ctx.evaluation.data.datasetHash)||
     !datasetHash.equals(f.get("datasetHash"))||!"SELECT".equals(f.get("role"))||rng.chance(.25)||!(f.get("points") instanceof List))return null;
  for(Object o:(List<?>)f.get("points"))if(o instanceof Map){
   Map<?,?> row=(Map<?,?>)o;Object hash=row.get("parentHash");
   PolicySpecR27 actual=parent!=null&&parent.policyHash().equals(hash)?parent:null;
   if(actual==null)for(PolicySpecR27 available:ctx.archive)if(available.policyHash().equals(hash)){actual=available;break;}
   if(!ResearchStudyTaskR30R1.supported(actual))continue;
   PolicySpecR27 child;
   try{child=FailureEditR24.verify(actual,row,ctx.evaluation);}
   catch(IllegalArgumentException malformed){
    Error fatal=FailureDispositionR31.processFatalCause(malformed);if(fatal!=null)throw fatal;
    if(MatrixResearchR30R1.isStorageFaultR31(malformed)||FailureDispositionR31.classify(malformed).disposition!=FailureDispositionR31.Disposition.FAULT)throw malformed;
    return null;
   }
   if(child==null)return null;
   boolean structural=FailureEditR24.TYPE.equals(row.get("kindR24"));
   if(structural&&!row.get("cluster").equals(f.get("failureClusterR24")))return null;
   use("R05");return annotate(child.withMeta(IdeaFamilyR27.meta("I10",structural?"RESEARCH_FAILURE_ARM":"RESEARCH_FAILURE_LEAF",
      ctx.generation,rng.state,"SELECT "+row.get("kindR24")+" path="+row.get("path")+" cluster="+f.get("failureClusterR24")+
      " independent confirmation required",actual.policyHash())));
  }return null;
 }
 String failureClusterR24(){
  Map<String,Object> f=frames.get("R05");
  return f==null?"NONE":String.valueOf(f.get("failureClusterR24"));
 }
 public PolicySpecR27 residualHypothesis(PolicySpecR27 base,IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){Map<String,Object> residual=frames.get("MATRIX:RESIDUAL_MECHANISM");if(residual==null||r.chance(.25)||!base.policyHash().equals(residual.get("policyHash"))||SetIntersectionPolicyR30.exact(base))return null;double largest=0;for(int bin=0;bin<3;bin++)for(int k=0;k<10;k++)if(support(residual,bin,k)>=200&&Double.isFinite(cell(residual,bin,k)))largest=Math.max(largest,Math.abs(cell(residual,bin,k)));if(largest<.05)return null;PolicyAstR27.Node ast=PolicyAstR27.op("mix",.5,PolicyAstR27.op("zscore",base.ast),PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",base.position,32)));PolicySpecR27 child=base.withAst(ast,IdeaFamilyR27.meta("I10","RESEARCH_RESIDUAL_SMOOTHING",ctx.generation,r.state,"Observed class residual motivates a refutable causal-frequency smoothing hypothesis; no claimed gain",base.policyHash()));if(!FailureProfileR30.legal(child)||ast.depth()>ctx.maxDepth)return null;use("MATRIX:RESIDUAL_MECHANISM");return annotate(child);}
 public PolicySpecR27 actionHypothesis(PolicySpecR27 base,IdeaFamilyR27.Context ctx,StatsR27.SplitMix r){
  if(!IdeaFamilyR27.Grow.scoreParent(base,0))return null;
  Map<String,Object> m=frames.get("MATRIX:ACTION_UTILITY");if(m==null||r.chance(.25)||!(details(m).get("actionPolicy") instanceof String)||!base.policyHash().equals(PolicySpecR27.parse((String)details(m).get("actionPolicy")).policyHash())||support(m,1,2)<200||!Double.isFinite(cell(m,1,2))||cell(m,1,2)>=0||SetIntersectionPolicyR30.exact(base))return null;double rate=Math.max(.02,Math.min(.5,base.rate>0?base.rate/2:.15));PolicySpecR27 child=SelectorPolicyR30.combine(base,base.position,PolicySpecR27.Rule.QUANTILE,0,rate,ctx.evaluation,IdeaFamilyR27.meta("I13","RESEARCH_ACTION_DOMAIN",ctx.generation,r.state,"Negative SELECT unit-utility suggests a new preregistered action-domain hypothesis; no old certificate borrowed",base.policyHash()));use("MATRIX:ACTION_UTILITY");return annotate(child);}
 public PolicySpecR27 annotate(PolicySpecR27 p){if(p==null||used.isEmpty())return p;PolicySpecR27.Meta m=p.meta;if(m==null)throw new IllegalStateException("RESEARCH_PROVENANCE_META_REQUIRED");String refs=String.join(",",used);PolicySpecR27 annotated=p.withMeta(new PolicySpecR27.Meta(m.idea,m.operator,m.parents,m.generation,m.seed,m.reason+MARK+refs+"]"));recordUsageR31(annotated,new ArrayList<>(used));return annotated;}
 /** R31-B08-C02: every actual use of a research source: which runs, which child, which parents and operator. A use
  * whose child equals a parent changed nothing and is recorded as NO_EFFECTIVE_CHANGE, never as a consumption. */
 private final List<Map<String,Object>> usagesR31=new ArrayList<>();
 private void recordUsageR31(PolicySpecR27 child,List<String> runs){Map<String,Object> u=new LinkedHashMap<>();u.put("sourceRuns",runs);u.put("childHash",child.policyHash());u.put("operator",child.meta.operator);u.put("idea",child.meta.idea);u.put("parents",new ArrayList<Object>(child.meta.parents));
  boolean changed=!child.meta.parents.contains(child.policyHash());u.put("effect",changed?"STRUCTURE_OR_PARAMETER_CHANGED":"NO_EFFECTIVE_CHANGE");u.put("datasetHash",datasetHash);u.put("sourceRevision",revision);usagesR31.add(u);}
 public List<Map<String,Object>> usagesR31(){return Collections.unmodifiableList(usagesR31);}
 /** Ablation: the same context without one source run (its frames are invisible), to measure that run's influence. */
 public ResearchContextR30R1 withoutSourceRunR31(String run){ResearchContextR30R1 copy=new ResearchContextR30R1(datasetHash,revision);copy.actionOrdinalR335=actionOrdinalR335;for(Map.Entry<String,Map<String,Object>> e:frames.entrySet())if(!run.equals(runs.get(e.getKey()))){copy.frames.put(e.getKey(),e.getValue());if(runs.containsKey(e.getKey())){String source=runs.get(e.getKey());copy.runs.put(e.getKey(),source);if(sourceHashesR31.containsKey(source))copy.sourceHashesR31.put(source,sourceHashesR31.get(source));if(sourceContractsR31.containsKey(source))copy.sourceContractsR31.put(source,sourceContractsR31.get(source));if(sourceInputsR31.containsKey(source))copy.sourceInputsR31.put(source,sourceInputsR31.get(source));}}return copy;}
 public Set<String> sourceRunsR31(){return Collections.unmodifiableSet(new LinkedHashSet<>(runs.values()));}
 public static List<String> references(PolicySpecR27 p){if(p==null||p.meta==null||p.meta.reason==null)return Collections.emptyList();String reason=p.meta.reason;int start=reason.lastIndexOf(MARK);if(start<0)return Collections.emptyList();int end=reason.indexOf(']',start+MARK.length());if(end<0)throw new IllegalStateException("RESEARCH_REFERENCE_FORMAT");List<String> ids=Arrays.asList(reason.substring(start+MARK.length(),end).split(","));if(ids.size()>4)throw new IllegalStateException("RESEARCH_REFERENCE_BUDGET");for(String id:ids)ResearchContractR30R1.sha(id);return ids;}
 static String proposal(PolicySpecR27 p,String dataset,List<String> refs){return StatsR27.sha256("RESEARCH_HYPOTHESIS1|"+dataset+'|'+p.policyHash()+'|'+String.join(",",refs));}
 public static String stage(ResearchWriteQueueR27.Batch b,PolicySpecR27 p,String dataset,long revision,long now){return stage(b,p,dataset,revision,now,Collections.emptyMap());}
 private static String stage(ResearchWriteQueueR27.Batch b,PolicySpecR27 p,String dataset,long revision,long now,Map<String,Object> action){List<String> refs=references(p);if(refs.isEmpty())return null;String id=proposal(p,dataset,refs);Map<String,Object> payload=new LinkedHashMap<>();payload.put("candidate",p.fullJson());payload.put("candidateHash",p.policyHash());payload.put("sourceRuns",refs);payload.put("consumer",p.meta.idea);payload.put("role","SELECT");if(!action.isEmpty())payload.put("actionContractR31",action);String json=JsonR27.write(payload);b.guardBefore(db->{ResearchInputPinR30R1.require(db,dataset,revision);for(String ref:refs)try(Cursor q=db.rawQuery("SELECT role,source_revision,source_commit,summary_json FROM r30r1_analysis_run WHERE run_id=? AND dataset_hash=? AND status='COMMITTED'",new String[]{ref,dataset})){if(!q.moveToFirst()||!"SELECT".equals(q.getString(0))||q.getLong(1)!=revision||!ResearchStoreR30R1.currentSource(q.getString(2),q.getString(3)))throw new ResearchStoreR30R1.StaleResearch();}return 0;});b.add("INSERT OR IGNORE INTO r30r1_proposal VALUES(?,?,?,?,?,?,?,?,?)",id,refs.get(0),p.meta.parents.isEmpty()?StatsR27.sha256("NO_PARENT_NEW_HYPOTHESIS"):p.meta.parents.get(0),"SUPPORTED_RESEARCH_HYPOTHESIS",json,StatsR27.sha256(json),"READY","Research source consumed to construct exact typed candidate; original birth gate and independent confirmation remain",now);return id;}
}
