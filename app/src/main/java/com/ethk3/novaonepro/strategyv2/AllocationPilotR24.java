package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.*;

/**
 * Discovery-only screening on the first, already exposed section of
 * TRAIN. Geometry alone cannot distinguish a matrix with predictive
 * content from one with the same spectrum but unrelated responses.
 * First estimate a signed effect of each projected expression. Then
 * ask whether that sign and scale reduce error on the next interval.
 * Neither the fitted coefficient nor the selected question is passed
 * to the learner. It starts from an empty state at the left boundary.
 */
final class AllocationPilotR24 {
    static final int WORK=81920;
    static final String FIELD="allocationScreen";
    static final class Projection {
        final AllocationWordR24 grammar;
        final AllocationWordR24.Ticket ticket=new AllocationWordR24.Ticket();
        final int[] count;
        final double[] total;
        final int size;
        Projection(boolean cycles){
            grammar=new AllocationWordR24(cycles);size=cycles?6:3;
            count=new int[2*size];total=new double[2*size];
        }
        void record(double[] a,double[] b,int[] labels,int part){
            grammar.prepare(ticket,a,b,false,false,true);
            for(int j=0;j<size;j++)if((ticket.valid&1<<j)!=0){
                // For every residual the row and column means are zero.
                // Under the uniform permutation the sum of the ten
                // assigned cells has variance N*N/(N-1), not N*N.
                total[part*size+j]+=AllocationWordR24.assigned(ticket.offer[j],labels)*StrictMath.sqrt(N-1)/N;
                count[part*size+j]++;
            }
        }
        double value(int j){
            int n=count[j],m=count[j+size];
            if(n<N||m<N)return 0.;
            double first=total[j]/(n+1.);
            return first*(2.*total[j+size]-first*m);
        }
        int best(){
            int winner=-1;
            for(int j=0;j<size;j++)if(value(j)>(winner<0?0.:value(winner)))winner=j;
            return winner;
        }
        Map<String,Object> proof(){
            int selected=best();
            var out=new LinkedHashMap<String,Object>();
            var rows=new ArrayList<Integer>();var totals=new ArrayList<Double>();
            for(int i=0;i<count.length;i++){rows.add(count[i]);totals.add(total[i]);}
            out.put("rows",rows);out.put("sums",totals);out.put("term",selected);
            out.put("transfer",selected<0?0.:value(selected));
            return out;
        }
    }
    static Projection[] screen(EvalContextR27 c,Design d,int from,int end){
        check(from==c.split.trainFrom&&end<=c.split.trainTo&&from<end&&c.labels==c.data.draws&&d.interval==null);
        var stream=d.allPositions(c,end);
        var pair=new Projection(false);var cycle=new Projection(true);
        int boundary=from+(end-from)/2;
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            if(!stream.read(t)||t<from||!c.data.causal.label(t))continue;
            int part=t<boundary?0:1;
            long before=c.data.causal.before(part==0?boundary:end);
            if(!c.data.legacyIdentityR31&&!c.data.recordedDrawKnownByR341(t,before))continue;
            int[] label=c.labels[t];AllocationLossR24.checkPermutation(label);
            pair.record(stream.path,stream.context,label,part);
            cycle.record(stream.path,stream.context,label,part);
        }
        return new Projection[]{pair,cycle};
    }
    static int index(String role){
        check(AllocationPolicyR24.kind(role));return AllocationPolicyR24.CYCLE.equals(role)?1:0;
    }
    static void verify(Object value,String role,int from,int end){
        var proof=object(value);
        var p=new Projection(index(role)==1);
        int n=2*p.size;
        var rows=InductionReadbackR24.list(proof.get("rows"),n);
        var sums=InductionReadbackR24.list(proof.get("sums"),n);
        for(int j=0;j<n;j++){
            int size=(end-from)/2;
            p.count[j]=Math.toIntExact(number(rows.get(j)));
            p.total[j]=InductionReadbackR24.finite(sums.get(j));
            check(p.count[j]>=0&&p.count[j]<=(j<p.size?size:end-from-size)
                    &&Math.abs(p.total[j])<=10*p.count[j]);
        }
        check(p.best()>=0&&hash(p.proof()).equals(hash(proof)));
    }
    static void consider(Projection score,String role,Design d,Information info,List<?> memory,List<?> results,
                         Map<String,Double> values,Map<String,Map<String,Object>> winners){
        int best=score.best();
        if(best<0||info.value()<=0)return;
        double transfer=score.value(best)/price(memory,role,d.family,d.key);
        if(transfer<=values.getOrDefault(role,0.))return;
        var m=d.note(results,info);m.put(FIELD,score.proof());
        values.put(role,transfer);winners.put(role,m);
    }
    static final String ROUTES="conditionalAssignments",PROBES="assignmentPilots",BUDGET="assignmentWork";
    static Map<?,?> assignments(Map<?,?> ticket){
        return ticket.containsKey(ROUTES)?object(ticket.get(ROUTES)):Collections.emptyMap();
    }
    static Map<?,?> catalog(Map<?,?> ticket,String role){
        if(HankelScreenR24.kind(role))return HankelScreenR24.designs(ticket);
        return AllocationPolicyR24.kind(role)?assignments(ticket):object(ticket.get("designs"));
    }
    static Collection<Object> all(Map<?,?> ticket){
        var entries=new ArrayList<Object>(object(ticket.get("designs")).values());
        entries.addAll(assignments(ticket).values());
        entries.addAll(HankelScreenR24.designs(ticket).values());return entries;
    }
    static void validate(Map<?,?> ticket,int from,int end,long total){
        if(!ticket.containsKey(ROUTES)){
            check(!ticket.containsKey(PROBES)&&!ticket.containsKey(BUDGET));return;
        }
        long probes=number(ticket.get(PROBES));var choices=assignments(ticket);
        check(probes>=0&&probes<=total&&number(ticket.get(BUDGET))==probes*end*WORK
                &&(probes>0||choices.isEmpty())&&AllocationPolicyR24.LAWS.containsAll(choices.keySet()));
        for(var entry:choices.entrySet()){
            String role=(String)entry.getKey();
            var choice=object(entry.getValue());
            check(!choice.containsKey("interval"));decode(choice);
            SurfaceDesignR24.verify(object(choice.get("matrix")),from,end);
            verify(choice.get(FIELD),role,from,end);
        }
    }
    private AllocationPilotR24(){}
}
