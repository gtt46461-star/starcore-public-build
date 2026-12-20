package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;
import static org.junit.Assert.*;
import org.junit.Test;

/** Synthetic schedule with a changing edge and an independent lag component.
 * Never passed to holdout readers, account tables or the decision gate. */
@SuppressWarnings("unchecked")
public final class RegimeInductionR24Test {
    static ReplayDatasetR27 fixture(int channel,int strength,long seed) {
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,seed,null);
        int[][] a=new int[d.size()][];
        var rng=new StatsR27.SplitMix(seed^8881);
        for(int t=0;t<d.size();t++){
            int[] row=a[t]=d.draws[t].clone();
            if(t<=2)continue;
            int[] x=a[t-1],y=a[t-2];
            int edge=0;
            while(y[edge]!=x[7])edge++;
            int score=rng.nextInt(100);
            int first=channel==0?edge:channel==1?(t/18%2==0?5:6):
                    (t/7%3==1?5:t/7%3==0?6:4);
            int target=score<strength?x[first]:score<93?y[3]:row[0];
            int j=0;while(row[j]!=target)j++;
            row[j]=row[0];row[0]=target;
        }
        return d.withDraws(a);
    }
    static Result induce(EvalContextR27 c,int lane,int depth){
        return infer(c,1,0,0,4,depth,Collections.emptySet(),SymbolicInductionR24Test.budget(),0,0,lane);
    }
    @Test public void learnedFormsAreExecutableStructuralAlternativesAndSurviveReadback(){
        Set<String> structures=new HashSet<>(),ideas=new HashSet<>();
        for(int type=0;type<3;type++){
            ReplayDatasetR27 data=fixture(type,70,20261220L);
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                Result base=induce(c,0,6);
                assertEquals("R24_SYMBOLIC_INDUCTION_10",base.paper.get("version"));
                assertFalse(base.paper.containsKey(RegimeReadbackR24.KEY));
                for(int lane:new int[]{3,7}){
                    Result r=induce(c,lane,6);
                    assertEquals("SEND_TO_BIRTH_GATE",r.paper.get("result"));
                    assertNotNull(r.proposal);
                    assertTrue(r.proposal.ast.toString().contains(RegimeSwitchR24.OP));
                    assertTrue(PolicyContractR30.violations(r.proposal).isEmpty());
                    assertEquals(r.proposal.fullJson(),PolicySpecR27.parse(r.proposal.fullJson()).fullJson());
                    var restored=(Map<String,Object>)JsonR27.parse(JsonR27.write(r.paper));
                    DescriptorChallengeR24.verify(restored);
                    RegimeReadbackR24.reproduce(c,restored);
                    StringBuilder status=new StringBuilder();
                    RegimeReadbackR24.append(status,restored);
                    assertTrue(status.toString().contains("已接收"));
                    assertTrue(status.toString().contains("记忆尺度"));
                    var execution=FormulaExecutionR24.evaluate(c,r.proposal);
                    assertNotNull(FormulaExecutionR24.measure(c,r.proposal,0,execution.trace));
                    structures.add(FormulaIdentityR341.structure(r.proposal));
                    ideas.add(new FormulaMechanismR24(r.proposal).idea);
                }
            }
        }
        assertTrue(ideas.size()>=2);
        assertTrue(structures.size()>=3);
    }
    @Test public void lagDifferenceIsChargedOncePerPathAndNeverBypassesDepth(){
        var data=fixture(0,50,20261220L);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            for(int cap=3;cap<=6;cap++)for(int lane:new int[]{3,7}){
                var r=induce(c,lane,cap);
                if(cap==6)assertNotNull(r.proposal);
                if(r.proposal!=null)assertTrue(BirthGateR27.fitsR24(r.proposal.ast,cap));
                var branch=(Map<String,Object>)r.paper.get("conditional");
                if(branch.containsKey("program"))
                    assertTrue(BirthGateR27.fitsR24(PolicyAstR27.parse((String)branch.get("program")),cap));
            }
        }
    }
    @Test public void changedWeightsAndForeignChannelsCannotBeReissuedWithANewSeal(){
        var data=fixture(0,50,20261220L);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            String saved=JsonR27.write(induce(c,3,6).paper);
            for(int mode=0;mode<6;mode++){
                var copy=(Map<String,Object>)JsonR27.parse(saved);
                var tape=(Map<String,Object>)copy.get(RegimeReadbackR24.KEY);
                switch(mode){
                    case 0:tape.put("anchor",0);break;
                    case 1:tape.put("pending",65);break;
                    case 2:tape.put("movement",1.0);break;
                    case 3:tape.put("observed",0);break;
                    case 4:copy.put("version","R24_SYMBOLIC_INDUCTION_10");break;
                    case 5:tape.put("formal",true);break;
                }
                tape.remove("digest");tape.put("digest",StatsR27.sha256(JsonR27.write(tape)));
                assertThrows(IllegalStateException.class,()->RegimeReadbackR24.reproduce(c,copy));
            }
        }
    }
}
