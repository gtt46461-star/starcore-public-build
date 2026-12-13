package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** Delayed labels never consume the one terminal slot of a pre-registered comparison. */
final class ImprovementDebtR24 {
    static final String WAIT="r31_improvement_pending_r24";
    static final String LATE="r31_improvement_late_claim";
    static final String CLAIM="r31_improvement_claim";
    private static final String REG="r31_improvement_registration";
    private static final String MARKER="instr(claim_json,'\"ORIGINAL_NOT_SETTLED\":')>0";
    private static final long RECHECK_MS=60_000L;
    private ImprovementDebtR24(){}

    static void definitions(List<String> sql) {
        sql.add("CREATE TABLE IF NOT EXISTS "+WAIT+"(segment_key TEXT PRIMARY KEY,registration_hash TEXT NOT NULL,"
                +"prior_hash TEXT NOT NULL,arms_hash TEXT NOT NULL,unsettled INTEGER NOT NULL CHECK(unsettled BETWEEN 1 AND 720),"
                +"source_revision INTEGER NOT NULL,frozen_revision INTEGER NOT NULL,first_wait INTEGER NOT NULL,"
                +"last_check INTEGER NOT NULL,next_check INTEGER NOT NULL,attempts INTEGER NOT NULL)");
        sql.add("CREATE TABLE IF NOT EXISTS "+LATE+"(segment_key TEXT PRIMARY KEY,prior_hash TEXT NOT NULL,"
                +"registration_hash TEXT NOT NULL,claim_json TEXT NOT NULL CHECK(length(CAST(claim_json AS BLOB))<=262144),"
                +"claim_hash TEXT NOT NULL,evidence_hash TEXT NOT NULL,source_revision INTEGER NOT NULL,"
                +"frozen_revision INTEGER NOT NULL,recorded_at INTEGER NOT NULL)");
        sql.add("CREATE INDEX IF NOT EXISTS idx_r31_improvement_due_r24 ON "+WAIT+"(next_check,segment_key)");
        sql.add("CREATE INDEX IF NOT EXISTS idx_r31_improvement_late_source ON "+CLAIM+"(segment_key) WHERE "+MARKER);
        sql.add("CREATE TRIGGER IF NOT EXISTS r31_improvement_wait_charge AFTER INSERT ON "+WAIT
                +" BEGIN UPDATE r31_improvement_quota SET used_bytes=used_bytes+512 WHERE singleton=1; END");
        sql.add("CREATE TRIGGER IF NOT EXISTS r31_improvement_wait_release AFTER DELETE ON "+WAIT
                +" BEGIN UPDATE r31_improvement_quota SET used_bytes=used_bytes-512 WHERE singleton=1; END");
    }

