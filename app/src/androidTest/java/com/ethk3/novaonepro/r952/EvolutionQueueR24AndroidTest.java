package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class EvolutionQueueR24AndroidTest {
    private static String add(SQLiteDatabase db,String owner,int step,String operator,String ref){
        db.execSQL("INSERT INTO research_action_v2 VALUES (?,?)",new Object[]{ref,operator});
        return ResearchTaskQueueR967.enqueue(db,"RESEARCH_ACTION",owner,issue(step),ref,sha(ref),ref);
    }
    @Test public void skipBlockedPrefixAndNeverClaimCreator(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            tx(db,()->{
                ResearchTaskQueueR967.schema(db);
                db.execSQL("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,operator)");
                db.execSQL("CREATE TABLE research_family_creation_cp12(action_id TEXT PRIMARY KEY)");
                for(int i=0;i<40;i++){
                    String owner="blocked-"+i;
                    add(db,owner,0,"CREATE","prev"+i);
                    add(db,owner,1,"FEATURE_ADD","later"+i);
                }
                add(db,"same",2,"CREATE","create");
                add(db,"same",2,"FEATURE_ADD","foundation");
                db.execSQL("INSERT INTO research_family_creation_cp12 VALUES ('foundation')");
                String eligible=add(db,"same",2,"FEATURE_DROP","go");
                db.execSQL("UPDATE "+ResearchTaskQueueR967.TABLE+" SET updated_at=1 WHERE authority_ref<>'go'");
                Lease l=ResearchTaskQueueR967.claimEvolutionR24(db,System.currentTimeMillis());
                assertNotNull(l);assertEquals(eligible,l.id);assertEquals("go",l.authorityRef);
                ResearchTaskQueueR967.complete(db,l,sha("done"));
                assertNull(ResearchTaskQueueR967.claimEvolutionR24(db,System.currentTimeMillis()));
                assertEquals("82",value(db,"SELECT count(*) FROM "+ResearchTaskQueueR967.TABLE+
                        " WHERE status='PENDING' AND generation=0 AND attempt_count=0"));
            });
        }
    }
}
