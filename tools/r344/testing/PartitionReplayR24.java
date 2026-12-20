package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Re-open frozen programs on exposed prefixes only. Standard output
 * must reproduce the original event stream for each registered child.
 * Standard error contains only interval counts; it separates data
 * visibility, eligibility of each operand, cold state and action timing.
 */
public final class PartitionReplayR24 {
    static final class Frozen {
        final Program record;
        final PolicySpecR27 left,right;
        final Map<String,Object> plan;
        Frozen(Frame f,Map<String,Object> step){
            plan=row(step.get(ActionStudyR24.KEY+PARTITION));
            var event=row(step.get(ActionStudyR24.PAIR+PARTITION));
            check(Boolean.FALSE.equals(event.get("formal"))&&Boolean.FALSE.equals(plan.get("formal")));
            left=PolicySpecR27.parse((String)event.get("primary"));right=PolicySpecR27.parse((String)event.get("secondary"));
            var s=PolicySpecR27.parse((String)event.get("executable"));
            check(PARTITION.equals(s.ast.op)&&s.position==left.position&&s.position==right.position);
            check(s.ast.kids[0].equals(left.ast)&&s.ast.kids[1].equals(right.ast));
            check(plan.get("left").equals(left.policyHash())&&plan.get("right").equals(right.policyHash()));
            check(plan.get("child").equals(s.policyHash())&&plan.get("dataset").equals(f.d.datasetHash));
            record=new Program(f,s,1.);
        }
    }

    static void confirmBasis(EvalContextR27 c,Frozen entry){
        var p=entry.plan;
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        same(cuts,p.get("cuts"));
        int gen=count(p,"generation",100000);
        long charged=ActionStudyR24.cost(c,new PolicySpecR27[]{entry.left,entry.right},PARTITION);
        check(charged==ResearchSignalR24.number(p.get("units")));
        var blocked=new TreeSet<Integer>();
        for(Object item:(List<?>)row(p.get("basis")).get("blocked"))
            check(blocked.add(Math.toIntExact(ResearchSignalR24.number(item))));
        var fresh=new LinkedHashMap<String,Object>();
        int path=ActionBasisR24.select(c,new PolicySpecR27[]{entry.left,entry.right},PARTITION,
                gen,cuts[1],count(p,"removed",Integer.MAX_VALUE),count(p,"kept",Integer.MAX_VALUE),
                blocked,fresh);
        check(path==count(p,"path",Integer.MAX_VALUE)&&path==ActionSetR24.path(entry.record.model.ast));
        same(fresh,p.get("basis"));
    }

    // Independent enumeration of all permitted boundary completions.
    // The production model carries fractional coordinates; this reader
    // has only the raw ten logits and tie comparisons.
    static final class Seats {
        int[] ways=new int[K];
        int count,strict;
        boolean enumerate(double[] v){
            int above=0,equal=0;
            for(int i=0;i<K;i++){
                int greater=0,same=0;
                for(double z:v){if(z>v[i])greater++;if(z==v[i])same++;}
                if(greater+same<=3)above|=1<<i;
                else if(greater<3)equal|=1<<i;
            }
            count=0;strict=0;Arrays.fill(ways,0);
            for(int sub=equal;;sub=(sub-1)&equal){
                if(Integer.bitCount(above|sub)==3){
                    count++;strict=above|sub;
                    for(int j=0;j<K;j++)ways[j]+=(strict>>>j)&1;
                }
                if(sub==0)break;
            }
            check(count>=1&&count<=120&&Arrays.stream(ways).sum()==3*count);
            if(count>1)strict=0;
            return count==1;
        }
        boolean varies(){
            for(int j=1;j<K;j++)if(ways[j]!=ways[0])return true;
            return false;
        }
    }

