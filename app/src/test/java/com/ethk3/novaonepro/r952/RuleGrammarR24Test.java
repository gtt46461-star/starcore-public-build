package com.ethk3.novaonepro.r952;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.*;
public class RuleGrammarR24Test {
    @Test public void declaredProgramsHaveIndependentTwoInputSemantics(){
        Set<String> descriptors=new TreeSet<>(),checks=new TreeSet<>();
        for(int i=0;i<DESIGNS.length;i++){
            Design d=DESIGNS[i];
            RuleProgramR24 program=expand(d,0);
            if(i<4)assertEquals(RuleStreamR24.RECIPES[i],program.program);
            assertTrue(descriptors.add(d.mechanism));
            String proof=witness(program);
            assertTrue(d.family,checks.add(proof));
            System.out.println("R24_MECHANISM_OPERATOR "+(i+1)+" "+d.family+" "+d.mechanism+" "+proof);
        }
        assertTrue(descriptors.size()>=16);
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24("L R L L IF_GT"));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24("L R IF_GT"));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24("SIGMOID R L ADD"));
        assertThrows(IllegalArgumentException.class,()->witness(new RuleProgramR24("L R SUBTRACT R ADD")));
        assertEquals(1.0,expand(DESIGNS[13],0).evaluate(scalar(2,true),scalar(.5,true)).x[0],0);
        assertEquals(2.5,expand(DESIGNS[13],0).evaluate(scalar(.5,true),scalar(2,true)).x[0],0);
        assertFalse(expand(DESIGNS[7],0).evaluate(scalar(1,true),scalar(0,true)).present[0]);
        assertFalse(expand(DESIGNS[13],0).evaluate(scalar(2,false),scalar(1,true)).present[0]);
    }
    @Test public void roundoffAndMasksDoNotCreateAnIndependentCoordinate(){
        for(String source:new String[]{"L R SAFE_DIVIDE R MULTIPLY","L SIGMOID R ADD R SUBTRACT","L R ADD R SUBTRACT"}){
            IllegalArgumentException e=assertThrows(IllegalArgumentException.class,()->witness(new RuleProgramR24(source)));
            assertEquals("GRAMMAR_INACTIVE_INPUT",e.getMessage());
        }
    }
    @Test public void singleInterventionPassesFortyDistinctProgramsWithoutNewNumbers(){
        Set<String> syntax=new HashSet<>(),math=new HashSet<>();
        for(int i=0;i<160;i++){
            try {
                RuleProgramR24 x=expand(DESIGNS[0],i);
                String proof=witness(x);
                assertEquals(proof,witness(new RuleProgramR24(x.program)));
                syntax.add(x.id);math.add(proof);
            } catch(IllegalArgumentException collapsed){
                assertTrue(collapsed.getMessage(),List.of("GRAMMAR_INACTIVE_INPUT","RULE_IDENTICAL_BRANCH").contains(collapsed.getMessage()));
            }
        }
        assertTrue(syntax.size()>=41&&math.size()>=41);
        System.out.println("R24_OPERATOR_EXPERIMENT descriptors=1 tried=160 programs="+syntax.size()+" witnesses="+math.size());
    }
}
