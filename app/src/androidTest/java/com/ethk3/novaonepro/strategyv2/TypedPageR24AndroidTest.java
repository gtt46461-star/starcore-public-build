package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DbStore;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TypedPageR24AndroidTest {
    private static final String TARGET=StatsR27.sha256("later unrelated fixture");
    private static final String TABLE=AtomPublicationStoreR31.RULES_R342;
    private static void malformed(SQLiteDatabase db,String id,long timestamp){
        db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{id,StatsR27.sha256("shape"),
                StatsR27.sha256("development"),9,FrozenConfirmationR30.currentSemantics(),30,50,"{}",timestamp});
    }
    private static TypedRulePageR17 read(SQLiteDatabase db,String cursor){
        return AtomPublicationStoreR31.readRulesR342(db,TARGET,5,2000,3000,cursor);
    }
    @Test public void tiesDeferredInsertInterruptedScanAndScopeChange()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("rule-page",".db",app.getCacheDir());
        try {
            String cursor;
            Set<String> seen=new HashSet<>();
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String ddl:AtomPublicationStoreR31.ruleDdlR342())db.execSQL(ddl);
                for(int i=0;i<13;i++)malformed(db,StatsR27.sha256("rule "+i),700L);
                TypedRulePageR17 page=read(db,null);
                assertNotNull(page);assertNull(page.selected);assertEquals(4,page.attempts.size());
                cursor=page.next();seen.addAll(page.attempts.keySet());
                assertEquals(cursor,read(db,null).next()); // publication rolled back, catalog unchanged
                malformed(db,StatsR27.sha256("new"),699L);
                TypedRulePageR17 fresh=read(db,null);
                // A fresh pass must freeze a different rowid bound after the catalog grows.
                assertNotEquals(cursor,fresh.next());
                assertEquals(page.attempts,fresh.attempts);
                assertEquals(fresh.next(),read(db,cursor+"x").next());
                assertEquals(page.attempts,AtomPublicationStoreR31.readRulesR342(db,TARGET,6,2000,3000,cursor).attempts);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                for(int expected:new int[]{4,4,1}){
                    TypedRulePageR17 page=read(db,cursor);
                    assertEquals(0,page.turn());assertNull(page.selected);
                    assertEquals(expected,page.attempts.size());
                    for(Map.Entry<String,String> e:page.attempts.entrySet()){
                        assertTrue(seen.add(e.getKey()));assertEquals("BAD_TYPED_RULE_PAYLOAD",e.getValue());
                    }
                    cursor=page.next();
                }
                assertEquals(13,seen.size());assertFalse(seen.contains(StatsR27.sha256("new")));
                Set<String> second=new HashSet<>();
                for(int i=0;i<4;i++){
                    TypedRulePageR17 next=read(db,cursor);assertEquals(1,next.turn());
                    for(String key:next.attempts.keySet())assertTrue(second.add(key));
                    cursor=next.next();
                }
                assertEquals(14,second.size());assertTrue(second.containsAll(seen));assertTrue(second.contains(StatsR27.sha256("new")));
            }
        } finally {SQLiteDatabase.deleteDatabase(file);}
    }
    /** Called after the existing donor test has pinned and scored both development parents. */
    static void verifyRealSelection(DbStore store,TypedGenerationRuleR342 rule) {
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_TYPED_SELECTION",db->{
            for(int i=0;i<4;i++)malformed(db,StatsR27.sha256("bad "+i),701L);
            db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{rule.ruleId,rule.shapeHash,rule.dataset,
                    rule.revision,rule.abi,rule.from,rule.through,rule.encodeCanonical(),700L});
            return 0;
        });
        long start=rule.through+1;
        SQLiteDatabase db=store.readable();
        TypedRulePageR17 page=AtomPublicationStoreR31.readRulesR342(db,TARGET,5,start,start+1000,null);
        assertNotNull(page);assertNull(page.selected);assertEquals(4,page.attempts.size());
        TypedRulePageR17 resumed=AtomPublicationStoreR31.readRulesR342(db,TARGET,5,start,start+1000,page.next());
        assertNotNull(resumed);assertNotNull(resumed.selected);assertEquals(rule.ruleId,resumed.selected.ruleId);
        List<PolicySpecR27> children=resumed.selected.instantiate(TARGET,start,start+1000,4,resumed.turn());
        assertEquals(2,children.size());
        for(PolicySpecR27 child:children)assertTrue(BirthGateR27.candidateContract(child).ok);
        assertNotEquals(FormulaIdentityR341.structure(children.get(0)),FormulaIdentityR341.structure(children.get(1)));
        TypedRulePageR17 wrong=AtomPublicationStoreR31.readRulesR342(db,rule.dataset,5,start,start+1000,null);
        assertTrue(wrong==null||wrong.selected==null);
    }
}
