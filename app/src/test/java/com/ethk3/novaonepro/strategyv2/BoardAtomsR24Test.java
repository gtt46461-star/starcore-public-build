package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public final class BoardAtomsR24Test {
    @Test public void jointFramesUseTenSitesOnceAndNeverPublishAHoldout(){
        var d=CausalRowsR24Test.dataset(1600,213,545,1600).withDraws(ReplayDatasetR27.synthetic(1600,914,null).draws);
        var sp=SplitR27.of(d,null);
        var a=new BoardAtomsR24(d,sp);
        a.advance(395);assertNotNull(a.inputs[394]);assertNull(a.gains[394]);
        assertThrows(IllegalStateException.class,()->a.score(a.eligible[0]));
        for(int i=395;i<sp.selectTo;i+=73)a.advance(Math.min(sp.selectTo,i+73));
        assertTrue(a.settled>500);assertEquals(a.submitted,a.settled);assertTrue(a.due.isEmpty());
        assertThrows(IllegalArgumentException.class,()->a.advance(sp.selectTo+1));
        int usable=0,withSignal=0;
        for(int j:a.eligible){
            var score=a.score(j);assertEquals(0,score.nHoldout);
            assertEquals(a.settled,score.nSelect+score.missing);
            assertEquals(score.nLateSelect,score.contribution().comparisons);
            assertTrue(score.nLateSelect<=sp.selectSize());
            if(score.missing==0)usable++;
            if(Math.abs(a.state[j].zy)>1.e-10)withSignal++;
        }
        assertTrue("all missing",usable>0);assertTrue("no shared components",withSignal>0);
        System.out.println("BOARD_ATOMS pairedIssues="+a.settled+" usable="+usable+" varyingCompetitorTerms="+withSignal);
        // A different target or any later draws cannot change that forecast.
        var rows=d.draws.clone();
        for(int t=394;t<rows.length;t++){
            rows[t]=d.draws[t].clone();
            int x=rows[t][2];rows[t][2]=rows[t][7];rows[t][7]=x;
        }
        var b=new BoardAtomsR24(d.withDraws(rows),sp);b.advance(396);
        assertArrayEquals(a.inputs[394],b.inputs[394]);assertArrayEquals(a.gains[393],b.gains[393],0.);
        assertFalse(Arrays.equals(a.inputs[395],b.inputs[395]));
    }
    @Test public void aSharedShiftSurvivesCenteringWithoutSpuriousSpatialDiscrimination(){
        var fit=new BoardAtomsR24.Fit();
        double[] x=new double[30];
        assertEquals(0.,fit.innovation(.9),0.);
        fit.settleMean(.1,0.,0.);
        double prior=fit.innovation(.8);
        fit.predict(x,0,prior);assertEquals(0.,x[20],0.);
        fit.settleMean(.8,prior,.2);fit.predict(x,0,fit.innovation(.9));
        assertTrue(x[20]>0.);
        for(int i=1;i<10;i++)assertEquals(x[20],x[i+20],0.);
    }
    @Test public void competitionIsSymmetricConditionalAndExcludesSelf(){
        int[] k={7,7,56,112,224,448,896,19,25,67};
        double[] c=BoardAtomsR24.pressure(k);
        for(int i=0;i<10;i++)for(int j=0;j<10;j++){
            assertEquals(c[10*i+j],c[10*j+i],0.);
            if(i==j)assertEquals(0.,c[i*10+i],0.);
        }
        assertEquals(1.,c[1],1e-12);assertTrue(c[2]<0.);
        int[] other=k.clone();other[9]=7;
        assertTrue(BoardAtomsR24.pressure(other)[9]>c[9]);
    }
}
