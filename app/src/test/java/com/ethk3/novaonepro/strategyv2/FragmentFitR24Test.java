package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.MEMORY;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24Test.run;
import static com.ethk3.novaonepro.strategyv2.FragmentFitR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;

@SuppressWarnings("unchecked")
public final class FragmentFitR24Test {
    static FragmentArchiveR24 archive(boolean flip,boolean independent){
        var a=new FragmentArchiveR24(9,200);
        int[] direct={0,1,2,3,4,5,6,7,8,9},reverse={9,8,7,6,5,4,3,2,1,0};
        for(int i=0;i<44;i++){
            int top=independent?(i&1):flip?1:0;
            a.tables[0].add(direct,top,1,false);
            a.tables[0].add(reverse,1-top,1,false);
        }
        for(int j=0;j<10;j++)a.current[j*11]=9;
        return a;
    }
    static double[] flat(){
        double[] v=new double[10];Arrays.fill(v,.1);return v;
    }
    @Test public void sameFrequencyAndDifferentPairingReverseTheConditionalProjection(){
        var yes=archive(false,false);
        var no=archive(true,false);
        var even=archive(false,true);
        var a=new Head(new Statistics());var b=new Head(new Statistics());var c=new Head(new Statistics());
        assertArrayEquals(yes.tables[0].x,no.tables[0].x);
        assertArrayEquals(yes.tables[0].y,even.tables[0].y);
        assertArrayEquals(yes.tables[0].x,even.tables[0].x);
        assertArrayEquals(yes.tables[0].y,no.tables[0].y);
        double[] program=new double[100];
        a.project(yes,yes.tables[0],program);b.project(no,no.tables[0],program);c.project(even,even.tables[0],program);
        assertTrue(a.design[0]>.6);assertTrue(a.design[D]<-.6);
        for(int k=0;k<D;k++){
            double sum=0.,norm=0.;
            for(int j=0;j<10;j++){
                int z=D*j+k;
                sum+=a.design[z];norm+=a.design[z]*a.design[z];
                assertEquals(-a.design[z],b.design[z],1.e-13);
                assertEquals(0.,c.design[z],1.e-13);
            }
            assertEquals(0.,sum,1.e-12);assertTrue(norm<=1.);
        }
        a.coef[0]=b.coef[0]=c.coef[0]=1.;
        a.score(flat());b.score(flat());c.score(flat());
        assertTrue(a.p[0]>a.p[1]);assertTrue(b.p[0]<b.p[1]);
        assertArrayEquals(flat(),c.p,1.e-14);
    }
    @Test public void actualPrequentialGradientAndNoDuplicateVoteOnSecondSettlement(){
        var a=archive(false,false);var h=new Head(new Statistics());var ref=flat();
        for(int i=0;i<64;i++){
            h.start(a,0,new double[100],ref);
            if(i<2)assertEquals(0.,h.weight,0.);
            h.learn(0,ref);h.learn(1,ref);
        }
        assertEquals(64,h.report.paid);assertEquals(64,h.report.issued);
        assertTrue(h.report.participated>0&&h.weight>0.&&h.p[0]>.1);
        h.score(ref);h.derive(1);
        double eps=1.e-6;
        for(int i=0;i<D;i++){
            double start=h.coef[i];
            h.coef[i]=start+eps;h.score(ref);double plus=-StrictMath.log(h.p[1]);
            h.coef[i]=start-eps;h.score(ref);double minus=-StrictMath.log(h.p[1]);
            h.coef[i]=start;
            assertEquals((plus-minus)/(2*eps),h.g[i],1.e-8);
        }
        h.start(a,0,new double[100],ref);h.clear();h.learn(1,ref);
        assertEquals(64,h.report.paid);assertEquals(0,h.evidence.paid);
        h.score(ref);assertArrayEquals(ref,h.p,1.e-14);
    }
    static double[] target(int third){
        double[] p={.23,.22,.08,.08,.06,.06,.05,.05,.05,.05};
        p[third]+=.07;return p;
    }
    @Test public void readyOnTimeObservationsAloneCanAuthorizeAnInternalEdit(){
        var log=new Book();var g=new Gate(log);
        double[] original=target(2),alternative=target(3);
        g.apply(original,alternative);assertArrayEquals(original,alternative,0.);
        g.skip();g.learn(3);assertEquals(0,log.paid);
        for(int i=0;i<30;i++){
            g.apply(original,target(3));g.learn(3);g.learn(3);
        }
        assertEquals(30,log.paid);assertTrue(log.won>0);assertEquals(0,log.lost);
        alternative=target(3);g.apply(original,alternative);assertArrayEquals(target(3),alternative,0.);
        g.clear();g.learn(3);
        alternative=target(3);g.apply(original,alternative);assertArrayEquals(original,alternative,0.);
        assertEquals(30,log.paid);
    }
    @Test public void twoThousandRowsRecoverOnlyCompleteTransitionsWithoutBorrowingPastWins(){
        var d=changes(2330,0,1460,730,318);
        var a=new Audit();var local=new Audit();var removed=new Audit();
        double[] p=run(MEMORY,d,d.size(),Cut.FULL,a);
        double[] q=run(MEMORY,d,d.size(),Cut.NO_PAST_SEGMENTS,local);
        double[] z=run(MEMORY,d,d.size(),Cut.NO_FRAGMENT,removed);
        var t=a.windows.fragments.windows[3];
        assertTrue(t.issued>0&&t.paid>0&&t.issued<=330);
        assertEquals(728,t.fromEarlier);
        assertTrue(t.joined>0);
        assertEquals(0,local.windows.fragments.windows[3].fromEarlier);
        assertEquals(0,removed.windows.fragments.windows[3].issued);
        assertArrayEquals(Arrays.copyOf(p,7300),Arrays.copyOf(q,7300),0.);
        assertFalse(Arrays.equals(p,q));assertFalse(Arrays.equals(p,z));
        assertEquals(2,d.segments());assertEquals(d.gaps(),a.segments);
        assertEquals(a.trained,local.trained);
        StringBuilder message=new StringBuilder();
        var report=a.windows.fragments.record();
        FragmentReceiptR24.show(message,report,a.windows.issued,a.windows.settled,d.size());
        assertTrue(message.toString().contains("分段转移学习"));
        var band=(List<Object>)((List<?>)report.get("blocks")).get(3);
        band.set(6,999L);
        assertThrows(IllegalStateException.class,()->FragmentReceiptR24.show(new StringBuilder(),report,
                a.windows.issued,a.windows.settled,d.size()));
    }
    @Test public void noFutureRowOrDigitNameChangesThePreviouslySealedForecast(){
        var d=changes(580,0,367,231,392);
        var a=new Audit();var b=new Audit();
        var p=run(MEMORY,d,d.size(),Cut.FULL,a);
        assertArrayEquals(Arrays.copyOf(p,4800),run(MEMORY,d,480,Cut.FULL,null),0.);
        int[][] rows=new int[d.size()][10];var r=new Random(817);
        for(int i=0;i<d.size();i++){
            for(int j=0;j<10;j++)rows[i][j]=11-d.draws[i][j];
            if(i>=479)LagPolicyR24Test.swap(rows[i],9,r.nextInt(9));
        }
        var q=run(MEMORY,d.withDraws(rows),d.size(),Cut.FULL,b);
        int paid=0;
        for(int i=0;i<480;i++)for(int j=0;j<10;j++){
            assertEquals(p[10*i+j],q[10*i+9-j],0.);
            if(Double.isFinite(p[10*i+j]))paid++;
        }
        assertTrue(paid>3000);assertTrue(a.windows.fragments.windows[0].paid>0);
    }
    @Test public void longWindowsKeepAllRowsAndPayEveryPageBeforeWorkBegins(){
        var plan=new LinkedHashMap<String,Object>();
        var b=RetiredQuestionR24Test.budget();
        assertTrue(MatrixStudyR24.reserve(b,5388,5900,8360,6,plan,false));
        long units=((Number)plan.get("cost")).longValue(),peak=((Number)plan.get("peak")).longValue();
        assertEquals(units,b.spentThisGeneration());assertTrue(peak<=(1L<<32));
        var same=new LinkedHashMap<String,Object>();
        assertTrue(MatrixStudyR24.reserve(b,5388,5900,8360,6,same,true));
        assertEquals(units,b.spentThisGeneration());assertEquals(plan,same);
        for(int test=0;test<2;test++){
            var shortfall=new CreationBudgetR31(19,units-(test==0?1:0),peak-(test==1?1:0));
            var denied=new LinkedHashMap<String,Object>();
            assertFalse(MatrixStudyR24.reserve(shortfall,5388,5900,8360,6,denied,false));
            assertEquals(0,shortfall.spentThisGeneration());
            assertEquals(plan,denied);
        }
        var d=changes(4202,0,1855,1270,839);
        var log=new Audit();var p=run(MEMORY,d,d.size(),Cut.FULL,log);
        var m=new MatrixPolicyR24(MatrixProgramR24Test.series(MEMORY,10,40),d,10,d.draws,d.size(),
                Cut.FULL,-1,new Audit());
        var direct=new double[p.length];Arrays.fill(direct,Double.NaN);
        assertThrows(IllegalArgumentException.class,()->m.page(0,d.size(),direct));
        for(int t=0;t<d.size();t++)m.step(t,direct);
        m.finish();
        assertArrayEquals(direct,p,0.);
        assertEquals(4202,log.rows);
        assertTrue(log.windows.fragments.windows[4].paid>0);
        assertEquals(log.windows.fragments.windows[4].paid,m.a.windows.fragments.windows[4].paid);
        var evidence=new MatrixProductsR24.Evidence();
        evidence.pay(Math.nextUp(1.));assertEquals(0.,evidence.weight(0),0.);
    }
}
