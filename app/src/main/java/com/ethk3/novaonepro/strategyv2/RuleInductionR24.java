package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;

/**
 * Induce a gate for one existing prediction family. The error gradient
 * chooses opposing atoms locally at each recursive split. No numeric
 * threshold, literal digit, random seed or pre-written rule is selected.
 * Existing rules stay the reference. A binding outside this class owns
 * the chronology, budget, anti-duplication and independent comparisons.
 */
final class RuleInductionR24 {
    private static final int MIN_SIDE=24,WIDTH=12;
    static final int WORK=16384+ChoiceGeometryR24.MAX_WORK+SetRegimeR24.WORK;
    private final List<Object> motion=new ArrayList<>();
    private final List<Object> coupled=new ArrayList<>();
    private final boolean geometry;
    private final List<Object> proposals=new ArrayList<>();
    private final int forbidden;
    private int queries;
    static final class Example {
        final double[] inputs;
        final int hit,segment;
        final boolean act;
        Example(double[] values,int hit){this(values,hit,false);}
        Example(double[] values,int hit,boolean act){this(values,hit,act,-1);}
        Example(double[] values,int hit,boolean act,int segment){
            inputs=values;this.hit=hit;this.act=act;this.segment=segment;
        }
    }
    private RuleInductionR24(int forbidden,boolean geometry){this.forbidden=forbidden;this.geometry=geometry;}
    private static double entropyCost(int n,int h){
        if(h==0||h==n)return 0;
        return h*StrictMath.log(n/(double)h)+(n-h)*StrictMath.log(n/(double)(n-h));
    }
    private static int[] leaf(int n,int hits){
        // Require the lower end of the one-sided Wilson interval to
        // clear the fixed reference. A tiny positive point estimate is
        // not enough. The interval does not account for tree discovery
        // and never serves as qualification or held-out evidence.
        return new int[]{n>=MIN_SIDE&&StatsR27.wilson(hits,n,StatsR27.Z95_ONE_SIDED)[0]>StatsR27.BASE?TAKE:WAIT};
    }
    private static int hits(List<Example> sample){
        int n=0;for(var r:sample)n+=r.hit;return n;
    }
    static final class Error {
        final double[] sx=new double[N],sx2=new double[N],xy=new double[N];
        int n,hits;final int[] counts=new int[N],wins=new int[N];
        void add(Example r){
            n++;hits+=r.hit;
            for(int k=0;k<N;k++){
                double value=r.inputs[k];if(!Double.isFinite(value))continue;
                counts[k]++;wins[k]+=r.hit;
                sx[k]+=value;sx2[k]+=value*value;xy[k]+=r.hit*value;
            }
        }
        int extreme(int sign,int exclude,int limit){
            double best=0;
            int index=-1;
            for(int i=0;i<limit;i++){
                if(i==exclude||counts[i]*2<n)continue;
                int count=counts[i];
                double centered=sx2[i]-sx[i]*sx[i]/count;
                if(centered<=1.e-12)continue;
                double value=sign*(xy[i]-sx[i]*wins[i]/count)/StrictMath.sqrt(centered);
                if(value>best){index=i;best=value;}
            }
            return index;
        }
    }
    private static void add(Set<Integer> alternatives,int op,int x,int y,int z){
        if(alternatives.size()>=WIDTH||x<0||y<0||z<0||x==y||op!=TEST&&(x==z||y==z))return;
        alternatives.add(compare(op,Math.min(x,y),Math.max(x,y),z));
    }
    private static Set<Integer> propose(Error e,int limit){
        int plus=e.extreme(1,-1,limit),otherPlus=e.extreme(1,plus,limit);
        int minus=e.extreme(-1,-1,limit),otherMinus=e.extreme(-1,minus,limit);
        var out=new LinkedHashSet<Integer>();
        add(out,TEST,plus,minus,0);
        for(int sign:new int[]{1,-1}){
            int a=sign>0?plus:minus,b=sign>0?otherPlus:otherMinus,c=sign>0?minus:plus;
            if(a<0)continue;
            // Compare each nominated coordinate with its own natural
            // reference, the trailing location or spread in the same units.
            int ref=a>=DrawAlgebraR24.RAW?8:(a>=10&&a<=14||a>=18)?18:15;
            add(out,TEST,a,ref,0);add(out,MIDPOINT,a,b,c);add(out,GEOMETRIC,a,b,c);
            add(out,GEOMETRIC,a,b,ref);add(out,SAME_SIDE,a,c,ref);
        }
        add(out,SAME_SIDE,plus,otherPlus,minus);
        add(out,SAME_SIDE,minus,otherMinus,plus);
        return out;
    }
    private int[] grow(List<Example> rows,int depth,int path,Set<Integer> used){
        CooperativeContinuationR26.poll();
        int n=rows.size(),y=hits(rows);
        int[] fallback=leaf(n,y);
        if(depth==MAX_DEPTH||n<2*MIN_SIDE||y==0||y==n)return fallback;
        var e=new Error();
        for(var row:rows)e.add(row);
        // Long-window terms require their own residual and time checks.
        // A large single-block correlation alone cannot make one usable.
        var candidates=propose(e,geometry?ChoiceGeometryR24.END:ChoiceGeometryR24.FIRST);
        int temporal=geometry?SetRegimeR24.nominate(rows,motion,path):0;
        if(temporal!=0)candidates.add(temporal);
        int joint=geometry?RuleCouplingR24.nominate(rows,coupled,path):0;
        if(joint!=0)candidates.add(joint);
        candidates.removeAll(used);if(depth==0)candidates.remove(forbidden);
        int selected=0;
        // MDL charge for the two fitted rates vs. one and for identifying
        // the split. No support, no executable branch.
        double best=.5*StrictMath.log(n)+StrictMath.log(Math.max(1,candidates.size()));
        for(int op:candidates){
            CooperativeContinuationR26.poll();
            int m=0,h=0,known=0,success=0;
            for(var row:rows)if(supported(op,row.inputs)){
                known++;success+=row.hit;
                if(test(op,row.inputs)){m++;h+=row.hit;}
            }
            queries++;
            if(2*known<n||m<MIN_SIDE||m>known-MIN_SIDE)continue;
            double gain=(entropyCost(known,success)-entropyCost(m,h)-entropyCost(known-m,success-h))*known/n;
            // A nominated joint table pays for the whole projection
            // space. Unsupported rows cannot earn an improvement.
            if(op==joint)gain-=StrictMath.log(RuleCouplingR24.DIM);
            if(op==temporal)gain-=StrictMath.log(SetRegimeR24.DIM);
            if(gain>best){best=gain;selected=op;}
        }
        proposals.add(Arrays.asList(path,n,y,new ArrayList<>(candidates),selected,best));
        if(selected==0)return fallback;
        var yes=new ArrayList<Example>();var no=new ArrayList<Example>();
        for(var row:rows)if(supported(selected,row.inputs))(test(selected,row.inputs)?yes:no).add(row);
        used.add(selected);
        int[] a=grow(yes,depth+1,path*2,used),b=grow(no,depth+1,path*2+1,used);
        used.remove(selected);
        if(Arrays.equals(a,b))return a;
        int[] tree=new int[1+a.length+b.length];tree[0]=selected;
        System.arraycopy(a,0,tree,1,a.length);System.arraycopy(b,0,tree,1+a.length,b.length);
        return tree;
    }
    static RuleProgramR24 learn(List<Example> rows,int exclude,Map<String,Object> plan){
        return learn(rows,exclude,plan,true);
    }
    static RuleProgramR24 learn(List<Example> rows,int exclude,Map<String,Object> plan,boolean geometry){
        var fit=new RuleInductionR24(exclude,geometry);
        int[] tree=fit.grow(rows,0,1,new HashSet<>());
        plan.put("steps",fit.proposals);plan.put("available",rows.size());
        plan.put("couplings",fit.coupled);
        if(geometry&&rows instanceof SetRegimeR24.Ordered)
            plan.put(SetRegimeR24.CALENDAR,((SetRegimeR24.Ordered)rows).clock.receipt());
        if(!fit.motion.isEmpty())plan.put(SetRegimeR24.KEY,fit.motion);
        plan.put("comparisons",fit.queries+RuleCouplingR24.DIM*fit.coupled.size()+SetRegimeR24.DIM*fit.motion.size());
        if(tree.length==1||tree[0]==exclude)return null;
        var program=new RuleProgramR24(tree);
        plan.put("code",program.code());plan.put("depth",program.depth());
        return program;
    }

