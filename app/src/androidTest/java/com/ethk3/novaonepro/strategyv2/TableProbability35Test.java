package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TableWindowR24AndroidTest.*;

public final class TableProbability35Test {
    static final double[] VALUES={.03,.08,.09,.11,.06,.21,.07,.17,.06,.12};
    static void freeze(SQLiteDatabase db,int i,boolean valid)throws Exception{
        String target=TargetIssueResolver.fromSequenceOrdinalSU1(3501120L+i);
        var holder=new LiveShadowsR27.Shadow();
        holder.spec=MoleculeR24AndroidTest.parent(2);holder.tau=1;holder.id=holder.spec.policyHash();
        var work=new ResearchWriteQueueR27.Batch();
        long now=System.currentTimeMillis(),deadline=now+60000;
        LiveShadowsR27.addOriginalR24(work,holder,3501120L+i,target,deadline,valid,VALUES,
                valid?6:0,valid?8:0,valid?10:0,valid?1:0,valid?"FROZEN":"SKIPPED_GAP",null);
        var surface=ModelSurfaceProviderR30.archived(StatsR27.sha256("model"),StatsR27.sha256("history"+i),VALUES,
                3501120L+i,3501118L+i,now-9,3501119L+i,now-4,1,now-2,now,deadline);
        ModelSurfaceStoreR30.surface(work,surface,null);
        AtomLedgerR24AndroidTest.apply(db,work);
    }
    static void schema35(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:ModelSurfaceStoreR30.DDL)db.execSQL(sql);
    }
    @Test public void actualLiveAndModelWritersUseTheirOriginalTenValues()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema35(db);freeze(db,0,true);
            for(String id:List.of("T03","T11")){
                var original=page(db,id,null,0,null);
                var report=ResearchTableAdaptersR30R1.readPageR31(db,id,null,0,8,null);
                assertEquals("READ_OK",report.get("status"));
                assertEquals(rows(original),rows(report));
                var snapshot=row(report,0);
                assertEquals(id,"READ_ORIGINAL",snapshot.get("probabilityStateR35"));
                assertEquals(StatsR27.sha256(StoreR27.pack(VALUES)),snapshot.get("probabilityDigestR35"));
                var values=(List<?>)snapshot.get("probabilityVectorR35");
                assertEquals(10,values.size());
                for(int i=0;i<10;i++)assertEquals((Object)VALUES[i],values.get(i));
                assertThrows(UnsupportedOperationException.class,values::clear);
            }
            freeze(db,1,false);
            var skipped=page(db,"T03",null,0,null);
            assertEquals("READ_OK",skipped.get("status"));
            assertEquals("SKIPPED_GAP",row(skipped,0).get("probabilityStateR35"));
            assertNull(row(skipped,0).get("probabilityVectorR35"));
        }
    }
    @Test public void neverNormalizeAnInvalidOriginalOrConvertItToAnEmptyPage()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema35(db);freeze(db,0,true);
            db.execSQL("UPDATE r30_model_surface SET probability_hash=?",new Object[]{StatsR27.sha256("foreign")});
            var broken=page(db,"T11",null,0,null);
            assertEquals("READ_ERROR",broken.get("status"));
            assertEquals(ProbabilityOriginalR24.HASH,broken.get("reason"));
            assertNull(row(broken,0).get("probabilityVectorR35"));
            assertThrows(android.database.sqlite.SQLiteConstraintException.class,()->
                    db.execSQL("UPDATE r27_live_frozen SET probabilities=?",new Object[]{new byte[80]}));
            // A malformed retained row on a separate issue. Do not modify the genuine freeze.
            int n=0;
            for(Object bytes:new Object[]{StoreR27.pack(new double[10]),new byte[81],StoreR27.pack(new double[9]),"wrong type"}){
                long target=3501120L-(++n);
                db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,1,?,1,2,3,1,'FROZEN',1,15000,-1,0)",
                        new Object[]{StatsR27.sha256("invalid"+n),target,TargetIssueResolver.fromSequenceOrdinalSU1(target),bytes});
                var page=ResearchTableAdaptersR30R1.readPageR31(db,"T03",null,n,1,new CancellationSignal());
                assertEquals("READ_ERROR",page.get("status"));
                assertEquals((long)n+1,page.get("totalMatchingRows"));
                assertEquals((long)n,page.get("firstInvalidOffsetR35"));
                assertNull(row(page,0).get("probabilityVectorR35"));assertNotNull(row(page,0).get("projectionError"));
            }
        }
    }
}
