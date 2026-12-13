package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import java.util.HashSet;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class HistoryWindowR24AndroidTest {
    static String key(int i){return Long.toString(202612060100L+i);}
    static void draw(SQLiteDatabase db,int i){
        db.execSQL("INSERT INTO draws VALUES(?,1,2,3,4,5,6,7,8,9,10,1,'fixture',0)",new Object[]{key(i)});
    }
    static void setup(SQLiteDatabase db,int n,boolean tracked){
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,open_time,source_line,dirty)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+
                "(target_issue TEXT,position,n1,n2,n3,selected_hit_p,lane,decision_action,settled,hit_label,reject_code,contract_hash)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+
                "(target_issue TEXT,task_class,status,terminal_code,attempts,last_error)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R35_OOS_LABEL+"(target_issue TEXT,strict_oos,error_code)");
        if(tracked){
            db.execSQL("CREATE TABLE r27_history_import(issue TEXT,ordinal INTEGER,numbers TEXT,status TEXT)");
            for(String sql:SchemaR27.sourceRevisionDefinitionsR31())db.execSQL(sql);
            db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,0)");
        }
        for(int i=1;i<=n;i++)draw(db,i);
        draw(db,900);
        db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{key(900)});
    }
    static HistoryWindowR24.Result read(SQLiteDatabase db, HistoryWindowR24.Result session,String anchor){
        return HistoryWindowR24.read(db, session==null?null:session.top,anchor,
                session==null?null:session.version,new CancellationSignal());
    }
    @Test public void exactTailDirtyRowsAppendsRefreshAndReverseTraversal(){
        for(boolean tracked:new boolean[]{false,true})for(int n:new int[]{0,29,30,31,60,61}){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                setup(db,n,tracked);
                HistoryWindowR24.Result first=read(db,null,""),page=first;
                assertTrue(first.version,first.version.startsWith(tracked?"r":"h"));
                assertEquals(n>0?key(n):"",first.top);
                assertFalse(first.newer);
                HashSet<String> seen=new HashSet<>();
                int expected=n;
                do{
                    assertFalse(page.changed);assertEquals(Math.min(30,expected),page.rows.size());
                    for(HistoryListAdapter.Row row:page.rows){
                        assertTrue(seen.add(row.issue));assertEquals("期="+key(expected--),row.issue);
                        assertTrue(row.result.contains("无合法赛前预测"));
                        assertTrue(row.detail.contains("NO_TASK"));
                    }
                    if(page==first)draw(db,n+1);
                    assertEquals(expected==0,page.next.isEmpty());
                    if(expected==0)break;
                    page=read(db,first,page.next);
                    assertTrue(page.newer);
                }while(true);
                assertEquals(n,seen.size());
                HistoryWindowR24.Result back=read(db,first,"");
                assertTrue(back.newer);assertFalse(back.changed);
                assertEquals(first.next,back.next);
                assertEquals(first.rows.size(),back.rows.size());
                for(int i=0;i<first.rows.size();i++)assertEquals(first.rows.get(i).body,back.rows.get(i).body);
                assertEquals(key(n+1),read(db,null,"").top);
            }
        }
    }
    @Test public void correctionDeletionDirtyReplacementOrBackfillStopsTheSnapshot(){
        for(boolean tracked:new boolean[]{false,true})for(int mutation=0;mutation<5;mutation++){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                setup(db,61,tracked);
                db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{key(45)});
                HistoryWindowR24.Result first=read(db,null,"");
                draw(db,62);
                assertFalse(read(db,first,first.next).changed);
                switch(mutation){
                    case 0:db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{key(50)});break;
                    case 1:draw(db,45);break;
                    case 2:db.execSQL("UPDATE draws SET n1=2,n2=1 WHERE issue=?",new Object[]{key(40)});break;
                    case 3:db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{key(58)});break;
                    default:db.execSQL("INSERT OR REPLACE INTO draws SELECT issue,n2,n1,n3,n4,n5,n6,n7,n8,n9,n10,open_time,source_line,dirty FROM draws WHERE issue=?",new Object[]{key(31)});
                }
                HistoryWindowR24.Result failed=read(db,first,first.next);
                assertTrue(failed.changed);assertTrue(failed.rows.isEmpty());assertTrue(failed.next.isEmpty());
                assertFalse(read(db,null,"").changed);
            }
        }
    }
    @Test public void actualAttachmentsAreOptionalAmbiguousJoinsFailAndRequestsCanBeCancelled(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,2,true);Object[] id={key(2)};
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+
                    " VALUES(?,1,1,2,3,0.31,'S','OBSERVE',1,1,'','hash')",id);
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R36_SETTLEMENT_TASK+
                    " VALUES(?,'SETTLE','DONE','OK',1,'')",id);
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_OOS_LABEL+" VALUES(?,1,'')",id);
            HistoryWindowR24.Result first=read(db,null,"");
            assertEquals("SHADOW命中",first.rows.get(0).result);
            assertTrue(first.rows.get(0).body.contains("strictOos=1"));
            assertTrue(first.rows.get(0).body.contains("contract=hash"));
            assertTrue(first.rows.get(1).body.contains("prediction=NONE"));
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_OOS_LABEL+" VALUES(?,0,'')",id);
            try{read(db,null,"");fail();}catch(IllegalStateException e){assertEquals("R24_AMBIGUOUS_DRAW_KEY",e.getMessage());}
            CancellationSignal signal=new CancellationSignal();signal.cancel();
            try{HistoryWindowR24.read(db,null,"",null,signal);fail();}catch(OperationCanceledException expected){}
        }
    }
}
