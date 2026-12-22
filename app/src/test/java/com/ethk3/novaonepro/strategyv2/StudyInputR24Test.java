package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class StudyInputR24Test {
    @Test public void sameDrawAndClaimCursorDoNotAliasStudies(){
        StudyInputR24 input=new StudyInputR24("data",7L,1,"[42]");
        assertEquals(input.plan("[]"),new StudyInputR24("data",7L,1,"[42]").plan("[]"));
        assertEquals(7,new HashSet<>(Arrays.asList(
                input.plan(null),input.plan("[]"),input.plan("null"),
                new StudyInputR24("data",7L,1,"[43]").plan("[]"),
                new StudyInputR24("data",7L,2,"[42]").plan("[]"),
                new StudyInputR24("data",8L,1,"[42]").plan("[]"),
                new StudyInputR24("new",7L,1,"[42]").plan("[]"))).size());
        String a=input.checkpoint("retrain","proof",256);
        String b=input.checkpoint("mask","proof",256);
        assertEquals(5,new HashSet<>(Arrays.asList(a,b,input.checkpoint("retrain","proof",512),
                input.checkpoint("retrain","updated",256),input.checkpoint("retrain",null,256))).size());
        assertEquals(input.slice(a,Collections.singletonList(b)),input.slice(a,Arrays.asList(b)));
        assertNotEquals(input.slice(a,Arrays.asList(b)),input.slice(a,Collections.emptyList()));
        assertNotEquals(input.offers(Arrays.asList(a,b)),input.offers(Arrays.asList(b,a)));
        assertEquals(StudyInputR24.attempt(a,"attempt1"),StudyInputR24.attempt(a,"attempt1"));
        assertNotEquals(StudyInputR24.attempt(a,"attempt1"),StudyInputR24.attempt(a,"attempt2"));
    }
}
