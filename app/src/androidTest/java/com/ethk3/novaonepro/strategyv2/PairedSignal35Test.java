package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PairedSignal35Test {
    private static double[] next(PolicySpecR27 spec,int run,boolean lastChanged) {
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<=320;i++){
            int[] d={1,2,3,4,5,6,7,8,9,10};
            if(i==320?lastChanged:((i/run)&1)==1){ d[0]=2; d[1]=1; }
            rows.add(new ReplayDatasetR27.Row("S"+(1000000+i),1000000+i,d));
        }
        try(var cache=new FeatureCacheR27(ReplayDatasetR27.of(rows),64)){
            return ReplayEvaluatorR27.predictNext(spec,cache,1.);
        }
    }

    @Test public void sameCountsAndLastNumberButDifferentSuccessor() {
        var law=ControlSupportR24AndroidTest.transitionArm();
        var policy=PolicySpecR27.parse((String)law.get("spec"));
        double[] alternating=next(policy,1,false);
        double[] block=next(policy,4,false);
        assertTrue(alternating[0]>alternating[1]);
        assertTrue(block[1]>block[0]);
        assertArrayEquals(alternating,next(policy,1,true),0.);
        assertArrayEquals(block,next(policy,4,true),0.);
        assertEquals(1.,block[13],0.);
    }

    @Test public void periodicTransitionRetainsTheFailedCalibrationLook(){
        // Exact full 720-ticket block of the first scheduled transition run,
        // 3674160..3674879. No scan over starts, no second look on that ledger.
        var rng=new StatsR27.SplitMix(6102026);
        var history=new ArrayDeque<ReplayDatasetR27.Row>();
        var spec=PolicySpecR27.parse((String)ControlSupportR24AndroidTest.transitionArm().get("spec"));
        var risk=new LineageRiskR35();
        int hits=0;
        for(int i=0;i<1110;i++){
            long ord=3673770+i;
            double[] out=null;
            if(i>=390){
                var input=ReplayDatasetR27.of(new ArrayList<>(history)).append(
                        new ReplayDatasetR27.Row("PLACEHOLDER",ord,new int[]{1,2,3,4,5,6,7,8,9,10}));
                try(var cache=new FeatureCacheR27(input,64)){
                    out=ReplayEvaluatorR27.predictNext(spec,cache,1.);
                }
            }
            int[] numbers=ReplayDatasetR27.randomPermutation(rng);
            if(i%4!=0)for(int j=1;j<10;j++)if(numbers[j]==1){
                numbers[j]=numbers[0];numbers[0]=1;break;
            }
            if(out!=null){
                int a=(int)out[10],b=(int)out[11],c=(int)out[12],y=numbers[0]-1;
                assertEquals(1.,out[13],0.);
                int hit=(a==y||b==y||c==y)?1:0;hits+=hit;
                risk.add(new LineageContrastR24.Arm(hit,1L,Math.min(1.,out[a]+out[b]+out[c])));
            }
            if(history.size()==320)history.removeFirst();
            history.add(new ReplayDatasetR27.Row("S"+ord,ord,numbers));
        }
        assertEquals(597,hits);
        var check=new LinkedHashMap<String,Object>();
        assertFalse(risk.assess(check,true,true));
        var r=(Map<?,?>)check.get(LineageRiskR35.KEY);
        assertEquals(List.of("CHILD_CALIBRATION"),r.get("veto"));
        assertEquals(.07034649313994247,(Double)r.get("equalMassEce"),1e-12);
    }
    @Test public void frozenMixtureReopensWithTheExactControl(){
        var arm=ControlSupportR24AndroidTest.mixtureArm35();
        var spec=PolicySpecR27.parse((String)arm.get("spec"));
        assertEquals(List.of(),PolicyContractR30.violations(spec));
        var invalid=spec.withAst(PolicyAstR27.op("zscore",PolicyAstR27.op("add",
                PolicyAstR27.leaf("trans1"),PolicyAstR27.leaf("freq",1,64))),spec.meta);
        assertEquals(List.of("PROGRAM_RANGE:freq"),PolicyContractR30.violations(invalid));
        assertFalse(BoardMatrixR24.legal(invalid));
        var ref=LineageLedgerR24AndroidTest.signal(1);
        ref=ref.withAst(PolicyAstR27.op("zscore",PolicyAstR27.op("add",PolicyAstR27.leaf("cross",2,1),
                PolicyAstR27.op("add",PolicyAstR27.leaf("cross",3,1),PolicyAstR27.leaf("cross",4,1)))),ref.meta);
        var program=new LineageProgramsR24(new LineageProgramsR24.Program(spec,(Double)arm.get("tau")),
                List.of(),new LineageProgramsR24.Program(ref,1.),null,null);
        var stored=JsonR27.write(program.document());
        var reopened=LineageProgramsR24.reopen((Map<?,?>)JsonR27.parse(stored));
        assertEquals(stored,JsonR27.write(reopened.document()));
        assertEquals(spec.temperature,reopened.child.tau,0.);
        assertEquals(Set.of(LineageProgramsR24.CHILD,LineageProgramsR24.SELECT,
                "NODE_1_DROP_LEFT","NODE_1_DROP_RIGHT"),reopened.roles.keySet());
        assertEquals(4,reopened.unique.size());
    }

    @Test public void independentMixtureDeclaredBeforeLabels(){
        var arm=ControlSupportR24AndroidTest.mixtureArm35();
        var spec=PolicySpecR27.parse((String)arm.get("spec"));
        assertEquals(spec.temperature,(Double)arm.get("tau"),0.);
        assertEquals(9.157459059160589,Math.exp((10./3.)*spec.temperature),1e-10);
        assertNotEquals(ControlSupportR24AndroidTest.transitionArm().get("spec"),arm.get("spec"));
        var a=new StatsR27.SplitMix(419);var b=new StatsR27.SplitMix(419);
        for(int i=0;i<2520;i++){
            int[] x=ControlSupportR24AndroidTest.mixture35(a,1);
            int[] y=ReplayDatasetR27.randomPermutation(b);
            if(b.nextInt(16)!=0)for(int j=1;j<10;j++)if(y[j]==1){y[j]=y[0];y[0]=1;break;}
            assertArrayEquals(y,x);
        }
    }
    @Test public void confirmInverseTemperatureUsingTheProductionReadout(){
        double[] z={3,-1./3,-1./3,-1./3,-1./3,-1./3,-1./3,-1./3,-1./3,-1./3};
        var prob=new double[10];
        double tau=(Double)ControlSupportR24AndroidTest.mixtureArm35().get("tau");
        ReplayEvaluatorR27.softmax(z,tau,null,prob);
        assertEquals(9.157459059160589,prob[0]/prob[1],1e-9);
        var positive=ControlSupportR24AndroidTest.singleMixture35();
        var spec=PolicySpecR27.parse((String)positive.get("spec"));
        assertEquals(List.of(),PolicyContractR30.violations(spec));
        assertEquals(spec.temperature,(Double)positive.get("tau"),0.);
        ReplayEvaluatorR27.softmax(z,spec.temperature,null,prob);
        assertEquals(151.,prob[0]/prob[1],1e-9);
        assertEquals(15./16.+3./160.,prob[0]+prob[1]+prob[2],1e-12);
    }
    @Test public void originalDescriptiveArmStillDoesNotQualify() {
        var desc=PolicySpecR27.parse((String)ChampionPairR24AndroidTest.arm(32).get("spec"));
        var law=PolicySpecR27.parse((String)ControlSupportR24AndroidTest.transitionArm().get("spec"));
        assertFalse(FormulaMechanismR24.applicationInput(desc));
        assertFalse(FormulaMechanismR24.structural(desc));
        assertNotEquals(desc.policyHash(),law.policyHash());
        assertArrayEquals(next(desc,1,false),next(desc,4,false),0.);
    }
}
