package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.widget.ListView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.ethk3.novaonepro.HistoryWindowR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class HistoryScreenR24AndroidTest {
    static void verify(ActivityScenario<HistoryActivity> screen,int first,int n,boolean previous,boolean next,String hint){
        AtomicBoolean ready=new AtomicBoolean();
        long until=SystemClock.elapsedRealtime()+35000;
        StringBuilder state=new StringBuilder();
        do{
            screen.onActivity(a->{
                TextView text=a.findViewById(R.id.txt_history_page);
                state.setLength(0);state.append(text.getText());
                if(!a.findViewById(android.R.id.button1).isEnabled())return;
                assertTrue(state.toString(),state.toString().contains(hint));
                ListView list=a.findViewById(R.id.list_v49_history);
                assertEquals(n,list.getCount());
                for(int i=0;i<n;i++)assertEquals("期="+key(first-i),((HistoryListAdapter.Row)list.getItemAtPosition(i)).issue);
                assertEquals(previous,a.findViewById(R.id.btn_history_previous).isEnabled());
                assertEquals(next,a.findViewById(R.id.btn_history_next).isEnabled());
                ready.set(true);
            });
            if(ready.get())return;
            SystemClock.sleep(80);
        }while(SystemClock.elapsedRealtime()<until);
        fail("Page unavailable "+state);
    }
    private static void click(ActivityScenario<HistoryActivity> screen,int id){
        screen.onActivity(a->{assertTrue(a.findViewById(id).isEnabled());assertTrue(a.findViewById(id).performClick());});
    }

    @Test public void liveAppendRecreateBackAndRefreshArePinnedToTheSameDrawPrefix(){
        Context app=ApplicationProvider.getApplicationContext();
        File file=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(file.getPath(),file.getPath().contains("/r30-instrumentation/"));
        assertFalse(file.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.beginTransaction();
            try{setup(db,60,true);db.setTransactionSuccessful();}
            finally{db.endTransaction();}
            try(ActivityScenario<HistoryActivity> screen=ActivityScenario.launch(HistoryActivity.class)){
                verify(screen,60,30,false,true,"第 1 页");
                draw(db,61);
                AtomicBoolean hint=new AtomicBoolean();
                long limit=SystemClock.elapsedRealtime()+70000L;
                while(!hint.get()&&SystemClock.elapsedRealtime()<limit){
                    screen.onActivity(a->hint.set(((TextView)a.findViewById(R.id.txt_history_page))
                            .getText().toString().contains("有新开奖")));
                    if(!hint.get())SystemClock.sleep(300);
                }
                assertTrue("Notice must arrive without leaving the page",hint.get());
                verify(screen,60,30,false,true,"有新开奖");
                click(screen,R.id.btn_history_next);
                verify(screen,30,30,true,false,"有新开奖");
                screen.recreate();
                verify(screen,30,30,true,false,"有新开奖");
                click(screen,R.id.btn_history_previous);
                verify(screen,60,30,false,true,"有新开奖");
                click(screen,android.R.id.button1);
                verify(screen,61,30,false,true,"第 1 页");
                click(screen,R.id.btn_history_next);
                verify(screen,31,30,true,true,"第 2 页");
                click(screen,R.id.btn_history_next);
                verify(screen,1,1,true,false,"第 3 页");
                screen.onActivity(HistoryActivity::onBackPressed);
                verify(screen,31,30,true,true,"第 2 页");
                db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{key(61)});
                click(screen,R.id.btn_history_next);
                verify(screen,0,0,false,false,"历史数据已变化");
                click(screen,android.R.id.button1);
                verify(screen,60,30,false,true,"第 1 页");
            }
        }
    }
}
