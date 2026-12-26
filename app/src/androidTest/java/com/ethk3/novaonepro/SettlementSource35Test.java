package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static org.junit.Assert.*;

public final class SettlementSource35Test {
    static final String R=DrawDependencyInputCP12.TABLE;
    static final String NOTHING="0000000000000000000000000000000000000000000000000000000000000000";
    static final String COLUMNS="_id,issue,open_time,fetch_time,source_line,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty,"
            +"dirty_reason,first_seen_at,draw_hash_version,draw_hash_v2";
    static void fixture(SQLiteDatabase db){
        schema(db);
        tx(db,()->{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            DrawDependencyInputCP12.schemaWithinMigration(db);
        });
    }
    static void retain(SQLiteDatabase db,String issue,boolean valid){
        String hash=valid?DrawDependencyInputCP12.originalsR24(db,Collections.singleton(issue)).get(issue).hash:NOTHING;
        db.execSQL("INSERT INTO "+R+" SELECT "+COLUMNS+",?,? FROM draws WHERE issue=?",new Object[]{hash,P,issue});
    }
    static void check(SQLiteDatabase db,Models.Draw d){
        tx(db,()->SettlementTaskStoreR36.requireSourceAtSettlement(db,d,DrawHashR36.sha256V2(d)));
    }
    @Test public void sourceAndRetainedBytesMustAgreeEvenWhenTheHotViewHidesOne(){
        List<String> accepted=new ArrayList<>();
        for(String invalid:new String[]{"badArchive","overlap","source","canonical","disputed","timestamp","coerced","overflow","dirty","missing"}){
            try(var db=SQLiteDatabase.create(null)){
                fixture(db);
                Models.Draw d=rows(BASE,1).get(0);tx(db,()->add(db,d,true));check(db,d);
                tx(db,()->{
                    switch(invalid){
                        case "badArchive":retain(db,BASE,false);db.execSQL("DELETE FROM draws");break;
                        case "overlap":retain(db,BASE,true);db.execSQL("UPDATE draws SET fetch_time=fetch_time+1");break;
                        case "source":db.execSQL("UPDATE draws SET draw_hash_v2='changed'");break;
                        case "canonical":db.execSQL("UPDATE "+C+" SET canonical_draw_hash='different'");break;
                        case "disputed":db.execSQL("UPDATE "+C+" SET conflict_count=1");break;
                        case "timestamp":db.execSQL("UPDATE draws SET first_seen_at=0");break;
                        case "coerced":db.execSQL("UPDATE draws SET n1='1'");break;
                        case "overflow":db.execSQL("UPDATE draws SET n1=4294967297");break;
                        case "dirty":db.execSQL("UPDATE draws SET dirty=1");break;
                        case "missing":db.execSQL("DELETE FROM draws");break;
                    }
                });
                try{check(db,d);accepted.add(invalid);}
                catch(SettlementTaskStoreR36.MissingSettlementInput expected){assertTrue(expected.getMessage().startsWith("R344_DRAW_SOURCE_"));}
            }
        }
        System.out.println("SYNTHETIC settlement admitted conflicts="+accepted);
        assertEquals(Collections.emptyList(),accepted);
    }
    @Test public void exactRetainedDrawSurvivesReopenAndDuplicateLookup()throws Exception{
        File file=File.createTempFile("source-settlement",".db");
        Models.Draw d=rows(BASE,1).get(0);
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                fixture(db);tx(db,()->add(db,d,true));check(db,d);
                tx(db,()->retain(db,BASE,true));check(db,d);
                tx(db,()->db.execSQL("DELETE FROM draws"));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                check(db,d);check(db,d);
                int x=d.numbers[0];d.numbers[0]=d.numbers[1];d.numbers[1]=x;
                assertThrows(SettlementTaskStoreR36.MissingSettlementInput.class,()->check(db,d));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
