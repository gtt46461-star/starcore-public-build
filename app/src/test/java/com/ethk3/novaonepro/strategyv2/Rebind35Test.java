package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class Rebind35Test {
    @Test public void neverRetagAnOldProbeOrReuseItsTrainingTemperature(){
        var a=ReplayDatasetR27.synthetic(5000,44297L,null);
        var b=ReplayDatasetR27.synthetic(5000,201201L,null);
        var cfg=new EvolutionLoopR27.Config();
        try(var first=new FeatureCacheR27(a);var second=new FeatureCacheR27(b);
            var loop=new EvolutionLoopR27(cfg,first,null,()->161L)){
            var member=MemberChoicesR24Test.add(loop,2);
            var champion=MemberChoicesR24Test.add(loop,4);loop.champion=champion.spec;
            var source=new BirthGateR27(first,loop.context().split.trainTo);
            for(var m:loop.population){
                var result=source.check(m.spec);assertTrue(result.detail,result.ok);
                m.sig=result.signature;m.tau=loop.context().temperature(m.spec);m.trace=null;
                loop.refreshKept(m);
            }
            int[] earlier=member.sig.clone();
            String saved=loop.snapshot();
            long before=loop.rng.state;
            loop.rebind(second);
            var target=new BirthGateR27(second,loop.context().split.trainTo);
            var next=target.check(member.spec);
            assertTrue(next.detail,next.ok);
            assertFalse(Arrays.equals(earlier,next.signature));
            System.out.println("SYNTHETIC_REBIND old="+earlier.length+" next="+next.signature.length+
                    " retained="+member.sig.length+" affinity="+BirthGateR27.jaccard(earlier,next.signature));
            assertArrayEquals(next.signature,member.sig);
            assertSame(member,loop.population.get(0));assertEquals(before,loop.rng.state);
            try(var recovered=EvolutionLoopR27.restore(saved,cfg,second,null,()->161L);
                var restart=EvolutionLoopR27.restore(loop.snapshot(),cfg,second,null,()->161L)){
                for(var peer:new EvolutionLoopR27[]{recovered,restart}){
                    for(int k=0;k<loop.population.size();k++){
                        var m=loop.population.get(k);var n=peer.population.get(k);
                        assertEquals(m.hash(),n.hash());assertEquals(m.tau,n.tau,0);
                        assertEquals(m.selectActionsR24,n.selectActionsR24);
                        assertEquals(m.cell,n.cell);assertArrayEquals(m.sig,n.sig);
                        assertEquals(m.actRate,n.actRate,0);assertEquals(m.u,n.u,0);
                    }
                }
            }
        }
    }
    @Test public void registrationsDoNotExposeMutableSignatureMemory(){
        var a=ReplayDatasetR27.synthetic(5000,8411L,null);
        try(var first=new FeatureCacheR27(a)){
            var gate=new BirthGateR27(first,3000);int[] signature={1,2,3};
            gate.register("a",signature,2);signature[2]=5;
            assertArrayEquals(new int[]{1,2,3},gate.signatureOf("a"));
            gate.signatureOf("a")[0]=3;
            assertEquals("a",gate.duplicateOf(new int[]{1,2,3},2));
            assertNull(gate.duplicateOf(new int[]{1,2,3},5));
        }
    }
    @Test public void cancellationLeavesOriginalMembersUsableAndFailureDoesNotBecomeAbstention(){
        var a=ReplayDatasetR27.synthetic(5000,1887L,null);var b=ReplayDatasetR27.synthetic(5000,479L,null);
        var cfg=new EvolutionLoopR27.Config();
        try(var first=new FeatureCacheR27(a);var second=new FeatureCacheR27(b);
            var loop=new EvolutionLoopR27(cfg,first,null,()->181L)){
            var m=MemberChoicesR24Test.add(loop,6);
            var m2=MemberChoicesR24Test.add(loop,8);
            loop.refreshKept(m);loop.refreshKept(m2);
            loop.rebind(first);
            var old=m.boundProbe;var oldKept=m.kept;var ctx=loop.context();
            var wire=loop.snapshot();int[] calls={0};
            assertThrows(CooperativeContinuationR26.EndSpareR24.class,
                ()->CooperativeContinuationR26.inSpareTimeR24(()->++calls[0]>=25,()->{loop.rebind(second);return true;}));
            assertSame(ctx,loop.context());assertSame(oldKept,m.kept);assertSame(old,m.boundProbe);
            assertEquals(wire,loop.snapshot());
            assertEquals(m.hash(),loop.behaviorOwnerR35(old.copy(),m.spec.position));
            m2.spec=m2.spec.withSelector(8,PolicySpecR27.Rule.MARGIN,.51,.5,m2.spec.meta);
            loop.rebind(second);
            assertEquals(1,loop.population.size());assertSame(m,loop.population.get(0));
            assertEquals(1,loop.heldProbesR35().size());
            assertTrue(loop.heldProbesR35().get(0).reason.startsWith("BIRTH_REJECTED(RANGE)"));
            assertNull(loop.behaviorOwnerR35(new int[0],8));
            assertNull(loop.behaviorOwnerR35(old.copy(),m.spec.position));
            assertEquals(m.hash(),loop.behaviorOwnerR35(m.boundProbe.copy(),m.spec.position));
            assertThrows(IllegalArgumentException.class,()->old.register(new BirthGateR27(second,
                    loop.context().split.trainTo),m.spec));
            try(var restored=EvolutionLoopR27.restore(loop.snapshot(),cfg,second,null,()->181L)){
                assertEquals(1,restored.population.size());
                assertEquals(1,restored.heldProbesR35().size());
                assertEquals(m2.hash(),restored.heldProbesR35().get(0).spec.policyHash());
                assertEquals(m.boundProbe.digest,restored.population.get(0).boundProbe.digest);
                assertNull(restored.behaviorOwnerR35(new int[0],8));
            }
        }
    }
}
