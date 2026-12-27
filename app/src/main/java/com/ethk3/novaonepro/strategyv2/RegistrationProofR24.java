package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.LinkedHashMap;
import java.util.Map;

/** One paid experiment has one immutable originating task. Idempotent replay
 * verifies the original, without demanding that a later live state be empty. */
final class RegistrationProofR24 {
    static final String TABLE="r30_registration_proof_r24";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(task_key TEXT PRIMARY KEY,experiment_id TEXT UNIQUE NOT NULL,"+
                "global_index INTEGER UNIQUE NOT NULL,first_ordinal INTEGER NOT NULL,registered_at INTEGER NOT NULL,"+
                "head_issue TEXT NOT NULL,head_open INTEGER NOT NULL,model_hash TEXT NOT NULL,proof_hash TEXT NOT NULL)");
        for(String op:new String[]{"UPDATE","DELETE","INSERT"})
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_registration_no_"+op.toLowerCase(java.util.Locale.ROOT)+
                    " BEFORE "+op+" ON "+TABLE+("INSERT".equals(op)?" WHEN EXISTS(SELECT 1 FROM "+TABLE+
                    " r WHERE r.task_key=NEW.task_key OR r.experiment_id=NEW.experiment_id OR r.global_index=NEW.global_index)":"")+
                    " BEGIN SELECT RAISE(ABORT,'R24_REGISTRATION_APPEND_ONLY'); END");
    }
    static void decline(SQLiteDatabase db,String task,String state){
        db.execSQL("UPDATE r30_frozen_confirm SET registration_state=?,registration_after=0 WHERE task_key=? AND "+
                ConfirmationQueueR24.PENDING,new Object[]{state,task});
    }
    static boolean occupied(SQLiteDatabase db,String experiment){
        if(PromotionLedgerR35.reserved(db,experiment))return true;
        try(Cursor c=db.rawQuery("SELECT 1 FROM r27_live_shadow WHERE policy_hash=? UNION ALL "+
                "SELECT 1 FROM r27_eprocess WHERE policy_hash=? UNION ALL SELECT 1 FROM r29_qual_calendar WHERE experiment_id=?"+
                " UNION ALL SELECT 1 FROM "+TABLE+" WHERE experiment_id=? LIMIT 1",
                new String[]{experiment,experiment,experiment,experiment})){return c.moveToFirst();}
    }
    private static String model(SQLiteDatabase db,String id,PolicySpecR27 spec,long first,long registered){
        if(spec.ast.modelPositions==0)return "NO_MODEL";
        Map<String,Object> m=new LinkedHashMap<>();
        if(!FutureModelRegistrationR34.fillBinding(db,id,m))return null;
        var ref=FutureModelRegistrationR34.read(db,id);
        if(ref==null||ref.trainedThroughOrdinal>=first||ref.availableAt>registered||
                !ref.weightsHash.equals(m.get("weightsHash"))||!ref.modelHash.equals(m.get("modelHash"))
                ||((Number)m.get("publishedAt")).longValue()>registered)return null;
        return StatsR27.sha256(JsonR27.write(m));
    }
    static String verify(SQLiteDatabase db,FrozenConfirmationR30.Task t,String abi,String id,
                         String head,long headOpen,long registered,boolean create){
        if(id==null||abi==null||abi.trim().isEmpty()||registered<=0||t.frozenAt>registered
                ||headOpen<=0||headOpen>registered)return null;
        if(PromotionLedgerR35.binding(db,id).isEmpty())return null;
        PolicySpecR27 spec=t.champion.spec();
        String sql="SELECT s.status,s.spec_json,s.temperature,s.semantic_abi,s.base_policy,s.global_index,s.promoted_at,"+
                "q.first_ordinal,q.registered_at,q.origin,e.global_index,e.alpha,e.target_rate,e.n,e.last_ordinal,e.acts,e.hits,e.state,"+
                "f.result_json,f.packet_json,f.policy_hash,f.dataset_hash,f.block_id,f.generation,f.state,f.verified,f.completed_at,"+
                "s.reason,s.through_ordinal,e.log_e_up,e.log_e_down,e.sum_u,e.sum_u2"+
                " FROM r27_live_shadow s JOIN r29_qual_calendar q ON q.experiment_id=s.policy_hash"+
                " JOIN r27_eprocess e ON e.policy_hash=s.policy_hash JOIN r30_frozen_confirm f ON f.task_key=? WHERE s.policy_hash=?";
        try(Cursor c=db.rawQuery(sql,new String[]{t.key,id})){
            if(!c.moveToFirst())return null;
            long index=c.getLong(5),first=c.getLong(7);
            if(index<=0||index!=c.getLong(10)||first!=StoreR27.registrationOrdinalR24(head,headOpen,registered)
                    ||registered!=c.getLong(6)||registered!=c.getLong(8)||!"REGISTERED_BEFORE_FUTURE".equals(c.getString(9))
                    ||!spec.fullJson().equals(c.getString(1))||Double.compare(t.champion.temperature,c.getDouble(2))!=0
                    ||!abi.equals(c.getString(3))||!spec.policyHash().equals(c.getString(4))
                    ||Double.compare(SequentialQualificationR27.alpha(index),c.getDouble(11))!=0
                    ||Double.compare(SelectorPolicyR30.registeredRate(spec),c.getDouble(12))!=0
                    ||!t.json().equals(c.getString(19))||!t.champion.policyHash.equals(c.getString(20))
                    ||!t.datasetHash.equals(c.getString(21))||t.block!=c.getLong(22)||t.generation!=c.getInt(23)
                    ||!"DONE".equals(c.getString(24))||c.getInt(25)!=1||c.getLong(26)<=0||c.getLong(26)>registered)return null;
            if(create&&(!RepairCompatibilityR30R1.active(c.getString(0))||c.getLong(13)!=0||c.getLong(14)!=-1
                    ||c.getLong(15)!=0||c.getLong(16)!=0||!SequentialQualificationR27.ACCUMULATING.equals(c.getString(17))
                    ||!("INDEPENDENT_CONFIRMATION:"+t.key).equals(c.getString(27))||c.getLong(28)!=-1
                    ||c.getDouble(29)!=0||c.getDouble(30)!=0||c.getDouble(31)!=0||c.getDouble(32)!=0))return null;
            if(!id.equals(spec.policyHash())&&SuccessorR24.verify(db,t,abi,id,index,first,registered,create)==null)return null;
            String model=model(db,id,spec,first,registered);if(model==null)return null;
            String digest=FreezeReturnR24.hash("R24_REGISTRATION_1",id,index,first,registered,head,headOpen,
                    t.key,StatsR27.sha256(t.json()),StatsR27.sha256(c.getString(18)),c.getLong(26),
                    abi,c.getDouble(11),c.getDouble(12),model);
            if(create)db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?)",
                    new Object[]{t.key,id,index,first,registered,head,headOpen,model,digest});
            try(Cursor r=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE task_key=? AND experiment_id=? AND global_index=?"+
                    " AND first_ordinal=? AND registered_at=? AND head_issue=? AND head_open=? AND model_hash=? AND proof_hash=?",
                    new String[]{t.key,id,String.valueOf(index),String.valueOf(first),String.valueOf(registered),
                            head,String.valueOf(headOpen),model,digest})){
                return r.moveToFirst()?digest:null;
            }
        }
    }
    static String reopen(SQLiteDatabase db,FrozenConfirmationR30.Task task,String abi){
        try(Cursor c=db.rawQuery("SELECT p.experiment_id,p.head_issue,p.head_open,p.registered_at FROM "+TABLE+" p"+
                " JOIN r30_frozen_confirm f ON f.task_key=p.task_key AND f.registration_experiment_id=p.experiment_id"+
                " AND f.registered_at=p.registered_at AND f.registration_state='REGISTERED' WHERE p.task_key=?",
                new String[]{task.key})){
            if(!c.moveToFirst())return null;
            return verify(db,task,abi,c.getString(0),c.getString(1),c.getLong(2),c.getLong(3),false);
        }
    }
    private RegistrationProofR24(){}
}
