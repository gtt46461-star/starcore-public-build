package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.SELECT;
import static com.ethk3.novaonepro.FormulaAccountsR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class FormulaRejectionR24AndroidTest {
    static FormulaAccountsR24.Item rejected(SQLiteDatabase db,String id,String why){
        db.execSQL("UPDATE r27_policy SET state='REJECTED',state_reason=? WHERE policy_hash=?",new Object[]{why,id});
        long before=writes(db);
        var item=reader(db).load(SELECT,-1,"",id,"").items.get(0);
        var list=reader(db).load(SELECT,-1,"","","").items.get(0);
        assertEquals(before,writes(db));
        assertEquals(list.note,item.note);
        for(var x:new FormulaAccountsR24.Item[]{item,list}){
            assertEquals(0,x.window.scheduled);
            assertEquals(0,x.window.acts);
            assertEquals(0,x.window.cents);
            assertTrue(x.window.series.isEmpty());
            assertNull(x.training);
            assertFalse(x.note.contains("等待"));
            assertTrue(x.note,x.note.contains("已拒绝"));
        }
        return item;
    }
    @Test public void rejectedEntryCannotBorrowAnOlderScore(){
        try(var db=SQLiteDatabase.create(null)){
            replay(db);String id=add(db,7).policyHash();
            assertEquals(100,reader(db).load(SELECT,-1,"","","").items.get(0).window.acts);
            var item=rejected(db,id,"BIRTH_REJECTED(TOO_COMPLEX):depth=8,nodes=23,constants=3");
            assertTrue(item.note,item.note.contains("评分冲突"));
            assertTrue(item.note,item.note.contains("复杂度"));
            assertFalse(item.note.contains("新数据集"));
        }
    }
    @Test public void missingInputIsSeparateFromTerminalOrUnverifiedRejection(){
        try(var db=SQLiteDatabase.create(null)){
            replay(db);String id=add(db,8).policyHash();
            db.execSQL("DELETE FROM r27_replay_score");
            String prefix="BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=";
            String valid=rejected(db,id,prefix+"12").note;
            assertTrue(valid.contains("可用行数 12")&&valid.contains("新数据集"));
            for(String reason:new String[]{prefix+"01",prefix+"250",prefix+"1x","BIRTH_REJECTED(COST):value","untrusted note"}){
                String note=rejected(db,id,reason).note;
                assertFalse(note,note.contains("新数据集"));
                assertFalse(note,note.contains("untrusted note"));
            }
            db.execSQL("UPDATE r27_policy SET dataset_hash=?",new Object[]{"Z"+DS.substring(1)});
            assertFalse(rejected(db,id,prefix+"1").note.contains("新数据集"));
        }
    }
}
