package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankedResultR24AndroidTest.commit;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.setup;
import static com.ethk3.novaonepro.strategyv2.BoardFeedReaderR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.BoardFeedbackR24.*;

@RunWith(AndroidJUnit4.class)
public final class BoardBoundaries35Test {
    @Test public void oneMoreSettlementEnablesExactlyOneReading()throws Exception{
        read(false,48);
    }
    @Test public void lastBlockCanVetoButNeverSwitchTheNomination()throws Exception{
        var accepted=read(false,96);var denied=read(true,96);
        assertEquals(accepted.get("firstBlock"),denied.get("firstBlock"));
        assertEquals(accepted.get("candidate"),denied.get("candidate"));
        assertNotEquals(accepted.get("residual"),denied.get("residual"));
    }
    private static ReplayDatasetR27 series(boolean flip,int cut){
        var original=data(false);
        if(!flip)return original;
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<original.size();t++){
            var r=original.rowR31(t);
            if(t>=cut){
                int[] last=rows.get(t-3).numbers;
                for(int i=0;i<10;i++)r.numbers[i]=last[i]%10+1;
            }
            rows.add(r);
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void immatureBoardDoesNotReachOriginalOrSettlement()throws Exception{
        var d=data(false);var p=BoardMatrixR24AndroidTest.program(BoardProgramR24.TRANSPORT,0);
        try(var db=SQLiteDatabase.create(null)){
            setup(db,true);db.execSQL(LiveShadowsR27.PIT_DDL_R30);enroll(db,p);
            var denied=assertThrows(IllegalArgumentException.class,()->submit(db,d,p,20,true));
            assertEquals("BOARD_FREEZE_MISMATCH",denied.getMessage());
            assertEquals("0",AtomLedgerR24AndroidTest.count(db,"r27_live_frozen"));
            assertEquals("0",AtomLedgerR24AndroidTest.count(db,BoardOriginalR24.TABLE));
        }
    }
    private static Map<?,?> read(boolean flip,int count)throws Exception{
        int start=44;
        var file=ResearchDutyR24AndroidTest.file();
        var d=series(flip,start+2*count/3);
        var p=BoardMatrixR24AndroidTest.program(BoardProgramR24.TRANSPORT,0);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,true);db.execSQL(LiveShadowsR27.PIT_DDL_R30);enroll(db,p);
                for(int i=start;i<start+47;i++)submit(db,d,p,i,true);
                var reader=new BoardFeedReaderR24(db);
                assertEquals(0,reader.collect(c,1,180,stats));
                var incomplete=(Map<?,?>)stats.get(KEY);
                assertNotNull(incomplete);assertEquals(47,incomplete.get("available"));
                assertEquals("WAIT_SETTLED_BOARDS",incomplete.get("state"));
                assertFalse(stats.containsKey(MEMORY));
                for(int i=start+47;i<start+count;i++)submit(db,d,p,i,true);
            }
            Map<?,?> result;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var reader=new BoardFeedReaderR24(db);stats.clear();
                int path=reader.collect(c,2,180,stats);
                result=(Map<?,?>)stats.get(KEY);
                assertEquals(count,result.get("available"));assertEquals(count,result.get("eligible"));
                assertEquals(count,result.get("observations"));
                assertEquals(2,result.get("candidate"));assertEquals(flip?0:2,path);
                assertEquals(path,result.get("nomination"));
                assertEquals(flip?"VETO_NO_REPEATED_RESIDUAL":"QUESTION_ONLY",result.get("state"));
                assertEquals(d.ordinals[start+count-1],last(stats));
                var batch=new ResearchWriteQueueR27.Batch();reader.guard(batch);commit(db,batch,true);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var next=new LinkedHashMap<String,Object>();
                next.put(MEMORY,JsonR27.parse(JsonR27.write(carry(stats))));
                assertEquals(0,new BoardFeedReaderR24(db).collect(c,3,180,next));
                assertEquals(last(stats),last(next));
                assertFalse(((Map<?,?>)next.get(KEY)).containsKey("nomination"));
                System.out.println("R35_BOARD_BOUNDS initial=47 mature="+count+" flip="+flip+" first="+
                        result.get("candidate")+" accepted="+result.get("nomination")+" through="+last(next));
            }
            return result;
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