    static int open(int i,int end,ReplayDatasetR27 d){
        for(int j=i+1;j<end&&j<=i+WAIT;j++){
            if(!d.consecutive(j,j-i))return -1;
            if(d.legacyIdentityR31)return j;
            if(d.causal.before(j-1)<=0||d.causal.before(j)<=d.causal.before(j-1))return -1;
            if(d.recordedDrawKnownByR341(i,d.causal.before(j)))return j;
        }
        return -1;
    }
    static void confirmUpdate(Audit a,Frozen e){
        var p=ActionStudyR24.evidence(a);
        p.put("partition",ContrastPartitionR24.ABI);
        p.put("partitionGrowth",a.partGrown);p.put("partitionPruned",a.partPruned);
        p.put("partitionJoint",a.partJoint);p.put("partitionNested",a.partNested);
        p.put("partitionRestarts",a.partRebuild);p.put("partitionStale",a.partStale);
        p.put("partitionPaired",a.partPaired);p.put("partitionGroups",a.partWinners);
        p.put("partitionOverlap",a.partOverlap);p.put("partitionCommonHits",a.partCommonHits);
        p.put("partitionTied",a.partTied);p.put("partitionResolved",a.partResolved);
        same(p,e.plan.get("forward"));
    }

    static int[] paired(ReplayEvaluatorR27.Trace t,ReplayEvaluatorR27.Trace other,int from,int to){
        int[] b=new int[13];
        for(int i=from;i<to;i++){
            boolean a=t.act[i]&&!t.skipped[i],c=other.act[i]&&!other.skipped[i];
            if(a){b[0]++;b[1]+=t.hit[i];}
            if(c){b[2]++;b[3]+=other.hit[i];}
            if(a&&c){
                b[4]++;b[5]+=t.hit[i];b[6]+=other.hit[i];
                int l=0,r=0;
                for(int j=0;j<3;j++){
                    l|=1<<t.k3[3*i+j];r|=1<<other.k3[3*i+j];
                }
                if(l==r)b[7]++;
                if(t.hit[i]>other.hit[i])b[8]++;
                if(t.hit[i]<other.hit[i])b[9]++;
            }
            if(!t.skipped[i]&&!other.skipped[i])b[10]++;
            if(t.skipped[i])b[11]++;
            if(other.skipped[i])b[12]++;
        }
        return b;
    }