    static boolean due(SQLiteDatabase db) {
        if(!RankedResultR24.has(db,WAIT))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+WAIT+" WHERE next_check<=CAST(? AS INTEGER) LIMIT 1",
                new String[]{Long.toString(System.currentTimeMillis())})){
            return c.moveToFirst();
        }
    }

    static String wakeTrigger(){
        return "CREATE TRIGGER IF NOT EXISTS r31_improvement_wake_r24 AFTER UPDATE OF hit,settled_at ON r27_live_frozen"
                +" WHEN NEW.hit IN(0,1) AND NEW.settled_at>0 AND (OLD.hit IS NOT NEW.hit OR OLD.settled_at IS NOT NEW.settled_at)"
                +" BEGIN UPDATE "+WAIT+" SET next_check=0 WHERE segment_key='R31_NATURAL_CALENDAR_BLOCK:'"
                +"||CAST(NEW.target_ordinal/720 AS INTEGER) AND EXISTS (SELECT 1 FROM "+REG
                +" r WHERE r.segment_key="+WAIT+".segment_key AND NEW.policy_hash IN(r.parent_runtime_id,r.child_runtime_id)); END";
    }

    static final class Work {
        final String key,json,registration,prior,arms;
        final long attempt;
        Work(Cursor c) {
            key=c.getString(0);json=c.getString(1);registration=c.getString(2);
            prior=c.getString(3);arms=c.getString(4);attempt=c.getLong(5);
        }
    }

    static Work next(SQLiteDatabase db,long latest,long now){
        String[] args={Long.toString(latest),Long.toString(now)};
        String end=" WHERE r.window_to<CAST(? AS INTEGER) AND coalesce(w.next_check,0)<=CAST(? AS INTEGER) ";
        String head="SELECT r.segment_key,r.registration_json,r.registration_hash,";
        String joined=" FROM "+REG+" r LEFT JOIN "+WAIT+" w ON w.segment_key=r.segment_key ";
        String order=" ORDER BY r.window_to,r.segment_key LIMIT 1";
        try(Cursor c=db.rawQuery(head+"'' AS prior,w.arms_hash,coalesce(w.attempts,0)"+joined+end
                +"AND NOT EXISTS(SELECT 1 FROM "+CLAIM+" c WHERE c.segment_key=r.segment_key)"+order,args)){
            if(c.moveToFirst())return new Work(c);
        }
        // Only the original codec's single missing reason can be repaired.
        // Do not let a permanently rejected mixed-gap row block older work.
        String solitary=" AND (c.claim_json GLOB '*\"unknownOrInvalidByReason\":{\"ORIGINAL_NOT_SETTLED\":[1-9]}*'"
                +" OR c.claim_json GLOB '*\"unknownOrInvalidByReason\":{\"ORIGINAL_NOT_SETTLED\":[1-9][0-9]}*'"
                +" OR c.claim_json GLOB '*\"unknownOrInvalidByReason\":{\"ORIGINAL_NOT_SETTLED\":[1-9][0-9][0-9]}*')";
        // Old, immutable PROVISIONAL rows keep their original hash. Only a
        // known unsettled arm can earn an appendix, never a new registration.
        try(Cursor c=db.rawQuery(head+"c.claim_hash,w.arms_hash,coalesce(w.attempts,0),c.claim_json"+joined
                +" JOIN "+CLAIM+" c ON c.segment_key=r.segment_key"+end+" AND "+MARKER+solitary
                +" AND NOT EXISTS(SELECT 1 FROM "+LATE+" l WHERE l.segment_key=r.segment_key)"+order,args)){
            if(!c.moveToFirst())return null;
            Work work=new Work(c);
            String original=c.getString(6);
            Map<String,Object> before=MetricEvaluatorR29.map(JsonR27.parse(original));
            if(!sha256(original).equals(work.prior)||!"PROVISIONAL".equals(before.get("status"))
                    ||!work.registration.equals(before.get("registrationHash"))
                    ||!onlyWaiting(before))throw new IllegalStateException("R24_IMPROVEMENT_PREDECESSOR");
            return work;
        }
    }

    private static boolean onlyWaiting(Map<String,Object> claim) {
        Object raw=claim.get("unknownOrInvalidByReason");
        if(!(raw instanceof Map))return false;
        Map<?,?> missing=(Map<?,?>)raw;
        Object count=missing.get("ORIGINAL_NOT_SETTLED");
        return missing.size()==1&&count instanceof Number&&((Number)count).longValue()>0;
    }

    static boolean append(SQLiteDatabase ro,Work w,ImprovementStoreR31.Prepared p,
                          ImprovementStoreR31.Writer writer,long now) {
        Map<String,Object> result=MetricEvaluatorR29.map(JsonR27.parse(p.claim));
        String arms=(String)result.get("dualFreezeHashR24");
        boolean changed=w.arms!=null&&!w.arms.equals(arms);
        boolean pending=onlyWaiting(result)&&!changed;
        if(changed) {
            result.put("status","PROVISIONAL");
            result.put("identityProblem","PAIRED_ORIGINAL_CHANGED_WHILE_WAITING");
            result.put("registeredFreezeHashR24",w.arms);
        }
        if(!w.prior.isEmpty()) {
            result.put("previousClaimHash",w.prior);
            result.put("sameExperiment",true);
        }
        final String encoded=changed||!w.prior.isEmpty()?JsonR27.write(result):p.claim;
        long bytes=pending?(w.attempt==0?512:0):encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+512;
        if(bytes>262144+512||!ImprovementStoreR31.space(ro,bytes))return false;
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(db->{
            if(!ImprovementStoreR31.ready(db)||SchemaR27.liveSourceRevision(db)!=p.revision
                    ||ImprovementStoreR31.frozenRevision(db)!=p.frozenRevision||!ImprovementStoreR31.space(db,bytes))return -1;
            try(Cursor c=db.rawQuery("SELECT r.registration_hash,coalesce(c.claim_hash,''),coalesce(w.attempts,0),"
                    +"w.registration_hash,w.prior_hash,w.arms_hash FROM "+REG+" r LEFT JOIN "+CLAIM
                    +" c ON c.segment_key=r.segment_key LEFT JOIN "+WAIT+" w ON w.segment_key=r.segment_key"
                    +" WHERE r.segment_key=? AND NOT EXISTS (SELECT 1 FROM "+LATE+" l WHERE l.segment_key=r.segment_key)",
                    new String[]{w.key})) {
                if(!c.moveToFirst()||!w.registration.equals(c.getString(0))||!w.prior.equals(c.getString(1))
                        ||w.attempt!=c.getLong(2))return -1;
                return w.attempt==0||w.registration.equals(c.getString(3))&&w.prior.equals(c.getString(4))
                        &&Objects.equals(w.arms,c.getString(5))?0:-1;
            }
        });
        if(pending) {
            long due=((Number)((Map<?,?>)result.get("unknownOrInvalidByReason")).get("ORIGINAL_NOT_SETTLED")).longValue();
            if(w.attempt==0){
                b.add("INSERT INTO "+WAIT+" VALUES(?,?,?,?,?,?,?,?,?,?,1)",w.key,w.registration,w.prior,arms,due,
                        p.revision,p.frozenRevision,now,now,now+RECHECK_MS);
            }else{
                b.add("UPDATE "+WAIT+" SET unsettled=?,source_revision=?,frozen_revision=?,last_check=?,next_check=?,"
                        +"attempts=attempts+1 WHERE segment_key=? AND attempts=?",due,p.revision,p.frozenRevision,
                        now,now+RECHECK_MS,w.key,w.attempt);
            }
            b.guardAfter(db->{
                try(Cursor c=db.rawQuery("SELECT attempts,unsettled,arms_hash,registration_hash FROM "+WAIT
                        +" WHERE segment_key=?",new String[]{w.key})){
                    return c.moveToFirst()&&c.getLong(0)==w.attempt+1&&c.getLong(1)==due
                            &&arms.equals(c.getString(2))&&w.registration.equals(c.getString(3))?0:-1;
                }
            });
            writer.commit("PROSPECTIVE_PAIR_PENDING",b);
            return true;
        }
        String table=w.prior.isEmpty()?CLAIM:LATE;
        if(w.prior.isEmpty()){
            b.add("INSERT INTO "+CLAIM+" VALUES(?,?,?,?,?,?,?)",p.segment,encoded,sha256(encoded),
                    p.evidence,p.revision,p.frozenRevision,now);
        }else{
            b.add("INSERT INTO "+LATE+" VALUES(?,?,?,?,?,?,?,?,?)",p.segment,w.prior,w.registration,encoded,
                    sha256(encoded),p.evidence,p.revision,p.frozenRevision,now);
        }
        if(w.attempt>0)b.add("DELETE FROM "+WAIT+" WHERE segment_key=? AND attempts=?",w.key,w.attempt);
        b.guardAfter(db->{
            try(Cursor c=db.rawQuery("SELECT claim_hash,evidence_hash,claim_json FROM "+table
                    +" WHERE segment_key=? AND NOT EXISTS(SELECT 1 FROM "+WAIT+" WHERE segment_key=?)",
                    new String[]{p.segment,p.segment})){
                return c.moveToFirst()&&p.evidence.equals(c.getString(1))&&encoded.equals(c.getString(2))
                        &&sha256(encoded).equals(c.getString(0))?0:-1;
            }
        });
        writer.commit("PROSPECTIVE_PAIRED_IMPROVEMENT",b);
        return true;
    }

    static void report(SQLiteDatabase db,Map<String,Object> out) {
        try(Cursor c=db.rawQuery("SELECT count(*),coalesce(sum(unsettled),0),min(first_wait),"
                +"(SELECT count(*) FROM "+LATE+") FROM "+WAIT,null)){
            if(c.moveToFirst()){
                out.put("waitingSegments",c.getLong(0));out.put("unsettledOpportunities",c.getLong(1));
                out.put("oldestUnsettledAt",c.isNull(2)?null:c.getLong(2));out.put("sameSegmentAppendices",c.getLong(3));
            }
        }
        List<Object> recent=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT l.segment_key,l.claim_hash,l.claim_json,l.prior_hash,c.claim_hash,"
                +"l.registration_hash,r.registration_hash FROM "+LATE+" l JOIN "+CLAIM+" c ON c.segment_key=l.segment_key"
                +" JOIN "+REG+" r ON r.segment_key=l.segment_key ORDER BY l.recorded_at DESC,l.segment_key LIMIT 8",null)){
            while(c.moveToNext()){
                Map<String,Object> row=new LinkedHashMap<>();recent.add(row);
                row.put("segment",c.getString(0));row.put("priorHash",c.getString(3));row.put("countsAgain",false);
                if(!sha256(c.getString(2)).equals(c.getString(1))||!c.getString(3).equals(c.getString(4))
                        ||!c.getString(5).equals(c.getString(6))){row.put("status","HASH_MISMATCH");continue;}
                Map<String,Object> claim=MetricEvaluatorR29.map(JsonR27.parse(c.getString(2)));
                row.put("status",claim.get("status"));row.put("validPairedOpportunities",claim.get("validPairedOpportunities"));
                ChampionPairR24.project(db,row,claim);
            }
        }
        out.put("latestSameSegmentAppendices",recent);
    }
}
