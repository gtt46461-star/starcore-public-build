package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * Whole-field prior for the legacy scalar component laboratory. No
 * component can nominate an action. F is an issuing source, T a target
 * physical position. Shared inputs supply all F x T pairs, target-only
 * inputs supply their diagonal. Select a donor on the first half of
 * TRAIN, then measure the SAME signed, frozen forecast on each following
 * quarter. Scalar donor/recipient alignments never enter official scores.
 */
final class BoardIngredientsR24 {
    static final String ABI="R24_SOURCE_TRANSFER_BRACKET_1";
    static final int K=10;
    // Half-Brier advantage of a standardized contrast of slope 0.1.
    static final double UNIFORM_ADVANTAGE=.1*.1/(2*K);
    final int from,mid,late,end;
    final Map<String,Effect[]> selected=new TreeMap<>();
    final double[] effort=new double[K],mass=new double[K];
    final Effect[] lead=new Effect[K];
    String seal;
    private BoardIngredientsR24(int a,int b){
        if(a<0||b<=a||b!=ReplayEvaluatorR27.allowedRowsR24(b))
            throw new IllegalArgumentException("INGREDIENT_TRAIN_WINDOW");
        from=a;end=b;mid=a+(b-a)/2;late=a+(int)((b-a)*3L/4);
        Arrays.fill(mass,1.);
    }
    /** The signed prediction for standardized z is (1 + beta*z)/10.
     * Because sum(z)=0, sum(z²)=10, |z|<=3 and |beta|<=.30, it is
     * normalized, nonnegative, and its per-issue improvement over
     * uniform half-Brier equals (beta*z[truth] - beta²/2)/10.
     */
    static final class Effect {
        final int target;
        final Node atom;
        final int[] count=new int[3];
        final double[] sum=new double[3],square=new double[3];
        Effect(int tp,Node n){target=tp;atom=n;}
        void add(int block,double z){count[block]++;sum[block]+=z;square[block]+=z*z;}
        double estimate(){
            return count[0]<32?0.:Math.max(-.3,Math.min(.3,sum[0]/(32.+count[0])));
        }
        double discovery(){
            double a=estimate();return a*sum[0]-.5*a*a*count[0];
        }
        double lower(int block){
            int n=count[block];
            if(n<24)return Double.NEGATIVE_INFINITY;
            double a=estimate(),m=sum[block]/n,variance=Math.max(0.,square[block]/n-m*m);
            // A shrinkage score for exploration only. These correlated
            // rows are not an independent interval or a qualification.
            return (a*m-.5*a*a-Math.abs(a)*StrictMath.sqrt(variance/(n-1)))/K;
        }
        double credit(){return Math.max(0.,Math.min(lower(1),lower(2)));}
        Node signed(){return estimate()<0.?op("neg",atom):atom;}
        List<Object> record(){return Arrays.asList(target,atom.toString(),count,sum,square,estimate(),credit());}
    }
    static boolean structural(String k){
        return "cross".equals(k)||"crosscond".equals(k)||"trans1".equals(k)||"trans2".equals(k)||
                "knn".equals(k);
    }
    // A specific, legal operand is frozen; no post-selection redraw of
    // its lag or of the source position when compiling an admitted donor.
    static Node atom(String kind,int address,int setting){
        switch(kind){
            case "cross":return leaf(kind,address,setting);
            case "crosscond":case "gap":case "gaprank":case "neighbor":return leaf(kind,address);
            case "trans1":case "trans2":case "repeat":case "sumbucket":return leaf(kind);
            case "knn":return leaf(kind,3,20);
            case "fdecay":return leaf(kind,address,FeatureCacheR27.HALF_LIVES[1]);
            case "freq":case "freqnb":case "meangap":case "bigsmall":case "oddeven":
                return leaf(kind,address,FeatureCacheR27.WINDOWS[1]);
            default:throw new IllegalArgumentException("INGREDIENT_UNKNOWN_SOURCE");
        }
    }
    void scan(FeatureCacheR27 f,Node n,int only,int[] blocks,Effect[] best){
        CooperativeContinuationR26.poll();
        Effect[] tests=new Effect[K];
        for(int t=0;t<K;t++)if(only==0||t+1==only)tests[t]=new Effect(t+1,n);
        int a=n.ints.length==0?0:n.ints[0],b=n.ints.length<2?0:n.ints[1];
        double[] values=f.leaf(n.op,only,a,b);
        for(int i=from;i<end;i++){
            if((i&63)==0)CooperativeContinuationR26.poll();
            int block=blocks[i];
            if(block<0)continue;
            int k=i*K;
            double mean=0.,ss=0.;
            for(int j=0;j<K;j++)mean+=values[k+j];
            if(!Double.isFinite(mean))continue;
            mean/=K;
            for(int j=0;j<K;j++){double delta=values[k+j]-mean;ss+=delta*delta;}
            if(!(ss>1e-20)||!Double.isFinite(ss))continue;
            double scale=StrictMath.sqrt(K/ss);
            for(int tp=0;tp<K;tp++)if(tests[tp]!=null){
                int digit=f.data.draws[i][tp]-1;
                tests[tp].add(block,(values[k+digit]-mean)*scale);
            }
        }
        // No donor may be replaced based on either verification block.
        for(int p=0;p<K;p++)if(tests[p]!=null&&
                (best[p]==null||tests[p].discovery()>best[p].discovery()))best[p]=tests[p];
    }
    Effect[] sources(FeatureCacheR27 f,int[] blocks,String kind){
        var results=new Effect[K];
        if("crosscond".equals(kind)){
            // All 90 non-self directions with exact conditional inputs.
            for(int tp=1;tp<=K;tp++)for(int src=1;src<=K;src++)if(tp!=src)
                scan(f,atom(kind,src,0),tp,blocks,results);
        }else for(int src=1;src<=K;src++){
            int target=FeatureCacheR27.targetDependent(kind)?src:0;
            for(int lag=1;lag<=("cross".equals(kind)?3:1);lag++)
                scan(f,atom(kind,src,lag),target,blocks,results);
        }
        return results;
    }
    private void freeze(int generation){
        var record=new ArrayList<Object>();record.add(ABI);record.add(Arrays.asList(from,mid,late,end));
        for(var entry:selected.entrySet())for(int t=0;t<K;t++){
            Effect v=entry.getValue()[t];record.add(v.record());
            if(structural(entry.getKey())&&v.credit()>0.){
                mass[t]+=StrictMath.log1p(v.credit()/UNIFORM_ADVANTAGE);
                if(lead[t]==null||lead[t].credit()<v.credit())lead[t]=v;
            }
        }
        // Equal evidence rotates ties by generation rather than fixing
        // them to the first physical position on each launch.
        for(int i=0;i<K;i++)effort[i]=-((i+K-generation%K)%K)*1e-8;
        seal=StatsR27.sha256(JsonR27.write(record));
    }
    static BoardIngredientsR24 learn(EvalContextR27 ctx,String[] kinds,int generation){
        int from=ctx.split.trainFrom,end=ctx.split.trainTo;
        var result=new BoardIngredientsR24(from,end);
        if(ctx.labels!=ctx.data.draws)throw new IllegalArgumentException("INGREDIENT_REQUIRES_SOURCE");
        long bytes=(512L<<10)+1200L*end;
        var claim=ctx.cache.memoryBudgetR31().tryAcquire(ABI,MemoryBudgetR31.Kind.RESEARCH,bytes,
                ()->Thread.currentThread().isInterrupted());
        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);
        try(var lease=claim.lease){
            var input=new ArrayList<ReplayDatasetR27.Row>(end);
            int[] blocks=new int[end];
            for(int i=0;i<end;i++){
                if((i&63)==0)CooperativeContinuationR26.poll();
                var d=ctx.data;
                input.add(d.rowR31(i));
                int cut=i<result.mid?result.mid:i<result.late?result.late:end;
                blocks[i]=!d.causal.label(i)||d.causal.placeholder(i)||
                        !d.legacyIdentityR31&&!d.recordedDrawKnownByR341(i,d.causal.before(cut))?-1:
                        i<result.mid?0:i<result.late?1:2;
            }
            var train=ReplayDatasetR27.of(input);
            if(train.size()!=end)throw new IllegalArgumentException("INGREDIENT_PREFIX");
            try(var f=ctx.cache.shiftedWindowR24(train)){
                for(String kind:kinds){
                    if(result.selected.put(kind,result.sources(f,blocks,kind))!=null)
                        throw new IllegalArgumentException("INGREDIENT_REPEATED_KIND");
                }
            }
            result.freeze(generation);
            return result;
        }
    }
    int next(){
        int at=0;double total=0.;
        for(int p=0;p<K;p++){
            total+=mass[p];effort[p]+=mass[p];
            if(effort[p]>effort[at])at=p;
        }
        effort[at]-=total;return at+1;
    }
    void focus(IdeaFamilyR27.Context ic,int tp){
        if(tp<1||tp>K)throw new IllegalArgumentException("INGREDIENT_POSITION");
        for(var entry:selected.entrySet()){
            var v=entry.getValue()[tp-1];
            ic.leafWeight.put(entry.getKey(),1.+StrictMath.log1p(v.credit()/UNIFORM_ADVANTAGE));
        }
    }
    Node compose(String[] kinds,int tp,StatsR27.SplitMix rng,IdeaFamilyR27.Context ic){
        var first=lead[tp-1];
        var pool=new ArrayList<String>();
        for(String k:kinds)if(structural(k))pool.add(k);
        if(pool.isEmpty())throw new IllegalArgumentException("INGREDIENT_NO_STRUCTURAL_SOURCE");
        // A scalar ablation may start with a transition or retrieval
        // component. A surface classification alone cannot define a new
        // molecule here. The field parents have a separate joint contract.
        var chosen=first==null?IdeaFamilyR27.Grow.leaf(
                IdeaFamilyR27.Grow.pick(pool.toArray(new String[0]),ic,rng),tp,rng):first.signed();
        var rest=new ArrayList<String>();
        for(String kind:kinds)if(!kind.equals(first==null?chosen.op:first.atom.op))rest.add(kind);
        if(rest.isEmpty())throw new IllegalArgumentException("INGREDIENT_SECOND_SOURCE");
        String second=IdeaFamilyR27.Grow.pick(rest.toArray(new String[0]),ic,rng);
        var trial=selected.get(second)[tp-1];
        var other=trial.credit()>0?trial.signed():IdeaFamilyR27.Grow.leaf(second,tp,rng);
        Node pair=DerivedAtomR27.combine(op("zscore",chosen),op("zscore",other),rng);
        if(rng.chance(.5))return pair;
        var extra=IdeaFamilyR27.Grow.leaf(IdeaFamilyR27.Grow.pick(kinds,ic,rng),tp,rng);
        return DerivedAtomR27.combine(pair,op("zscore",extra),rng);
    }
    String note(int tp){
        var v=lead[tp-1];
        return " · 十位训练 "+from+"–"+end+" · 第 "+tp+" 位组件对照 · "+
                (v==null?"探索":v.signed()+" · 两段保守增益 "+v.credit())+" · "+seal.substring(0,12);
    }
}
