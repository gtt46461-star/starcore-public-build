package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * Scheduling only. A slot holds no result, fitted parameter or eligibility.
 * Always serve the actual live group before background observations. For
 * the latter, debit elapsed work to a whole family, not each variation.
 * Many parameter variants cannot buy their family a larger initial share.
 */
final class MatrixTurnsR24 {
    static final int PAGE=64;
    static final class Cost {
        final String family;
        boolean first;
        long nanos;
        Cost(PolicySpecR27 spec){
            String name=spec.meta==null?null:spec.meta.idea;
            family=name==null||name.isEmpty()?spec.ast.op:name;
        }
    }
    static final class Job {
        final String key;
        final Cost cost;
        final int start;
        Job(String key,Cost cost,int start){this.key=key;this.cost=cost;this.start=start;}
    }
    private static final class Group {
        final boolean first;
        final int order;
        long spent;
        final PriorityQueue<Job> jobs=new PriorityQueue<>(Comparator
                .comparingLong((Job j)->j.cost.nanos).thenComparingInt(j->j.start));
        Group(boolean first,int order){this.first=first;this.order=order;}
    }
    private final PriorityQueue<Group> pending=new PriorityQueue<>(
            Comparator.comparingInt((Group g)->g.first?0:1)
                    .thenComparingLong(g->g.spent).thenComparingInt(g->g.order));
    // Keep sibling debt even when one request changes priority. Enqueue
    // the observation groups only after all serving work has yielded.
    private final List<Group> background=new ArrayList<>();
    private final Map<String,Long> paid=new HashMap<>();
    private Group owner;
    private Job current;
    MatrixTurnsR24(Map<String,MatrixWarmR24.Request> work,long next){
        // Rotate over sorted families and programs even when the window
        // can admit only one state. A new draw inherits no old lease.
        var groups=new TreeMap<String,List<String>>();
        for(var e:work.entrySet()){
            Cost c=e.getValue().cost;
            groups.computeIfAbsent((c.first?"1|":"2|")+c.family,k->new ArrayList<>()).add(e.getKey());
        }
        var names=new ArrayList<>(groups.keySet());
        for(int begin=0;begin<names.size();){
            int end=begin+1;
            while(end<names.size()&&names.get(begin).charAt(0)==names.get(end).charAt(0))end++;
            int size=end-begin;
            Collections.rotate(names.subList(begin,end),-(int)Math.floorMod(next,(long)size));
            for(int i=begin;i<end;i++){
                var list=groups.get(names.get(i));
                Collections.sort(list);
                // The same family may get first pick only once every
                // 'size' issues. Rotate its variants on that slower clock.
                Collections.rotate(list,-(int)Math.floorMod(Math.floorDiv(next,(long)size),(long)list.size()));
                var g=new Group(work.get(list.get(0)).cost.first,i);
                for(int at=0;at<list.size();at++){
                    String k=list.get(at);var c=work.get(k).cost;
                    g.spent+=c.nanos;g.jobs.offer(new Job(k,c,at));
                }
                if(g.first){
                    paid.put(g.jobs.element().cost.family,g.spent);
                    pending.offer(g);
                }else background.add(g);
            }
            begin=end;
        }
    }
    String next(){
        if(current!=null)throw new IllegalStateException("R24_WARM_TURN_OPEN");
        if(pending.isEmpty()&&!background.isEmpty()){
            for(Group next:background){
                next.spent+=paid.getOrDefault(next.jobs.element().cost.family,0L);
                pending.offer(next);
            }
            background.clear();
        }
        owner=pending.poll();
        if(owner==null)return null;
        current=owner.jobs.remove();
        return current.key;
    }
    void close(long elapsed,boolean resume){
        if(current==null)throw new IllegalStateException("R24_WARM_TURN_EMPTY");
        long charge=Math.max(1L,elapsed);
        current.cost.nanos+=charge;owner.spent+=charge;
        if(owner.first)paid.put(current.cost.family,owner.spent);
        if(resume)owner.jobs.offer(current);
        if(!owner.jobs.isEmpty())pending.offer(owner);
        current=null;owner=null;
    }
}
