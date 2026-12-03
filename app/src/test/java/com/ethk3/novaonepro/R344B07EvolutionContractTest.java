package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercise real formula parsing, typed transfer and role boundaries on the host. */
public final class R344B07EvolutionContractTest {
    private static PolicySpecR27 program(String ast, int position) {
        return new PolicySpecR27(PolicyAstR27.parse(ast), position, PolicySpecR27.Rule.QUANTILE,
                0d,.15d,1d,true,.01d,.01d,IdeaFamilyR27.meta("I09","TEST",1,344033L,"Engineering program"));
    }

    private static final String FIRST = "(add (zscore (freq 1 8)) (zscore (trans1)))";
    private static final String SECOND = "(add (zscore (freqnb 1 32)) (zscore (trans2)))";
    private static final String INPUT = StatsR27.sha256("discovery");
    private static final String A = StatsR27.sha256("first SELECT receipt"), B = StatsR27.sha256("second SELECT receipt");

    private static TypedGenerationRuleR342 induct(PolicySpecR27 first, PolicySpecR27 second, String proof) {
        return TypedGenerationRuleR342.induct(first, A, second, proof, INPUT, 1L, 100L, 200L, "ENGINEERING_ABI");
    }

    @Test public void distinctCrossedProgramsSurviveCanonicalReopenAndRequireLaterInput() {
        PolicySpecR27 first = program(FIRST, 1), second = program(SECOND, 1);
        TypedGenerationRuleR342 rule = induct(first, second, B);
        assertEquals(rule.ruleId, TypedGenerationRuleR342.decode(rule.encodeCanonical()).ruleId);
        assertEquals(rule.ruleId, TypedGenerationRuleR342.induct(second, B, first, A,
                INPUT, 1L, 100L, 200L, "ENGINEERING_ABI").ruleId);
        String later = StatsR27.sha256("held separately");
        List<PolicySpecR27> children = rule.instantiate(later, 201, 300, 3);
        assertEquals(2, children.size());
        Set<String> shapes = new HashSet<>(Arrays.asList(FormulaIdentityR341.structure(first),
                FormulaIdentityR341.structure(second)));
        for (PolicySpecR27 child : children) {
            assertTrue(BirthGateR27.candidateContract(child).ok);
            assertTrue(shapes.add(FormulaIdentityR341.structure(child)));
        }
        assertThrows(IllegalArgumentException.class, () -> rule.instantiate(INPUT, 201, 300, 3));
        assertThrows(IllegalArgumentException.class, () -> rule.instantiate(later, 200, 300, 3));
        assertThrows(IllegalArgumentException.class, () -> rule.instantiate(later, 301, 300, 3));
    }

    @Test public void missingProofWrongPositionAndUnchangedStructureAreRefused() {
        PolicySpecR27 first = program(FIRST, 1);
        assertThrows(IllegalArgumentException.class, () -> induct(first, program(SECOND, 1), A));
        assertThrows(IllegalArgumentException.class, () -> induct(first, program(SECOND, 1), ""));
        assertThrows(IllegalArgumentException.class, () -> induct(first, program(SECOND, 2), B));
        assertThrows(IllegalArgumentException.class, () -> induct(first, program(FIRST.replace("1 8","1 32"), 1), B));
        assertThrows(IllegalArgumentException.class, () -> induct(first, first, B));
    }

    @Test public void missingTeacherAndStaticDefinitionGiveNoTrainedArtifactOrEffect() {
        assertEquals("F23_ORIGINAL_TEACHER_NOT_BOUND", FamilyRegistryR26.originalTeacherDependencyR344(Collections.emptyMap()));
        java.util.Map<String,Object> stages = ReportObjectIndexR30.capabilityStagesR344("F01",
                Collections.singletonMap("callable", Boolean.TRUE));
        assertEquals(Boolean.TRUE, stages.get("callable"));
        for (String stage : Arrays.asList("trained","artifact","consumed","effectiveness")) {
            assertTrue(stages.containsKey(stage));
            assertNull(stages.get(stage));
        }
    }
}
