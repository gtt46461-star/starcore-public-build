package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.IOException;
import java.util.*;
import org.json.*;

/** One shared persisted matrix document for report and dashboard; live grades never consume replay outcomes. */
public final class MatrixStoreSU2 {
    private MatrixStoreSU2() {}
    static void ensureMetadata(SQLiteDatabase db){if(!db.inTransaction())throw new IllegalStateException("SU2_MATRIX_SCHEMA_WRITER");for(String[] column:new String[][]{{"input_through_ordinal","INTEGER"},{"available_at","INTEGER"},{"consumed_actions","INTEGER"},{"last_consumed_at","INTEGER"}})SchemaR27.column(db,"su2_matrix_snapshot",column[0],column[1]);}
    private static final java.util.concurrent.atomic.AtomicLong availabilityFailures=new java.util.concurrent.atomic.AtomicLong();private static volatile String lastAvailabilityFailure;
    public static void markAvailable(DbStore store,String key,long through,long observedAfterCommit){try{store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU2_MATRIX_AVAILABLE",db->{db.execSQL("UPDATE su2_matrix_snapshot SET available_at=? WHERE genome_key=? AND checkpoint_sequence=? AND available_at IS NULL",new Object[]{observedAfterCommit,key,through});return 0;});}catch(RuntimeException failure){availabilityFailures.incrementAndGet();lastAvailabilityFailure=failure.getClass().getSimpleName();}}
    public static void save(SQLiteDatabase db,String key,long through,MatrixSnapshotSU2.Data data,long now){
        if(!db.inTransaction())throw new IllegalStateException("SU2_MATRIX_WRITER");
        db.execSQL("INSERT OR IGNORE INTO su2_matrix_snapshot(genome_key,checkpoint_sequence,snapshot_json,factors_blob,reason_state,graded_through,updated_at,input_through_ordinal,available_at,consumed_actions) VALUES(?,?,?,?,?,?,?,?,NULL,0)",new Object[]{key,through,data.json,data.factors,data.stream,through,now,through});
        CapabilityMeterR24.teacher(db,CapabilityMeterR24.changed(db));
        db.execSQL("DELETE FROM su2_matrix_snapshot WHERE checkpoint_sequence<(SELECT min(checkpoint_sequence) FROM (SELECT checkpoint_sequence FROM su2_matrix_snapshot ORDER BY checkpoint_sequence DESC LIMIT 8))");
    }
    static void prepareR31(ModelPublicationR31.Plan p,String key,long through,MatrixSnapshotSU2.Data data){
        String json=new String(p.payload(data.json.getBytes(java.nio.charset.StandardCharsets.UTF_8)),java.nio.charset.StandardCharsets.US_ASCII);
        p.put("MATRIX",key+":"+through,key,through,json,p.payload(data.factors),p.payload(data.stream),"{}",through,p.now,through,null,0L,null);
    }
    static void projectPreparedR31(SQLiteDatabase db,ModelPublicationR31.Plan p){
        if(p.count("MATRIX")<=0)return;
        db.execSQL("INSERT OR IGNORE INTO su2_matrix_snapshot(genome_key,checkpoint_sequence,snapshot_json,factors_blob,reason_state,stats_json,graded_through,updated_at,input_through_ordinal,available_at,consumed_actions,last_consumed_at) "+ModelPublicationR31.select(p,"MATRIX","c0,c1,c2,c3,c4,c5,c6,c7,c8,c9,c10,c11"));
        CapabilityMeterR24.teacher(db,CapabilityMeterR24.changed(db));
    }
    static void pruneR31(DbStore store,RuntimeCoordinatorR26.Claim claim){
        List<Row> old=new ArrayList<>();String guard="checkpoint_sequence<(SELECT min(checkpoint_sequence) FROM (SELECT checkpoint_sequence FROM su2_matrix_snapshot ORDER BY checkpoint_sequence DESC LIMIT 8))";
        try(Cursor c=store.readable().rawQuery("SELECT genome_key,checkpoint_sequence FROM su2_matrix_snapshot WHERE "+guard+" ORDER BY checkpoint_sequence,genome_key LIMIT 8",null)){while(c.moveToNext()){Row r=new Row();r.key=c.getString(0);r.checkpoint=c.getLong(1);old.add(r);}}
        if(old.isEmpty())return;store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R31_MATRIX_RETENTION_SLICE",db->{RuntimeCoordinatorR26.requireFence(db,claim);for(Row r:old)db.execSQL("DELETE FROM su2_matrix_snapshot WHERE genome_key=? AND checkpoint_sequence=? AND "+guard,new Object[]{r.key,r.checkpoint});RuntimeCoordinatorR26.requireFence(db,claim);return 0;});
    }
    static final class Row {String key,json,stats;byte[] factors,state;long checkpoint,graded,end;}
    public static String maintain(DbStore store,String target){
        try(MemoryBudgetR31.Lease workspace=ModelPublicationR31.workspaceR31("matrix-maintain",16L<<20)){
            SQLiteDatabase db=store.readable();if(!StrategySchemaSU2.ready(db))return"SU2_MATRIX_SCHEMA_PENDING";
            EventFrameSU1 frame=EventFrameBuilderSU1.capture(store,target);int[][] history=frame.history();
            long first=TargetIssueResolver.sequenceOrdinalSU1(String.valueOf(frame.issue(0))),last=first+history.length-1;
            List<Row> rows=new ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT genome_key,checkpoint_sequence,snapshot_json,factors_blob,reason_state,stats_json,graded_through FROM su2_matrix_snapshot WHERE available_at IS NOT NULL ORDER BY checkpoint_sequence DESC LIMIT 8",null)){
                while(c.moveToNext()){Row r=new Row();r.key=c.getString(0);r.checkpoint=c.getLong(1);r.json=ModelPublicationR31.resolveText(db,c.getString(2));r.factors=ModelPublicationR31.resolve(db,c.getBlob(3));r.state=ModelPublicationR31.resolve(db,c.getBlob(4));r.stats=c.getString(5);r.graded=c.getLong(6);r.end=last;rows.add(r);}
            }
            boolean waitingForSettlement=false;
            for(Row r:rows){
                if(r.graded>=r.end)continue;
                // Reopen the checkpoint that was already visible when this genome froze the action.
                // A later publication must never redirect an old decision to its own factors.
                // rawQuery binds the checkpoint as text; MAX returns an integer without column affinity.
                String selected=" FROM su2_live_decision d WHERE d.genome_key=? AND d.sequence_ordinal>? "
                        +"AND d.sequence_ordinal<=? AND d.act=1 AND d.frozen_at<d.target_open_time AND CAST(? AS INTEGER)="
                        +"(SELECT max(s.checkpoint_sequence) FROM su2_matrix_snapshot s WHERE s.genome_key=d.genome_key "
                        +"AND s.checkpoint_sequence<d.sequence_ordinal AND s.available_at<=d.frozen_at)";
                long from=Math.max(r.graded,first-1);
                long end=Math.min(r.end,Math.addExact(from,64L));
                String[] bounds={r.key,Long.toString(from),Long.toString(end),Long.toString(r.checkpoint)};
                try(Cursor pending=db.rawQuery("SELECT min(d.sequence_ordinal)"+selected
                        +" AND (d.hit IS NULL OR d.settled_at IS NULL OR d.settled_at<d.target_open_time)",bounds)){
                    if(pending.moveToFirst()&&!pending.isNull(0)){
                        waitingForSettlement=true;
                        end=pending.getLong(0)-1;
                    }
                }
                if(end<=r.graded)continue;
                bounds[2]=Long.toString(end);
                SortedMap<Long,int[]> decisions=new TreeMap<>();
                try(Cursor c=db.rawQuery("SELECT d.sequence_ordinal,d.position,d.number_mask,d.hit"+selected
                        +" AND d.hit IN (0,1) AND d.settled_at>=d.target_open_time ORDER BY d.sequence_ordinal LIMIT 64",bounds)){
                    while(c.moveToNext())decisions.put(c.getLong(0),new int[]{c.getInt(1),c.getInt(2),c.getInt(3)});
                }
                if(decisions.size()==64)end=decisions.lastKey();
                Map<String,long[]> stats=readStats(r.stats);List<MatrixSnapshotSU2.Factor> factors=MatrixSnapshotSU2.decode(r.factors);AtomStreamSU2 stream=new AtomStreamSU2();
                long missing=Math.max(0,first-r.graded-1);
                if(missing==0)stream.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(r.state)));
                int begin=missing>0?0:(int)Math.max(0,r.graded+1-first);
                int supportedR24=0;
                for(int i=begin;i<history.length&&first+i<=end;i++){
                    int[] decision=decisions.get(first+i);
                    boolean supported=false;
                    if(decision!=null)for(Map.Entry<String,Double> support:MatrixSnapshotSU2.support(factors,stream,decision[0],decision[1]).entrySet()){
                        if(support.getValue()!=0D)supported=true;
                        long[] count=stats.computeIfAbsent(support.getKey(),k->new long[4]);int sign=support.getValue()>0?0:2;count[sign]++;count[sign+1]+=decision[2];
                    }
                    if(supported)supportedR24++;
                    stream.update(history[i]);
                }
                if(missing>0){long[] loss=stats.computeIfAbsent("__MISSING_SOURCE",k->new long[4]);loss[0]+=missing;}
                final int creditedR24=supportedR24;
                final long done=end;final String encoded=statsJson(stats);final Row row=r;final byte[] state=MatrixSnapshotSU2.streamBytes(stream);
                int advanced=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU2_MATRIX_GRADES",w->{if(EventFrameBuilderSU1.generation(w)!=frame.sourceGeneration)throw new IllegalStateException("SU2_MATRIX_SOURCE_CHANGED");w.execSQL("UPDATE su2_matrix_snapshot SET stats_json=?,reason_state=?,graded_through=?,updated_at=?,consumed_actions=coalesce(consumed_actions,0)+?,last_consumed_at=coalesce(?,last_consumed_at) WHERE genome_key=? AND checkpoint_sequence=? AND graded_through=?",new Object[]{encoded,state,done,System.currentTimeMillis(),decisions.size(),decisions.isEmpty()?null:System.currentTimeMillis(),row.key,row.checkpoint,row.graded});
                    int affected=(int)CapabilityMeterR24.changed(w);
                    if(affected==1)CapabilityMeterR24.graded(w,creditedR24,decisions.size()-creditedR24);
                    return affected;});
                if(advanced!=1)return "SU2_MATRIX_CURSOR_CHANGED";
                return"SU2_MATRIX_GRADED:"+decisions.size(); // bounded slice: at most 64 frozen actions, one snapshot
            }
            return waitingForSettlement?"SU2_MATRIX_WAITING_SETTLEMENT":"SU2_MATRIX_UP_TO_DATE";
        }catch(IOException|RuntimeException|JSONException failure){return"SU2_MATRIX_FAILED:"+failure.getClass().getSimpleName();}
    }
    static Map<String,long[]> readStats(String text)throws JSONException{Map<String,long[]> out=new TreeMap<>();JSONObject j=new JSONObject(text);Iterator<String> it=j.keys();while(it.hasNext()){String key=it.next();JSONArray a=j.getJSONArray(key);out.put(key,new long[]{a.getLong(0),a.getLong(1),a.getLong(2),a.getLong(3)});}return out;}
    static String statsJson(Map<String,long[]> rows)throws JSONException{JSONObject j=new JSONObject();for(Map.Entry<String,long[]> e:rows.entrySet()){JSONArray a=new JSONArray();for(long n:e.getValue())a.put(n);j.put(e.getKey(),a);}return j.toString();}
    public static String report(SQLiteDatabase db){
        try(MemoryBudgetR31.Lease workspace=ModelPublicationR31.workspaceR31("matrix-report",8L<<20)){
            JSONArray snapshots=new JSONArray();
            try(Cursor c=db.rawQuery("SELECT snapshot_json,stats_json,graded_through,input_through_ordinal,available_at,consumed_actions,last_consumed_at FROM su2_matrix_snapshot ORDER BY checkpoint_sequence DESC LIMIT 8",null)){
                while(c.moveToNext()){
                    JSONObject row=new JSONObject(ModelPublicationR31.resolveText(db,c.getString(0))),grades=new JSONObject();Map<String,long[]> stats=readStats(c.getString(1));
                    for(Map.Entry<String,long[]> e:stats.entrySet()){
                        long[] n=e.getValue();if(e.getKey().startsWith("__")){row.put("missing_source_periods",n[0]);continue;}
                        JSONObject g=new JSONObject();g.put("supported",n[0]);g.put("hit_when_supported",n[0]>0?n[1]/(double)n[0]:JSONObject.NULL);g.put("other",n[2]);g.put("hit_otherwise",n[2]>0?n[3]/(double)n[2]:JSONObject.NULL);
                        g.put("wilson_supported",MatrixSnapshotSU2.wilson(n[1],n[0]));g.put("grade",stats.containsKey("__MISSING_SOURCE")?"C_EXPLAIN_ONLY":MatrixSnapshotSU2.grade(n[0],n[1],n[2],n[3]));grades.put(e.getKey(),g);
                    }
                    row.put("inputThroughOrdinal",c.isNull(3)?JSONObject.NULL:c.getLong(3));row.put("availableAt",c.isNull(4)?JSONObject.NULL:c.getLong(4));row.put("consumedActions",c.isNull(5)?JSONObject.NULL:c.getLong(5));row.put("lastConsumedAt",c.isNull(6)?JSONObject.NULL:c.getLong(6));row.put("availabilityObservationFailuresProcess",availabilityFailures.get());row.put("lastAvailabilityFailureType",lastAvailabilityFailure==null?JSONObject.NULL:lastAvailabilityFailure);
                    row.put("reason_grades",grades);row.put("forward_through",c.getLong(2));snapshots.put(row);
                }
            }
            return new JSONObject().put("schema","SU2_MATRICES_V1").put("snapshots",snapshots).toString()+"\n";
        }catch(IOException|RuntimeException|JSONException failure){return"{\"schema\":\"SU2_MATRICES_V1\",\"status\":\"PENDING\",\"snapshots\":[]}\n";}
    }
    public static String render(SQLiteDatabase db){
        StringBuilder out=new StringBuilder("\n因子、原因与教师矩阵\n");
        try{
            JSONArray a=new JSONObject(report(db)).getJSONArray("snapshots");if(a.length()==0)return out.append("委员会完成训练后保存快照；原因等级等待后续真实冻结样本。\n").toString();
            JSONObject s=a.getJSONObject(0);out.append("冻结序号 ").append(s.getLong("checkpoint_sequence")).append("；前推已核对至 ").append(s.getLong("forward_through")).append('\n');
            JSONArray factors=s.getJSONArray("factor_matrix");for(int i=0;i<Math.min(12,factors.length());i++){JSONObject f=factors.getJSONObject(i);out.append(f.getString("factor")).append(" · 权重 ").append(f.getJSONArray("by_position")).append('\n');}
            JSONObject grades=s.getJSONObject("reason_grades");Iterator<String> it=grades.keys();if(!it.hasNext())out.append("原因分级：待积累真实冻结出手。\n");while(it.hasNext()){String family=it.next();JSONObject g=grades.getJSONObject(family);String grade=g.getString("grade");String label=grade.equals("A_VALID")?"前推支持":grade.equals("B_USEFUL")?"有帮助，继续验证":grade.equals("E_FALSE")?"负向关联":"仅作解释";out.append(family).append(" · ").append(label).append(" · 支持/对照样本 ").append(g.getLong("supported")).append('/').append(g.getLong("other")).append('\n');}
            JSONArray teachers=s.getJSONArray("teacher_matrix");for(int i=0;i<teachers.length();i++){JSONObject t=teachers.getJSONObject(i);out.append("教师 ").append(i+1).append(" · ").append(t.getString("formula")).append('\n');JSONObject states=t.getJSONObject("gain_by_state");Iterator<String> names=states.keys();while(names.hasNext()){String name=names.next();JSONObject gain=states.getJSONObject(name);out.append(name).append("：高状态增益 ").append(gain.opt("high_mnat")).append(" / 低状态增益 ").append(gain.opt("low_mnat")).append("；样本 ").append(gain.getLong("high_n")).append('/').append(gain.getLong("low_n")).append('\n');}}
            JSONObject explanation=s.getJSONObject("atomic_explanation");if(explanation.has("r2"))out.append("整体原子解释拟合度 R²：").append(explanation.get("r2")).append("；原子与权重 ").append(explanation.getJSONArray("atoms")).append('\n');
        }catch(JSONException failure){out.append("快照暂不可读。\n");}
        return out.length()>16000?out.substring(0,16000)+"\n完整矩阵见检测报告。\n":out.toString();
    }
}