    static List<Example> examples(ReplayDatasetR27 d,ReplayEvaluatorR27.Trace tr,int begin,int end){
        check(tr.probabilityRows!=null&&begin>=0&&end<=tr.to);
        var rows=new SetRegimeR24.Ordered(begin,end);
        int[] moments=new int[end-begin];
        var frame=new Frame();var calendar=new ScoreCalendarR24();
        double[] ring=new double[ReplayEvaluatorR27.QUANTILE_WINDOW];
        int head=0,count=0;int[] order=new int[10];
        for(int t=0;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(t>0&&!d.consecutive(t,1)){head=count=0;calendar.clear();}
            var p=tr.probabilityRows[t];
            if(p==null)continue;
            ReplayEvaluatorR27.top3(p,order);
            double mass=Math.min(1,p[order[0]]+p[order[1]]+p[order[2]]);
            boolean physical=frame.bind(d,t);
            boolean ready=calendar.evaluate(frame,d.ordinals[t],mass,p,ring,head,count);
            ring[head]=mass;head=(head+1)%ring.length;count=Math.min(count+1,ring.length);
            if(!ready||t<begin||!physical)continue;
            boolean visible=Double.isFinite(frame.x[SetMotionR24.FIRST]);
            if(visible)rows.clock.offer(t);
            // The forecast counter above never inspects a hit, a skipped
            // label or the time of its future disclosure.
            if(tr.skipped[t]||!RankRepairR24.known(d,t,end))continue;
            moments[rows.size()]=visible?t:-1;
            rows.add(new Example(frame.x.clone(),tr.hit[t],tr.act[t]));
        }
        for(int i=0;i<rows.size();i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            if(moments[i]<0)continue;
            var v=rows.get(i);int level=rows.clock.account(d,moments[i]);
            if(level>=0)rows.set(i,new Example(v.inputs,v.hit,v.act,level));
        }
        return rows;
    }
    // All held statistics are paired. An identical policy earns no gain
    // even if it is unusually lucky on this exposed development cohort.
    static final class Fold {
        int n,wins,actions,oldWins,oldActions,changes;
        double advantage;
        Fold(ReplayDatasetR27 d,ReplayEvaluatorR27.Trace a,ReplayEvaluatorR27.Trace b,int begin,int end){
            for(int t=begin;t<end;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                if(!RankRepairR24.known(d,t,end))continue;
                check(a.skipped[t]==b.skipped[t]);
                if(a.skipped[t])continue;
                check(a.hit[t]==b.hit[t]&&a.pActual[t]==b.pActual[t]&&a.pHit[t]==b.pHit[t]);
                for(int j=0;j<3;j++)check(a.k3[3*t+j]==b.k3[3*t+j]);
                n++;if(b.act[t]){actions++;wins+=b.hit[t];}
                if(a.act[t]){oldActions++;oldWins+=a.hit[t];}
                if(a.act[t]!=b.act[t])changes++;
            }
            advantage=wins-oldWins-StatsR27.BASE*(actions-oldActions);
        }
        boolean stronger(){
            return n>=60&&actions>=12&&changes>=8&&100L*actions>=15L*n&&advantage>0&&100L*wins>=35L*actions;
        }
        List<Object> report(){return Arrays.asList(n,actions,wins,oldActions,oldWins,changes,advantage,stronger());}
    }
}
