package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class PointPublicationR24AndroidTest {
    static void stage(SQLiteDatabase db,String publication,int seq,int kind,String state,String reason,long pk,String part){
        db.execSQL("INSERT INTO r31_evolution_op VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{
                publication,seq,kind,state,reason,pk,part,pk,part});
    }
    @Test public void stagedKeysStayLocal(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_policy(policy_hash INTEGER,part TEXT,state TEXT,reason TEXT,PRIMARY KEY(policy_hash,part))");
            db.execSQL("CREATE TABLE r31_evolution_op(publication_id,op_seq,kind,a0,a1,a2,a3,key0,key1)");
            db.execSQL("CREATE INDEX staged_key ON r31_evolution_op(publication_id,kind,key0,key1,op_seq)");
            db.execSQL("INSERT INTO r27_policy VALUES(10,'a','TRIAL','first'),(10,'b','BORN','keep'),"+
                    "(11,'a','LIVE','certified'),(15,'a','TRIAL','other kind'),(21,'a','BORN','other publication')");
            stage(db,"one",0,2,"PENDING","one",10,"a");
            stage(db,"one",1,2,"ACTIVE","two",10,"a");
            stage(db,"one",2,2,"PENDING","bad",11,"a");
            stage(db,"one",3,1,"PENDING","bad",15,"a");
            stage(db,"two",4,2,"PENDING","bad",21,"a");
            stage(db,"one",5,2,"PENDING","absent",22,"absent");
            String original="UPDATE r27_policy SET state=?,reason=? WHERE policy_hash=? AND part=? AND state NOT IN ('LIVE')";
            String sql=new EvolutionPublicationSqlR31.Shape(db,original).compile("one",2);
            StringBuilder detail=new StringBuilder();
            try(Cursor c=db.rawQuery("EXPLAIN QUERY PLAN "+sql,null)){
                while(c.moveToNext())detail.append(c.getString(3)).append('\n');
            }
            assertTrue(detail.toString(),detail.toString().contains("SEARCH r27_policy")||
                    detail.toString().contains("SEARCH TABLE r27_policy"));
            db.execSQL(sql);
            try(Cursor c=db.rawQuery("SELECT state,reason FROM r27_policy ORDER BY policy_hash,part",null)){
                String[] reasons={"two","keep","certified","other kind","other publication"};
                for(int i=0;i<reasons.length;i++){
                    assertTrue(c.moveToNext());assertEquals(reasons[i],c.getString(1));
                    if(i==0)assertEquals("ACTIVE",c.getString(0));
                }
                assertFalse(c.moveToNext());
            }
            try(SQLiteDatabase checks=SQLiteDatabase.create(null)){
                R335EvolutionRetentionPublicationTest.verifyControlled(checks);
            }
        }
    }
}
