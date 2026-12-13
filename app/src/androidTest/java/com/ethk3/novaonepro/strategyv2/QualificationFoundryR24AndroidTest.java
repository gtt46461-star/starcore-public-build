package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.QualificationFoundryR24.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.*;

/** Controlled failed evidence. Train real uninitialized learners on disjoint
 * development inputs. No independent, formal or phone status is produced. */
@RunWith(AndroidJUnit4.class)
public final class QualificationFoundryR24AndroidTest {
    static final long AT=QualificationCaseR24AndroidTest.AT;
    static QualificationCaseR24AndroidTest.Fixture original(SQLiteDatabase db,String reason,ModelGenomeSU2 g)
            throws Exception {
        schema(db);
        QualificationCaseR24AndroidTest.Fixture f=new QualificationCaseR24AndroidTest.Fixture(db,reason,g);
        QualificationFoundryR24.install(db);
        assertTrue(f.publishLook(f.look(0,AT)));
        db.execSQL("UPDATE r26_live_model SET status='RETIRED_PREREGISTERED_CHALLENGER'");
        db.execSQL("UPDATE su2_model_genome SET state='RETIRED'");
        return f;
    }
    static class Run {
        final FoundryCampaignR26.Snapshot s;
        final String campaign,snapshot,id;
        final List<StructuralProposalR26.Proposal> arms=new ArrayList<>();
        final long now;
        Run(SQLiteDatabase db,long from)throws IOException{
            s=input(from);snapshot=frozen(s);now=s.available[N-1]+1;
            campaign=HashingSU1.fields("R26_CAMPAIGN_V2",snapshot,ABI);
            id=value(db,"SELECT id FROM "+WORK);
        }
        void birth(SQLiteDatabase db,boolean eligible)throws IOException{
            try(ModelPublicationR31.Plan p=new ModelPublicationR31.Plan("FOUNDRY_BIRTH:"+campaign,
                    "FOUNDRY_BIRTH",snapshot,1,-1,now)){
                prepare(db,p,s,snapshot,0,arms);
                assertEquals(eligible?1:0,p.count("QUALIFICATION_DUTY"));
                if(!eligible)return;
                Object[] row=p.item("QUALIFICATION_DUTY",id).values;
                List<Long> seq=new ArrayList<>();
                for(int i=300;i<N;i++)seq.add(s.ordinal[i]);
                Object[] root={campaign,snapshot,s.through,"","RUNNING",now,ABI,s.ordinal[0],s.encode().length,N,
                        sha256(JsonR27.write(seq)),s.ordinal[300],s.opened[300]};
                ResearchDutyR24.verifyCutoff(root,FoundryCampaignR26.Snapshot.decode(s.encode()));
                db.execSQL("INSERT INTO r26_foundry VALUES(?,?,?,?,'RUNNING',?,?,?)",
                        new Object[]{campaign,snapshot,s.through,s.encode(),now,ABI,s.ordinal[0]});
                String existing=value(db,"SELECT count(*) FROM r24_qualification_trial");
                if(!arms.isEmpty())reject("QUALIFICATION_ARM",()->tx(db,()->QualificationFoundryR24.publish(db,p,root,row)));
                assertEquals(existing,value(db,"SELECT count(*) FROM r24_qualification_trial"));
                reject("ATTEMPT_CHANGED",()->tx(db,()->QualificationFoundryR24.publish(db,p,root,
                        new Object[]{id,row[1],row[2],"{}"})));
                for(StructuralProposalR26.Proposal a:arms){
                    db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,parent,operation)"
                            +" VALUES(?,?,?,?,?)",new Object[]{campaign,a.genome.key(),a.genome.text(),a.parent,a.operation});
                    db.execSQL("INSERT INTO r26_evolution(attempt_id,campaign_id,policy_hash,parent,operation,"
                            +"category,structure_hash) VALUES(?,?,?,?,?,?,?)",new Object[]{a.genome.key(),campaign,
                            a.genome.key(),a.parent,a.operation,a.category,StructuralProposalR26.structure(a.genome)});
                }
                tx(db,()->QualificationFoundryR24.publish(db,p,root,row));
                reject("ARCHIVE_CAS",()->tx(db,()->QualificationFoundryR24.publish(db,p,root,row)));
            }
        }
        void seal(SQLiteDatabase db){
            try(ModelPublicationR31.Plan p=new ModelPublicationR31.Plan("FOUNDRY_FINISH:"+campaign,
                    "FOUNDRY_FINISH",snapshot,1,-1,now+200)){
                String outcomes=HypothesisStoreR31.prepareOutcomesR31(db,campaign);
                prepareFinish(db,p,campaign,outcomes);
                assertEquals(1,p.count("QUALIFICATION_FINISH"));
                reject("STALE_FINISH",()->tx(db,()->{
                    db.execSQL("UPDATE r26_candidate SET service_cpu_ms=service_cpu_ms+1");
                    finish(db,p,campaign);
                }));
                tx(db,()->{
                    HypothesisStoreR31.publishOutcomesWithinR31(db,campaign,outcomes,p.now);
                    finish(db,p,campaign);finish(db,p,campaign);
                });
                assertEquals("1",value(db,"SELECT count(*) FROM r24_qualification_result"));
                assertEquals("0",value(db,"SELECT count(*) FROM r26_live_model WHERE status='ACTIVE'"));
                assertEquals("0",value(db,"SELECT sum(prospective_qualified+verified_improvement) FROM r26_evolution"));
            }
        }
    }

    @Test public void coverageUsesRealPairedR31AndCalibrationWithoutAdapterStaysOpen()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ModelGenomeSU2 g=FamilyRegistryR26.genome("F01");
            original(db,CAL,new ModelGenomeSU2(g.members,g.pool,g.sink,g.gate,g.coverage,g.metaC,true));
            Run run=new Run(db,20000001);run.birth(db,true);
            assertTrue(run.arms.isEmpty());
            assertEquals("WAIT_ADAPTER:R24_QUALIFICATION_ADAPTER_2",value(db,"SELECT status||':'||next_adapter FROM "+WORK));
            assertEquals("0",value(db,"SELECT count(*) FROM r31_hypothesis_registry"));
        }
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            original(db,COVERAGE,FamilyRegistryR26.genome("F01"));
            new Run(db,100000).birth(db,false);
            Run run=new Run(db,20000001);run.birth(db,true);
            assertEquals(TRAIN,value(db,"SELECT status FROM "+WORK));
            assertEquals(2,run.arms.size());
            for(StructuralProposalR26.Proposal p:run.arms){
                assertFalse(dedicated(db,run.campaign,p.genome.key()));
                runArm(db,run.campaign,run.snapshot,run.s,p.genome);
            }
            run.seal(db);
            assertEquals("PAIRED_SELECT_COMPLETE:200",value(db,
                    "SELECT state||':'||paired_rows FROM r31_hypothesis_outcome"));
            String state=value(db,"SELECT status FROM "+WORK);
            assertTrue(state,Arrays.asList(NO_GAIN_TEST,READY).contains(state));
            System.out.println("R24_QUALIFICATION_R26 pairs=200 state="+state+" role=SELECT");
        }
    }
    @Test public void expiredBeforeScoringRestartRetainsPriorAndShieldsLivePool()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            original(db,COVERAGE,FamilyRegistryR26.genome("F01"));
            Run first=new Run(db,20000001);first.birth(db,true);
            String query="SELECT count(*) FROM r26_candidate a WHERE 1=1 "+shadowFilter(db);
            assertEquals("0",value(db,query));
            tx(db,()->interrupted(db,first.campaign,first.now+1));
            assertEquals(TRAIN,value(db,"SELECT status FROM "+WORK));
            tx(db,()->{
                db.execSQL("UPDATE r26_foundry SET status='EXPIRED_RETENTION',snapshot=X''");
                interrupted(db,first.campaign,first.now+2);interrupted(db,first.campaign,first.now+3);
            });
            assertEquals(ADAPT,value(db,"SELECT status FROM "+WORK));
            assertEquals("EXPIRED_BEFORE_TRAINING",value(db,"SELECT state FROM r24_qualification_result"));
            Run second=new Run(db,20001001);second.birth(db,true);
            assertEquals(2,second.arms.size());
            assertEquals("2",value(db,"SELECT count(*) FROM r24_qualification_trial"));
            assertEquals(TRAIN,value(db,"SELECT status FROM "+WORK));
            assertEquals("0",value(db,query));
        }
    }
    /** Deliberately manufactured contrasting masks exercise the *positive*
     * branch and timing boundaries, without representing any trained result. */
    @Test public void injectedContrastsRequireIndependentLaterRetestAndNoDirectGrant()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            List<ModelGenomeSU2.Member> members=Arrays.asList(FamilyRegistryR26.genome("F01").members.get(0),
                    FamilyRegistryR26.genome("F02").members.get(0));
            original(db,PAIR,new ModelGenomeSU2(members,"STATIC",true,"MASS",1,.2,false));
            Run r=new Run(db,20000001);r.birth(db,true);
            for(int a=0;a<3;a++){
                boolean positive=a==1;
                String key=r.arms.get(a).genome.key();
                String trial=tracker(db,r.campaign,key);
                for(int start=300;start<N;start+=16){
                    int end=Math.min(start+16,N);
                    String fake=sha256("controlled receipt "+key+end);
                    List<HypothesisStoreR31.Sample> block=new ArrayList<>();
                    for(int n=start;n<end;n++){
                        int x=r.s.draws[n][0]-1;
                        int mask=1<<((x+2)%10)|1<<((x+3)%10)|1<<((x+(positive?0:4))%10);
                        ModelLiveSU2.Decision d=new ModelLiveSU2.Decision(n,1,mask,true,.3,.3);
                        block.add(new HypothesisStoreR31.Sample(n,r.s.ordinal[n],d,positive));
                    }
                    tx(db,()->{
                        db.execSQL("INSERT INTO r26_checkpoint_receipt VALUES(?,?,?,'',?,?,'EXPOSED_HISTORY',?)",
                                new Object[]{fake,key,r.campaign,end,fake,r.now});
                        page(db,r.campaign,key,trial,block,r.s,fake);
                        db.execSQL("UPDATE r26_candidate SET status='SCREEN_DONE',cursor=?,checkpoint_hash=?,"
                                +"state_hash=?,service_cpu_ms=1 WHERE policy_hash=?",new Object[]{end,fake,fake,key});
                    });
                }
            }
            r.seal(db);
            assertEquals(RECHECK,value(db,"SELECT status FROM "+WORK));
            assertEquals("0",value(db,"SELECT count(*) FROM r31_hypothesis_registry"));
            new Run(db,20000101).birth(db,false);
            new Run(db,20000201).birth(db,false); // first ordinal is new, time is not
            Run retest=new Run(db,20001001);retest.birth(db,true);
            assertEquals(TRAIN,value(db,"SELECT status FROM "+WORK));
            assertEquals("1",value(db,"SELECT count(*) FROM r31_hypothesis_binding"));
            assertTrue(value(db,"SELECT payload FROM r31_hypothesis_registry").contains("MEMBER_0_"));
            assertEquals("0",value(db,"SELECT count(*) FROM r31_hypothesis_outcome"));
            assertEquals("0",value(db,"SELECT count(*) FROM r26_candidate a WHERE 1=1 "+shadowFilter(db)));
        }
    }
    static final String NO_GAIN_TEST="TRAINED_NO_GAIN";
    static void contrast(SQLiteDatabase db,Run r,ModelGenomeSU2 g)throws IOException{
        String policy=g.key(),id=tracker(db,r.campaign,policy);
        assertNotNull(id);assertTrue(dedicated(db,r.campaign,policy));
        long started=android.os.SystemClock.currentThreadTimeMillis();
        ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();
        ModelLiveSU2 live=new ModelLiveSU2(g,hub,ModelLiveLoopSU2.START_META,ModelLiveLoopSU2.WINDOW,
                ModelLiveLoopSU2.REFIT,false);
        List<HypothesisStoreR31.Sample> block=new ArrayList<>();
        String previous="";
        for(int i=0;i<N;i++){
            ModelLiveSU2.Decision d=live.decide();
            boolean hit=live.settle(r.s.draws[i]);hub.update(r.s.draws[i]);
            if(i>=300)block.add(new HypothesisStoreR31.Sample(i,r.s.ordinal[i],d,hit));
            if(block.size()==16||i==N-1){
                int end=i+1;
                String prior=previous,state=LiveStateR26.hash(FoundryCampaignR26.encode(hub,live));
                String cp=sha256("STARCORE_CHECKPOINT_R26_V1|"+policy+"|"+r.campaign+"|"+prior+"|"+end+"|"+state);
                tx(db,()->{
                    db.execSQL("INSERT INTO r26_checkpoint_receipt VALUES(?,?,?,?,?,?,'EXPOSED_HISTORY',?)",
                            new Object[]{cp,policy,r.campaign,prior,end,state,r.now});
                    page(db,r.campaign,policy,id,block,r.s,cp);
                    db.execSQL("UPDATE r26_candidate SET status=?,cursor=?,checkpoint_hash=?,state_hash=?,"
                            +"service_cpu_ms=? WHERE policy_hash=?",new Object[]{end==N?"SCREEN_DONE":"READY",
                            end,cp,state,Math.max(1,android.os.SystemClock.currentThreadTimeMillis()-started),policy});
                });
                previous=cp;
                block.clear();
            }
        }
    }
    @Test public void unknownComponentScreenReopensThreeRealLearnersAndNoGrant()throws Exception{
        File file=file();
        try{
            Run run;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                List<ModelGenomeSU2.Member> members=Arrays.asList(FamilyRegistryR26.genome("F01").members.get(0),
                        FamilyRegistryR26.genome("F02").members.get(0));
                original(db,PAIR,new ModelGenomeSU2(members,"STATIC",true,"MASS",1,.2,false));
                run=new Run(db,20000001);
                run.birth(db,true);
                assertEquals(3,run.arms.size());
                assertEquals(SCORING,value(db,"SELECT status FROM "+WORK));
                assertEquals("0",value(db,"SELECT count(*) FROM r31_hypothesis_binding"));
                assertTrue(value(db,"SELECT contract FROM r24_qualification_trial").contains("COMPONENT_NOT_IDENTIFIED"));
                contrast(db,run,run.arms.get(0).genome);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                QualificationFoundryR24.install(db);
                for(int i=1;i<3;i++)contrast(db,run,run.arms.get(i).genome);
                assertEquals("600",value(db,"SELECT sum(stop-start) FROM "+PAGE));
                assertEquals("0",value(db,"SELECT count(*) FROM r26_candidate WHERE status='DONE'"));
                reject("IMMUTABLE_TRIAL_INPUT",()->db.execSQL("UPDATE "+PAGE+" SET payload='[]'"));
                run.seal(db);
                String summary=value(db,"SELECT summary FROM r24_qualification_result");
                assertTrue(summary,summary.contains("COST_ROTATE_K3"));
                String status=value(db,"SELECT status FROM "+WORK);
                assertTrue(status,Arrays.asList("INSUFFICIENT_PAIRED_ACTIONS",RECHECK,NO_GAIN_TEST).contains(status));
                assertNotEquals(READY,status);
                assertEquals("0",value(db,"SELECT count(*) FROM r31_hypothesis_outcome"));
                System.out.println("R24_MEASURED_SCREEN paired=200 state="+status+" summary="+summary);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
