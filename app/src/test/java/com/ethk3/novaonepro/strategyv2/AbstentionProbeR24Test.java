package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class AbstentionProbeR24Test {
    private static PolicySpecR27 program(int axis,boolean conditional){
        PolicySpecR27.Meta origin=IdeaFamilyR27.meta("I14","GENERATE",2,5L,"controlled timing");
        return conditional?SetIntersectionPolicyR30.conditional(axis,8,32,origin)
                :SetIntersectionPolicyR30.spec(axis,8,32,origin);
    }
    @Test public void sameCountsAsPublicSupportForBothKindsOfAbstentionAndGaps(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(650,741,new int[]{270,438});
        int rows=0,abstained=0,missing=0;
        Set<String> seen=new HashSet<>();
        try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
            for(int axis=1;axis<=10;axis++)for(boolean condition:new boolean[]{false,true}){
                PolicySpecR27 p=program(axis,condition);
                boolean[] skip=new boolean[d.size()];
                int n=0;
                for(int i=150;i<650;i++){
                    Map<String,Object> trial=SetIntersectionPolicyR30.support(p,cache,i);
                    String code=(String)trial.get("status");
                    seen.add(code);
                    assertEquals(0,trial.get("filledNumbers"));
                    skip[i]=(i+axis)%7!=0;
                    if(skip[i]&&(code.equals("ABSTAIN_INTERSECTION_LT3")||code.equals("ABSTAIN_CONDITION")))n++;
                    if(code.equals("BLOCKED_HISTORY_OR_GAP"))missing++;
                    rows++;
                }
                assertEquals(n,SetIntersectionPolicyR30.abstentionsR24(p,cache,150,650,skip));
                assertEquals(0,SetIntersectionPolicyR30.abstentionsR24(p,cache,270,301,skip));
                Arrays.fill(skip,false);
                assertEquals(0,SetIntersectionPolicyR30.abstentionsR24(p,cache,150,650,skip));
                abstained+=n;
            }
        }
        assertTrue(seen.toString(),seen.containsAll(Arrays.asList("ABSTAIN_CONDITION","ABSTAIN_INTERSECTION_LT3","SUPPORTED_K3","BLOCKED_HISTORY_OR_GAP")));
        assertTrue(missing>0&&abstained>0);
        System.out.println("R24_ABSTENTION_CONTROLLED rows="+rows+" counts="+abstained+" gaps="+missing);
    }
    @Test public void doesNotReadPastProbeOrRelaxInputs(){
        try(FeatureCacheR27 cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(650,41,null))){
            PolicySpecR27 p=program(8,true);
            assertThrows(IllegalArgumentException.class,()->SetIntersectionPolicyR30.abstentionsR24(p,cache,0,501,new boolean[650]));
            assertThrows(IllegalArgumentException.class,()->SetIntersectionPolicyR30.abstentionsR24(p,cache,1,250,new boolean[180]));
            assertThrows(IllegalArgumentException.class,()->SetIntersectionPolicyR30.abstentionsR24(
                    p.withAst(PolicyAstR27.leaf("set_intersection",8,8),p.meta),cache,1,20,new boolean[20]));
        }
    }
}
