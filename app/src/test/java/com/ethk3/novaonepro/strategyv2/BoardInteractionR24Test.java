package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.nio.ByteBuffer;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotionTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.TAG;

/** Synthetic positive & negative controls only. No performance claims. */
public final class BoardInteractionR24Test {
    static final String LAW=BoardInteractionR24.OP;
    static int[] perm(int shift){
        int[] y=new int[K];for(int i=0;i<K;i++)y[i]=(i+shift)%K;return y;
    }
    static double[] uniform(){
        double[] p=new double[K*K];Arrays.fill(p,1./K);return p;
    }
    static Stamp bits(int n){
        var s=new Stamp();s.x[0]=n&1;s.x[1]=(n>>>1)&1;return s;
    }
    static final double[] CLOCK={.25,.25,.25,.25};
    @Test public void twoFactorsGiveInformationWhichNeitherMarginalContains(){
        var pair=new BoardMotionTreeR24(true);
        var scalar=new BoardMotionTreeR24();
        var single=new BoardMotionTreeR24(true);
        var reversal=new BoardMotionTreeR24(true);
        var unsupported=new BoardMotionTreeR24(true);
        var stale=new BoardMotionTreeR24(true);
        for(int t=0;t<MIN;t++){
            for(var tree:List.of(pair,scalar,single,reversal,unsupported,stale)){
                var s=bits(t);var p=uniform();
                if(tree==unsupported&&t%4==3)s.x[0]=0.;
                if(tree==stale&&t==WARM+1)s.x[0]=Double.NaN;
                tree.issue(s,t,p,CLOCK);
                assertArrayEquals(uniform(),p,0.);
                assertEquals(0,tree.passed);
                int bit=(t^(t>>>1))&1;
                if(tree==single)bit=t&1;
                if(tree==reversal&&t>=MIN-BLOCK)bit^=1;
                tree.learn(s,perm(5*bit),t+1);
                if(tree==stale&&t==WARM+GROW-1)assertEquals(0,tree.nominated);
            }
        }
        assertEquals(1,pair.passed);assertEquals(1,pair.judged);
        assertEquals(1,reversal.judged);assertEquals(0,reversal.passed);
        assertEquals(0,single.passed);assertEquals(0,unsupported.nominated);
        // A complete, later clean batch may propose its own rule, never inherit a win.
        assertEquals(1,stale.nominated);assertEquals(0,stale.judged);assertEquals(0,stale.passed);
        assertEquals(0,scalar.passed);
        assertEquals(BoardInteractionR24.index(0,1),pair.lastFeature);
        for(int t=MIN;t<MIN+180;t++){
            var s=bits(t);var p=uniform();
            pair.issue(s,t,p,CLOCK);
            int bit=(t^(t>>>1))&1;
            assertEquals(1+bit,s.node);
            if(t==MIN)assertEquals(0.,s.mix,0.);
            if(t>=MIN+130)assertTrue(p[5*bit]>.1);
            pair.learn(s,perm(5*bit),t+1);
        }
        assertTrue(pair.applied>0);
    }
    @Test public void pairIndexGeneAndCodeCoverage(){
        Set<Integer> ids=new HashSet<>();
        for(int i=0;i<FEATURES;i++)for(int j=i+1;j<FEATURES;j++){
            int id=BoardInteractionR24.index(i,j);assertTrue(ids.add(id));
            assertEquals(i,BoardInteractionR24.first(id));assertEquals(j,BoardInteractionR24.second(id));
            assertEquals(cue(i)+" × "+cue(j),cue(id));
        }
        assertEquals(276,ids.size());
        assertThrows(IllegalArgumentException.class,()->BoardInteractionR24.first(23));
        assertThrows(IllegalArgumentException.class,()->BoardInteractionR24.second(300));
        var p=spec();
        assertTrue(BoardProgramR24.contract(p));
        assertTrue(FormulaMechanismR24.applicationInput(p));
        assertTrue(p.canonical().contains(BoardInteractionR24.ABI));
        assertFalse(p.canonical().contains(ABI));
        assertFalse(BoardMotionTreeR24Test.tree().canonical().contains(BoardInteractionR24.ABI));
        assertNotEquals(p.policyHash(),BoardMotionTreeR24Test.tree().policyHash());
        assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
        assertFalse(BoardProgramR24.valid(PolicyAstR27.leaf(LAW,TAG,TAG)));
        int gene=BoardPreferenceR24.code(BoardInteractionR24.CODE,3,4,0);
        assertTrue(BoardProgramR24.valid(PolicyAstR27.leaf(BoardPreferenceR24.OP,TAG,TAG|1,gene)));
        assertEquals(LAW,BoardPreferenceR24.provider(BoardPreferenceR24.law(gene)));
        assertEquals(BoardInteractionR24.CODE,BoardPreferenceR24.index(LAW));
        assertTrue(FormulaDescriptionR24.windows(p.ast).contains(BoardInteractionR24.DETAIL));
    }
    static PolicySpecR27 spec(){
        return BoardProgramR24.policy(PolicyAstR27.leaf(LAW,TAG,TAG|1),
                IdeaFamilyR27.meta("I07","GENERATE",0,412,"test"));
    }
    // Planted nonlinear regime on complete permutations. No access to a
    // learner, chosen lag, predictions, fit parameters or outcome bands.
    static ReplayDatasetR27 process(int n){
        var d=ReplayDatasetR27.synthetic(n,20261224,null);var r=new Random(4201);
        int[][] y=new int[n][];
        for(int t=0;t<n;t++){
            if(t<3||r.nextInt(9)==0){y[t]=d.draws[t].clone();continue;}
            long a=BoardJourneyR24.movement(y[t-3],y[t-2]),b=BoardJourneyR24.movement(y[t-2],y[t-1]);
            int size=0,same=0;
            for(int i=0;i<K;i++){
                size+=cycle(i,b);
                if(BoardJourneyR24.at(a,i)==BoardJourneyR24.at(b,i))same++;
            }
            int shift=((size<=55)^(same<=1)?5:0)+r.nextInt(2);
            y[t]=new int[K];
            for(int i=0;i<K;i++)y[t][i]=y[t-2][(i+shift)%K];
            int i=r.nextInt(10),j=r.nextInt(10);
            int v=y[t][i];y[t][i]=y[t][j];y[t][j]=v;
        }
        return d.withDraws(y);
    }
    @Test public void actualPreopenBoardReplayAndRoutedReceiptAgree(){
        var d=process(2851);var p=spec();
        assertTrue(FormulaDescriptionR24.read(p.policyHash(),p.fullJson()).motion);
        var s=new BoardFieldR24.Stream(p.ast,d);
        var tape=new BoardFieldR24.Tape(d.size());var scores=new double[10*d.size()];
        int used=0;Set<Integer> sites=new HashSet<>();
        for(int t=0;t<d.size();t++){
            s.emit(tape,d.draws,t,scores,true,true);
            var f=tape.last;
            if(f==null||f.index!=t||f.tree==null||f.tree.passed==0)continue;
            sites.add(f.selected);used++;
            byte[] raw=f.tree.bytes();
            var decoded=BoardTreeProofR24.decode(raw,f);
            assertNotNull("origin="+t,decoded);assertArrayEquals(raw,decoded.bytes());
            assertTrue(decoded.path().contains("两项相对分界值"));
            assertTrue(decoded.feature>=FEATURES);
            ByteBuffer.wrap(raw).putInt(6*4,BoardInteractionR24.LIMIT);
            assertNull(BoardTreeProofR24.decode(raw,f));
        }
        System.out.println("PROBE interaction tests="+s.motion.judged+" passed="+s.motion.passed+" used="+used+" changed="+s.motion.changed);
        assertTrue(used>0&&sites.size()>1&&s.motion.changed>0);
        Map<String,Object> report=new LinkedHashMap<>();
        BoardTreeNoteR24.measured(report,s);
        var record=new BoardTreeNoteR24.Record(report.get(BoardTreeNoteR24.KEY));
        assertTrue(record.paired);assertEquals(s.motion.passed,record.passed);
        var changed=new ArrayList<Object>(record.a);changed.set(0,ABI);
        assertThrows(IllegalStateException.class,()->new BoardTreeNoteR24.Record(changed));
        try(var a=new FeatureCacheR27(d);var b=new FeatureCacheR27(d)){
            var trace=ReplayEvaluatorR27.run(p,a,d.draws,1.,0,d.size());
            BoardFieldR24.Frame[] box={null};
            var predicted=ReplayEvaluatorR27.predictNext(p,b,1,null,null,box);
            assertNotNull(box[0]);assertEquals(trace.at(d.size()-1),box[0].selected);
            assertArrayEquals(s.p,box[0].values,0.);
            for(int i=0;i<3;i++)assertEquals(trace.k3[3*(d.size()-1)+i],predicted[10+i],0.);
        }
    }
    @Test public void proposalMustBePaidAppliedAndLinkedToHistory(){
        var d=process(4875);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
            var rng=new StatsR27.SplitMix(27);
            var peer=g.create(rng,null,null,OP);
            var child=g.create(rng,null,null,LAW);
            assertEquals(2,g.trials.size());
            var t=g.trials.get(1);
            assertEquals(LAW,t.get("domain"));
            assertEquals("H_TRAIN",t.get("scope"));assertEquals(1023,t.get("positions"));
            var r=new BoardTreeNoteR24.Record(t.get(BoardTreeNoteR24.KEY));
            System.out.println("PROBE interaction growth="+t.get("state")+" issued="+r.issued+" tested="+r.judged+" pass="+r.passed+" meanTotal="+r.gain);
            assertTrue(r.paired);
            var candidates=new ArrayList<PolicySpecR27>();
            if(peer!=null)candidates.add(peer);
            var entries=new ArrayList<SuccessiveHalvingR27.Candidate>();
            assertNotNull("The planted generator must reach the paid study",child);
            if(child!=null){
                assertTrue(r.used());
                assertEquals(0,child.position);assertTrue(BoardInteractionR24.member(child.ast));
                assertEquals(child.policyHash(),PolicySpecR27.parse(child.fullJson()).policyHash());
                assertTrue(FormulaMechanismR24.applicationInput(child));
                candidates.add(child);
                entries.add(new SuccessiveHalvingR27.Candidate(child,c.selectTrace(child,1.),1.));
            }else{assertFalse(r.used());assertEquals("NO_CONDITIONAL_EFFECT",t.get("state"));}
            g.bind(candidates);
            BoardProcessNoteR24.record(stats,0,d.datasetHash,SuccessiveHalvingR27.run(entries,c.split,d));
            stats.put("generation",0L);stats.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(stats);
            String summary=DiscoverySummaryR24.describe(0,d.datasetHash,JsonR27.write(stats));
            assertTrue(summary,summary.contains(BoardInteractionR24.NAME+" · 训练研究 1 条"));
        }
    }
    @Test public void changingTheUnrevealedSuffixLeavesAllActionAndBranchInputsAlone(){
        int end=2140;var d=process(2280);
        var x=d.draws.clone();
        for(int i=end;i<x.length;i++){
            x[i]=d.draws[i].clone();int a=x[i][1];x[i][1]=x[i][8];x[i][8]=a;
        }
        var other=d.withDraws(x);var n=spec().ast;
        var a=new BoardFieldR24.Stream(n,d);
        var b=new BoardFieldR24.Stream(n,other);
        for(int t=0;t<=end;t++){
            a.advance(d.draws,t,true);b.advance(other.draws,t,true);
            assertEquals(a.chosen,b.chosen);assertArrayEquals(a.p,b.p,0.);
            assertArrayEquals(a.rank,b.rank,0.);
            assertEquals(a.motion.applied,b.motion.applied);
            assertEquals(a.motion.passed,b.motion.passed);
        }
        assertTrue(a.motion.applied>0);
    }
    @Test public void onlyCommittedSameCursorEntriesCanDescribeTheRoster(){
        var a=new EvolutionLoopR27.Pending();a.spec=spec();
        var b=new EvolutionLoopR27.Pending();b.spec=BoardMotionTreeR24Test.tree();b.state="BORN";
        var e=new EvolutionLoopR27.Pending();
        var summary=new CandidateBatchR24("d",2,4,99,Arrays.asList(a,b,e));
        assertEquals(2,summary.joint);assertEquals(1,summary.empty);
        assertEquals(1,summary.bornJoint);assertEquals(1,summary.born);
        assertTrue(summary.summary().contains("通过出生校验 1 条"));
        assertTrue(summary.matches("d",2,4,99));
        assertFalse(summary.matches("d",2,3,99));assertFalse(summary.matches("d",3,4,99));
        assertFalse(summary.matches("d",2,4,100));assertFalse(summary.matches("x",2,4,99));
        b.state="REJECTED";assertEquals(1,summary.born);
    }
}
