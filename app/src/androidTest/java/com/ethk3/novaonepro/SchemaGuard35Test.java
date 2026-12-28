package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercise the actual pre-commit schema reader without touching an installed schema. */
public class SchemaGuard35Test {
    private static final String[][] NONE=new String[0][];
    private static void check(SQLiteDatabase db,String[][] tables,String[][] others){
        DatabaseCoordinator.requireSchemaObjectsR31(db,"R35_GUARD",tables,others);
    }
    private static void missing(SQLiteDatabase db,String[][] tables,String[][] others,String detail){
        try {
            check(db,tables,others);
            fail("Accepted "+detail);
        } catch (DatabaseCoordinator.SchemaPendingR31 refusal) {
            assertEquals("SCHEMA_PENDING:R35_GUARD:"+detail,refusal.getMessage());
            assertEquals("NOT_SUBMITTED",refusal.commitOutcomeName());
        }
    }

    @Test public void aRecreatedTableAndRolledBackChangeCannotReuseEarlierColumns(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)) {
            String[][] relations={{"locked","issue,position,rank"},{"backup","_stamp,proof"},
                    {"locked","position,position"}};
            String[][] objects={{"view","audit_view"},{"index","idx_position"},{"trigger","audit_insert"}};
            db.execSQL("CREATE TABLE locked(issue,position,rank)");
            db.execSQL("CREATE TABLE backup(_stamp,proof)");
            db.execSQL("CREATE VIEW audit_view AS SELECT issue FROM locked");
            db.execSQL("CREATE INDEX idx_position ON locked(position)");
            db.execSQL("CREATE TRIGGER audit_insert AFTER INSERT ON locked BEGIN SELECT 1; END");
            check(db,relations,objects);
            db.beginTransaction();
            try {
                db.execSQL("DROP TABLE backup");
                db.execSQL("CREATE TABLE backup(_stamp,Proof,\"x,proof,y\")");
                missing(db,relations,objects,"MISSING_COLUMN:backup:proof");
            } finally {db.endTransaction();}
            check(db,relations,objects);
            db.execSQL("DROP TRIGGER audit_insert");
            missing(db,relations,objects,"MISSING_OR_WRONG_OBJECT:audit_insert");
            missing(db,new String[][]{{"audit_view","issue"}},NONE,"MISSING_OR_WRONG_OBJECT:audit_view");
            check(db,new String[][]{{"locked",""}},new String[][]{{"view","audit_view"}});
        }
    }
    @Test public void identifierAndObjectChecksDoNotDependOnColumnListOrder(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE entry(id INTEGER PRIMARY KEY,\"select\",\"alpha,beta\",mixedCase)");
            check(db,new String[][]{{"entry","select,id,mixedCase"}},NONE);
            missing(db,new String[][]{{"entry","beta"}},NONE,"MISSING_COLUMN:entry:beta");
            missing(db,new String[][]{{"entry","mixedcase"}},NONE,"MISSING_COLUMN:entry:mixedcase");
            missing(db,new String[][]{{"entry","missing"},{"absent","bad-name"}},NONE,
                    "MISSING_OR_WRONG_OBJECT:absent");
            for(String key:new String[]{"1column","not-ok","x y","id;","id,,a","非ASCII"}){
                try{
                    check(db,new String[][]{{"entry",key}},NONE);
                    fail("identifier "+key);
                }catch(IllegalArgumentException expected){
                    assertEquals("R31_SCHEMA_IDENTIFIER",expected.getMessage());
                }
            }
        }
    }
    @Test public void sameLargeGuardBothInsideAndOutsideAnUncommittedTransaction(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String[][] tables=new String[18][2];
            StringBuilder names=new StringBuilder("issue");
            for(int j=1;j<=24;j++)names.append(",f").append(j);
            for(int i=0;i<tables.length;i++){
                tables[i][0]="guard_"+i;
                tables[i][1]=names.toString();
                db.execSQL("CREATE TABLE "+tables[i][0]+"("+tables[i][1]+")");
            }
            for(int i=0;i<3;i++)check(db,tables,NONE);
            long[] runs=new long[9];
            db.beginTransaction();
            try{
                for(int i=0;i<runs.length;i++){
                    long start=System.nanoTime();
                    check(db,tables,NONE);
                    runs[i]=System.nanoTime()-start;
                }
            }finally{db.endTransaction();}
            Arrays.sort(runs);
            System.out.println("R35_GUARD_18x25 api="+android.os.Build.VERSION.SDK_INT+" medianNs="+runs[4]+" all="+Arrays.toString(runs));
            tables[17][1]+=",authorization";
            missing(db,tables,NONE,"MISSING_COLUMN:guard_17:authorization");
        }
    }
    @Test public void actualPredictionRepositoryRejectsAnAbsentIndexAndReopensReadOnly() throws Exception {
        File file=File.createTempFile("guard35-", ".db");
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                V51Repository.ensure(db);
                V51Repository.requireBusinessSchemaR31(db,"R35_PREDICTION");
                db.beginTransaction();
                try{
                    db.execSQL("DROP INDEX uq_v51_issue_game_target");
                    try{
                        V51Repository.requireBusinessSchemaR31(db,"R35_PREDICTION");
                        fail("authorization was checked against an incomplete schema");
                    }catch(DatabaseCoordinator.SchemaPendingR31 refusal){
                        assertEquals("SCHEMA_PENDING:R35_PREDICTION:MISSING_OR_WRONG_OBJECT:uq_v51_issue_game_target",
                                refusal.getMessage());
                    }
                }finally{db.endTransaction();}
                V51Repository.requireBusinessSchemaR31(db,"R35_PREDICTION");
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                V51Repository.requireBusinessSchemaR31(db,"R35_PREDICTION");
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
