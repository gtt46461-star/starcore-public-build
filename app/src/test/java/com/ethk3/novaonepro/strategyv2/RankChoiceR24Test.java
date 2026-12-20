package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24Test.*;

public final class RankChoiceR24Test {
    @Test public void allRecordedStreamsEqualIndependentlyRefittedArms(){
        int n=2801;
        for(String k:new String[]{JOINT,AREA}){
            var d=data(n,1601,994,96,-1,false);
            var a=new Audit();a.tape=new RankTapeR24(n);
            double[] full=run(k,d,n,Cut.FULL,a);
            assertArrayEquals(full,run(k,d,n,Cut.FULL,null),0.);
            assertTrue(a.routing.learned>1450);assertTrue(a.routing.disagreements>5);
            assertTrue(a.routing.cleared>=2);
            for(Cut mode:RankTapeR24.MODES){
                var captured=a.tape.stream(mode);
                assertArrayEquals(k+"/"+mode,run(k,d,n,mode,null),captured,0.);
            }
        }
    }
    private static double[] candidate(int replace){
        double[] x=new double[10];Arrays.fill(x,.07);x[0]=.20;x[1]=.17;x[replace]=.14;return x;
    }
    @Test public void commonHitsAndFailuresNeverTrainSwapAndHoldsStillInformCalibration(){
        var chooser=new RankChoiceR24(true,true);
        var a=candidate(2);var b=candidate(4);
        double[] selected;
        for(int t=0;t<240;t++){
            var f=new RankChoiceR24.Decision();selected=b.clone();
            chooser.choose(f,t,a,true,selected,true,false,false);
            assertFalse(f.switched);assertEquals(7,f.chosen);
            assertEquals(.51,f.before,1.e-12);assertTrue(f.after<=f.before);
            chooser.release(f,t+1,t%5==0?0:8);
        }
        assertEquals(0,chooser.exclusive);assertEquals(0,chooser.switched);
        assertEquals(240,chooser.learned);assertTrue(chooser.softened>230);
        for(int t=240;t<350;t++){
            var f=new RankChoiceR24.Decision();
            chooser.choose(f,t,a,true,b.clone(),true,false,false);
            chooser.release(f,t+1,4);
        }
        assertEquals(110,chooser.exclusive);assertTrue(chooser.gained>100);
        assertEquals(0,chooser.lost);assertEquals(110,chooser.wouldGain);
        chooser.reset();
        var f=new RankChoiceR24.Decision();
        chooser.choose(f,351,a,true,b.clone(),true,false,false);
        assertFalse(f.switched);
        assertThrows(IllegalStateException.class,()->chooser.release(f,351,0));
    }
    @Test public void aDeepRuleSeparatesTwoRegimesWithTheSameMarginalAndReopensFromScratch(){
        var tree=new RankChoiceR24.Tree(false);
        int a=0b110001,b=0b110000;
        for(int n=0;n<200;n++){
            tree.release(a,.50,true);tree.release(b,.50,false);
        }
        assertEquals(.50,tree.estimate(1),0.);
        assertTrue(tree.predict(a,.50)>.99);assertTrue(tree.predict(b,.50)<.01);
        tree.reset();assertEquals(.50,tree.predict(a,.50),0.);
        assertEquals(.50,tree.predict(b,.50),0.);
        assertThrows(IllegalArgumentException.class,()->tree.release(-1,.50,false));
        assertThrows(IllegalArgumentException.class,()->tree.predict(64,.50));
    }

    @Test public void completedCalibrationNeverRaisesAConfidenceOrUpdatesAnOlderPrediction(){
        var tree=new RankChoiceR24.Tree(true);var opposite=new RankChoiceR24.Tree(true);
        Random r=new Random(1311);
        for(int t=0;t<10000;t++){
            double initial=.3+.699*r.nextDouble();int path=r.nextInt(64);
            double old=tree.predict(path,initial),other=opposite.predict(path,initial);
            assertTrue(old>=.3&&old<=initial&&other>=.3&&other<=initial);
            boolean hit=r.nextDouble()<.30;
            if(t<8110)assertEquals(old,other,0.);
            tree.release(path,initial,hit);
            opposite.release(path,initial,t<8109?hit:true);
        }
        assertTrue(tree.predict(26,.9)<opposite.predict(26,.9));
    }
}
