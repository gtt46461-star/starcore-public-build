package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class FailureEditR24Test {
    static PolicySpecR27 spec(Node n) {
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                IdeaFamilyR27.meta("I04","PROBE",1,1,"controlled SELECT ablation"));
    }
    static Node signal(){return op("zscore",leaf("cross",2,1));}
    static Node noise(){return op("zscore",leaf("freq",7,32));}
    @Test @SuppressWarnings("unchecked") public void actualFailureClusterVerifiedOnCompleteBlocksAndEveryNodeBound(){
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(3600,956,null).planted(.95,482);
        try(FeatureCacheR27 f=new FeatureCacheR27(data);EvalContextR27 c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            PolicySpecR27 p=spec(op("sub",noise(),signal()));
            FailureEditR24 work=new FailureEditR24(c,p);work.slot=1;
            Map<String,Object> raw=work.measure();
            Map<String,Object> row=(Map<String,Object>)JsonR27.parse(JsonR27.write(raw));
            assertEquals(row.toString(),"PROPOSE",row.get("decision"));
            assertEquals("$",row.get("path"));assertEquals(signal().toString(),row.get("afterNode"));
            PolicySpecR27 a=FailureEditR24.verify(p,row,c);assertNotNull(a);
            assertEquals(a.policyHash(),row.get("childHash"));assertEquals(signal(),a.ast);
            assertNull(FailureEditR24.verify(a,row,c));
            for(String key:Arrays.asList("afterNode","beforeNode","path","parentAst","cluster","actualAst","childHash","pairKeysAndLossHash","contract","semanticHash","lower","through","hitsAdded")){
                Object old=row.put(key,"afterNode".equals(key)?noise().toString():"revoked");
                assertNull(key,FailureEditR24.verify(p,row,c));row.put(key,old);
            }
            assertNotNull(FailureEditR24.verify(p,row,c));
            System.out.println("R05 CONTROLLED SELECT ONLY "+JsonR27.write(row));
        }
    }
    @Test public void noBehavioralChangeDeclinedAndParameterIsSeparate(){
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(1600,1566,null);
        try(FeatureCacheR27 f=new FeatureCacheR27(data);EvalContextR27 c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            PolicySpecR27 p=spec(op("mix",.5,noise(),noise()));
            FailureEditR24 work=new FailureEditR24(c,p);
            assertEquals("REJECTED",work.measure().get("decision"));
            Map<String,Object> frame=ResearchObservatoryR30R1.compute("R05",c,Collections.singletonList(p),1);
            Map<?,?> row=(Map<?,?>)ResearchObservatoryR30R1.points(frame).get(0);
            assertEquals(FailureEditR24.PARAM,row.get("kindR24"));assertNotNull(FailureEditR24.verify(p,row,c));
            assertTrue(frame.containsKey("declinedStructuralEdit"));
        }
    }
}
