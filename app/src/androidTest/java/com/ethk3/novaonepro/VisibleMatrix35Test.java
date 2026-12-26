package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;

public final class VisibleMatrix35Test {
    @Test public void validateEveryAxisAndRestoreTheOriginalFrozenPrefix()throws Exception{
        File f=File.createTempFile("matrix-r35",".db");
        try{
            VisibleHistoryR35 full;String hash;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                seed(db,5000);
                full=capture(db,5000);assertEquals(5000,full.depth);
                assertThrows(IllegalArgumentException.class,()->VisibleMatrixSnapshot.build(capture(db,11)));
                for(int n:new int[]{12,13,20,23,24,47,48,63,64,240,241,5000}){
                    VisibleHistoryR35 v=n==5000?full:capture(db,n);
                    long start=System.nanoTime();VisibleMatrixSnapshot m=VisibleMatrixSnapshot.build(v);
                    long elapsed=System.nanoTime()-start;
                    assertEquals(P+100,m.latestFirst);assertEquals(P+102,m.latestValidation);
                    assertEquals(n,m.depth);assertEquals(v.id,m.source);
                    assertEquals(0,m.token(1,0));assertEquals((n-1)%10,m.token(n,0));
                    assertEquals(6,m.fields.support(0));assertEquals(Math.min(n-6,18),m.fields.support(7));
                    assertEquals(Math.min(Math.max(n-24,0),72),m.fields.support(14));
                    // Older rows add lag to the digit, so a fixed digit advances one site.
                    assertEquals(0,m.full(12).count(100));assertEquals(0,m.full(12).count(109));
                    assertEquals(11,m.full(12).count(101));assertEquals(11,m.full(12).count(190));
                    double[] parent=new double[100];for(int i=0;i<100;i++)parent[i]=1+i%13;
                    assertArrayEquals(ResearchSurfaceR35.predict(v.history(),parent),m.baseline(parent),0);
                    for(int w:v.supports().keySet()){
                        if(w>n){assertThrows(IllegalArgumentException.class,()->m.count(w,0,0));continue;}
                        for(int site=0;site<10;site++){
                            int[] hist=new int[10];
                            for(int lag=1;lag<=w;lag++)hist[m.token(lag,site)]++;
                            for(int k=0;k<10;k++)assertEquals(hist[k],m.count(w,site,k));
                        }
                    }
                    assertEquals(n<24,m.full(24)==null);
                    assertEquals(n<5000,m.full(5000)==null);
                    if(n==5000)System.out.println("SYNTHETIC_DB_MATRIX 5000 rows "+elapsed+"ns id="+m.digest);
                }
                hash=VisibleMatrixSnapshot.build(full).digest;
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                var v=VisibleHistoryR35.decode(full.body(),full.id,RuntimeObservationScopeR341.databaseIdentity(db),TARGET);
                assertEquals(hash,VisibleMatrixSnapshot.build(v).digest);
                db.execSQL("UPDATE draws SET dirty=1 WHERE _id=4990");
                assertThrows(IllegalStateException.class,()->v.compare(db));
                assertEquals(hash,VisibleMatrixSnapshot.build(v).digest);
                assertEquals(10,capture(db,5000).depth);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void noMutationOnWrongAxisOrTimeAndNoCrossGapEdges(){
        WindowMatrixR35 w=new WindowMatrixR35(12);int[] y={9,7,5,3,1,8,6,4,2,0};
        for(int i=1;i<=12;i++)w.append(i,i==6?44:i,y);
        assertFalse(w.available(13,44));assertTrue(w.available(13,45));
        int[] original=w.cut(13,45).snapshot();
        assertThrows(IllegalArgumentException.class,()->w.append(13,1,new int[10]));
        assertThrows(IllegalArgumentException.class,()->w.append(13,1,new int[]{0,1,2,3,4,5,6,7,8,10}));
        assertThrows(IllegalArgumentException.class,()->w.append(11,1,y));
        assertArrayEquals(original,w.cut(13,45).snapshot());
        assertThrows(IllegalArgumentException.class,()->new PositionFieldsR35(new byte[120]));
        w.append(14,2,y);assertFalse(w.available(15,50));
        assertThrows(IllegalStateException.class,()->w.cut(15,50));
        for(int i=15;i<26;i++)w.append(i,1,y);
        assertArrayEquals(original,w.cut(26,5).snapshot());
    }
}
