package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardSequenceR24.*;

public class BoardSequenceR24Test {
    private static Ticket issued(int index,int offset){
        var q=new Ticket();q.issued=index;q.retention=1.;
        for(int i=0;i<K;i++){
            q.row[i]=q.column[i]=i;
            q.context[i]=(i+offset)%K;
            q.masks[i]=7;
        }
        return q;
    }
    private static int[] shift(int offset){
        int[] y=new int[K];for(int i=0;i<K;i++)y[i]=1+(i+offset)%K;
        return y;
    }
    private static double[] flat(){
        double[] a=new double[CELL];Arrays.fill(a,.1);return a;
    }
    private static void balanced(double[] p){
        for(int r=0;r<K;r++){
            double row=0.,col=0.;
            for(int c=0;c<K;c++){
                assertTrue(p[r*K+c]>0&&p[r*K+c]<1);
                row+=p[r*K+c];col+=p[c*K+r];
            }
            assertEquals(1.,row,1e-6);assertEquals(1.,col,1e-6);
        }
    }
    @Test public void anInputEdgeChangesTheEntireNextAssignmentDespiteFlatMargins(){
        var transfer=new BoardSequenceR24(LINK);
        var untrained=flat();transfer.score(issued(0,2),untrained);assertArrayEquals(flat(),untrained,1e-14);
        for(int t=0;t<500;t++){
            var q=issued(t,t%K);transfer.learn(q,shift((t+3)%K));
        }
        for(int j=0;j<CELL;j++)assertEquals(50.,transfer.transfer.base[j],0.);
        for(int offset=0;offset<K;offset++){
            var p=flat();transfer.score(issued(500,offset),p);balanced(p);
            for(int i=0;i<K;i++){
                int y=(i+offset+3)%K;
                assertTrue(p[i*K+y]>.3);
                assertEquals(50.,transfer.transfer.joint[offset*CELL+i*K+y],0.);
            }
        }
    }
    @Test public void theSecondHopDistinguishesHistoriesSharingTheirFirstEdge(){
        var lookup=new BoardSequenceR24(PATH);
        // Same first edge 0 -> 1. Swap only 1's and 2's destinations.
        var a=issued(0,1);var b=issued(1,1);
        b.context[1]=3;b.context[2]=2;
        for(int t=0;t<100;t++){lookup.learn(a,shift(4));lookup.learn(b,shift(6));}
        assertEquals(200.,lookup.fragment.n1[1],0.);
        assertEquals(100.,lookup.fragment.n2[12],0.);assertEquals(100.,lookup.fragment.n2[13],0.);
        var one=flat();var two=flat();
        lookup.score(a,one);lookup.score(b,two);
        assertTrue(one[4]>one[6]);assertTrue(two[6]>two[4]);
        for(double x:one)assertTrue(x>=0.&&x<=1.&&Double.isFinite(x));
    }
    static Ticket switching(Regime r,int issue){
        var q=issued(issue,1);
        q.hidden=new double[Regime.PAYLOAD];
        for(int i=0;i<3;i++)for(int j=0;j<K;j++)for(int k=0;k<K;k++)
            q.hidden[CELL*i+j*K+k]=(j+i)%K==k?.82:.02;
        r.blend(q.hidden,new double[CELL]);
        return q;
    }
    @Test public void aLateOutcomeTrainsTheOriginalTransitionButNeverRewindsState(){
        var r=new Regime();
        var late=switching(r,2);var latest=switching(r,3);
        var saved=late.hidden.clone();
        assertEquals(0,r.trained);
        r.reveal(latest,shift(2));
        assertEquals(3,r.last);assertTrue(r.state[2]>.9);
        assertArrayEquals(saved,late.hidden,0.);
        double[] at3=r.state.clone(),counts=r.transition.clone();
        r.reveal(late,shift(0));
        assertEquals(2,r.trained);assertEquals(3,r.last);
        assertArrayEquals(at3,r.state,0.);
        // The posterior sum is over the three possible arrival
        // states. Each has total incoming prior mass 1/3.
        double likelihood=(.82+.02+.02)/3.;
        assertEquals(saved[Regime.EDGE]*.82/likelihood,r.transition[0]-counts[0],1e-12);
        assertEquals(2.,Arrays.stream(r.transition).sum(),1e-12);
        for(int i=4;i<100;i++)r.reveal(switching(r,i),shift(1));
        assertTrue(r.state[1]>.95);
    }
    @Test public void diagnosticsGiveCalibrationCountsWithoutTurningThemIntoAdmission(){
        var f=new LinkedHashMap<String,Object>();f.put("viewId","R13");f.put(ResearchDenominatorR24.UNIT,"校准");
        f.put("supportedActCount",145);f.put(ActionScopeR24.KEY,List.of("x","",0));
        f.put(ActLedgerR24.KEY,Map.of(BoardMatrixR24.TAPE,"1120a97a"));
        var text=ResearchDenominatorR24.display(f,218);
        assertTrue(text,text.contains("尚缺 55 条"));assertTrue(text,text.contains("共选过 5 个位置"));
        assertTrue(text,text.contains("相邻换位 4 次"));assertFalse(f.containsKey("usableResearchProduct"));
        f.put("supportedActCount",202);assertTrue(ResearchDenominatorR24.display(f,218).contains("已满足样本量"));
        f.put("reason","CALIBRATION_SUPPORT_CONFLICT");
        assertTrue(ResearchDenominatorR24.display(f,218).contains("校准记录不一致"));
    }
}
