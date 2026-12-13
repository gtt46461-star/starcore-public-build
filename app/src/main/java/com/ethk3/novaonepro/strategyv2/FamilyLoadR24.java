package com.ethk3.novaonepro.strategyv2;

import java.util.concurrent.atomic.AtomicReference;

/** Load between worker slices before entering EvolutionLoop class initialization.
 * A suspension while holding the class-initialization lock could block unrelated
 * readers or leave a permanently erroneous class on cancellation. */
final class FamilyLoadR24 {
    private static final AtomicReference<IdeaFamilyR27[]> COMPLETE=new AtomicReference<>();
    private FamilyLoadR24(){}
    static IdeaFamilyR27[] build(Runnable boundary){
        IdeaFamilyR27[] result=new IdeaFamilyR27[21];
        boundary.run();result[0]=new IdeaI00RandomBaselineR27();
        boundary.run();result[1]=new IdeaI01FrequencyReversionR27();
        boundary.run();result[2]=new IdeaI02GapCycleR27();
        boundary.run();result[3]=new IdeaI03TransitionChainR27();
        boundary.run();result[4]=new IdeaI04CrossPositionR27();
        boundary.run();result[5]=new IdeaI05PermutationConsistencyR27();
        boundary.run();result[6]=new IdeaI06RegimeSwitchR27();
        boundary.run();result[7]=new IdeaI07FragmentRetrievalR27();
        boundary.run();result[8]=new IdeaI08NeuralRepresentationR27();
        boundary.run();result[9]=new IdeaI09SymbolicFormulaR27();
        boundary.run();result[10]=new IdeaI10FailureRepairR27();
        boundary.run();result[11]=new IdeaI11ComplementaryEnsembleR27();
        boundary.run();result[12]=new IdeaI12LegacyAssetR27();
        boundary.run();result[13]=new IdeaI13SelectorOnlyR27();
        boundary.run();result[14]=new SetIntersectionPolicyR30();
        boundary.run();
        IdeaFamilyR27[] extra=StructureGeneratorRegistryR30.ALL;
        if(extra.length!=6)throw new IllegalStateException("R24_GENERATOR_REGISTRY_CHANGED");
        System.arraycopy(extra,0,result,15,extra.length);
        boundary.run();
        return result;
    }
    static IdeaFamilyR27[] obtain(boolean cooperative){
        IdeaFamilyR27[] all=COMPLETE.get();
        if(all==null){
            IdeaFamilyR27[] candidate=build(cooperative?CooperativeContinuationR26::poll:()->{});
            COMPLETE.compareAndSet(null,candidate);
            all=COMPLETE.get();
        }
        return all;
    }
}
