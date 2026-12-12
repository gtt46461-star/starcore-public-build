package com.ethk3.novaonepro.strategyv2;
import static org.junit.Assert.*;
import java.io.IOException;
import java.util.*;
import org.junit.Test;
import com.ethk3.novaonepro.ResearchSemanticsGeneratedR967;

public final class SeedRecoveryR24Test {
    private static String h(String v){return StatsR27.sha256(v);}
    @Test public void directShadowWaitsButDevelopmentCanProceed()throws Exception{
        ModelGenomeSU2 original=FamilyRegistryR26.genome("F03");
        ModelGenomeSU2 direct=original.bindBirth(h("history"),4000);
        for(int rows=64;rows<128;rows++){
            final int n=rows;
            assertThrows(IOException.class,()->ColdRebirthR34.requireDirectShadowWindowR21(direct,n));
            ColdRebirthR34.requireDirectShadowWindowR21(original,n);
        }
        ColdRebirthR34.requireDirectShadowWindowR21(direct,128);
        assertThrows(IllegalArgumentException.class,()->ColdRebirthContractR34.requireParentIdentity(h("abi"),4000,1,h("state"),""));
    }
    @Test public void warmParentAndColdGraphCannotInheritEligibility()throws Exception{
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(192,-1,-1,192);
        ModelGenomeSU2 g=FamilyRegistryR26.genome("F03").bindBirth(h("history"),4000);
        try(LiveStateR26 parent=new LiveStateR26(g)){
            for(int i=0;i<64;i++)parent.learn(d.draws[i]);
            byte[] prior=parent.encode();
            WarmCandidateR26.Parent p=new WarmCandidateR26.Parent();
            p.policy=g.key();p.hash=LiveStateR26.hash(prior);p.exposure=4000;p.cursor=64;p.checkpoint=h("original");
            WarmModelSeedR26.Seed seed=WarmModelSeedR26.prepare(g.text(),prior,p.hash,p.checkpoint,4000,h("new"),4001,4128);
            WarmCandidateR26.validateForkR24(p,seed,h("new"),4001,4128);
            assertThrows(IOException.class,()->WarmCandidateR26.validateForkR24(p,seed,h("different"),4001,4128));
            assertThrows(IOException.class,()->WarmCandidateR26.validateForkR24(p,seed,h("new"),4000,4128));
            ModelGenomeSU2.Member m=seed.genome.members.get(0);
            Map<String,String> params=ColdRebirthContractR34.coldParameters(m.params,h("parent"),h("otherABI"));
            assertFalse(WarmModelSeedR26.has(params));
            ModelGenomeSU2 cold=new ModelGenomeSU2(Collections.singletonList(new ModelGenomeSU2.Member(m.kind,params,m.weight)),
                g.pool,g.sink,g.gate,g.coverage,g.metaC,g.calibrated).bindBirth(h("new"),4128);
            assertNotEquals(cold.key(),g.key());assertNotEquals(cold.key(),seed.genome.key());
            try(LiveStateR26 a=WarmModelSeedR26.restore(seed.genome,seed.initializer());
                LiveStateR26 b=LiveStateR26.decode(seed.genome.text(),seed.state(),LiveStateR26.hash(seed.state()));
                LiveStateR26 c=new LiveStateR26(cold)){
                assertEquals(0,c.samples());assertEquals(0,a.samples());assertFalse(a.live.thrValid);
                a.forecast();b.forecast();c.forecast();
                assertTrue(Arrays.deepEquals(a.table(),b.table()));assertFalse(Arrays.deepEquals(c.table(),a.table()));
                for(int i=64;i<80;i++){a.learn(d.draws[i]);b.learn(d.draws[i]);c.learn(d.draws[i]);}
                assertArrayEquals(a.encode(),b.encode());assertEquals(16,a.samples());assertEquals(16,c.samples());
            }
            assertArrayEquals(prior,parent.encode());
        }
    }
    private static ModelPublicationR31.Plan plan(String source,long revision,String abi){
        ModelPublicationR31.Plan p=new ModelPublicationR31.Plan("k","FOUNDRY_BIRTH",source,revision,-1,1);
        p.put("FOUNDRY_ROOT","id","child",source,123,"blob","RUNNING",1,abi);
        return p;
    }
    @Test public void cannotResumeAnotherSeedUnderSameId()throws Exception{
        String abi=ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256;
        try(ModelPublicationR31.Plan a=plan("a",1,abi);ModelPublicationR31.Plan same=plan("a",1,abi);
            ModelPublicationR31.Plan stale=plan("a",1,h("other"));ModelPublicationR31.Plan moved=plan("b",2,abi)){
            ModelPublicationR31.requireCurrentSeedR24(a);
            ModelPublicationR31.requireSameRequestR24(a,same);
            assertThrows(IOException.class,()->ModelPublicationR31.requireCurrentSeedR24(stale));
            assertThrows(IOException.class,()->ModelPublicationR31.requireSameRequestR24(a,stale));
            assertThrows(IOException.class,()->ModelPublicationR31.requireSameRequestR24(a,moved));
        }
    }
}
