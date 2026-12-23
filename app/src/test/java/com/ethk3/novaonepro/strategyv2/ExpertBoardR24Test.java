package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

public final class ExpertBoardR24Test {
    static IdeaFamilyR27.Context setup(EvalContextR27 c,PolicySpecR27 parent){
        var ctx=new IdeaFamilyR27.Context();
        ctx.generation=3;ctx.champion=parent;
        ctx.archive=List.of(parent,BoardFieldR24Test.contract(RELATION,2,4));
        ctx.evaluation=c;
        ctx.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),ctx.generation,new LinkedHashMap<>());
        return ctx;
    }
    static ExpertProposalsR27.Proposal issue(IdeaFamilyR27.Context ic,String expert){
        var list=ExpertProposalsR27.propose(expert,ic,new StatsR27.SplitMix(293));
        assertEquals(1,list.size());return list.get(0);
    }
    @Test public void eachExecutableQuestionReachesAnExecutableBoardIncludingIdentityAxisParent(){
        var d=BoardFieldR24Test.moving(1330,590,1,8,4);
        var parent=BoardFieldR24Test.contract(TRANSPORT,0,0);
        Set<String> laws=new HashSet<>();var programs=new ArrayList<PolicySpecR27>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var ic=setup(c,parent);
            for(var name:ExpertProposalsR27.EXPERTS){
                String id=name[0];var q=issue(ic,id);
                if(!ExpertBoardR24.executable(id)){
                    assertNull(id,q.spec);continue;
                }
                var p=q.spec;assertNotNull(id+" "+q.hypothesis,p);
                programs.add(p);
                assertEquals(0,p.position);assertTrue(contract(p));assertTrue(PolicyContractR30.violations(p).isEmpty());
                assertNotEquals(parent.policyHash(),p.policyHash());assertTrue(p.meta.parents.contains(parent.policyHash()));
                assertEquals(id.equals("E10")?2:1,p.meta.parents.size());
                assertNull(q.sourceInputs.get("failureProfile"));
                ExpertTraceR24.issue(q,d.datasetHash,ic.generation,programs.size(),0,null);
                assertTrue(id,ExpertOriginR24.matches(q.sourceInputs,p,id,ic.generation));
                var doc=PruneLinkR24.map(PruneLinkR24.decode(q.json()).get("sourceInputs"));
                assertTrue(ExpertOriginR24.matches(doc,p,id,ic.generation));
                assertFalse(ExpertOriginR24.matches(doc,p,"E16",ic.generation));
                var bad=new LinkedHashMap<String,Object>(q.sourceInputs);bad.remove(ExpertBoardR24.KEY);
                assertFalse(ExpertOriginR24.matches(bad,p,id,ic.generation));
                String law=BoardBlendR24.blend(p.ast)?BoardBlendR24.OP:BoardPreferenceR24.base(p.ast);
                assertEquals(ExpertBoardR24.familyLaw(id,parent.ast),law);
                assertTrue(id,laws.add(law));
            }
            assertEquals(11,programs.size());
            ic.board.bind(programs);
            for(var p:programs)assertEquals(p.policyHash(),ic.board.issued.get(p.ast).get("policy"));
            System.out.println("PROBE board experts "+laws.size()+" programs="+programs.size());
        }
    }
    @Test public void inheritedArmCodesAreNotUsedAsPathsAndAnExistingLawChangesMechanism(){
        var d=BoardFieldR24Test.moving(995,310,2,8,4);
        var a=BoardFieldR24Test.contract(BoardSequenceR24.SWITCH,2,5);
        var b=BoardFieldR24Test.contract(POOL,3,7);
        var fused=policy(BoardBlendR24.contest(a.ast,b.ast),IdeaFamilyR27.meta("I11","PAIR",1,500,"joint",a.policyHash(),b.policyHash()));
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var rule=issue(setup(c,a),"E03").spec;
            assertEquals(BoardProcessR24.BRANCH,BoardPreferenceR24.base(rule.ast));
            var child=issue(setup(c,fused),"E04").spec;
            assertEquals(List.of(fused.policyHash()),child.meta.parents);
            assertEquals(BoardAdaptiveR24.GRAPH,BoardPreferenceR24.base(child.ast));
            int x=BoardBlendR24.arm(fused.ast,0).ints[0],y=BoardBlendR24.arm(fused.ast,1).ints[1];
            assertEquals(x,child.ast.ints[0]&63);assertEquals(y,child.ast.ints[1]&63);
            assertNull(issue(setup(c,fused),"E10").spec);
        }
    }
    @Test public void deniedOrMissingInputsCannotCreateAPhantomProgram(){
        var d=ReplayDatasetR27.synthetic(780,4478,null);
        var p=BoardFieldR24Test.contract(TRANSPORT,0,3);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var ic=setup(c,p);
            ic.board=new BoardGrowthR24(c,new CreationBudgetR31(1,1,1),ic.generation,new LinkedHashMap<>());
            assertNull(issue(ic,"E05").spec);
            ic.board=null;
            assertNull(issue(ic,"E03").spec);
            ic=setup(c,p);ic.generation=0;
            assertNull(issue(ic,"E09").spec);
        }
    }
    @Test public void averageLossScoresEveryPhysicalRowExactlyOnce(){
        int[] opening={1,2,3,4,5,6,7,8,9,10};
        var p=new double[100];
        for(int i=0;i<10;i++)p[i*11]=1.;
        var scratch=new double[10];
        assertEquals(0.,ExpertFieldGainR24.loss(p,opening,scratch),0.);
        opening[7]=9;opening[8]=8;
        assertEquals(.2,ExpertFieldGainR24.loss(p,opening,scratch),1e-14);
        Arrays.fill(p,.1);assertEquals(.45,ExpertFieldGainR24.loss(p,opening,scratch),1e-14);
        p[99]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->ExpertFieldGainR24.loss(p,opening,scratch));
        p[99]=.1;opening[0]=3;
        assertThrows(IllegalArgumentException.class,()->ExpertFieldGainR24.loss(p,opening,scratch));
    }
    @Test public void switchedTargetsArePairedByWholeOpeningAndCannotInflateEvidence(){
        var d=BoardFieldR24Test.moving(2640,1120,1,8,2);
        var a=BoardFieldR24Test.contract(TRANSPORT,0,0);
        var b=BoardFieldR24Test.contract(BoardAdaptiveR24.LOCAL,1,2);
        var s=SplitR27.of(d,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,null)){
            var data=new ExpertFieldGainR24(a,b,c);
            var reverse=new ExpertFieldGainR24(b,a,c);
            assertEquals(s.selectSize(),data.paired);
            assertTrue(data.different>0);assertTrue(data.paired>=data.bothRanked);
            var e=data.gain.estimate();assertTrue(e.supported());
            assertEquals(s.selectSize()/64*64,e.evaluatedIssues);
            assertEquals(-e.meanBlockGain,reverse.gain.estimate().meanBlockGain,1e-14);
            assertArrayEquals(data.parentChoices,reverse.childChoices);
            int same=0;
            for(int i=0;i<100;i++){
                assertEquals(data.matrix[i],reverse.matrix[i%10*10+i/10]);
                if(i%10==i/10)same+=data.matrix[i];
            }
            assertEquals(data.bothRanked-data.different,same);
            var fixed=ExpertOriginR24Test.parent(2);
            assertThrows(IllegalArgumentException.class,()->new ExpertFieldGainR24(a,fixed,c));
            assertThrows(IllegalArgumentException.class,()->new ExpertFieldGainR24(a,a,c));
        }
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,d.draws.clone())){
            assertThrows(IllegalArgumentException.class,()->new ExpertFieldGainR24(a,b,c));
        }
    }

    @Test public void pairsReconcileToBothMarginalsAndCountOneSidedTiesOnlyOnce(){
        var p=new LinkedHashMap<String,Object>();
        p.put("gateVerifiedR24",true);p.put("jointLossR24",ExpertFieldGainR24.ABI);p.put("position",0);
        p.put("matchedBoards",70);p.put("rankedBoards",66);p.put("n",64);p.put("completeBlocks",1);
        p.put("siteDifferences",51);
        List<Integer> totals=new ArrayList<>(Collections.nCopies(20,0));
        List<Integer> field=new ArrayList<>(Collections.nCopies(100,0));
        totals.set(0,67);totals.set(1,15);totals.set(19,54);
        field.set(0,15);field.set(9,51);
        p.put("sitePairsR24",field);p.put("siteChoicesR24",totals);
        var result=ExpertChoicesR24.read((Map<?,?>)JsonR27.parse(JsonR27.write(p)));
        assertEquals(field,result);assertThrows(UnsupportedOperationException.class,()->result.set(0,1));
        field.set(9,0);field.set(90,51);
        assertThrows(IllegalArgumentException.class,()->ExpertChoicesR24.read(p));
        field.set(90,0);field.set(9,51);
        for(Object[] bad:new Object[][]{{"gateVerifiedR24",false},{"jointLossR24","other"},{"n",63},
                {"position",1},{"matchedBoards",69},{"siteDifferences",51.0},{"siteDifferences",50},
                {"rankedBoards",67},{"sitePairsR24",field.subList(1,100)},{"siteChoicesR24",null}}){
            String k=(String)bad[0];Object value=p.put(k,bad[1]);
            assertThrows(k,IllegalArgumentException.class,()->ExpertChoicesR24.read(p));
            p.put(k,value);
        }
    }
}
