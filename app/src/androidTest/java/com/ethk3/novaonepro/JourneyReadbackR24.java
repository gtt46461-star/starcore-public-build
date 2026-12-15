package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.TransferStoreR24.*;

/** Read-only consumer. No production decision or producer JSON is passed in.
 * The external observation time identifies the commit being read back. */
final class JourneyReadbackR24 {
    private JourneyReadbackR24(){}
    private static List<Object> row(SQLiteDatabase db,String query,String key){
        try(Cursor c=db.rawQuery(query,new String[]{key})){
            assertTrue(query,c.moveToFirst());
            List<Object> out=new ArrayList<>();
            for(int i=0;i<c.getColumnCount();i++){
                switch(c.getType(i)){
                    case Cursor.FIELD_TYPE_INTEGER:out.add(c.getLong(i));break;
                    case Cursor.FIELD_TYPE_STRING:
                        String item=c.getString(i);
                        // Never emit a reusable or raw authorization token in a log.
                        out.add(c.getColumnName(i).equals("authorization")?V51ChecksumEngine.sha256(item):item);
                        break;
                    default:throw new AssertionError("Unexpected journey SQL type "+i);
                }
            }
            assertFalse(query,c.moveToNext());return out;
        }
    }
    static String acquire(DbStore store,String target,long observer,String mode)throws Exception{
        String path=store.readable().getPath();
        assertTrue(new java.io.File(path).isFile());
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY)){
            assertTrue(db.isReadOnly());assertNotSame(db,store.readable());
            var v=TradeHistoryR24.read(db,target);
            assertTrue(v.reason,v.exact());
            FrozenTradeR24 f=v.origin;
            var m=new LinkedHashMap<String,Object>();
            m.put("schema","READBACK_24_1");m.put("commit",BuildConfig.SOURCE_COMMIT_R26);
            m.put("mode",mode);m.put("externalCalls",ApiClient.connectionAttemptsR24());
            m.put("observed",observer);m.put("target",target);
            m.put("request",row(db,"SELECT a.base_issue,b.open_time,a.request_at FROM "+
                    DbHelper.TABLE_R36_ANALYSIS_REQUEST+" a JOIN draws b ON b.issue=a.base_issue WHERE a.target_issue=?",target));
            m.put("shadow",row(db,"SELECT decision_action,record_hash,history_hash,action_space_hash,snapshot_hash,"+
                    "authorization_hash AS authorization,position,n1,n2,n3,commit_at FROM "+
                    DbHelper.TABLE_R35_SHADOW_OBSERVATION+" WHERE target_issue=? AND pre_draw_frozen=1",target));
            m.put("proof",List.of(f.action,f.model,f.certificate,f.proof,f.issued,f.expires,f.committed,f.captured));
            m.put("grant",row(db,"SELECT g.lane,g.generation,x.generation,g.certificate_hash,x.record_hash,"+
                    "b.certificate_hash,b.issued_at,b.expires_at,b.model_hash,x.proof_hash FROM "+RealConsentR24.TABLE+
                    " g JOIN "+ExactOriginR24.TABLE+" x ON x.grant_id=g.grant_id AND x.target_issue=g.target_issue "+
                    "JOIN "+CertificateOriginR24.TABLE+" b ON b.version_id=x.version_id WHERE g.target_issue=?",target));
            m.put("scope",RealConsentR24.read(db).enabled(f.route));
            m.put("book",row(db,"SELECT _id,authorization_id AS authorization,position,n1,n2,n3,action,settled "+
                    "FROM trades WHERE target_issue=?",target));
            m.put("observedDraw",row(db,"SELECT open_time,first_seen_at,draw_hash_v2,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "+
                    "FROM draws WHERE issue=? AND dirty=0",target));
            m.put("label",row(db,"SELECT record_hash,actual_number,hit_label FROM "+DbHelper.TABLE_R35_OOS_LABEL+
                    " WHERE target_issue=?",target));
            m.put("paid",row(db,"SELECT settlement_hash,completed_at,status,draw_hash FROM "+
                    DbHelper.TABLE_R36_SETTLEMENT_TASK+" WHERE target_issue=?",target));
            m.put("gradient",row(db,"SELECT q.terminal,q.posted_at,s.terminal,s.route,s.position,s.learning_base,"+
                    "s.next_model,s.updated_at,s.reason,p.used_for,p.used_at,p.deadline,p.model,p.base_issue FROM "+
                    IN+" q JOIN "+STEP+" s ON s.seq=q.seq AND s.target=q.target JOIN "+READ+
                    " p ON p.seq=s.seq WHERE q.target=?",target));
            m.put("sizes",row(db,"SELECT (SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+
                    " WHERE target_issue=d.issue),(SELECT count(*) FROM trades WHERE target_issue=d.issue),"+
                    "(SELECT count(*) FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" WHERE target_issue=d.issue),"+
                    "(SELECT count(*) FROM "+STEP+" WHERE target=d.issue AND reason='') FROM draws d WHERE d.issue=?",target));
            return new org.json.JSONObject(m).toString();
        }
    }
}
