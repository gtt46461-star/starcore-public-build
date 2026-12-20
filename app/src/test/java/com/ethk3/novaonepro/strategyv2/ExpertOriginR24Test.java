package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class ExpertOriginR24Test {
    static PolicySpecR27 parent(int j){
        return new PolicySpecR27(op("zscore",leaf("crosscond",j)),1,PolicySpecR27.Rule.ALWAYS,
                0,1,1,false,.01,0,IdeaFamilyR27.meta("I09","GENERATE",0,27,"control"));
    }
    static ExpertProposalsR27.Proposal offer(IdeaFamilyR27.Context c,String expert,long seed){
        List<ExpertProposalsR27.Proposal> all=ExpertProposalsR27.propose(expert,c,new StatsR27.SplitMix(seed));
        assertEquals(1,all.size());
        return all.get(0);
    }
    @Test public void draftsAreReproducibleWithoutInventingAnAncestor(){
        IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();
        for(String id:new String[]{"E03","E04","E05","E06","E07","E08","E09","E11","E12","E13"}){
            for(int i=1;i<=8;i++){
                ExpertProposalsR27.Proposal p=offer(c,id,i*107L);
                assertNotNull(id,p.spec);
                assertTrue("draft leaked as a parent "+id,p.spec.meta.parents.isEmpty());
                assertEquals("DRAFT_ROOT",p.sourceInputs.get("originR24"));
                assertNull(p.sourceInputs.get("parentHash"));
                assertNull(p.sourceInputs.get("failureProfile"));
                String doc=(String)p.sourceInputs.get("draftProgramR24");
                PolicySpecR27 draft=PolicySpecR27.parse(doc);
                assertEquals(doc,draft.fullJson());assertEquals(draft.position,p.spec.position);
                assertEquals(p.json(),offer(c,id,i*107L).json());
                if(id.equals("E11")||id.equals("E12"))assertEquals("EXPERT_PARAMETER_DRAFT",FormulaIdentityR341.origin(p.spec));
            }
        }
    }
    @Test public void unchangedImportHasSourceIdentityNoSelfEdgeAndNoRootCredit(){
        IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();
        PolicySpecR27 legacy=parent(5);c.legacySeeds=Collections.singletonList(legacy);
        for(PolicySpecR27 champ:new PolicySpecR27[]{null,parent(2),legacy}){
            c.champion=champ;
            ExpertProposalsR27.Proposal p=offer(c,"E02",43);
            assertEquals(legacy.policyHash(),p.spec.policyHash());
            assertTrue("legacy import became its own parent",p.spec.meta.parents.isEmpty());
            assertEquals("IMPORTED_SEED",FormulaIdentityR341.origin(p.spec));
            assertEquals("LEGACY_IMPORT",p.sourceInputs.get("originR24"));
            assertEquals(legacy.fullJson(),p.sourceInputs.get("importProgramR24"));
            assertNull(p.sourceInputs.get("parentHash"));
            assertEquals(Collections.emptyList(),p.sourceInputs.get("parentsR24"));
        }
    }
    @Test public void establishedParentSurvivesSelectorAndActualStructureChange(){
        IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.generation=1;c.champion=parent(6);
        for(String id:new String[]{"E11","E12","E05","E03","E13"}){
            ExpertProposalsR27.Proposal p=offer(c,id,67);
            assertNotNull(p.spec);assertNotEquals(c.champion.policyHash(),p.spec.policyHash());
            assertEquals(Collections.singletonList(c.champion.policyHash()),p.spec.meta.parents);
            assertEquals(p.spec.meta.parents,p.sourceInputs.get("parentsR24"));
            assertEquals("PARENTED",p.sourceInputs.get("originR24"));
            assertEquals(c.champion.policyHash(),p.sourceInputs.get("parentHash"));
            assertFalse(p.sourceInputs.containsKey("draftProgramR24"));
            assertEquals("PARENTED_PROPOSAL",FormulaIdentityR341.origin(p.spec));
        }
    }
    @Test public void receiptOnlyExpertsNeverWriteAnEdgeOrAProgram(){
        IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();c.champion=parent(3);c.generation=4;
        for(String id:new String[]{"E01","E02","E10","E14","E15","E16"}){
            ExpertProposalsR27.Proposal p=offer(c,id,67579);
            assertNull(p.spec);assertNull(p.sourceInputs.get("parentHash"));
            assertEquals(Collections.emptyList(),p.sourceInputs.get("parentsR24"));
            assertEquals("AUDIT_ONLY",p.sourceInputs.get("originR24"));
            assertEquals(c.champion.policyHash(),p.sourceInputs.get("contextChampionR24"));
        }
    }
}
