package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Counts eligible research opportunities. A reservation is a debt until
 * an actual slice is acknowledged. No credit from a lease or an idle wait.
 * Called under the pool monitor. No SQL, parsing, or model work in choose. */
final class ExplorationShareR24 {
    static boolean explore(String task){
        switch(task){
            case "r27-evolution":case "r27-atoms":case "r27-atomnet":
            case "r27-study-r1":case "r27-matrices-r1":return true;
            default:return false;
        }
    }
    static boolean research(String task){
        return explore(task)||"r27-observatory-r1".equals(task)||"r27-calibration".equals(task)
            ||"r27-atomnet-archive".equals(task);
    }
    static final class Turn {
        final String task;
        final boolean eligible,assigned;
        private boolean closed;
        Turn(String task,boolean eligible,boolean assigned){
            this.task=task;this.eligible=eligible;this.assigned=assigned;
        }
    }
    private final Map<String,Long> reserved=new TreeMap<>(),service=new TreeMap<>(),cpu=new TreeMap<>();
    private final Map<String,Integer> skipped=new HashMap<>();
    private long opportunities,owed,inFlight,retired,explored,served,preempted,limited,interrupted,reranked;
    Turn choose(List<String> ready,boolean realtime,boolean pressure,Map<String,Double> comparable){
        if(ready.isEmpty())return null;
        String head=ready.get(0);
        String first=null;
        for(String id:ready)if(explore(id)&&(first==null||reserved.getOrDefault(id,0L)<reserved.getOrDefault(first,0L)))first=id;
        boolean eligible=research(head)&&first!=null;
        if(eligible&&opportunities++%4==0)owed++;
        if(realtime){
            // Preserve the urgent lane. Debt cannot disappear when the
            // readiness order is interrupted by a deadline.
            if(eligible)preempted++;
            if(ready.contains("r27-live"))head="r27-live";
        }else if(pressure){
            if(eligible)limited++;
        }else if(eligible){
            if(owed>inFlight)head=first;
            else if(comparable.size()>=2&&comparable.containsKey(head)&&skipped.getOrDefault(head,0)<3){
                // Only compare observed peers. No silent zero for a task
                // whose candidates have not reached the same selection age.
                String best=head;
                for(String id:ready){
                    if(!research(id))break;
                    if(comparable.containsKey(id)&&comparable.get(id)>comparable.get(best))best=id;
                }
                if(!head.equals(best)){
                    reranked++;
                    skipped.put(head,skipped.getOrDefault(head,0)+1);
                    head=best;
                }
            }
        }
        skipped.remove(head);
        boolean assigned=eligible&&explore(head)&&owed>inFlight;
        if(assigned){inFlight++;reserved.put(head,reserved.getOrDefault(head,0L)+1);}
        return new Turn(head,eligible,assigned);
    }
    void finish(Turn turn,boolean committed,ResearchPoolR27.Outcome outcome,long ns){
        if(turn.closed)throw new IllegalStateException("R24_SHARE_DUPLICATE");
        turn.closed=true;
        boolean ran=committed&&ns>0&&outcome!=null&&
                (outcome.units>0||"COOPERATIVE_PREPARED_STEP".equals(outcome.reason));
        if(turn.assigned){
            inFlight--;
            if(ran){owed--;retired++;}
            else{interrupted++;reserved.put(turn.task,reserved.get(turn.task)-1);}
        }else if(ran&&turn.eligible&&explore(turn.task)&&owed>inFlight){
            owed--;retired++;reserved.put(turn.task,reserved.getOrDefault(turn.task,0L)+1);
        }
        if(committed&&ns>0)cpu.put(turn.task,Math.addExact(cpu.getOrDefault(turn.task,0L),ns));
        if(ran){
            service.put(turn.task,service.getOrDefault(turn.task,0L)+1);
            if(turn.eligible){served++;if(explore(turn.task))explored++;}
        }
    }
    Map<String,Object> snapshot(String session){
        Map<String,Object> s=new LinkedHashMap<>();
        s.put("session",session);s.put("eligible",opportunities);s.put("completedBlocks",opportunities/4);
        s.put("reserved",retired+owed);s.put("delivered",retired);s.put("owed",owed);s.put("inFlight",inFlight);
        s.put("preempted",preempted);s.put("limited",limited);s.put("interrupted",interrupted);
        s.put("explorationService",explored);s.put("eligibleService",served);s.put("efficiencyReorders",reranked);
        s.put("rotation",new TreeMap<>(reserved));s.put("acknowledgedService",new TreeMap<>(service));
        s.put("acknowledgedCpuNs",new TreeMap<>(cpu));
        return s;
    }
}
