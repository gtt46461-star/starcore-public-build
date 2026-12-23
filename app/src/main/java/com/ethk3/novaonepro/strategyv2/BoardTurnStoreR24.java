package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.Map;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** One complete generation, the same owner and seal as the research summary. */
public final class BoardTurnStoreR24 {
    private BoardTurnStoreR24(){}
    public static final class Page {
        public final int latest;
        public final BoardTurnR24.Report report;
        Page(int n,BoardTurnR24.Report x){latest=n;report=x;}
    }
    static BoardTurnR24.Report small(String json,int generation,String dataset){
        check(json.length()<=DiscoverySummaryR24.BYTE_CAP);
        var record=row(JsonR27.parse(json));
        if(record.containsKey(BoardProcessNoteR24.KEY))ResearchSheetR24.requireSeal(record);
        return unpack(record,generation,dataset);
    }
    static BoardTurnR24.Report unpack(Map<String,Object> record,int generation,String dataset){
        check(dataset!=null&&dataset.matches("[0-9a-f]{64}")&&dataset.equals(record.get("datasetHash"))
                &&count(record,"generation",Integer.MAX_VALUE)==generation);
        if(!record.containsKey(BoardProcessNoteR24.KEY))return null;
        BoardProcessNoteR24.append(new StringBuilder(),record,generation,dataset);
        return BoardTurnR24.decode(row(record.get(BoardProcessNoteR24.KEY)),generation,dataset);
    }
    /** Caller holds a single read transaction. Do not bypass corrupt or
     * timed-out generations in favour of an older successful result. */
    public static Page latest(SQLiteDatabase db,CancellationSignal signal){
        signal.throwIfCanceled();
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r27_generation'",null,signal)){
            if(!c.moveToFirst())return new Page(-1,null);
        }
        int head=-1,previous=-1;
        try(Cursor c=db.rawQuery(DiscoverySummaryR24.QUERY,new String[]{RuntimeR27.LOOP},signal)){
            while(c.moveToNext()){
                signal.throwIfCanceled();
                check(!c.isNull(0)&&!c.isNull(3));
                int id=Math.toIntExact(c.getLong(0));String source=c.getString(1);
                check(id>=0&&(previous<0||id<previous));
                if(head<0)head=id;
                previous=id;
                var r=c.isNull(2)?unpack(DiscoveryPagesR24.board(db,signal,id,source,c.getLong(3)),id,source):
                        small(c.getString(2),id,source);
                signal.throwIfCanceled();
                if(r!=null)return new Page(head,r);
            }
        }
        signal.throwIfCanceled();
        return new Page(head,null);
    }
}
