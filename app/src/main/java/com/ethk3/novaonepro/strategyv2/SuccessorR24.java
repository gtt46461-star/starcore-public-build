package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Map;

/** One independent new registration may follow one sealed segment. Never
 * unseal, refill a past date, reuse a holdout block or recycle its alpha. */
final class SuccessorR24 {
    static final String TABLE="r29_successor_r24";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(id TEXT PRIMARY KEY,parent TEXT NOT NULL,base TEXT NOT NULL,"+
                "parent_index INTEGER NOT NULL,parent_status TEXT NOT NULL,seal_hash TEXT NOT NULL,sealed_at INTEGER NOT NULL,"+
                "task_key TEXT NOT NULL,global_index INTEGER NOT NULL,first_ordinal INTEGER NOT NULL,"+
                "registered_at INTEGER NOT NULL,link_hash TEXT NOT NULL)");
        ResearchDutyR24.protect(db,TABLE);
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS r29_successor_parent_r24 ON "+TABLE+"(parent)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r29_single_child_r24 BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE parent=NEW.parent) "+
                "BEGIN SELECT RAISE(ABORT,'R24_DUPLICATE_PARENT'); END");
    }
    final String id,status,spec,abi,base;
    final double temperature;
    final long at,index;
    private SuccessorR24(Cursor c){
        id=c.getString(0);status=c.getString(1);at=c.getLong(2);spec=c.getString(3);
        temperature=c.getDouble(4);abi=c.getString(5);base=c.getString(6);index=c.getLong(7);
    }
    static SuccessorR24 byId(SQLiteDatabase db,String id){
        try(Cursor c=db.rawQuery("SELECT policy_hash,status,updated_at,spec_json,temperature,semantic_abi,"+
                "base_policy,global_index FROM r27_live_shadow WHERE policy_hash=?",new String[]{id})){
            return c.moveToFirst()?new SuccessorR24(c):null;
        }
    }
    static SuccessorR24 previous(SQLiteDatabase db,String base,long before){
        try(Cursor c=db.rawQuery("SELECT s.policy_hash,s.status,s.updated_at,s.spec_json,s.temperature,"+
                "s.semantic_abi,s.base_policy,s.global_index FROM r27_live_shadow s LEFT JOIN r27_eprocess e "+
                "ON e.policy_hash=s.policy_hash WHERE (s.policy_hash=? OR (s.base_policy=? AND s.global_index>0 "+
                "AND coalesce(e.state,'')<>'CONTROL_NOT_ELIGIBLE')) AND s.global_index<? "+
                "ORDER BY s.global_index DESC,s.policy_hash LIMIT 1",
                new String[]{base,base,String.valueOf(before)})){
            return c.moveToFirst()?new SuccessorR24(c):null;
        }
    }
    boolean same(FrozenConfirmationR30.Task t,String expectedAbi){
        return spec.equals(t.champion.spec().fullJson())&&Double.compare(t.champion.temperature,temperature)==0&&
                expectedAbi.equals(abi)&&t.champion.policyHash.equals(base);
    }
    static String child(FrozenConfirmationR30.Task task){
        return StatsR27.sha256("R30_REPAIR_NEW_FUTURE_SEGMENT|"+task.champion.policyHash+"|"+task.key);
    }
    /** R30 seal has no new-style proof. Verify its own archive exhaustion
     * record and the unchanged blocked prefix before accepting it once. */
    String legacy(SQLiteDatabase db,ClosedSegmentR24 s){
        long missing=s.first+s.n;
        try(Cursor c=db.rawQuery("SELECT 1 FROM r29_qual_cursor c WHERE c.experiment_id=? AND c.blocked_reason=? "+
                "AND c.blocked_ordinal=? AND c.consumed_total=? AND c.updated_at<=? AND NOT EXISTS "+
                "(SELECT 1 FROM r27_live_frozen f WHERE f.policy_hash=c.experiment_id AND f.target_ordinal=c.blocked_ordinal)",
                new String[]{id,status,String.valueOf(missing),String.valueOf(s.n),String.valueOf(at)})){
            if(!c.moveToFirst())return null;
        }
        Map<String,Object> m=QualificationGapRepairR30R1.read(db,id+"|"+missing);
        if(!"R30_REPAIR_GAP_1".equals(m.get("version"))||!id.equals(m.get("experiment"))
                ||!"SEALED_NO_AVAILABLE_IMMUTABLE_ORIGINAL".equals(m.get("status"))
                ||!Boolean.FALSE.equals(m.get("originalConflict"))||m.get("candidateOriginalRow")!=null
                ||!ResearchDutyR24.hex((String)m.get("archiveSchemaHash"))||number(m,"archiveUpper")<0
                ||number(m,"archiveCursor")<0||number(m,"archiveCursor")>number(m,"archiveUpper")
                ||number(m,"missingOrdinal")!=missing||number(m,"originalGlobalIndex")!=index
                ||number(m,"originalPrefixLast")!=s.through||number(m,"originalPrefixPeriods")!=s.n
                ||number(m,"dispositionAt")<s.registered||number(m,"dispositionAt")>at)return null;
        return FreezeReturnR24.hash("R24_PREVIOUS_ARCHIVE_1",s.digest,m,at);
    }
    private static long number(Map<String,Object> m,String name){
        return QualificationGapRepairR30R1.num(m.get(name),Long.MIN_VALUE);
    }
    String proof(SQLiteDatabase db,FrozenConfirmationR30.Task t){
        if(!LateSegmentR24.closed(status)||at>=t.frozenAt||index<=0)return null;
        ClosedSegmentR24 s=ClosedSegmentR24.read(db,id);
        if(s==null||s.globalIndex!=index||s.registered>=at)return null;
        try(Cursor c=db.rawQuery("SELECT f.block_id FROM "+RegistrationProofR24.TABLE+" r LEFT JOIN r30_frozen_confirm f "+
                "ON r.task_key=f.task_key AND r.experiment_id=f.registration_experiment_id WHERE r.experiment_id=?",
                new String[]{id})){
            if(c.moveToFirst()&&(c.isNull(0)||t.block<=c.getLong(0)))return null;
        }
        if(LateSegmentR24.SEALED.equals(status))return LateSegmentR24.verified(db,s,base,at);
        if(PairedClosureR24.END.equals(status))return PairedClosureR24.verified(db,s,base,at);
        return legacy(db,s);
    }
    static SuccessorR24 verify(SQLiteDatabase db,FrozenConfirmationR30.Task t,String abi,String experiment,long global,
                                long first,long registered,boolean create){
        if(!child(t).equals(experiment)||global<2||t.frozenAt>=registered)return null;
        SuccessorR24 p=previous(db,t.champion.policyHash,global);
        if(p==null||!p.same(t,abi))return null;
        String seal=p.proof(db,t);
        if(seal==null)return null;
        try(Cursor c=db.rawQuery("SELECT c.blocked_ordinal,f.completed_at,f.created_at,f.result_json FROM r29_qual_cursor c "+
                "JOIN r30_frozen_confirm f ON f.task_key=? WHERE c.experiment_id=?",new String[]{t.key,p.id})){
            if(!c.moveToFirst()||first<=c.getLong(0)||c.getLong(1)<t.frozenAt||c.getLong(1)>registered||
                    c.getLong(2)<t.frozenAt||c.getLong(2)>c.getLong(1))return null;
            var v=MetricEvaluatorR29.map(JsonR27.parse(c.getString(3)));
            if(!t.key.equals(v.get("taskKey"))||!t.datasetHash.equals(v.get("datasetHash"))
                    ||!Boolean.TRUE.equals(v.get("confirmationOutsideEvolution"))||number(v,"frozenAt")!=t.frozenAt
                    ||number(v,"holdoutBlock")!=t.block||!"COMPLETED".equals(v.get("status"))
                    ||!Boolean.TRUE.equals(v.get("verified")))return null;
        }
        String digest=FreezeReturnR24.hash("R24_REGISTERED_SUCCESSOR_1",experiment,p.id,p.base,p.index,p.status,
                seal,p.at,t.key,global,first,registered,t.json(),abi);
        if(create)db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{experiment,p.id,
                p.base,p.index,p.status,seal,p.at,t.key,global,first,registered,digest});
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE id=? AND parent=? AND base=? AND parent_index=? "+
                "AND parent_status=? AND seal_hash=? AND sealed_at=? AND task_key=? AND global_index=? "+
                "AND first_ordinal=? AND registered_at=? AND link_hash=?",
                new String[]{experiment,p.id,p.base,String.valueOf(p.index),p.status,seal,String.valueOf(p.at),t.key,
                        String.valueOf(global),String.valueOf(first),String.valueOf(registered),digest})){
            return c.moveToFirst()?p:null;
        }
    }
}
