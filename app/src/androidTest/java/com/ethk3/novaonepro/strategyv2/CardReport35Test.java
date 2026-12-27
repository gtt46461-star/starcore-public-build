package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CardLedgerR35;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.CardLedgerR35.*;
import static com.ethk3.novaonepro.strategyv2.CardChain35Test.*;

/** Reopen the persisted numerical study without any in-memory training state. */
public final class CardReport35Test {
    private static Map<?,?> read(File path){
        try(var db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            var input=ReportSnapshotR30.capture(db,null,null,table->null);
            var chapters=ReportR29.fromSnapshotR30(input);
            var section=(Map<?,?>)chapters.get(9).get("ablationEvidence");
            var evidence=(Map<?,?>)section.get("cardDevelopmentR35");
            assertNotNull("committed TRAIN ledger missing from ablation report",evidence);
            assertEquals(false,evidence.get("formal"));
            if(evidence.get("receipt")!=null)assertTrue(JsonR27.write(ReportR29.document(chapters)).contains((String)evidence.get("receipt")));
            return evidence;
        }
    }
    @Test public void rawFailureAndDroppedParentsTravelThroughTheRealReport()throws Exception{
        File path=ResearchDutyR24AndroidTest.file();
        try{
            var d=data(true);var w=CardWindowR35.first(d,SplitR27.of(d,null));
            String last="";
            for(int i=0;i<3;i++)try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                CardLedgerR35.ensure(db);
                var h=CardPublicationR35.open(db,w,SOURCE,4,null);
                var f=new CardFactoryR35(w,h,SOURCE,4);f.run();
                var b=new ResearchWriteQueueR27.Batch();
                var prepared=new CardPublicationR35.Prepared(f);
                prepared.append(b);apply(db,b,true);last=prepared.receipt;
            }
            var stats=read(path);
            assertEquals("RECORDED_TRAIN_ONLY",stats.get("state"));
            assertEquals(last,stats.get("receipt"));
            assertEquals(3,((Number)stats.get("round")).intValue());
            var arms=(Map<?,?>)stats.get("arms");
            for(String name:new String[]{"FIXED","FEEDBACK"}){
                var arm=(Map<?,?>)arms.get(name);
                assertEquals(4,((Number)arm.get("trials")).intValue());
                assertEquals(384,((Number)arm.get("opportunities")).intValue());
                var controls=(Map<?,?>)arm.get("controls");
                assertTrue(controls.containsKey("FROZEN_FIELD"));
                assertTrue(controls.containsKey("NAIVE"));
                assertTrue(controls.containsKey("DROP_0"));
                System.out.println("CARD_CALENDAR "+name+" "+JsonR27.write(arm));
            }
            // Damage one sealed head in this isolated file, restoring the
            // same trigger so only numerical receipt verification can detect it.
            try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                String sql=ResearchDutyR24AndroidTest.value(db,"SELECT sql FROM sqlite_master WHERE name='"+TRIAL+"_frozen'");
                db.execSQL("DROP TRIGGER "+TRIAL+"_frozen");
                db.execSQL("UPDATE "+TRIAL+" SET raw=zeroblob(length(raw)) WHERE epoch=? AND dispatch=2",new Object[]{last});
                db.execSQL(sql);
                CardLedgerR35.verify(db);
                try{CardPublicationR35.open(db,w,SOURCE,4,null);fail("damaged votes");}
                catch(IllegalArgumentException expected){assertEquals("R35_CARD_INPUT",expected.getMessage());}
            }
            stats=read(path);
            assertEquals("SOURCE_CHANGED",stats.get("state"));
            assertFalse(stats.containsKey("arms"));
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
}
