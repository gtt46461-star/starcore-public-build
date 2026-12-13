package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GraphCaptureR24.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;

@RunWith(AndroidJUnit4.class)
public class GraphStudyR24AndroidTest {
    @Test public void originalEventsAndGatesForEachView()throws Exception{
        try(GraphCaptureR24 cap=new GraphCaptureR24()){
            for(String view:Arrays.asList("R11","R14","R18"))try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                if(view.equals("R11"))ConfirmationReadR24AndroidTest.evaluate(db);
                else if(view.equals("R14"))NeuralReadR24AndroidTest.setUp(db);
                else ExactGraphR24AndroidTest.setup(db,3);
                db.execSQL("PRAGMA query_only=ON");
                cap.observe(db,view);
            }
        }
    }
}
