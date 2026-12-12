package com.ethk3.novaonepro;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ScoreSeparationR24.*;

public final class ScoreSeparationR24Test {
    @Test public void allTiedIsNotAChoiceOfUpperOrLowerTails(){
        double[] scores=new double[120];Arrays.fill(scores,.4);
        assertFalse(new Cut(scores).present());
        for(int successes:new int[]{33,36}){
            double[] y=new double[120];Arrays.fill(y,0,successes,1);
            Rank r=new Rank(scores,y);
            assertEquals("CONSTANT_SCORE",r.state());assertEquals(.5,r.auc,0);
            assertEquals(successes*(120-successes),r.ties);assertEquals(0,r.concordant+r.discordant);
        }
    }
    @Test public void distinguishMissingClassInvertedAndPartlyTied(){
        double[] x={-1,0,0,1},y={0,0,1,1};
        Rank r=new Rank(x,y);
        assertEquals(4,r.pairs);assertEquals(1,r.ties);assertEquals(.875,r.auc,0);
        assertEquals("POSITIVE_ORDERING_ONLY",r.state());
        Rank reversed=new Rank(x,new double[]{1,1,0,0});
        assertEquals(.125,reversed.auc,0);assertEquals("INVERSE_ORDERING",reversed.state());
        Rank missing=new Rank(x,new double[4]);assertNull(missing.auc);assertEquals("ONE_CLASS",missing.state());
        assertThrows(IllegalArgumentException.class,()->new Rank(x,new double[]{1,0,0,-1}));
        assertThrows(IllegalArgumentException.class,()->new Rank(new double[]{1,0,0,Double.NaN},y));
        double[] earlier=new double[120];for(int i=0;i<120;i++)earlier[i]=i/4;
        Cut split=new Cut(earlier);
        assertTrue(split.present());assertEquals(7,split.value,0);assertEquals(28,split.below);assertEquals(4,split.equal);
        assertEquals(88,split.above);
    }
}
