package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class CreditScope35Test {
    static EvolutionLoopR27 open(FeatureCacheR27 f){
        return new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,new R27BirthGateTest.Recorder(),()->0L);
    }
    static void seed(CreationBudgetR31 b){
        for(int i=0;i<3;i++)assertTrue(b.creditOperator("M_LEAF","parent","child-"+i,"W",.025,.001));
        assertEquals(.024,b.operatorCredit("M_LEAF"),1e-12);
    }
    @Test public void correctedLabelsCannotKeepPriorGenerationInfluence(){
        var d=ReplayDatasetR27.synthetic(3000,11,null);
        int[][] corrected=d.draws.clone();
        int t=SplitR27.of(d,null).selectFrom+17;
        int[] row=corrected[t]=corrected[t].clone();
        int x=row[2];row[2]=row[0];row[0]=x;
        var revised=d.withDraws(corrected);
        assertNotEquals(d.datasetHash,revised.datasetHash);
        try(var f=new FeatureCacheR27(d);var changed=new FeatureCacheR27(revised);var l=open(f)){
            seed(l.creation);
            l.rebind(changed);
            assertEquals(0,l.creation.operatorSupport("M_LEAF"));
            assertEquals(0,l.creation.operatorCredit("M_LEAF"),0);
        }
    }
    @Test public void sameInputRetainsOnlyOneContributionAcrossRestart(){
        var d=ReplayDatasetR27.synthetic(3000,72,null);
        try(var f=new FeatureCacheR27(d);var same=new FeatureCacheR27(d);var l=open(f)){
            seed(l.creation);l.rebind(same);
            var b=CreationBudgetR31.restore(JsonR27.parse(JsonR27.write(l.creation.json())));
            for(int i=0;i<3;i++)assertFalse(b.creditOperator("M_LEAF","parent","child-0","W",.025,.001));
            assertEquals(3,b.operatorSupport("M_LEAF"));assertEquals(.024,b.operatorCredit("M_LEAF"),1e-12);
        }
    }
    @Test public void changedLegacyAggregateCannotSteerNextGenerationOnReopen(){
        var d=ReplayDatasetR27.synthetic(3000,72,null);
        try(var f=new FeatureCacheR27(d);var l=open(f)){
            seed(l.creation);
            Map<?,?> raw=(Map<?,?>)JsonR27.parse(JsonR27.write(l.creation.json()));
            ((Map<?,?>)raw.get("operator")).remove("M_LEAF");
            assertThrows(IllegalArgumentException.class,()->CreationBudgetR31.restore(raw));
        }
    }
    @Test public void paidOnceConflictingCostsAndLegacyInfluenceRefused(){
        var b=new CreationBudgetR31(5L,5000,300);
        seed(b);
        assertThrows(IllegalStateException.class,()->b.creditOperator("M_LEAF","parent","child-1","W",.025,.005));
        assertEquals(3,b.operatorSupport("M_LEAF"));
        var legacy=b.json();
        legacy.remove(CreditBookR35.KEY);
        var migrated=CreationBudgetR31.restore(JsonR27.parse(JsonR27.write(legacy)));
        assertEquals(0,migrated.operatorSupport("M_LEAF"));
        assertNotEquals(b.credit.proof(),migrated.credit.proof());
        assertEquals(migrated.json(),CreationBudgetR31.restore(JsonR27.parse(JsonR27.write(migrated.json()))).json());
    }
    static void publish(FeatureCacheR27 f, int seed){
        int r=480;
        long t=f.data.ordinals[r];
        var model=new ModelSurfaceProviderR30.FrozenModelRef(new AtomNetR27(12,seed).encode(),t-1,10_000);
        var pit=new ModelSurfaceProviderR30.Pit(t,t-1,1,ModelSurfaceProviderR30.historyHash(f.data,r),
                AtomNetR27.positionedInput(new double[]{.2,.8},1),19_000,20_000,20_000,30_000);
        var surface=ModelSurfaceProviderR30.predict(pit,model);
        f.bindModelSurfaces(ModelSurfaceProviderR30.source(
                Collections.singletonMap(ModelSurfaceProviderR30.key(r,1),surface),Collections.emptyMap()));
    }
    @Test public void modelVersionNumberCanCollideAfterDeathButWeightsCannot(){
        var d=ReplayDatasetR27.synthetic(3000,71,null);
        try(var a=new FeatureCacheR27(d);var b=new FeatureCacheR27(d)){
            publish(a,31);publish(b,58);
            assertEquals(a.modelSourceVersion(),b.modelSourceVersion());
            try(var l=open(a)){
                seed(l.creation);l.rebind(b);
                assertEquals(0,l.creation.operatorSupport("M_LEAF"));
                seed(l.creation);publish(a,58);l.rebind(a);
                assertEquals(3,l.creation.operatorSupport("M_LEAF"));
            }
        }
    }
    @Test public void creditDoesNotTouchModelRowsAfterSelection(){
        var d=ReplayDatasetR27.synthetic(3000,71,null);
        int limit=SplitR27.of(d,null).selectTo;
        try(var a=new FeatureCacheR27(d)){
            a.bindModelSurfaces(new ModelSurfaceProviderR30.Source(){
                public ModelSurfaceProviderR30.Surface at(int r,int p){assertTrue(r<limit);return null;}
                public String reason(int r,int p){throw new AssertionError();}
            });
            try(var l=open(a)){seed(l.creation);}
        }
    }
    @Test public void cancelledPartitionReadLeavesPriorContextAndBookIntact(){
        var d=ReplayDatasetR27.synthetic(3000,71,null);
        try(var a=new FeatureCacheR27(d);var b=new FeatureCacheR27(d);var l=open(a)){
            seed(l.creation);String old=l.creation.credit.proof();
            b.bindModelSurfaces(new ModelSurfaceProviderR30.Source(){
                public ModelSurfaceProviderR30.Surface at(int r,int p){
                    if(r==70)throw new java.util.concurrent.CancellationException();
                    return null;
                }
                public String reason(int r,int p){throw new AssertionError();}
            });
            assertThrows(java.util.concurrent.CancellationException.class,()->l.rebind(b));
            assertSame(a,l.context().cache);
            assertEquals(old,l.creation.credit.proof());
            assertEquals(3,l.creation.operatorSupport("M_LEAF"));
        }
    }
}
