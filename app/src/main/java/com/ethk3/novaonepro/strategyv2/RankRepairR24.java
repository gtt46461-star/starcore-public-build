package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * A rank correction has to recover missed K3 outcomes, not just put more
 * probability on numbers the parent already ranked first. Learn on the early
 * prefix, then run the actual program, temperature fit and selector against
 * the same calendar as its parent. Neither inner half can see the outer
 * TRAIN tail, SELECT, a confirmation interval or a live observer.
 */
final class RankRepairR24 {
    static final String KEY="rankRepair", ABI="R24_K3_RANK_EXCHANGE_1";
    static final int WINDOW=4096, PROBE=480, MIN_FIT=160, MAX=SHAPES*2;
    static final long SCRATCH=1024L*1024;
    static long cost(int n){
        // Per admission and exact reconstruction. Dense work units are
        // conservative upper bounds, including the selector, not wall time.
        return 2L*(Math.min(WINDOW,n)*PAIRS*16L
            +(MAX+3L)*n*(3L*BirthGateR27.MAX_NODES+10L*ReplayEvaluatorR27.TEMPERATURES.length
                    +ReplayEvaluatorR27.QUANTILE_WINDOW+40L));
    }
    static final class Candidate {
        final int index,sign;
        final Node node;
        final Statistic statistic;
        final String operation;
        Candidate(int i,int polarity,Node tree,Statistic q,String op){
            index=i;sign=polarity;node=tree;statistic=q;operation=op;
        }
    }

