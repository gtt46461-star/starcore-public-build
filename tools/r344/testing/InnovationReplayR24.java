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
public final class InnovationReplayR24 {
    static final class Frozen {
        final Program record;
        final PolicySpecR27 left,right;
        final Map<String,Object> plan;
        Frozen(Frame f,Map<String,Object> step){
            plan=row(step.get(ActionStudyR24.KEY+INNOVATION));
            var event=row(step.get(ActionStudyR24.PAIR+INNOVATION));
            check(Boolean.FALSE.equals(event.get("formal"))&&Boolean.FALSE.equals(plan.get("formal")));
            left=PolicySpecR27.parse((String)event.get("primary"));right=PolicySpecR27.parse((String)event.get("secondary"));
            var s=PolicySpecR27.parse((String)event.get("executable"));
            check(INNOVATION.equals(s.ast.op)&&s.position==left.position&&s.position==right.position);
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
        long charged=ActionStudyR24.cost(c,new PolicySpecR27[]{entry.left,entry.right},INNOVATION);
        check(charged==ResearchSignalR24.number(p.get("units")));
        var blocked=new TreeSet<Integer>();
        for(Object item:(List<?>)row(p.get("basis")).get("blocked"))
            check(blocked.add(Math.toIntExact(ResearchSignalR24.number(item))));
        var fresh=new LinkedHashMap<String,Object>();
        int path=ActionBasisR24.select(c,new PolicySpecR27[]{entry.left,entry.right},INNOVATION,
                gen,cuts[1],count(p,"removed",Integer.MAX_VALUE),count(p,"kept",Integer.MAX_VALUE),
                blocked,fresh);
        check(path==count(p,"path",Integer.MAX_VALUE)&&path==ActionSetR24.path(entry.record.model.ast));
        same(fresh,p.get("basis"));
    }

    static void confirmUpdate(Audit a,Frozen e){
        var p=ActionStudyR24.evidence(a);
        p.put("transition",InnovationTransportR24.ABI);p.put("restarts",a.renewals);
        p.put("priorEpoch",a.stale);p.put("oriented",a.oriented);
        p.put("reversals",a.reversals);p.put("linked",a.linked);p.put("positions",a.positions);
        p.put("comparedLink",a.comparedLink);p.put("changedLink",a.changedLink);
        p.put("savedLink",a.savedLink);p.put("lostLink",a.lostLink);
        p.put("treeLearned",a.treeLearned);p.put("treeBulk",a.treeBulk);
        p.put("treeGrown",a.treeGrown);p.put("treePruned",a.treePruned);
        p.put("treeDepth",a.treeDepth);p.put("treePredicted",a.treePredicted);
        p.put("treeCompared",a.treeCompared);p.put("treeChanged",a.treeChanged);
        p.put("treeSaved",a.treeSaved);p.put("treeLost",a.treeLost);
        p.put("treeOffers",a.treeOffers);p.put("treeRanked",a.treeRanked);
        p.put("treeAdded",a.treeAdded);p.put("treeDropped",a.treeDropped);
        p.put("treeReversed",a.treeReversed);p.put("treeAddsSettled",a.treeAddsSettled);
        p.put("treeAddsHit",a.treeAddsHit);p.put("treeDropsSettled",a.treeDropsSettled);
        p.put("treeDropsHit",a.treeDropsHit);
        same(p,e.plan.get("forward"));
    }


