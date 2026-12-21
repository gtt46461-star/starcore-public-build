package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

/** Every role sees all ten output positions. No rejection on the third
 * physical block can resurrect its runner-up. Keep both novel and rejected
 * hypotheses in the audit. Lag rescaling alone is not a structural edit. */
final class TripleSearchR24 {
    static final int CAP=TripleInductionR24.SEEDS*(1+N*TripleInductionR24.PASSES);
    static final long BYTES=5L<<20;
    final TriplePanelR24 panel;
    final String law;
    final int iteration;
    final Set<String> blocked=new LinkedHashSet<>();
    final Map<String,Candidate> roles=new LinkedHashMap<>();
    final List<Object> trials=new ArrayList<>();
    TripleInductionR24 induction;
    Candidate choice;
    int positions,supported,seen;
    static final class Candidate {
        final String operation;
        final int position;
        final long program;
        final TripleContrastR24.Fit fit;
        final int[] n,available;
        final int[][] cells;
        final double merit;
        Candidate(String role,int pos,long r,TripleContrastR24 table,TripleContrastR24.Fit f,int size){
            operation=role;position=pos;program=r;fit=f;
            n=table.samples;cells=table.support;available=table.ready;
            double count=2./(1./fit.effective[0]+1./fit.effective[1]);
            merit=count*Math.min(f.gain[0],f.gain[1])-StrictMath.log(size/(double)(n[0]+n[1]));
            require(Double.isFinite(merit));
        }
        Map<String,Object> view(){
            var x=new LinkedHashMap<String,Object>();
            x.put("operation",operation);x.put("position",position);x.put("program",Long.toString(program));
            x.put("topology",topology(program));x.put("available",available);x.put("support",n);
            x.put("cells",Arrays.asList(cells));x.put("effective",fit.effective);x.put("variance",fit.noise);
            x.put("direction",fit.direction);x.put("gain",fit.gain);x.put("merit",merit);
            x.put("shrink",fit.weight);x.put("contrast",Arrays.asList(fit.delta));return x;
        }
    }
    TripleSearchR24(TriplePanelR24 data,String op,int phase,Set<Long> seenPrograms){
        require(kind(op)&&phase>=0);
        panel=data;law=op;iteration=phase;
        for(long r:seenPrograms)blocked.add(topology(r));
    }
    static boolean better(Candidate c,Candidate best){
        return best==null||c.merit>best.merit||c.merit==best.merit&&c.program<best.program;
    }
    void inspect(String role,long r){
        require(valid(r)&&trials.size()<CAP);
        CooperativeContinuationR26.poll();
        boolean duplicate=blocked.contains(topology(r));
        if(duplicate)seen++;
        boolean turn=TURN.equals(law);
        var table=panel.inspect(r,turn);
        var values=new ArrayList<Object>();
        trials.add(Arrays.asList(role,Long.toString(r),Arrays.asList(table.support),duplicate,values));
        for(int p=0;p<K;p++){
            positions++;
            var fit=new TripleContrastR24.Fit();
            if(!fit.solve(table,p,turn)){values.add(null);continue;}
            supported++;
            var c=new Candidate(role,p+1,r,table,fit,panel.cuts[2]-panel.from);
            values.add(Arrays.asList(c.merit,fit.gain,fit.direction));
            if(duplicate)continue;
            if(better(c,choice))choice=c;
            if(better(c,roles.get(role)))roles.put(role,c);
        }
    }
    void search(long before,long other){
        require(induction==null);
        induction=new TripleInductionR24(panel,TURN.equals(law),iteration,before,other);
        induction.pursue(this::inspect);
        require(induction.distinct==trials.size());
    }
    Map<String,Object> report(){
        var m=panel.record();
        m.put("law",law);m.put("iteration",iteration);m.put("graph",induction.record());
        m.put("positions",positions);m.put("supported",supported);m.put("paths",trials.size());
        m.put("seen",seen);m.put("checksum",digest(trials));
        m.put("champion",choice==null?null:choice.view());
        m.put("confirmed",choice!=null&&choice.fit.consistent());
        var pool=new ArrayList<Object>();for(var c:roles.values())pool.add(c.view());
        m.put("roles",pool);return m;
    }
}
