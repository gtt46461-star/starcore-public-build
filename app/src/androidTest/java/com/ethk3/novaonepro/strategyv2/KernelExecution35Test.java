package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.KernelLedgerR35;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.KernelReplay35Test.*;
import static com.ethk3.novaonepro.KernelLedgerR35.*;

public final class KernelExecution35Test {
    static String scalar(SQLiteDatabase db,String query){
        try(Cursor c=db.rawQuery(query,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    static File temp()throws IOException{
        android.content.Context ctx=ApplicationProvider.getApplicationContext();
        return File.createTempFile("kernel-replay-",".db",ctx.getCacheDir());
    }
    static void schema(SQLiteDatabase db){
        KernelLedgerR35.ensure(db);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_foundry(")||
                sql.startsWith("CREATE TABLE IF NOT EXISTS r26_candidate(")||sql.startsWith("CREATE TABLE IF NOT EXISTS r26_checkpoint_receipt("))db.execSQL(sql);
    }
    static final String ABI="SYNTHETIC_ABI";
    static String campaign(String snapshot){return StatsR27.sha256("test campaign"+snapshot);}
    static void root(SQLiteDatabase db,String snapshot,long through){
        db.execSQL("INSERT INTO r26_foundry(campaign_id,snapshot_hash,source_through,snapshot,status,created_at,numerical_abi) "
                +"VALUES(?,?,?,X'01','RUNNING',1,?)",new Object[]{campaign(snapshot),snapshot,through,ABI});
    }
    static final int[] DRAW={3,6,9,2,5,8,1,4,7,10};
    static final class Example {
        final ModelGenomeSU2 g;final String snapshot,checkpoint,state;
        final ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();
        final ModelLiveSU2 live;
        final byte[] bytes;final KernelExecutionR35 first;
        Example(ModelGenomeSU2 g)throws Exception{
            this.g=g;snapshot=g.members.get(0).params.get("_birth_snapshot");
            live=new ModelLiveSU2(g,hub,128,500,20);first=new KernelExecutionR35(g,hub,false);
            ModelLiveSU2.Decision d=live.decide();first.predict(202608200001L,d,live.pendingTable(hub.t));
            live.settle(DRAW);hub.update(DRAW);bytes=FoundryCampaignR26.encode(hub,live);first.updated();
            state=LiveStateR26.hash(bytes);checkpoint=PolicyIdentityR26.sha256("STARCORE_CHECKPOINT_R26_V1|"+
                    g.key()+"|"+campaign(snapshot)+"||1|"+state);
        }
        void stage(SQLiteDatabase db){
            String id=campaign(snapshot);
            db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,cursor,state,state_hash,checkpoint_hash,operation) "
                    +"VALUES(?,?,?,1,?,?,?,'SYNTHETIC')",new Object[]{id,g.key(),g.text(),bytes,state,checkpoint});
            db.execSQL("INSERT INTO r26_checkpoint_receipt VALUES(?,?,?,'',1,?,'EXPOSED_HISTORY',2)",new Object[]{checkpoint,g.key(),id,state});
        }
        void commit(SQLiteDatabase db){
            db.beginTransaction();
            try{stage(db);first.publish(db,campaign(snapshot),snapshot,checkpoint);db.setTransactionSuccessful();}
            finally{db.endTransaction();}
        }
        void resume(SQLiteDatabase db)throws Exception{
            try(Cursor c=db.rawQuery("SELECT state,canonical_text,k.initial_state,k.next_state,k.member_p FROM r26_candidate c JOIN "+USE+
                    " k ON c.policy_hash=k.policy WHERE k.policy=?",new String[]{g.key()})){
                assertTrue(c.moveToFirst());assertEquals(400,c.getBlob(4).length);assertNotEquals(c.getString(2),c.getString(3));
                assertEquals(state,LiveStateR26.hash(c.getBlob(0)));
                ModelLiveSU2.Hub h=new ModelLiveSU2.Hub();
                ModelLiveSU2 restored=new ModelLiveSU2(ModelGenomeSU2.parse(c.getString(1)),h,128,500,20,true);
                try(DataInputStream in=new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(c.getBlob(0))))){
                    h.readInto(in);restored.readInto(in);assertEquals(-1,in.read());
                }
                live.decide();restored.decide();
                assertArrayEquals(KernelExecutionR35.probabilities(live.pendingTable(1),false),
                        KernelExecutionR35.probabilities(restored.pendingTable(1),false));
            }
        }
    }
    static KernelIdentityR35 describe(ModelGenomeSU2 g){
        ModelGenomeSU2.Member m=g.members.get(0);
        OnlineModelsSU2.Model x=ModelReplaySU2.build(m.kind,m.params);
        try{return ModelReplaySU2.describeR35(m,x);}finally{FamilyRegistryR26.closeR31(x);}
    }
    @Test public void graphParameterAndRoleAreSeparate(){
        for(String[] pair:new String[][]{{"F17","MATCHING"},{"F10","BOCPD"},{"F08","HMM"},{"F21","RELBAYES"}}){
            ModelGenomeSU2 family=FamilyRegistryR26.genome(pair[0]);
            assertEquals(describe(family.bindBirth(StatsR27.sha256("new"),444)).kernel,describe(alias(pair[1])).kernel);
        }
        KernelIdentityR35 f17=describe(alias("MATCHING")),rate=describe(single("MATCHING",Collections.singletonMap("lr",".03"),true));
        assertEquals(f17.topology,rate.topology);assertNotEquals(f17.kernel,rate.kernel);
        assertEquals(describe(alias("REGMEM")).kernel,describe(single("R26F20",Collections.singletonMap("abi","1"),false)).kernel);
        for(String id:new String[]{"F19","F20"}){
            KernelIdentityR35 old=describe(single("R26"+id,Collections.singletonMap("abi","1"),true));
            assertNotEquals(old.kernel,describe(FamilyRegistryR26.genome(id)).kernel);
        }
        for(String id:FamilyRegistryR26.EXECUTABLE)if(!id.equals("F23")){
            ModelGenomeSU2 g=FamilyRegistryR26.genome(id);assertTrue(id,describe(g).recognized);
            for(StructuralProposalR26.Proposal p:StructuralProposalR26.mechanismChildren(g))assertTrue(id,describe(p.genome).recognized);
        }
    }
    @Test public void twoControlLinksOneExplorationAndNoCheckpointSharing()throws Exception{
        File f=temp();String s=StatsR27.sha256("CONTROL");
        ModelGenomeSU2 state=StructuralProposalR26.mechanismChildren(FamilyRegistryR26.genome("F19")).get(0).genome;
        List<StructuralProposalR26.Proposal> children=StructuralProposalR26.mechanismChildren(state);
        Example a=new Example(children.get(0).genome.bindBirth(s,41)),b=new Example(children.get(2).genome.bindBirth(s,41));
        assertNotEquals(a.g.key(),b.g.key());assertNotEquals(a.checkpoint,b.checkpoint);
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                schema(db);root(db,s,41);a.commit(db);b.commit(db);
                for(String id:new String[]{"F17","MATCHING"}){
                    ModelGenomeSU2 model=id.equals("F17")?FamilyRegistryR26.genome(id):alias(id);
                    new Example(model.bindBirth(s,41)).commit(db);
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                KernelLedgerR35.ensure(db);a.resume(db);b.resume(db);
                assertEquals("4",scalar(db,"SELECT count(*) FROM "+USE));
                assertEquals("4",scalar(db,"SELECT count(DISTINCT checkpoint) FROM "+USE));
                assertEquals("2",scalar(db,"SELECT count(DISTINCT role) FROM "+USE+" WHERE kind='R26F19'"));
                assertEquals("2",scalar(db,"SELECT count(DISTINCT kernel) FROM "+USE));
                assertEquals("2",scalar(db,"SELECT count(*) FROM "+FIRST));
                try{db.execSQL("UPDATE "+USE+" SET role='CANDIDATE'");fail();}catch(android.database.SQLException expected){}
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void wrongCheckpointOrLostCASCannotLeaveFirstTraining()throws Exception{
        File f=temp();String s=StatsR27.sha256("FAILURE");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            schema(db);root(db,s,51);
            Example e=new Example(FamilyRegistryR26.genome("F07").bindBirth(s,51));
            db.beginTransaction();
            try{e.stage(db);
                try{e.first.publish(db,campaign(s),s,StatsR27.sha256("other"));fail();}
                catch(IllegalStateException expected){assertEquals("R35_KERNEL_UNCOMMITTED_CHECKPOINT",expected.getMessage());}
                e.first.publish(db,campaign(s),s,e.checkpoint);
            }finally{db.endTransaction();}
            for(String table:new String[]{"r26_checkpoint_receipt",USE,FIRST})assertEquals("0",scalar(db,"SELECT count(*) FROM "+table));
            e.commit(db);assertEquals("1",scalar(db,"SELECT count(*) FROM "+FIRST));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void invalidMassCannotBeTreatedAsAnExecution(){
        float[][] p=new float[10][10];
        for(float x:new float[]{0,Float.NaN,1.1f,-.1f,Float.POSITIVE_INFINITY}){
            p[0][0]=x;
            try{KernelExecutionR35.probabilities(p,true);fail();}catch(IllegalArgumentException expected){}
        }
    }
}
