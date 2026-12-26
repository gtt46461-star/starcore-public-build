package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.KernelLedgerR35.*;

/** The registered-seed entry has one child per neural family per frozen snapshot.
 * Other proposal paths keep their original provenance, controls and budget. */
final class GraphSeatsR35 {
    private GraphSeatsR35(){}
    static final String ITEM="NEURAL_OFFER";
    static final String FIRST_TRAIN_ORDER=
            "CASE WHEN candidate.cursor=0 AND EXISTS(SELECT 1 FROM "+OFFER+" seat "
            +"WHERE seat.campaign=candidate.campaign_id AND seat.policy=candidate.policy_hash "
            +"AND seat.chosen=1 AND seat.last_trained<0) THEN 0 ELSE 1 END,";
    static final class Seat {
        final StructuralProposalR26.Proposal child;
        final String family,topology;
        final int variant;
        final long last,previous;
        boolean chosen;
        Seat(SQLiteDatabase db,StructuralProposalR26.Proposal child,long through){
            this.child=child;
            ModelGenomeSU2.Member m=child.genome.members.get(0);
            family=m.kind.substring(3);variant=Integer.parseInt(m.params.get("graph"));
            topology=KernelIdentityR35.topology(NeuralFamilyR26.edgesR35(family,variant));
            last=prior(db,USE,"result='TRAINED' AND member_count=1 AND role='CANDIDATE'",through);
            previous=prior(db,OFFER,"chosen=1",through);
        }
        private long prior(SQLiteDatabase db,String table,String condition,long through){
            try(Cursor c=db.rawQuery("SELECT COALESCE(max(source_through),-1) FROM "+table+
                    " WHERE topology=? AND "+condition+" AND source_through<CAST(? AS INTEGER)",
                    new String[]{topology,Long.toString(through)})){
                if(!c.moveToFirst())throw new IllegalStateException("R35_SEAT_HISTORY");
                return c.getLong(0);
            }
        }
        void attach(ModelPublicationR31.Plan plan,String campaign,String abi,long through){
            String reason=chosen?(last>=0?"REUSE_OLDEST_TRAINED":previous>=0?"RETRY_UNTRAINED":"FIRST_TRAIN_DUE")
                    :"YIELD_ONE_REGISTERED_CHILD";
            plan.put(ITEM,family+"/"+variant,plan.source,abi,family,variant,campaign,child.parent,
                    child.genome.key(),topology,through,last,previous,chosen?1:0,reason);
        }
    }

    static StructuralProposalR26.Proposal choose(SQLiteDatabase db,List<StructuralProposalR26.Proposal> children,
                                                 long through,List<Seat> buffer){
        if(children.size()!=2)throw new IllegalArgumentException("R35_GRAPH_CHILDREN");
        Seat a=new Seat(db,children.get(0),through),b=new Seat(db,children.get(1),through);
        if(!a.family.equals(b.family)||!a.child.parent.equals(b.child.parent)||a.topology.equals(b.topology)
                ||a.variant+b.variant!=3)throw new IllegalArgumentException("R35_GRAPH_ALIAS");
        // An offer never discharges a first-training obligation. Only use it
        // for tie breaking when both branches still lack a committed update.
        Seat winner=a.last!=b.last?(a.last<b.last?a:b):a.previous!=b.previous?
                (a.previous<b.previous?a:b):(a.variant<b.variant?a:b);
        winner.chosen=true;buffer.add(a);buffer.add(b);
        return winner.child;
    }

    static void publish(SQLiteDatabase db,ModelPublicationR31.Plan plan,Object[] root){
        if(plan.count(ITEM)==0)return; // earlier staged publications keep their original manifest
        require(db);
        Map<String,Integer> nominated=new HashMap<>(),selected=new HashMap<>();
        for(ModelPublicationR31.Item item:plan.items.values())if(ITEM.equals(item.kind)){
            Object[] v=item.values;
            if(v.length!=13||!root[0].equals(v[4])||!root[1].equals(v[0])||!root[6].equals(v[1])||
                    ((Number)root[2]).longValue()!=((Number)v[8]).longValue())
                throw new IllegalStateException("R35_GRAPH_SNAPSHOT");
            String family=(String)v[2];
            int variant=((Number)v[3]).intValue();
            if(!item.key.equals(family+"/"+variant)||!family.matches("F0[3-7]")||
                    !KernelIdentityR35.topology(NeuralFamilyR26.edgesR35(family,variant)).equals(v[7]))
                throw new IllegalStateException("R35_GRAPH_TOPOLOGY");
            nominated.put(family,nominated.getOrDefault(family,0)+1);
            if(((Number)v[11]).intValue()==1){
                ModelPublicationR31.Item candidate=plan.item("CANDIDATE",(String)v[6]);
                if(candidate==null||!candidate.values[0].equals(v[4])||!candidate.values[1].equals(v[6])
                        ||!candidate.values[3].equals(v[5]))throw new IllegalStateException("R35_GRAPH_NOT_QUEUED");
                selected.put(family,selected.getOrDefault(family,0)+1);
            }
            db.execSQL("INSERT INTO "+OFFER+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",v);
        }
        for(String family:nominated.keySet())if(nominated.get(family)!=2||selected.getOrDefault(family,0)!=1)
            throw new IllegalStateException("R35_GRAPH_BUDGET");
    }
}
