package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.DbHelper;
import java.io.File;
import static com.ethk3.novaonepro.strategyv2.Su1QueueR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.StrategyRepositorySU1.count;

/** Host-only process interruption. The parent supplies an isolated directory. */
public final class Su1RestartR24 {
    static void check(boolean b){if(!b)throw new AssertionError("AD01_RECOVERY");}
    static int closed(SQLiteDatabase db){return count(db,"SELECT count(*) FROM su1_opportunity_outcome");}
    public static void main(String[] args){
        File file=new File(args[1],"su1-private-restart.db");
        long pid=ProcessHandle.current().pid();
        if(args[0].equals("interrupt")){
            check(!file.exists());
            var f=new Fixture(65,file);
            f.terminal();f.settle(true);check(closed(f.db)==16);
            f.db.beginTransaction();
            EvidenceLoopSU1.settleWithin(f.db,f.draw,TERMINAL,f.open+1);
            check(closed(f.db)==32);
            System.out.println("AD01_JDBC_ONLY pid="+pid+" committed=16 in_transaction=32");
            System.out.flush();
            // End only this deliberate throwaway JVM without unwinding SQLite.
            Runtime.getRuntime().halt(86);
        }
        check(args[0].equals("recover")&&file.isFile());
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.execSQL("PRAGMA foreign_keys=ON");
            check(closed(db)==16);
            var key=Su1EvidenceQueueR24.Key.read(db,Su1EvidenceQueueR24.Phase.SETTLE);
            check(key!=null&&ISSUE.equals(key.issue));
            long end;
            try(var c=db.rawQuery("SELECT completed_at FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK,null)){
                check(c.moveToFirst());end=c.getLong(0);
            }
            Models.Draw draw=new Models.Draw();draw.issue=ISSUE;draw.openTime=end-1;
            for(int k=0;k<10;k++)draw.numbers[k]=k+1;
            check(Su1EvidenceQueueR24.next(db)!=null);
            int pages=0;
            while(Su1EvidenceQueueR24.next(db)!=null){
                check(++pages<=4);
                db.beginTransaction();
                try{
                    check(EvidenceLoopSU1.settle(db,draw,TERMINAL,end,Su1EvidenceQueueR24.Phase.RECOVER)==0);
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
            }
            check(pages==4&&closed(db)==65);
            check(count(db,"SELECT count(DISTINCT cohort_id) FROM su1_opportunity")==65);
            check(count(db,"SELECT count(*) FROM su1_settlement")==0);
            try(var c=db.rawQuery("PRAGMA integrity_check",null)){check(c.moveToFirst()&&"ok".equals(c.getString(0)));}
            System.out.println("AD01_JDBC_ONLY pid="+pid+" reopened=16 pages="+pages+" distinct=65 predictions=0 integrity=ok");
        }
    }
}
