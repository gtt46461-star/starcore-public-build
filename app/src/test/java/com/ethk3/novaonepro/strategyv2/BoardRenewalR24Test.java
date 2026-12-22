package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardActionStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTimingR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardRenewalR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.TRANSPORT;

/** Planted relationships exercise the online selector, never a performance claim. */
public final class BoardRenewalR24Test {
    private static int[][] outcomes(BoardFieldR24.Tape board,int reverse){
        int state=0;
        int[][] y=new int[board.position.length][10];
        for(int t=0;t<y.length;t++){
            int site=t%10;
            state^=t%4;
            board.position[t]=(byte)(1+site);
            for(int j=0;j<10;j++){
                int mask=(7<<j)|(7>>>(10-j));
                board.rows.matrix[t*10+j]=(char)((mask&1023)|((state^(j&3))<<10));
                y[t][j]=1+(j+5)%10;
            }
            boolean hit=(t%4==0||t%4==3)^(t>=reverse);
            if(hit){
                y[t][site]=site+1;int other=(site+5)%10;y[t][other]=other+1;
            }
        }
        return y;
    }
    @Test public void hypothesisComesFromFirstSliceAndAReversalCannotRenameIt(){
        for(boolean reverse:new boolean[]{false,true}){
            var discovery=new Discovery(160);
            var tape=new BoardFieldR24.Tape(320);var y=outcomes(tape,reverse?160:320);
            for(int t=1;t<320;t++)discovery.add(tape,t,y[t]);
            var best=discovery.choose();
            if(reverse){assertNull(best);assertNull(discovery.winner);}
            else{
                assertNotNull(best);assertEquals(0,best.a);assertEquals(1,best.b);
                assertEquals(KIND,best.law);
                assertEquals(319.,Arrays.stream(best.n).sum(),0.);
                int i=tape.at(105)-1;
                int original=context(tape.rows,105,i,0,1,true);
                assertEquals(1,original&3);
                assertEquals(-1,context(tape.rows,105,i,0,1,false));
                // Change only other rows. Position i, its mask and its
                // two context axes stay identical.
                int priorMask=tape.rows.members(105,i);
                int opposite=1050+(i+5)%10;
                char old=tape.rows.matrix[opposite];
                tape.rows.matrix[opposite]=(char)priorMask;
                // This single replacement gives 3 local changes and
                // 15 graph changes, exactly the board mean. No excess.
                assertEquals(original,context(tape.rows,105,i,0,1,true));
                tape.rows.matrix[opposite]=old;
                // A common relabelling of the nine peers preserves every
                // peer-peer overlap. Only edges incident on i can change.
                for(int j=0;j<10;j++)if(j!=i){
                    int value=tape.rows.matrix[1050+j],mask=value&1023;
                    tape.rows.matrix[1050+j]=(char)((value&~1023)|(((mask<<5)|(mask>>>5))&1023));
                }
                assertEquals(priorMask,tape.rows.members(105,i));
                int altered=context(tape.rows,105,i,0,1,true);
                assertEquals(original&15,altered&15);
                assertNotEquals(original,altered);
            }
        }
    }
    @Test public void errorOnTheOriginalChoiceChangesOnlyLaterDecisions(){
        int cut=480,n=1000;
        var board=new BoardFieldR24.Tape(n);int[][] y=outcomes(board,cut);
        var d=ReplayDatasetR27.synthetic(n,7783,null).withDraws(y);
        var gate=new BoardTimingR24(rule(KIND,0,1).joint,d,d.draws,board);
        int activated=0,rejected=0,shifted=0;double before=0.,after=0.;
        for(int t=0;t<n;t++){
            gate.advance(t);
            assertEquals(t,gate.learned);
            double value=gate.utility(t,.30);
            boolean high=t%4==0||t%4==3;
            if(t==cut)before=value;
            if(t==cut+160)after=value;
            boolean actual=gate.accept(value>=.35,t%4==2);
            if(t<50)assertFalse(actual);
            if(t>=240&&t<cut&&actual&&high)activated++;
            if(t>=cut+160&&high&&!actual)rejected++;
            if(t>=820&&!high&&actual)shifted++;
            assertEquals(1.,Arrays.stream(gate.ownership).sum(),1e-11);
            for(var f:gate.renewal.filters)assertEquals(1.,Arrays.stream(f.belief).sum(),1e-11);
        }
        String msg="CONTROLLED_RENEWAL early="+activated+" veto="+rejected+" shifted="+shifted+
                " same_role_before="+before+" same_role_later="+after;
        System.out.println(msg);
        assertTrue(msg,activated>90&&rejected>=160&&shifted>45&&before>.6&&after<.35);
        assertThrows(IllegalStateException.class,()->gate.accept(true,true));
    }
    @Test public void delayedLabelsWaitForReceiptAndDisconnectedHistoryResets(){
        var d=CausalRowsR24Test.dataset(220,175,95,220);
        var tape=new BoardFieldR24.Tape(d.size());outcomes(tape,d.size());
        var gate=new BoardTimingR24(rule(KIND,0,1).joint,d,d.draws,tape);
        for(int t=0;t<180;t++){
            gate.advance(t);gate.utility(t,.30);assertFalse(gate.accept(false,false));
            if(t==95||t==96)assertEquals(95,gate.learned);
            if(t==97)assertEquals(97,gate.learned);
            if(t==175){assertEquals(0,gate.learned);assertEquals(.30,gate.predicted,1e-12);}
        }
    }
    @Test public void solverRetainsTenPositionProgramAndDoesNotPeek(){
        int n=1320,cut=816;
        var d=BoardFieldR24Test.moving(n,527,4,6,7);
        var parent=BoardFieldR24Test.contract(TRANSPORT,1,2);
        var child=BoardTimingR24Test.child(parent,KIND);
        assertTrue(child.program.describe().contains(LABEL));
        assertTrue(BirthGateR27.candidateContract(child).ok);
        assertEquals(BoardRenewalR24.COST,child.program.setCost());
        assertEquals(child.fullJson(),PolicySpecR27.parse(child.fullJson()).fullJson());
        int[][] y=d.draws.clone();for(int j=cut;j<n;j++)y[j]=d.draws[(j+37)%n].clone();
        var e=d.withDraws(y);
        try(var f=new FeatureCacheR27(d);var g=new FeatureCacheR27(e)){
            var a=ReplayEvaluatorR27.run(parent,f,d.draws,1.,0,n);
            var b=ReplayEvaluatorR27.run(child,f,d.draws,1.,0,n);
            var c=ReplayEvaluatorR27.run(child,g,e.draws,1.,0,n);
            assertArrayEquals(a.k3,b.k3);assertArrayEquals(a.physical,b.physical);
            assertArrayEquals(a.pHit,b.pHit,0.);assertArrayEquals(a.hit,b.hit);assertArrayEquals(a.skipped,b.skipped);
            assertFalse(b.skipped[cut]);
            for(int i=0;i<=cut;i++){
                assertEquals(b.act[i],c.act[i]);assertEquals(b.physical[i],c.physical[i]);
                for(int j=0;j<3;j++)assertEquals(b.k3[3*i+j],c.k3[3*i+j]);
            }
        }
    }
    @Test public void signedDiscoveryReportCanBeRecomputedAndRejectsTampering(){
        var discovery=new Discovery(160);var tape=new BoardFieldR24.Tape(320);
        var y=outcomes(tape,320);
        for(int t=1;t<320;t++)discovery.add(tape,t,y[t]);
        var found=discovery.choose();assertNotNull(found);
        var m=new LinkedHashMap<String,Object>();
        String x=StatsR27.sha256("field"),parent=StatsR27.sha256("original"),child=StatsR27.sha256("child");
        m.put("abi",VERSION);m.put("dataset",x);m.put("generation",1);m.put("family","I13");
        m.put("scope","H_TRAIN");m.put("independent",false);m.put("formal",false);m.put("positions",1023);
        m.put("parent",parent);m.put("policy",child);m.put("tested",child);m.put("state","PROPOSED");
        m.put("samples",319);m.put("cuts",List.of(0,320,520,720));m.put("question",found.record());
        m.put("code",rule(KIND,found.a,found.b).code());
        m.put("renewal",Arrays.asList(160,discovery.winner[0].record(),discovery.winner[1].record()));
        m.put("blocks",List.of(sample(35,28).record(),sample(37,29).record()));
        var record=Map.<String,Object>of(KEY,m);
        StringBuilder body=new StringBuilder();
        BoardActionNoteR24.append(body,record,1,x);
        assertTrue(body.toString(),body.toString().contains(LABEL));
        assertTrue(body.toString().contains("3 个百分点"));
        discovery.winner[1].n[0]++;
        assertThrows(IllegalStateException.class,()->BoardActionNoteR24.append(new StringBuilder(),record,1,x));
        discovery.winner[1].n[0]--;
        m.put("blocks",List.of(sample(35,28).record(),sample(38,29).record()));
        assertThrows(IllegalStateException.class,()->BoardActionNoteR24.append(new StringBuilder(),record,1,x));
    }
    static Comparison sample(int wins,int base){
        var c=new Comparison();
        for(int i=0;i<200;i++)c.add(i<100,i>=100,(i<100?i<base:i<100+wins)?1:0);
        return c;
    }
    @Test public void rejectHigherVolatilityWeakFloorAndAFlatSecondSegment(){
        assertTrue(renew(sample(35,29),sample(37,28)));
        assertFalse(renew(sample(35,29),sample(38,28)));
        assertFalse(renew(sample(34,29),sample(35,28)));
        assertFalse(renew(sample(36,29),sample(35,35)));
    }
}
