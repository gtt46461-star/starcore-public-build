package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.*;
import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;

/**
 * Recover a pair field from the original permutation sequence. Grow a
 * path by composing moves selected for agreement between earlier and
 * later TRAIN residual matrices. Split points use time metadata only.
 * A structural choice here never grants an action, ticket or qualification.
 */
final class BondInductionR24 {
    static final int MIN=64,MAX_QUESTIONS=(ALPHABET+HISTORY-2)*K+(LIMIT-1)*(ALPHABET-1)+1;
    private final DrawAlgebraR24.Frame frame=new DrawAlgebraR24.Frame();
    private final ReplayDatasetR27 d;
    private final int target,early,middle,end;
    private final boolean odd;
    private final Map<String,Object> plan;
    private final List<Object> events=new ArrayList<>();
    private final List<Row> data=new ArrayList<>();
    private final int[] path=new int[K];
    private static final class Row {
        final int issue,origin,age,source;
        final byte[] motion=new byte[K*ALPHABET];
        Row(DrawAlgebraR24.Frame frame,int trueSlot){
            issue=frame.t;origin=frame.source;age=frame.t-origin;source=trueSlot;
            for(int i=0;i<ALPHABET;i++)for(int j=0;j<K;j++)motion[i*K+j]=(byte)frame.maps[i][j];
        }
        void apply(int word,int[] out){
            for(int s=0;s<K;s++)out[s]=s;
            for(int k=word;k!=0;k>>>=3){
                int i=K*((k&7)-1);
                for(int j=0;j<K;j++)out[j]=motion[i+out[j]];
            }
        }
    }
    private BondInductionR24(EvalContextR27 c,int target,String channel,int[] cuts,Map<String,Object> plan){
        d=c.data;this.target=target;this.plan=plan;odd=ODD.equals(channel);
        early=cuts[0];end=cuts[1];
        int n=0;
        for(int i=early;i<end;i++){
            if((i&31)==0)CooperativeContinuationR26.poll();
            if(frame.load(d,i,4))n++;
        }
        int mid=early;
        for(int good=0;good<n/2;mid++){
            if((mid&31)==0)CooperativeContinuationR26.poll();
            if(frame.load(d,mid,4))good++;
        }
        middle=mid;
    }
    private boolean collect(){
        if(middle<=early||middle>=end)return false;
        int[] in=new int[MAX_AGE],out=new int[MAX_AGE];
        for(int t=early;t<end;t++){
            if((t&15)==0)CooperativeContinuationR26.poll();
            if(!frame.load(d,t,4)||!RankRepairR24.known(d,t,t<middle?middle:end))continue;
            int actual=d.draws[t][target-1],s=0;
            while(s<K&&d.draws[frame.source][s]!=actual)s++;
            check(s<K);
            var r=new Row(frame,s);data.add(r);
            (t<middle?in:out)[r.age-1]++;
        }
        // Never pool a stale source with a punctual one in the matrix.
        int lag=0;
        for(int i=1;i<MAX_AGE;i++)if(Math.min(in[i],out[i])>Math.min(in[lag],out[lag]))lag=i;
        plan.put("splitAt",middle);plan.put("fitByLag",in);plan.put("readByLag",out);
        plan.put("age",lag+1);
        if(in[lag]<MIN||out[lag]<MIN)return false;
        int chosen=lag+1;
        data.removeIf(r->r.age!=chosen);
        return true;
    }
    private static final class Question {
        int word,anchor;
        double gain,support,norm,raw;
        double[] left,right;
        Question(int anchor,int word){this.anchor=anchor;this.word=word;}
        boolean beats(Question old){
            return old==null||gain>old.gain||gain==old.gain&&(length(word)<length(old.word)||
                    length(word)==length(old.word)&&(word<old.word||word==old.word&&anchor<old.anchor));
        }
        List<Object> summary(){return Arrays.asList(anchor+1,word,raw,norm,support,gain);}
    }
    private Question evaluate(int anchor,int word){
        CooperativeContinuationR26.poll();
        var q=new Question(anchor,word);
        // Main-effect null learned once from the earlier fold: the
        // historical distribution over the winner's *source slot*.
        double[] baseline=new double[K];
        Arrays.fill(baseline,.5);
        int count=0;
        for(var r:data){
            if(r.issue>=middle)break;
            baseline[r.source]++;count++;
        }
        for(int i=0;i<K;i++)baseline[i]/=count+5.;
        double[] a=q.left=new double[WIDTH],b=q.right=new double[WIDTH];
        int k=0;
        for(var r:data){
            if((k++&127)==0)CooperativeContinuationR26.poll();
            r.apply(word,path);
            double[] cells=r.issue<middle?a:b;
            int start=K*path[anchor];
            for(int s=0;s<K;s++)cells[start+path[s]]+=(s==r.source?1.:0)-baseline[s];
        }
        for(int i=0;i<WIDTH;i++)q.raw+=a[i]*a[i];
        double[] tmp=new double[K];
        project(a,0,odd,tmp);project(b,0,odd,tmp);
        double dot=0;
        for(int i=0;i<WIDTH;i++){
            q.norm+=a[i]*a[i];q.support+=b[i]*b[i];dot+=a[i]*b[i];
        }
        q.gain=dot/StrictMath.sqrt((1+q.norm)*(1+q.support));
        check(Double.isFinite(q.gain)&&q.norm<=q.raw+1.e-8);
        events.add(q.summary());
        return q;
    }
    // Elementary motions generate the path algebra. Composing all the
    // chronological edges to an older observation is also a primitive
    // baseline; it may reveal an interaction with no one-step effect.
    private Question grow(int failure,int retained){
        plan.put("comparisons",events);
        Question start=null,best=null;
        int agePath=1;
        var seen=new HashSet<Integer>();
        for(int edge=1;edge<=ALPHABET+HISTORY-2;edge++){
            int word=edge;
            if(edge>ALPHABET){
                agePath=append(agePath,1+2*(edge-ALPHABET));word=agePath;
            }
            for(int anchor=0;anchor<K;anchor++){
                int key=(anchor+1)<<16|word;
                if(key==failure)continue;
                seen.add(key);
                var x=evaluate(anchor,word);
                if(x.beats(start))start=x;
                if(valid(PATH,anchor+1,word)&&x.beats(best))best=x;
            }
        }
        if(retained!=0&&retained!=failure&&seen.add(retained)){
            var q=evaluate((retained>>>16)-1,retained&65535);
            if(q.beats(start))start=q;
            if(q.beats(best))best=q;
        }
        check(start!=null&&best!=null);
        plan.put("firstChoice",start.summary());
        var pathDecisions=new ArrayList<Object>();
        var seed=start;
        // On a failed pair, grow an alternative suffix from its prefix.
        // The original can't repeat and its old score is never reused.
        if(failure!=0){
            int broken=failure&65535;
            int cut=(1<<(3*(length(broken)-1)))-1;
            seed=new Question((failure>>>16)-1,broken&cut);
            plan.put("mutatedPrefix",Arrays.asList(seed.anchor+1,seed.word));
        }
        while(length(seed.word)<LIMIT){
            Question next=null;
            for(int step=1;step<=ALPHABET;step++){
                int code=append(seed.word,step),key=(seed.anchor+1)<<16|code;
                if(key==failure||!valid(PATH,seed.anchor+1,code)||!seen.add(key))continue;
                var q=evaluate(seed.anchor,code);
                if(q.beats(next))next=q;
                if(q.beats(best))best=q;
            }
            if(next==null)break;
            pathDecisions.add(next.summary());seed=next;
        }
        check(events.size()<=MAX_QUESTIONS);
        plan.put("growth",pathDecisions);
        return best;
    }
    static boolean validPath(int key){
        return key>0&&valid(PATH,key>>>16,key&65535);
    }
    static PolicySpecR27 policy(String channel,int target,int generation,int anchor,int path){
        var n=PolicyAstR27.op(channel,PolicyAstR27.leaf(PATH,anchor,path));
        return new PolicySpecR27(n,target,PolicySpecR27.Rule.SCORE_QUANTILE,0,OpportunityClockR24.RATE,
                1,false,0,0,IdeaFamilyR27.meta("I05",BondStudyR24.operator(channel),generation,
                (long)target<<32|((long)anchor<<16)|path,
                "从完整位置映射提取配对剩余作用，按前后训练段一致性组合路径 "+n));
    }
    static PolicySpecR27 select(EvalContextR27 c,int gen,String channel,int target,int failed,int survived,
                                 int[] v,Map<String,Object> plan){
        check(kind(channel)&&c.labels==c.data.draws&&v[4]==c.split.trainTo
                &&(failed==0||validPath(failed))&&(survived==0||validPath(survived)));
        var fit=new BondInductionR24(c,target,channel,v,plan);
        if(!fit.collect()){plan.put("state","NO_PAIRED_HISTORY");return null;}
        var winner=fit.grow(failed,survived);
        int path=(winner.anchor+1)<<16|winner.word;
        check(path!=failed&&validPath(path));
        plan.put("path",path);plan.put("choice",winner.summary());
        plan.put("fitMatrix",winner.left);plan.put("laterMatrix",winner.right);
        if(!(winner.gain>0&&winner.norm>1.e-9&&winner.support>1.e-9)){
            plan.put("state","NO_ALIGNED_INTERACTION");return null;
        }
        return policy(channel,target,gen,winner.anchor+1,winner.word);
    }
}
