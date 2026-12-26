package com.ethk3.novaonepro.strategyv2;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;import com.ethk3.novaonepro.TargetIssueResolver;import java.util.*;

/** Kind-specific computations from original research objects. No chart cache, formal outcome feedback or invented teacher. */
public final class MatrixEvidenceR30R1 {
 private MatrixEvidenceR30R1(){}
 static List<PolicySpecR27> teachers(List<PolicySpecR27> candidates){List<PolicySpecR27> out=new ArrayList<>();for(PolicySpecR27 p:candidates)if(out.stream().noneMatch(x->x.policyHash().equals(p.policyHash()))&&ResearchStudyTaskR30R1.supported(p)&&!SetIntersectionPolicyR30.exact(p)&&(out.isEmpty()||out.get(0).position==p.position)){out.add(p);if(out.size()==4)break;}return out;}
 static MatrixTensorR30R1.Tensor tensor(String kind,EvalContextR27 c,long revision,List<String> rows,List<String> cols,double[][] values,long[][] n,Map<String,Object> details){String through=c.data.issues[c.split.selectTo-1];details.put("role","SELECT");
     details.put("fromOrdinal",c.data.ordinals[c.split.selectFrom]);
     details.put("throughOrdinal",c.data.ordinals[c.split.selectTo-1]);
     details.put("calendarIssues",c.split.selectTo-c.split.selectFrom);
     details.put("unitR31",MatrixContractR24.unit(kind));
     details.put("formalLabelsRead",0);details.put("scope","ORIGINAL_SELECT_CAUSAL_REPLAY_OR_MACHINE_RESEARCH_NOT_SAVED_LIVE_PREDRAW_OR_NATURAL_CERTIFICATE");details.put("abi",FrozenConfirmationR30.currentSemantics());return new MatrixTensorR30R1.Tensor(kind,"SELECT",c.data.datasetHash,StatsR27.sha256("MATRIX_RESEARCH_SOURCE:"+kind),through,TargetIssueResolver.next(through).targetIssue,revision,rows,cols,values,n,details);}
 static List<String> names(List<PolicySpecR27> ps){List<String> out=new ArrayList<>();for(PolicySpecR27 p:ps)out.add(p.policyHash());return out;}
 public static MatrixTensorR30R1.Tensor compute(String kind,EvalContextR27 c,List<PolicySpecR27> candidates,long revision){
  if(c.labels!=c.data.draws)throw new IllegalArgumentException("TYPED_MATRIX_ORIGINAL_SELECT");List<PolicySpecR27> ps=teachers(candidates);Map<String,Object> d=new LinkedHashMap<>();int from=c.split.selectFrom,to=c.split.selectTo;if(from>=to)return null;
  if(MatrixForecastR35.handles(kind))return new MatrixForecastR35(c).produce(kind,ps,revision);
  if(kind.equals("REVERSE_REASONING")){
   MatrixOriginalR35.requireVisible(kind,c.data,from,to);
   int target=ps.isEmpty()?1:ps.get(0).position,source=target%10+1;double[][] v=new double[10][10];long[][] n=new long[10][10];long[] totals=new long[10];for(int t=from;t<to;t++)if(c.data.consecutive(t,1)){int previous=c.data.draws[t-1][source-1]-1,actual=c.data.draws[t][target-1]-1;v[actual][previous]++;totals[previous]++;}for(int y=0;y<10;y++)for(int x=0;x<10;x++){v[y][x]=(v[y][x]+1)/(totals[x]+10.0);n[y][x]=totals[x];}d.put("estimator","SMOOTHED_P_TARGET_GIVEN_STRICT_PREVIOUS_SOURCE_NUMBER_HYPOTHESIS_NOT_CAUSAL_IDENTIFICATION");d.put("targetPosition",target);d.put("sourcePosition",source);d.put("lag",1);return tensor(kind,c,revision,MatrixResearchR30R1.labels("targetNumber",10),MatrixResearchR30R1.labels("previousSourceNumber",10),v,n,d);
  }
  return null;
 }
 static List<String> programs(List<PolicySpecR27> ps){List<String> out=new ArrayList<>();for(PolicySpecR27 p:ps)out.add(p.fullJson());return out;}
 static MatrixTensorR30R1.Tensor efficiencyR24(EvalContextR27 c,long revision,List<Map<String,Object>> costs){
   String kind="RESOURCE_EFFICIENCY";
   Map<String,Object> details=new LinkedHashMap<>();
   if(costs.isEmpty())return null;
   if(costs.size()>64)costs=costs.subList(0,64);
   List<String> rows=new ArrayList<>();
   double[][] v=new double[costs.size()][4];long[][] n=new long[costs.size()][4];
   for(int i=0;i<costs.size();i++){
      Map<String,Object> cost=costs.get(i);
      rows.add(String.valueOf(cost.get("task")));
      v[i][0]=MatrixContractR24.number(cost.get("actualContinuationCpuNs"))/1000000.;
      v[i][1]=MatrixContractR24.number(cost.get("quanta"));
      n[i][0]=n[i][1]=MatrixContractR24.number(cost.get("quanta"));
   }
   details.put("actualTaskCosts",costs);
   details.put("missingResources","Per-task memory and queue wait are not measured; no values fabricated");
   details.put("unitScope","Actual current-session continuation CPU milliseconds and quanta; not per-policy CPU or an independent issue count");
   return tensor(kind,c,revision,rows,Arrays.asList("ACTUAL_CPU_MS","OBSERVED_QUANTA","MEMORY_BYTES_UNKNOWN","QUEUE_WAIT_MS_UNKNOWN"),v,n,details);
  }
 @SuppressWarnings("unchecked") public static MatrixTensorR30R1.Tensor stored(String kind,SQLiteDatabase db,EvalContextR27 c,long revision,RuntimeR27 runtime){
  Map<String,Object> details=new LinkedHashMap<>();if(kind.equals("CAUSAL_SUPPORT")||kind.equals("COUNTER_EVIDENCE")){
   List<Map<String,Object>> rows=MatrixCounterR24.sources(db,c,revision,kind.equals("COUNTER_EVIDENCE"));
   if(rows.isEmpty())return null;
   List<String> labels=new ArrayList<>();
   for(Map<String,Object> row:rows)labels.add(((Map<?,?>)row.get("sourceContract")).get("policy")+":"+row.get("componentPath"));
   if(kind.equals("CAUSAL_SUPPORT")){double[][] v=new double[rows.size()][3];long[][] n=new long[rows.size()][3];for(int i=0;i<rows.size();i++){Map<String,Object> p=rows.get(i);Map<?,?> contract=(Map<?,?>)p.get("sourceContract");PolicySpecR27 parent=PolicySpecR27.parse((String)p.get("parent"));boolean exact=DirectedResearchPolicyR30R1.counterfactualR31(parent,(String)p.get("componentPath"),0).policyHash().equals(p.get("counterfactualHash"));v[i][0]=contract!=null&&"SELECT".equals(contract.get("role"))?1:0;v[i][1]=exact?1:0;v[i][2]=((Number)p.get("completeBlocks")).doubleValue();n[i][0]=n[i][1]=1;n[i][2]=((Number)p.get("evaluatedIssues")).longValue();}details.put("sourceReceipts",rows);details.put("intervalScope","PER_COMPONENT_PROTOCOL_AND_LOSS_NO_POOLED_INTERVAL");List<String> losses=new ArrayList<>();for(Map<String,Object> receipt:rows)losses.add(String.valueOf(receipt.get("loss")));details.put("lossByRow",losses);details.put("meaning","Checks the actual controlled ablation assumptions; does not identify natural causality");return tensor(kind,c,revision,labels,Arrays.asList("RESEARCH_ROLE_PROVED","EXACT_MEASURED_CHILD","COMPLETE_CALENDAR_BLOCKS"),v,n,details);}
   int columns=0;for(Map<String,Object> p:rows)columns=Math.max(columns,Math.min(16,((List<?>)p.get("blocks")).size()));double[][] v=new double[rows.size()][columns];long[][] n=new long[rows.size()][columns];List<String> cols=new ArrayList<>();for(int k=0;k<columns;k++)cols.add("REGISTERED_BLOCK_SLOT:"+k);for(int i=0;i<rows.size();i++){List<?> blocks=(List<?>)rows.get(i).get("blocks");for(int k=0;k<Math.min(columns,blocks.size());k++){Map<?,?> block=(Map<?,?>)blocks.get(k);if(Boolean.TRUE.equals(block.get("included"))&&block.get("meanGain") instanceof Number){v[i][k]=((Number)block.get("meanGain")).doubleValue();n[i][k]=((Number)block.get("presentIssues")).longValue();}}}details.put("sourceReceipts",rows);details.put("intervalScope","PER_COMPONENT_PROTOCOL_AND_LOSS_NO_POOLED_INTERVAL");List<String> losses=new ArrayList<>();for(Map<String,Object> receipt:rows)losses.add(String.valueOf(receipt.get("loss")));details.put("lossByRow",losses);details.put("scope","Negative complete-block source component evidence; per-row block boundaries remain in original receipts");return tensor(kind,c,revision,labels,cols,v,n,details);
  }
  if(kind.equals("EVOLUTION_CREDIT"))return MatrixCreditR24.tensor(db,c,revision);
  if(kind.equals("RESOURCE_EFFICIENCY")){
   return runtime==null?null:efficiencyR24(c,revision,runtime.pool.researchCosts());
  }
  if(kind.equals("TEMPORAL_PRECEDENCE"))return MatrixTemporalR24.tensor(db,c.data.datasetHash,revision);
  return null;
 }
}
