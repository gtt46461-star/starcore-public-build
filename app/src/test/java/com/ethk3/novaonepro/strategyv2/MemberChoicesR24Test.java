package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.ProposalDiversityR24.Exposure;

public final class MemberChoicesR24Test {
    static EvolutionLoopR27.Member add(EvolutionLoopR27 loop,int position){
        var m=new EvolutionLoopR27.Member();
        m.spec=new PolicySpecR27(leaf("freq",position,32),position,PolicySpecR27.Rule.QUANTILE,0,.35,1,false,0,0,
                IdeaFamilyR27.meta("I01","TEST",0,30,"probe"));
        m.island=EvolutionLoopR27.island(m.spec);m.tau=1;
        loop.refresh(m);loop.population.add(m);return m;
    }

    @Test public void completeChoiceAgreementOutsideConfirmationWithNoLiveProbabilityBackings(){
        var data=ReplayDatasetR27.synthetic(5000,8933L,new int[]{3478,3511,3521});
        var config=new EvolutionLoopR27.Config();
        try(var cache=new FeatureCacheR27(data);var loop=new EvolutionLoopR27(config,cache,null,()->137L)){
            var ctx=loop.context();var split=ctx.split;
            var probes=BehaviorSignatureR30.probes(data,split);assertTrue(probes.ready());
            var member=add(loop,3);var other=add(loop,7);
            var tape=member.trace;loop.champion=member.spec;
            String failure=loop.failureCluster(),observer=member.selectActionsR24;
            String signature=BehaviorSignatureR30.fromTrace(probes,tape);
            var before=Exposure.read(tape,split.selectFrom,split.selectTo);
            var peer=Exposure.read(other.trace,split.selectFrom,split.selectTo);
            double brier=member.brier,u=member.u,lcb=member.lcb;
            loop.refreshKept(member);
            assertNull(member.trace);var kept=member.kept;assertNotNull(kept);
            assertTrue(kept.payloadBytes()<=data.size()*2);
            assertEquals(signature,kept.behavior(probes));
            assertEquals(observer,ObserverTrajectoryR24.signature(member,ctx));
            assertEquals(failure,loop.failureCluster());assertFalse(failure.isEmpty());
            assertEquals(brier,member.brier,0);assertEquals(u,member.u,0);assertEquals(lcb,member.lcb,0);
            var after=Exposure.read(kept,3,split.selectFrom,split.selectTo);
            int[] a=new int[10],b=new int[10];
            for(int h=0;h<2;h++){before.measure(peer,h,a);after.measure(peer,h,b);}
            assertArrayEquals(a,b);assertTrue(a[2]>0&&a[7]>0);
            int acted=0,missed=0,pass=0,skips=0,first=-1;
            for(int i=split.trainFrom;i<split.selectTo;i++){
                int code=kept.decision(i);
                if(tape.skipped[i]){assertEquals(-1,code);skips++;continue;}
                if(!tape.act[i]){assertEquals(0,code);pass++;continue;}
                assertEquals(3,Integer.bitCount(code));
                for(int j=0;j<3;j++)assertTrue((code&(1<<tape.k3[i*3+j]))!=0);
                if(i>=split.selectFrom){
                    if(first<0)first=i;
                    assertEquals(tape.hit[i],kept.result(i));acted++;if(kept.result(i)==0)missed++;
                }
            }
            assertTrue(acted>0&&missed>0&&pass>0&&skips>0);
            assertThrows(IllegalArgumentException.class,()->kept.result(split.trainFrom));
            assertThrows(IndexOutOfBoundsException.class,()->kept.decision(split.selectTo));
            int saved=kept.result(first);tape.hit[first]^=1;tape.act[first]=false;
            assertEquals(saved,kept.result(first));assertEquals(observer,ObserverTrajectoryR24.signature(member,ctx));
            assertThrows(IllegalStateException.class,()->kept.verify(other,ctx));
            member.tau=.5;
            assertThrows(IllegalStateException.class,()->kept.verify(member,ctx));member.tau=1;
            assertThrows(IllegalArgumentException.class,()->kept.behavior(
                    new BehaviorSignatureR30.Probes("other",probes.hash,probes.rows)));
            var rows=probes.rows.clone();rows[3]=split.selectFrom;
            assertThrows(IllegalArgumentException.class,()->kept.behavior(
                    new BehaviorSignatureR30.Probes(data.datasetHash,probes.hash,rows)));
            System.out.println("PROBE CHOICES raw="+(39L*data.size())+" compact="+kept.payloadBytes()+
                    " decisions="+acted+" skips="+skips+" pass="+pass);
        }
    }
    @Test public void preparedCopySharesImmutableDecisionsRebindRelearnsAndControlKeepsScores(){
        var data=ReplayDatasetR27.synthetic(5000,44297L,null);
        var next=ReplayDatasetR27.synthetic(5000,201201L,null);
        var config=new EvolutionLoopR27.Config();
        try(var cache=new FeatureCacheR27(data);var more=new FeatureCacheR27(next);
            var loop=new EvolutionLoopR27(config,cache,null,()->161L)){
            var member=add(loop,2);
            loop.refreshKept(member);var original=member.kept;assertNotNull(original);
            try(var copy=loop.preparedForkR30()){
                var clone=copy.population.get(0);
                assertSame(original,clone.kept);assertNull(clone.trace);
                clone.kept.verify(clone,copy.context());
            }
            loop.rebind(more);var fresh=member.kept;
            assertNotSame(original,fresh);fresh.verify(member,loop.context());
            assertThrows(IllegalStateException.class,()->original.verify(member,loop.context()));
            var reference=loop.context().selectTrace(member.spec,member.tau);
            var probes=BehaviorSignatureR30.probes(next,loop.context().split);
            assertEquals(BehaviorSignatureR30.fromTrace(probes,reference),fresh.behavior(probes));
            var control=new EvolutionLoopR27.Config();control.nullControl=false;
            try(var negative=new EvolutionLoopR27(control,more,null,()->161L)){
                var untouched=add(negative,2);negative.refreshKept(untouched);
                assertNotNull(untouched.trace);assertNull(untouched.kept);
            }
        }
    }
}
