package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.FlowLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class FlowLedgerR24Test {
    private static FramePair opportunity(boolean now,boolean shift){
        FramePair pair=new FramePair();
        var f=pair.ticket;
        f.reference=7;f.exchange=11;
        f.decision[SOURCE]=now?7:0;f.decision[RANK]=now?11:0;
        f.decision[TIME]=shift?7:0;f.decision[BOTH]=shift?11:0;
        Arrays.fill(f.mass,.34);
        return pair;
    }
    private static final class FramePair {
        final FlowLedgerR24.Frame ticket=new FlowLedgerR24.Frame();
        final double[] x=new double[K*W];
        int select(FlowLedgerR24 model){return model.select(ticket,x,true,true);}
    }
    @Test public void rankAndTimingMustSeparatelyEarnTheCombination(){
        var model=new FlowLedgerR24(true,true);
        var active=opportunity(true,true);var add=opportunity(false,true);
        for(int i=0;i<90;i++){
            int pick=active.select(model);
            if(i<3)assertEquals(SOURCE,pick);
            if(i>40)assertEquals(RANK,pick);
            model.post(active.ticket,3);
        }
        assertArrayEquals(new int[]{90,0,0,0,0},model.samples);
        assertArrayEquals(new int[]{8910,0,0,0,0},model.netTenths);
        assertEquals(0,model.samples[1]);
        assertEquals(SOURCE,add.select(model));
        for(int i=0;i<448;i++){
            int pick=add.select(model);
            assertNotEquals(RANK,pick);
            if(i>390)assertEquals(BOTH,pick);
            model.post(add.ticket,i%4==0?3:0);
        }
        assertEquals(90,model.samples[0]);
        assertEquals(90*99,model.netTenths[0]);
        assertEquals(448,model.samples[1]);
        assertEquals(336*69-112*30,model.netTenths[1]);
        // Identical trials do not earn duplicate settlement.
        assertEquals(448,model.samples[3]);assertEquals(112*99,model.netTenths[4]);
    }
    @Test public void aContextSpecificGainCanBeLearnedWhenTotalGainIsZero(){
        var active=opportunity(true,true);
        var conditional=new FlowLedgerR24(true,true);
        var intercept=new FlowLedgerR24(true,false);
        var plain=opportunity(true,true);
        for(int i=0;i<384;i++){
            boolean gain=(i&1)==0;
            for(int w=0;w<W;w++){
                active.x[w*K+2]=gain?-1.:1.;
                active.x[w*K+3]=-active.x[w*K+2];
            }
            int pick=active.select(conditional);
            assertEquals(SOURCE,plain.select(intercept));
            if(i>88)assertEquals(gain?RANK:SOURCE,pick);
            int y=gain?3:2;
            conditional.post(active.ticket,y);intercept.post(plain.ticket,y);
        }
        assertEquals(0,conditional.netTenths[0]);assertEquals(0,intercept.netTenths[0]);
        assertTrue(conditional.changes>128&&intercept.changes==0);
    }
    @Test public void adverseEvidenceStopsTheShiftAndLateTicketsCannotReenterTheLocalFit(){
        var model=new FlowLedgerR24(true,true);
        var active=opportunity(true,true);
        for(int i=0;i<64;i++){active.select(model);model.post(active.ticket,3);}
        var late=opportunity(true,true);assertEquals(RANK,late.select(model));
        for(int i=0;i<180;i++){active.select(model);model.post(active.ticket,2);}
        assertTrue(model.retired>0);
        assertEquals(SOURCE,active.select(model));
        model.post(late.ticket,3);assertTrue(model.stale>0);
        assertEquals(SOURCE,active.select(model));
        assertEquals(-115*99,model.netTenths[0]);
        model.clear();assertEquals(SOURCE,active.select(model));
        assertThrows(IllegalArgumentException.class,()->model.post(late.ticket,10));
    }
    @Test public void causalTransportCanDisplaceTheIssuedTripleWithoutFutureLabels(){
        int n=680;
        var reference=CausalRowsR24Test.dataset(n,-1,-1,n+1);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        var r=new Random(918);
        int[] previous={1,2,3,4,5,6,7,8,9,10};
        double[] raw=new double[10*n];
        for(int i=0;i<n;i++){
            // Conditional signal planted between positions. The digit
            // at the third position is carried to the first. Other
            // slots and the absolute digit vary independently.
            int[] current=previous.clone();
            current[0]=previous[2];current[2]=previous[0];
            for(int j=9;j>=2;j--){int k=1+r.nextInt(j),z=current[j];current[j]=current[k];current[k]=z;}
            previous=current;
            long clock=reference.openTimeR31[i];
            rows.add(new ReplayDatasetR27.Row(reference.issues[i],reference.ordinals[i],current,clock,
                    clock+5000,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            for(int j=0;j<3;j++)raw[10*i+j]=1.;
        }
        var d=ReplayDatasetR27.of(rows);
        var original=new PolicySpecR27(leaf("trans1"),1,PolicySpecR27.Rule.MARGIN,
                0,.30,1,false,0,0,null);
        for(String law:FlowPolicyR24Test.LAWS){
            var node=FlowPolicyR24.wrap(original,1.,law);
            var audit=new FlowPolicyR24.Audit();
            double[] out=new double[10*n];int w=0,b=0;
            try(var input=ScopedScoresR31.legacy(raw)){
                FlowPolicyR24.fill(node,d,1,input,d.draws,n,out,FlowPolicyR24.Cut.FULL,audit);
            }
            for(int i=n-320;i<n;i++){
                int[] order=new int[10];double[] p=Arrays.copyOfRange(out,10*i,10*i+10);
                ReplayEvaluatorR27.top3(p,order);
                int y=d.draws[i][0]-1;
                if(y<3)b++;
                if(y==order[0]||y==order[1]||y==order[2])w++;
            }
            assertTrue(law+" "+w+" "+b,w>280&&b<140&&audit.changes>205&&audit.saved>190);
            assertEquals(0,audit.held);assertEquals(0,audit.activated);
            assertEquals(n,audit.issued);assertEquals(n-1,audit.learned);
            assertTrue(audit.samples[0]>200);
        }
    }
}
