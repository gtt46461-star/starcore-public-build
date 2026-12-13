package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.*;

public class FormulaWindowR24Test {
    @Test public void rejectsFundMixingFakeAmountsAndPendingRows(){
        FormulaWindowR24 real=new FormulaWindowR24(REAL,"p");
        assertTrue(Double.isNaN(real.rate()));
        real.settle("01",true,6.9,"a");
        real.settle("02",true,6.899,"bad");
        real.settle("03",false,Double.NaN,"bad");
        real.settle("04",false,null,"missing");real.waitFor("05");
        real.settle("06",false,-3.0,"b");real.settle("07",false,-3.0,"c");
        assertEquals(3,real.invalid);assertEquals(1,real.pending);
        assertEquals(3,real.acts);assertEquals(1,real.hits);
        assertEquals(90,real.cents);assertEquals(600,real.maxDrawdown);assertEquals(2,real.maxLosing);
        assertEquals(3,real.series.size());assertTrue(real.bound(false)<real.rate()&&real.bound(true)>real.rate());
        assertThrows(IllegalArgumentException.class,()->real.waitFor("07"));
        FormulaWindowR24 observer=new FormulaWindowR24(OBSERVE,"p");
        observer.settle("01",true,6.9,"wrong");observer.abstain("02");
        assertEquals(1,observer.invalid);assertEquals(1,observer.pass);assertTrue(Double.isNaN(observer.rate()));
        observer.settle("03",true,null,"shadow");assertEquals(690,observer.cents);
    }
    @Test public void gapsAbstentionsAndOrderCannotInflateHitRate(){
        FormulaWindowR24 dev=new FormulaWindowR24(SELECT,"p");
        assertThrows(IllegalArgumentException.class,()->dev.history("d",12,11,1,3,2));
        assertThrows(IllegalArgumentException.class,()->dev.history("d",12,10,11,1,0));
        assertThrows(IllegalArgumentException.class,()->dev.abstain("d"));
        dev.history("d",50,10,3,4,4);
        assertEquals(36,dev.pass);assertEquals(-30,dev.cents);assertEquals(.3,dev.rate(),0);
        assertThrows(IllegalArgumentException.class,()->dev.history("d",50,10,3,4,4));
        assertTrue(FormulaWindowR24.event(10,1,10,2,1));
        assertFalse(FormulaWindowR24.event(10,1,10,2,0));
        assertFalse(FormulaWindowR24.event(10,1,10,10,1));
        assertFalse(FormulaWindowR24.event(11,1,10,2,0));
        assertFalse(FormulaWindowR24.event(10,1,2,3,2));
    }
}
