package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.LineageReviewR24AndroidTest.*;

/** Keep the old 0.51 vs 90% controlled case as a negative regression. */
public final class LineageRisk35Test {
    @Test public void simultaneousOverconfidentOrUnderconfidentPredictionsCannotProveAnUpgrade()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var w=isolated(db);
            finish(db,w,"uncalibrated");
            String decision;
            try{
                var doc=adjudicate(db,w,"NO_UPGRADE");
                assertEquals(false,doc.get("eligibleForQ06"));
                assertEquals(false,doc.get("genealogicalImprovementVerified"));
                assertTrue(JsonR27.write(doc).contains("CHILD_CALIBRATION"));
            }finally{
                decision=text(db,"SELECT decision FROM "+CLOSED);
                System.out.println("SYNTHETIC_Q06 frozenK3=.51 actual=.90 decision="+decision);
            }
            assertEquals(1,number(db,"SELECT count(*) FROM "+CLOSED));
        }
    }
}
