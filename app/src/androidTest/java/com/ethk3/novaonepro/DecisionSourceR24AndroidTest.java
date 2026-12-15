package com.ethk3.novaonepro;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.MainlineBridgeSU2;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public final class DecisionSourceR24AndroidTest {
    @Test public void eachOriginalSelectorModelCertificateAndChoiceAreIndependent(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE "+UnifiedResearchChoiceR932.TABLE+"(target_issue TEXT PRIMARY KEY,"+
                    "bundle_hash,consumer,candidate_id,certificate_hash,frozen_at)");
            String h=V51ChecksumEngine.sha256("owner");int n=0;
            for(String base:new String[]{"SU1-F-","R958-F-","R31-R27-","SU2-F-"}){
                String target="20261121010"+n++,id=base+h;
                assertNotNull(RealConsentR24.route(id));
                db.execSQL("INSERT INTO "+UnifiedResearchChoiceR932.TABLE+" VALUES(?,'b','INVENTED_ALGORITHM',?,'cert',21)",new Object[]{target,id});
                assertTrue(DecisionSourceR24.chosen(db,target,"b",id,"cert",19));
                assertFalse(DecisionSourceR24.chosen(db,target,"b",id,"cert",22));
                assertFalse(DecisionSourceR24.chosen(db,target,"other",id,"cert",19));
                for(int diff=0;diff<6;diff++){
                    var x=new MainlineBridgeSU2.ProjectionR30();
                    x.candidate=id;x.certificate="cert";x.modelHash="model";
                    x.modelAvailable=x.selectorConfirmed=x.certificateActive=true;
                    String requested=diff==1?"other":id,cert=diff==2?"other":"cert";
                    DecisionSourceR24.bind(x,requested,cert,diff==3?"other":"model",
                            diff==4?"other":"selector","selector",
                            DecisionSourceR24.chosen(db,target,diff==5?"other":"b",requested,cert,19));
                    assertEquals(diff!=1&&diff!=3,x.modelAvailable);
                    assertEquals(diff!=1&&diff!=2,x.certificateActive);
                    assertEquals(diff==0||diff==3,x.selectorConfirmed);
                }
            }
        }
    }
}
