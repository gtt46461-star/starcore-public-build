package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.PromotionBookR35;
import static com.ethk3.novaonepro.PromotionBookR35.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/** Registration is part of the existing shadow writer. Its first admissible
 * ordinal and spending ticket are permanent. The mutable e-process and shadow
 * are projections, never a way to recreate a lost proof or spend a new look. */
final class PromotionLedgerR35 {
    private PromotionLedgerR35(){}
    static final int PERIOD=180, PARTS=4;
    static final String PLAN="R35_R27_1|REGISTERED_BEFORE_FUTURE|ONE_POSITION_K3|"+
            "FROM_FIRST_CONTIGUOUS_4x180|FULL_PREFIX_AFTER_720|MISSING_INCOMPLETE|"+
            "I00+SHUFFLED|ALPHA_R27_005|FIRST_CROSSING|HR34|250ACT|MIN15|TARGET30|"+
            "WORST720_026|STREAK6|ECE004|ALWAYS_VALID_LOWER_V1";
    private static final String DUPLICATE="R35_PROMOTION_IDENTITY";
    static final String OCCUPIED="R35_PROMOTION_OCCUPIED";
    private static void require(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}

    static long next(SQLiteDatabase db){
        long highest=0;
        // No floating-point max()+1 or fallback to a vacant lower ticket.
        for(String owner:new String[]{TRIAL,LEGACY,"r27_eprocess","r27_live_shadow"}){
            try(Cursor c=db.rawQuery("SELECT max(global_index) FROM "+owner,null)){
                require(c.moveToFirst(),"R35_PROMOTION_COUNTER");
                if(!c.isNull(0))highest=Math.max(highest,c.getLong(0));
            }
        }
        if(highest==Long.MAX_VALUE)throw new IllegalStateException("R35_PROMOTION_EXHAUSTED");
        return highest+1;
    }
    static boolean reserved(SQLiteDatabase db,String id){
        if(!SchemaR27.tableExists(db,TRIAL)||!SchemaR27.tableExists(db,LEGACY))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TRIAL+" WHERE experiment=? UNION ALL "+
                "SELECT 1 FROM "+LEGACY+" WHERE experiment=? LIMIT 1",new String[]{id,id})){
            return c.moveToFirst();
        }
    }
    private static boolean claimed(SQLiteDatabase db,String id){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TRIAL+" WHERE experiment=? UNION ALL "+
                "SELECT 1 FROM "+LEGACY+" WHERE experiment=? UNION ALL "+
                "SELECT 1 FROM r27_eprocess WHERE policy_hash=? UNION ALL "+
                "SELECT 1 FROM r29_qual_calendar WHERE experiment_id=? UNION ALL "+
                "SELECT 1 FROM "+RegistrationProofR24.TABLE+" WHERE experiment_id=? UNION ALL "+
                "SELECT 1 FROM "+ControlRegistryR24.ARM+" WHERE id=? LIMIT 1",
                new String[]{id,id,id,id,id,id})){return c.moveToFirst();}
    }
    private static String proof(long index,String id,String policy,String recipe,double tau,
            String abi,long at,String head,long open,long first,double alpha,double rate,String origin){
        return hash(PLAN,index,id,policy,recipe,tau,abi,at,head,open,first,alpha,rate,origin);
    }
    /** Empty means no admissible owner. Legacy identities can be read only
     * if their number was already reserved by the nonempty database upgrade.
     * They never acquire the new calibration or four-period registration. */
    static String binding(SQLiteDatabase db,String id){
        if(!SchemaR27.tableExists(db,TRIAL)||!SchemaR27.tableExists(db,LEGACY))return "";
        String query="SELECT s.global_index,s.base_policy,s.spec_json,s.temperature,s.semantic_abi,s.promoted_at,"+
                "q.first_ordinal,e.alpha,e.target_rate,t.head,t.head_open,t.recipe,t.origin,t.receipt,t.contract "+
                "FROM r27_live_shadow s JOIN r27_eprocess e ON e.policy_hash=s.policy_hash AND e.global_index=s.global_index "+
                "JOIN r29_qual_calendar q ON q.experiment_id=s.policy_hash AND q.registered_at=s.promoted_at "+
                "AND q.origin='REGISTERED_BEFORE_FUTURE' LEFT JOIN "+TRIAL+" t ON t.experiment=s.policy_hash "+
                "AND t.global_index=s.global_index AND t.policy=s.base_policy AND t.temperature=s.temperature "+
                "AND t.semantic_abi=s.semantic_abi AND t.registered_at=q.registered_at AND t.first_ordinal=q.first_ordinal "+
                "AND t.alpha=e.alpha AND t.target_rate=e.target_rate WHERE s.policy_hash=? AND s.global_index>0";
        try(Cursor c=db.rawQuery(query,new String[]{id})){
            if(!c.moveToFirst())return "";
            long index=c.getLong(0);
            if(c.getDouble(7)!=SequentialQualificationR27.alpha(index))return "";
            if(c.isNull(13)){
                try(Cursor previous=db.rawQuery("SELECT 1 FROM "+LEGACY+" WHERE experiment=? AND global_index=? "+
                        "AND NOT EXISTS(SELECT 1 FROM "+TRIAL+" WHERE experiment=? OR global_index=?) "+
                        "AND NOT EXISTS(SELECT 1 FROM "+LEGACY+" WHERE global_index=? AND experiment<>?)",
                        new String[]{id,""+index,id,""+index,""+index,id})){
                    return previous.moveToFirst()?"LEGACY_RESERVED":"";
                }
            }
            String recipe=StatsR27.sha256(c.getString(2));
            if(!PLAN.equals(c.getString(14))||!recipe.equals(c.getString(11))
                    ||c.getLong(6)!=StoreR27.registrationOrdinalR24(c.getString(9),c.getLong(10),c.getLong(5)))return "";
            String expected=proof(index,id,c.getString(1),recipe,c.getDouble(3),c.getString(4),c.getLong(5),
                    c.getString(9),c.getLong(10),c.getLong(6),c.getDouble(7),c.getDouble(8),c.getString(12));
            return expected.equals(c.getString(13))?expected:"";
        }
    }
    static boolean replay(SQLiteDatabase db,PolicySpecR27 spec,double tau,String reason,String abi,String id,String policy){
        PromotionBookR35.require(db);
        require(spec!=null&&Double.isFinite(tau)&&tau>0&&abi!=null&&!abi.trim().isEmpty()
                &&id!=null&&id.matches("[a-f0-9]{64}")&&spec.policyHash().equals(policy)
                &&reason!=null&&!reason.isEmpty(),DUPLICATE);
        try(Cursor c=db.rawQuery("SELECT s.spec_json,s.temperature,s.semantic_abi,s.base_policy,e.target_rate,t.origin"+
                " FROM r27_live_shadow s LEFT JOIN r27_eprocess e ON e.policy_hash=s.policy_hash LEFT JOIN "+
                TRIAL+" t ON t.experiment=s.policy_hash WHERE s.policy_hash=?",new String[]{id})){
            if(c.moveToFirst()){
                require(spec.fullJson().equals(c.getString(0))&&tau==c.getDouble(1)&&abi.equals(c.getString(2))
                        &&policy.equals(c.getString(3))&&SelectorPolicyR30.registeredRate(spec)==c.getDouble(4)
                        &&(c.isNull(5)||StatsR27.sha256(reason).equals(c.getString(5)))&&!binding(db,id).isEmpty(),DUPLICATE);
                return true;
            }
        }
        require(!claimed(db,id),OCCUPIED);
        return false;
    }
    static void append(SQLiteDatabase db,long number,String id,PolicySpecR27 spec,double tau,String abi,
            long now,String latest,long open,long first,double alpha,double rate,String reason){
        require(open>0&&open<=now&&first>0&&first<=Long.MAX_VALUE-PERIOD*PARTS,"R35_PROMOTION_CLOCK");
        String recipe=StatsR27.sha256(spec.fullJson()),origin=StatsR27.sha256(reason),policy=spec.policyHash();
        String key=proof(number,id,policy,recipe,tau,abi,now,latest,open,first,alpha,rate,origin);
        db.execSQL("INSERT INTO "+TRIAL+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{number,id,policy,recipe,tau,abi,now,latest,open,first,alpha,rate,PLAN,origin,key});
        require(key.equals(binding(db,id)),"R35_PROMOTION_READBACK");
    }
}
