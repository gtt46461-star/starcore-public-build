package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class FrozenActR24Test {
    static double n(Map<?,?> m,String key){return ((Number)m.get(key)).doubleValue();}
    @Test public void lossesUseTheSameActionsAndZeroCoverageNeverProducesSkill(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(853,129,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            PolicySpecR27 p=ActLedgerR24Test.owner();
            for(int actions:new int[]{0,200}){
                Map<?,?> m=ActLedgerR24.create(p,c,ActLedgerR24Test.trace(c,actions),1);
                Map<?,?> losses=(Map<?,?>)m.get("selectLosses");
                assertEquals(actions/256d,n(losses,"coverage"),1e-12);
                if(actions==0){assertNull(losses.get("ece"));assertNull(losses.get("bss"));continue;}
                double matched=124*.49+76*.09,observed=124*.45*.45+76*.55*.55;
                assertEquals(1-observed/matched,n(losses,"bss"),1e-12);
                assertEquals(.07,n(losses,"ece"),1e-12);
                assertEquals(matched/200,n(losses,"matchedBaselineBrier"),1e-12);
                Map<?,?> bin=(Map<?,?>)((List<?>)m.get("points")).get(5);
                assertEquals(200,((List<?>)bin.get("originalActOrdinals")).size());
                assertEquals(d.ordinals[c.split.selectFrom],((List<?>)bin.get("originalActOrdinals")).get(0));
            }
        }
    }
    @Test public void trainingPoolsAreFrozenBeforeAnySelectionLabelAndSparseHolesAreRejected(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(2100,139,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            PolicySpecR27 p=ActLedgerR24Test.owner();
            ReplayEvaluatorR27.Trace tr=new ReplayEvaluatorR27.Trace(d.size(),c.split.trainFrom,c.split.selectTo,1,1,true);
            for(int j=0;j<240;j++){
                int i=c.split.trainFrom+j;
                tr.skipped[i]=false;tr.act[i]=true;tr.pHit[i]=j<120?.35:.65;
                tr.hit[i]=(byte)(j<90||j>=120&&j<150?1:0);
            }
            double[] mass={.35,.65,.53,.8};
            for(int j=0;j<4;j++){
                int i=c.split.selectFrom+j;tr.skipped[i]=false;tr.act[i]=true;tr.pHit[i]=mass[j];tr.hit[i]=1;
            }
            Map<String,Object> before=FrozenActR24.fit(p,c,tr);
            assertEquals("FROZEN",before.get("status"));assertEquals(2,before.get("pairedActions"));
            assertEquals(1,((Map<?,?>)before.get("outside")).get("TRAIN_BIN_BELOW_20"));
            assertEquals(1,((Map<?,?>)before.get("outside")).get("OUTSIDE_TRAIN_RANGE"));
            // Weighted pooling resolves the decreasing pair to 120/240.
            assertEquals(.25,n(before,"calibratedBrier"),1e-12);
            tr.hit[c.split.selectFrom]=0;
            Map<String,Object> after=FrozenActR24.fit(p,c,tr);
            assertNotEquals(before.get("rawBrier"),after.get("rawBrier"));
            assertEquals(before.get("frozenHash"),after.get("frozenHash"));
            tr.hit[c.split.trainFrom]=0;
            assertNotEquals(before.get("frozenHash"),FrozenActR24.fit(p,c,tr).get("frozenHash"));
            Arrays.fill(tr.act,c.split.trainFrom,c.split.trainTo,false);
            Map<String,Object> none=FrozenActR24.fit(p,c,tr);
            assertEquals("INSUFFICIENT_TRAIN_SUPPORT",none.get("status"));
            assertEquals(4,((Map<?,?>)none.get("outside")).get("TRAIN_SUPPORT_BELOW_200"));
            assertNull(none.get("rawBSS"));assertNull(none.get("calibratedBSS"));
        }
    }
    @Test public void originalTraceReopensAndRehashedWrongParentCannotChangeTemperature(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1900,913,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            PolicySpecR27 p=ActLedgerR24Test.owner();
            Map<String,Object> f=ResearchObservatoryR30R1.compute("R13",c,Collections.singletonList(p),1);
            ActLedgerR24.requireChart(f,c,1,BuildConfig.SOURCE_COMMIT_R26);
            FrozenActR24.reopen(f,c,1);
            Map<String,Object> display=ResearchFrameBoundR30R1.project(f);
            assertEquals(f.get("selectLosses"),display.get("selectLosses"));
            assertEquals(f.get(FrozenActR24.KEY),display.get(FrozenActR24.KEY));
            Map<String,Object> forged=new LinkedHashMap<>(f);
            forged.put("actOwnerSpecR24",new PolicySpecR27(p.ast,p.position,p.rule,p.threshold,p.rate,1.5,false,p.lr,p.forget,p.meta).fullJson());
            assertThrows(IllegalArgumentException.class,()->FrozenActR24.reopen(forged,c,1));
            forged.put("actOwnerSpecR24",p.fullJson());forged.put(FrozenActR24.KEY,Collections.emptyMap());
            assertThrows(IllegalArgumentException.class,()->FrozenActR24.reopen(forged,c,1));
        }
    }
}
