package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.*;
import static com.ethk3.novaonepro.r952.RuleSearchR24.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.number;

public final class RuleThreshold35Test {
    @Test public void sameGridDifferentMissingMaskGetsNoMechanismCredit()throws Exception{
        Design ratio=DESIGNS[7];
        var original=expand(ratio,0);var unstable=expand(ratio,170);
        assertEquals(witness(original),witness(unstable));
        assertTrue(original.evaluate(scalar(.125,true),scalar(1e-9,true)).present[0]);
        assertFalse(unstable.evaluate(scalar(.125,true),scalar(1e-9,true)).present[0]);
        File f=File.createTempFile("rule-threshold-x",".db");
        try{
            long base=0;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                db.beginTransaction();try{RuleStreamR24.install(db);db.setTransactionSuccessful();}finally{db.endTransaction();}
                for(long variant=0;variant<=170;variant++){
                    long t=61000*(variant+1);long served;int failures;
                    try(Cursor c=db.rawQuery("SELECT served,failures FROM "+PROGRESS+" WHERE mechanism=?",new String[]{ratio.mechanism})){
                        assertTrue(c.moveToFirst());served=c.getLong(0);failures=c.getInt(1);
                    }
                    var p=new Proposal(db,ratio,variant,served,failures,RuleReactionR24.next(db),"");
                    if(variant==170)base=number(db,"SELECT COUNT(*) FROM "+PROGRAM);
                    db.beginTransaction();
                    try{
                        String result=commit(db,p,t);
                        assertNotEquals("STALE_SELECTION",result);
                        if(variant==0)assertEquals("OPERATOR_READY",result);
                        if(variant==170){
                            System.out.println("SYNTHETIC_THRESHOLD VAR170 "+result+" same-36="+p.witness+" active-mask=1:0");
                            assertEquals("BOUNDARY_STABILITY_REVIEW",result);
                            assertEquals("STALE_SELECTION",commit(db,p,t));
                        }
                        db.setTransactionSuccessful();
                    }finally{db.endTransaction();}
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertEquals(base,number(db,"SELECT COUNT(*) FROM "+PROGRAM));
                assertEquals(0,number(db,"SELECT COUNT(*) FROM r24_rule_stream WHERE rule='"+unstable.id+"'"));
                String query="SELECT prior,mask_changes,numeric_changes,mask_hash,prior_mask,attempt,points FROM r35_rule_boundary WHERE mechanism=? AND variant=170";
                try(Cursor c=db.rawQuery(query,new String[]{ratio.mechanism})){
                    assertTrue(c.moveToFirst());assertEquals(original.id,c.getString(0));
                    assertTrue(c.getInt(1)>0);assertTrue(c.getInt(2)>=0);
                    assertNotEquals(c.getString(3),c.getString(4));assertEquals(unstable.id,c.getString(5));
                    assertTrue(c.getInt(6)>36);assertFalse(c.moveToNext());
                }
                var report=new java.util.LinkedHashMap<String,Object>();
                RuleTrialR24.report(db,report);
                assertTrue(report.get("operatorNumericalProbes").toString().contains("BOUNDARY_STABILITY_REVIEW"));
                assertTrue(report.get("operatorNumericalProbes").toString().contains(unstable.id));
                assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM r35_rule_boundary WHERE variant=170"));
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE r35_rule_boundary SET mask_changes=0"));
                assertThrows(RuntimeException.class,()->db.execSQL("INSERT OR REPLACE INTO r35_rule_boundary SELECT * FROM r35_rule_boundary"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void commutativeInputsStillMergeAndInactiveOrUnknownCannotEnter(){
        var a=new RuleProgramR24("L R ADD");var b=new RuleProgramR24("R L ADD");
        assertEquals(a.id,b.id);assertFalse(new RuleBoundaryR35(a,b).changed());
        var x=new RuleProgramR24("L R SAFE_DIVIDE");
        assertTrue(new RuleBoundaryR35(x,a).changed());
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24("L R CUSTOM"));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24("L R L L IF_GT"));
        assertThrows(IllegalArgumentException.class,()->witness(new RuleProgramR24("L R ADD L SUBTRACT")));
    }
}
