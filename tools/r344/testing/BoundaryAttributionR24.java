package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Decompose a policy contrast on the exact same opportunities.
 * Full - alternative = re-ranking at full action times plus re-timing
 * with the alternative ranking fixed, plus changes in score availability.
 * Signed values are development units in tenths, never real bookings.
 */
public final class BoundaryAttributionR24 {
    private static final class Cell{
        int issues,available,full,base,fullHits,baseHits,matched,plus,minus,changes,rank,timing,coverage;
        int jointlyScored,fullRankHits,controlRankHits;
        double pSum,loss;
        static int paid(Trace t,int i){return !t.skipped[i]&&t.act[i]?99*t.hit[i]-30:0;}
        void see(Trace a,Trace b,int i){
            issues++;
            boolean x=!a.skipped[i],y=!b.skipped[i],on=x&&a.act[i],other=y&&b.act[i];
            if(x){
                available++;loss-=StrictMath.log(a.pActual[i]);
                if(on){full++;fullHits+=a.hit[i];pSum+=a.pHit[i];}
            }
            if(other){base++;baseHits+=b.hit[i];}
            if(!x||!y){coverage+=paid(a,i)-paid(b,i);return;}
            jointlyScored++;fullRankHits+=a.hit[i];controlRankHits+=b.hit[i];
            if(on){
                matched++;
                if(a.signature(i)!=b.signature(i))changes++;
                if(a.hit[i]>b.hit[i])plus++;
                if(a.hit[i]<b.hit[i])minus++;
                rank+=99*(a.hit[i]-b.hit[i]);
            }
            timing+=((on?1:0)-(other?1:0))*(99*b.hit[i]-30);
        }
        Map<String,Object> row(){
            if(rank+timing+coverage!=99*(fullHits-baseHits)-30*(full-base)||rank!=99*(plus-minus))
                throw new IllegalStateException("R24_EDGE_DECOMPOSITION");
            var r=new LinkedHashMap<String,Object>();
            r.put("issues",issues);r.put("available",available);r.put("loss",loss);r.put("predicted",pSum);
            r.put("actions",full);r.put("baseActions",base);r.put("hits",fullHits);r.put("baseHits",baseHits);
            r.put("jointScored",jointlyScored);r.put("fullRankHits",fullRankHits);r.put("controlRankHits",controlRankHits);
            r.put("matched",matched);r.put("changed",changes);r.put("rescued",plus);r.put("lost",minus);
            r.put("reorderTenths",rank);r.put("retimeTenths",timing);r.put("availabilityTenths",coverage);
            return r;
        }
    }
    static void report(Frame f,Program p,Trace full,Trace other,int control){
        Cell[] parts=new Cell[7];Arrays.setAll(parts,i->new Cell());
        for(int i=f.s.selectFrom;i<f.s.selectTo;i++){
            parts[0].see(full,other,i);
            int cadence=f.d.causal.consecutive(i,12)?1:f.d.causal.consecutive(i,1)?2:3;
            parts[cadence].see(full,other,i);
            int third=(i-f.s.selectFrom)*3/f.s.selectSize();
            parts[4+third].see(full,other,i);
        }
        var m=new LinkedHashMap<String,Object>();
        m.put("origin",p.source.index);m.put("frame",f.index);m.put("hash",p.key);
        m.put("mode",new String[]{"LEFT","RIGHT","NO_SWAP","NO_INTERACTION","NO_CREDIT","NO_OPPORTUNITY"}[control]);
        String[] names={"all","continuous","restart","late","first","middle","last"};
        for(int i=0;i<parts.length;i++)m.put(names[i],parts[i].row());
        System.out.println(JsonR27.write(m));
    }
    public static void main(String[] args)throws Exception{
        var all=frames();
        var list=new ArrayList<Program>();
        try(var in=new java.io.BufferedReader(new java.io.InputStreamReader(
                new java.io.FileInputStream(args[0]),"UTF-8"))){
            for(String line;(line=in.readLine())!=null;){
                String[] p=line.split(" ",4);
                Frame f=all.stream().filter(a->a.index==Integer.parseInt(p[0])).findFirst().get();
                PolicySpecR27 candidate=PolicySpecR27.parse(p[3]);
                if(!candidate.policyHash().equals(p[1])||!BoundaryRankR24.kind(candidate.ast.op))
                    throw new IllegalArgumentException("R24_BOUNDARY_ORIGIN");
                list.add(new Program(f,candidate,Double.parseDouble(p[2])));
            }
        }
        Map<String,double[]> original=new HashMap<>();
        for(Frame f:all){
            if(f.index!=3&&f.index!=1&&f.index!=0)continue;
            try(var cache=new FeatureCacheR27(f.d);var c=new EvalContextR27(cache,f.s,null)){
                for(Program p:list){
                    if(p.source!=f&&p.source.last>=f.start)continue;
                    String id=p.source.index+"/"+p.key;
                    var pair=SwitchContrastR24.arms(p.model);
                    if(p.source==f)original.put(id,new double[]{c.temperature(pair[0]),c.temperature(pair[1])});
                    var full=c.selectTrace(p.model,p.scale);
                    int arms=OpportunityClockR24.OP.equals(p.model.ast.op)?6:PairedClockR24.OP.equals(p.model.ast.op)?5:4;
                    for(int i=0;i<arms;i++){
                        var control=i<2?c.selectTrace(pair[i],original.get(id)[i]):
                                SwitchContrastR24.without(c,p.model,f.s.trainFrom,f.s.selectTo,p.scale,i);
                        report(f,p,full,control,i);
                    }
                }
            }
        }
    }
}
