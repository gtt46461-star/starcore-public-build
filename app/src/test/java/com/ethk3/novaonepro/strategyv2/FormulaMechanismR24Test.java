package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class FormulaMechanismR24Test {
    static PolicySpecR27 policy(Node n){
        return SymbolicInductionR24.executable(n,1,1,0,"distinct role");
    }
    static FormulaMechanismR24 kind(Node n){return new FormulaMechanismR24(policy(n));}
    @Test public void descriptorsEvenInComplexTreesCannotClaimNewRelation(){
        Node x=leaf("oddeven",2,16),y=leaf("freq",4,32),z=leaf("bigsmall",2,8);
        Node w=op("mul",op("neg",x),op("max",z,y));
        for(Node d:new Node[]{x,y,z,w,leaf("gap",3),op("mul",leaf("cross",5,1),leaf("cross",7,2)),
                op("if",w,constant(.32),leaf("cross",3,2),op("sub",w,y))}){
            FormulaMechanismR24 f=kind(d);
            assertFalse(f.substantive);assertEquals("",f.idea);assertEquals("",f.strategy);
            assertFalse(FormulaMechanismR24.applicationInput(policy(d)));
        }
    }
    @Test public void reversingCoefficientsChangingSourcesAndLagsDoesNotMintFamilies(){
        Node a=leaf("trans1"),b=leaf("cross",1,1);
        Node original=op("mul",a,b),swapped=op("mul",b,a);
        Node tuning=op("mul",leaf("cross",8,2),op("mul",constant(.71),leaf("trans2")));
        assertNotEquals(policy(original).policyHash(),policy(swapped).policyHash());
        assertEquals(FormulaIdentityR341.programR24(policy(original)),FormulaIdentityR341.programR24(policy(swapped)));
        assertNotEquals(FormulaIdentityR341.programR24(policy(original)),FormulaIdentityR341.programR24(policy(tuning)));
        assertTrue(kind(original).substantive);
        assertTrue(FormulaMechanismR24.applicationInput(policy(original)));
        assertTrue(FormulaMechanismR24.applicationInput(policy(leaf("model_surface",2))));
        assertTrue(FormulaMechanismR24.applicationInput(policy(leaf("set_intersection",8,32))));
        assertTrue(FormulaMechanismR24.applicationInput(policy(leaf("family",12))));
        for(Node n:new Node[]{swapped,tuning,op("neg",tuning),op("rank",tuning)}){
            assertEquals(kind(original).idea,kind(n).idea);assertEquals(kind(original).strategy,kind(n).strategy);
        }
        Node conditional=op("if",a,constant(0),b,leaf("perm_route",7));
        assertNotEquals(kind(original).idea,kind(conditional).idea);
        assertNotEquals(kind(leaf("slot_match",1)).idea,kind(leaf("path_lift",1)).idea);
        assertEquals(kind(a).idea,kind(leaf("crosscond",9)).idea);
        assertNotEquals(kind(a).strategy,kind(leaf("crosscond",9)).strategy);
    }
}
