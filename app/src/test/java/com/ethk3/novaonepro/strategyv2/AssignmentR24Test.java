package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24Test.run;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;

/** Synthetic causal and algebraic tests, ineligible for future or formal statistics. */
public final class AssignmentR24Test {
    private static int[][] moves(int n,int shift){
        Random r=new Random(2419);
        int[][] draws=new int[n][10];
        for(int j=0;j<10;j++)draws[0][j]=j+1;
        for(int i=1;i<n;i++){
            int x=r.nextInt(10);
            int delta=(i<shift?0:5)+(x<5?0:x<8?1:2);
            for(int j=0;j<10;j++)draws[i][j]=draws[i-1][(j+delta)%10];
        }
        return draws;
    }
    private static int mask(double[] x,int t){
        if(!Double.isFinite(x[t*K]))return 0;
        return top(Arrays.copyOfRange(x,t*K,t*K+K));
    }
    private static void equalPrefix(double[] expected,double[] obtained,int to){
        for(int i=0;i<K*to;i++)assertEquals("score["+i+"]",
                Double.doubleToLongBits(expected[i]),Double.doubleToLongBits(obtained[i]));
    }
    @Test public void suddenChangeCanMoveTheForecastWithEveryMarginalStillUniform(){
        int n=2370,shift=1613;
        var d=StateMatchR24Test.data(n,0,false,-1,-1).withDraws(moves(n,shift));
        var f=new SwitchTreeR24Test.Fixture(n,419);
        var audit=new Audit();
        var x=run(ASSIGN,d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        int scheduled=0,hits=0;
        for(int t=0;t<n;t++){
            if(t<10)assertEquals(0,mask(x,t));
            if(mask(x,t)==0)continue;
            double sum=0;
            for(int j=0;j<K;j++){double q=x[t*K+j];assertTrue(q>0.&&q<1.);sum+=q;}
            assertEquals(1.,sum,1.e-12);
            if(t>shift+100&&t<shift+300){
                scheduled++;
                if((mask(x,t)&(1<<(d.draws[t][0]-1)))!=0)hits++;
            }
        }
        assertTrue(scheduled>180);assertTrue(hits*10>=scheduled*9);
        assertTrue(audit.assignment.moved>0);
        assertEquals(audit.assignment.framed,audit.issued);
        assertEquals(audit.issued,Arrays.stream(audit.assignment.leading).sum());
        assertEquals(audit.issued,Arrays.stream(audit.assignment.map).sum());
        assertTrue(audit.learned<=n-1&&audit.assignment.scored<=audit.learned);
        assertTrue(audit.assignment.loss<audit.assignment.baseline);
        var stale=run(ASSIGN,d,f.a,f.b,d.draws,n,Cut.LONG_ONLY,null);
        int prior=0;
        for(int t=shift+101;t<shift+300;t++)if((mask(stale,t)&(1<<(d.draws[t][0]-1)))!=0)prior++;
        assertTrue("slow-only should lag a planted change",hits>prior);
        System.out.println("PROBE SYNTHETIC_ASSIGNMENT_SHIFT issued="+scheduled+" hits="+hits+
                " longOnlyHits="+prior+" changes="+audit.assignment.moved+" restarts="+audit.assignment.restarted);
    }
    @Test public void unavailableLabelsGapsAndLateReceiptsCannotEnterEarlierDecision(){
        int n=949;var d=ReceiptMatrixR24Test.mixed(n,451,-1,209);
        var f=new SwitchTreeR24Test.Fixture(n,493);
        Arrays.fill(f.b,1710,1800,Double.NaN);
        var audit=new Audit();var full=run(ASSIGN,d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        assertTrue(audit.late>0&&audit.expired>0&&audit.resets>0);
        for(int end:new int[]{121,248,451,650,n}){
            var labels=d.draws.clone();
            for(int i=0;i<n;i++)if(i>=end-1||!d.recordedDrawKnownByR341(i,d.causal.before(end-1)))labels[i]=null;
            var early=run(ASSIGN,d,f.a,f.b,labels,end,Cut.FULL,null);
            equalPrefix(full,early,end);
            for(int i=end*K;i<n*K;i++)assertTrue(Double.isNaN(early[i]));
        }
        var frozen=new Audit();
        var empty=run(ASSIGN,d,f.a,f.b,new int[n][],n,Cut.FROZEN,frozen);
        assertEquals(0,frozen.learned);assertEquals(0,frozen.issued);
        for(double value:empty)assertTrue(Double.isNaN(value));
        // Only corrupt a label actually forecast and revealed on the next tick.
        int example=-1;
        for(int t=1;t<450;t++)if(mask(full,t)!=0&&d.recordedDrawKnownByR341(t,d.causal.before(t+1))){
            example=t;break;
        }
        assertTrue(example>0);
        var invalid=d.draws.clone();invalid[example]=new int[10];
        assertThrows(IllegalStateException.class,()->run(ASSIGN,d,f.a,f.b,invalid,n,Cut.FULL,null));
    }
    @Test public void rolloverRetainsExactlyVisibleAssignmentsAndReindexingPreservesAllMass(){
        int n=8220;
        var d=StateMatchR24Test.data(n,0,false,-1,-1).withDraws(moves(n,n+1));
        var f=new SwitchTreeR24Test.Fixture(n,970);
        var audit=new Audit();var x=run(ASSIGN,d,f.a,f.b,d.draws,n,Cut.FULL,audit);
        assertTrue(audit.assignment.scored>8100);
        // Relabel every digit and both parent scores together. The assignment
        // law uses positions, not numeric order as a tie-breaking feature.
        var replacement=new int[n][K];var left=new double[n*K];var right=new double[n*K];
        for(int t=0;t<n;t++)for(int j=0;j<K;j++){
            replacement[t][j]=(d.draws[t][j]+2)%K+1;
            left[t*K+(j+3)%K]=f.a[t*K+j];right[t*K+(j+3)%K]=f.b[t*K+j];
        }
        var relabeled=d.withDraws(replacement);
        var y=run(ASSIGN,relabeled,left,right,relabeled.draws,n,Cut.FULL,null);
        for(int t=0;t<n;t++)for(int j=0;j<K;j++)assertEquals("row "+t,x[t*K+j],y[t*K+(j+3)%K],1.e-13);
    }
    @Test public void bothParentStreamsResumeWithTheSamePredrawWindowsAcrossEviction(){
        int n=RuntimeR27.DATASET_ROWS;
        var rows=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(moves(n+1,1132));
        var p=MatrixWarmR24Test.transport(ASSIGN);
        for(int drop:new int[]{-1,n-10}){
            var d=subset(rows,0,n,drop,-1);var e=subset(rows,1,n+1,drop,-1);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(n-1,owner.stage(Long.MAX_VALUE,()->false));
                owner.bind(e,after,"abi|1");
                var cold=new ForecastWindowR24.Capture();var warm=new ForecastWindowR24.Capture();
                var a=ReplayEvaluatorR27.predictNext(p,after,1.,null,cold);
                var b=ReplayEvaluatorR27.predictNext(p,after,1.,owner,warm);
                assertArrayEquals(a,b,0.);
                assertEquals(n-1,stat(owner,"consumedRows"));
                if(!Double.isFinite(a[0])&&drop>=0){assertNull(warm.frame);continue;}
                assertTrue(Double.isFinite(a[0]));
                assertNotNull(cold.frame);assertNotNull(warm.frame);
                assertEquals(JsonR27.write(cold.frame.facts()),JsonR27.write(warm.frame.facts()));
                var doc=warm.frame.facts();long target=warm.frame.target;
                String note=ForecastWindowR24.describe(JsonR27.parse(JsonR27.write(doc)),target,"TEST");
                assertTrue(note.contains("联合指派")&&note.contains("1000期"));
                var original=doc.get(5);
                doc.set(5,Arrays.asList(1000,7,1.,1,1));
                assertThrows(RuntimeException.class,()->ForecastWindowR24.describe(doc,target,"TEST"));
                doc.set(5,original);
                assertEquals(note,ForecastWindowR24.describe(doc,target,"TEST"));
            }
        }
    }
}
