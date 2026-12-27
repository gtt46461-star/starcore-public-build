package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** The R26 legacy failure queue is a projection. A per-look R24 owner
 * has priority. Check the selected original again under the publication
 * writer, including the calendar, measured opportunities and incumbent. */
final class FailureEvidenceR35 {
    private FailureEvidenceR35(){}
    static final String KEY="failedOriginalR35";
    private static final String ROW=
            "SELECT l.policy_hash,l.canonical_text,q.evidence_digest,q.reason,q.window_start,q.window_end,"+
            "q.acts,q.hits,q.rate,coalesce(f.window_end,-1),coalesce(f.evidence_digest,''),cohort.from_sequence,"+
            "q.look,q.worst_block,q.paired_lower,q.ece,coalesce(f.proposal_json,''),q.coverage,"+
            "q.lower_bound,q.fit_acts,q.validation_acts,q.checked_at,cohort.protocol,cohort.incumbent,"+
            "cohort.family_alpha,l.born_ordinal,l.family_id "+
            "FROM r26_qualification_result q JOIN r26_live_model l ON l.policy_hash=q.policy_hash "+
            "JOIN r26_cohort cohort ON cohort.genome_key=l.policy_hash "+
            "LEFT JOIN r26_failure_research_cursor f ON f.parent_policy=l.policy_hash "+
            "WHERE l.status='ACTIVE' AND cohort.protocol=? AND q.window_end<=? "+
            "AND q.window_end>coalesce(f.window_end,-1) AND q.reason IN "+
            "('OBSERVED_HIT_RATE_LT_035','BLOCK_BELOW_FLOOR','PAIRED_LCB_BELOW_PREREGISTERED_MINUS_001',"+
            "'COVERAGE_LT_0.15','HELD_LATER_ECE_GT_004')";
    private static String sql(SQLiteDatabase db){
        return !QualificationCaseR24.installed(db)?ROW:ROW+
                " AND q.reason<>'HELD_LATER_ECE_GT_004' AND NOT EXISTS(SELECT 1 FROM "+
                QualificationCaseR24.CASES+" own WHERE own.policy=q.policy_hash AND own.end_exclusive=q.window_end)";
    }
    static Cursor candidates(SQLiteDatabase db,long through){
        // Count the first 16 admissible rows at the consumer. Protected or
        // inconsistent originals must not permanently occupy the 16 places.
        return db.rawQuery(sql(db)+" ORDER BY q.checked_at,l.policy_hash",
                new String[]{QualificationWindowR26.PROTOCOL,Long.toString(Math.addExact(through,1))});
    }
    private static boolean numeric(Cursor c,int i){
        return (c.getType(i)==Cursor.FIELD_TYPE_FLOAT||c.getType(i)==Cursor.FIELD_TYPE_INTEGER)
                &&Double.isFinite(c.getDouble(i));
    }
    static boolean consistent(Cursor c){
        for(int i:new int[]{4,5,6,7,9,11,12,19,20,21,25})
            if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER)return false;
        for(int i:new int[]{8,13,17,18,24})if(!numeric(c,i))return false;
        for(int i:new int[]{14,15})if(!c.isNull(i)&&!numeric(c,i))return false;
        long count=c.getLong(6),hits=c.getLong(7),from=c.getLong(4),born=c.getLong(11),look=c.getLong(12);
        if(from<0||born<0||born>from||look<=0||look>Integer.MAX_VALUE||count<1||
                count>QualificationWindowR26.LENGTH||hits<0||hits>count||c.getLong(5)<from||
                c.getLong(5)-from!=QualificationWindowR26.LENGTH||c.getLong(21)<=0)return false;
        if(c.getLong(19)<0||c.getLong(19)>count||c.getLong(20)<0||c.getLong(20)>count-c.getLong(19))return false;
        return c.getDouble(13)>=0&&c.getDouble(13)<=1&&
                Math.abs(c.getDouble(8)-hits/(double)count)<=1e-10&&
                Math.abs(c.getDouble(17)-count/(double)QualificationWindowR26.LENGTH)<=1e-10;
    }
    static String receipt(Cursor c){
        var original=new ArrayList<Object>();
        for(int i=0;i<27;i++){
            switch(c.getType(i)){
                case Cursor.FIELD_TYPE_STRING:original.add(i==16?StatsR27.sha256(c.getString(i)):c.getString(i));break;
                case Cursor.FIELD_TYPE_INTEGER:original.add(c.getLong(i));break;
                case Cursor.FIELD_TYPE_NULL:original.add(null);break;
                case Cursor.FIELD_TYPE_FLOAT:original.add(Double.toHexString(c.getDouble(i)));break;
                default:throw new IllegalArgumentException("R35_FAILURE_ORIGINAL_TYPE");
            }
        }
        return StatsR27.sha256(KEY+JsonR27.write(original));
    }
    static void verify(SQLiteDatabase db,Object[] item,long sourceThrough,String snapshot){
        var payload=(Map<?,?>)JsonR27.parse((String)item[5]);
        String policy=(String)item[0];
        try(Cursor c=db.rawQuery(sql(db)+" AND l.policy_hash=?",new String[]{
                QualificationWindowR26.PROTOCOL,Long.toString(Math.addExact(sourceThrough,1)),policy})){
            if(!c.moveToFirst()||!consistent(c)||!policy.equals(payload.get("parentPolicy"))||
                    !snapshot.equals(payload.get("researchSnapshot"))||sourceThrough!=number(payload,"sourceThrough")||
                    !Objects.equals(c.getString(1),item[7])||!Objects.equals(c.getString(2),item[3])||
                    !Objects.equals(c.getString(3),item[6])||c.getLong(5)!=((Number)item[4]).longValue()||
                    !Objects.equals(c.getString(10),item[1])||c.getLong(9)!=((Number)item[2]).longValue()||
                    !Objects.equals(payload.get("failureEvidenceDigest"),item[3])||
                    !Objects.equals(payload.get("failureReason"),item[6])||
                    number(payload,"failureWindowFrom")!=c.getLong(4)||number(payload,"failureWindowToExclusive")!=c.getLong(5)||
                    number(payload,"failureActs")!=c.getLong(6)||number(payload,"failureHits")!=c.getLong(7)||
                    !(payload.get("failureRate") instanceof Number)||
                    Math.abs(((Number)payload.get("failureRate")).doubleValue()-c.getDouble(8))>1e-10||
                    payload.containsKey(KEY)&&!receipt(c).equals(payload.get(KEY)))
                throw new IllegalStateException("R26_FAILURE_EVIDENCE_CHANGED");
        }
    }
    private static long number(Map<?,?> doc,String key){
        Object value=doc.get(key);
        if(!(value instanceof Long||value instanceof Integer))throw new IllegalStateException("R26_FAILURE_EVIDENCE_CHANGED");
        return ((Number)value).longValue();
    }
}
