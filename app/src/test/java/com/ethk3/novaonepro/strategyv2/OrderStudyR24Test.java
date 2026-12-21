package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrderDiscoveryR24.*;
import static com.ethk3.novaonepro.strategyv2.OrderStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.budget;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.BUILD;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;
import static com.ethk3.novaonepro.strategyv2.PolicySpecR27.Rule;
import static com.ethk3.novaonepro.strategyv2.RankTransportR24Test.policy;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Pending;

public final class OrderStudyR24Test {
    @Test public void saturationCannotHideBehindAnIntermittentDonorAndLossesCrossFoldBoundaries(){
        int n=900;
        short[] clock=new short[n],donor=new short[n];
        int hit=OrderWitnessR24.HIT,go=OrderWitnessR24.TAKE;
        for(int j=0;j<n;j++){
            // Two different triples intersect only at digit zero.
            clock[j]=(short)(7|go|(j%3==0?hit:0));
            if(j%3!=1)donor[j]=(short)(25|(j%4==0?go:0)|(j%6==2?hit:0));
        }
        var all=new OrderWitnessR24(clock,donor);
        assertTrue(all.supported);assertFalse(all.usable);
        for(int j=0;j<n;j++)if(j%3!=0)clock[j]&=~go;
        var good=new OrderWitnessR24(clock,donor);
        assertTrue(good.usable);assertEquals(900,good.calendar.rows);
        assertEquals(300,good.calendar.taken);assertEquals(0,good.anchor.longest);
        for(int j=291;j<=312;j+=3)clock[j]&=~hit;
        var later=new OrderWitnessR24(clock,donor);
        assertEquals(8,later.anchor.longest);
        assertTrue(good.floor>later.floor);
        for(int j=0;j<n;j++)if(j%12!=0)clock[j]&=~go;
        var rare=new OrderWitnessR24(clock,donor);
        assertTrue(rare.supported);assertFalse(rare.usable);
        for(int j=0;j<n;j++)if(j<300||j%6==0)clock[j]|=go;
        var early=new OrderWitnessR24(clock,donor);
        assertTrue(early.calendar.admissible());assertFalse(early.usable);
    }
    static final int N=1480;
    static ReplayDatasetR27 input(int change){
        return CircuitPolicyR24Test.planted(N,N,9792,change,-1,17,0);
    }
    static List<PolicySpecR27> population(){
        return Arrays.asList(
                policy(leaf("trans1"),Rule.SCORE_QUANTILE,.42,.04),
                policy(leaf("slot_match",4),Rule.SCORE_QUANTILE,.41,0.),
                policy(leaf("receipt_transition",5),Rule.SCORE_QUANTILE,.45,.02),
                policy(leaf("regime_transport",7),Rule.SCORE_QUANTILE,.34,.03));
    }
    static Map<String,Object> originals(EvalContextR27 c,CreationBudgetR31 paid,boolean reverse){
        var stats=new LinkedHashMap<String,Object>();
        var all=new ArrayList<Pending>();var ids=new ArrayList<String>();
        var pool=new ArrayList<SuccessiveHalvingR27.Candidate>();
        for(var s:population()){
            assertTrue(s.ast.toString(),source(s,6));
            var p=record(c,s);all.add(p);ids.add(s.policyHash());
            pool.add(new SuccessiveHalvingR27.Candidate(s,p.trace,p.tau));
        }
        var r=SuccessiveHalvingR27.run(pool,c.split);
        if(reverse){Collections.reverse(r.retired);Collections.reverse(r.survivors);}
        stats.put("birthPolicyHashes",ids);stats.put("birthBuildR24",BUILD);
        stats.put("datasetHash",c.data.datasetHash);
        BirthCohortR24.record(stats,BUILD,0,c.split.selectSize(),all,r);
        nominate(stats,r,c,0,6,paid,BUILD);
        return stats;
    }
    static Map<String,Object> next(Map<String,Object> old,EvalContextR27 c){
        var stats=new LinkedHashMap<String,Object>();
        var prior=carry(reopened(old),c,1,BUILD);
        assertNotNull(String.valueOf(old.get(SEARCH)),prior);
        stats.put(PREVIOUS,prior);return stats;
    }
    @Test public void retiredAndKeptUseCommonDisclosedPrefixAndNoTailOrSurvivorRank(){
        var d=input(N);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var small=new CreationBudgetR31(0,120,100);
            assertEquals("BUDGET_WAIT",read(originals(c,small,false),SEARCH).get("state"));
            assertEquals(0,small.spentThisGeneration());
            var paid=budget();var orig=originals(c,paid,false);
            var repeat=originals(c,budget(),true);
            assertEquals(hash(orig.get(NEXT)),hash(repeat.get(NEXT)));
            var stats=next(orig,c);
            assertEquals(paid.spentThisGeneration(),((Number)read(orig,SEARCH).get("paid")).longValue());
            assertNull(carry(orig,c,1,"OTHER_BUILD"));
            assertThrows(IllegalArgumentException.class,()->carry(orig,c,2,BUILD));
            var forged=reopened(orig);read(forged,SEARCH).put("examined",0);
            assertThrows(IllegalArgumentException.class,()->carry(forged,c,1,BUILD));
            var bad=reopened(orig);read(bad,BirthCohortR24.KEY).put("rows",1);
            assertThrows(IllegalArgumentException.class,()->carry(bad,c,1,BUILD));
            assertNull(propose(c,1,6,small,stats,BUILD));
            assertEquals("BUDGET_WAIT",read(stats,PLAN).get("state"));
            assertEquals(0,small.spentThisGeneration());
            var altered=input(cutoff(c));
            assertNotEquals(d.datasetHash,altered.datasetHash);
            try(var g=new FeatureCacheR27(altered);var other=new EvalContextR27(g,SplitR27.of(altered,null),null)){
                var changed=originals(other,budget(),false);
                assertNull(carry(orig,other,1,BUILD));
                var q=read(orig,NEXT);var z=read(changed,NEXT);
                for(String field:new String[]{"identity","examined","supported","evidence","until"})
                    assertEquals(field,hash(q.get(field)),hash(z.get(field)));
                for(String field:new String[]{"clock","rank"})
                    for(String key:new String[]{"key","tape","scale"})
                        assertEquals(hash(read(q,field).get(key)),hash(read(z,field).get(key)));
            }
        }
    }
    @Test public void paidRefitAndFullReopenDoNotAllowChangingTheIssuedOrderOrCountingStudyAsExecution(){
        var d=input(N);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var old=originals(c,budget(),false);var stats=next(old,c);var paid=budget();
            var s=propose(c,1,6,paid,stats,BUILD);
            assertNotNull(String.valueOf(read(stats,PLAN).get("state")),s);
            var plan=read(stats,PLAN);
            assertEquals(2,((List<?>)plan.get("prefix")).size());
            long spent=paid.spentThisGeneration();assertEquals(spent,((Number)plan.get("cost")).longValue());
            var line=admitted(reopened(stats),s,c,1,6,paid,BUILD);
            assertNotNull(line);assertEquals(2,line.size());assertEquals(spent,paid.spentThisGeneration());
            assertNull(admitted(stats,s,c,1,6,budget(),BUILD));
            var forged=reopened(stats);read(forged,PLAN).put("tailFrom",3);
            assertNull(admitted(forged,s,c,1,6,paid,BUILD));
            var gate=new BirthGateR27(f,c.split.trainTo);
            var first=record(c,line.get(s.meta.parents.get(0)));
            assertEquals("SIGNATURE_EQUALS_PARENT",duplicate(gate,c,s,line,gate.signature(first.trace)));
            var p=record(c,s);
            var list=Collections.singletonList(p);
            measure(stats,list,c,BUILD);var m=read(stats,REVIEW);
            assertEquals(Boolean.TRUE,m.get("executed"));assertEquals(Boolean.FALSE,m.get("passed"));
            assertEquals(3+ARMS.size(),((List<?>)m.get("controls")).size());
            assertNotNull(inspect(reopened(stats),p,c,1,6,paid,BUILD));
            assertEquals(spent,paid.spentThisGeneration());
            ResearchSheetR24.seal(stats);
            String text=ResearchSheetR24.read(reopened(stats),1,d.datasetHash);
            assertTrue(text,text.contains("排序来源")&&text.contains("未计入正式结算")&&text.contains("尚未证明稳定增益"));
            var edit=reopened(stats);read(read(edit,REVIEW),"factorial").put("interaction",3111111);
            ResearchSheetR24.seal(edit);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(edit,1,d.datasetHash));
            assertThrows(IllegalArgumentException.class,()->inspect(edit,p,c,1,6,paid,BUILD));
            p.state="NO_OP";p.trace=null;measure(stats,list,c,BUILD);
            assertEquals("STUDY_ONLY",read(stats,REVIEW).get("state"));
            assertEquals(Boolean.FALSE,read(stats,REVIEW).get("executed"));
            ResearchSheetR24.seal(stats);
            assertTrue(ResearchSheetR24.read(reopened(stats),1,d.datasetHash).contains("仅作对照"));
            assertThrows(IllegalArgumentException.class,()->inspect(stats,p,c,1,6,paid,BUILD));
        }
    }
}
