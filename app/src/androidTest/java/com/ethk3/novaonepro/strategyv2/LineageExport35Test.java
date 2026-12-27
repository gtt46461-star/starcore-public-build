package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.LineageReviewR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageReviewR24AndroidTest.*;

/** Controlled future calendar only. The outcome is not a certificate. */
public final class LineageExport35Test {
    static Map<?,?> read(File file)throws Exception{
        try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            var input=ReportSnapshotR30.capture(db,null,null,x->null);
            var chapters=ReportR29.fromSnapshotR30(input);
            var result=(Map<?,?>)chapters.get(9).get("ablationEvidence");
            assertNotNull(result);
            String report=JsonR27.write(ReportR29.document(chapters));
            assertTrue(report.contains("ablationEvidence"));
            var panel=(Map<?,?>)result.get(LineageReportR35.PANEL);
            if(panel.get("proof")!=null)assertTrue(report.contains((String)panel.get("proof")));
            CardReport35Test.verifyLegacyReport(db,(String)(panel.get("proof")!=null?panel.get("proof"):panel.get("state")),true);
            return result;
        }
    }
    @Test public void paidFailureRemainsVisible()throws Exception{verify("uncalibrated","NO_UPGRADE");}
    @Test public void positiveComparisonLosesEffectAfterCorrection()throws Exception{verify("ok",PASS);}
    static void verify(String profile,String decision)throws Exception{
        File file=File.createTempFile("lineage-report-",".db");
        try{
            String proof;
            Window w;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                w=isolated(db);CardReport35Test.createLegacyTables(db);
                finish(db,w,profile);
                long firstPage=number(db,"SELECT observed_at FROM "+PAGE);
                for(int i=1;i<PAGES;i++)RetainedSettlementR24AndroidTest.apply(db,step(db,Math.max(firstPage,System.currentTimeMillis())),true);
                // The shared fixture sets page one five seconds ahead. Allow
                // wall time to reach it before making an actual export.
                long gap=firstPage-System.currentTimeMillis();
                if(gap>0){assertTrue(gap<=5000);Thread.sleep(gap+1);}
                RetainedSettlementR24AndroidTest.apply(db,step(db,System.currentTimeMillis()),true);
                assertEquals(decision,text(db,"SELECT decision FROM "+CLOSED));
                proof=text(db,"SELECT proof FROM "+CLOSED);
            }
            var ablation=read(file);
            System.out.println("CONTROLLED_CLOSED="+decision+" REPORTED="+ablation.get("q06Status"));
            assertEquals(decision,ablation.get("q06Status"));
            var panel=(Map<?,?>)ablation.get("pairedLineageR35");
            assertEquals(proof,panel.get("proof"));
            assertEquals(false,panel.get("canIssueCertificate"));
            var details=(Map<?,?>)panel.get("details");
            assertEquals(PASS.equals(decision),details.get("genealogicalImprovementVerified"));
            assertEquals(!PASS.equals(decision),JsonR27.write(panel).contains("CHILD_CALIBRATION"));
            assertEquals(8,((Map<?,?>)details.get("comparisons")).size());
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(1,number(db,"SELECT count(*) FROM "+CLOSED));
                assertEquals("FIXED_READ_CLOCK_REQUIRED",LineageReportR35.capture(db,now(),false,null).get("reason"));
                assertEquals("AFTER_REPORT_CLOCK",LineageReportR35.capture(db,w.at,true,null).get("reason"));
                db.execSQL("UPDATE r27_live_frozen SET hit=1-hit WHERE policy_hash=? AND target_ordinal=?",
                        new Object[]{w.ids()[0],w.to});
            }
            assertEquals("SOURCE_CHANGED",read(file).get("q06Status"));
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals(proof,text(db,"SELECT proof FROM "+CLOSED));
                assertEquals(0,number(db,"SELECT count(*) FROM r27_certificate"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
