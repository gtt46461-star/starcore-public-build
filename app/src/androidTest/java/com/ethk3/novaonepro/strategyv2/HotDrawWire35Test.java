package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.ArrayList;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public final class HotDrawWire35Test {
    private static final long BASE=2160000L;
    private static String issue(int i){return TargetIssueResolver.fromSequenceOrdinalSU1(BASE+i);}
    private static void insert(SQLiteDatabase db,int count,int seed){
        Random r=new Random(seed);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,open_time,first_seen_at)");
        db.beginTransaction();
        try{
            for(int i=0;i<count;i++){
                Object[] args=new Object[14];
                args[0]=issue(i);args[1]=0;
                for(int j=0;j<10;j++){
                    int k=2+r.nextInt(j+1);
                    args[j+2]=args[k];args[k]=j+1;
                }
                long due=StageClock.due((String)args[0]);
                args[12]=due;args[13]=i%9==0?null:due+50;
                db.execSQL("INSERT INTO draws VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",args);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    // Separate positional reader. No bit operations or production projection.
    private static ReplayDatasetR27 original(SQLiteDatabase db,int limit,String end){
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        try(var c=db.rawQuery("SELECT * FROM draws WHERE dirty=0 AND issue<=? ORDER BY issue DESC LIMIT "+limit,new String[]{end})){
            while(c.moveToNext()){
                String key=c.getString(0);
                int[] p=new int[10];
                for(int j=0;j<p.length;j++)p[j]=c.getInt(2+j);
                rows.add(new ReplayDatasetR27.Row(key,TargetIssueResolver.sequenceOrdinalSU1(key),p,c.getLong(12),
                        c.isNull(13)?-1:c.getLong(13),ReplayDatasetR27.READER_ABI_R35,"DRAW_FIRST_SEEN"));
            }
        }
        return ReplayDatasetR27.fromReader(rows,0);
    }
    @Test public void preserveEveryPositionClockSegmentAndHashAcrossPages(){
        try(var db=SQLiteDatabase.create(null)){
            int n=1440;
            insert(db,n,13028);
            db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{issue(18)});
            for(int size:new int[]{1,24,257,n}){
                String end=issue(n-2);
                var before=original(db,size,end);
                long start=System.nanoTime();
                var after=StoreR27.loadDatasetThrough(db,size,end);
                long elapsed=System.nanoTime()-start;
                assertEquals(0,after.rejectedRows);
                assertEquals(before.datasetHash,after.datasetHash);
                assertEquals(before.provenanceHashR31,after.provenanceHashR31);
                assertArrayEquals(before.openTimeR31,after.openTimeR31);
                assertArrayEquals(before.knownAtR31,after.knownAtR31);
                assertArrayEquals(before.issues,after.issues);
                assertArrayEquals(before.segment,after.segment);
                for(int j=0;j<before.size();j++)assertArrayEquals(before.draws[j],after.draws[j]);
                System.out.println("R35_HOT_WINDOW rows="+after.size()+" ns="+elapsed+" root="+after.datasetHash);
            }
        }
    }
    @Test public void rejectBeforePackingWithoutFillingThePageFromOlderRows(){
        try(var db=SQLiteDatabase.create(null)){
            insert(db,5,716);
            String end=issue(4);
            for(int i=1;i<=10;i++){
                String col="n"+i;
                for(String value:new String[]{"NULL","0","11","-1","1.5","cast("+col+" AS text)",
                        "cast("+col+" AS real)",col+"+16",col+"+4294967296","x'31'","n"+(i%10+1)}){
                    db.beginTransaction();
                    try{
                        db.execSQL("UPDATE draws SET "+col+"="+value+" WHERE issue=?",new Object[]{issue(3)});
                        var after=StoreR27.loadDatasetThrough(db,3,end);
                        assertEquals(col+"="+value,1,after.rejectedRows);
                        assertArrayEquals(new String[]{issue(2),end},after.issues);
                        assertNotEquals(after.segment[0],after.segment[1]);
                    }finally{db.endTransaction();}
                }
            }
            assertEquals(5,StoreR27.loadDatasetThrough(db,5,end).size());
        }
    }
}
