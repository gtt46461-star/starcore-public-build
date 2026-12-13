package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;

/** Planted mechanisms falsify the search. These artificial data never
 * enter the runtime input, monetary accounts or qualification stores. */
public class SymbolicInductionR24Test {
    static ReplayDatasetR27 source(int mode,long seed){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,seed,null);
        if(mode==0)return d;
        StatsR27.SplitMix random=new StatsR27.SplitMix(seed+11);
        int[][] x=new int[d.size()][];
        int[] last=new int[11];
        for(int t=0;t<d.size();t++){
            int[] a=x[t]=d.draws[t].clone();
            if(t>40&&random.chance(.91)){
                int[] previous=x[t-1];
                int which=1+random.nextInt(mode==3?3:2);
                int target=previous[which];
                if(mode==2){
                    int oldest=1;
                    for(int j=2;j<=10;j++)if(last[j]<last[oldest])oldest=j;
                    if(random.chance(.56))target=oldest;
                    else target=previous[1];
                }
                if(mode==4){
                    target=previous[1];
                    for(int k=2;k<6;k++)if(last[previous[k]]<last[target])target=previous[k];
                }
                int j=0;while(a[j]!=target)j++;
                a[j]=a[0];a[0]=target;
            }
            last[a[0]]=t;
        }
        return d.withDraws(x);
    }
    static CreationBudgetR31 budget(){return new CreationBudgetR31(27,1L<<31,1L<<30);}
    static Result run(ReplayDatasetR27 d){
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            return infer(c,1,0,0,4,6,Collections.emptySet(),budget());
        }
    }
    @Test public void changingTheHistoryAloneChangesTheLearnedMechanismAndExecutable(){
        Set<String> structures=new HashSet<>(),policies=new HashSet<>();
        for(int mode=0;mode<=4;mode++){
            Result a=run(source(mode,2352L));
            System.out.println("R24_INDUCTION_TEST mode="+mode+" "+JsonR27.write(a.paper));
            if(mode==0){assertNull(a.proposal);continue;}
            if(a.proposal==null)continue;
            assertEquals("SEND_TO_BIRTH_GATE",a.paper.get("result"));
            assertEquals(Collections.emptyList(),PolicyContractR30.violations(a.proposal));
            assertEquals(a.proposal.policyHash(),PolicySpecR27.parse(a.proposal.fullJson()).policyHash());
            assertTrue(((List<?>)a.paper.get("leaveOneOut")).size()>=2);
            structures.add((String)a.paper.get("idea"));policies.add(a.proposal.policyHash());
        }
        assertTrue(structures.toString(),structures.size()>=2);
        assertTrue(policies.size()>=2);
    }
}
