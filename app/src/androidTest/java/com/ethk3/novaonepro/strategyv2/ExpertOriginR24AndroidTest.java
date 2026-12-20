package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Test-only library. No qualification, live observation or formal write. */
@RunWith(AndroidJUnit4.class)
public final class ExpertOriginR24AndroidTest {
    static final String DATA=StatsR27.sha256("R24_EXPERT_TEST_ONLY");
    static final int GEN=7;
    static SQLiteDatabase fresh(File f){
        SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        ExpertTraceR24.install(db);
        return db;
    }
    static File file()throws Exception{return File.createTempFile("expert-origin-",".db",
            androidx.test.core.app.ApplicationProvider.getApplicationContext().getCacheDir());}
    static PolicySpecR27 base(int j){
        return new PolicySpecR27(op("zscore",leaf("crosscond",j)),1,PolicySpecR27.Rule.ALWAYS,0,1,
                1,false,.01,0,IdeaFamilyR27.meta("I09","GENERATE",1,27,"controlled"));
    }
    static void store(SQLiteDatabase db,PolicySpecR27 p,int generation){
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,generation,"",DATA,"ACTIVE","CONTROL",1,1});
    }
    static ExpertProposalsR27.Proposal make(String expert,PolicySpecR27 champion,PolicySpecR27 legacy){
        IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.generation=GEN;c.champion=champion;
        if(legacy!=null)c.legacySeeds=Collections.singletonList(legacy);
        ExpertProposalsR27.Proposal p=ExpertProposalsR27.propose(expert,c,new StatsR27.SplitMix(107)).get(0);
        assertNotNull(p.spec);return p;
    }
    static void attach(SQLiteDatabase db,ExpertProposalsR27.Proposal p,int draw)throws Exception{
        StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink("EXPERT_ORIGIN_1","TEST");
        String ticket=ExpertTraceR24.issue(p,DATA,GEN,draw,0,null);
        sink.expert(p,GEN);
        store(db,p.spec,GEN);
        for(String parent:p.spec.meta.parents)sink.lineage(p.spec.policyHash(),parent,
                EvolutionLoopR27.role(p.spec.meta.operator),p.spec.meta.operator,GEN);
        ExpertTraceR24.gate(sink.batch,ticket,DATA,GEN,p.spec.policyHash(),"BORN","TEST_ONLY",888L);
        apply(db,sink.batch);
    }
    static Map<?,?> read(SQLiteDatabase db,String id,String status){
        Map<String,Object> frame=new LinkedHashMap<>();
        ExpertPageR24.page(db,frame,id,0,16);
        List<?> rows=(List<?>)frame.get("sourceRecords");
        assertEquals(1,rows.size());
        Map<?,?> r=(Map<?,?>)rows.get(0);assertEquals(status,r.get("audit"));return r;
    }
    @Test public void coldStartAndSeedReopenWithoutInventingParentPairs()throws Exception{
        File f=file();
        try{
            PolicySpecR27 draft,legacy=base(5);
            try(SQLiteDatabase db=fresh(f)){
                var a=make("E03",null,null);draft=a.spec;
                attach(db,a,0);attach(db,make("E02",base(9),legacy),1);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READWRITE)){
                assertEquals(0,android.database.DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r27_lineage",null));
                read(db,draft.policyHash(),"VERIFIED_DRAFT_WITHOUT_PAIR");
                read(db,legacy.policyHash(),"VERIFIED_IMPORT_WITHOUT_PAIR");
                db.execSQL("INSERT INTO r27_lineage(child_hash,parent_hash,role,operator,generation,created_at) "+
                        "VALUES(?,?,'EXPERT_PARENT','EXPERT_PROPOSAL',7,9)",new Object[]{draft.policyHash(),legacy.policyHash()});
                read(db,draft.policyHash(),"LINEAGE_CHANGED");
                db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",
                        new Object[]{"{\"schema\":\""+PolicySpecR27.SCHEMA+"\"}",draft.policyHash()});
                read(db,draft.policyHash(),"INVALID_ORIGINAL");
                read(db,legacy.policyHash(),"VERIFIED_IMPORT_WITHOUT_PAIR");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void realParentSurvivesSuccessionAndMetadataSubstitutionIsRefused()throws Exception{
        File f=file();
        try(SQLiteDatabase db=fresh(f)){
            PolicySpecR27 parent=base(4);store(db,parent,1);
            var p=make("E05",parent,null);
            attach(db,p,1);String child=p.spec.policyHash();
            assertEquals(parent.policyHash(),read(db,child,"ORIGINAL_PAIR").get("parentHash"));
            StoreR27.EvolutionSink sink=new StoreR27.EvolutionSink("EXPERT_ORIGIN_1","TEST");
            sink.lineage(child,base(2).policyHash(),"CHAMPION_FROZEN_FOR_CONFIRMATION","SUCCESSION",GEN);
            apply(db,sink.batch);
            assertEquals(parent.policyHash(),read(db,child,"ORIGINAL_PAIR").get("parentHash"));
            db.execSQL("UPDATE r27_lineage SET role='PARENT' WHERE operator='EXPERT_PROPOSAL'");
            read(db,child,"LINEAGE_CHANGED");
            PolicySpecR27 fake=p.spec.withMeta(IdeaFamilyR27.meta("EXPERT:E05","EXPERT_PROPOSAL",GEN,1,"altered"));
            assertEquals(child,fake.policyHash());
            db.execSQL("UPDATE r27_policy SET spec_json=? WHERE policy_hash=?",new Object[]{fake.fullJson(),child});
            read(db,child,"EXPERT_ORIGIN_CHANGED");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void fusionNeedsAllParentsAndCannotEarnSingleParentCredit()throws Exception{
        File f=file();
        try(SQLiteDatabase db=fresh(f)){
            PolicySpecR27 a=base(2),b=base(3),c=base(4);
            List<String> parents=Arrays.asList(a.policyHash(),b.policyHash(),c.policyHash());
            PolicySpecR27 child=a.withAst(op("add",a.ast,op("add",b.ast,c.ast)),
                    new PolicySpecR27.Meta("EXPERT:E10","EXPERT_PROPOSAL",parents,GEN,3,"multi-source"));
            ExpertProposalsR27.Proposal p=new ExpertProposalsR27.Proposal("E10","cluster","join","replace","test","loss",child);
            p.sourceInputs=ExpertOriginR24.inputs(p,child,new IdeaFamilyR27.Context());
            attach(db,p,0);store(db,a,1);store(db,b,2);
            read(db,child.policyHash(),"PARENT_UNAVAILABLE");
            store(db,c,3);
            Map<?,?> r=read(db,child.policyHash(),"VERIFIED_FUSION_REQUIRES_JOINT_STUDY");
            assertEquals(parents,r.get("parentsR24"));assertEquals(3,((List<?>)r.get("actualParents")).size());
            assertNull(r.get("parentHash"));
            db.execSQL("DELETE FROM r27_lineage WHERE parent_hash=?",new Object[]{b.policyHash()});
            read(db,child.policyHash(),"WAITING_LINEAGE");
            db.execSQL("UPDATE r27_lineage SET parent_hash=? WHERE parent_hash=?",new Object[]{base(7).policyHash(),a.policyHash()});
            read(db,child.policyHash(),"LINEAGE_CHANGED");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