    // Exact discrete derivative in the direction "truth versus the three
    // selected slots". A feature identical on all four contributes zero.
    // Distances in the two fit halves are not pooled before the sign check.
    private static void update(Statistic s,int g){
        if(g==0)return;
        s.active++;s.gradient+=g;s.information+=g*g;
    }
    static void scan(Statistic[] a,int[][] rows,int t,int y,int mask){
        int index=0;
        for(int u=1;u<3;u++)for(int v=u+1;v<=3;v++){
            int[] x=rows[t-u],z=rows[t-v];
            for(int l:x){
                int g=3*(l==y?1:0)-((mask>>>(l-1))&1);
                for(int r:z){
                    int h=3*(r==y?1:0)-((mask>>>(r-1))&1);
                    if(l==r){
                        update(a[index+1],g);update(a[index+2],g);
                    }else{
                        update(a[index],g-h);update(a[index+1],g+h);update(a[index+3],g+h);
                    }
                    index+=SHAPES;
                }
            }
        }
    }
    private static Statistic[] cells(){
        Statistic[] a=new Statistic[PAIRS*SHAPES];
        for(int k=0;k<a.length;k++)a[k]=new Statistic();
        return a;
    }
    static final class Counts {
        int scheduled,available,changed,both,raised,dropped,own,hits,ref,base,losing,longest,oldLoss,oldLongest;
        void see(Trace c,Trace p,int i){
            scheduled++;
            // Calendar returns count each executable arm, including actions
            // taken while the other lacked its inputs. Only the paired swap
            // requires both scores and both actions on this exact issue.
            boolean play=!c.skipped[i]&&c.act[i],parent=!p.skipped[i]&&p.act[i];
            if(!c.skipped[i]&&!p.skipped[i])available++;
            if(play){
                own++;hits+=c.hit[i];
                if(c.hit[i]==1)losing=0;else longest=Math.max(longest,++losing);
            }
            if(parent){
                ref++;base+=p.hit[i];
                if(p.hit[i]==1)oldLoss=0;else oldLongest=Math.max(oldLongest,++oldLoss);
            }
            if(play&&parent){
                both++;
                if(c.signature(i)!=p.signature(i))changed++;
                if(c.hit[i]>p.hit[i])raised++;
                if(c.hit[i]<p.hit[i])dropped++;
            }
        }
        // Tenths of the historical development units. +6.9 on a hit and
        // -3.0 on a miss, as in AppConfig. This is a contrast, never a booking.
        int net(){return 99*(hits-base)-30*(own-ref);}
        boolean eligible(){
            return available>=60&&both>=6&&own>=15&&ref>=15&&changed>0
                    &&raised>=dropped&&net()>0&&100*hits>=35*own
                    &&hits*ref>base*own&&longest<=oldLongest;
        }
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("span",scheduled);m.put("valid",available);m.put("joint",both);m.put("changed",changed);
            m.put("rescued",raised);m.put("harmed",dropped);m.put("actions",own);m.put("hits",hits);
            m.put("parentActions",ref);m.put("parentHits",base);m.put("longest",longest);
            m.put("parentLongest",oldLongest);m.put("netDeltaTenths",net());m.put("pass",eligible());
            return m;
        }
    }
    static boolean known(ReplayDatasetR27 d,int t,int until){
        return d.causal.label(t)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t,d.causal.before(until)));
    }

    static double scale(PolicySpecR27 s,EvalContextR27 c,ScopedScoresR31 scores,int stop,double[] rows){
        // Exclude labels that arrived after the *inner* fit even if the
        // outer training interval has since closed.
        for(int t=0;t<stop;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(!known(c.data,t,stop))Arrays.fill(rows,t*10,t*10+10,Double.NaN);
            else for(int j=0;j<10;j++)rows[t*10+j]=scores.at(t*10+j);
        }
        return ReplayEvaluatorR27.fitTemperature(s,rows,c.labels,c.split.trainFrom,stop);
    }
    static Trace run(EvalContextR27 c,PolicySpecR27 spec,int from,int to,double[] work){
        try(ScopedScoresR31 raw=c.borrowScoresR24(spec,to)){
            double tau=scale(spec,c,raw,from,work);
            return ReplayEvaluatorR27.runScopedR31(spec,raw,c.data,c.labels,tau,from,to);
        }
    }
    static final String TAIL="unseenK3Tail";
    /** The final TRAIN suffix is not used to choose a join or a lag.
     * Demand real swaps on it before allowing this correction to reproduce. */
    static void tail(EvalContextR27 c,PolicySpecR27 p,PolicySpecR27 child,int from,int to,
                     Map<String,Object> evidence){
        if(to!=c.split.trainTo||from<c.split.trainFrom||from>=to||c.labels!=c.data.draws)
            throw new IllegalArgumentException("R24_RANK_TAIL");
        var admission=c.cache.memoryBudgetR31().tryAcquire("R24_RANK_TAIL",
                MemoryBudgetR31.Kind.RESEARCH,SCRATCH+192L*c.data.size(),()->Thread.currentThread().isInterrupted());
        if(!admission.acquired())throw new MemoryBudgetR31.CapacityWait(admission.reason);
        try(MemoryBudgetR31.Lease lease=admission.lease){
            double[] work=new double[10*from];
            Trace a=run(c,child,from,to,work),b=run(c,p,from,to,work);
            Counts k=new Counts();
            for(int t=from;t<to;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(!known(c.data,t,to)){k.scheduled++;continue;}
                k.see(a,b,t);
            }
            var m=k.record();m.put("from",from);m.put("to",to);
            m.put("childScale",a.temperature);m.put("parentScale",b.temperature);
            m.put("cleared",k.eligible()&&k.raised>k.dropped);
            evidence.put(TAIL,m);
        }
    }
    static boolean clears(Map<?,?> record){
        Object plan=record.get(KEY);
        if(!(plan instanceof Map)||!"TRAIN_CHALLENGER".equals(((Map<?,?>)plan).get("state")))
            return !record.containsKey(TAIL);
        Object m=record.get(TAIL);
        return m instanceof Map&&Boolean.TRUE.equals(((Map<?,?>)m).get("cleared"))
                &&Objects.equals(record.get("child"),((Map<?,?>)plan).get("chosen"));
    }
    static Candidate choose(EvalContextR27 c,PolicySpecR27 p,int to,int depth,int avoid,
                            Map<String,Object> history){
        var m=new LinkedHashMap<String,Object>();
        history.put(KEY,m);
        m.put("version",ABI);m.put("scope","EXPLORATORY_TRAIN_ONLY");m.put("formal",false);
        if(to<1||to>c.split.trainTo||to>=c.data.size()||c.labels!=c.data.draws)
            throw new IllegalArgumentException("R24_RANK_BOUNDARY");
        if(p==null||p.meta==null||p.lr!=0||p.forget!=0||!p.fitTemperature||!"R24_STREAM".equals(p.meta.operator)||!ScoreCalendarR24.quantile(p)){
            m.put("state","UNSUPPORTED_PARENT");return null;
        }
        int end=to-PROBE,first=Math.max(c.split.trainFrom,end-WINDOW);
        if(end-first<MIN_FIT){
            m.put("state","SHORT_FIT");return null;
        }
        m.put("from",first);m.put("stop",end);m.put("probeTo",to);
        long bytes=SCRATCH+192L*c.data.size();
        var admission=c.cache.memoryBudgetR31().tryAcquire("R24_RANK_REPAIR",
                MemoryBudgetR31.Kind.RESEARCH,bytes,()->Thread.currentThread().isInterrupted());
        if(!admission.acquired())throw new MemoryBudgetR31.CapacityWait(admission.reason);
        try(MemoryBudgetR31.Lease lease=admission.lease){
            return compare(c,p,first,end,to,depth,avoid,m);
        }
    }
    private static Candidate compare(EvalContextR27 c,PolicySpecR27 p,int from,int stop,int to,
                                     int depth,int avoid,Map<String,Object> m){
        Statistic[][] splits={cells(),cells()};
        int[] n={0,0};
        Trace prefix;
        double[] work=new double[10*stop];
        try(ScopedScoresR31 scores=c.borrowScoresR24(p,stop)){
            double tau=scale(p,c,scores,stop,work);
            prefix=ReplayEvaluatorR27.runScopedR31(p,scores,c.data,c.labels,tau,from,stop);
        }
        int[] at=new int[stop-from];
        int count=0;
        for(int t=from;t<stop;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(!prefix.skipped[t]&&prefix.act[t]&&known(c.data,t,stop)
                    &&c.data.causal.consecutive(t,3))at[count++]=t;
        }
        m.put("usable",count);
        if(count>1)m.put("fitBoundary",at[count/2]);
        for(int k=0;k<count;k++){
            if((k&7)==0)CooperativeContinuationR26.poll();
            int t=at[k],half=k<count/2?0:1;
            int mask=0;
            for(int j=0;j<3;j++)mask|=1<<prefix.k3[3*t+j];
            if(Integer.bitCount(mask)!=3)throw new IllegalStateException("R24_RANK_NOT_K3");
            scan(splits[half],c.data.draws,t,c.labels[t][p.position-1],mask);n[half]++;
        }
        m.put("fitActions",Arrays.asList(n[0],n[1]));
        if(Math.min(n[0],n[1])<24){m.put("state","FEW_PARENT_ACTIONS");return null;}
        int[] best=new int[SHAPES];Arrays.fill(best,-1);
        double[] minGain=new double[SHAPES];
        for(int i=0;i<PAIRS*SHAPES;i++){
            int kind=i%SHAPES;
            if((avoid&(1<<kind))!=0)continue;
            var a=splits[0][i];var b=splits[1][i];
            if(a.gradient*b.gradient<=0)continue;
            double strength=Math.min(a.strength(),b.strength());
            if(strength>minGain[kind]){best[kind]=i;minGain[kind]=strength;}
        }
        Candidate leader=null;
        int top=0;
        Trace reference=run(c,p,stop,to,work);
        m.put("scale",reference.temperature);
        List<Object> rows=new ArrayList<>();
        m.put("challengers",rows);

        for(int index:best){
            if(index<0)continue;
            Statistic a=splits[0][index],b=splits[1][index],s=new Statistic();
            s.active=a.active+b.active;s.gradient=a.gradient+b.gradient;s.information=a.information+b.information;
            int sign=s.gradient>0?1:-1;
            Node base=op("zscore",p.ast),x=op("zscore",expression(index));
            if(sign<0)x=op("neg",x);
            // Contrast between two standardized scores or an interaction
            // suppressing the parent's signal outside a learned relation.
            for(String join:new String[]{"add","mul"}){
                Node tree=join.equals("add")?op(join,base,x):op(join,base,op("sigmoid",x));
                if(!BirthGateR27.fitsR24(tree,depth))continue;
                var child=p.withAst(tree,p.meta);
                if(!BirthGateR27.candidateContract(child).ok)continue;
                Trace candidate=run(c,child,stop,to,work);
                Counts[] folds={new Counts(),new Counts()};
                for(int t=stop;t<to;t++){
                    Counts half=folds[t<(stop+to)/2?0:1];
                    if(!known(c.data,t,to)){half.scheduled++;continue;}
                    half.see(candidate,reference,t);
                }
                Counts left=folds[0],right=folds[1];
                int rescued=left.raised+right.raised-left.dropped-right.dropped;
                boolean pass=left.eligible()&&right.eligible()&&rescued>0;
                int priority=pass?Math.min(left.net(),right.net()):0;
                var row=new LinkedHashMap<String,Object>();
                row.put("relation",index);row.put("sign",sign);row.put("join",join);
                row.put("formula",child.policyHash());row.put("scale",candidate.temperature);
                row.put("halves",Arrays.asList(left.record(),right.record()));row.put("priority",priority);
                rows.add(row);
                if(priority>top){
                    top=priority;
                    leader=new Candidate(index,sign,tree,s,join);
                    m.put("chosen",child.policyHash());
                }
            }
        }
        m.put("state",leader==null?"NO_DURABLE_SWAP":"TRAIN_CHALLENGER");
        return leader;
    }
    private RankRepairR24(){}
}
