package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class LiveProjectionR24AndroidTest {
    private static Models.Draw row(int number) {
        Models.Draw draw=new Models.Draw();
        draw.issue=String.valueOf(202611020000L+number);
        draw.openTime=1793577600000L+60000L*number;
        draw.fetchTime=draw.openTime+200;
        for(int i=0;i<10;i++)draw.numbers[i]=(i+number)%10+1;
        return draw;
    }
    private static Map<String,String> states(Models.Draw d,String source){
        Map<String,String> fields=new LinkedHashMap<>();
        fields.put("current_issue",d.issue);fields.put("latest_draw_issue",d.issue);
        fields.put("latest_draw_open_time",String.valueOf(d.openTime));
        fields.put("draws_latest_source",source);
        return fields;
    }
    private static void verify(String path,Models.Draw d,String source){
        SQLiteDatabase db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY);
        try{
            for(Map.Entry<String,String> field:states(d,source).entrySet()){
                try(Cursor c=db.rawQuery("SELECT state_value FROM "+DbHelper.TABLE_APP_STATE+
                        " WHERE state_key=?",new String[]{field.getKey()})){
                    assertTrue(c.moveToFirst());
                    assertEquals(field.getValue(),c.getString(0));assertFalse(c.moveToNext());
                }
            }
        }finally{db.close();}
    }

    @Test public void onlyTheDurableHeadMayPublishAndRollbackPreservesEveryStateRow()throws Exception{
        FutureTask<Void> test=new FutureTask<>(()->{
            var ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
            DbStore store=new DbStore(ctx);
            try{
                Models.Draw a=row(1),b=row(2);
                assertNull("isolated database required",store.getLatestDraw());
                assertEquals(1,store.saveDraws(Collections.singletonList(a)));
                String path=store.readable().getPath();
                assertTrue(store.projectCurrentDrawR24(a,states(a,"first"),()->true));
                verify(path,a,"first");
                assertEquals(1,store.saveDraws(Collections.singletonList(b)));
                assertFalse(store.projectCurrentDrawR24(a,states(a,"old"),()->true));
                assertFalse(store.projectCurrentDrawR24(b,states(b,"stopped"),()->false));
                Models.Draw corrected=row(2);
                int first=corrected.numbers[0];
                corrected.numbers[0]=corrected.numbers[1];corrected.numbers[1]=first;
                assertFalse(store.projectCurrentDrawR24(corrected,states(b,"unconfirmed"),()->true));
                Map<String,String> unrelated=states(b,"blocked");
                unrelated.put("r24_non_display_test","0");
                try{store.projectCurrentDrawR24(b,unrelated,()->true);fail("unrelated key");}
                catch(IllegalArgumentException e){assertEquals("R24_DRAW_PROJECTION_INPUT",e.getMessage());}
                AtomicInteger n=new AtomicInteger();
                try{
                    store.projectCurrentDrawR24(b,states(b,"vanished"),()->n.incrementAndGet()==1);
                    fail("generation changed during write");
                }catch(DatabaseCoordinator.WriteRejectedR31 rejected){
                    assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,rejected.commitOutcome);
                    assertTrue(LiveProjectionR24.rolledBack(rejected));
                }
                assertEquals(2,n.get());
                verify(path,a,"first");
                assertTrue(store.projectCurrentDrawR24(b,states(b,"latest"),()->true));
                assertFalse(store.projectCurrentDrawR24(a,states(a,"stale"),()->true));
                verify(path,b,"latest");
            }finally{store.close();}
            return null;
        });
        new Thread(test,"r24-independent-projection").start();
        test.get(120,TimeUnit.SECONDS);
    }
}
