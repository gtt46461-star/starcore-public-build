package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.io.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.KernelLedgerR35.*;
import static com.ethk3.novaonepro.strategyv2.KernelExecution35Test.*;

public final class GraphSeats35Test {
    static List<ModelGenomeSU2> allocate(SQLiteDatabase db,long through,int want,boolean omitLast){
        String snapshot=StatsR27.sha256("seed-"+through),id=campaign(snapshot);
        List<GraphSeatsR35.Seat> seats=new ArrayList<>();
        List<ModelGenomeSU2> picked=new ArrayList<>();
        Object[] info={id,snapshot,through,"","RUNNING",111L,ABI};
        try(ModelPublicationR31.Plan p=new ModelPublicationR31.Plan("FOUNDRY_BIRTH:"+id,"FOUNDRY_BIRTH",snapshot,23,-1,111)){
            for(int n=3;n<=7;n++){
                ModelGenomeSU2 parent=FamilyRegistryR26.genome("F0"+n).bindBirth(snapshot,through);
                List<StructuralProposalR26.Proposal> children=StructuralProposalR26.mechanismChildren(parent);
                if(n%2==0)Collections.reverse(children);
                StructuralProposalR26.Proposal choice=GraphSeatsR35.choose(db,children,through,seats);
                ModelGenomeSU2 g=choice.genome;
                assertEquals(String.valueOf(want),g.members.get(0).params.get("graph"));
                picked.add(g);
                if(!omitLast||n!=7)p.put("CANDIDATE",g.key(),id,g.key(),g.text(),choice.parent,choice.operation);
            }
            for(GraphSeatsR35.Seat seat:seats)seat.attach(p,id,ABI,through);
            db.beginTransaction();
            try{GraphSeatsR35.publish(db,p,info);db.setTransactionSuccessful();}finally{db.endTransaction();}
        }
        return picked;
    }
    static void round(SQLiteDatabase db,long through,int want,boolean train)throws Exception{
        String snapshot=StatsR27.sha256("seed-"+through);root(db,snapshot,through);
        List<ModelGenomeSU2> picks=allocate(db,through,want,false);
        if(train)for(ModelGenomeSU2 g:picks)new Example(g).commit(db);
        // Simulate a second final publish racing the committed idempotency receipt.
        // A changed manifest must not override or add to the original seats.
        try{allocate(db,through,want,false);fail();}catch(android.database.SQLException expected){}
        assertEquals("5",scalar(db,"SELECT sum(chosen) FROM "+OFFER+" WHERE source_through="+through));
        assertEquals("10",scalar(db,"SELECT count(*) FROM "+OFFER+" WHERE source_through="+through));
    }
    @Test public void twoSnapshotsTrainAllTenAndReturnToOldGraphIsReuse()throws Exception{
        File f=temp();
        try{
            for(int i=0;i<3;i++)try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                schema(db);round(db,50+i,i%2+1,true);
                int unique=Math.min(10,(i+1)*5);
                assertEquals(""+unique,scalar(db,"SELECT count(*) FROM "+FIRST));
                assertEquals(""+unique,scalar(db,"SELECT count(DISTINCT topology) FROM "+USE+" WHERE result='TRAINED'"));
                assertEquals(""+((i+1)*5),scalar(db,"SELECT count(*) FROM "+USE+" e JOIN "+OFFER+
                        " o ON e.policy=o.policy AND e.campaign=o.campaign AND e.topology=o.topology WHERE o.chosen=1"));
                System.out.println("SYNTHETIC_FIRST_TRAIN snapshot="+(50+i)+" variant="+(i%2+1)+" total="+
                        ((i+1)*5)+" unique="+unique);
                if(i==2)assertEquals("5",scalar(db,"SELECT count(*) FROM "+OFFER+" WHERE reason='REUSE_OLDEST_TRAINED'"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void omittedQueueRollsBackAndLostBudgetStillOwesFirstTraining()throws Exception{
        File f=temp();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            schema(db);
            try{allocate(db,40,1,true);fail();}catch(IllegalStateException expected){assertEquals("R35_GRAPH_NOT_QUEUED",expected.getMessage());}
            assertEquals("0",scalar(db,"SELECT count(*) FROM "+OFFER));
            round(db,40,1,false);assertEquals("0",scalar(db,"SELECT count(*) FROM "+USE));
            round(db,41,2,true);round(db,42,1,true);
            assertEquals("10",scalar(db,"SELECT count(*) FROM "+FIRST));
            assertEquals("5",scalar(db,"SELECT count(*) FROM "+OFFER+" WHERE reason='RETRY_UNTRAINED' AND last_trained=-1"));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