    // A second counterfactual removes the complete block learner and
    // recomputes every update, including all decisions to renew or switch.
    // It never inherits the bank state or selects a new path or threshold.
    static ReplayEvaluatorR27.Trace without(EvalContextR27 c,PolicySpecR27 s,int end,
                               PolicyAstR27.ScoreInputR31 a,PolicyAstR27.ScoreInputR31 b){
        double[] scores=new double[end*10];Arrays.fill(scores,Double.NaN);
        InnovationTransportR24.run(s.ast,c.data,s.position,a,b,c.labels,end,scores,Cut.FULL,null,false);
        try(var in=PolicyAstR27.ScopedScoresR31.legacy(scores)){
            return ReplayEvaluatorR27.runScopedR31(s,in,c.data,c.labels,1,c.split.trainFrom,end);
        }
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

    private static Map<String,Object> coverage(Frame f,Frozen e,int from,int to,Audit a,Audit train,
                                  ReplayEvaluatorR27.Trace t,ReplayEvaluatorR27.Trace noTree,PolicyAstR27.ScoreInputR31 l,
                                  PolicyAstR27.ScoreInputR31 r,double[] raw){
        var c=new OrbitSpectrumR24.Clock(f.d);
        var frame=new OrbitSpectrumR24.Frame();
        var node=e.record.model.ast;
        int[] counts=new int[8],ages=new int[5];
        // Cases form an exhaustive disjoint partition.
        int interruptions=0,unavailable=0,latest=0,longest=0;
        double[] z=new double[10];
        for(int i=0;i<to;i++){
            boolean reset=c.advance(i);
            if(reset)latest=0;
            boolean parentA=ReplayEvaluatorR27.logitsR24(node.kids[0],l,i,z);
            boolean parentB=ReplayEvaluatorR27.logitsR24(node.kids[1],r,i,z);
            int k=c.source<0?0:!frame.read(c,address(node,2),address(node,3))?1:
                    !parentA&&!parentB?2:!parentA?3:!parentB?4:
                    !Double.isFinite(raw[10*i])?5:!f.d.causal.label(i)?6:7;
            if(k<5)check(!Double.isFinite(raw[10*i]));
            if(k>=5)latest++;
            if(i<from)continue;
            if(reset)interruptions++;
            if(k<5)unavailable++;
            if(k>=5){
                longest=Math.max(longest,latest);
                ages[latest<=8?0:latest<=32?1:latest<=128?2:latest<=512?3:4]++;
            }
            counts[k]++;
            if(i>=f.s.selectFrom)check((k==7)==!t.skipped[i]);
        }
        Audit base=train==null?new Audit():train;
        check(a.missing-base.missing==unavailable);
        check(a.resets-base.resets==interruptions);
        int issued=a.issued-base.issued;
        check(issued==counts[6]+counts[7]);
        var m=new LinkedHashMap<String,Object>();
        m.put("counts",counts);m.put("ages",ages);m.put("longest",longest);m.put("breaks",interruptions);
        m.put("origin",e.record.source.index);m.put("frame",f.index);m.put("part",from==0?"TRAIN":"SELECT");
        m.put("hash",e.record.key);m.put("length",to-from);m.put("issued",issued);
        m.put("settled",a.learned-base.learned);m.put("lagged",a.late-base.late);
        m.put("linked",a.linked-base.linked);m.put("reversals",a.reversals-base.reversals);
        m.put("compared",a.comparedLink-base.comparedLink);m.put("changed",a.changedLink-base.changedLink);
        m.put("saved",a.savedLink-base.savedLink);m.put("lost",a.lostLink-base.lostLink);
        m.put("tree",new int[]{a.treeLearned-base.treeLearned,a.treeBulk-base.treeBulk,
                a.treeGrown-base.treeGrown,a.treePruned-base.treePruned,a.treePredicted-base.treePredicted,
                a.treeCompared-base.treeCompared,a.treeChanged-base.treeChanged,a.treeSaved-base.treeSaved,
                a.treeLost-base.treeLost});
        m.put("maxDepth",a.treeDepth);
        m.put("edits",new int[]{a.treeOffers-base.treeOffers,a.treeRanked-base.treeRanked,
                a.treeAdded-base.treeAdded,a.treeDropped-base.treeDropped,a.treeReversed-base.treeReversed,
                a.treeAddsSettled-base.treeAddsSettled,a.treeAddsHit-base.treeAddsHit,
                a.treeDropsSettled-base.treeDropsSettled,a.treeDropsHit-base.treeDropsHit});
        if(noTree!=null)m.put("paired",paired(t,noTree,from,to));
        m.put("formal",false);m.put("independent",false);
        return m;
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
            System.err.println(JsonR27.write(coverage(f,e,0,f.s.trainTo,train,null,first,null,a,b,raw)));
            var t=ActionStudyR24.trial(c,s,f.s.selectTo,a,b,Cut.FULL,full,raw,null);
            var ablated=without(c,s,f.s.selectTo,a,b);
            System.err.println(JsonR27.write(coverage(f,e,f.s.selectFrom,f.s.selectTo,full,train,t,ablated,a,b,raw)));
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
                if(rec.get(ActionStudyR24.PAIR+INNOVATION)==null)continue;
                var answer=row(rec.get(ActionStudyR24.PAIR+INNOVATION));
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