    private static int[] subtract(int[] tail,int[] first){
        int[] values=new int[tail.length];
        for(int i=0;i<values.length;i++)values[i]=tail[i]-first[i];
        return values;
    }
    static void report(Frame f,Frozen e,int from,int to,Audit a,Audit train,
                       ReplayEvaluatorR27.Trace t,ReplayEvaluatorR27.Trace linear,ReplayEvaluatorR27.Trace two,
                       PolicyAstR27.ScoreInputR31 l,PolicyAstR27.ScoreInputR31 r,double[] raw){
        var clock=new OrbitSpectrumR24.Clock(f.d);
        var frame=new OrbitSpectrumR24.Frame();var node=e.record.model.ast;
        var left=new Seats();var right=new Seats();
        int[] overlap=new int[4],labels=new int[4],common=new int[4];
        double[] z=new double[K];
        int[] bins=new int[5*4];
        int resolved=0,paired=0,ambiguous=0,settled=0,delayed=0,unavailable=0;
        for(int i=0;i<to;i++){
            clock.advance(i);
            boolean linked=clock.source>=0&&frame.read(clock,address(node,2),address(node,3));
            boolean first=ReplayEvaluatorR27.logitsR24(node.kids[0],l,i,z);
            if(first)left.enumerate(z);
            boolean second=ReplayEvaluatorR27.logitsR24(node.kids[1],r,i,z);
            if(second)right.enumerate(z);
            if(!linked||!first||!second){
                check(!Double.isFinite(raw[i*K]));
                if(i>=from){check(t.skipped[i]);unavailable++;}
                continue;
            }
            boolean both=left.strict!=0&&right.strict!=0;
            int shared=both?Integer.bitCount(left.strict&right.strict):4;
            if(i>=from){
                int at=4*shared;
                bins[at]++;
                if(!t.skipped[i]){
                    bins[at+1]++;
                    if(t.act[i]){bins[at+2]++;bins[at+3]+=t.hit[i];}
                }
            }
            int arrival=open(i,to,f.d);
            if(arrival<from)continue;
            settled++;if(arrival>i+1)delayed++;
            if(!both){
                ambiguous++;
                if(left.varies()||right.varies())resolved++;
                continue;
            }
            int y=f.d.draws[i][e.record.model.position-1]-1;
            int side=((left.strict>>>y)&1)+2*((right.strict>>>y)&1);
            paired++;overlap[shared]++;labels[side]++;
            if(side==3)common[shared]++;
        }
        Audit base=train==null?new Audit():train;
        check(unavailable==a.missing-base.missing&&settled==a.learned-base.learned&&delayed==a.late-base.late);
        check(paired==a.partPaired-base.partPaired&&ambiguous==a.partTied-base.partTied);
        check(resolved==a.partResolved-base.partResolved);
        check(Arrays.equals(labels,subtract(a.partWinners,base.partWinners)));
        check(Arrays.equals(common,subtract(a.partCommonHits,base.partCommonHits)));
        check(Arrays.equals(overlap,subtract(a.partOverlap,base.partOverlap)));
        var m=new LinkedHashMap<String,Object>();
        m.put("part",from==0?"TRAIN":"SELECT");m.put("origin",e.record.source.index);
        m.put("frame",f.index);m.put("hash",e.record.key);
        m.put("length",to-from);m.put("bins",bins);
        m.put("groups",labels);m.put("common",common);m.put("overlap",overlap);
        m.put("counts",new int[]{unavailable,settled,delayed,paired,ambiguous,resolved,
                a.partGrown-base.partGrown,a.partPruned-base.partPruned,a.partNested-base.partNested,
                a.partJoint-base.partJoint,a.partRebuild-base.partRebuild,a.partStale-base.partStale});
        if(linear!=null){
            m.put("linear",paired(t,linear,from,to));m.put("pair",paired(t,two,from,to));
        }
        m.put("formal",false);m.put("independent",false);System.err.println(JsonR27.write(m));
    }
    static void run(Frame f,EvalContextR27 c,Frozen e){
        var p=e.record;
        var s=p.model;
        check(f==p.source||p.source.last<f.start);
        if(f==p.source)confirmBasis(c,e);
        Audit train=new Audit(),full=new Audit();
        double[] raw=new double[f.s.selectTo*10];
        try(var a=c.borrowScoresR24(e.left,f.s.selectTo);var b=c.borrowScoresR24(e.right,f.s.selectTo)){
            var first=ActionStudyR24.trial(c,s,f.s.trainTo,a,b,Cut.FULL,train,raw,null);
            if(f==p.source)confirmUpdate(train,e);
            report(f,e,0,f.s.trainTo,train,null,first,null,null,a,b,raw);
            var t=ActionStudyR24.trial(c,s,f.s.selectTo,a,b,Cut.FULL,full,raw,null);
            var alt=new double[raw.length];
            var linear=ActionStudyR24.trial(c,s,f.s.selectTo,a,b,Cut.LINEAR,null,alt,null);
            var two=ActionStudyR24.trial(c,s,f.s.selectTo,a,b,Cut.QUADRATIC,null,alt,null);
            report(f,e,f.s.selectFrom,f.s.selectTo,full,train,t,linear,two,a,b,raw);
            boolean here=p.source==f;
            consume(p,f,t,here?"DEVELOP":"LATER_EXPOSED",null,null,
                    here?count(e.plan,"generation",Integer.MAX_VALUE):-1);
        }
        c.releaseRetiredR31(e.left);c.releaseRetiredR31(e.right);
    }
    public static void main(String[] args)throws Exception{
        var all=frames();var cases=new ArrayList<Frozen>();
        try(var in=new BufferedReader(new InputStreamReader(new FileInputStream(args[0]),StandardCharsets.UTF_8))){
            String line;
            while((line=in.readLine())!=null){
                var rec=row(JsonR27.parse(line));
                if(!"generation".equals(rec.get("kind")))continue;
                check(count(rec,"holdoutAccesses",0)==0);
                if(rec.get(ActionStudyR24.PAIR+PARTITION)==null)continue;
                var answer=row(rec.get(ActionStudyR24.PAIR+PARTITION));
                if(answer.get("executable")==null)continue;
                int idx=count(rec,"frame",all.size()-1);
                for(var f:all)if(f.index==idx)cases.add(new Frozen(f,rec));
            }
        }
        check(!cases.isEmpty());
        long last=Long.MIN_VALUE;
        for(Frame f:all){
            if(f.known==0||f.observed==0||f.start<=last)continue;
            last=f.last;
            check(f.s.trainFrom==0&&f.s.trainTo==f.s.selectFrom&&f.s.selectTo<=f.s.holdoutFrom);
            try(var cache=new FeatureCacheR27(f.d);var c=new EvalContextR27(cache,f.s,null)){
                for(var e:cases)if(f==e.record.source||e.record.source.last<f.start)run(f,c,e);
            }
        }
    }
}
