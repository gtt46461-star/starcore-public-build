package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SchemaDomainCoordinatorR926.*;

@RunWith(AndroidJUnit4.class)
public final class AdditiveRepairR24AndroidTest {
    private static final String[] STEPS={"R79_LEGACY_ORIGINAL_PROOF_V1","R80_BOUND_ATOM_ORIGINAL_INPUT_V1",
            "R80_MULTI_HORIZON_PROBE_V1",LongScaleSummaryR80.SCHEMA_STEP};

    private static int receipt(SQLiteDatabase db,String step,boolean done) {
        Contract c=researchContract();
        try(Cursor rows=db.rawQuery("SELECT status,attempt,after_hash,completed_at,error_code FROM "+TABLE_JOURNAL
                +" WHERE domain=? AND revision=? AND step_id=?",new String[]{c.domain,""+c.revision,step})){
            assertTrue(step,rows.moveToFirst());
            assertEquals(step,done?"COMPLETED":"REPAIR_REQUIRED",rows.getString(0));
            int attempt=rows.getInt(1);
            assertTrue(step,attempt>0);
            if(done){
                assertTrue(step,rows.getString(2).matches("[a-f0-9]{64}"));
                assertTrue(step,rows.getLong(3)>0);
                assertEquals("",rows.getString(4));
            }else assertEquals("R926_CONTRACT_DRIFT",rows.getString(4));
            assertFalse(rows.moveToNext());
            return attempt;
        }
    }

    @Test public void invalidatedAdditionsRequireNewReceiptsEvenWhenObjectsSurvive(){
        Context app=ApplicationProvider.getApplicationContext();
        DbStore store=R343TrainingNativeTest.open(app);
        int[] before=new int[STEPS.length];
        try {
            Contract c=researchContract();
            SQLiteDatabase db=store.readable();
            assertTrue(matches(db,c));
            String seal=fingerprint(db,c);
            int other=receipt(db,"R952_EXTENSION",true);
            for(int i=0;i<STEPS.length;i++)before[i]=receipt(db,STEPS[i],true);
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R958_RESEARCH_SCHEMA_STEP",tx->{
                for(String step:STEPS)tx.execSQL("UPDATE "+TABLE_JOURNAL
                        +" SET status='REPAIR_REQUIRED',error_code='R926_CONTRACT_DRIFT'"
                        +" WHERE domain=? AND revision=? AND step_id=? AND status='COMPLETED'",
                        new Object[]{c.domain,c.revision,step});
                return true;
            });
            assertEquals(seal,fingerprint(db,c));
            for(int i=0;i<STEPS.length;i++)assertEquals(before[i],receipt(db,STEPS[i],false));
            for(int i=0;i<STEPS.length;i++){
                if(i==2){
                    store.close();
                    store=new DbStore(app);
                    db=store.readable();
                }
                ResearchSchemaCoordinatorR926.StepResult result=ResearchSchemaCoordinatorR926.ensureOneStepResult(
                        store.coordinatorForResearchR952());
                assertTrue(result.status+" "+result.detail,result.enteredWriter);
                assertNull(result.status+" "+result.detail,result.cause);
                if(i+1<STEPS.length)assertFalse("premature READY before "+STEPS[i+1],result.ready);
                for(int j=0;j<STEPS.length;j++)
                    assertEquals(STEPS[j],before[j]+(j<=i?1:0),receipt(db,STEPS[j],j<=i));
                assertEquals(other,receipt(db,"R952_EXTENSION",true));
                assertEquals(seal,fingerprint(db,c));
            }
            assertTrue(ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),1));
        }finally{store.close();}
        DbStore reopened=new DbStore(app);
        try{
            assertTrue(ResearchSchemaCoordinatorR926.ensureToReady(reopened.coordinatorForResearchR952(),1));
            for(int i=0;i<STEPS.length;i++)assertEquals(before[i]+1,receipt(reopened.readable(),STEPS[i],true));
        }finally{reopened.close();}
    }
}
