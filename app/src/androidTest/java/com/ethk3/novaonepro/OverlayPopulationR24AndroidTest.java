package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.util.Base64;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Test APK only. The external writer supplies the expected stream digests.
 * Read the unmodified application schema, never an auxiliary count table. */
public class OverlayPopulationR24AndroidTest {
    static final String SCOPE="R24_A30_OFFLINE_ONLY";
    static final String NAME="binance_k3_nova_one_pro_v57.db";
    static String hex(byte[] value){
        StringBuilder b=new StringBuilder();
        for(byte n:value)b.append(Character.forDigit((n&255)>>>4,16)).append(Character.forDigit(n&15,16));
        return b.toString();
    }
    static void check(SQLiteDatabase db,JSONObject source,String key,String sql,String filter)throws Exception{
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        long seen=0;
        try(Cursor rows=db.rawQuery(sql,new String[]{filter})){
            int width=rows.getColumnCount();
            var text=new StringBuilder();
            while(rows.moveToNext()){
                text.setLength(0);
                for(int k=0;k<width;k++){
                    assertFalse(rows.isNull(k));
                    if(k!=0)text.append('|');
                    text.append(rows.getString(k));
                }
                hash.update(text.append('\n').toString().getBytes(StandardCharsets.US_ASCII));seen++;
            }
        }
        var want=source.getJSONObject(key);
        assertTrue(key,seen>0);assertEquals(key,want.getLong("rows"),seen);
        assertEquals(key,want.getString("sha256"),hex(hash.digest()));
        System.out.println("R24_AVD_STREAM_READ "+key+" rows="+seen);
    }
    static String one(SQLiteDatabase db,String query,String...args){
        try(Cursor c=db.rawQuery(query,args)){
            assertTrue(c.moveToFirst());
            String result=c.getString(0);
            assertFalse(c.moveToNext());return result;
        }
    }
    @Test public void reopenOriginalRows()throws Exception{
        var args=InstrumentationRegistry.getArguments();
        String payload=args.getString("r24Population");
        assertNotNull("explicit A30 fixture required",payload);
        assertTrue("isolated emulator only",Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"));
        var expected=new JSONObject(new String(Base64.decode(payload,Base64.URL_SAFE|Base64.NO_WRAP),StandardCharsets.UTF_8));
        assertEquals(SCOPE,expected.getString("scope"));assertFalse(expected.getBoolean("independentFuture"));
        assertTrue(expected.isNull("formalSettlement"));
        int tail=expected.getInt("tail");
        assertTrue(tail==13||tail==14);
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        File file=context.getDatabasePath(NAME);
        assertTrue(file.isFile());
        var counts=expected.getJSONObject("counts");
        String job=hex(MessageDigest.getInstance("SHA-256").digest((SCOPE+"|INTERRUPTED_STAGE").getBytes(StandardCharsets.UTF_8)));
        String phase=args.getString("r24Open");
        if(phase!=null){
            assertTrue(context.getPackageName().endsWith(".inspection"));
            assertTrue(args.getString("r30Sandbox","").startsWith("A30-"));
            assertFalse("true".equals(args.getString("r31qRealService")));
            String key="R24_OFFLINE_STATE_"+tail,token=counts.getJSONObject("hot").getString("sha256");
            DbStore owner=new DbStore(context);
            try{
                assertEquals(file.getCanonicalPath(),new File(owner.writable().getPath()).getCanonicalPath());
                if("before".equals(phase)){
                    assertEquals(577311305,context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode());
                    assertEquals("",owner.getState(key,""));
                    owner.setState(key,token);
                }else{
                    assertEquals("after",phase);
                    assertTrue(BuildConfig.VERSION_CODE > 577311414);
                    assertEquals(BuildConfig.VERSION_CODE,context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode());
                }
                assertEquals(token,owner.getState(key,""));
            }finally{owner.close();}
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            assertTrue(db.isReadOnly());
            String version=one(db,"PRAGMA data_version");
            assertEquals(tail+"|"+counts.getJSONObject("staging").getLong("rows")+"|"+job,
                    one(db,"SELECT state_value FROM app_state WHERE state_key=?",SCOPE));
            assertEquals("0",one(db,"SELECT count(*) FROM trades"));
            assertEquals("0",one(db,"SELECT count(*) FROM draws WHERE issue BETWEEN '202612060304' AND '202612060313'"));
            assertEquals(String.valueOf(tail),one(db,"SELECT count(*) FROM draws WHERE issue>'202612060303' AND dirty=0"));
            assertEquals("1",one(db,"SELECT count(*) FROM r31_history_import_run WHERE job_id=? AND publish_seq=0 "+
                    "AND data_role='REPLAY_ONLY_CANONICAL_OLDER' AND status='STAGING'",job));
            check(db,counts,"hot","SELECT issue,open_time,fetch_time,first_seen_at,draw_hash_v2,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "+
                    "FROM draws WHERE source_line=? ORDER BY issue",SCOPE);
            check(db,counts,"requests","SELECT target_issue,base_issue,generation,request_hash,status,request_at,deadline_at "+
                    "FROM v57_analysis_request_r36 WHERE error_code=? ORDER BY target_issue",SCOPE);
            check(db,counts,"shadow","SELECT target_issue,base_issue,position,n1,n2,n3,actual_number,hit_label,record_hash,"+
                    "settlement_hash,decision_action,model_proven,settled FROM v57_shadow_observation_r35 "+
                    "WHERE runtime_version=? ORDER BY target_issue",SCOPE);
            check(db,counts,"staging","SELECT issue,ordinal,numbers,status,source_line,row_hash FROM r31_history_import_row "+
                    "WHERE job_id=? ORDER BY ordinal,issue",job);
            assertEquals("snapshot changed during read",version,one(db,"PRAGMA data_version"));
        }
        System.out.println("R24_AVD_MIGRATION_REOPEN tail="+tail+" uid="+context.getApplicationInfo().uid+
                " version="+context.getPackageManager().getPackageInfo(context.getPackageName(),0).getLongVersionCode()+
                " streamsVerified=4 scoped=ISOLATED_NOT_NATURAL");
    }
}
