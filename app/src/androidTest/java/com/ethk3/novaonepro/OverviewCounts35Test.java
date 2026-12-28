package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.io.File;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

/** Assert the actual SQL over a reopened private db, including NULL and unclassified rows. */
public final class OverviewCounts35Test {
    private static final String ALG=DbHelper.TABLE_R908_ALGORITHM_GENOME;
    private static final String ASSET=AssetGenesisEngineR915.TABLE_ASSET_GENOME;
    private static final String CERT=AssetGenesisEngineR915.TABLE_ASSET_CERTIFICATE;
    private static final String FORMULA=DbHelper.TABLE_R906_RESEARCH_ASSET;
    private static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final String POST=LegacyPredrawContextBridgeR915.POST_TABLE;
    private static final String QUEUE=DbHelper.TABLE_R815_RESEARCH_QUEUE;
    private static final String[] PREDRAWS={DbHelper.TABLE_R908_ALGORITHM_PREDRAW,
            AssetGenesisEngineR915.TABLE_ASSET_FREEZE,DbHelper.TABLE_R817_RESEARCH_PREDRAW};

    private static void fill(File file,boolean populated,boolean missingQueue){
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT)");
            for(String name:new String[]{ALG,ASSET,CERT})db.execSQL("CREATE TABLE "+name+"(status TEXT)");
            for(String name:PREDRAWS)db.execSQL("CREATE TABLE "+name+"(hit_label INTEGER)");
            db.execSQL("CREATE TABLE "+FORMULA+"(runtime_executable INTEGER)");
            db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT,status TEXT)");
            db.execSQL("CREATE TABLE "+POST+"(target_issue TEXT)");
            if(!missingQueue)db.execSQL("CREATE TABLE "+QUEUE+"(state TEXT)");
            if(!populated)return;
            db.execSQL("INSERT INTO "+ALG+" VALUES('CHALLENGER_FUTURE_OOS'),('PRUNED_X'),('REJECTED'),"
                    +"('REVOKED_1'),('PAUSED_CAPACITY_R912'),('WAIT'),(NULL)");
            db.execSQL("INSERT INTO "+ASSET+" VALUES('ACTIVE'),('PAUSED_CAPACITY_R912'),('PRUNED_X'),(NULL)");
            db.execSQL("INSERT INTO "+CERT+" VALUES('ACTIVE'),('EXPIRED')");
            for(int i=0;i<PREDRAWS.length;i++){
                db.execSQL("INSERT INTO "+PREDRAWS[i]+" VALUES(-1),(1),(0),(NULL),(2)");
                for(int j=0;j<i;j++)db.execSQL("INSERT INTO "+PREDRAWS[i]+" VALUES(-1),(0)");
            }
            db.execSQL("INSERT INTO "+FORMULA+" VALUES(1),(0),(1),(NULL)");
            db.execSQL("INSERT INTO "+TASK+" VALUES('1',?),('2',?),('3','RUNNING')",
                    new Object[]{SettlementTaskStoreR36.COMPLETED,SettlementTaskStoreR36.COMPLETED});
            db.execSQL("INSERT INTO "+POST+" VALUES('1'),('4')");
            db.execSQL("INSERT INTO "+QUEUE+" VALUES('PENDING'),('RETRY_WAIT'),('RUNNING'),('FAILED'),('DONE')");
            char[] text=new char[8192];Arrays.fill(text,'界');
            db.execSQL("INSERT INTO app_state VALUES('normal','步骤'),('empty',''),('null',NULL),"
                    +"('exact',?),('over',?)",new Object[]{new String(new char[16384]).replace((char)0,'a'),new String(text)});
        }
    }

    private static ReportReadContextCP4 open(SQLiteDatabase db,File f,CancellationSignal cancel)throws Exception{
        return new ReportReadContextCP4(db,"overview",ReportArchiveCP4.hash(f),12345L,
                new ReportReadContextCP4.RuntimeObservationCP4("{}"),new ReportReadContextCP4.SourceManifestCP4("{}"),
                cancel,3L<<20);
    }
    private static void expect(Cursor c,String column,int count){
        int index=c.getColumnIndexOrThrow(column);
        assertEquals(column,Cursor.FIELD_TYPE_INTEGER,c.getType(index));
        assertEquals(column,count,c.getInt(index));
    }

    @Test public void independentDenominatorsAndReopen()throws Exception{
        File dir=ReportCustody35Test.home(),file=new File(dir,"snapshot.db");
        try{
            fill(file,true,false);
            String hash=ReportArchiveCP4.hash(file);
            for(int attempt=0;attempt<2;attempt++){
                var cancel=new CancellationSignal();
                try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                    var context=open(db,file,cancel);var c=UnifiedSoftwareStatusR923.overviewCountsR35(context)){
                    assertTrue(c.moveToFirst());
                    assertEquals(21,c.getColumnCount());
                    expect(c,"algorithmTotal",7);expect(c,"algorithmActive",2);expect(c,"algorithmArchive",3);
                    expect(c,"algorithmPaused",1);expect(c,"algorithmCertified",1);
                    expect(c,"assetTotal",4);expect(c,"assetActive",2);expect(c,"assetArchive",1);expect(c,"assetCertified",1);
                    expect(c,"formulaTotal",4);expect(c,"formulaExecutable",2);
                    int i=1;
                    for(String domain:new String[]{"algorithm","asset","formula"}){
                        expect(c,domain+"Pending",i);expect(c,domain+"Settled",i+1);i++;
                    }
                    expect(c,"feedbackPending",1);expect(c,"feedbackSettled",2);
                    expect(c,"researchQueuePending",3);expect(c,"researchQueueFailed",1);
                    assertFalse(c.moveToNext());
                    context.readOverviewStateR35("normal","empty","absent","null","over","exact");
                    assertEquals("missing",context.state("absent","missing"));
                    assertEquals("different",context.state("absent","different"));
                    assertThrows(IllegalArgumentException.class,()->context.readOverviewStateR35(new String[65]));
                    assertEquals("步骤",context.state("normal","missing"));
                    assertEquals("",context.state("empty","missing"));
                    assertEquals(16384,context.state("exact","missing").length());
                    for(String bad:new String[]{"over","null"}){
                        var error=assertThrows(ReportReadContextCP4.ReportReadFailureCP4.class,()->context.state(bad,"missing"));
                        assertEquals("REPORT_VALUE_REQUIRES_RAW_REFERENCE",error.getMessage());
                    }
                    cancel.cancel();
                    assertThrows(ReportReadContextCP4.ReportReadFailureCP4.class,()->context.readOverviewStateR35("normal"));
                    assertThrows(ReportReadContextCP4.ReportReadFailureCP4.class,()->context.state("normal","missing"));
                    assertThrows(ReportReadContextCP4.ReportReadFailureCP4.class,
                            ()->UnifiedSoftwareStatusR923.overviewCountsR35(context));
                }
                assertEquals(hash,ReportArchiveCP4.hash(file));
            }
        }finally{ReportBudgetSU2.deleteTree(dir);}
    }

    @Test public void emptyHasOneZeroRowMissingTableMustFail()throws Exception{
        for(boolean missing:new boolean[]{false,true}){
            File dir=ReportCustody35Test.home(),file=new File(dir,"snapshot.db");
            try{
                fill(file,false,missing);
                try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                    var context=open(db,file,new CancellationSignal())){
                    if(missing){
                        assertThrows(RuntimeException.class,()->{
                            try(var c=UnifiedSoftwareStatusR923.overviewCountsR35(context)){c.moveToFirst();}
                        });
                    }else try(var c=UnifiedSoftwareStatusR923.overviewCountsR35(context)){
                        assertTrue(c.moveToFirst());assertEquals(21,c.getColumnCount());
                        for(int i=0;i<c.getColumnCount();i++){assertFalse(c.isNull(i));assertEquals(0,c.getInt(i));}
                        assertFalse(c.moveToNext());
                    }
                }
            }finally{ReportBudgetSU2.deleteTree(dir);}
        }
    }

    @Test public void filterUnrelatedSchemaWithoutLosingViewsOrUnknownValues()throws Exception{
        File dir=ReportCustody35Test.home(),file=new File(dir,"snapshot.db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("CREATE TABLE "+DbHelper.TABLE_DRAWS+"(issue TEXT,dirty INTEGER)");
                db.execSQL("INSERT INTO "+DbHelper.TABLE_DRAWS+" VALUES('001',0),('002',0),('003',1)");
                db.execSQL("CREATE TABLE "+ResearchGatePlanR967.PLAN+"(id INTEGER)");
                db.execSQL("INSERT INTO "+ResearchGatePlanR967.PLAN+" VALUES(4),(9)");
                db.execSQL("CREATE VIEW "+ResearchGatePlanR967.POLICY+" AS SELECT id FROM "
                        +ResearchGatePlanR967.PLAN+" WHERE id=4");
                for(int i=0;i<70;i++)db.execSQL("CREATE TABLE unrelated_"+i+"(id INTEGER)");
            }
            String hash=ReportArchiveCP4.hash(file);
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                var context=open(db,file,new CancellationSignal())){
                var original=ResearchFunnelR967.capture(db);
                var actual=ResearchFunnelR967.captureSnapshotCP4(context,context);
                assertEquals("",original.error);
                assertEquals("",actual.error);
                assertEquals(original.values,actual.values);
                assertEquals(original.sql,actual.sql);
                assertEquals("002",actual.drawWatermark);
                assertEquals(Long.valueOf(2),actual.values.get("immutable_formal_plans"));
                assertEquals(Long.valueOf(1),actual.values.get("immutable_gate_policies"));
                assertTrue(actual.values.containsKey("sealed_future"));
                assertNull(actual.values.get("sealed_future"));
            }
            assertEquals(hash,ReportArchiveCP4.hash(file));
        }finally{ReportBudgetSU2.deleteTree(dir);}
    }
}
