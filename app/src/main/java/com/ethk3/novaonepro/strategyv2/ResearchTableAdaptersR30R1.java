package com.ethk3.novaonepro.strategyv2;
import java.util.*;
/** Stable indexed logical research views. Full machine inputs remain in original tables and snapshot.db. */
public final class ResearchTableAdaptersR30R1 {
 private ResearchTableAdaptersR30R1(){}private static final Map<String,String> SQL=new LinkedHashMap<>();
 static {
  SQL.put("T01","SELECT run_id,dataset_hash,policy_hash,role,source_commit,source_revision,from_ordinal,through_ordinal,contract_hash,status,summary_json,recorded_at FROM r30r1_analysis_run ORDER BY recorded_at DESC,run_id");
  SQL.put("T02","SELECT atom_id,dataset_hash,n_select,missing_rate,state,definition,computed_at FROM r31_atom_score_visible ORDER BY atom_id,dataset_hash,computed_at,definition");
  SQL.put("T03","SELECT policy_hash,target_issue,target_ordinal,position,probabilities,frozen_at,deadline_at,hit,settled_at,n1,n2,n3,act,status AS freeze_status,'FUTURE_READ_ONLY' AS role FROM r27_live_frozen ORDER BY target_ordinal DESC,policy_hash");
  SQL.put("T04","SELECT run_id,measure_key,kind,parent_hash,from_ordinal,to_ordinal,payload_json FROM r30r1_research_measure WHERE kind IN ('FAILURE_PRESCRIPTION','FAILURE_MEMORY','STRUCTURE_FORECAST_ERROR') ORDER BY run_id,measure_key");
  SQL.put("T05","SELECT run_id,measure_key,parent_hash,from_ordinal,to_ordinal,evaluated_calendar_issues,mean_gain,lower95,upper95,payload_json FROM r30r1_research_measure WHERE kind='ATOM_PAIRED_GAIN' ORDER BY run_id,measure_key");
  SQL.put("T06","SELECT run_id,measure_key,parent_hash,payload_json FROM r30r1_research_measure WHERE kind='MOLECULE_SYNERGY' ORDER BY run_id,measure_key");
  SQL.put("T07","SELECT dataset_hash,probe_set_hash,signature,kept_policy,dropped_policy,stage,recorded_at FROM r30_behavior_dup ORDER BY recorded_at DESC,kept_policy,dropped_policy,dataset_hash,probe_set_hash,signature,stage");
  SQL.put("T08","SELECT generation,expert,proposal_json,policy_hash,recorded_at FROM r27_expert_proposal ORDER BY generation DESC,expert,policy_hash,proposal_json");
  // R31-B08-C05: R10 writes OPERATOR_GAIN_COST (ResearchMeasureKindR31); pre-R31 names are listed only as HISTORICAL rows.
  SQL.put("T09","SELECT r.run_id,r.role,r.policy_hash,m.measure_key,m.kind,CASE m.kind WHEN 'RESEARCH_BUDGET' THEN 'UNKNOWN_BUDGET_UNIT' "+unitCases(ResearchMeasureKindR31.OPERATOR_GAIN_COST,ResearchMeasureKindR31.PARENT_CHILD_PAIRED)+" ELSE 'HISTORICAL_UNIT_UNVERIFIED' END AS unit,CASE WHEN m.kind IN ("+ResearchMeasureKindR31.sqlList(ResearchMeasureKindR31.OPERATOR_GAIN_COST,ResearchMeasureKindR31.PARENT_CHILD_PAIRED,ResearchMeasureKindR31.RESEARCH_BUDGET)+") THEN 'CURRENT' ELSE 'HISTORICAL' END AS tier,m.mean_gain,m.payload_json FROM r30r1_analysis_run r JOIN r30r1_research_measure m ON m.run_id=r.run_id WHERE m.kind IN ("+ResearchMeasureKindR31.sqlList(ResearchMeasureKindR31.OPERATOR_GAIN_COST,ResearchMeasureKindR31.PARENT_CHILD_PAIRED,ResearchMeasureKindR31.RESEARCH_BUDGET)+",'OPERATOR_COST','PARENT_CHILD_GAIN') ORDER BY r.recorded_at DESC,m.measure_key,r.run_id");
  SQL.put("T10","SELECT run_id,measure_key,parent_hash,payload_json FROM r30r1_research_measure WHERE kind='FUSION_COMPLEMENTARITY' ORDER BY run_id,measure_key");
  SQL.put("T11","SELECT target_ordinal,position,model_hash,history_hash,probabilities,probability_hash,trained_through_ordinal,model_available_at,feature_through_ordinal,feature_available_at,prepared_at,frozen_at,deadline_at FROM r30_model_surface ORDER BY target_ordinal DESC,position,model_hash,history_hash");
  SQL.put("T12","SELECT key AS policy_hash,payload_json,updated_at FROM r27_chart_cache WHERE panel_id='calibration-r30' ORDER BY key");
  SQL.put("T13","SELECT task_key,policy_hash,dataset_hash,block_id,state,verified,registration_state,registration_experiment_id,packet_json,result_json,'FORMAL_READ_ONLY' AS role FROM r30_frozen_confirm ORDER BY created_at DESC,task_key");
  SQL.put("T14","SELECT p.*,t.lane,t.status,t.blocked_reason FROM r30r1_task_progress p LEFT JOIN r26_task t ON t.task_id=p.task_id ORDER BY p.task_id");
  SQL.put("T15","SELECT p.proposal_id,p.run_id,p.parent_hash,p.kind,p.payload_json,p.state,p.reason,c.child_policy_hash,c.source_generation,c.consumer_version,c.receipt_hash,c.consumed_at FROM r30r1_proposal p LEFT JOIN r30r1_consume c ON c.proposal_id=p.proposal_id ORDER BY p.created_at DESC,p.proposal_id");
  SQL.put("T16","SELECT issue,decision_key,entry_point,original_allow,original_reason,certificate_active,items_json,source_json,recorded_at,'FORMAL_READ_ONLY' AS role FROM r30_decision_explain ORDER BY recorded_at DESC,issue,decision_key,entry_point");
}
 private static String unitCases(ResearchMeasureKindR31... kinds){StringBuilder b=new StringBuilder();for(ResearchMeasureKindR31 k:kinds)b.append("WHEN '").append(k.name()).append("' THEN '").append(k.unit).append("' ");return b.toString();}
 public static String query(String id){return SQL.get(id);}
 public static final int MAX_PAGE_R31=200;
 /** Columns a reader may bind per view; everything else is fixed by the view's own SQL. */
 private static final Map<String,List<String>> FILTERS_R31=new LinkedHashMap<>();
 static{FILTERS_R31.put("T01",Arrays.asList("dataset_hash","role"));FILTERS_R31.put("T02",Collections.singletonList("dataset_hash"));FILTERS_R31.put("T07",Collections.singletonList("dataset_hash"));FILTERS_R31.put("T09",Collections.singletonList("role"));FILTERS_R31.put("T13",Collections.singletonList("dataset_hash"));}
 public static final class Page{public final String sql;public final String[] args;Page(String sql,String[] args){this.sql=sql;this.args=args;}}
 /** R31-B08-C05: one bound, bounded page of a logical view: declared filter columns only, LIMIT/OFFSET as parameters. */
 public static Page page(String id,Map<String,String> filters,long offset,int pageSize){
  String base=SQL.get(id);if(base==null)throw new IllegalArgumentException("R31_RESEARCH_TABLE_UNKNOWN:"+id);
  if(pageSize<1||pageSize>MAX_PAGE_R31||offset<0)throw new IllegalArgumentException("R31_RESEARCH_TABLE_PAGE");
  List<String> allowed=FILTERS_R31.getOrDefault(id,Collections.<String>emptyList());StringBuilder where=new StringBuilder();List<String> args=new ArrayList<>();
  if(filters!=null)for(Map.Entry<String,String> f:new TreeMap<>(filters).entrySet()){if(!allowed.contains(f.getKey())||f.getValue()==null)throw new IllegalArgumentException("R31_RESEARCH_TABLE_FILTER:"+id+":"+f.getKey());where.append(where.length()==0?" WHERE ":" AND ").append(f.getKey()).append("=?");args.add(f.getValue());}
  args.add(Integer.toString(pageSize));args.add(Long.toString(offset));
  return new Page("SELECT * FROM ("+base+")"+where+" LIMIT ? OFFSET ?",args.toArray(new String[0]));
 }
 /** Shared actual reader for report export and the paged research-table screen. */
 public static Map<String,Object> readPageR31(android.database.sqlite.SQLiteDatabase db,String id,Map<String,String> filters,long offset,int size,android.os.CancellationSignal cancellation) {
  if(cancellation!=null)cancellation.throwIfCanceled();
  if(filters!=null)filters=Collections.unmodifiableMap(new TreeMap<>(filters));
  Page query=page(id,filters,offset,size);query.args[query.args.length-2]=Integer.toString(size+1);Map<String,Object> out=new LinkedHashMap<>();List<Object> rows=new ArrayList<>();
  out.put("id",id);out.put("offset",offset);out.put("pageSize",size);out.put("filters",filters);out.put("readStartedAt",System.currentTimeMillis());out.put("readOnly",true);
  long bytes=0;boolean more=false;boolean blockedAtStart=false;String capacityReason=null,projectionFailure=null;Long before=sourceVersionR335(db,cancellation);
  // The denominator and the bounded rows belong to one SQLite read statement.
  // The totals row survives even when OFFSET is beyond the end of the view.
  int pageLimit=query.sql.lastIndexOf(" LIMIT ? OFFSET ?");
  String base=SQL.get(id);
  String countSource=base.substring(0,base.lastIndexOf(" ORDER BY "));
  String countSql=query.sql.substring(0,pageLimit).replace("("+base+")","("+countSource+")");
  String rowSql="SELECT 1 AS page_present,"+query.sql.substring("SELECT ".length());
  // Count retained logical rows independently of the active filter. Only an original
  // run/build key can attribute a row to this APK; other views keep that field unknown.
  String evidence;
  boolean t09Origin=false;
  String evidenceScope="NO_ORIGINAL_BUILD_KEY";
  switch(id){
   case "T01": evidence="retained_row.source_commit=?";break;
   case "T04": case "T05": case "T06": case "T09": case "T10": case "T15":
    evidence=null;
    // An older database can still have readable measurement rows without the run attribution columns.
    boolean hasRun=false,hasSource=false;
    try(android.database.Cursor columns=db.rawQuery("PRAGMA table_info(r30r1_analysis_run)",null,cancellation)){
     while(columns.moveToNext()){
      String name=columns.getString(1);
      hasRun|="run_id".equals(name);hasSource|="source_commit".equals(name);
     }
    }
    if(hasRun&&hasSource){
     t09Origin="T09".equals(id);
     evidence="EXISTS(SELECT 1 FROM r30r1_analysis_run origin WHERE origin.run_id=retained_row.run_id AND origin.source_commit=?)";
    }else evidenceScope="ORIGINAL_RUN_SOURCE_COLUMNS_UNAVAILABLE";
    break;
   default:evidence=null;
  }
  int filterCount=query.args.length-2;
  List<String> args=new ArrayList<>();
  String current="NULL";
  if(evidence!=null){
   current="count(CASE WHEN "+evidence+" THEN 1 END)";
   args.add(com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26);
  }
  String retained="(SELECT count(*) AS total,"+current+" AS current_rows FROM ("+countSource+") retained_row) r";
  String filtered=filterCount==0?"":" CROSS JOIN (SELECT count(*) AS total FROM ("+countSql+")) n";
  if(filterCount>0)args.addAll(Arrays.asList(query.args).subList(0,filterCount));
  Collections.addAll(args,query.args);
  String origin=t09Origin?",(SELECT origin.source_commit FROM r30r1_analysis_run origin WHERE origin.run_id=p.run_id) AS source_commit":"";
  String together="SELECT "+(filterCount==0?"r.total":"n.total")+",p.*"+origin+",r.total AS all_retained,r.current_rows "
      +"FROM "+retained+filtered+" LEFT JOIN ("+rowSql+") p ON 1";
  String[] bindings=args.toArray(new String[0]);
  out.put("totalRetained",null);out.put("currentSourceRows",null);
  out.put("currentSourceRowsScope",evidence==null?evidenceScope:"RETAINED_LOGICAL_ROWS_WITH_EXACT_SOURCE_COMMIT");
  out.put("pageScope","ONE_READ_ONLY_SQL_STATEMENT_FOR_THIS_OFFSET_AND_FILTER");
  try(android.database.Cursor cursor=db.rawQuery(together,bindings,cancellation)) {
   while(cursor.moveToNext()) {
    if(cancellation!=null)cancellation.throwIfCanceled();
    if(rows.isEmpty()){
     out.put("totalMatchingRows",cursor.getLong(0));
     int retainedColumn=cursor.getColumnCount()-2;
     out.put("totalRetained",cursor.getLong(retainedColumn));
     out.put("currentSourceRows",cursor.isNull(retainedColumn+1)?null:Long.valueOf(cursor.getLong(retainedColumn+1)));
     out.put("totalCountObservedAt",System.currentTimeMillis());
     out.put("readSourceVersion",before);
     out.put("sourceVersionStatus","SQL_STATEMENT_SNAPSHOT");
     out.put("totalMatchingRowsScope","SAME_SQL_STATEMENT_AS_PAGE");
    }
    if(cursor.isNull(1))break;
    if(rows.size()==size){more=true;break;}
    Map<String,Object> row=new LinkedHashMap<>();
    String oversizedColumn=null;
    for(int column=2;column<cursor.getColumnCount()-2;column++) {
     String name=cursor.getColumnName(column);Object value=null;
     if(!cursor.isNull(column))switch(cursor.getType(column)) {
      case android.database.Cursor.FIELD_TYPE_INTEGER:value=cursor.getLong(column);break;
      case android.database.Cursor.FIELD_TYPE_FLOAT:value=cursor.getDouble(column);break;
      case android.database.Cursor.FIELD_TYPE_BLOB:value="BINARY_ORIGINAL_IN_SOURCE";break;
      case android.database.Cursor.FIELD_TYPE_NULL:break;
      case android.database.Cursor.FIELD_TYPE_STRING:String raw=cursor.getString(column);if(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>262144){oversizedColumn=name;break;}value=raw;break;
      default:throw new IllegalStateException("TABLE_CELL_UNKNOWN_TYPE:"+name);
     }
     if(oversizedColumn!=null)break;
     row.put(name,value);
    }
    if(oversizedColumn!=null){
     capacityReason="TABLE_CELL_BYTE_BUDGET:"+oversizedColumn;
     out.put("truncatedReason",capacityReason);
     blockedAtStart=rows.isEmpty();
     more=!blockedAtStart||cursor.moveToNext();
     break;
    }
    if("T03".equals(id)||"T11".equals(id)){
     try{TableProbabilityR35.read(id,cursor,row);}
     catch(IllegalArgumentException|ModelSurfaceProviderR30.Blocked invalid){
      if(projectionFailure==null){
       projectionFailure=invalid.getMessage();
       out.put("firstInvalidOffsetR35",Math.addExact(offset,rows.size()));
      }
      row.put("projectionError",invalid.getMessage());
      row.put("probabilityStateR35","INVALID_ORIGINAL");
     }
    }
    if("T09".equals(id) && row.get("payload_json") instanceof String) {
     try {
      row.put("metricProtocolTier",row.get("tier"));
      row.put("buildAttribution",row.get("source_commit")==null?"UNAVAILABLE":
           com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26.equals(row.get("source_commit"))?"SAME_SOURCE_COMMIT":"OTHER_SOURCE_COMMIT");
      projectMeasure(row);
     }
     catch (IllegalArgumentException invalid) {
      if(projectionFailure==null){
       projectionFailure=invalid.getMessage();out.put("firstInvalidOffsetR35",Math.addExact(offset,rows.size()));
      }
      row.put("projectionError",invalid.getMessage());
     }
    }
    int rowBytes=JsonR27.write(row).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    if(bytes+rowBytes>524288){
     capacityReason="TABLE_FIRST_ROW_BYTE_BUDGET";
     out.put("truncatedReason","TABLE_PAGE_BYTE_BUDGET");
     blockedAtStart=rows.isEmpty();
     more=!blockedAtStart||cursor.moveToNext();
     break;
    }
    bytes+=rowBytes;rows.add(row);
   }
   // Two individually legal cells can still exceed one page. An unreadable
   // first row is a capacity failure, never evidence that the source is empty.
   out.put("status",blockedAtStart?"READ_ERROR":rows.isEmpty()?"EMPTY_NO_ROWS":"READ_OK");
   if(!blockedAtStart&&rows.isEmpty()){
    long count=((Number)out.get("totalMatchingRows")).longValue();
    long retainedCount=((Number)out.get("totalRetained")).longValue();
    if(count<0||count>retainedCount||offset<count)throw new IllegalStateException("TABLE_PAGE_DENOMINATOR_MISMATCH");
    out.put("reason",retainedCount==0?"SOURCE_EMPTY":count==0?"FILTER_NO_MATCH":"PAGE_EXHAUSTED");
   }
   if(projectionFailure!=null){out.put("status","READ_ERROR");out.put("reason",projectionFailure);}
   if(blockedAtStart){
    out.put("reason",capacityReason);
    out.put("blockedOffset",offset);
   }
  }catch(android.os.OperationCanceledException cancelled){throw cancelled;}
   catch(RuntimeException error){out.put("status","READ_ERROR");out.put("reason",error.getClass().getSimpleName()+":"+String.valueOf(error.getMessage()));out.put("totalMatchingRows",null);out.put("totalMatchingRowsScope","SOURCE_UNAVAILABLE");}
  // A capacity error keeps its exact source offset. The next UI action moves
  // past that one unreadable original only when the cursor saw a following row.
  long nextOffset=Math.addExact(offset,blockedAtStart?1L:rows.size());
  out.put("paginationConsistency","LIVE_OFFSET_PAGES_REFRESH_ON_SOURCE_CHANGE; NO_CROSS_REQUEST_SNAPSHOT_CLAIM");out.put("nextOffset",nextOffset);out.put("rows",rows);out.put("shown",rows.size());out.put("hasMore",more);out.put("bytes",bytes);out.put("readFinishedAt",System.currentTimeMillis());
  out.put("filterHash",StatsR27.sha256(JsonR27.write(filters==null?Collections.emptyMap():new TreeMap<>(filters))));
  out.put("returnedRows",rows.size());out.put("pageRows",rows.size());out.put("pageOffset",offset);out.put("totalKnown",out.get("totalMatchingRows") instanceof Number);
  out.put("totalRows",out.get("totalMatchingRows"));out.put("displayIsFullDenominator",false);
  String detail=String.valueOf(out.getOrDefault("reason",out.getOrDefault("truncatedReason","")));
  out.put("sourceObservationR341",com.ethk3.novaonepro.ReportSourceStateR341.observation(id,"PAGED_SQLITE_STATEMENT",String.valueOf(out.get("status")),detail,rows.size(),out.get("totalMatchingRows") instanceof Number?((Number)out.get("totalMatchingRows")).longValue():null));
  if(cancellation!=null)cancellation.throwIfCanceled();
  out.put("receiptSha256",StatsR27.sha256(JsonR27.write(out)));
  return immutable(out);
 }
 // Freeze nested projections too. A consumer of T09 must not be able to
 // change the original cost rows after their receipt has been computed.
 private static Map<String,Object> immutable(Map<String,Object> m){
  var copy=new LinkedHashMap<String,Object>();
  for(var entry:m.entrySet())copy.put(entry.getKey(),freeze(entry.getValue()));
  return Collections.unmodifiableMap(copy);
 }
 @SuppressWarnings("unchecked")
 private static Object freeze(Object value){
  if(value instanceof Map)return immutable((Map<String,Object>)value);
  if(value instanceof List){
   var copy=new ArrayList<Object>(((List<?>)value).size());
   for(Object item:(List<?>)value)copy.add(freeze(item));
   return Collections.unmodifiableList(copy);
  }
  return value;
 }
 private static void projectMeasure(Map<String,Object> row) {
  String kind=(String)row.get("kind");
  String payload=(String)row.get("payload_json");
  if ("RESEARCH_BUDGET".equals(kind) && String.valueOf(row.get("measure_key")).startsWith("BUDGET_APPLIED_GENERATION:")) {
   row.put("objects",ResearchMeasureProjectionR31.appliedBudget((String)row.get("run_id"),(String)row.get("role"),payload));
   row.put("unit","OPERATOR_WEIGHT");
   row.put("legacyUnit",ResearchMeasureKindR31.RESEARCH_BUDGET.unit);
   row.put("scope","OPERATOR_WEIGHTS_NOT_EXECUTION_GRANTS");
   row.put("valueSource","payload_json.beforeWeights / afterWeights (mutation operator order)");
  } else if ("OPERATOR_GAIN_COST".equals(kind) || "PARENT_CHILD_PAIRED".equals(kind) || "RESEARCH_BUDGET".equals(kind)) {
   List<Object> objects=new ArrayList<>();
   for (ResearchMeasureProjectionR31.ObjectRow object:ResearchMeasureProjectionR31.projectObjects(kind,payload)) {
    if ("RESEARCH_BUDGET".equals(kind)) {
     row.put("unit",object.unit);
     row.put("legacyUnit",object.kind.unit);
    }
    objects.add(object.json());
   }
   if("RESEARCH_BUDGET".equals(kind)) {
    Map<?,?> source=(Map<?,?>)JsonR27.parse(payload);
    if(!"R16".equals(row.get("measure_key")))throw new IllegalArgumentException("R16_KEY_MISMATCH");
    Map<?,?> frame=(Map<?,?>)source.get("frame");
    row.put("unit",ResearchMeasureProjectionR31.unitFor(ResearchMeasureKindR31.RESEARCH_BUDGET,frame));
    row.put("legacyUnit",ResearchMeasureKindR31.RESEARCH_BUDGET.unit);
    row.put("budgetEvidence",TaskCostUnitsR24.fromFrame(frame));
   }
   row.put("objects",objects);
   row.put("valueSource","payload_json.frame.points; top-level NULL is not zero");
  }
 }
 private static Long sourceVersionR335(android.database.sqlite.SQLiteDatabase db,android.os.CancellationSignal cancellation){try(android.database.Cursor q=db.rawQuery("PRAGMA data_version",null,cancellation)){/* API21/22 SQLite predates this pragma: an empty cursor means unsupported, never version zero. */return q.moveToFirst()&&!q.isNull(0)?q.getLong(0):null;}}
 static boolean versionChangedR335(Long before,Long after){return before!=null&&after!=null&&!before.equals(after);}
 static String versionStatusR335(Long before,Long after){return before==null||after==null?"UNAVAILABLE_PLATFORM_PRAGMA_NO_SNAPSHOT_CLAIM":versionChangedR335(before,after)?"CHANGED_RETRY_REQUIRED":"OBSERVED_UNCHANGED_WITHIN_REQUEST_ONLY";}
 public static Set<String> ids(){return Collections.unmodifiableSet(SQL.keySet());}
 public static List<Map<String,Object>> contracts(){List<Map<String,Object>> out=new ArrayList<>();for(Map.Entry<String,String> e:SQL.entrySet()){Map<String,Object> m=new LinkedHashMap<>();m.put("id",e.getKey());m.put("sourceSql",e.getValue());m.put("owner","ORIGINAL_SOURCE_OWNER_AND_SchemaR27");m.put("filters",FILTERS_R31.getOrDefault(e.getKey(),Collections.<String>emptyList()));m.put("maxPage",(long)MAX_PAGE_R31);m.put("newPhysicalTable",false);m.put("displayIsFullDenominator",false);m.put("fullSource","verified snapshot.db; construction/r30-repair/RESEARCH_TABLE_CONTRACTS.json");out.add(m);}return Collections.unmodifiableList(out);}
}
