package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.*;

public final class AllAttempts35Test {
    @SuppressWarnings("unchecked")
    static List<Pending> drafts(EvolutionLoopR27 l) throws Exception{
        var p=EvolutionLoopR27.class.getDeclaredField("pending");p.setAccessible(true);
        return (List<Pending>)p.get(l);
    }
    static PolicySpecR27 child(int arm,String... parents){
        var a=op("zscore",leaf("cross",2,1));
        var b=op("zscore",leaf("cross",3,1));
        Node n=arm==0?op("add",a,b):arm==9?op("neg",a):op("zscore",leaf("freq",arm,32));
        return new PolicySpecR27(n,1,arm==0?PolicySpecR27.Rule.QUANTILE:PolicySpecR27.Rule.ALWAYS,
                0,arm==0?.30:1,1,false,.1,.08,IdeaFamilyR27.meta("I01","M_LEAF",1,arm,"synthetic debit",parents));
    }
    static Member add(EvolutionLoopR27 l,int index){
        var m=new Member();m.spec=BranchTrialR24Test.signalParent(index);
        m.tau=l.context().temperature(m.spec);m.island="I01";l.refreshKept(m);
        l.population.add(m);
        return m;
    }
    @Test public void oneSurvivorCannotEraseEightLossesOrSpendDeferredCredit() throws Exception{
        var data=BranchTrialR24Test.data(true);
        var rec=new R27BirthGateTest.Recorder();
        try(var f=new FeatureCacheR27(data);var l=new EvolutionLoopR27(new Config(),f,rec,()->0L)){
            l.generation=1;
            var parent=add(l,1);
            List<Pending> attempts=drafts(l);
            int positive=0,negative=0;
            for(int i=0;i<10;i++){
                var c=child(i,parent.hash());
                Pending p=new Pending();p.spec=c;
                p.state=i==9?"DEFERRED_CREATION_BUDGET":"BORN";attempts.add(p);
                if(i==9)continue;
                var g=FusionStudyR30R1.gain(parent.spec,c,l.context()).estimate();
                assertTrue(g.supported()&&g.missingIssues==0);
                if(g.meanBlockGain>0)positive++;
                if(g.meanBlockGain<0)negative++;
            }
            System.out.println("R35_COHORT_ORACLE positive="+positive+" negative="+negative);
            assertEquals(1,positive);assertEquals(8,negative);
            l.stepReplay();
            l.stepHalving();
            long supported=l.creation.operatorSupport("M_LEAF");
            System.out.println("R35_COHORT_RESULT population="+l.population.size()+" debits="+supported);
            assertTrue(l.population.stream().anyMatch(x->x.hash().equals(attempts.get(0).spec.policyHash())));
            assertEquals(2,l.population.size());
            assertEquals(9,supported);
            assertTrue(l.creation.operatorCredit("M_LEAF")<0);
            assertEquals(0,l.creation.duplicateCreditRefusals());
            assertEquals("DEFERRED_CREATION_BUDGET",attempts.get(9).state);
        }
    }
    @Test @SuppressWarnings("unchecked")
    public void allParentsOnSameCalendarAreRequiredAndSwappingNamesCannotVoteTwice(){
        var d=BranchTrialR24Test.data(true);
        try(var f=new FeatureCacheR27(d);var l=new EvolutionLoopR27(new Config(),f,new R27BirthGateTest.Recorder(),()->0L)){
            var c=l.context();var a=add(l,1);var b=add(l,2);
            var s=FusionOpsR27.pairedR24(a.spec,b.spec,a.tau,b.tau,"max",113,1);
            assertNotNull(s);
            var p=new Pending();p.state="BORN";p.spec=s;p.tau=c.temperature(s);p.trace=c.selectTrace(s,p.tau);
            var stats=new LinkedHashMap<String,Object>();
            String firstProof=null;
            for(int i=0;i<3;i++){
                var reversed=new ArrayList<>(s.meta.parents);
                if(i>0)Collections.reverse(reversed);
                p.spec=s.withMeta(new PolicySpecR27.Meta("I11","F_STACK",reversed,1,113,"hold fixed controls"));
                assertEquals(s.policyHash(),p.spec.policyHash());
                if(i==2)l.population.remove(b);
                DevelopmentPairsR35.freeze(stats,c,1,l.creation,l.population,l.archive,List.of(p));
                var raw=(Map<String,Object>)JsonR27.parse(JsonR27.write(stats));
                var rows=DevelopmentPairsR35.open(raw,c,1,l.creation,List.of(p));
                var row=rows.get(0);
                if(i==2){
                    assertEquals("MISSING_PARENT",row.get("result"));assertNull(row.get("mean"));
                }else{
                    assertEquals(DevelopmentPairsR35.COMPLETE,row.get("result"));
                    assertEquals("FUSION/F_STACK",row.get("arm"));
                    var pairs=(List<Map<String,Object>>)row.get("pairs");
                    assertEquals(2,pairs.size());
                    for(var q:pairs){
                        var prior=q.get("parent").equals(a.hash())?a:b;
                        var expected=FusionStudyR30R1.gain(prior.spec,s,c).estimate();
                        assertEquals(expected.lower95,q.get("lower"));
                        assertEquals(expected.meanBlockGain,q.get("mean"));
                    }
                    if(i==0)firstProof=JsonR27.write(pairs);
                    else assertEquals(firstProof,JsonR27.write(pairs));
                }
                var retired=new SuccessiveHalvingR27.Result();
                DevelopmentPairsR35.book(raw,1,l.creation,List.of(p),rows,retired);
                assertEquals(1,l.creation.operatorSupport("FUSION/F_STACK"));
                assertEquals(0,l.creation.operatorSupport("F_STACK"));
                assertEquals(0,l.creation.operatorSupport("M_LEAF"));
                row.put("lower",1.);
                assertThrows(IllegalStateException.class,()->DevelopmentPairsR35.open(raw,c,1,l.creation,List.of(p)));
            }
        }
    }
}
