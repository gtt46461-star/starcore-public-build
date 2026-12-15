package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class PendingForkR24Test {
    static PolicySpecR27 program(int index){
        int position=index%10+1;
        Node scores=op("add",op("zscore",leaf("cross",position,1)),
                op("zscore",leaf("slot_match",position)));
        return new PolicySpecR27(scores,position,PolicySpecR27.Rule.QUANTILE,
                0,.30,1.25,true,.07,.003,
                new PolicySpecR27.Meta("I02","GENERATE",List.of(),2,Long.MAX_VALUE-index,
                    "恢复测量 "+index+" 本记录为隔离实验"));
    }
    @Test public void freshGraphCarriesExactlyThePersistedProgramAndNeverReusesAnArray(){
        EvolutionLoopR27.Pending a=new EvolutionLoopR27.Pending();
        a.spec=program(3);
        assertTrue(BirthGateR27.candidateContract(a.spec).ok);
        a.sig=new int[]{3,4,5};a.tau=.65;a.researchProposal="source-key";
        a.reason="RESEARCH";a.structural=true;
        String before=a.spec.fullJson();
        EvolutionLoopR27.Pending b=EvolutionLoopR27.detachedPendingR24(a);
        assertEquals(before,b.spec.fullJson());
        assertEquals(a.spec.policyHash(),b.spec.policyHash());
        assertEquals(a.researchProposal,b.researchProposal);
        assertTrue(b.structural);assertEquals(a.tau,b.tau,0);
        assertArrayEquals(a.sig,b.sig);
        b.sig[0]=99;
        b.spec.ast.kids[0].kids[0].ints[0]=9;
        b.spec.ast.kids[1]=constant(0);
        assertEquals(3,a.sig[0]);
        assertEquals(before,a.spec.fullJson());
        assertNotEquals(before,b.spec.fullJson());
        assertEquals(before,EvolutionLoopR27.detachedPendingR24(a).spec.fullJson());
    }

    @Test public void privateCopyMatchesColdCursorForAWholePendingBatchAndKeepsRefusals(){
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        try(FeatureCacheR27 cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(3000,71,null));
            EvolutionLoopR27 original=new EvolutionLoopR27(cfg,cache,null,()->100L)){
            for(int i=0;i<128;i++)original.addPendingForTest(program(i));
            original.addPendingForTest(null);
            original.addPendingForTest(NullPipelineSimulationR30.neutralSeed());
            original.step=3;
            String encoded=original.snapshot();
            long begin=System.nanoTime();
            try(EvolutionLoopR27 fork=original.preparedForkR30()){
                long elapsed=System.nanoTime()-begin;
                assertEquals(encoded,fork.snapshot());
                try(EvolutionLoopR27 cold=EvolutionLoopR27.restore(encoded,cfg,cache,null,()->100L)){
                    assertEquals(cold.snapshot(),fork.snapshot());
                    assertEquals(cold.admissionInputsR24(),fork.admissionInputsR24());
                }
                System.out.println("R24_DETACHED_FORK pending=130 wire="+encoded.length()+" elapsedNs="+elapsed);
            }
            assertEquals(encoded,original.snapshot());
        }
    }
    @Test public void malformedAndOversizedPendingKeepOriginalRejectionBoundaries(){
        EvolutionLoopR27.Pending invalid=new EvolutionLoopR27.Pending();
        invalid.spec=program(1).withAst(constant(Double.NaN),program(1).meta);
        invalid.reason="INVALID";invalid.state="REJECTED";
        EvolutionLoopR27.Pending copy=EvolutionLoopR27.detachedPendingR24(invalid);
        assertNull(copy.spec);assertEquals("INVALID",copy.reason);assertEquals("REJECTED",copy.state);
        Node tooDeep=leaf("trans1");
        for(int n=0;n<67;n++)tooDeep=op("zscore",tooDeep);
        EvolutionLoopR27.Pending deep=new EvolutionLoopR27.Pending();
        deep.spec=program(0).withAst(tooDeep,program(0).meta);
        assertThrows(IllegalArgumentException.class,()->EvolutionLoopR27.detachedPendingR24(deep));
    }

    @SuppressWarnings("unchecked")
    static List<EvolutionLoopR27.Pending> batch(EvolutionLoopR27 loop)throws Exception{
        var field=EvolutionLoopR27.class.getDeclaredField("pending");
        field.setAccessible(true);
        return (List<EvolutionLoopR27.Pending>)field.get(loop);
    }

    @Test public void reopenComputesTrainingBehaviorOnlyForSurvivorsAndNeverUsesSelectAsBirth()throws Exception{
        compareColdReplay(true);
    }
    @Test public void noSurvivorsDoNotTriggerBehaviorRecomputation()throws Exception{
        compareColdReplay(false);
    }
    private void compareColdReplay(boolean signal)throws Exception{
        ReplayDatasetR27 sample=ReplayDatasetR27.synthetic(3000,71,null);
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        try(var cache=new FeatureCacheR27(signal?sample.planted(.46,5):sample);
            var original=new EvolutionLoopR27(cfg,cache,new R27BirthGateTest.Recorder(),()->100L)){
            original.step();
            PolicySpecR27 probe=program(0);
            original.addPendingForTest(probe.withAst(leaf("cross",2,1),probe.meta));
            for(int i=1;i<10;i++)original.addPendingForTest(program(i));
            original.step=3;original.step();
            Map<String,int[]> born=new TreeMap<>();
            for(var p:batch(original))if("BORN".equals(p.state)){
                assertNotNull(p.sig);born.put(p.spec.policyHash(),p.sig.clone());
            }
            assertTrue("real gate admissions "+born.size(),born.size()>=3);
            String text=original.snapshot();
            long begin=System.nanoTime();
            try(var cold=EvolutionLoopR27.restore(text,cfg,cache,new R27BirthGateTest.Recorder(),()->100L)){
                assertEquals(text,cold.snapshot());
                long recovered=System.nanoTime()-begin;
                assertEquals(0,batch(cold).stream().filter(p->p.sig!=null).count());
                cold.step();
                assertEquals(5,cold.step);
                try(var reopen=EvolutionLoopR27.restore(cold.snapshot(),cfg,cache,new R27BirthGateTest.Recorder(),()->100L)){
                    assertEquals(0,batch(reopen).stream().filter(p->p.sig!=null).count());
                    original.step();
                    original.step();
                    reopen.step();
                    assertEquals(original.population.size(),reopen.population.size());
                    assertEquals("selection",signal,!reopen.population.isEmpty());
                    assertTrue(reopen.population.size()<born.size());
                    for(int i=0;i<reopen.population.size();i++){
                        var survivor=reopen.population.get(i);
                        assertEquals(original.population.get(i).hash(),survivor.hash());
                        assertArrayEquals(born.get(survivor.hash()),survivor.sig);
                        var full=new BirthGateR27(cache,reopen.context().split.trainTo).check(survivor.spec);
                        assertTrue(full.ok);assertArrayEquals(full.signature,survivor.sig);
                    }
                    assertEquals(reopen.population.size(),batch(reopen).stream().filter(p->p.sig!=null).count());
                    System.out.println("R24_COLD_BIRTH_RESTORE signal="+signal+" admitted="+born.size()+" selected="+reopen.population.size()+" ns="+recovered);
                }
            }
        }
    }

    @Test public void coldBornCannotHideAProgramOutsideTheConfiguredDepth()throws Exception{
        var cfg=new EvolutionLoopR27.Config();
        try(var cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(3000,71,null));
            var original=new EvolutionLoopR27(cfg,cache,new R27BirthGateTest.Recorder(),()->100L)){
            original.step();
            Node deep=leaf("cross",2,1);
            for(int n=0;n<BirthGateR27.MAX_DEPTH+1;n++)deep=op("zscore",deep);
            original.addPendingForTest(program(0).withAst(deep,program(0).meta));
            batch(original).get(0).state="BORN";
            for(int step:new int[]{4,5}){
                original.step=step;
                String text=original.snapshot();
                var invalid=assertThrows(IllegalStateException.class,()->EvolutionLoopR27.restore(
                        text,cfg,cache,new R27BirthGateTest.Recorder(),()->100L));
                assertTrue(invalid.getMessage(),invalid.getMessage().startsWith("R24_INVALID_PENDING_PROGRAM:"));
            }
        }
    }
}
